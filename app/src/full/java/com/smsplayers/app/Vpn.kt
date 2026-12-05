package com.smsplayers.app

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class VpnState { OFF, CONNECTING, ON, ERROR }

/** WireGuard .conf metnini temizleyen / düzenleyen yardımcılar. */
object WgConfigText {
    private val interfaceKeys = setOf("address", "dns", "privatekey", "listenport", "mtu", "includedapplications", "excludedapplications")
    private val peerKeys = setOf("publickey", "presharedkey", "allowedips", "endpoint", "persistentkeepalive")

    /** Android'in desteklemediği satırları (PostUp, Table, yorumlar...) atar. */
    fun sanitize(raw: String): String {
        val out = StringBuilder()
        var section = ""
        for (l0 in raw.replace("\r", "").lines()) {
            val l = l0.substringBefore('#').trim()
            if (l.isEmpty()) continue
            if (l.startsWith("[")) {
                section = l.lowercase()
                out.append(l).append('\n')
                continue
            }
            if ('=' !in l) continue
            val key = l.substringBefore('=').trim().lowercase()
            val ok = when (section) {
                "[interface]" -> key in interfaceKeys
                "[peer]" -> key in peerKeys
                else -> false
            }
            if (ok) out.append(l).append('\n')
        }
        return out.toString()
    }

    /** onlyPkg verilirse VPN yalnızca bu uygulamanın trafiğini taşır; telefonun geri kalanı etkilenmez. */
    fun withApps(text: String, onlyPkg: String?): String {
        val lines = text.lines().filterNot {
            val k = it.substringBefore('=').trim().lowercase()
            k == "includedapplications" || k == "excludedapplications"
        }
        if (onlyPkg == null) return lines.joinToString("\n")
        val out = ArrayList<String>()
        for (l in lines) {
            out += l
            if (l.trim().equals("[Interface]", ignoreCase = true)) out += "IncludedApplications = $onlyPkg"
        }
        return out.joinToString("\n")
    }

    fun endpointHost(text: String): String? = text.lines()
        .firstOrNull { it.substringBefore('=').trim().equals("endpoint", ignoreCase = true) }
        ?.substringAfter('=')?.trim()?.substringBeforeLast(':')?.removePrefix("[")?.removeSuffix("]")
        ?.ifBlank { null }
}

/**
 * Uygulama içi WireGuard VPN. Sunucu bilgisi kullanıcının VPN sağlayıcısından aldığı .conf dosyasıdır
 * (uygulama kendi VPN sunucusu sağlamaz).
 */
class VpnController(
    context: Context,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val onNetworkChanged: () -> Unit
) {
    private val app = context.applicationContext

    var state by mutableStateOf(VpnState.OFF); private set
    var message by mutableStateOf<String?>(null); private set
    var config by mutableStateOf(Secrets.decrypt(prefs.getString(KEY_CONF, null))); private set
    var onlyThisApp by mutableStateOf(prefs.getBoolean(KEY_ONLY_APP, true)); private set
    var autoConnect by mutableStateOf(prefs.getBoolean(KEY_AUTO, false)); private set

    val hasConfig: Boolean get() = !config.isNullOrBlank()
    val serverLabel: String? get() = config?.let { WgConfigText.endpointHost(it) }

    private val mutex = Mutex()
    private val main = Handler(Looper.getMainLooper())
    private var backend: GoBackend? = null

    private val tunnel = object : Tunnel {
        override fun getName(): String = "smsplayers"
        override fun onStateChange(newState: Tunnel.State) {
            main.post {
                if (newState == Tunnel.State.DOWN && state == VpnState.ON) {
                    state = VpnState.OFF
                    onNetworkChanged()
                }
            }
        }
    }

    private fun backend(): GoBackend = backend ?: GoBackend(app).also { backend = it }

    /** Hata mesajı döndürür; başarılıysa null. */
    fun importConfig(raw: String?): String? {
        if (raw.isNullOrBlank()) return "Yapılandırma boş."
        val clean = WgConfigText.sanitize(raw)
        return try {
            Config.parse(clean.byteInputStream())
            config = clean
            prefs.edit().putString(KEY_CONF, Secrets.encrypt(clean)).apply()
            message = null
            if (state == VpnState.ERROR) state = VpnState.OFF
            null
        } catch (e: Exception) {
            "Geçersiz WireGuard yapılandırması (${e.message ?: e.javaClass.simpleName})"
        }
    }

    fun connect() { scope.launch { connectAndWait() } }

    suspend fun connectAndWait() {
        val text = config
        if (text.isNullOrBlank()) {
            state = VpnState.ERROR; message = "Önce bir WireGuard yapılandırması ekleyin."
            return
        }
        state = VpnState.CONNECTING; message = null
        val pkg = if (onlyThisApp) app.packageName else null
        val result = mutex.withLock {
            withContext(Dispatchers.IO) {
                runCatching {
                    val cfg = Config.parse(WgConfigText.withApps(text, pkg).byteInputStream())
                    backend().setState(tunnel, Tunnel.State.UP, cfg)
                }
            }
        }
        result.onSuccess {
            state = VpnState.ON
            onNetworkChanged()
        }.onFailure {
            state = VpnState.ERROR
            message = "Bağlanılamadı: ${it.message ?: it.javaClass.simpleName}"
        }
    }

    fun disconnect() {
        scope.launch {
            mutex.withLock {
                withContext(Dispatchers.IO) {
                    runCatching { backend?.setState(tunnel, Tunnel.State.DOWN, null) }
                }
            }
            state = VpnState.OFF
            message = null
            onNetworkChanged()
        }
    }

    fun fail(msg: String) { state = VpnState.ERROR; message = msg }

    fun changeOnlyThisApp(v: Boolean) {
        onlyThisApp = v
        prefs.edit().putBoolean(KEY_ONLY_APP, v).apply()
        if (state == VpnState.ON) connect()
    }

    fun changeAutoConnect(v: Boolean) {
        autoConnect = v
        prefs.edit().putBoolean(KEY_AUTO, v).apply()
    }

    fun forget() {
        if (state == VpnState.ON || state == VpnState.CONNECTING) disconnect()
        config = null
        message = null
        if (state == VpnState.ERROR) state = VpnState.OFF
        prefs.edit().remove(KEY_CONF).apply()
    }

    /** Uygulama kapanırken tüneli indir. */
    fun shutdown() {
        val b = backend ?: return
        if (state == VpnState.OFF) return
        Thread { runCatching { b.setState(tunnel, Tunnel.State.DOWN, null) } }.start()
    }

    companion object {
        private const val KEY_CONF = "wg_conf"
        private const val KEY_ONLY_APP = "wg_only_app"
        private const val KEY_AUTO = "wg_auto"
    }
}
