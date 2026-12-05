package com.smsplayers.app

import android.content.Context
import android.content.SharedPreferences
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.dnsoverhttps.DnsOverHttps
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * Bağlantı ayarları. Amaç: VPN olmadan da olabildiğince çok kanalın açılması.
 *  - DNS-over-HTTPS: operatörün DNS engellerini aşar.
 *  - User-Agent: varsayılan olarak uygulamanın kendi kimliği kullanılır (tam sürümde VLC/tarayıcı uyumlu seçenekler de vardır).
 *  - Proxy: kendi HTTP/SOCKS5 sunucunuz varsa trafiği onun üzerinden geçirir.
 */
data class NetSettings(
    val dns: String = DEFAULT_DNS,
    val uaMode: String = DEFAULT_UA,
    val customUa: String = "",
    val proxyType: String = PROXY_NONE,
    val proxyHost: String = "",
    val proxyPort: Int = 0,
    val proxyUser: String = "",
    val proxyPass: String = ""
) {
    fun userAgent(): String? = when (if (BuildConfig.FULL_BUILD || uaMode == UA_MODE_CUSTOM) uaMode else UA_MODE_APP) {
        UA_MODE_VLC -> Http.UA_VLC
        UA_MODE_BROWSER -> Http.UA_BROWSER
        UA_MODE_CUSTOM -> customUa.trim().ifBlank { null }
        else -> null
    }

    fun proxy(): Proxy? {
        if (proxyType == PROXY_NONE || proxyHost.isBlank() || proxyPort !in 1..65535) return null
        val type = if (proxyType == PROXY_SOCKS) Proxy.Type.SOCKS else Proxy.Type.HTTP
        return Proxy(type, InetSocketAddress.createUnresolved(proxyHost.trim(), proxyPort))
    }

    fun save(p: SharedPreferences) {
        p.edit()
            .putString("net_dns", dns).putString("net_ua", uaMode).putString("net_ua_custom", customUa)
            .putString("net_proxy", proxyType).putString("net_proxy_host", proxyHost).putInt("net_proxy_port", proxyPort)
            .putString("net_proxy_user", proxyUser).putString("net_proxy_pass", Secrets.encrypt(proxyPass))
            .apply()
    }

    companion object {
        const val DNS_SYSTEM = "system"
        /** Tam (APK) sürümde eski, çalışan varsayılanlar; Play sürümünde sistem DNS + uygulama kimliği. */
        val DEFAULT_DNS: String get() = if (BuildConfig.FULL_BUILD) DNS_CLOUDFLARE else DNS_SYSTEM
        val DEFAULT_UA: String get() = if (BuildConfig.FULL_BUILD) UA_MODE_VLC else UA_MODE_APP
        const val DNS_CLOUDFLARE = "cloudflare"
        const val DNS_GOOGLE = "google"
        const val DNS_ADGUARD = "adguard"
        const val UA_MODE_VLC = "vlc"
        const val UA_MODE_BROWSER = "browser"
        const val UA_MODE_APP = "app"
        const val UA_MODE_CUSTOM = "custom"
        const val PROXY_NONE = "none"
        const val PROXY_HTTP = "http"
        const val PROXY_SOCKS = "socks"

        fun load(p: SharedPreferences) = NetSettings(
            dns = p.getString("net_dns", DEFAULT_DNS) ?: DEFAULT_DNS,
            uaMode = p.getString("net_ua", DEFAULT_UA) ?: DEFAULT_UA,
            customUa = p.getString("net_ua_custom", "") ?: "",
            proxyType = p.getString("net_proxy", PROXY_NONE) ?: PROXY_NONE,
            proxyHost = p.getString("net_proxy_host", "") ?: "",
            proxyPort = p.getInt("net_proxy_port", 0),
            proxyUser = p.getString("net_proxy_user", "") ?: "",
            proxyPass = Secrets.decrypt(p.getString("net_proxy_pass", "")) ?: ""
        )
    }
}

/** DoH başarısız olursa (ör. engellenmişse) bir süre sistem DNS'ine düşer; böylece hiçbir zaman bağlantıyı kilitlemez. */
private class FallbackDns(private val doh: Dns) : Dns {
    @Volatile private var skipUntil = 0L

    /** Çözülen adresler 10 dk önbellekte tutulur: her kanal/segment için yeniden DoH sorgusu yapılmaz (açılış hızı). */
    private class Cached(val addrs: List<InetAddress>, val until: Long)
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Cached>()

    override fun lookup(hostname: String): List<InetAddress> {
        val now = System.currentTimeMillis()
        cache[hostname]?.let { if (it.until > now) return it.addrs }
        val r = resolve(hostname)
        if (r.isNotEmpty()) cache[hostname] = Cached(r, now + 10 * 60_000L)
        return r
    }

