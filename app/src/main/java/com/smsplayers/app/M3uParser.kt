package com.smsplayers.app

import org.json.JSONObject
import java.net.URLDecoder

enum class ContentType { LIVE, MOVIE, SERIES }

/** Yetişkin içerik için ayrılan sabit grup adı (ebeveyn denetimi bu gruba kilit koyar). */
const val ADULT_GROUP = "Yetişkin"

/**
 * Türkçe harfleri tek biçime indirger: "SİNEMA", "Sinema", "sınema" -> "sinema".
 * Kotlin'in lowercase()'i "İ" harfini "i̇" (2 karakter) yaptığı için eşleşmeler kaçıyordu.
 */
fun normTr(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
        sb.append(
            when (ch) {
                'İ', 'I', 'ı', 'î', 'Î' -> 'i'
                'â', 'Â' -> 'a'
                'û', 'Û' -> 'u'
                else -> ch.lowercaseChar()
            }
        )
    }
    return sb.toString()
}

data class Channel(
    val name: String,
    val url: String,
    val logo: String?,
    val group: String,
    val tvgId: String?,
    val type: ContentType = ContentType.LIVE,
    val seriesTitle: String? = null,
    val season: Int = 0,
    val episode: Int = 0,
    /** Kanala özel HTTP başlıkları (User-Agent, Referer...). */
    val headers: Map<String, String> = emptyMap(),
    /** Listedeki orijinal group-title (platform tespiti ve ebeveyn denetimi için). */
    val rawGroup: String? = null
)

data class Playlist(val channels: List<Channel>, val epgUrl: String?)

object M3uParser {
    private val attr = Regex("""([\w-]+)=(?:"([^"]*)"|'([^']*)')""")
    private val sxe = Regex("""^(.*?)[\s._\-:|]*[Ss](\d{1,2})\s*[._-]?\s*[Ee](\d{1,3})""")
    private val nxm = Regex("""^(.*?)[\s._\-:|]*(?<!\d)(\d{1,2})[xX](\d{1,3})\b""")
    private val epRe = Regex(
        """^(.*?)[\s._\-:|]*(?:b[oö]l[uü]m|episode|ep\.?)\s*(\d{1,4})""",
        RegexOption.IGNORE_CASE
    )
    private val langPrefix = Regex("""^\[?[A-Za-z]{2,3}\]?\s*[:|]\s*""")
    private val tokenSplit = Regex("""[^\p{L}\p{N}+]+""")
    private val yearRegex = Regex("""\b((?:19|20)\d{2})\b""")
    private val vodExt = listOf(".mp4", ".mkv", ".avi", ".mov", ".wmv", ".flv", ".m4v", ".webm")
    private val seriesKw = listOf("series", "dizi", "tv show", "tvshow", "season", "sezon")

