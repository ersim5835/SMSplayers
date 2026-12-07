package com.smsplayers.app

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Ayrıştırılmış listenin ikili önbelleği. Metin (.m3u) listesini her açılışta düzenli ifadelerle yeniden
 * ayrıştırmak onbinlerce satırda saniyeler sürüyordu; bu dosya doğrudan okunur (çok daha hızlı).
 *
 * Dosya, kaynak .m3u önbelleğinin boyutu + değişim zamanına ve uygulama sürümüne bağlıdır: liste yenilenirse ya da
 * uygulama güncellenirse (ayrıştırma kuralları değişmiş olabilir) geçersiz sayılır ve yeniden üretilir.
 */
object PlaylistBin {
    private const val MAGIC = 0x534D5342 // "SMSB"
    private const val FORMAT = 1

    fun write(bin: File, m3u: File, pl: Playlist) {
        val tmp = File(bin.path + ".tmp")
        try {
            val table = ArrayList<String>()
            val index = HashMap<String, Int>()
            fun id(s: String?): Int = if (s == null) -1 else index.getOrPut(s) { table.add(s); table.size - 1 }

            val body = ByteArrayOutputStream(1 shl 20)
            DataOutputStream(body).use { d ->
                d.writeInt(pl.channels.size)
                for (c in pl.channels) {
                    d.writeInt(id(c.name)); d.writeInt(id(c.url)); d.writeInt(id(c.logo)); d.writeInt(id(c.group))
                    d.writeInt(id(c.tvgId)); d.writeByte(c.type.ordinal); d.writeInt(id(c.seriesTitle))
                    d.writeInt(c.season); d.writeInt(c.episode); d.writeInt(id(c.rawGroup))
                    d.writeShort(c.headers.size)
                    for ((k, v) in c.headers) { d.writeInt(id(k)); d.writeInt(id(v)) }
                }
            }
            val epgId = id(pl.epgUrl)

            DataOutputStream(BufferedOutputStream(FileOutputStream(tmp), 64 * 1024)).use { out ->
                out.writeInt(MAGIC); out.writeInt(FORMAT); out.writeInt(BuildConfig.VERSION_CODE)
                out.writeLong(m3u.length()); out.writeLong(m3u.lastModified())
                out.writeInt(epgId)
                out.writeInt(table.size)
                for (s in table) {
                    val bytes = s.toByteArray(Charsets.UTF_8)
                    out.writeInt(bytes.size)
                    out.write(bytes)
                }
                body.writeTo(out)
            }
            if (!tmp.renameTo(bin)) { bin.delete(); tmp.renameTo(bin) }
        } finally {
            tmp.delete()
        }
    }

    /** Geçerli bir ikili önbellek varsa listeyi okur; yoksa / eskiyse / bozuksa null. */
    fun read(bin: File, m3u: File): Playlist? {
        if (!bin.exists() || !m3u.exists()) return null
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(bin), 64 * 1024)).use { inp ->
                if (inp.readInt() != MAGIC || inp.readInt() != FORMAT || inp.readInt() != BuildConfig.VERSION_CODE) return null
                if (inp.readLong() != m3u.length() || inp.readLong() != m3u.lastModified()) return null
                val epgId = inp.readInt()
                val n = inp.readInt()
                val table = arrayOfNulls<String>(n)
                for (i in 0 until n) {
                    val bytes = ByteArray(inp.readInt())
                    inp.readFully(bytes)
                    table[i] = String(bytes, Charsets.UTF_8)
                }
                fun s(i: Int): String? = if (i < 0) null else table[i]

                val types = ContentType.values()
                val count = inp.readInt()
                val list = ArrayList<Channel>(count)
                repeat(count) {
                    val name = inp.readInt(); val url = inp.readInt(); val logo = inp.readInt(); val group = inp.readInt()
                    val tvg = inp.readInt(); val type = inp.readByte().toInt(); val st = inp.readInt()
                    val season = inp.readInt(); val episode = inp.readInt(); val raw = inp.readInt()
                    val hc = inp.readShort().toInt()
                    val headers: Map<String, String> =
                        if (hc == 0) emptyMap()
                        else HashMap<String, String>().also { m ->
                            repeat(hc) { m[s(inp.readInt()) ?: ""] = s(inp.readInt()) ?: "" }
                        }
                    list += Channel(
                        name = s(name) ?: "", url = s(url) ?: "", logo = s(logo), group = s(group) ?: "Diğer",
                        tvgId = s(tvg), type = types[type], seriesTitle = s(st), season = season, episode = episode,
                        headers = headers, rawGroup = s(raw)
                    )
                }
                Playlist(list, s(epgId))
            }
        } catch (e: Exception) {
            null
        }
    }
}
