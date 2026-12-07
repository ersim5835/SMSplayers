package com.smsplayers.app

import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------- Ortak ayar parçaları

/** Ayar sayfalarının iskeleti: başlık + ortalanmış, en fazla 760dp genişlikte içerik (TV'de de düzgün). */
@Composable
private fun SettingsScaffold(
    vm: SmsplayersViewModel,
    title: String,
    subtitle: String? = null,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    // Ayar ekranları biraz daha küçük ve yumuşak: yoğunluk %14, yazı %6 küçültülür
    val d = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density * 0.86f, d.fontScale * 0.94f)
    ) { SettingsScaffoldInner(vm, title, subtitle, scroll, content) }
}

@Composable
private fun SettingsScaffoldInner(
    vm: SmsplayersViewModel,
    title: String,
    subtitle: String? = null,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize().background(Brand.background)) {
        TopBar(onBack = { vm.back() })
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
            val base = Modifier.widthIn(max = 760.dp).fillMaxWidth()
            Column(
                (if (scroll) base.verticalScroll(rememberScrollState()) else base.fillMaxHeight())
                    .padding(horizontal = 16.dp)
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))
                content()
                if (scroll) Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Brand.Glass,
        border = androidx.compose.foundation.BorderStroke(1.dp, Brand.GlassBorder),
        modifier = modifier.fillMaxWidth()
    ) { Column(Modifier.padding(8.dp), content = content) }
}

@Composable
private fun CardTitle(text: String) {
    SectionLabel(text, Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp))
}

