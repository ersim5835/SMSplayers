package com.smsplayers.app

import android.app.Application
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Tam (APK) sürüm: uygulama içi güncelleme. GitHub Releases'teki en son yayını denetler, APK'yı indirir,
 * doğrular (SHA-256, paket adı, sürüm kodu, imza) ve sistem kurulum ekranını açar.
 * Android, güncellemeyi yalnızca aynı anahtarla imzalanmış APK için kabul eder.
 * Play / Pro sürümlerinde bu sınıfın boş karşılığı kullanılır (Google Play politikası).
 */
class UpdateController(
    app: Application,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope
) {
    private val ctx: Application = app

    val supported: Boolean = true
    /** UPDATE_REPO (kullaniciadi/depoadi) gradle.properties'te tanımlı mı? */
    val configured: Boolean = Regex("""[\w.-]+/[\w.-]+""").matches(BuildConfig.UPDATE_REPO)

    var state by mutableStateOf(UpdateState.IDLE); private set
    var info by mutableStateOf<UpdateInfo?>(null); private set
    var progress by mutableFloatStateOf(0f); private set
    var message by mutableStateOf<String?>(null); private set
    var dialogVisible by mutableStateOf(false); private set
    var autoCheck by mutableStateOf(prefs.getBoolean(KEY_AUTO, true)); private set

    private var job: Job? = null
    private var apk: File? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun changeAutoCheck(v: Boolean) {
        autoCheck = v
        prefs.edit().putBoolean(KEY_AUTO, v).apply()
    }

    /** Açılışta: açıksa ve son denetimden 12 saat geçtiyse sessizce denetler. */
    fun autoCheckOnStart() {
        cleanCache()
        if (!configured || !autoCheck) return
        if (System.currentTimeMillis() - prefs.getLong(KEY_LAST, 0L) < CHECK_INTERVAL_MS) return
        check(manual = false)
    }

    fun checkNow() = check(manual = true)

    fun showDialog() { if (info != null) dialogVisible = true }
    fun dismissDialog() { dialogVisible = false }

    fun skipThisVersion() {
        info?.let { prefs.edit().putString(KEY_SKIP, it.tag).apply() }
        dialogVisible = false
    }

    private fun check(manual: Boolean) {
        if (!configured) {
            if (manual) { state = UpdateState.ERROR; message = "Güncelleme deposu ayarlanmamış (UPDATE_REPO)." }
            return
        }
        if (state == UpdateState.CHECKING || state == UpdateState.DOWNLOADING) return
        job?.cancel()
        state = UpdateState.CHECKING
        message = null
        job = scope.launch {
            try {
                val rel = withContext(Dispatchers.IO) { fetchLatest() }
                prefs.edit().putLong(KEY_LAST, System.currentTimeMillis()).apply()
                if (rel == null || !isNewer(rel.versionName, BuildConfig.VERSION_NAME)) {
                    info = null
                    state = UpdateState.UP_TO_DATE
                } else {
                    info = rel
                    state = if (apk?.exists() == true) UpdateState.READY else UpdateState.AVAILABLE
                    dialogVisible = manual || prefs.getString(KEY_SKIP, null) != rel.tag
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (manual) {
                    state = UpdateState.ERROR
                    message = "Denetlenemedi: ${e.message ?: e.javaClass.simpleName}"
                } else state = UpdateState.IDLE
            }
        }
    }

    /** GitHub'daki en son (taslak/ön sürüm olmayan) yayın; yoksa null. */
    private fun fetchLatest(): UpdateInfo? {
        val req = Request.Builder()
            .url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "SMSplayers-updater")
            .build()
        http.newCall(req).execute().use { r ->
            if (r.code == 404) return null // henüz yayın yok (ya da depo gizli)
            if (!r.isSuccessful) throw IllegalStateException("GitHub HTTP ${r.code}")
            val j = JSONObject(r.body?.string() ?: return null)
            if (j.optBoolean("draft") || j.optBoolean("prerelease")) return null
            val tag = j.optString("tag_name")
            if (tag.isBlank()) return null
            val assets = j.optJSONArray("assets") ?: return null

            // .apk eki: adında "full" geçeni tercih et
            var best: JSONObject? = null
            for (k in 0 until assets.length()) {
                val a = assets.getJSONObject(k)
                val n = a.optString("name")
                if (!n.endsWith(".apk", ignoreCase = true)) continue
                if (best == null) best = a
                if (n.contains("full", ignoreCase = true)) { best = a; break }
            }
            val asset = best ?: return null
            val url = asset.optString("browser_download_url")
            if (!url.startsWith("https://")) return null
            val d = asset.optString("digest")
            val sha = if (d.startsWith("sha256:")) d.removePrefix("sha256:").lowercase() else null
            return UpdateInfo(
                tag = tag,
                versionName = versionText(tag),
                notes = j.optString("body"),
                apkUrl = url,
                size = asset.optLong("size"),
                sha256 = sha,
                pageUrl = j.optString("html_url")
            )
        }
    }

    fun startDownload() {
        val i = info ?: return
        if (state == UpdateState.DOWNLOADING) return
        // Daha önce indirilip doğrulanmış dosya varsa yeniden indirme
        if (apk?.exists() == true) { state = UpdateState.READY; install(); return }
        state = UpdateState.DOWNLOADING
        progress = 0f
        message = null
        job?.cancel()
        job = scope.launch {
            try {
                apk = withContext(Dispatchers.IO) { download(i) }
                state = UpdateState.READY
                install()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state = UpdateState.AVAILABLE
                message = "İndirilemedi: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    private fun download(i: UpdateInfo): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val tmp = File(dir, "update.part")
        val dest = File(dir, "SMSplayers-${i.versionName}.apk")
        try {
            val md = MessageDigest.getInstance("SHA-256")
            val req = Request.Builder().url(i.apkUrl).header("User-Agent", "SMSplayers-updater").build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
                val body = r.body ?: throw IllegalStateException("Boş yanıt")
                val total = body.contentLength().takeIf { it > 0 } ?: i.size
                body.byteStream().use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var read = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            md.update(buf, 0, n)
                            read += n
                            if (total > 0) progress = (read.toFloat() / total).coerceIn(0f, 1f)
                        }
                    }
                }
            }
            val got = md.digest().joinToString("") { "%02x".format(it) }
            if (i.sha256 != null && !got.equals(i.sha256, ignoreCase = true)) {
                throw IllegalStateException("Dosya doğrulanamadı (SHA-256 uyuşmuyor)")
            }
            verifyApk(tmp)
            if (!tmp.renameTo(dest)) throw IllegalStateException("Dosya kaydedilemedi")
            return dest
        } finally {
            tmp.delete()
        }
    }

    /** İndirilen APK bu uygulamanın daha yeni bir sürümü mü ve aynı anahtarla mı imzalanmış? */
    @Suppress("DEPRECATION")
    private fun verifyApk(f: File) {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0
        val archive = pm.getPackageArchiveInfo(f.path, flags) ?: throw IllegalStateException("APK okunamadı")
        if (archive.packageName != ctx.packageName) {
            throw IllegalStateException("Paket adı uyuşmuyor (${archive.packageName})")
        }
        val installed = pm.getPackageInfo(ctx.packageName, flags)
        val newCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
        val curCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode else installed.versionCode.toLong()
        if (newCode <= curCode) throw IllegalStateException("İndirilen sürüm yüklü sürümden yeni değil")
        val a = signers(archive)
        val b = signers(installed)
        if (a.isNotEmpty() && b.isNotEmpty() && a.intersect(b).isEmpty()) {
            throw IllegalStateException("Farklı anahtarla imzalanmış; güncelleme reddedildi")
        }
    }

    private fun signers(pi: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT < 28) return emptySet()
        val si = pi.signingInfo ?: return emptySet()
        val certs = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
        return certs.orEmpty().map { sha256(it.toByteArray()) }.toSet()
    }

    private fun sha256(b: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Sistem kurulum ekranını açar; "bilinmeyen kaynak" izni yoksa önce ilgili ayar sayfasını açar. */
    fun install() {
        val f = apk
        if (f == null || !f.exists()) {
            state = UpdateState.AVAILABLE
            message = "Dosya bulunamadı; yeniden indirin."
            return
        }
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            message = "Kurulum izni gerekli: açılan ekranda bu uygulamaya izin verip geri dönün, sonra \"Yükle\"ye basın."
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            state = UpdateState.READY
            return
        }
        try {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", f)
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            message = null
        } catch (e: Exception) {
            state = UpdateState.READY
            message = "Kurulum ekranı açılamadı: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun cleanCache() {
        runCatching { File(ctx.cacheDir, "updates").listFiles()?.forEach { it.delete() } }
    }

    companion object {
        private const val KEY_AUTO = "upd_auto"
        private const val KEY_LAST = "upd_last"
        private const val KEY_SKIP = "upd_skip"
        private const val CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000

        private val versionRe = Regex("""\d+(?:\.\d+)*""")

        /** "v2.11" → "2.11"; "2.10-full" → "2.10". */
        fun versionText(tag: String): String = versionRe.find(tag)?.value ?: tag

        private fun parts(v: String): List<Int> =
            versionRe.find(v)?.value?.split('.')?.map { it.toIntOrNull() ?: 0 } ?: emptyList()

        /** [a] sürümü [b]'den yeni mi? (2.11 > 2.10, 2.10.1 > 2.10) */
        fun isNewer(a: String, b: String): Boolean {
            val x = parts(a)
            val y = parts(b)
            if (x.isEmpty()) return false
            for (i in 0 until maxOf(x.size, y.size)) {
                val p = x.getOrElse(i) { 0 }
                val q = y.getOrElse(i) { 0 }
                if (p != q) return p > q
            }
            return false
        }
    }
}
