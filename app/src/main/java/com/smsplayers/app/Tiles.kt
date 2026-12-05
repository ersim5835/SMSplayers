package com.smsplayers.app

import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PlayerEnv(
    val isTv: Boolean,
    val casting: Boolean,
    val registry: SnapshotStateMap<Int, ExoPlayer>,
    val client: OkHttpClient,
    val resizeMode: Int,
    /** Oynatma ayarları penceresini açar (sağ alttaki dişli). */
    val onSettings: () -> Unit,
    /** VOD / dizi bölümü bittiğinde (otomatik sonraki bölüm). */
    val onVodEnded: (Channel) -> Unit = {},
    /** Film / dizi için kaldığı konum (ms). */
    val resumeAt: (Channel) -> Long = { 0L },
    /** Film / dizi ilerlemesini kaydeder (konum, süre). */
    val onProgress: (Channel, Long, Long) -> Unit = { _, _, _ -> }
) {
    /** Oynatıcının kendi kontrol çubuğu (alt kısımdaki dişli dahil) gösteriliyor mu? */
    /** Tek ekranda her zaman standart ExoPlayer kontrolleri (TV + telefon). */
    fun usesController(channel: Channel?, multi: Boolean): Boolean = !multi && !isTv
}

private val hm = SimpleDateFormat("HH:mm", Locale.getDefault())

/** Kanal değişince sıfırlanan küçük oynatma durumu (yeniden deneme / HLS yedeği). */
private class Recovery {
    var triedHls = false
    var retries = 0
    var liveResets = 0
}

/** ResolvingDataSource için o anki kanalın başlıkları. */
private class HeaderRef {
    @Volatile var headers: Map<String, String> = emptyMap()
}

private val NET_ERRORS = setOf(
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_TIMEOUT
)

@androidx.annotation.OptIn(UnstableApi::class)
private fun httpCodeOf(e: PlaybackException): Int? {
    var c: Throwable? = e.cause
    var http: HttpDataSource.InvalidResponseCodeException? = null
    while (c != null && http == null) {
        http = c as? HttpDataSource.InvalidResponseCodeException
        c = c.cause
    }
    return http?.responseCode
}

