package com.smsplayers.app

import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.delay

/**
 * Ekran yeni açıldığında odak hedefi henüz yerleşmemiş olabilir; requestFocus() sessizce başarısız olunca
 * kumandada ilk OK tuşu sadece odağı "kurar" ve işlem için ikinci basış gerekir.
 * Bu yardımcı hedef hazır olana kadar kısa aralıklarla yeniden dener.
 */
suspend fun FocusRequester.requestFocusWhenReady(tries: Int = 25, waitMs: Long = 40) {
    repeat(tries) {
        try {
            val r: Any = requestFocus()
            if (r != false) return
        } catch (_: Exception) {
            // hedef henüz yok
        }
        delay(waitMs)
    }
}
