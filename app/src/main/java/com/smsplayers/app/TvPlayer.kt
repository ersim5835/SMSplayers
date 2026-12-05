package com.smsplayers.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

private enum class TvDialog { SPEED, AUDIO, TEXT, QUALITY, ASPECT, SEEK, SCREENS }

private class Choice(val label: String, val selected: Boolean, val onPick: () -> Unit)

private fun fmtTime(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/**
 * Android TV kumanda katmanı (standart oynatıcı davranışı):
 *  - Yukarı / aşağı: önceki / sonraki kanal (listedeki sıraya göre)
 *  - Sol / sağ: 10 sn geri / ileri
 *  - OK: küçük alt paneli açar; oklarla seçilir, OK ile çalışır; Geri paneli kapatır
 */
@Composable
fun TvPlayerLayer(
    vm: SmsplayersViewModel, env: PlayerEnv, selected: Channel?, nowMs: Long,
    panel: Boolean, onPanel: (Boolean) -> Unit
) {
    val root = remember { FocusRequester() }
    val firstBtn = remember { FocusRequester() }
    var touch by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<TvDialog?>(null) }
    var osd by remember { mutableStateOf<String?>(null) }
    var osdNonce by remember { mutableIntStateOf(0) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    var seekable by remember { mutableStateOf(false) }
    val live = selected == null || selected.type == ContentType.LIVE

    fun player(): ExoPlayer? = env.registry[vm.activeTile] ?: env.registry[0] ?: env.registry.values.firstOrNull()
    fun toast(m: String) { osd = m; osdNonce++ }

    fun seek(deltaMs: Long) {
        val p = player() ?: return
        if (!p.isCurrentMediaItemSeekable) { toast("Canlı yayında ileri/geri sarma yok"); return }
        val d = p.duration
        var target = p.currentPosition + deltaMs
        target = if (d > 0) target.coerceIn(0L, d) else maxOf(0L, target)
        p.seekTo(target)
        toast(if (deltaMs < 0) "−10 sn" else "+10 sn")
    }

    fun togglePlay() {
        val p = player() ?: return
        if (p.playWhenReady) p.pause() else p.play()
        playing = p.playWhenReady
        toast(if (playing) "Oynat" else "Duraklat")
    }

    fun zap(delta: Int) {
        toast(vm.zap(delta) ?: "Bu listede başka kanal yok")
    }

    LaunchedEffect(osdNonce) { if (osd != null) { delay(1800); osd = null } }
    // Panel 7 sn işlem yapılmazsa kapanır (her tuşta süre yenilenir)
    LaunchedEffect(panel, touch, dialog) { if (panel && dialog == null) { delay(7000); onPanel(false) } }
    LaunchedEffect(panel, dialog) {
        delay(60)
        if (!panel && dialog == null) runCatching { root.requestFocus() }
        else if (panel && dialog == null) runCatching { firstBtn.requestFocus() }
    }
    LaunchedEffect(panel, selected?.url) {
        while (panel) {
            player()?.let {
                pos = it.currentPosition
                dur = it.duration.coerceAtLeast(0L)
                playing = it.playWhenReady
                seekable = it.isCurrentMediaItemSeekable
            }
            delay(500)
        }
    }
    BackHandler(enabled = panel) { onPanel(false) }
    BackHandler(enabled = vm.pipMoving) { vm.stopPipMove() }

    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(root)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown || dialog != null) return@onPreviewKeyEvent false
                if (panel) {
                    touch++ // panel açıkken oklar düğmeler arasında gezinir, OK düğmeyi çalıştırır
                    return@onPreviewKeyEvent false
                }
                if (vm.pipMoving) {
                    // Taşıma modu: yön tuşları küçük pencereyi kaydırır; OK konumu kaydeder
                    val step = 0.04f
                    when (ev.key) {
                        Key.DirectionLeft -> vm.movePip(-step, 0f)
                        Key.DirectionRight -> vm.movePip(step, 0f)
                        Key.DirectionUp -> vm.movePip(0f, -step)
                        Key.DirectionDown -> vm.movePip(0f, step)
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { vm.stopPipMove(); toast("Konum kaydedildi") }
                        else -> return@onPreviewKeyEvent false
                    }
                    return@onPreviewKeyEvent true
                }
                if (vm.tileCount > 1 && (ev.key == Key.DirectionLeft || ev.key == Key.DirectionRight ||
                        ev.key == Key.DirectionUp || ev.key == Key.DirectionDown)
                ) {
                    // PiP: sağ tuşu ana ekrandan küçük pencerelere, sol tuşu geri ana ekrana; yukarı/aşağı küçük pencereler arasında
                    val n = vm.tileCount
                    val i = vm.activeTile.coerceIn(0, n - 1)
                    val target = when (ev.key) {
                        Key.DirectionRight -> if (i == 0) 1 else null
                        Key.DirectionLeft -> if (i > 0) 0 else null
                        Key.DirectionUp -> if (i > 1) i - 1 else null
                        else -> if (i in 1 until n - 1) i + 1 else null
                    }
                    if (target != null) { vm.selectTile(target); toast(if (target == 0) "Ana ekran" else "Küçük ekran $target") }
                    return@onPreviewKeyEvent true
                }
                when (ev.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Menu -> { onPanel(true); true }
                    Key.DirectionUp, Key.ChannelUp -> { zap(-1); true }
                    Key.DirectionDown, Key.ChannelDown -> { zap(1); true }
                    Key.DirectionLeft, Key.MediaRewind -> { seek(-10_000); true }
                    Key.DirectionRight, Key.MediaFastForward -> { seek(10_000); true }
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> { togglePlay(); true }
                    else -> false
                }
            }
    ) {
        // Kısa bilgi balonu (kanal adı, ±10 sn…)
        osd?.let {
            Text(
                it,
                Modifier.align(Alignment.TopCenter).padding(top = 64.dp)
                    .background(Color(0xB3000000), RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                color = Color.White, fontSize = 16.sp, maxLines = 1
            )
        }

        AnimatedVisibility(
            visible = panel,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val p = player()
            val fav = selected != null && selected.url in vm.favorites
            val speed = p?.playbackParameters?.speed ?: 1f
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9000000))))
                    .padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        selected?.name ?: "", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, modifier = Modifier.weight(1f)
                    )
                    if (live && !seekable) {
                        Box(Modifier.size(8.dp).background(Color(0xFFFF6B6B), CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text("CANLI", color = Color.White, fontSize = 12.sp)
                    } else {
                        Text("${fmtTime(pos)} / ${fmtTime(dur)}", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                    }
                }
                if (live && selected != null) {
                    vm.nowNext(selected, nowMs).first?.let {
                        Text(it.title, color = Brand.Orange, fontSize = 12.sp, maxLines = 1)
                    }
                }
                if (!live || seekable) {
                    SeekBar(pos, dur, onSeek = { seek(it) }, onOpen = { dialog = TvDialog.SEEK })
                } else Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PanelBtn(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Duraklat" else "Oynat", Modifier.focusRequester(firstBtn)) { togglePlay() }
                    PanelBtn(Icons.Default.Replay10, "−10 sn") { seek(-10_000) }
                    PanelBtn(Icons.Default.Forward10, "+10 sn") { seek(10_000) }
                    if (!live || seekable) PanelBtn(Icons.Default.Timer, "Süreye git") { dialog = TvDialog.SEEK }
                    if (!live) PanelBtn(Icons.Default.Speed, if (speed == 1f) "Hız" else "${speed}x") { dialog = TvDialog.SPEED }
                    PanelBtn(Icons.Default.GraphicEq, "Ses") { dialog = TvDialog.AUDIO }
                    PanelBtn(Icons.Default.Subtitles, "Altyazı") { dialog = TvDialog.TEXT }
                    PanelBtn(Icons.Default.HighQuality, "Kalite") { dialog = TvDialog.QUALITY }
                    PanelBtn(Icons.Default.AspectRatio, "Oran") { dialog = TvDialog.ASPECT }
                    PanelBtn(Icons.Default.GridView, "Ekran") { dialog = TvDialog.SCREENS }
                    if (vm.tileCount > 1 && vm.activeTile > 0) PanelBtn(Icons.Default.PictureInPicture, "Ana yap") {
                        vm.swapToMain()
                        toast("Ana ekran değişti")
                    }
                    if (vm.tileCount > 1 && vm.activeTile > 0) PanelBtn(Icons.Default.OpenWith, "Taşı") {
                        vm.startPipMove()
                        onPanel(false)
                        toast("Yön tuşlarıyla taşıyın · OK: kaydet")
                    }
                    if (vm.tileCount > 1 && vm.pipPos.isNotEmpty()) PanelBtn(Icons.Default.RestartAlt, "Konum sıfırla") {
                        vm.resetPip()
                        toast("Konumlar sıfırlandı")
                    }
                    PanelBtn(Icons.Default.FormatListBulleted, "Kanal seç") { onPanel(false); vm.back() }
                    if (selected != null) PanelBtn(if (fav) Icons.Default.Star else Icons.Default.StarBorder, "Favori") {
                        vm.toggleFavorite(selected)
                        toast(if (selected.url in vm.favorites) "Favorilere eklendi" else "Favorilerden çıkarıldı")
                    }
                    if (live && selected != null) PanelBtn(Icons.Default.PushPin, "Hızlı erişim") {
                        toast(if (vm.pinToFirstFree(selected)) "Hızlı erişime eklendi" else "5 yuva dolu: ana ekrandan kaldırın")
                    }
                    if (live && seekable) PanelBtn(Icons.Default.LiveTv, "Canlı") {
                        player()?.seekToDefaultPosition()
                        toast("Canlıya dönüldü")
                    }
                    PanelBtn(Icons.Default.Settings, "Ayarlar") { onPanel(false); env.onSettings() }
                }
            }
        }

        // Seçenek pencereleri (ok tuşlarıyla seçilir, OK uygular)
        val p = player()
        when (dialog) {
            TvDialog.SPEED -> ChoiceDialog("Oynatma hızı", listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).map { s ->
                Choice(if (s == 1f) "Normal" else "${s}x", p != null && kotlin.math.abs(p.playbackParameters.speed - s) < 0.01f) { p?.setPlaybackSpeed(s) }
            }) { dialog = null }
            TvDialog.ASPECT -> ChoiceDialog("Görüntü oranı", listOf(RESIZE_FIT to "Sığdır", RESIZE_FILL to "Ekranı doldur", RESIZE_ZOOM to "Yakınlaştır").map { (v, l) ->
                Choice(l, vm.resizeMode == v) { vm.changeResizeMode(v) }
            }) { dialog = null }
            TvDialog.AUDIO -> ChoiceDialog("Ses", if (p == null) emptyList() else audioChoices(p)) { dialog = null }
            TvDialog.TEXT -> ChoiceDialog("Altyazı", if (p == null) emptyList() else textChoices(p)) { dialog = null }
            TvDialog.QUALITY -> ChoiceDialog("Kalite", if (p == null) emptyList() else qualityChoices(p)) { dialog = null }
            TvDialog.SCREENS -> ChoiceDialog("Ekran sayısı", (1..6).map { n ->
                Choice(if (n == 1) "1 ekran" else "$n ekran", vm.tileCount == n) {
                    vm.updateTileCount(n)
                    onPanel(false)
                    toast(if (n > 1) "Sağ tuş: küçük pencere, sol tuş: ana ekran" else "Tek ekran")
                }
            }) { dialog = null }
            TvDialog.SEEK -> SeekDialog(dur, onGo = { ms -> player()?.seekTo(ms); toast("→ ${fmtTime(ms)}") }) { dialog = null }
            null -> {}
        }
    }
}

