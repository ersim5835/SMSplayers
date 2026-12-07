package com.smsplayers.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------- 1) Giriş: "Kim izliyor?"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(vm: SmsplayersViewModel) {
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Profile?>(null) }
    var vpnOpen by remember { mutableStateOf(false) }
    val vpnToggle = rememberVpnToggle(vm.vpn)

    // Otomatik giriş sürerken kullanıcı seçim / ekleme ekranı yerine yükleme ekranı
    if (vm.startupPending && vm.error == null) {
        Box(Modifier.fillMaxSize().background(Brand.background).brandGlow(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppLogo(96.dp)
                Spacer(Modifier.height(18.dp))
                Text("SMSplayers", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(14.dp))
                CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp, color = Brand.Orange)
                Spacer(Modifier.height(10.dp))
                Text(vm.loadStatus.ifBlank { "Yükleniyor…" }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }
        return
    }
    Box(Modifier.fillMaxSize().background(Brand.background).brandGlow()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(36.dp)) {
                if (LocalShowClock.current) Clock(Modifier.align(Alignment.Center))
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(12.dp))
                AppLogo(88.dp)
                Spacer(Modifier.height(14.dp))
                Text("SMSplayers", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp)
                Text(
                    if (vm.profiles.isEmpty()) "Kendi M3U listenizi ekleyerek başlayın. Uygulama hazır liste sunmaz." else "Kim izliyor?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(32.dp))

                FlowRow(
                    modifier = Modifier.widthIn(max = 920.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    vm.profiles.forEach { p ->
                        ProfileCard(
                            p,
                            loading = vm.loadingId == p.id,
                            status = vm.loadStatus,
                            active = vm.current?.id == p.id && vm.channels.isNotEmpty(),
                            onOpen = { vm.open(p) },
                            onEdit = { editing = p }
                        )
                    }
                    AddProfileCard { creating = true }
                }

                vm.error?.let {
                    Spacer(Modifier.height(20.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        modifier = Modifier.widthIn(max = 560.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(10.dp))
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            // Alt çubuk: solda VPN anahtarı, sağ altta ayarlar
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = if (BuildConfig.FULL_BUILD) Arrangement.SpaceBetween else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (BuildConfig.FULL_BUILD) {
                    VpnPill(
                        vm.vpn,
                        onToggle = vpnToggle,
                        onOpen = { vpnOpen = true },
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(12.dp))
                }
                SettingsFab(onClick = { vm.openSettings() })
            }
        }
    }

    if (creating) {
        ProfileEditorDialog(
            initial = null,
            defaultColor = vm.nextColor(),
            onDismiss = { creating = false },
            onSave = { p, open -> creating = false; vm.saveProfile(p); if (open) vm.open(p) }
        )
    }
    editing?.let { e ->
        ProfileEditorDialog(
            initial = e,
            defaultColor = e.color,
            onDismiss = { editing = null },
            onSave = { p, open -> editing = null; vm.saveProfile(p); if (open) vm.open(p) },
            onDelete = { p -> editing = null; vm.deleteProfile(p) }
        )
    }
    if (vpnOpen) VpnDialog(vm) { vpnOpen = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileCard(p: Profile, loading: Boolean, status: String, active: Boolean, onOpen: () -> Unit, onEdit: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(32.dp)
    Column(Modifier.width(168.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onOpen,
            shape = shape,
            color = Brand.Glass,
            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) Brand.Orange.copy(alpha = 0.8f) else Brand.GlassBorder),
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().focusRing(interaction, shape)
        ) {
            Column(Modifier.padding(vertical = 18.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    ProfileAvatar(p.name, p.color, 84.dp)
                    if (loading) {
                        Box(
                            Modifier.size(84.dp).background(Color(0x99000000), RoundedCornerShape(84.dp * 0.36f)),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator(Modifier.size(34.dp), color = Color.White, strokeWidth = 3.dp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    p.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (loading) status.ifBlank { "Yükleniyor…" } else p.host.ifBlank { "liste" },
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (loading) Text("Dokunarak iptal et", fontSize = 10.sp, color = Brand.TextDim.copy(alpha = 0.7f), maxLines = 1)
            }
        }
        TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
            Icon(Icons.Default.Edit, null, Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Düzenle", fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProfileCard(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(32.dp)
    Column(Modifier.width(168.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = Color.White.copy(alpha = 0.04f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            interactionSource = interaction,
            modifier = Modifier.fillMaxWidth().focusRing(interaction, shape)
        ) {
            Column(Modifier.padding(vertical = 18.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(84.dp).background(Brand.GlassHigh, RoundedCornerShape(84.dp * 0.36f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Add, null, Modifier.size(40.dp), tint = Brand.Orange) }
                Spacer(Modifier.height(12.dp))
                Text("Kullanıcı ekle", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1)
                Text("M3U · Xtream · dosya", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