    private fun resolve(hostname: String): List<InetAddress> {
        if (System.currentTimeMillis() >= skipUntil) {
            try {
                val r = doh.lookup(hostname)
                if (r.isNotEmpty()) return r
            } catch (e: UnknownHostException) {
                // Nedeni olan (ağ/DoH hatası) istisnalarda DoH'u bir süre atla; saf "alan adı yok" (NXDOMAIN)
                // durumunda atlama — tek bir ölü sunucu tüm uygulamanın DoH'unu kapatmasın.
                if (e.cause != null) skipUntil = System.currentTimeMillis() + 10 * 60_000L
            } catch (e: Exception) {
                skipUntil = System.currentTimeMillis() + 10 * 60_000L
            }
        }
        return Dns.SYSTEM.lookup(hostname)
    }
}

object Http {
    const val UA_VLC = "VLC/3.0.20 LibVLC/3.0.20"
    const val UA_BROWSER =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    fun build(n: NetSettings): OkHttpClient {
        val b = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true) // http ↔ https yönlendirmeleri (birçok yayın bu yüzden açılmıyordu)
            .retryOnConnectionFailure(true)

        n.proxy()?.let { b.proxy(it) }
        // SOCKS5 kullanıcı adı / parolası (HTTP proxy'den ayrı çalışır)
        if (n.proxyType == NetSettings.PROXY_SOCKS && n.proxyUser.isNotBlank()) {
            val user = n.proxyUser
            val pass = n.proxyPass
            java.net.Authenticator.setDefault(object : java.net.Authenticator() {
                override fun getPasswordAuthentication(): java.net.PasswordAuthentication? =
                    if (requestorType == RequestorType.PROXY) java.net.PasswordAuthentication(user, pass.toCharArray()) else null
            })
        } else {
            java.net.Authenticator.setDefault(null)
        }
        if (n.proxyType == NetSettings.PROXY_HTTP && n.proxyUser.isNotBlank()) {
            val cred = Credentials.basic(n.proxyUser, n.proxyPass)
            b.proxyAuthenticator(object : Authenticator {
                override fun authenticate(route: Route?, response: Response): Request? =
                    if (response.request.header("Proxy-Authorization") != null) null
                    else response.request.newBuilder().header("Proxy-Authorization", cred).build()
            })
        }
        val ua = n.userAgent()
        if (ua != null) {
            b.addInterceptor(object : Interceptor {
                override fun intercept(chain: Interceptor.Chain): Response {
                    val r = chain.request()
                    return chain.proceed(
                        if (r.header("User-Agent") == null) r.newBuilder().header("User-Agent", ua).build() else r
                    )
                }
            })
        }
        val base = b.build()
        val doh = doh(n.dns, base) ?: return base
        return base.newBuilder().dns(FallbackDns(doh)).build()
    }

    private fun doh(kind: String, base: OkHttpClient): Dns? {
        val (url, ips) = when (kind) {
            NetSettings.DNS_CLOUDFLARE -> "https://cloudflare-dns.com/dns-query" to listOf("1.1.1.1", "1.0.0.1")
            NetSettings.DNS_GOOGLE -> "https://dns.google/dns-query" to listOf("8.8.8.8", "8.8.4.4")
            NetSettings.DNS_ADGUARD -> "https://unfiltered.adguard-dns.com/dns-query" to listOf("94.140.14.140", "94.140.14.141")
            else -> return null
        }
        val bootstrap = base.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
        return DnsOverHttps.Builder()
            .client(bootstrap)
            .url(url.toHttpUrl())
            .bootstrapDnsHosts(ips.map { InetAddress.getByName(it) })
            .build()
    }

    /**
     * ExoPlayer için kaynak fabrikası: aynı OkHttp istemcisini (DNS/UA/proxy) kullanır ve
     * kanala özel başlıkları (User-Agent, Referer...) her isteğe ekler.
     */
    @androidx.annotation.OptIn(UnstableApi::class)
    fun mediaSourceFactory(context: Context, client: OkHttpClient, headers: () -> Map<String, String>): MediaSource.Factory {
        val http = OkHttpDataSource.Factory(client)
        val upstream = DefaultDataSource.Factory(context, http)
        val resolving = ResolvingDataSource.Factory(upstream) { spec ->
            val h = headers()
            if (h.isEmpty()) spec else spec.withAdditionalHeaders(h)
        }
        // TS akışlarında hızlı başlangıç: IDR olmayan anahtar kareleri de kabul et, erişim birimlerini algıla
        val extractors = androidx.media3.extractor.DefaultExtractorsFactory()
            .setTsExtractorFlags(
                androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
        return DefaultMediaSourceFactory(resolving, extractors)
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    /** Hızlı kanal açılışı: oynatmaya 1 sn tamponla başlar (varsayılan 2,5 sn). */
    fun loadControl(multi: Boolean): androidx.media3.exoplayer.LoadControl =
        androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(if (multi) 8_000 else 20_000, if (multi) 20_000 else 50_000, 1_000, 2_500)
            .build()
}