private fun audioChoices(p: ExoPlayer): List<Choice> {
    val opts = p.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.flatMap { g ->
        (0 until g.length).filter { g.isTrackSupported(it) }
            .map { Opt(g, it, g.getTrackFormat(it).title(it), g.isTrackSelected(it)) }
    }
    if (opts.size <= 1) return emptyList()
    return opts.map { o ->
        Choice(o.label, o.selected) { change(p) { it.setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index)) } }
    }
}

private fun textChoices(p: ExoPlayer): List<Choice> {
    val opts = p.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.flatMap { g ->
        (0 until g.length).filter { g.isTrackSupported(it) }
            .map { Opt(g, it, g.getTrackFormat(it).title(it), g.isTrackSelected(it)) }
    }
    if (opts.isEmpty()) return emptyList()
    val off = C.TRACK_TYPE_TEXT in p.trackSelectionParameters.disabledTrackTypes || opts.none { it.selected }
    return listOf(
        Choice("Kapalı", off) {
            change(p) { it.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true) }
        }
    ) + opts.map { o ->
        Choice(o.label, !off && o.selected) {
            change(p) {
                it.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index))
            }
        }
    }
}

private fun qualityChoices(p: ExoPlayer): List<Choice> {
    val opts = p.currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.flatMap { g ->
        (0 until g.length).filter { g.isTrackSupported(it) }.map { Opt(g, it, g.getTrackFormat(it).quality(), false) }
    }.sortedByDescending { it.group.getTrackFormat(it.index).height }
    if (opts.size <= 1) return emptyList()
    val auto = p.trackSelectionParameters.overrides.keys.none { it.type == C.TRACK_TYPE_VIDEO }
    return listOf(Choice("Otomatik", auto) { change(p) { it.clearOverridesOfType(C.TRACK_TYPE_VIDEO) } }) +
        opts.map { o ->
            Choice(o.label, !auto && o.group.isTrackSelected(o.index)) {
                change(p) { it.setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index)) }
            }
        }
}

