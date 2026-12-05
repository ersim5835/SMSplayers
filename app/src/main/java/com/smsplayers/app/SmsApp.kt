package com.smsplayers.app

import android.app.Application
import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class SmsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}

/**
 * Çökme kaydı: uygulama çöktüğünde hata metni cihaza yazılır; bir sonraki açılışta ekranda gösterilir
 * (kopyalanıp / paylaşılabilir). Bilgisayar ve adb gerekmeden hatanın nedenini öğrenmeyi sağlar.
 */
object CrashLog {
    private const val FILE = "last_crash.txt"

    fun install(app: Application) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                val head = "SMSplayers ${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})\n" +
                    "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE} " +
                    "(API ${android.os.Build.VERSION.SDK_INT})\nİş parçacığı: ${t.name}\n\n"
                File(app.filesDir, FILE).writeText(head + sw.toString().take(6000))
            } catch (_: Throwable) {
            }
            prev?.uncaughtException(t, e)
        }
    }

    /** Önceki çökmenin metnini döner ve siler; yoksa null. */
    fun take(ctx: Context): String? {
        val f = File(ctx.filesDir, FILE)
        if (!f.exists()) return null
        val s = runCatching { f.readText() }.getOrNull()
        f.delete()
        return s
    }
}