    private val countryAliases = listOf(
        "Türkiye" to listOf("tr", "turkey", "türkiye", "turkiye", "turk", "turkish"),
        "ABD" to listOf("us", "usa", "united states", "america", "amerikan"),
        "İngiltere" to listOf("uk", "gb", "britain", "england", "british", "ingiltere"),
        "Almanya" to listOf("de", "ger", "germany", "almanya", "deutsch"),
        "Fransa" to listOf("fr", "france", "fransa", "french"),
        "İtalya" to listOf("it", "italy", "italya", "italian"),
        "İspanya" to listOf("es", "spain", "ispanya", "spanish"),
        "Portekiz" to listOf("pt", "portugal", "portekiz"),
        "Hollanda" to listOf("nl", "netherlands", "holland", "hollanda"),
        "Belçika" to listOf("be", "belgium", "belçika", "belcika"),
        "Yunanistan" to listOf("gr", "greece", "yunan"),
        "Rusya" to listOf("ru", "russia", "rusya", "russian"),
        "Ukrayna" to listOf("ua", "ukraine", "ukrayna"),
        "Polonya" to listOf("pl", "poland", "polonya"),
        "Romanya" to listOf("ro", "romania", "romanya"),
        "Bulgaristan" to listOf("bg", "bulgaria", "bulgar"),
        "Azerbaycan" to listOf("az", "azerbaijan", "azerbaycan"),
        "Kıbrıs" to listOf("cy", "cyprus", "kıbrıs", "kibris"),
        "Arap" to listOf("ar", "arab", "arabic", "saudi", "uae", "egypt", "qatar", "kuwait"),
        "Hindistan" to listOf("in", "india", "hindistan", "hindi"),
        "Pakistan" to listOf("pk", "pakistan"),
        "Bangladeş" to listOf("bd", "bangladesh"),
        "Çin" to listOf("cn", "china", "chinese"),
        "Japonya" to listOf("jp", "japan", "japonya", "japanese"),
        "Kore" to listOf("kr", "korea", "korean"),
        "Brezilya" to listOf("br", "brazil", "brezilya", "brasil"),
        "Meksika" to listOf("mx", "mexico", "meksika"),
        "Kanada" to listOf("ca", "canada", "kanada"),
        "Avustralya" to listOf("au", "australia", "avustralya"),
        "Balkan" to listOf("balkan", "serbia", "croatia", "bosnia", "albania"),
        "Afrika" to listOf("africa", "afrika"),
        "Latin" to listOf("latin", "latino"),
        "Uluslararası" to listOf("int", "international", "world", "global")
    )

    // ---- Alt kategori / ipucu anahtar sözcükleri: tek sözcük -> bit maskesi (sözcük başı eşleşmesi) ----
    private const val HINT_BIT = 1 shl 9
    private const val CAT_MASK = (1 shl 9) - 1

    private val catNames = listOf("Spor", "Haber", "Sinema", "Belgesel", "Çocuk", "Müzik", "Ulusal", "Dinî", "Yerel")
    private val catWords: List<List<String>> = listOf(
        listOf("spor", "sport", "bein", "nba", "eurosport", "dazn", "ufc", "formula", "golf", "tennis", "lig tv", "gs tv", "fb tv", "bjk tv", "ssport", "s sport", "trt spor", "a spor", "smart spor"),
        listOf("haber", "news", "nachrichten", "noticias", "infos", "actualites", "novosti", "cnn", "ntv", "tgrt", "bloomberg", "halk tv", "sözcü", "sozcu", "tv100", "habertürk", "ahaber"),
        listOf("sinema", "cinema", "movie", "kino", "cine", "kinema", "film", "hbo", "box office", "yeşilçam", "yesilcam", "moviebox"),
        listOf("belgesel", "documentary", "dokumentation", "documentaire", "documentales", "documentari", "discovery", "nat geo", "national geographic", "history", "dmax", "animal planet", "viasat"),
        listOf("çocuk", "cocuk", "kids", "kinder", "enfants", "infantil", "bambini", "detskiy", "cartoon", "baby", "minika", "nickelodeon", "nick jr", "cartoon network", "disney junior"),
        listOf("müzik", "muzik", "music", "musik", "musique", "musica", "muzyka", "mtv", "kral", "number1", "dream tv", "powerturk", "power türk"),
        listOf("ulusal", "national", "atv", "show tv", "star tv", "kanal d", "fox tv", "tv8", "trt 1", "trt1", "now tv", "kanal7"),
        listOf("diyanet", "kur'an", "kuran", "islam", "semerkand"),
        listOf("yerel", "local", "belediye")
    )
    private val hintWords = listOf("trt", "atv", "show tv", "star tv", "kanal d", "tv8", "now tv", "fox tv", "bein", "ssport", "a spor", "ulusal")

    private val kwSingle = HashMap<String, Int>()
    private val kwMulti = ArrayList<Pair<String, Int>>()
    private var kwMaxLen = 0