@Composable
private fun PanelBtn(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .width(62.dp)
            .clip(shape)
            .background(if (focused) Brand.Select.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.07f))
            .border(1.dp, Brand.Select.copy(alpha = if (focused) 1f else 0f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = Color.White)
        Text(label, fontSize = 10.sp, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun ChoiceDialog(title: String, items: List<Choice>, onDismiss: () -> Unit) {
    val fr = remember { FocusRequester() }
    val start = items.indexOfFirst { it.selected }.coerceAtLeast(0)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = start)
    LaunchedEffect(Unit) { delay(120); runCatching { fr.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        text = {
            if (items.isEmpty()) {
                Text("Seçenek yok")
            } else {
                LazyColumn(Modifier.heightIn(max = 280.dp), state = list) {
                    items(items.size) { i ->
                        val c = items[i]
                        ChoiceRow(c.label, c.selected, if (i == start) Modifier.focusRequester(fr) else Modifier) {
                            c.onPick()
                            onDismiss()
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (focused) Brand.Select.copy(alpha = 0.85f) else Color.Transparent)
            .border(1.dp, Brand.Select.copy(alpha = if (focused) 1f else 0f), shape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(10.dp))
        Text(label)
    }
}

/** Odaklanınca ◀ ▶ ile ±10 sn, OK ile "süreye git" penceresi. */
@Composable
private fun SeekBar(pos: Long, dur: Long, onSeek: (Long) -> Unit, onOpen: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .focusable(interactionSource = interaction)
            .onKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (ev.key) {
                    Key.DirectionLeft -> { onSeek(-10_000); true }
                    Key.DirectionRight -> { onSeek(10_000); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { onOpen(); true }
                    else -> false
                }
            }
    ) {
        LinearProgressIndicator(
            progress = { if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(if (focused) 7.dp else 3.dp).clip(RoundedCornerShape(4.dp)),
            color = if (focused) Brand.Select else Brand.Orange,
            trackColor = Color.White.copy(alpha = 0.2f)
        )
        if (focused) {
            Text("◀ ▶ ±10 sn  ·  OK: süreye git", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private fun digitOf(k: Key): String? = when (k) {
    Key.Zero, Key.NumPad0 -> "0"; Key.One, Key.NumPad1 -> "1"; Key.Two, Key.NumPad2 -> "2"
    Key.Three, Key.NumPad3 -> "3"; Key.Four, Key.NumPad4 -> "4"; Key.Five, Key.NumPad5 -> "5"
    Key.Six, Key.NumPad6 -> "6"; Key.Seven, Key.NumPad7 -> "7"; Key.Eight, Key.NumPad8 -> "8"
    Key.Nine, Key.NumPad9 -> "9"
    else -> null
}

/** Hangi süreye gidileceğini sayısal girişle (sa:dk:sn) seçtirir; kumanda rakamları ya da ekrandaki tuş takımı. */
@Composable
private fun SeekDialog(durMs: Long, onGo: (Long) -> Unit, onDismiss: () -> Unit) {
    var digits by remember { mutableStateOf("") }
    val fr = remember { FocusRequester() }
    fun toMs(): Long {
        val d = digits.padStart(6, '0')
        val ms = ((d.substring(0, 2).toLong() * 60 + d.substring(2, 4).toLong()) * 60 + d.substring(4, 6).toLong()) * 1000
        return if (durMs > 0) ms.coerceAtMost(durMs) else ms
    }
    val shown = digits.padStart(6, '0').let { "${it.substring(0, 2)}:${it.substring(2, 4)}:${it.substring(4, 6)}" }
    LaunchedEffect(Unit) { delay(120); runCatching { fr.requestFocus() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Süreye git") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        text = {
            Column(
                Modifier.onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val d = digitOf(ev.key)
                    when {
                        d != null -> { if (digits.length < 6) digits += d; true }
                        ev.key == Key.Backspace || ev.key == Key.Delete -> { digits = digits.dropLast(1); true }
                        else -> false
                    }
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(shown, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                Text("sa : dk : sn  — rakamlara kumandadan da basabilirsiniz", fontSize = 11.sp, color = Brand.TextDim)
                Spacer(Modifier.height(8.dp))
                val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "Git")
                for (r in 0 until 4) {
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (c in 0 until 3) {
                            val k = keys[r * 3 + c]
                            KeyBtn(k, if (k == "1") Modifier.focusRequester(fr) else Modifier) {
                                when (k) {
                                    "⌫" -> digits = digits.dropLast(1)
                                    "Git" -> { onGo(toMs()); onDismiss() }
                                    else -> if (digits.length < 6) digits += k
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun KeyBtn(label: String, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.width(64.dp).height(40.dp).clip(shape)
            .background(if (focused) Brand.Select.copy(alpha = 0.9f) else Brand.Glass)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
}
