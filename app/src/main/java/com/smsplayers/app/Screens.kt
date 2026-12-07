package com.smsplayers.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import android.app.UiModeManager
import android.content.Context
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
// PaddingValues via layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------- Ortak parçalar

/** Ekranın üst ortasında, dikkat dağıtmayan küçük dijital saat. */
@Composable
fun Clock(modifier: Modifier = Modifier, color: Color = LocalContentColor.current.copy(alpha = 0.7f)) {
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var text by remember { mutableStateOf(fmt.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            text = fmt.format(Date(now))
            delay(60_000 - now % 60_000 + 20)
        }
    }
    Text(text, modifier, color = color, fontSize = 14.sp)
}

val LocalShowClock = compositionLocalOf { true }

/**
 * Üst çubuk: solda geri, ortada saat. Sağ üstte artık ayar düğmesi yok — ayarlar sağ alttadır.
 * clockAtTop: saati çubuğun en üstüne yaslar (oynatma ekranında).
 */
@Composable
fun TopBar(onBack: (() -> Unit)?, clockAtTop: Boolean = false) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().height(48.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack, Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri")
            }
        }
        if (LocalShowClock.current) {
            Clock(if (clockAtTop) Modifier.align(Alignment.TopCenter).padding(top = 14.dp) else Modifier.align(Alignment.Center))
        }
    }
}

/** Sağ alt köşedeki ayarlar düğmesi (tüm ekranlarda aynı yerde). */
@Composable
fun SettingsFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.focusRing(interaction, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        interactionSource = interaction
    ) { Icon(Icons.Default.Settings, "Ayarlar") }
}

@Composable
fun TileCountRow(vm: SmsplayersViewModel, modifier: Modifier = Modifier) {
    LazyRow(modifier, verticalAlignment = Alignment.CenterVertically) {
        item { Text("Ekran:", Modifier.padding(end = 8.dp), fontSize = 13.sp) }
        items((1..MAX_TILES).toList()) { n ->
            FilterChip(vm.tileCount == n, { vm.updateTileCount(n) }, { Text("$n") })
            Spacer(Modifier.width(6.dp))
        }
    }
}

/** Grup satırının solundaki rozet: platform logosu rengi ya da klasör simgesi. */
@Composable
fun GroupBadge(info: GroupInfo?, fallback: ImageVector = Icons.Default.Folder) {
    val p = info?.platform
    if (p != null) TextBadge(p.short, Color(p.color)) else IconBadge(fallback, Brand.Blue)
}

