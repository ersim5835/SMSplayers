package com.smsplayers.app

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import java.util.Locale

/**
 * Hafif çok dillilik: arayüz metinleri Türkçe yazılır; cihaz dili Türkçe değilse
 * I18nDict'teki İngilizce karşılığı gösterilir. Sözlükte olmayan metin (kanal adı vb.) olduğu gibi kalır.
 */
object I18n {
    private val cache = HashMap<String, String>()

    private class Rule(val regex: Regex, val english: List<String>, val weight: Int)

    private val rules: List<Rule> by lazy {
        I18nDict.templates.map { (tr, en) ->
            val parts = tr.split("{}")
            val rx = Regex(parts.joinToString("(.+?)") { Regex.escape(it) }, RegexOption.DOT_MATCHES_ALL)
            Rule(rx, en.split("{}"), parts.sumOf { it.length })
        }.sortedByDescending { it.weight }
    }

    private val sentenceSplit = Regex("(?<=[.;]) ")

    fun t(s: String): String {
        if (s.isEmpty() || Locale.getDefault().language == "tr") return s
        cache[s]?.let { return it }
        val r = translate(s)
        if (cache.size > 4000) cache.clear()
        cache[s] = r
        return r
    }

    private fun translate(s: String): String {
        I18nDict.exact[s]?.let { return it }
        val trimmed = s.trim()
        if (trimmed != s && trimmed.isNotEmpty()) {
            I18nDict.exact[trimmed]?.let { return s.replaceFirst(trimmed, it) }
        }
        for (rule in rules) {
            val m = rule.regex.matchEntire(s) ?: continue
            val sb = StringBuilder(rule.english[0])
            for (i in 1 until rule.english.size) {
                sb.append(t(m.groupValues[i])).append(rule.english[i])
            }
            return sb.toString()
        }
        // Birden çok cümleli metin: cümle cümle çevir
        val parts = s.split(sentenceSplit)
        if (parts.size > 1) {
            var changed = false
            val out = parts.map { p -> translate(p).also { if (it != p) changed = true } }
            if (changed) return out.joinToString(" ")
        }
        return s
    }
}

/** material3.Text'in String sürümünü gölgeler; metni cihaz diline çevirip aynı bileşene iletir. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    androidx.compose.material3.Text(
        I18n.t(text), modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing,
        textDecoration, textAlign, lineHeight, overflow, softWrap, maxLines, minLines, onTextLayout, style
    )
}
