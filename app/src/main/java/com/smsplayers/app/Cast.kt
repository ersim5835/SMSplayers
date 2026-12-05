package com.smsplayers.app

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.SessionAvailabilityListener
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext

/** Chromecast yardımcısı. Google Play Hizmetleri yoksa player = null olur ve Cast gizlenir. */
class CastHelper(context: Context) {
    var casting by mutableStateOf(false); private set

    val player: CastPlayer? = try {
        val cc = CastContext.getSharedInstance(context)
        CastPlayer(cc).also { p ->
            casting = p.isCastSessionAvailable
            p.setSessionAvailabilityListener(object : SessionAvailabilityListener {
                override fun onCastSessionAvailable() { casting = true }
                override fun onCastSessionUnavailable() { casting = false }
            })
        }
    } catch (e: Throwable) { null }

    fun cast(ch: Channel) {
        val p = player ?: return
        val u = ch.url.lowercase()
        val path = u.substringBefore('?')
        val mime = when {
            ".mpd" in path -> MimeTypes.APPLICATION_MPD
            ".m3u8" in path -> MimeTypes.APPLICATION_M3U8
            path.endsWith(".mp4") || path.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
            path.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
            path.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
            path.endsWith(".ts") -> MimeTypes.VIDEO_MP2T
            // Uzantısız canlı adresler çoğunlukla HLS; film/dizi ise MP4 varsayılır
            ch.type == ContentType.LIVE -> MimeTypes.APPLICATION_M3U8
            else -> MimeTypes.VIDEO_MP4
        }
        val item = MediaItem.Builder()
            .setUri(ch.url)
            .setMimeType(mime)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(ch.name).build())
            .build()
        p.setMediaItem(item)
        p.prepare()
        p.playWhenReady = true
    }

    fun release() {
        player?.setSessionAvailabilityListener(null)
        player?.release()
    }
}

@Composable
fun CastButton(modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx -> MediaRouteButton(ctx).also { CastButtonFactory.setUpMediaRouteButton(ctx, it) } },
        modifier = modifier.size(48.dp)
    )
}
