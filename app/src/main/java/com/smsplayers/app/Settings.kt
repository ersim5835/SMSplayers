package com.smsplayers.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import java.util.Locale

internal data class Opt(val group: Tracks.Group, val index: Int, val label: String, val selected: Boolean)

internal fun Format.title(i: Int): String =
    label ?: language?.let { l ->
        Locale.forLanguageTag(l).displayLanguage.takeIf { it.isNotBlank() } ?: l
    } ?: "Parça ${i + 1}"

internal fun Format.quality(): String {
    val kbps = if (bitrate > 0) "${bitrate / 1000} kbps" else null
    return when {
        height > 0 && kbps != null -> "${height}p · $kbps"
        height > 0 -> "${height}p"
        kbps != null -> kbps
        else -> "Bilinmiyor"
    }
}

internal fun change(player: ExoPlayer, f: (TrackSelectionParameters.Builder) -> Unit) {
    val b = player.trackSelectionParameters.buildUpon()
    f(b)
    player.trackSelectionParameters = b.build()
}

@Composable
private fun OptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun SheetSection(icon: ImageVector, tint: Color, text: String) {
    Row(Modifier.padding(top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, tint, 30.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * Oynatıcının tek ayar penceresi (sağ alttaki dişli):
 * kalite, ses, altyazı, oynatma hızı, görüntü oranı ve uygulamanın tüm ayarlarına geçiş.
 */
@Composable
fun PlayerSettingsDialog(
    player: ExoPlayer?,
    vm: SmsplayersViewModel,
    live: Boolean,
    onDismiss: () -> Unit,
    onAllSettings: () -> Unit
) {
    var tracks by remember(player) { mutableStateOf(player?.currentTracks ?: Tracks.EMPTY) }
    var params by remember(player) { mutableStateOf(player?.trackSelectionParameters) }
    var speed by remember(player) { mutableFloatStateOf(player?.playbackParameters?.speed ?: 1f) }

    DisposableEffect(player) {
        val p = player
        val l = object : Player.Listener {
            override fun onTracksChanged(t: Tracks) { tracks = t }
            override fun onTrackSelectionParametersChanged(tp: TrackSelectionParameters) { params = tp }
            override fun onPlaybackParametersChanged(pp: PlaybackParameters) { speed = pp.speed }
        }
        p?.addListener(l)
        onDispose { p?.removeListener(l) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Tune, null, tint = Brand.Orange) },
        title = { Text("Oynatma ayarları") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        dismissButton = {
            TextButton(onClick = onAllSettings) {
                Icon(Icons.Default.Settings, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tüm ayarlar")
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (player == null) {
                    Hint("Yayın Chromecast'e yansıtılırken parça seçimi yapılamaz.")
                } else {
                    val pr = params ?: player.trackSelectionParameters
                    val videoOpts = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.flatMap { g ->
                        (0 until g.length).filter { g.isTrackSupported(it) }.map { Opt(g, it, g.getTrackFormat(it).quality(), false) }
                    }.sortedByDescending { it.group.getTrackFormat(it.index).height }
                    val videoAuto = pr.overrides.keys.none { it.type == C.TRACK_TYPE_VIDEO }

                    val audioOpts = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.flatMap { g ->
                        (0 until g.length).filter { g.isTrackSupported(it) }
                            .map { Opt(g, it, g.getTrackFormat(it).title(it), g.isTrackSelected(it)) }
                    }

                    val textOpts = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.flatMap { g ->
                        (0 until g.length).filter { g.isTrackSupported(it) }
                            .map { Opt(g, it, g.getTrackFormat(it).title(it), g.isTrackSelected(it)) }
                    }
                    val textOff = C.TRACK_TYPE_TEXT in pr.disabledTrackTypes || textOpts.none { it.selected }

                    SheetSection(Icons.Default.HighQuality, Brand.Violet, "Kalite")
                    if (videoOpts.size <= 1) {
                        Hint("Bu yayında seçilebilir kalite yok.")
                    } else {
                        OptionRow("Otomatik", videoAuto) {
                            change(player) { it.clearOverridesOfType(C.TRACK_TYPE_VIDEO) }
                        }
                        videoOpts.forEach { o ->
                            val sel = !videoAuto && o.group.isTrackSelected(o.index)
                            OptionRow(o.label, sel) {
                                change(player) { it.setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index)) }
                            }
                        }
                    }

                    SheetSection(Icons.Default.GraphicEq, Brand.Cyan, "Ses")
                    if (audioOpts.size <= 1) {
                        Hint(if (audioOpts.isEmpty()) "Ses parçası bulunamadı." else "Tek ses parçası: ${audioOpts[0].label}")
                    } else {
                        audioOpts.forEach { o ->
                            OptionRow(o.label, o.selected) {
                                change(player) { it.setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index)) }
                            }
                        }
                    }

                    SheetSection(Icons.Default.Subtitles, Brand.Green, "Altyazı")
                    if (textOpts.isEmpty()) {
                        Hint("Bu yayında altyazı yok.")
                    } else {
                        OptionRow("Kapalı", textOff) {
                            change(player) {
                                it.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            }
                        }
                        textOpts.forEach { o ->
                            OptionRow(o.label, !textOff && o.selected) {
                                change(player) {
                                    it.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(o.group.mediaTrackGroup, o.index))
                                }
                            }
                        }
                    }

                    if (!live) {
                        SheetSection(Icons.Default.Speed, Brand.Amber, "Oynatma hızı")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { s ->
                                FilterChip(
                                    selected = kotlin.math.abs(speed - s) < 0.01f,
                                    onClick = { player.setPlaybackSpeed(s) },
                                    label = { Text(if (s == 1f) "Normal" else "${s}x".replace(".0x", "x")) }
                                )
                            }
                        }
                    }
                }

                SheetSection(Icons.Default.AspectRatio, Brand.Blue, "Görüntü oranı")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(RESIZE_FIT to "Sığdır", RESIZE_FILL to "Ekranı doldur", RESIZE_ZOOM to "Yakınlaştır").forEach { (v, l) ->
                        FilterChip(selected = vm.resizeMode == v, onClick = { vm.changeResizeMode(v) }, label = { Text(l) })
                    }
                }
            }
        }
    )
}
