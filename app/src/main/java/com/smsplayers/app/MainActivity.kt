package com.smsplayers.app

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import android.app.PictureInPictureParams
import android.app.UiModeManager
import android.os.Build
import android.util.Rational
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.delay

// FragmentActivity: Chromecast cihaz seçme penceresi (MediaRouteButton) için gerekli.
class MainActivity : FragmentActivity() {
    private val vm: SmsplayersViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // targetSdk 35+ zorunlu kenardan kenara düzen: içerik sistem çubuklarının altına girmesin
        enableEdgeToEdge()
        // Önceki çalıştırmada çökme olduysa nedeni göster (kopyala / paylaş), sonra uygulamayı başlat
        val crash = CrashLog.take(this)
        if (crash == null) startUi() else showCrashDialog(crash)
    }

    private fun showCrashDialog(crash: String) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Önceki çalıştırmada hata oluştu")
            .setMessage(crash.take(1800))
            .setCancelable(false)
            .setPositiveButton("Kopyala ve devam et") { _, _ ->
                val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("SMSplayers hata", crash))
                startUi()
            }
            .setNeutralButton("Paylaş") { _, _ ->
                val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, crash)
                startActivity(android.content.Intent.createChooser(send, "Hata kaydını paylaş"))
                startUi()
            }
            .setNegativeButton("Devam et") { _, _ -> startUi() }
            .show()
    }

    private fun startUi() {
        try {
            if (!vm.isTv) Ads.init(this) // yalnızca reklamlı sürümde etkindir (UMP onayı + AdMob)
        } catch (_: Throwable) {
        }
        setContent {
            AppTheme {
                Surface(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), color = Brand.Bg) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { App(vm) }
                        AdBanner(show = !vm.isTv && vm.screen != Screen.Player && vm.screen != Screen.Login)
                    }
                }
            }
        }
    }

    // Ana ekrana çıkarken tek ekran oynatma varsa küçük pencerede (PiP) devam et
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= 26 && !vm.isTv && vm.screen == Screen.Player &&
            vm.tileCount == 1 && vm.tiles[0] != null
        ) {
            try {
                enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
            } catch (_: Exception) {
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        vm.inPip = isInPictureInPictureMode
    }
}