    init {
        fun add(w: String, bit: Int) {
            val n = normTr(w)
            if (n.all { it.isLetterOrDigit() }) {
                kwSingle[n] = (kwSingle[n] ?: 0) or bit
                if (n.length > kwMaxLen) kwMaxLen = n.length
            } else kwMulti += n to bit
        }
        catWords.forEachIndexed { i, ws -> ws.forEach { add(it, 1 shl i) } }
        hintWords.forEach { add(it, HINT_BIT) }
    }

    private fun tok(n: String): List<String> = n.split(tokenSplit).filter { it.isNotEmpty() }

    /** Sözcük başı eşleşmesiyle kategori / ipucu bit maskesi (tek geçişte, regex'siz). */
    private fun kwMask(tokens: List<String>, n: String): Int {
        var m = 0
        for (t in tokens) {
            val maxL = minOf(t.length, kwMaxLen)
            for (len in 3..maxL) kwSingle[t.substring(0, len)]?.let { m = m or it }
        }
        for ((k, bit) in kwMulti) if (k in n) m = m or bit
        return m
    }

    private fun subcategory(mask: Int): String {
        for (i in catNames.indices) if (mask and (1 shl i) != 0) return catNames[i]
        return "Genel"
    }

    // ---- Ülke tespiti: ilk sözcük kodu ("DE: ...") + sözlük aramaları (hepsi O(sözcük sayısı)) ----
    private val ambiguousCodes = setOf("in", "it")
    private val codePrefix = Regex("""^\s*[A-Za-z]{2}\s*[:|]""")

    private val allAliases: List<Pair<String, String>> =
        countryAliases.flatMap { (name, al) -> al.map { normTr(it) to name } }
    private val firstTokenMap: Map<String, String> = allAliases.toMap()
    private val skipAlias = setOf("world", "global")
    private val exactAlias: Map<String, String> =
        allAliases.filter { it.first.length >= 4 && ' ' !in it.first && it.first !in skipAlias }.toMap()
    private val prefixAlias: Map<String, String> = exactAlias.filterKeys { it.length >= 5 }
    private val prefixMaxLen = prefixAlias.keys.maxOfOrNull { it.length } ?: 5
    private val multiAlias: List<Pair<String, String>> = allAliases.filter { ' ' in it.first && it.first.length >= 4 }
    private val countryNameMap: Map<String, String> =
        countryAliases.map { normTr(it.first) to it.first }.filter { it.first.length >= 4 }.toMap()

    private fun matchCountryTokens(tokens: List<String>, n: String, raw: String): String? {
        if (tokens.isEmpty()) return null
        firstTokenMap[tokens[0]]?.let { name ->
            if (tokens[0] !in ambiguousCodes || codePrefix.containsMatchIn(raw)) return name
        }
        for (t in tokens) {
            exactAlias[t]?.let { return it }
            for (len in 5..minOf(t.length, prefixMaxLen)) prefixAlias[t.substring(0, len)]?.let { return it }
        }
        for ((a, name) in multiAlias) if (a in n) return name
        for (t in tokens) countryNameMap[t]?.let { return it }
        return null
    }

    internal fun letterKey(title: String): String {
        val c = title.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
        return when {
            c == null -> "#"
            c.isDigit() -> "0-9"
            else -> c.toString()
        }
    }

    private fun yearKey(name: String, group: String?): String {
        val blob = listOfNotNull(name, group).joinToString(" ")
        var best: Int? = null
        for (m in yearRegex.findAll(blob)) {
            val y = m.groupValues[1].toIntOrNull() ?: continue
            if (y in 1900..2099 && (best == null || y > best)) best = y
        }
        return best?.toString() ?: "Yıl yok"
    }

    /** Aynı grup adı yüzlerce kanalda tekrarlanır: grup başına sonuçlar bir kez hesaplanır. */
    private class GInfo(val country: String?, val mask: Int)

