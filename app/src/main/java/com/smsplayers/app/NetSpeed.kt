package com.smsplayers.app

import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Uygulamanın anlık indirme hızı (Mbps). Cihazın uygulama bazlı ağ sayacından saniyede bir ölçülür,
 * yumuşatılır. İzin gerektirmez; çoklu ekranda tüm yayınların toplamını gösterir.
 */
@Composable
fun rememberNetSpeed(active: Boolean): Float {
    var mbps by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val uid = Process.myUid()
        var last = TrafficStats.getUidRxBytes(uid)
        var lastT = SystemClock.elapsedRealtime()
        while (true) {
            delay(1000)
            val now = TrafficStats.getUidRxBytes(uid)
            val t = SystemClock.elapsedRealtime()
            if (last != TrafficStats.UNSUPPORTED.toLong() && now != TrafficStats.UNSUPPORTED.toLong() && now >= last && t > lastT) {
                val inst = ((now - last) * 8.0 / ((t - lastT) / 1000.0) / 1_000_000.0).toFloat()
                mbps = mbps * 0.4f + inst * 0.6f
            }
            last = now
            lastT = t
        }
    }
    return mbps
}

/** Oynatıcı köşesindeki küçük hız rozeti: "↓ 4.2 Mbps". */
@Composable
fun SpeedBadge(mbps: Float, modifier: Modifier = Modifier) {
    Text(
        "↓ %.1f Mbps".format(java.util.Locale.US, mbps),
        modifier.background(Color(0x99000000), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        color = Color.White, fontSize = 12.sp, maxLines = 1
    )
}