private fun describe(e: PlaybackException): String {
    val code = httpCodeOf(e)
    return when {
        code == 403 || code == 451 -> "Erişim engellendi ($code).\nBölge kısıtlaması olabilir — VPN'i açmayı deneyin."
        code == 401 -> "Yetkisiz (401). Liste bilgilerinizi kontrol edin."
        code == 404 -> "Yayın bulunamadı (404)."
        code != null -> "Sunucu hatası ($code)."
        e.errorCode in NET_ERRORS -> "Bağlantı kurulamadı.\nİnterneti, DNS veya VPN ayarını kontrol edin."
        e.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            e.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            e.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
            "Bu cihaz videoyu/sesi çözemedi (${e.errorCodeName}).\nÇoklu ekranda ekran sayısını azaltmayı deneyin."
        else -> "Yayın açılamadı (${e.errorCodeName})"
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerTile(
    index: Int,
    channel: Channel?,
    muted: Boolean,
    selected: Boolean,
    multi: Boolean,
    env: PlayerEnv,
    onClick: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    val headerRef = remember { HeaderRef() }
    val recovery = remember { Recovery() }
    val player = remember(env.client, multi) {
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setMediaSourceFactory(Http.mediaSourceFactory(context, env.client) { headerRef.headers })
            .setLoadControl(Http.loadControl(multi))
            // Ses odağı yalnızca tek ekranda: çoklu ekranda karolar birbirinin odağını çalıp durdurmasın
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                !multi
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
    }
    val errState = remember { mutableStateOf<String?>(null) }
    val channelRef = remember { java.util.concurrent.atomic.AtomicReference<Channel?>(null) }
    channelRef.set(channel)
    val currentChannel by rememberUpdatedState(channel)
    val openSettings by rememberUpdatedState(env.onSettings)
    val castingNow by rememberUpdatedState(env.casting)
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(player) {
        val handler = Handler(Looper.getMainLooper())
        var released = false
        val l = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                val ch = currentChannel ?: return
                when {
                    // Canlı yayında geride kalındıysa: en güncel noktaya atla
                    e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && recovery.liveResets < 5 -> {
                        recovery.liveResets++
                        player.seekToDefaultPosition(); player.prepare()
                    }
                    // Uzantısız adres aslında HLS ise: HLS olarak tekrar dene
                    e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && !recovery.triedHls -> {
                        recovery.triedHls = true
                        player.setMediaItem(MediaItem.Builder().setUri(ch.url).setMimeType(MimeTypes.APPLICATION_M3U8).build())
                        player.prepare()
                    }
                    // Geçici ağ hatası: 3 kez artan aralıkla yeniden dene
                    (e.errorCode in NET_ERRORS || httpCodeOf(e).let { it != null && (it >= 500 || it == 429) }) &&
                        recovery.retries < 3 -> {
                        recovery.retries++
                        errState.value = "Yeniden bağlanılıyor… (${recovery.retries}/3)"
                        handler.postDelayed({ if (!released) player.prepare() }, 1500L * recovery.retries)
                    }
                    else -> errState.value = describe(e)
                }
            }
            override fun onPlaybackStateChanged(s: Int) {
                if (s == Player.STATE_READY) { errState.value = null; recovery.retries = 0; recovery.liveResets = 0 }
                if (s == Player.STATE_ENDED) {
                    val ch = channelRef.get()
                    if (ch != null && ch.type != ContentType.LIVE) {
                        env.onProgress(ch, 0L, 0L) // bitti: devam kaydını sil
                        env.onVodEnded(ch)
                    }
                }
            }
        }
        player.addListener(l)
        env.registry[index] = player
        // Uygulama arka plana gidince oynatmayı durdur, dönünce sürdür (canlıda en güncel noktaya atla)
        var resumeOnStart = false
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_STOP -> {
                    resumeOnStart = player.playWhenReady
                    player.pause()
                    channelRef.get()?.takeIf { it.type != ContentType.LIVE }
                        ?.let { env.onProgress(it, player.currentPosition, player.duration) }
                }
                Lifecycle.Event.ON_START -> if (resumeOnStart && !castingNow) {
                    resumeOnStart = false
                    if (channelRef.get()?.type == ContentType.LIVE) player.seekToDefaultPosition()
                    player.play()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            channelRef.get()?.takeIf { it.type != ContentType.LIVE && player.playbackState != Player.STATE_ENDED }
                ?.let { env.onProgress(it, player.currentPosition, player.duration) }
            released = true
            handler.removeCallbacksAndMessages(null)
            player.removeListener(l)
            if (env.registry[index] === player) env.registry.remove(index)
            player.release()
        }
    }

    LaunchedEffect(player, channel?.url) {
        recovery.triedHls = false
        recovery.retries = 0
        recovery.liveResets = 0
        errState.value = null
        if (channel != null) {
            headerRef.headers = channel.headers
            val start = if (channel.type == ContentType.LIVE) 0L else env.resumeAt(channel)
            player.setMediaItem(MediaItem.fromUri(channel.url), start)
            player.prepare()
            player.playWhenReady = !env.casting
            if (channel.type != ContentType.LIVE) {
                while (true) {
                    delay(15_000)
                    if (player.isPlaying) env.onProgress(channel, player.currentPosition, player.duration)
                }
            }
        } else {
            player.stop(); player.clearMediaItems()
        }
    }
    LaunchedEffect(player, env.casting) {
        if (env.casting) player.pause() else if (channel != null) player.play()
    }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
    // Çoklu ekranda sessiz karolar düşük çözünürlükte çözülür (donanım çözücü ve bant genişliği tasarrufu)
    LaunchedEffect(player, multi, muted) {
        val (w, h) = when {
            !multi -> Int.MAX_VALUE to Int.MAX_VALUE
            muted -> 640 to 360
            else -> 1280 to 720
        }
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setMaxVideoSize(w, h).build()
    }

    val useCtrl = env.usesController(channel, multi)
    val resize = when (env.resizeMode) {
        RESIZE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        RESIZE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }
    val borderMod = if (multi && selected) Modifier.border(3.dp, Brand.Select) else Modifier
    Box(modifier.then(borderMod).background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = useCtrl
                    if (env.isTv) {
                        // TV'de kumandayı Compose katmanı (TvPlayerLayer) yönetir; PlayerView odak almasın
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    }
                    // Altyazı ayrı düğmede değil, sağ alttaki dişlinin içinde
                    setShowSubtitleButton(false)
                    // Sağ alttaki dişli: kalite, ses, altyazı, hız, görüntü oranı — hepsi tek pencerede
                    findViewById<View>(androidx.media3.ui.R.id.exo_settings)?.setOnClickListener { openSettings() }
                }
            },
            update = {
                it.player = player
                it.useController = useCtrl
                it.resizeMode = resize
            },
            modifier = Modifier.fillMaxSize()
        )
        if (multi) {
            Box(Modifier.fillMaxSize().clickable { onClick() })
            val big = index == 0
            if (channel == null) {
                // Boş kare: dokununca kanal listesi açılır ve seçilen kanal bu kareye yüklenir
                Icon(
                    Icons.Default.Add, "Kanal ekle",
                    Modifier.align(Alignment.Center).size(if (big) 44.dp else 28.dp),
                    tint = Color.White.copy(alpha = 0.7f)
                )
            } else {
                Text(
                    channel.name,
                    Modifier.align(Alignment.BottomStart).background(Color(0x99000000)).padding(horizontal = 4.dp),
                    color = Color.White, fontSize = 11.sp, maxLines = 1
                )
                if (!muted) Icon(
                    Icons.Default.VolumeUp, null,
                    Modifier.align(Alignment.TopStart).padding(4.dp).size(16.dp), tint = Color.White
                )
            }
            // Sağ üst köşe: ekranı komple kapat
            IconButton(
                onClick = onClear,
                Modifier.align(Alignment.TopEnd).padding(4.dp).size(if (big) 36.dp else 26.dp)
                    .background(Color(0x66000000), CircleShape)
            ) {
                Icon(Icons.Default.Close, "Ekranı kapat", Modifier.size(if (big) 20.dp else 14.dp), tint = Color.White)
            }
        }
        if (env.casting && channel != null && !multi) {
            Text(
                "Chromecast'e yansıtılıyor", Modifier.align(Alignment.Center),
                color = Color.White, fontSize = 14.sp
            )
        }
        errState.value?.let { msg ->
            Column(
                Modifier.align(Alignment.Center).padding(12.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(msg, color = Color.White, fontSize = if (multi) 11.sp else 13.sp, textAlign = TextAlign.Center)
                if (!msg.startsWith("Yeniden bağlanılıyor")) {
                    TextButton(onClick = {
                        errState.value = null
                        recovery.retries = 0
                        recovery.liveResets = 0
                        player.prepare()
                    }) { Text("Tekrar dene", fontSize = if (multi) 11.sp else 14.sp) }
                }
            }
        }
    }
}

