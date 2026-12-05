package com.smsplayers.app

import android.app.Application
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope

/**
 * Play / Pro sürümleri: uygulama kendini güncellemez (Google Play politikası); güncellemeyi Google Play yapar.
 * Bu sınıf yalnızca ortak kodun derlenmesi için değişmez bir "kapalı" durum sunar.
 */
@Suppress("UNUSED_PARAMETER")
class UpdateController(app: Application, prefs: SharedPreferences, scope: CoroutineScope) {
    val supported: Boolean = false
    val configured: Boolean = false
    val state: UpdateState = UpdateState.IDLE
    val info: UpdateInfo? = null
    val progress: Float = 0f
    val message: String? = null
    val dialogVisible: Boolean = false
    val autoCheck: Boolean = false

    fun changeAutoCheck(v: Boolean) {}
    fun autoCheckOnStart() {}
    fun checkNow() {}
    fun showDialog() {}
    fun startDownload() {}
    fun install() {}
    fun dismissDialog() {}
    fun skipThisVersion() {}
}