/** Dokunulabilir satır: renkli simge, başlık, açıklama ve sağda isteğe bağlı içerik. */
@Composable
private fun SettingRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(20.dp)
    val bg by androidx.compose.animation.animateColorAsState(
        if (focused) Brand.Select.copy(alpha = 0.78f) else Color.Transparent, androidx.compose.animation.core.tween(160), label = "rowBg"
    )
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(bg)
            .then(if (focused) Modifier.border(1.dp, Brand.Select, shape) else Modifier)
            .then(
                if (onClick != null) Modifier.clickable(interaction, LocalIndication.current, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, tint, 42.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (onClick != null) {
            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, tint: Color, title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    SettingRow(icon, tint, title, subtitle, onClick = if (enabled) ({ onChange(!checked) }) else null) {
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun <T> ChipChoice(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (v, label) ->
            FilterChip(
                selected = v == selected,
                onClick = { onSelect(v) },
                label = { Text(label) },
                leadingIcon = if (v == selected) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null
            )
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 72.dp, end = 14.dp), color = Color.White.copy(alpha = 0.06f))
}

@Composable
fun SettingsRoute(vm: SmsplayersViewModel, page: SettingsPage) {
    when (page) {
        SettingsPage.MAIN -> SettingsMain(vm)
        SettingsPage.PLAYER -> SettingsPlayer(vm)
        SettingsPage.NETWORK -> SettingsNetwork(vm)
        SettingsPage.PARENTAL -> SettingsParental(vm)
        SettingsPage.LISTS -> SettingsLists(vm)
        SettingsPage.GROUPING -> SettingsGrouping(vm)
        SettingsPage.PROFILES -> SettingsProfiles(vm)
        SettingsPage.ABOUT -> SettingsAbout(vm)
        SettingsPage.LEGAL -> SettingsLegal(vm)
    }
}

// ---------------------------------------------------------------- Ana sayfa

@Composable
private fun SettingsMain(vm: SmsplayersViewModel) {
    val p = vm.current
    val dnsName = when (vm.net.dns) {
        NetSettings.DNS_CLOUDFLARE -> "Cloudflare"
        NetSettings.DNS_GOOGLE -> "Google"
        NetSettings.DNS_ADGUARD -> "AdGuard"
        else -> "Sistem"
    }
    SettingsScaffold(vm, "Ayarlar") {
        // Kullanıcı kartı
        Surface(shape = RoundedCornerShape(32.dp), color = Color.Transparent, border = androidx.compose.foundation.BorderStroke(1.dp, Brand.GlassBorder), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(
                listOf(Brand.Violet.copy(alpha = 0.26f), Brand.Pink.copy(alpha = 0.14f), Brand.Orange.copy(alpha = 0.10f))
            ))) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (p != null) ProfileAvatar(p.name, p.color, 60.dp) else AppLogo(56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p?.name ?: "Giriş yapılmadı", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (p != null && vm.loading) vm.loadStatus.ifBlank { "Yükleniyor…" }
                            else if (p != null) "${p.host} · ${vm.channels.size} içerik" else "Bir kullanıcı seçerek listenizi açın",
                            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1
                        )
                    }
                    if (p != null) {
                        IconButton(onClick = { vm.load() }, enabled = !vm.loading) {
                            if (vm.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Refresh, "Listeyi yenile")
                        }
                    }
                    FilledTonalButton(onClick = { vm.logout() }) { Text(if (p != null) "Değiştir" else "Seç") }
                }
            }
        }
        vm.error?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        CardTitle("İzleme")
        SettingsCard {
            SettingRow(Icons.Default.PlayCircleOutline, Brand.Orange, "Oynatma", "Saat, ekran sayısı, görüntü oranı, otomatik giriş",
                onClick = { vm.navigate(Screen.Settings(SettingsPage.PLAYER)) })
            RowDivider()
            SettingRow(Icons.Default.Category, Brand.Pink, "Alt kategoriler", "Kanal, film ve dizi gruplama biçimi, yeni vizyon / son eklenenler",
                onClick = { vm.navigate(Screen.Settings(SettingsPage.GROUPING)) })
            RowDivider()
            SettingRow(Icons.Default.Reorder, Brand.Cyan, "Listeleri düzenle", "Kategorilere göre grupları sırala, gizle, kilitle",
                onClick = { vm.navigate(Screen.Settings(SettingsPage.LISTS)) })
            RowDivider()
            SettingRow(Icons.Default.People, Brand.Violet, "Kullanıcılar", "${vm.profiles.size} kayıtlı liste",
                onClick = { vm.navigate(Screen.Settings(SettingsPage.PROFILES)) })
        }

        CardTitle("Güvenlik ve bağlantı")
        SettingsCard {
            SettingRow(Icons.Default.ChildCare, Brand.Green, "Ebeveyn denetimi",
                if (vm.parentalOn) "Açık · ${vm.lockedGroups.size} kilitli grup" + (if (vm.autoLockAdult) " + yetişkin içerik" else "") else "Kapalı",
                onClick = { vm.openParental() })
            RowDivider()
            SettingRow(Icons.Default.Security, Brand.Blue, if (BuildConfig.FULL_BUILD) "Bağlantı ve VPN" else "Bağlantı ve DNS",
                if (BuildConfig.FULL_BUILD) "VPN: ${vpnStatusText(vm.vpn)} · DNS: $dnsName" else "DNS: $dnsName",
                onClick = { vm.navigate(Screen.Settings(SettingsPage.NETWORK)) })
        }

        CardTitle("Diğer")
        SettingsCard {
            SettingRow(Icons.Default.Gavel, Brand.Orange, "Yasal / Legal",
                "Sorumluluk reddi, koşullar, gizlilik (TR/EN)",
                onClick = { vm.navigate(Screen.Settings(SettingsPage.LEGAL)) })
            val adAct = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
            if (BuildConfig.ADS_ENABLED && adAct != null && Ads.privacyOptionsRequired(adAct)) {
                RowDivider()
                SettingRow(Icons.Default.PrivacyTip, Brand.Blue, "Reklam gizlilik seçenekleri",
                    "Reklam onayı tercihlerinizi değiştirin",
                    onClick = { Ads.showPrivacyOptions(adAct) })
            }
            RowDivider()
            SettingRow(Icons.Default.Info, Brand.TextDim, "Hakkında", "Sürüm ${BuildConfig.VERSION_NAME}",
                onClick = { vm.navigate(Screen.Settings(SettingsPage.ABOUT)) })
        }
    }
}