// ---------------------------------------------------------------- 2) Kategoriler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryCard(
    title: String, count: String, icon: ImageVector, colors: List<Color>, enabled: Boolean,
    modifier: Modifier, focusRequester: FocusRequester? = null, onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(20.dp)
    Surface(
        onClick = onClick, enabled = enabled, shape = shape,
        color = if (focused) Brand.Select.copy(alpha = 0.85f) else Brand.Glass,
        border = BorderStroke(1.dp, if (focused) Brand.Select else Brand.GlassBorder),
        interactionSource = interaction,
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusRing(interaction, shape)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(colors)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, Modifier.size(24.dp), tint = Color.White) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(count, fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

/** Hızlı erişim yuvası: izleyicinin seçtiği favori kanal ya da "Kanal ekle". Uzun basış: değiştir / kaldır. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinSlot(ch: Channel?, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.height(80.dp).clip(shape)
            .background(if (focused) Brand.Select.copy(alpha = 0.85f) else Brand.Glass)
            .border(1.dp, if (focused) Brand.Select else Brand.GlassBorder, shape)
            .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLong)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (ch == null) {
            Icon(Icons.Default.Add, null, Modifier.size(22.dp), tint = Color.White.copy(alpha = 0.7f))
            Text("Kanal ekle", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
        } else {
            if (ch.logo != null) AsyncImage(ch.logo, null, Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)))
            else Icon(Icons.Default.LiveTv, null, Modifier.size(24.dp), tint = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(
                ch.name.substringAfter(": ", ch.name), fontSize = 11.sp, color = Color.White, maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 13.sp
            )
        }
    }
}

@Composable
fun HomeScreen(vm: SmsplayersViewModel) {
    val sec = vm.sections
    val fk = vm.filterKey
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val hasRecent = vm.tiles.any { it != null }
    val counts = remember(sec, fk) {
        Triple(vm.entriesOf(ContentType.LIVE).size, vm.entriesOf(ContentType.MOVIE).size, vm.entriesOf(ContentType.SERIES).size)
    }
    val liveCount = if (counts.first == 0) "Listede yok" else "${counts.first} kanal"
    val movieCount = if (counts.second == 0) "Listede yok" else "${counts.second} film"
    val seriesCount = if (counts.third == 0) "Listede yok" else "${counts.third} dizi"
    val p = vm.current
    // TV: ilk (kullanılabilir) karta başlangıç odağı; yoksa ilk OK basışı sadece odağı kurar
    val firstFocus = remember { FocusRequester() }
    val firstEnabled = when {
        counts.first > 0 -> 0
        counts.second > 0 -> 1
        counts.third > 0 -> 2
        else -> -1
    }
    LaunchedEffect(firstEnabled) {
        if (vm.isTv && firstEnabled >= 0) firstFocus.requestFocusWhenReady()
    }

    Column(Modifier.fillMaxSize().background(Brand.background).brandGlow()) {
        TopBar(onBack = { vm.back() })
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (p != null) {
                ProfileAvatar(p.name, p.color, 44.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column {
                Text(
                    if (p != null) "Merhaba, ${p.name}" else "Merhaba",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                )
                Text("Ne izlemek istersiniz?", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val live = listOf(Brand.Orange, Brand.Pink)
        val movie = listOf(Brand.Violet, Brand.Blue)
        val series = listOf(Brand.Cyan, Brand.Green)
        var pinMenu by remember { mutableStateOf<Int?>(null) }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (landscape) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val m = Modifier.weight(1f)
                    CategoryCard("Kanallar", liveCount, Icons.Default.LiveTv, live, counts.first > 0, m, focusRequester = if (firstEnabled == 0) firstFocus else null) { vm.openCategory(ContentType.LIVE) }
                    CategoryCard("Filmler", movieCount, Icons.Default.Movie, movie, counts.second > 0, m, focusRequester = if (firstEnabled == 1) firstFocus else null) { vm.openCategory(ContentType.MOVIE) }
                    CategoryCard("Diziler", seriesCount, Icons.Default.VideoLibrary, series, counts.third > 0, m, focusRequester = if (firstEnabled == 2) firstFocus else null) { vm.openCategory(ContentType.SERIES) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val m = Modifier.fillMaxWidth()
                    CategoryCard("Kanallar", liveCount, Icons.Default.LiveTv, live, counts.first > 0, m, focusRequester = if (firstEnabled == 0) firstFocus else null) { vm.openCategory(ContentType.LIVE) }
                    CategoryCard("Filmler", movieCount, Icons.Default.Movie, movie, counts.second > 0, m, focusRequester = if (firstEnabled == 1) firstFocus else null) { vm.openCategory(ContentType.MOVIE) }
                    CategoryCard("Diziler", seriesCount, Icons.Default.VideoLibrary, series, counts.third > 0, m, focusRequester = if (firstEnabled == 2) firstFocus else null) { vm.openCategory(ContentType.SERIES) }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text("Favori kanallarım", fontSize = 13.sp, color = Brand.TextDim, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in 0 until 5) {
                    val ch = vm.pins[i]
                    PinSlot(
                        ch, Modifier.weight(1f),
                        onClick = { if (ch == null) vm.startPinPick(i) else vm.playPinned(i) },
                        onLong = { pinMenu = i }
                    )
                }
            }
        }
        pinMenu?.let { i ->
            AlertDialog(
                onDismissRequest = { pinMenu = null },
                title = { Text(vm.pins[i]?.name ?: "Boş yuva", maxLines = 1) },
                text = { Text("Hızlı erişimdeki bu yuva için ne yapılsın?") },
                confirmButton = { TextButton(onClick = { pinMenu = null; vm.startPinPick(i) }) { Text("Değiştir") } },
                dismissButton = {
                    if (vm.pins[i] != null) TextButton(onClick = { vm.unpin(i); pinMenu = null }) { Text("Kaldır") }
                    else TextButton(onClick = { pinMenu = null }) { Text("Kapat") }
                }
            )
        }
        // Alt çubuk: solda kullanıcı değiştir, sağ altta ayarlar
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { vm.logout() }) {
                Icon(Icons.Default.SwapHoriz, null)
                Spacer(Modifier.width(6.dp))
                Text("Kullanıcı değiştir")
            }
            Spacer(Modifier.weight(1f))
            if (hasRecent) {
                FilledTonalButton(onClick = { vm.navigate(Screen.Player) }) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Devam et")
                }
                Spacer(Modifier.width(12.dp))
            }
            SettingsFab(onClick = { vm.openSettings() })
        }
    }
}

// ---------------------------------------------------------------- 3) Liste (kanallar / filmler / diziler)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    title: String,
    entries: List<Entry>,
    state: BrowseState,
    vm: SmsplayersViewModel,
    nowMs: Long,
    onPick: (Entry) -> Unit
) {
    val context = LocalContext.current
    val isTv = remember {
        (context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager).currentModeType ==
            Configuration.UI_MODE_TYPE_TELEVISION
    }
    val hasFav = remember(entries) { entries.any { it.channel != null } }
    val shown = remember(entries, state.query, state.onlyFav, vm.favorites) {
        entries.filter { e ->
            (!state.onlyFav || (e.channel?.url ?: "") in vm.favorites) &&
                (state.query.isBlank() || e.title.contains(state.query, ignoreCase = true))
        }
    }

    var searchOpen by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var headerSel by remember { mutableIntStateOf(0) }
    val okLong = remember { booleanArrayOf(false) }
    var menuEntry by remember { mutableStateOf<Entry?>(null) }
    val listFocus = remember { FocusRequester() }

    LaunchedEffect(shown.size) {
        if (state.focusedIndex >= shown.size) state.focusedIndex = (shown.size - 1).coerceAtLeast(0)
    }
    LaunchedEffect(searchOpen) {
        if (!searchOpen) listFocus.requestFocusWhenReady()
    }
    LaunchedEffect(state.focusedIndex, shown.size, searchOpen) {
        if (searchOpen || !isTv || state.focusedIndex < 0) return@LaunchedEffect
        try {
            val vis = state.listState.layoutInfo.visibleItemsInfo
            val first = vis.firstOrNull()?.index ?: 0
            val last = vis.lastOrNull()?.index ?: 0
            val idx = state.focusedIndex.coerceIn(0, (shown.size - 1).coerceAtLeast(0))
            if (idx <= first) state.listState.scrollToItem((idx - 1).coerceAtLeast(0))
            else if (idx >= last - 1) state.listState.scrollToItem((idx - (last - first) + 2).coerceAtLeast(0))
        } catch (_: Exception) { }
    }

    fun toggleSearch() {
        searchOpen = !searchOpen
        if (!searchOpen) state.query = ""
    }

    fun activate() {
        val idx = state.focusedIndex
        if (idx >= 0) {
            if (idx in shown.indices) {
                vm.setQueue(shown.mapNotNull { it.channel })
                onPick(shown[idx])
            }
        } else if (headerSel == 0) toggleSearch() else state.onlyFav = !state.onlyFav
    }

    fun openMenuFor(index: Int) {
        if (index in shown.indices) menuEntry = shown[index]
    }
    BackHandler { vm.back() }
    BackHandler(enabled = searchOpen) { toggleSearch() }

    Column(
        Modifier
            .fillMaxSize()
            .focusRequester(listFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                // Arama kutusuna yazılırken tuşlar kutuya gider
                if (searchOpen && searchFocused) return@onPreviewKeyEvent false
                val idx = state.focusedIndex
                when (ev.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        // Kısa basış: aç/oynat. Uzun basış: seçenek menüsü (oynat / favori / geri)
                        when (ev.type) {
                            KeyEventType.KeyDown -> {
                                if (ev.nativeKeyEvent.repeatCount == 0) okLong[0] = false
                                else if (!okLong[0]) { okLong[0] = true; if (idx >= 0) openMenuFor(idx) }
                            }
                            KeyEventType.KeyUp -> { if (!okLong[0]) activate(); okLong[0] = false }
                            else -> {}
                        }
                        true
                    }
                    else -> {
                        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (ev.key) {
                            Key.DirectionLeft -> { if (idx < 0 && headerSel > 0) headerSel-- else vm.back(); true }
                            Key.DirectionRight -> { if (idx < 0 && hasFav && headerSel < 1) headerSel++; true }
                            Key.DirectionUp -> { if (idx > -1) state.focusedIndex = idx - 1; true }
                            Key.DirectionDown -> { if (idx < shown.lastIndex) state.focusedIndex = idx + 1; true }
                            Key.Search -> { toggleSearch(); true }
                            Key.Menu -> { if (idx >= 0) openMenuFor(idx); true }
                            else -> false
                        }
                    }
                }
            }
    ) {
        // Üst çubuk: sol üst arama ikonu + geri + başlık
        val searchFocus = remember { FocusRequester() }
        LaunchedEffect(searchOpen) {
            if (searchOpen) {
                try { searchFocus.requestFocus() } catch (_: Exception) {}
            }
        }
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri")
                }
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
            if (LocalShowClock.current) {
                Clock(Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
            }
        }

        // Arama ve favoriler: başlığın altında; kumandada listenin en üstünden yukarı tuşuyla ulaşılır
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeaderChip(
                if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                if (searchOpen) "Aramayı kapat" else "Ara",
                selected = searchOpen,
                focused = isTv && state.focusedIndex < 0 && headerSel == 0
            ) { toggleSearch() }
            if (hasFav) {
                HeaderChip(
                    if (state.onlyFav) Icons.Default.Star else Icons.Default.StarBorder,
                    "Favoriler",
                    selected = state.onlyFav,
                    focused = isTv && state.focusedIndex < 0 && headerSel == 1
                ) { state.onlyFav = !state.onlyFav }
            }
            Spacer(Modifier.weight(1f))
            Text("${shown.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (searchOpen) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { state.query = it },
                placeholder = { Text("Kanal / film / dizi ara…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Brand.Orange) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { state.query = "" }) {
                            Icon(Icons.Default.Clear, "Temizle")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Brand.Orange,
                    cursorColor = Brand.Orange
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(searchFocus)
                    .onFocusChanged { searchFocused = it.isFocused },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    searchFocused = false
                    try { listFocus.requestFocus() } catch (_: Exception) { }
                })
            )
        }

        if (shown.isEmpty()) {
            Text("Sonuç bulunamadı", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = state.listState, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 48.dp)) {
            items(shown.size) { index ->
                val e = shown[index]
                val ch = e.channel
                val now = if (ch != null && ch.type == ContentType.LIVE) vm.nowNext(ch, nowMs).first else null
                val selected = index == state.focusedIndex && (vm.isTv || state.picked)
                val rowInteraction = remember { MutableInteractionSource() }
                ListItem(
                    // ListItem kendi container rengini çizdiği için vurgu rengi 'colors' ile verilmeli
                    // (Modifier.background onun altında kalıp görünmüyordu).
                    colors = ListItemDefaults.colors(
                        containerColor = if (selected) Brand.Select.copy(alpha = 0.85f) else Color.Transparent
                    ),
                    modifier = Modifier
                        .focusRing(rowInteraction, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            state.focusedIndex = index
                            state.picked = true
                            vm.setQueue(shown.mapNotNull { it.channel })
                            onPick(e)
                        },
                    leadingContent = {
                        if (e.logo != null) AsyncImage(e.logo, null, Modifier.size(44.dp).clip(MaterialTheme.shapes.small))
                        else Icon(Icons.Default.PlayCircleOutline, null, Modifier.size(44.dp))
                    },
                    headlineContent = { Text(e.title, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                    supportingContent = {
                        Column {
                            Text(e.subtitle, maxLines = 1)
                            now?.let { Text(it.title, maxLines = 1, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp) }
                        }
                    },
                    trailingContent = {
                        if (ch != null) {
                            IconButton(onClick = { vm.toggleFavorite(ch) }) {
                                Icon(if (ch.url in vm.favorites) Icons.Default.Star else Icons.Default.StarBorder, "Favori")
                            }
                        } else Icon(Icons.Default.ChevronRight, null)
                    }
                )
            }
        }

        // Alt menü (OK / sağ tuş)
        menuEntry?.let { e ->
            val ch = e.channel
            ModalBottomSheet(onDismissRequest = { menuEntry = null }) {
                Text(
                    e.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    maxLines = 2
                )
                ListItem(
                    headlineContent = { Text("Oynat") },
                    leadingContent = { Icon(Icons.Default.PlayArrow, null) },
                    modifier = Modifier.clickable {
                        menuEntry = null
                        onPick(e)
                    }
                )
                if (ch != null) {
                    ListItem(
                        headlineContent = { Text(if (ch.url in vm.favorites) "Favorilerden çıkar" else "Favorilere ekle") },
                        leadingContent = { Icon(Icons.Default.Star, null) },
                        modifier = Modifier.clickable {
                            vm.toggleFavorite(ch)
                            menuEntry = null
                        }
                    )
                }
                ListItem(
                    headlineContent = { Text("Geri") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) },
                    modifier = Modifier.clickable { menuEntry = null }
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeaderChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, focused: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (focused) Brand.Select.copy(alpha = 0.85f) else if (selected) Brand.Orange.copy(alpha = 0.16f) else Brand.Glass)
            .border(1.dp, if (focused) Brand.Select else Brand.GlassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (selected) Brand.Orange else LocalContentColor.current)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 14.sp)
    }
}

@Composable
fun EpisodesScreen(vm: SmsplayersViewModel, title: String) {
    val eps = vm.sections.episodes[title].orEmpty()
    val rows = remember(eps) {
        buildList<Any> {
            var last = -1
            for (c in eps) {
                if (c.season != last) {
                    last = c.season
                    if (c.season > 0) add("Sezon ${c.season}")
                }
                add(c)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(onBack = { vm.back() })
        Text(
            title, style = MaterialTheme.typography.titleLarge, maxLines = 2,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        LazyColumn(Modifier.weight(1f)) {
            items(rows) { r ->
                when (r) {
                    is String -> Text(
                        r, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    is Channel -> ListItem(
                        modifier = Modifier.clickable { vm.setQueue(eps); vm.playVod(r) },
                        leadingContent = { Icon(Icons.Default.PlayCircleOutline, null, Modifier.size(36.dp)) },
                        headlineContent = { Text(if (r.episode > 0) "Bölüm ${r.episode}" else r.name, maxLines = 1) },
                        supportingContent = { if (r.episode > 0) Text(r.name, maxLines = 1) }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 4) Oynatıcı

@Composable
fun PlayerScreen(
    vm: SmsplayersViewModel, env: PlayerEnv, nowMs: Long, selected: Channel?, cast: CastHelper?,
    onFullscreen: () -> Unit
) {
    val live = selected == null || selected.type == ContentType.LIVE
    var showGuide by remember { mutableStateOf(false) }
    var tvPanel by remember { mutableStateOf(false) }
    var zapMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(zapMsg) { if (zapMsg != null) { kotlinx.coroutines.delay(1600); zapMsg = null } }
    BackHandler { vm.back() }

    // Standart ExoPlayer kontrolleri (ilerleme, play/pause, ayarlar dişlisi)
    Box(Modifier.fillMaxSize().background(Color.Black).swipeZap(vm, !env.isTv && live) { zapMsg = it }) {
        VideoGrid(vm, fill = true, env = env)
        ZapHint(zapMsg)
        if (LocalShowClock.current) {
            Clock(Modifier.align(Alignment.TopCenter).padding(top = 16.dp), Color(0xCCFFFFFF))
        }
        // İnternet hızı rozeti (sol üst; geri düğmesinin yanı)
        if (vm.showSpeed) SpeedBadge(rememberNetSpeed(true), Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 64.dp, top = 18.dp))
        // TV: yukarı/aşağı kanal, sağ/sol ±10 sn, OK ile kompakt alt panel
        if (env.isTv) TvPlayerLayer(vm, env, selected, nowMs, tvPanel) { tvPanel = it }
        // Geri (sol üst): TV'de yalnızca alt panel açıkken görünür
        if (!env.isTv || tvPanel) IconButton(
            onClick = { vm.back() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp)
                .background(Color(0x66000000), CircleShape)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
        }
        if (!env.isTv) {
            Row(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (live && selected != null && vm.programmes(selected).isNotEmpty()) {
                    IconButton(
                        onClick = { showGuide = true },
                        modifier = Modifier.background(Color(0x66000000), CircleShape)
                    ) { Icon(Icons.Default.CalendarMonth, "Program rehberi", tint = Color.White) }
                }
                IconButton(
                    onClick = onFullscreen,
                    modifier = Modifier.background(Color(0x66000000), CircleShape)
                ) {
                    Icon(Icons.Default.Fullscreen, "Tam ekran", tint = Color.White)
                }
            }
        }
        if (showGuide && selected != null) GuideDialog(vm, selected, nowMs) { showGuide = false }
        if (live && !env.isTv) {
            Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Text(selected?.name ?: "", color = Color.White, maxLines = 1)
                selected?.let { NowNext(vm, it, nowMs) }
            }
        }
    }
}


/** Seçili kanalın önümüzdeki 24 saatlik program akışı. */
@Composable
fun GuideDialog(vm: SmsplayersViewModel, ch: Channel, nowMs: Long, onDismiss: () -> Unit) {
    val fmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
    val list = remember(ch.url, vm.epg, nowMs / 60_000) { vm.programmes(ch).filter { it.stop > nowMs } }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        title = { Text(ch.name, maxLines = 1) },
        text = {
            if (list.isEmpty()) {
                Text("Bu kanal için program bilgisi yok")
            } else {
                LazyColumn {
                    items(list) { p ->
                        val now = p.start <= nowMs
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Row {
                                Text(
                                    "${fmt.format(p.start)} – ${fmt.format(p.stop)}",
                                    color = if (now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                                if (now) Text(" · Şimdi", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                            Text(p.title, fontWeight = if (now) FontWeight.Bold else FontWeight.Normal)
                            p.desc?.let { Text(it, maxLines = 2, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    )
}

private fun formatMs(ms: Long): String {
    if (ms <= 0L || ms == Long.MIN_VALUE) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}


fun kindTitle(kind: ContentType) = when (kind) {
    ContentType.LIVE -> "Kanallar"
    ContentType.MOVIE -> "Filmler"
    ContentType.SERIES -> "Diziler"
}


@Composable
private fun categoryIcon(name: String): Pair<ImageVector, Color> = when (name.lowercase()) {
    "spor" -> Icons.Default.EmojiEvents to Brand.Green
    "haber" -> Icons.Default.Info to Brand.Blue
    "sinema" -> Icons.Default.Movie to Brand.Violet
    "belgesel" -> Icons.Default.Place to Brand.Cyan
    "çocuk", "cocuk" -> Icons.Default.Face to Brand.Amber
    "müzik", "muzik" -> Icons.Default.PlayArrow to Brand.Pink
    "ulusal" -> Icons.Default.LiveTv to Brand.Orange
    "dinî", "dini" -> Icons.Default.Home to Brand.TextDim
    "genel" -> Icons.Default.Apps to Brand.Blue
    "türkiye", "turkiye" -> Icons.Default.Public to Brand.Orange
    "favoriler" -> Icons.Default.Star to Brand.Amber
    "tümü", "tumu" -> Icons.Default.Apps to Brand.Violet
    else -> Icons.Default.Folder to Brand.Blue
}

/**
 * TV dostu modern satır: sistem odağı (DPAD yukarı/aşağı/OK doğal çalışır).
 */
@Composable
private fun GroupRow(
    badge: @Composable () -> Unit,
    name: String,
    count: Int,
    locked: Boolean = false,
    selected: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val active = focused || selected
    val shape = RoundedCornerShape(16.dp)
    // Not: focusRequester, odaklanabilen düğümden (clickable) ÖNCE gelmelidir; clickable zaten odaklanabilir
    // olduğundan ayrıca focusable() eklenmez (çift odak hedefi OK tuşunu yutup çift tıklama gerektiriyordu).
    var mod = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 4.dp)
    if (focusRequester != null) mod = mod.focusRequester(focusRequester)
    mod = mod
        .onFocusChanged { if (it.isFocused) onFocused() }
        .clip(shape)
        .background(if (active) Brand.Select.copy(alpha = 0.88f) else Brand.Glass)
        .border(1.dp, if (active) Brand.Select else Brand.GlassBorder, shape)
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)

    Row(
        mod.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        badge()
        Spacer(Modifier.width(14.dp))
        Text(
            name,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = Color.White
        )
        if (locked) {
            Icon(Icons.Default.Lock, null, Modifier.size(18.dp), tint = Brand.Amber)
            Spacer(Modifier.width(10.dp))
        }
        Text("$count", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.Default.ChevronRight, null, tint = if (active) Color.White else Color.White.copy(alpha = 0.4f))
    }
}

/** Bir kategorinin alt grupları */
@Composable
fun GroupsScreen(vm: SmsplayersViewModel, kind: ContentType) {
    val sec = vm.sections
    val fk = vm.filterKey
    val entries = remember(sec, fk) { vm.entriesOf(kind) }
    val groups = remember(sec, fk) { vm.visibleGroups(kind) }
    val st = vm.groupState(kind)
    val favCount = remember(entries, vm.favorites) { entries.count { (it.channel?.url ?: "") in vm.favorites } }
    val newCount = remember(sec, fk, vm.groupOptions) { if (vm.hasNew(kind)) vm.virtualEntries(kind, NEW_KEY).size else 0 }
    val recentCount = remember(entries, vm.groupOptions) { if (vm.hasRecent(kind)) minOf(entries.size, RECENT_LIMIT) else 0 }
    val shown = remember(groups, st.query) {
        groups.filter { st.query.isBlank() || it.name.contains(st.query, ignoreCase = true) }
    }
    var searchOpen by remember { mutableStateOf(false) }
    val firstFocus = remember { FocusRequester() }
    BackHandler { vm.back() }
    LaunchedEffect(shown, searchOpen) {
        if (vm.isTv && !searchOpen) firstFocus.requestFocusWhenReady()
    }

    Column(Modifier.fillMaxSize().background(Brand.background).padding(horizontal = 28.dp)) {
        val searchFocus = remember { FocusRequester() }
        LaunchedEffect(searchOpen) {
            if (searchOpen) {
                try { searchFocus.requestFocus() } catch (_: Exception) {}
            }
        }
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                }
                Text(kindTitle(kind), style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) st.query = ""
                }) {
                    Icon(
                        if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                        "Ara",
                        tint = if (searchOpen) Brand.Orange else Color.White
                    )
                }
                Text("${groups.size} grup", color = Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(end = 12.dp))
            }
        }
        if (searchOpen) {
            OutlinedTextField(
                value = st.query,
                onValueChange = { st.query = it },
                placeholder = { Text("Grup ara…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Brand.Orange) },
                trailingIcon = {
                    if (st.query.isNotEmpty()) {
                        IconButton(onClick = { st.query = "" }) {
                            Icon(Icons.Default.Clear, "Temizle")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Brand.Orange,
                    cursorColor = Brand.Orange,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .focusRequester(searchFocus)
            )
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = st.listState,
            contentPadding = PaddingValues(top = 8.dp, bottom = 56.dp)
        ) {
            item {
                val (ic, col) = categoryIcon("Tümü")
                GroupRow(
                    { IconBadge(ic, col) }, "Tümü", entries.size,
                    focusRequester = firstFocus,
                    onClick = { vm.navigate(Screen.Items(kind, null)) }
                )
            }
            if (favCount > 0) {
                item {
                    val (ic, col) = categoryIcon("Favoriler")
                    GroupRow(
                        { IconBadge(ic, col) }, "Favoriler", favCount,
                        onClick = { vm.navigate(Screen.Items(kind, FAV_KEY)) }
                    )
                }
            }
            if (newCount > 0) {
                item {
                    GroupRow(
                        { IconBadge(Icons.Default.NewReleases, Brand.Pink) }, "Yeni vizyon", newCount,
                        onClick = { vm.navigate(Screen.Items(kind, NEW_KEY)) }
                    )
                }
            }
            if (recentCount > 0) {
                item {
                    GroupRow(
                        { IconBadge(Icons.Default.History, Brand.Cyan) }, "Son eklenenler", recentCount,
                        onClick = { vm.navigate(Screen.Items(kind, RECENT_KEY)) }
                    )
                }
            }
            items(shown, key = { it.name }) { g ->
                val locked = vm.isLocked(kind, g.name) && !vm.isUnlocked(kind, g.name)
                val (ic, col) = categoryIcon(g.name)
                GroupRow(
                    { if (g.platform != null) GroupBadge(g) else IconBadge(ic, col) },
                    g.name, g.count, locked,
                    onClick = { vm.openGroup(kind, g.name) }
                )
            }
        }
    }
}

/** Türkiye alt kategorileri — modern kart listesi + standart TV odağı */
@Composable
fun SubGroupsScreen(vm: SmsplayersViewModel, kind: ContentType, parent: String) {
    val subs = remember(vm.sections, parent) { vm.subGroupsOf(parent) }
    val listState = rememberLazyListState()
    val firstFocus = remember { FocusRequester() }
    BackHandler { vm.back() }
    LaunchedEffect(subs) {
        if (vm.isTv) firstFocus.requestFocusWhenReady()
    }

    Column(Modifier.fillMaxSize().background(Brand.background).padding(horizontal = 28.dp)) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                }
                Column {
                    Text(parent, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("${subs.size} kategori", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = 56.dp)
        ) {
            items(subs.size) { i ->
                val g = subs[i]
                val (ic, col) = categoryIcon(g.name)
                GroupRow(
                    { IconBadge(ic, col, size = 48.dp) },
                    g.name,
                    g.count,
                    focusRequester = if (i == 0) firstFocus else null,
                    onClick = { vm.navigate(Screen.Items(kind, "$parent · ${g.name}")) }
                )
            }
        }
    }
}

/** Seçilen alt grubun içeriği (kanal / film / dizi listesi). */
@Composable
fun ItemsRoute(vm: SmsplayersViewModel, s: Screen.Items, nowMs: Long) {
    val sec = vm.sections
    val fk = vm.filterKey
    val entries = remember(sec, fk, s.group, vm.favorites) {
        when (s.group) {
            null -> vm.entriesOf(s.kind)
            FAV_KEY -> vm.entriesOf(s.kind).filter { (it.channel?.url ?: "") in vm.favorites }
            RECENT_KEY, NEW_KEY -> vm.virtualEntries(s.kind, s.group ?: "")
            else -> vm.allEntries(s.kind).filter { it.group == s.group }
        }
    }
    val title = when (s.group) {
        null -> kindTitle(s.kind)
        FAV_KEY -> "Favoriler"
        RECENT_KEY -> "Son eklenenler"
        NEW_KEY -> "Yeni vizyon"
        else -> s.group
    }
    BrowseScreen(title, entries, vm.browseState(s.kind, s.group), vm, nowMs) { e ->
        when (s.kind) {
            ContentType.LIVE -> e.channel?.let { if (vm.pinPickSlot != null) vm.finishPinPick(it) else vm.playLive(it) }
            ContentType.MOVIE -> e.channel?.let { vm.playVod(it) }
            ContentType.SERIES -> e.seriesTitle?.let { vm.navigate(Screen.Episodes(it)) }
        }
    }
}
