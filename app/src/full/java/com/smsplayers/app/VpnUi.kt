package com.smsplayers.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Tam (APK) sürüm: uygulama içi WireGuard VPN arayüzü. Play sürümünde bu dosyanın boş karşılığı vardır.

object VpnPlatform {
    /** Android'in VPN izni zaten verilmişse true. */
    fun permissionGranted(context: android.content.Context): Boolean =
        try { VpnService.prepare(context) == null } catch (e: Exception) { false }
}

// ---------------------------------------------------------------- VPN

/** VPN'i açar/kapatır; ilk seferde Android'in VPN izin penceresini gösterir. */
@Composable
fun rememberVpnToggle(vpn: VpnController): (Boolean) -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) vpn.connect() else vpn.fail("VPN izni verilmedi.")
    }
    return remember(vpn, launcher) {
        { on: Boolean ->
            if (!on) vpn.disconnect()
            else {
                val intent = try { VpnService.prepare(ctx) } catch (e: Exception) { null }
                if (intent == null) vpn.connect()
                else try { launcher.launch(intent) } catch (e: ActivityNotFoundException) {
                    vpn.fail("Bu cihaz uygulama içi VPN'i desteklemiyor.")
                }
            }
        }
    }
}

fun vpnStatusText(vpn: VpnController): String = when (vpn.state) {
    VpnState.CONNECTING -> "Bağlanıyor…"
    VpnState.ON -> "Açık" + (vpn.serverLabel?.let { " · $it" } ?: "")
    VpnState.ERROR -> vpn.message ?: "Hata"
    VpnState.OFF -> if (vpn.hasConfig) "Kapalı" + (vpn.serverLabel?.let { " · $it" } ?: "") else "Ayarlanmadı — dokunun"
}

/** Giriş ekranındaki VPN anahtarı. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VpnPill(vpn: VpnController, onToggle: (Boolean) -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val on = vpn.state == VpnState.ON
    val tint = when (vpn.state) {
        VpnState.ON -> Brand.Green
        VpnState.ERROR -> Brand.Red
        VpnState.CONNECTING -> Brand.Amber
        VpnState.OFF -> Brand.TextDim
    }
    Surface(
        onClick = onOpen, shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f), modifier = modifier
    ) {
        Row(Modifier.padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (on) Icons.Default.VpnLock else Icons.Default.Security, null, tint = tint)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.widthIn(max = 220.dp)) {
                Text("VPN", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(vpnStatusText(vpn), fontSize = 12.sp, color = tint, maxLines = 1)
            }
            Spacer(Modifier.width(10.dp))
            if (vpn.state == VpnState.CONNECTING) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Switch(checked = on, onCheckedChange = { if (vpn.hasConfig) onToggle(it) else onOpen() })
            }
        }
    }
}

/** VPN ayar bölümü (giriş ekranındaki pencerede ve Ayarlar > Bağlantı'da kullanılır). */
@Composable
fun VpnSection(vm: SmsplayersViewModel) {
    val vpn = vm.vpn
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val toggle = rememberVpnToggle(vpn)
    var info by remember { mutableStateOf<String?>(null) }
    var pasteMode by remember { mutableStateOf(false) }
    var pasted by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            info = vpn.importConfig(text) ?: "Yapılandırma yüklendi."
        }
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(if (vpn.state == VpnState.ON) Icons.Default.VpnLock else Icons.Default.Security,
                if (vpn.state == VpnState.ON) Brand.Green else Brand.Blue)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("WireGuard VPN", fontWeight = FontWeight.SemiBold)
                Text(vpnStatusText(vpn), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (vpn.state == VpnState.CONNECTING) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            else Switch(checked = vpn.state == VpnState.ON, onCheckedChange = { toggle(it) }, enabled = vpn.hasConfig)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "VPN sağlayıcınızdan aldığınız WireGuard yapılandırmasını (.conf) ekleyin. " +
                "Bölge kısıtlamalı kanallar için o ülkede bir sunucu seçin (ör. Türkiye kanalları için TR sunucusu).",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = {
                try { picker.launch(arrayOf("*/*")) } catch (e: ActivityNotFoundException) {
                    info = "Bu cihazda dosya seçici yok; metni yapıştırın."; pasteMode = true
                }
            }) {
                Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("Dosyadan")
            }
            OutlinedButton(onClick = { pasteMode = !pasteMode }) {
                Icon(Icons.Default.ContentPaste, null); Spacer(Modifier.width(6.dp)); Text("Metin yapıştır")
            }
        }
        if (pasteMode) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = pasted, onValueChange = { pasted = it },
                label = { Text("[Interface] ... [Peer] ...") }, minLines = 4, maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
            Row {
                TextButton(onClick = { clipboard.getText()?.text?.let { pasted = it } }) { Text("Panodan al") }
                Spacer(Modifier.weight(1f))
                Button(onClick = {
                    val err = vpn.importConfig(pasted)
                    info = err ?: "Yapılandırma kaydedildi."
                    if (err == null) { pasteMode = false; pasted = "" }
                }, enabled = pasted.isNotBlank()) { Text("Kaydet") }
            }
        }
        info?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = Brand.Amber)
        }
        if (vpn.hasConfig) {
            Spacer(Modifier.height(6.dp))
            SwitchLine("Yalnızca bu uygulama VPN kullansın", vpn.onlyThisApp) { vpn.changeOnlyThisApp(it) }
            SwitchLine("Açılışta VPN'i otomatik aç", vpn.autoConnect) { vpn.changeAutoConnect(it) }
            TextButton(
                onClick = { vpn.forget(); info = "Yapılandırma silindi." },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text("Yapılandırmayı sil") }
        }
    }
}

@Composable
fun VpnDialog(vm: SmsplayersViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("VPN") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { VpnSection(vm) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}
