package com.smsplayers.app

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Yalnızca metinden oluşan kaydırılabilir ekranlar için kumanda desteği (yasal metinler gibi).
 * Yukarı / aşağı tuşları metni kaydırır; en üstte/en altta tuş bırakılır, böylece odak
 * sayfadaki düğmeye (ör. "Kabul ediyorum") geçebilir.
 */
@Composable
fun Modifier.dpadScroll(state: ScrollState, autoFocus: Boolean = true): Modifier {
    val fr = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    if (autoFocus) LaunchedEffect(Unit) { delay(150); runCatching { fr.requestFocus() } }
    return this
        .focusRequester(fr)
        .focusable()
        .onPreviewKeyEvent { ev ->
            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val step = 320f
            when (ev.key) {
                Key.DirectionDown, Key.PageDown ->
                    if (state.value < state.maxValue) { scope.launch { state.animateScrollBy(step) }; true } else false
                Key.DirectionUp, Key.PageUp ->
                    if (state.value > 0) { scope.launch { state.animateScrollBy(-step) }; true } else false
                else -> false
            }
        }
}
