package com.smsplayers.app

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale

data class Programme(val start: Long, val stop: Long, val title: String, val desc: String? = null)

/** [byChannel]: XMLTV kanal kimliği -> programlar. [nameToId]: normalize kanal adı -> XMLTV kimliği (tvg-id'si olmayan kanallar için). */
class EpgData(val byChannel: Map<String, List<Programme>>, val nameToId: Map<String, String>) {
    companion object { val EMPTY = EpgData(emptyMap(), emptyMap()) }
}

object EpgParser {
    private const val WINDOW_MS = 24L * 60 * 60 * 1000
    private val nonAlnum = Regex("[^a-z0-9çğöşü]")

    /** "TRT 1 HD", "trt1" -> "trt1": ad eşleştirme anahtarı. */
    fun key(name: String): String {
        var k = normTr(name).replace(nonAlnum, "")
        for (s in listOf("fhd", "uhd", "hd", "sd", "4k")) {
            if (k.length > s.length + 2 && k.endsWith(s)) { k = k.removeSuffix(s); break }
        }
        return k
    }

    /**
     * XMLTV okur; yalnızca listedeki kanallar ve önümüzdeki 24 saat için kayıt tutar.
     * Kanalı tvg-id ile ya da (tvg-id yoksa) XMLTV `display-name` ile eşleştirir.
     */
    fun parse(stream: InputStream, wantedIds: Set<String>, wantedNames: Set<String>): EpgData {
        val parser = Xml.newPullParser()
        parser.setInput(stream, null)
        val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
        val now = System.currentTimeMillis()
        val limit = now + WINDOW_MS
        val out = HashMap<String, MutableList<Programme>>()
        val nameToId = HashMap<String, String>()
        val keepIds = HashSet<String>()

        var curChannelId: String? = null
        var progChannel: String? = null
        var start = 0L
        var stop = 0L
        var title: String? = null
        var desc: String? = null

        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> curChannelId = parser.getAttributeValue(null, "id")
                    "display-name" -> {
                        val id = curChannelId
                        if (id != null) {
                            val k = key(parser.nextText())
                            if (k in wantedNames && k !in nameToId) { nameToId[k] = id; keepIds += id }
                        }
                    }
                    "programme" -> {
                        progChannel = parser.getAttributeValue(null, "channel")
                        start = time(fmt, parser.getAttributeValue(null, "start"))
                        stop = time(fmt, parser.getAttributeValue(null, "stop"))
                        title = null
                        desc = null
                    }
                    "title" -> if (title == null && progChannel != null) title = parser.nextText()
                    "desc" -> if (desc == null && progChannel != null) desc = parser.nextText().trim().take(300).ifBlank { null }
                }
            } else if (ev == XmlPullParser.END_TAG) {
                when (parser.name) {
                    "channel" -> curChannelId = null
                    "programme" -> {
                        val c = progChannel
                        val t = title
                        if (c != null && t != null && (c in wantedIds || c in keepIds) && stop > now && start < limit) {
                            out.getOrPut(c) { mutableListOf() }.add(Programme(start, stop, t, desc))
                        }
                        progChannel = null
                    }
                }
            }
            ev = parser.next()
        }
        return EpgData(out.mapValues { (_, v) -> v.sortedBy { it.start } }, nameToId)
    }

    private fun time(fmt: SimpleDateFormat, raw: String?): Long {
        if (raw == null) return 0L
        var s = raw.trim()
        s = when {
            s.length <= 14 -> "$s +0000"
            s[14] != ' ' -> s.substring(0, 14) + " " + s.substring(14)
            else -> s
        }
        // "+03:00" biçimini "+0300" yap
        s = s.replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
        return try { fmt.parse(s)?.time ?: 0L } catch (e: Exception) { 0L }
    }
}