    private class Ctx {
        val groups = HashMap<String, GInfo>()
        val adult = HashMap<String, Boolean>()
        val norm = HashMap<String, String>()
    }

    /** Canli: ulke | Film: yil | Dizi: A-Z. Yetişkin içerik her zaman ayrı bir grupta toplanır. */
    private fun deriveGroup(name: String, type: ContentType, existingGroup: String?, adult: Boolean, ctx: Ctx): String {
        if (adult) return ADULT_GROUP
        return when (type) {
            ContentType.LIVE -> {
                val gi = ctx.groups.getOrPut(existingGroup ?: "") {
                    if (existingGroup.isNullOrBlank()) GInfo(null, 0) else {
                        val n = normTr(existingGroup).trim()
                        val t = tok(n)
                        GInfo(matchCountryTokens(t, n, existingGroup), kwMask(t, n))
                    }
                }
                var country = gi.country
                var mask = gi.mask
                if (country == null || (mask and CAT_MASK) == 0) {
                    val n = normTr(name)
                    val t = tok(n)
                    if (country == null) country = matchCountryTokens(t, n, name)
                    mask = mask or kwMask(t, n)
                }
                if (country == null && (mask and CAT_MASK) != 0 && (mask and HINT_BIT) != 0) country = "Türkiye"
                val c = country ?: "Diğer"
                c + " · " + subcategory(mask)
            }
            ContentType.MOVIE -> yearKey(name, existingGroup)
            ContentType.SERIES -> letterKey(name)
        }
    }

    private fun classify(name: String, url: String, group: String, ctx: Ctx): ContentType {
        val path = url.substringBefore('?').lowercase()
        return when {
            "/series/" in path -> ContentType.SERIES
            "/movie/" in path -> ContentType.MOVIE
            "/live/" in path -> ContentType.LIVE
            vodExt.any { path.endsWith(it) } ->
                if (sxe.containsMatchIn(name) || nxm.containsMatchIn(name) ||
                    ctx.norm.getOrPut(group) { normTr(group) }.let { g -> seriesKw.any { g.contains(it) } }
                ) ContentType.SERIES else ContentType.MOVIE
            else -> ContentType.LIVE
        }
    }

    private fun headerName(k: String): String = when (k.trim().lowercase()) {
        "user-agent", "http-user-agent" -> "User-Agent"
        "referer", "referrer", "http-referrer", "http-referer" -> "Referer"
        "origin", "http-origin" -> "Origin"
        "cookie" -> "Cookie"
        else -> k.trim()
    }

    private fun splitPipe(raw: String): Pair<String, Map<String, String>> {
        val i = raw.indexOf('|')
        if (i < 0) return raw to emptyMap()
        val out = LinkedHashMap<String, String>()
        raw.substring(i + 1).split('&').forEach { kv ->
            val k = kv.substringBefore('=').trim()
            val v = kv.substringAfter('=', "").trim()
            if (k.isNotEmpty() && v.isNotEmpty()) {
                out[headerName(k)] = runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(v)
            }
        }
        return raw.substring(0, i).trim() to out
    }

    /** `"` / `'` tırnakları dışındaki ilk virgülün yeri (kanal adının başlangıcı). */
    private fun nameComma(line: String): Int {
        var q = '\u0000'
        for (i in line.indices) {
            val c = line[i]
            if (q != '\u0000') {
                if (c == q) q = '\u0000'
            } else if ((c == '"' || c == '\'') && i > 0 && line[i - 1] == '=') {
                q = c
            } else if (c == ',') return i
        }
        return -1
    }

    private fun attrsOf(text: String): Map<String, String> {
        val m = LinkedHashMap<String, String>()
        for (r in attr.findAll(text)) {
            m[r.groupValues[1].lowercase()] = r.groupValues[2].ifEmpty { r.groupValues[3] }
        }
        return m
    }