@Composable
fun App(vm: SmsplayersViewModel) {
    // İlk açılışta yasal uyarı – kabul edilmeden uygulamaya girilmez
    if (!vm.tosAccepted) {
        TosGate(onAccept = { vm.acceptTos() })
        return
    }

    val context = LocalContext.current
    val isTv = remember {
        (context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager).currentModeType ==
            Configuration.UI_MODE_TYPE_TELEVISION
    }
    val registry = remember { mutableStateMapOf<Int, androidx.media3.exoplayer.ExoPlayer>() }
    val cast = remember { if (isTv) null else CastHelper(context) }
    DisposableEffect(Unit) { onDispose { cast?.release() } }

    var fullscreen by remember { mutableStateOf(false) }
    var showPlayerSettings by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val env = PlayerEnv(
        isTv = isTv,
        casting = cast?.casting == true,
        registry = registry,
        client = vm.client,
        resizeMode = vm.resizeMode,
        onSettings = { showPlayerSettings = true },
        onVodEnded = { ch -> vm.playNextEpisode(ch) },
        resumeAt = { ch -> vm.resumePosition(ch) },
        onProgress = { ch, pos, dur -> vm.saveProgress(ch, pos, dur) }
    )
    val selIndex = if (vm.tileCount == 1) 0 else vm.audioTile
    val selected = vm.tiles[selIndex]

    LaunchedEffect(Unit) { while (true) { delay(60_000); nowMs = System.currentTimeMillis() } }

    // Chromecast bağlıyken seçili kanalı TV'ye gönder
    LaunchedEffect(cast?.casting, selected?.url) {
        if (cast != null && cast.casting && selected != null) {
            if (selected.headers.isNotEmpty() || vm.vpn.state == VpnState.ON) {
                android.widget.Toast.makeText(
                    context,
                    I18n.t("Chromecast yayını doğrudan alır: özel başlıklar ve VPN uygulanmaz, yayın açılmayabilir."),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            cast.cast(selected)
        }
    }

    LaunchedEffect(fullscreen) {
        if (!isTv) {
            (context as? ComponentActivity)?.requestedOrientation =
                if (fullscreen) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Oynatıcı açıkken ekran/TV uykuya geçmesin (boşta kalma zamanlayıcısını önler)
    LaunchedEffect(vm.screen) {
        val w = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
        if (vm.screen == Screen.Player) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // Tam ekranda sistem çubuklarını gizle (kenardan çekince geçici görünür)
    LaunchedEffect(fullscreen) {
        val act = context as? android.app.Activity ?: return@LaunchedEffect
        val ctrl = WindowCompat.getInsetsController(act.window, act.window.decorView)
        if (fullscreen) {
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            ctrl.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Oynatıcıdan çıkılınca tam ekranı kapat
    LaunchedEffect(vm.screen) { if (vm.screen != Screen.Player) fullscreen = false }

    // Geri tuşu: tam ekrandan çık; değilse bir önceki ekrana dön (Giriş ekranında uygulamadan çıkar)
    BackHandler(enabled = fullscreen) { fullscreen = false }
    BackHandler(enabled = !fullscreen && vm.stack.size > 1) { vm.back() }

    // Oynatma ayarları (sağ alttaki dişli)
    if (showPlayerSettings) {
        PlayerSettingsDialog(
            player = if (env.casting) null else registry[selIndex],
            vm = vm,
            live = selected == null || selected.type == ContentType.LIVE,
            onDismiss = { showPlayerSettings = false },
            onAllSettings = {
                showPlayerSettings = false
                fullscreen = false
                vm.openSettings()
            }
        )
    }

    // PIN sorulması gereken işlem (kilitli grup, korumalı ayarlar...)
    vm.pinRequest?.let { r ->
        PinDialog(title = r.title, onSubmit = { vm.submitPin(it) }, onDismiss = { vm.cancelPin() })
    }

    // Yeni sürüm bildirimi (yalnızca tam/APK sürüm; Play sürümlerinde güncellemeyi Google Play yapar)
    if (vm.updater.supported && vm.updater.dialogVisible && vm.screen != Screen.Player) {
        UpdateDialog(vm.updater)
    }

    if (vm.inPip && vm.screen == Screen.Player) {
        Box(Modifier.fillMaxSize().background(Color.Black)) { VideoGrid(vm, fill = true, env = env) }
        return
    }

    if (fullscreen && vm.screen == Screen.Player) {
        // Tam ekran: kontroller PlayerScreen ile aynı mantıkta — sadece video + saat
        var zapMsg by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(zapMsg) { if (zapMsg != null) { kotlinx.coroutines.delay(1600); zapMsg = null } }
        val curType = vm.tiles.getOrNull(vm.activeTile)?.type
        Box(Modifier.fillMaxSize().background(Color.Black).swipeZap(vm, !vm.isTv && (curType == null || curType == ContentType.LIVE)) { zapMsg = it }) {
            VideoGrid(vm, fill = true, env = env)
            ZapHint(zapMsg)
            if (vm.showSpeed) SpeedBadge(rememberNetSpeed(true), Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 12.dp, top = 12.dp))
            if (vm.showClock) Clock(Modifier.align(Alignment.TopCenter).padding(top = 16.dp), Color(0xCCFFFFFF))
        }
        return
    }

    CompositionLocalProvider(LocalShowClock provides vm.showClock) {
        when (val s = vm.screen) {
            Screen.Login -> LoginScreen(vm)
            Screen.Home -> HomeScreen(vm)
            Screen.Live -> GroupsScreen(vm, ContentType.LIVE)
            Screen.Movies -> GroupsScreen(vm, ContentType.MOVIE)
            Screen.SeriesList -> GroupsScreen(vm, ContentType.SERIES)
            is Screen.Items -> ItemsRoute(vm, s, nowMs)
            is Screen.SubGroups -> SubGroupsScreen(vm, s.kind, s.parent)
            is Screen.Episodes -> EpisodesScreen(vm, s.title)
            Screen.Player -> PlayerScreen(vm, env, nowMs, selected, cast) { fullscreen = true }
            is Screen.Settings -> SettingsRoute(vm, s.page)
        }
    }
}


@Composable
fun TosGate(onAccept: () -> Unit) {
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().background(Brand.Bg).padding(24.dp)) {
        Column(
            Modifier
                .fillMaxSize()
                .dpadScroll(scroll)
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                Legal.firstLaunchTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                Legal.firstLaunchTitleEn,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                Legal.firstLaunchBody,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.9f),
                lineHeight = 22.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                Legal.firstLaunchBodyEn,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.65f),
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(16.dp))
            Text(
                Legal.disclaimerShort,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.75f),
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Gizlilik: Verileriniz yalnızca cihazınızda saklanır; geliştiriciye gönderilmez.\n" +
                    "Privacy: Your data stays on your device; it is not sent to the developer.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.6f),
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(28.dp))
            val acceptInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onAccept,
                interactionSource = acceptInteraction,
                modifier = Modifier.fillMaxWidth().height(52.dp).focusRing(acceptInteraction, RoundedCornerShape(26.dp)),
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Violet)
            ) {
                Text(Legal.acceptButtonTr, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                Legal.acceptButtonEn,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                Legal.acceptHintTr + "\n" + Legal.acceptHintEn,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.5f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(40.dp))
        }
    }
}