// ---------------------------------------------------------------- Oynatma

@Composable
private fun SettingsPlayer(vm: SmsplayersViewModel) {
    SettingsScaffold(vm, "Oynatma", "Oynatıcı ve açılış davranışı") {
        SettingsCard {
            ToggleRow(Icons.Default.Schedule, Brand.Orange, "Saati göster", "Ekranların üst ortasında küçük saat", vm.showClock) { vm.changeShowClock(it) }
            RowDivider()
            ToggleRow(Icons.Default.Speed, Brand.Green, "İnternet hızını göster", "Oynatıcıda anlık indirme hızı (Mbps)", vm.showSpeed) { vm.changeShowSpeed(it) }
            RowDivider()
            ToggleRow(Icons.Default.History, Brand.Violet, "Son izlenenleri geri yükle", "Açılışta kaldığınız kanallar hazır olur", vm.restoreLast) { vm.changeRestoreLast(it) }
            RowDivider()
            ToggleRow(Icons.Default.AccountCircle, Brand.Cyan, "Son kullanıcıyla otomatik giriş", "Kapalıysa açılışta kullanıcı seçim ekranı gelir", vm.autoLogin) { vm.changeAutoLogin(it) }
        }
        CardTitle("Görüntü oranı")
        SettingsCard {
            ChipChoice(
                listOf(RESIZE_FIT to "Sığdır", RESIZE_FILL to "Ekranı doldur", RESIZE_ZOOM to "Yakınlaştır"),
                vm.resizeMode
            ) { vm.changeResizeMode(it) }
        }
        CardTitle("Varsayılan ekran sayısı (canlı kanallar)")
        SettingsCard {
            TileCountRow(vm, Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        if (vm.isTv) {
        CardTitle("Android TV / kumanda")
        SettingsCard {
            ToggleRow(
                Icons.Default.Tv, Brand.Orange, "Kalın odak çerçevesi",
                "Kumanda ile gezerken seçili satır daha belirgin olur",
                vm.tvLargeFocus
            ) { vm.changeTvLargeFocus(it) }
            RowDivider()
            ToggleRow(
                Icons.Default.FormatLineSpacing, Brand.Cyan, "Rahat satır aralığı",
                "TV ekranında liste satırlarını biraz büyütür",
                vm.tvComfortableRows
            ) { vm.changeTvComfortableRows(it) }
            RowDivider()
            ToggleRow(
                Icons.Default.CropLandscape, Brand.Violet, "Canlıda tek ekran (TV)",
                "TV’de çoklu ızgara yerine tek kanal; kumanda ile daha kolay",
                vm.tvSingleLive
            ) { vm.changeTvSingleLive(it) }
        }
        }
    }
}

// ---------------------------------------------------------------- Alt kategoriler

@Composable
private fun SettingsGrouping(vm: SmsplayersViewModel) {
    val o = vm.groupOptions
    SettingsScaffold(vm, "Alt kategoriler", "Gruplama biçimi ve özel listeler") {
        CardTitle("Kanallar")
        SettingsCard {
            ChipChoice(
                listOf(GroupMode.AUTO to "Ülke › tür", GroupMode.PLAYLIST to "Listedeki gruplar", GroupMode.ALPHA to "A–Z"),
                o.live
            ) { vm.changeGroupOptions(o.copy(live = it)) }
        }

        CardTitle("Filmler")
        SettingsCard {
            ChipChoice(
                buildList<Pair<GroupMode, String>> {
                    add(GroupMode.AUTO to "Yıla göre")
                    add(GroupMode.PLAYLIST to "Listedeki türler")
                    add(GroupMode.ALPHA to "A–Z")
                    if (BuildConfig.FULL_BUILD) add(GroupMode.PLATFORM to "Platforma göre")
                },
                o.movies
            ) { vm.changeGroupOptions(o.copy(movies = it)) }
            RowDivider()
            ToggleRow(
                Icons.Default.NewReleases, Brand.Pink, "“Yeni vizyon” grubu",
                "Bu yılın filmleri, en yeniler üstte", o.moviesNew
            ) { vm.changeGroupOptions(o.copy(moviesNew = it)) }
            RowDivider()
            ToggleRow(
                Icons.Default.History, Brand.Cyan, "“Son eklenenler” grubu",
                "Listeye en son eklenen filmler", o.moviesRecent
            ) { vm.changeGroupOptions(o.copy(moviesRecent = it)) }
        }

        CardTitle("Diziler")
        SettingsCard {
            ChipChoice(
                buildList<Pair<GroupMode, String>> {
                    add(GroupMode.AUTO to "A–Z")
                    add(GroupMode.PLAYLIST to "Listedeki gruplar")
                    if (BuildConfig.FULL_BUILD) add(GroupMode.PLATFORM to "Platforma göre")
                },
                o.series
            ) { vm.changeGroupOptions(o.copy(series = it)) }
            RowDivider()
            ToggleRow(
                Icons.Default.History, Brand.Cyan, "“Son eklenenler” grubu",
                "Listeye en son eklenen diziler", o.seriesRecent
            ) { vm.changeGroupOptions(o.copy(seriesRecent = it)) }
        }

        Text(
            "“Listedeki gruplar”, sağlayıcınızın verdiği grup adlarını olduğu gibi kullanır. " +
                "“Son eklenenler”, adreslerdeki içerik numarasına (yoksa listedeki sıraya) göre belirlenir; " +
                "“Yeni vizyon” ise film adındaki yıla bakar. Değişiklik listeyi yeniden indirmeden hemen uygulanır.",
            Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------- Bağlantı ve VPN

@Composable
private fun SettingsNetwork(vm: SmsplayersViewModel) {
    val n = vm.net
    var customUa by remember(n.customUa) { mutableStateOf(n.customUa) }
    var host by remember(n.proxyHost) { mutableStateOf(n.proxyHost) }
    var port by remember(n.proxyPort) { mutableStateOf(if (n.proxyPort > 0) n.proxyPort.toString() else "") }
    var user by remember(n.proxyUser) { mutableStateOf(n.proxyUser) }
    var pass by remember(n.proxyPass) { mutableStateOf(n.proxyPass) }

    SettingsScaffold(vm, if (BuildConfig.FULL_BUILD) "Bağlantı ve VPN" else "Bağlantı ve DNS", "Kanallar açılmıyorsa önce buradaki ayarları deneyin") {
        if (BuildConfig.FULL_BUILD) {
            SettingsCard { Box(Modifier.padding(10.dp)) { VpnSection(vm) } }
        }

        CardTitle("DNS ve oynatıcı kimliği")
        SettingsCard {
            SettingRow(Icons.Default.Dns, Brand.Cyan, "Güvenli DNS (DNS-over-HTTPS)",
                "DNS sorgularınızı şifreler (DNS-over-HTTPS). Sorun olursa kendiliğinden sistem DNS'ine döner.")
            ChipChoice(
                listOf(
                    NetSettings.DNS_CLOUDFLARE to "Cloudflare",
                    NetSettings.DNS_GOOGLE to "Google",
                    NetSettings.DNS_ADGUARD to "AdGuard",
                    NetSettings.DNS_SYSTEM to "Sistem (varsayılan)"
                ),
                n.dns
            ) { vm.updateNet(n.copy(dns = it)) }
            RowDivider()
            SettingRow(Icons.Default.Fingerprint, Brand.Orange, "Oynatıcı kimliği (User-Agent)",
                "Bazı sunucular belirli bir istemci kimliği bekler. Varsayılan olarak uygulamanın kendi kimliği kullanılır. Listedeki kanal başlıkları her zaman uygulanır.")
            ChipChoice(
                buildList {
                    add(NetSettings.UA_MODE_APP to if (BuildConfig.FULL_BUILD) "Varsayılan (önerilen)" else "Varsayılan")
                    if (BuildConfig.FULL_BUILD) {
                        add(NetSettings.UA_MODE_VLC to "VLC uyumlu")
                        add(NetSettings.UA_MODE_BROWSER to "Tarayıcı")
                    }
                    add(NetSettings.UA_MODE_CUSTOM to "Özel")
                },
                if (BuildConfig.FULL_BUILD || n.uaMode == NetSettings.UA_MODE_CUSTOM) n.uaMode else NetSettings.UA_MODE_APP
            ) { vm.updateNet(n.copy(uaMode = it)) }
            if (n.uaMode == NetSettings.UA_MODE_CUSTOM) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customUa, onValueChange = { customUa = it }, singleLine = true,
                        label = { Text("User-Agent") }, modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { vm.updateNet(n.copy(customUa = customUa)) }) { Text("Kaydet") }
                }
            }
        }

        CardTitle("Proxy (isteğe bağlı)")
        SettingsCard {
            SettingRow(Icons.Default.Router, Brand.Violet, "Proxy sunucusu",
                "Kendi HTTP / SOCKS5 sunucunuz varsa liste ve yayınlar onun üzerinden geçer.")
            ChipChoice(
                listOf(NetSettings.PROXY_NONE to "Kapalı", NetSettings.PROXY_HTTP to "HTTP", NetSettings.PROXY_SOCKS to "SOCKS5"),
                n.proxyType
            ) { vm.updateNet(n.copy(proxyType = it)) }
            if (n.proxyType != NetSettings.PROXY_NONE) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Row {
                        OutlinedTextField(host, { host = it.trim() }, label = { Text("Sunucu") }, singleLine = true, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        OutlinedTextField(
                            port, { port = it.filter { c -> c.isDigit() }.take(5) }, label = { Text("Port") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.width(110.dp)
                        )
                    }
                    if (n.proxyType == NetSettings.PROXY_HTTP) {
                        Spacer(Modifier.height(6.dp))
                        Row {
                            OutlinedTextField(user, { user = it }, label = { Text("Kullanıcı (ops.)") }, singleLine = true, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                pass, { pass = it }, label = { Text("Şifre") }, singleLine = true,
                                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        vm.updateNet(n.copy(proxyHost = host, proxyPort = port.toIntOrNull() ?: 0, proxyUser = user, proxyPass = pass))
                    }) { Text("Proxy'yi kaydet") }
                }
            }
        }

        CardTitle("Test")
        SettingsCard {
            SettingRow(Icons.Default.NetworkCheck, Brand.Green, "Bağlantıyı test et",
                "Görünen IP / ülke ve liste sunucusuna erişim",
                onClick = { vm.testConnection() }) {
                if (vm.testing) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.PlayArrow, null)
            }
            vm.testResult?.let {
                Text(it, Modifier.padding(start = 64.dp, end = 12.dp, bottom = 10.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(
            "Not: Yayın sunucusu IP adresine göre ülke kısıtlaması yapıyorsa hiçbir DNS/User-Agent ayarı yetmez; " +
                "o kanallar için o ülkede sunucusu olan bir VPN gerekir.",
            Modifier.padding(top = 12.dp, start = 6.dp, end = 6.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------- Ebeveyn denetimi

@Composable
private fun SettingsParental(vm: SmsplayersViewModel) {
    var newPin by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }

    SettingsScaffold(vm, "Ebeveyn denetimi", "Çocuklar için uygun olmayan grupları PIN ile kilitleyin") {
        if (!vm.parentalOn) {
            SettingsCard {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Default.ChildCare, Brand.Green, 48.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(
                            "Bir PIN oluşturduğunuzda yetişkin içerikli gruplar otomatik kilitlenir; dilediğiniz diğer grupları da " +
                                "“Listeleri düzenle” bölümünden kilitleyebilirsiniz.",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { newPin = true }) {
                        Icon(Icons.Default.Lock, null); Spacer(Modifier.width(8.dp)); Text("PIN oluştur ve etkinleştir")
                    }
                }
            }
        } else {
            SettingsCard {
                ToggleRow(Icons.Default.Block, Brand.Red, "Yetişkin içeriği otomatik kilitle",
                    "Adında XXX, 18+, Adult, Yetişkin vb. geçen gruplar", vm.autoLockAdult) { vm.changeAutoLockAdult(it) }
                RowDivider()
                ToggleRow(Icons.Default.VisibilityOff, Brand.Violet, "Kilitli grupları tamamen gizle",
                    "Kapalıysa görünür ama açarken PIN sorulur", vm.hideLocked) { vm.changeHideLocked(it) }
                RowDivider()
                ToggleRow(Icons.Default.SettingsApplications, Brand.Orange, "Ayarları PIN ile koru",
                    "Ayarlar açılırken PIN sorulur", vm.protectSettings) { vm.changeProtectSettings(it) }
            }
            CardTitle("Gruplar")
            SettingsCard {
                SettingRow(Icons.Default.Lock, Brand.Amber, "Kilitli grupları seç",
                    "${vm.lockedGroups.size} grup elle kilitlendi",
                    onClick = { vm.navigate(Screen.Settings(SettingsPage.LISTS)) })
                RowDivider()
                SettingRow(Icons.Default.Autorenew, Brand.Cyan, "Kilitleri yeniden etkinleştir",
                    if (vm.unlocked.isEmpty()) "Şu an açılmış kilit yok" else "${vm.unlocked.size} grup bu oturumda açıldı",
                    onClick = { vm.relock() })
            }
            CardTitle("PIN")
            SettingsCard {
                SettingRow(Icons.Default.VpnKey, Brand.Blue, "PIN'i değiştir", null, onClick = { newPin = true })
                RowDivider()
                SettingRow(Icons.Default.LockOpen, Brand.Red, "Ebeveyn denetimini kapat", "PIN silinir, tüm kilitler kalkar",
                    onClick = { confirmOff = true })
            }
        }
    }

    if (newPin) NewPinDialog(onSet = { vm.setPin(it); newPin = false }, onDismiss = { newPin = false })
    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Ebeveyn denetimi kapatılsın mı?") },
            text = { Text("PIN silinir ve kilitli gruplar herkes tarafından açılabilir.") },
            confirmButton = { TextButton(onClick = { confirmOff = false; vm.removePin() }) { Text("Kapat") } },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Vazgeç") } }
        )
    }
}

// ---------------------------------------------------------------- Listeleri düzenle

@Composable
private fun SettingsLists(vm: SmsplayersViewModel) {
    var kind by remember { mutableStateOf(ContentType.LIVE) }
    val sec = vm.sections
    val fk = vm.filterKey
    val groups = remember(sec, fk, kind) { vm.orderedGroups(kind) }

    SettingsScaffold(vm, "Listeleri düzenle", "Kategorilere göre grupları sırala, gizle ve kilitle", scroll = false) {
        if (vm.channels.isEmpty()) {
            SettingsCard {
                Text("Önce bir kullanıcıyla giriş yaparak listenizi açın.", Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
        ChipChoice(
            listOf(ContentType.LIVE to "Kanallar", ContentType.MOVIE to "Filmler", ContentType.SERIES to "Diziler"),
            kind
        ) { kind = it }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(onClick = { vm.sortGroupsAlphabetically(kind) }, label = { Text("A→Z sırala") },
                leadingIcon = { Icon(Icons.Default.SortByAlpha, null, Modifier.size(18.dp)) })
            AssistChip(onClick = { vm.resetGroupOrder(kind) }, label = { Text("Varsayılan sıra") },
                leadingIcon = { Icon(Icons.Default.Restore, null, Modifier.size(18.dp)) })
            AssistChip(onClick = { vm.showAllGroups(kind) }, label = { Text("Tümünü göster") },
                leadingIcon = { Icon(Icons.Default.Visibility, null, Modifier.size(18.dp)) })
        }
        if (!vm.parentalOn) {
            Text(
                "Grup kilitlemek için önce Ebeveyn denetimi'nden PIN oluşturun.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 12.dp)
        ) {
            LazyColumn(contentPadding = PaddingValues(6.dp)) {
                items(groups, key = { it.name }) { g ->
                    val hidden = vm.isHidden(kind, g.name)
                    val adult = vm.parentalOn && vm.autoLockAdult && Parental.isAdult(g.name)
                    val locked = vm.isManuallyLocked(kind, g.name) || adult
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.background(Color.Transparent)) { GroupBadge(g) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                g.name, maxLines = 1, fontWeight = FontWeight.Medium,
                                color = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                buildString {
                                    append("${g.count} içerik")
                                    if (hidden) append(" · gizli")
                                    if (adult) append(" · 18+ otomatik kilit")
                                },
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                            )
                        }
                        IconButton(onClick = { vm.toggleHidden(kind, g.name) }, Modifier.size(40.dp)) {
                            Icon(
                                if (hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                if (hidden) "Göster" else "Gizle",
                                tint = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant else Brand.Cyan
                            )
                        }
                        IconButton(
                            onClick = { vm.toggleLock(kind, g.name) },
                            enabled = vm.parentalOn && !adult,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                                if (locked) "Kilidi kaldır" else "Kilitle",
                                tint = if (locked) Brand.Amber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { vm.moveGroup(kind, g.name, -1) }, Modifier.size(40.dp)) {
                            Icon(Icons.Default.KeyboardArrowUp, "Yukarı taşı")
                        }
                        IconButton(onClick = { vm.moveGroup(kind, g.name, +1) }, Modifier.size(40.dp)) {
                            Icon(Icons.Default.KeyboardArrowDown, "Aşağı taşı")
                        }
                    }
                }
            }
        }
        }
    }
}

// ---------------------------------------------------------------- Kullanıcılar

@Composable
private fun SettingsProfiles(vm: SmsplayersViewModel) {
    var editing by remember { mutableStateOf<Profile?>(null) }
    var creating by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }

    SettingsScaffold(vm, "Kullanıcılar", "Her kullanıcı kendi liste adresini, grup düzenini ve son izlenenlerini saklar") {
        SettingsCard {
            vm.profiles.forEachIndexed { i, p ->
                if (i > 0) RowDivider()
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { editing = p }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileAvatar(p.name, p.color, 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.Medium)
                        Text(p.host.ifBlank { p.url }, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    if (vm.current?.id == p.id) {
                        AssistChip(onClick = {}, label = { Text("Aktif") },
                            leadingIcon = { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) })
                    } else {
                        TextButton(onClick = { vm.open(p) }) { Text("Aç") }
                    }
                    Icon(Icons.Default.Edit, "Düzenle", Modifier.padding(start = 6.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (vm.profiles.isNotEmpty()) RowDivider()
            SettingRow(Icons.Default.PersonAdd, Brand.Orange, "Kullanıcı ekle", "Yeni bir M3U liste adresi kaydedin",
                onClick = { creating = true })
        }

        CardTitle("Veriler")
        SettingsCard {
            SettingRow(Icons.Default.DeleteForever, Brand.Red, "Tüm verileri sil",
                "Kullanıcılar, favoriler, ayarlar, PIN ve VPN yapılandırması bu cihazdan silinir",
                onClick = { vm.withPin("Tüm veriler silinecek") { confirmWipe = true } })
        }
    }

    if (creating) {
        ProfileEditorDialog(
            initial = null, defaultColor = vm.nextColor(),
            onDismiss = { creating = false },
            onSave = { p, open -> creating = false; vm.saveProfile(p); if (open) vm.open(p) }
        )
    }
    editing?.let { e ->
        ProfileEditorDialog(
            initial = e, defaultColor = e.color,
            onDismiss = { editing = null },
            onSave = { p, open -> editing = null; vm.saveProfile(p); if (open) vm.open(p) },
            onDelete = { p -> editing = null; vm.deleteProfile(p) }
        )
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Tüm veriler silinsin mi?") },
            text = { Text("Bu işlem geri alınamaz.") },
            confirmButton = { TextButton(onClick = { confirmWipe = false; vm.deleteAllData() }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Vazgeç") } }
        )
    }
}

// ---------------------------------------------------------------- Hakkında

@Composable
private fun SettingsAbout(vm: SmsplayersViewModel) {
    SettingsScaffold(vm, "Hakkında") {
        SettingsCard {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                AppLogo(64.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("SMSplayers", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Sürüm ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "Uygulama içerik sağlamaz, yalnızca sizin eklediğiniz listeleri oynatır. " +
                    "Yalnızca izleme hakkınız olan listeleri kullanın.",
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (vm.updater.supported) {
            CardTitle("Güncelleme")
            UpdateSettingsCard(vm.updater)
        }
    }
}

/** Hakkında sayfasındaki güncelleme kartı (yalnızca tam/APK sürüm). */
@Composable
private fun UpdateSettingsCard(u: UpdateController) {
    val busy = u.state == UpdateState.CHECKING || u.state == UpdateState.DOWNLOADING
    val ready = u.state == UpdateState.AVAILABLE || u.state == UpdateState.READY
    val title: String
    val subtitle: String?
    when {
        !u.configured -> { title = "Güncelleme deposu ayarlanmamış"; subtitle = "gradle.properties içine UPDATE_REPO=kullanici/depo yazın" }
        u.state == UpdateState.CHECKING -> { title = "Denetleniyor…"; subtitle = null }
        u.state == UpdateState.DOWNLOADING -> { title = "İndiriliyor… %${(u.progress * 100).toInt()}"; subtitle = null }
        ready -> { title = "Yeni sürüm: ${u.info?.versionName.orEmpty()}"; subtitle = "Dokunun: ayrıntılar ve güncelleme" }
        u.state == UpdateState.UP_TO_DATE -> { title = "Uygulama güncel"; subtitle = "Sürüm ${BuildConfig.VERSION_NAME}" }
        u.state == UpdateState.ERROR -> { title = "Güncelleme denetlenemedi"; subtitle = u.message }
        else -> { title = "Güncellemeleri denetle"; subtitle = "GitHub yayınlarından en son sürüme bakılır" }
    }
    val click: (() -> Unit)? = when {
        !u.configured || busy -> null
        ready -> ({ u.showDialog() })
        else -> ({ u.checkNow() })
    }
    val spinner: (@Composable () -> Unit)? =
        if (busy) ({ CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }) else null
    SettingsCard {
        SettingRow(Icons.Default.SystemUpdate, Brand.Green, title, subtitle, onClick = click, trailing = spinner)
        RowDivider()
        ToggleRow(
            Icons.Default.Autorenew, Brand.Cyan, "Açılışta otomatik denetle",
            "GitHub'a günde en fazla bir kez bağlanılır", u.autoCheck, enabled = u.configured
        ) { u.changeAutoCheck(it) }
    }
}

@Composable
private fun SettingsLegal(vm: SmsplayersViewModel) {
    val scroll = rememberScrollState()
    SettingsScaffold(vm, "Yasal / Legal", scroll = false) {
        SettingsCard {
            Column(Modifier.padding(14.dp).dpadScroll(scroll).verticalScroll(scroll)) {
                Text(Legal.disclaimerTitle + " / " + Legal.disclaimerTitleEn,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(Legal.disclaimerFull, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp)
                Spacer(Modifier.height(12.dp))
                Text(Legal.disclaimerFullEn, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(Modifier.height(24.dp))
                Text(Legal.tosTitle + " / " + Legal.tosTitleEn,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(Legal.tosFull, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp)
                Spacer(Modifier.height(12.dp))
                Text(Legal.tosFullEn, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(Modifier.height(24.dp))
                Text(Legal.privacyTitle + " / " + Legal.privacyTitleEn,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(Legal.privacyFull, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp)
                Spacer(Modifier.height(12.dp))
                Text(Legal.privacyFullEn, style = MaterialTheme.typography.bodySmall, lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(Modifier.height(16.dp))
                Text(
                    "Kabul sürümü / Accepted version: ${Legal.TOS_VERSION}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