    fun parse(lines: Sequence<String>, onProgress: ((Int) -> Unit)? = null): Playlist {
        val ctx = Ctx()
        val result = ArrayList<Channel>()
        var epgUrl: String? = null
        var name: String? = null
        var logo: String? = null
        var tvgId: String? = null
        var groupAttr: String? = null
        var extGrp: String? = null
        var headers = LinkedHashMap<String, String>()

        for (raw in lines) {
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTM3U") -> {
                    val a = attrsOf(line)
                    epgUrl = (a["url-tvg"] ?: a["x-tvg-url"])?.split(",")?.firstOrNull()?.trim()
                }
                line.startsWith("#EXTINF") -> {
                    val ci = nameComma(line)
                    val head = if (ci >= 0) line.substring(0, ci) else line
                    val a = attrsOf(head)
                    logo = a["tvg-logo"]?.takeIf { it.isNotBlank() }
                    tvgId = a["tvg-id"]?.takeIf { it.isNotBlank() }
                    groupAttr = a["group-title"]?.takeIf { it.isNotBlank() }
                    val title = if (ci >= 0) line.substring(ci + 1).trim() else ""
                    name = title.ifBlank { a["tvg-name"] ?: "Kanal" }
                    // #EXTVLCOPT satırları EXTINF'ten önce gelmiş olabilir: başlıkları silme, üzerine ekle
                    for (k in listOf("user-agent", "http-user-agent", "referer", "http-referrer", "http-referer")) {
                        a[k]?.takeIf { it.isNotBlank() }?.let { headers[headerName(k)] = it }
                    }
                }
                line.startsWith("#EXTVLCOPT", ignoreCase = true) -> {
                    val opt = line.substringAfter(':').trim()
                    val k = opt.substringBefore('=').trim().lowercase()
                    val v = opt.substringAfter('=', "").trim()
                    if (v.isNotEmpty() && k in setOf("http-user-agent", "http-referrer", "http-referer", "http-origin")) {
                        headers[headerName(k)] = v
                    }
                }
                line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                    try {
                        val j = JSONObject(line.substringAfter(':'))
                        j.keys().forEach { k ->
                            j.optString(k).takeIf { it.isNotBlank() }?.let { headers[headerName(k)] = it }
                        }
                    } catch (_: Exception) {
                    }
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    extGrp = line.substringAfter(':').trim().ifBlank { null }
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val (url, pipeHeaders) = splitPipe(line)
                    val n = name ?: url
                    val grp = groupAttr ?: extGrp
                    val type = classify(n, url, grp ?: "", ctx)
                    // Grup adı varsa yalnızca ona bakılır (grup başına önbellekli); yoksa kanal adına
                    val adult = if (grp != null) ctx.adult.getOrPut(grp) { Parental.isAdult(grp) } else Parental.isAdultName(n)
                    val group = deriveGroup(n, type, grp, adult, ctx)
                    var st: String? = null
                    var s = 0
                    var e = 0
                    if (type == ContentType.SERIES) {
                        val m = sxe.find(n) ?: nxm.find(n)
                        if (m != null) {
                            st = m.groupValues[1].trim().ifBlank { null }
                            s = m.groupValues[2].toInt()
                            e = m.groupValues[3].toInt()
                        } else {
                            epRe.find(n)?.let { r ->
                                st = r.groupValues[1].trim().ifBlank { null }
                                s = 1
                                e = r.groupValues[2].toInt()
                            }
                        }
                        st = st?.replace(langPrefix, "")?.trim()?.ifBlank { null }
                    }
                    val h = if (pipeHeaders.isEmpty()) headers.toMap() else headers + pipeHeaders
                    result += Channel(n, url, logo, group, tvgId, type, st, s, e, h, grp)
                    if (onProgress != null && result.size % 5000 == 0) onProgress(result.size)
                    name = null
                    logo = null
                    tvgId = null
                    groupAttr = null
                    extGrp = null
                    headers = LinkedHashMap()
                }
            }
        }
        return Playlist(result, epgUrl)
    }
}
