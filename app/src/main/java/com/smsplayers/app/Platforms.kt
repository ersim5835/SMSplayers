package com.smsplayers.app

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// ---------------------------------------------------------------- Kullanıcı listesindeki grup adlarını düzenlemek için yardımcı eşleştirme
// Bu isimler yalnızca kullanıcının kendi M3U gruplarını filtrelemek içindir; uygulama içerik sağlamaz.

class Platform(
    val name: String,
    val short: String,
    @Suppress("UNUSED_PARAMETER") brandColor: Long,
    groupPatterns: List<String>,
    private val titleKeys: List<String>
) {
    /** Marka renkleri kullanılmaz; tüm platform rozetleri tek nötr renkle çizilir. */
    val color: Long = 0xFF4F6D8F

    private val regexes = groupPatterns.map { Regex(it, RegexOption.IGNORE_CASE) }
    fun matchesGroup(g: String) = regexes.any { it.containsMatchIn(g) }
    fun matchesTitle(t: String) = titleKeys.any { t.contains(it, ignoreCase = true) }
}

object Platforms {
    private fun p(name: String, short: String, color: Long, groups: List<String>, titles: List<String> = emptyList()) =
        Platform(name, short, color, groups, titles)

    /** Sıra = Diziler ekranındaki görüntülenme sırası. */
    val all: List<Platform> = listOf(
        p("Netflix", "N", 0xFFE50914, listOf("netflix", "\\bnf\\b", "nflx"), listOf("netflix")),
        p("Disney+", "D+", 0xFF113CCF, listOf("disney"), listOf("disney+", "disney plus")),
        p("Amazon Prime", "P", 0xFF00A8E1, listOf("amazon", "prime\\s*video", "\\bprime\\b", "\\bamzn?\\b"), listOf("amazon prime", "prime video")),
        p("HBO Max", "max", 0xFF5B2BD6, listOf("hbo", "\\bmax\\b"), listOf("hbo max")),
        p("Apple TV+", "tv+", 0xFF3A3A3C, listOf("apple"), listOf("apple tv")),
        p("Paramount+", "P+", 0xFF0064FF, listOf("paramount"), listOf("paramount+")),
        p("Hulu", "H", 0xFF0F9D58, listOf("hulu")),
        p("Peacock", "Pc", 0xFF222222, listOf("peacock")),
        p("Star+", "S+", 0xFFC2185B, listOf("star\\s*\\+", "star\\s*plus")),
        p("Exxen", "E", 0xFFC79100, listOf("exxen"), listOf("exxen")),
        p("BluTV", "blu", 0xFF0A84FF, listOf("blu\\s*tv", "\\bblu\\b"), listOf("blutv")),
        p("Gain", "G", 0xFF7B2FF7, listOf("\\bgain\\b")),
        p("Tabii", "t", 0xFF0E9F6E, listOf("tabii"), listOf("tabii")),
        p("TOD", "TOD", 0xFF6A1B9A, listOf("\\btod\\b", "bein\\s*connect", "digiturk")),
        p("puhutv", "pu", 0xFFFF5A1F, listOf("puhu"), listOf("puhutv")),
        p("TV+", "TV+", 0xFF1E88E5, listOf("turkcell", "\\btv\\s*\\+")),
        p("Discovery+", "d+", 0xFF0057B8, listOf("discovery")),
        p("Crunchyroll", "CR", 0xFFF47521, listOf("crunchyroll")),
        p("MUBI", "M", 0xFF001489, listOf("mubi")),
        p("Showtime", "SHO", 0xFFB00020, listOf("showtime")),
        p("Starz", "STZ", 0xFF1B1B1B, listOf("starz")),
        p("AMC+", "AMC", 0xFF333333, listOf("\\bamc\\b")),
        p("TRT", "TRT", 0xFF0D47A1, listOf("\\btrt\\b")),
        p("ATV", "atv", 0xFFD32F2F, listOf("\\batv\\b")),
        p("Kanal D", "D", 0xFF1565C0, listOf("kanal\\s*d\\b")),
        p("Show TV", "show", 0xFFE65100, listOf("show\\s*tv")),
        p("Star TV", "star", 0xFF283593, listOf("star\\s*tv")),
        p("NOW", "now", 0xFF00897B, listOf("\\bnow\\b", "\\bfox\\b")),
        p("TV8", "8", 0xFF2E7D32, listOf("\\btv\\s*8\\b")),
        p("Kanal 7", "7", 0xFFAD1457, listOf("kanal\\s*7"))
    )

