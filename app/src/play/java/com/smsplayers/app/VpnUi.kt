package com.smsplayers.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Play sürümü: uygulama içi VPN yoktur. Aşağıdakiler yalnızca derleme uyumu için boş karşılıklardır;
// arayüz bunları BuildConfig.FULL_BUILD ile zaten göstermez.

object VpnPlatform {
    fun permissionGranted(context: android.content.Context): Boolean = false
}

@Composable
fun rememberVpnToggle(vpn: VpnController): (Boolean) -> Unit = { }

fun vpnStatusText(vpn: VpnController): String = ""

@Composable
fun VpnPill(vpn: VpnController, onToggle: (Boolean) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {}

@Composable
fun VpnSection(vm: SmsplayersViewModel) {}

@Composable
fun VpnDialog(vm: SmsplayersViewModel, onDismiss: () -> Unit) {}
