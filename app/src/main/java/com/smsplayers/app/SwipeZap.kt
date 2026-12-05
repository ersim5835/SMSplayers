package com.smsplayers.app

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * Telefon: oynatıcı ekranında sağa/sola kaydırarak kanal değiştirir (sola: sonraki, sağa: önceki).
 * Dokunuşlar tüketilmez; oynatıcı kontrolleri ve dokunma davranışı aynen çalışır. Ekranın en alt
 * %22'lik bölümünde (ilerleme çubuğu) başlayan kaydırmalar yok sayılır. Yalnızca tek ekranda geçerlidir.
 */
@Composable
fun Modifier.swipeZap(vm: SmsplayersViewModel, enabled: Boolean, onResult: (String) -> Unit): Modifier {
    if (!enabled) return this
    val threshold = with(LocalDensity.current) { 90.dp.toPx() }
    return this.pointerInput(vm.tileCount, threshold) {
        if (vm.tileCount != 1) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val fromBottom = down.position.y > size.height * 0.78f
            var total = Offset.Zero
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                total += change.positionChange()
            }
            if (!fromBottom && abs(total.x) > threshold && abs(total.x) > abs(total.y) * 1.6f) {
                onResult(vm.zap(if (total.x < 0) 1 else -1) ?: "Bu listede başka kanal yok")
            }
        }
    }
}

/** Kanal değişince kısa süre görünen bilgi balonu. */
@Composable
fun BoxScope.ZapHint(msg: String?) {
    if (msg != null) {
        Text(
            msg,
            Modifier.align(Alignment.TopCenter).padding(top = 64.dp)
                .background(Color(0xB3000000), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            color = Color.White, fontSize = 15.sp, maxLines = 1
        )
    }
}
