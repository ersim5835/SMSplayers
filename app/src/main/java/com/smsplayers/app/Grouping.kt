package com.smsplayers.app

import java.util.Calendar

/**
 * Alt kategori (gruplama) biçimi. AUTO = o kategorinin varsayılanı:
 * kanallar → ülke › tür, filmler → yıla göre, diziler → A–Z.
 */
enum class GroupMode { AUTO, PLAYLIST, ALPHA, PLATFORM }

/** Ayarlar → Alt kategoriler. */
data class GroupOptions(
    val live: GroupMode = GroupMode.AUTO,
    val movies: GroupMode = GroupMode.AUTO,
    val series: GroupMode = GroupMode.AUTO,
    val moviesRecent: Boolean = true,
    val moviesNew: Boolean = true,
    val seriesRecent: Boolean = true
)

/** Sanal gruplar (listedeki bir gruba bağlı değil; tüm içerik üzerinde hesaplanır). */
const val RECENT_KEY = "★son-eklenenler"
const val NEW_KEY = "★yeni-vizyon"
const val RECENT_LIMIT = 200

private val idRe = Regex("""/(\d{1,12})(?:\.[A-Za-z0-9]{2,5})?$""")
private val parenYear = Regex("""\(((?:19|20)\d{2})\)""")
private val anyYear = Regex("""(?<!\d)((?:19|20)\d{2})(?!\d)""")

/** Xtream tarzı film/dizi adreslerindeki içerik numarası (…/12345.mkv). Yoksa -1. Numara büyüdükçe içerik yenidir. */
fun streamId(url: String): Long =
    idRe.find(url.substringBefore('?'))?.groupValues?.get(1)?.toLongOrNull() ?: -1L

/** Film adındaki / grubundaki yayın yılı (parantez içindeki yıl öncelikli); bulunamazsa 0. */
fun yearOf(c: Channel): Int {
    parenYear.find(c.name)?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
    val limit = Calendar.getInstance().get(Calendar.YEAR) + 1
    var best = 0
    for (m in anyYear.findAll(c.name + " " + c.rawGroup.orEmpty())) {
        val y = m.groupValues[1].toIntOrNull() ?: continue
        if (y <= limit && y > best) best = y
    }
    return best
}

/** Seçilen gruplama biçimine göre bir içeriğin grup adı. Yetişkin içerik her zaman ayrı grupta kalır. */
fun groupFor(c: Channel, mode: GroupMode): String {
    if (c.group == ADULT_GROUP) return ADULT_GROUP
    val raw = c.rawGroup?.trim().orEmpty()
    return when (mode) {
        GroupMode.AUTO -> c.group
        GroupMode.PLAYLIST -> raw.ifBlank { "Diğer" }
        GroupMode.ALPHA -> M3uParser.letterKey(c.name)
        GroupMode.PLATFORM -> Platforms.detect(raw, c.name)?.name ?: raw.ifBlank { "Diğer" }
    }
}

/** Platforma göre gruplama yalnızca tam (APK) sürümde sunulur. */
fun GroupMode.allowed(): GroupMode =
    if (this == GroupMode.PLATFORM && !BuildConfig.FULL_BUILD) GroupMode.AUTO else this