    private val index = all.associateBy { it.name }

    fun byName(name: String): Platform? = index[name]

    fun detect(group: String, sampleTitle: String?): Platform? =
        all.firstOrNull { it.matchesGroup(group) }
            ?: sampleTitle?.let { t -> all.firstOrNull { it.matchesTitle(t) } }
}

// ---------------------------------------------------------------- Ebeveyn denetimi

object Parental {
    private val adult = Regex(
        """(xxx|\badult|\+\s*18|18\s*\+|porn|erotik|erotic|yeti[sş]kin|playboy|hustler|brazzers|\bsexy?\b|for\s+adults)""",
        RegexOption.IGNORE_CASE
    )

    /** Grup adı olmayan girişler için ham kanal adına hızlı bakış ("İ" harfi için yeti.{1,2}kin). */
    private val adultName = Regex(
        """(xxx|\badult|\+\s*18|18\s*\+|porn|erotik|erotic|yeti.{1,2}kin|playboy|hustler|brazzers|\bsexy?\b|for\s+adults)""",
        RegexOption.IGNORE_CASE
    )

    fun isAdultName(name: String) = adultName.containsMatchIn(name)

    /** "YETİŞKİN" gibi büyük harfli Türkçe yazımlar da yakalansın diye metin önce normalize edilir. */
    fun isAdult(text: String) = text.isNotBlank() && adult.containsMatchIn(normTr(text))

    // ---- PIN: rastgele tuzlu PBKDF2 ("tuz$özet"). Eski sürümün düz SHA-256 özeti de doğrulanır. ----
    private const val ITER = 100_000

    private fun pbkdf2(pin: String, salt: ByteArray): String {
        val spec = javax.crypto.spec.PBEKeySpec(pin.toCharArray(), salt, ITER, 256)
        val f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        return f.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
    }

    fun create(pin: String): String {
        val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        return salt.joinToString("") { "%02x".format(it) } + "$" + pbkdf2(pin, salt)
    }

    fun verify(pin: String, stored: String?): Boolean {
        if (stored == null) return false
        val i = stored.indexOf('$')
        val expected: String
        val actual: String
        if (i > 0) {
            val salt = stored.substring(0, i).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            expected = stored.substring(i + 1)
            actual = pbkdf2(pin, salt)
        } else {
            expected = stored
            actual = hash(pin)
        }
        return java.security.MessageDigest.isEqual(expected.toByteArray(), actual.toByteArray())
    }

    /** Eski (v2.0) özet biçimi — yalnızca eski PIN'leri doğrulamak için. */
    fun hash(pin: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest("smsplayers-pin:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }
}

// ---------------------------------------------------------------- Kullanıcılar (kayıtlı listeler)

data class Profile(
    val id: String,
    val name: String,
    val url: String,
    val epg: String = "",
    val color: Int = 0
) {
    val host: String
        get() = runCatching { java.net.URI(url.trim()).host }.getOrNull().orEmpty()
}

object ProfileStore {
    private const val KEY = "profiles"

    fun newId(): String = UUID.randomUUID().toString().take(8)

    fun load(prefs: SharedPreferences): List<Profile> {
        val raw = Secrets.decrypt(prefs.getString(KEY, null)) ?: return migrate(prefs)
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Profile(
                    id = o.getString("id"),
                    name = o.optString("name", "Liste"),
                    url = o.optString("url", ""),
                    epg = o.optString("epg", ""),
                    color = o.optInt("color", 0)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(prefs: SharedPreferences, list: List<Profile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id).put("name", p.name).put("url", p.url)
                    .put("epg", p.epg).put("color", p.color)
            )
        }
        prefs.edit().putString(KEY, Secrets.encrypt(arr.toString())).apply()
    }

    /** Eski sürümdeki tek liste adresini "Listem" adlı kullanıcıya dönüştürür. */
    private fun migrate(prefs: SharedPreferences): List<Profile> {
        val url = prefs.getString("url", "") ?: ""
        if (url.isBlank()) return emptyList()
        val p = Profile(newId(), "Listem", url, prefs.getString("epg", "") ?: "", 0)
        prefs.edit()
            .putString("tileUrls:${p.id}", prefs.getString("tileUrls", "") ?: "")
            .putString("lastProfile", p.id)
            .remove("url").remove("epg").remove("tileUrls")
            .apply()
        save(prefs, listOf(p))
        return listOf(p)
    }
}
