package com.smsplayers.app

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope

enum class VpnState { OFF, CONNECTING, ON, ERROR }

/**
 * Play sürümü: uygulama içi VPN yoktur (VpnService kullanılmaz, WireGuard kütüphanesi pakete girmez).
 * Bu sınıf yalnızca ortak kodun derlenmesi için değişmez bir "kapalı" durum sunar.
 */
@Suppress("UNUSED_PARAMETER")
class VpnController(
    context: Context,
    prefs: SharedPreferences,
    scope: CoroutineScope,
    onNetworkChanged: () -> Unit
) {
    val state: VpnState = VpnState.OFF
    val message: String? = null
    val config: String? = null
    val onlyThisApp: Boolean = false
    val autoConnect: Boolean = false
    val hasConfig: Boolean = false
    val serverLabel: String? = null

    fun importConfig(raw: String?): String? = "Bu sürümde uygulama içi VPN yok."
    fun connect() {}
    suspend fun connectAndWait() {}
    fun disconnect() {}
    fun fail(msg: String) {}
    fun changeOnlyThisApp(v: Boolean) {}
    fun changeAutoConnect(v: Boolean) {}
    fun forget() {}
    fun shutdown() {}
}