@Composable
fun VideoGrid(vm: SmsplayersViewModel, fill: Boolean, env: PlayerEnv) {
    val n = vm.tileCount
    val boxMod = if (fill) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f)

    // Çoklu ekran: resim içinde resim (PiP). 1. kare tam ekran ana görüntü, diğerleri sağ üstte küçük pencereler.
    BoxWithConstraints(boxMod) {
        // Seçili karenin kırmızı çerçevesi her seçimden 3 sn sonra kaybolur
        LaunchedEffect(vm.ringNonce, n) {
            vm.ringVisible = true
            delay(3000)
            vm.ringVisible = false
        }
        PlayerTile(
            index = 0,
            channel = vm.tiles[0],
            muted = 0 != vm.audioTile,
            selected = n > 1 && vm.activeTile == 0 && vm.ringVisible,
            multi = n > 1,
            env = env,
            onClick = { vm.selectTile(0); if (vm.tiles[0] == null) vm.back() },
            onClear = { vm.removeTile(0) },
            modifier = Modifier.fillMaxSize()
        )
        if (n > 1 && (n < MAX_TILES || (1 until n).any { vm.tiles[it] == null })) {
            // Sol altta "+": kanal listesinden ilk boş (ya da yeni) kareye kanal yükler
            Box(
                Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 34.dp).size(44.dp)
                    .clip(CircleShape).background(Color(0x99000000)).clickable { vm.addScreen() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Add, "Ekran ekle", tint = Color.White) }
        }
        if (n > 1) {
            // Küçük pencere genişliği: ekranın ~%26'sı; 5 pencere sığacak kadar daraltılır
            val pips = n - 1
            val byHeight = ((maxHeight - 54.dp - 8.dp * (pips - 1)) / pips) * (16f / 9f)
            val pipW = minOf(maxWidth * 0.26f, byHeight)
            val pipH = pipW * (9f / 16f)
            val density = LocalDensity.current
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val pwPx = with(density) { pipW.toPx() }
            val phPx = with(density) { pipH.toPx() }
            for (i in 1 until n) {
                // Özel konum yoksa sağ üstte dikey sütun; varsa kullanıcının seçtiği yer
                val custom = vm.pipPos[i]
                val x = if (custom != null) (maxWidth - pipW) * custom.first else maxWidth - pipW - 10.dp
                val y = if (custom != null) (maxHeight - pipH) * custom.second else 44.dp + (pipH + 8.dp) * (i - 1)
                PlayerTile(
                    index = i,
                    channel = vm.tiles[i],
                    muted = i != vm.audioTile,
                    selected = i == vm.activeTile && vm.ringVisible,
                    multi = true,
                    env = env,
                    onClick = { vm.selectTile(i); if (vm.tiles[i] == null) vm.back() },
                    onClear = { vm.removeTile(i) },
                    modifier = Modifier
                        .offset(x, y)
                        .width(pipW)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .onGloballyPositioned { c ->
                            val p = c.positionInParent()
                            val wMax = wPx - c.size.width
                            val hMax = hPx - c.size.height
                            if (wMax > 0f && hMax > 0f) vm.reportPip(i, (p.x / wMax).coerceIn(0f, 1f), (p.y / hMax).coerceIn(0f, 1f))
                        }
                        // Dokunmatik: pencereyi parmakla sürükleyip bırakın
                        .pointerInput(i, wPx, hPx, pwPx, phPx) {
                            detectDragGestures(
                                onDragStart = { vm.selectTile(i) },
                                onDragEnd = { vm.savePipPos() }
                            ) { change, drag ->
                                change.consume()
                                vm.movePip(drag.x / (wPx - pwPx).coerceAtLeast(1f), drag.y / (hPx - phPx).coerceAtLeast(1f))
                            }
                        }
                )
            }
        }
    }
}

@Composable
fun NowNext(vm: SmsplayersViewModel, ch: Channel, nowMs: Long) {
    val (now, next) = vm.nowNext(ch, nowMs)
    if (now != null) {
        Text("${hm.format(Date(now.start))}–${hm.format(Date(now.stop))}  ${now.title}", maxLines = 1, fontSize = 13.sp)
        LinearProgressIndicator(
            progress = { ((nowMs - now.start).toFloat() / (now.stop - now.start).coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        )
    }
    if (next != null) {
        Text(
            "Sonraki ${hm.format(Date(next.start))}  ${next.title}", maxLines = 1, fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
