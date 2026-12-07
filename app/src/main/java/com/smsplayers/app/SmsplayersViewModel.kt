package com.smsplayers.app

import android.app.Application
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.isActive
import java.util.zip.GZIPInputStream

const val MAX_TILES = 6

/** Açılışta bu süreden yeni bir liste önbelleği varsa yeniden indirilmez. */
private const val CACHE_TTL_MS = 6L * 60 * 60 * 1000
private const val EPG_TTL_MS = 6L * 60 * 60 * 1000
const val FAV_KEY = "★favoriler"

enum class SettingsPage { MAIN, PLAYER, NETWORK, PARENTAL, LISTS, GROUPING, PROFILES, ABOUT, LEGAL }

/** Görüntü oranı: 0 = sığdır, 1 = ekranı doldur (uzat), 2 = yakınlaştır (kırp). */
const val RESIZE_FIT = 0
const val RESIZE_FILL = 1
const val RESIZE_ZOOM = 2

// ---- Ekranlar ----
sealed interface Screen {
    data object Login : Screen
    data object Home : Screen
    data object Live : Screen          // kanal alt grupları
    data object Movies : Screen        // film alt grupları
    data object SeriesList : Screen    // dizi alt grupları
    data class Items(val kind: ContentType, val group: String?) : Screen  // bir alt grubun içeriği (group=null: tümü)
    /** Ülke alt kategorileri (örn. Türkiye → Spor, Ulusal…) */
    data class SubGroups(val kind: ContentType, val parent: String) : Screen
    data class Episodes(val title: String) : Screen
    data object Player : Screen
    data class Settings(val page: SettingsPage = SettingsPage.MAIN) : Screen
}

// ---- Liste öğeleri ----
data class Entry(
    val id: String,
    val title: String,
    val subtitle: String,
    val logo: String?,
    val group: String,
    val channel: Channel? = null,
    val seriesTitle: String? = null,
    /** Eklenme sırası (büyük = daha yeni): adresteki içerik numarası ya da listedeki konum. */
    val order: Long = 0L,
    /** Filmlerde yayın yılı (bilinmiyorsa 0). */
    val year: Int = 0
)

data class GroupInfo(val name: String, val count: Int, val platform: Platform? = null)

class Sections(
    val live: List<Entry>,
    val movies: List<Entry>,
    val series: List<Entry>,
    val episodes: Map<String, List<Channel>>,
    val liveGroups: List<GroupInfo>,
    val movieGroups: List<GroupInfo>,
    val seriesGroups: List<GroupInfo>
) {
    companion object {
        val EMPTY = Sections(emptyList(), emptyList(), emptyList(), emptyMap(), emptyList(), emptyList(), emptyList())
    }
}

/**
 * Listeyi Kanallar / Filmler / Diziler olarak ayırır; alt gruplar [GroupOptions] ile seçilen biçime göre kurulur.
 */
fun buildSections(channels: List<Channel>, opts: GroupOptions): Sections {
    val live = ArrayList<Entry>()
    val movies = ArrayList<Entry>()
    val seriesMap = LinkedHashMap<String, MutableList<Channel>>()
    val seriesLastPos = HashMap<String, Int>()
    val seriesMaxId = HashMap<String, Long>()
    val moviePlatform = HashMap<String, Platform>()

    // Adreslerdeki içerik numarası güvenilir mi? (güvenilirse "son eklenenler" numaraya, değilse listedeki konuma göre)
    var vodCount = 0
    var vodWithId = 0
    for (c in channels) if (c.type != ContentType.LIVE) {
        vodCount++
        if (streamId(c.url) >= 0) vodWithId++
    }
    val useIds = vodCount > 0 && vodWithId * 10 >= vodCount * 6

    var pos = 0
    for (c in channels) {
        pos++
        when (c.type) {
            ContentType.LIVE -> {
                val g = groupFor(c, opts.live)
                live += Entry(c.url, c.name, g, c.logo, g, channel = c)
            }
            ContentType.MOVIE -> {
                val g = groupFor(c, opts.movies)
                if (opts.movies == GroupMode.PLATFORM && g != ADULT_GROUP) Platforms.byName(g)?.let { moviePlatform[g] = it }
                movies += Entry(
                    c.url, c.name, g, c.logo, g, channel = c,
                    order = if (useIds) maxOf(streamId(c.url), 0L) else pos.toLong(),
                    year = yearOf(c)
                )
            }
            ContentType.SERIES -> {
                val t = c.seriesTitle ?: c.name
                seriesMap.getOrPut(t) { mutableListOf() } += c
                seriesLastPos[t] = pos
                val id = streamId(c.url)
                if (id > (seriesMaxId[t] ?: -1L)) seriesMaxId[t] = id
            }
        }
    }

    // Diziler: listedeki sırayla (grup sırası için), sonra ada göre sıralı gösterim
    val byPlatform = opts.series == GroupMode.PLATFORM
    val byPlaylist = opts.series == GroupMode.PLAYLIST
    val seriesPlatform = HashMap<String, Platform>()
    val seriesInOrder = seriesMap.map { (title, eps) ->
        val adult = eps.any { it.group == ADULT_GROUP }
        // Orijinal group-title (ayrıştırıcı saklıyor); platform tespiti buna bakar
        val original = eps.groupingBy { it.rawGroup.orEmpty() }.eachCount().maxByOrNull { it.value }?.key.orEmpty()
        val platform = if (byPlatform && !adult) Platforms.detect(original, eps.firstOrNull()?.name) else null
        val group = when {
            adult -> ADULT_GROUP
            platform != null -> platform.name
            byPlatform || byPlaylist -> original.ifBlank { "Diğer" }
            else -> M3uParser.letterKey(title)
        }
        if (platform != null) seriesPlatform[group] = platform
        Entry(
            id = "series:$title",
            title = title,
            subtitle = if (platform != null && original.isNotBlank() && original != platform.name) "${eps.size} bölüm · $original" else "${eps.size} bölüm",
            logo = eps.firstNotNullOfOrNull { it.logo },
            group = group,
            seriesTitle = title,
            order = if (useIds) maxOf(seriesMaxId[title] ?: 0L, 0L) else (seriesLastPos[title] ?: 0).toLong()
        )
    }
    val series = seriesInOrder.sortedBy { it.title.lowercase() }
    val episodes = seriesMap.mapValues { (_, v) -> v.sortedWith(compareBy({ it.season }, { it.episode }, { it.name })) }

    fun groupsInOrder(list: List<Entry>, platforms: Map<String, Platform>): List<GroupInfo> {
        val counts = LinkedHashMap<String, Int>()
        for (e in list) counts[e.group] = (counts[e.group] ?: 0) + 1
        return counts.map { GroupInfo(it.key, it.value, platforms[it.key]) }
    }

    val seriesGroups = groupsInOrder(seriesInOrder, seriesPlatform).let { g ->
        if (!byPlatform) g
        else {
            // Önce bilinen platform grupları, sonra diğer gruplar listedeki sırayla
            val rank = Platforms.all.withIndex().associate { it.value.name to it.index }
            g.sortedBy { rank[it.name] ?: Int.MAX_VALUE }
        }
    }
    val movieGroups = groupsInOrder(movies, moviePlatform).sortedWith(
        compareByDescending<GroupInfo> { it.name.toIntOrNull() ?: -1 }.thenBy { it.name }
    )
    // Canlı: ülke bazlı üst grup (Türkiye · Spor → Türkiye); Türkiye en üstte
    val liveRaw = groupsInOrder(live, emptyMap())
    val liveCountryCounts = LinkedHashMap<String, Int>()
    for (g in liveRaw) {
        val country = g.name.substringBefore(" · ", g.name)
        liveCountryCounts[country] = (liveCountryCounts[country] ?: 0) + g.count
    }
    val liveGroups = liveCountryCounts.map { GroupInfo(it.key, it.value, null) }
        .sortedWith(compareBy({ if (it.name == "Türkiye") 0 else 1 }, { it.name.lowercase() }))
    return Sections(live, movies, series, episodes, liveGroups, movieGroups, seriesGroups)
}

/** Liste ekranlarının arama/kaydırma durumu (oynatıcıdan dönünce korunur). */
class BrowseState {
    var query by mutableStateOf("")
    var onlyFav by mutableStateOf(false)
    val listState = LazyListState()
    /** TV kumandasıyla seçili satır; oynatıcıdan dönünce korunur. */
    var focusedIndex by mutableIntStateOf(0)
    /** Dokunmatik cihazda: bu listeden en az bir öğe seçildi mi? (seçili satırı ancak o zaman vurgula) */
    var picked by mutableStateOf(false)
}

/** PIN sorulması gereken bir işlem. */
class PinRequest(val title: String, val onSuccess: () -> Unit)

class SmsplayersViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("smsplayers", 0)

    val isTv: Boolean = (app.getSystemService(android.content.Context.UI_MODE_SERVICE) as android.app.UiModeManager)
        .currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION

    /** Picture-in-picture penceresindeyken yalnızca video gösterilir. */
    var inPip by mutableStateOf(false)

    // ---- Bağlantı ----
    var net by mutableStateOf(NetSettings.load(prefs)); private set
    var client: OkHttpClient by mutableStateOf(Http.build(net)); private set

    fun updateNet(n: NetSettings) {
        net = n
        n.save(prefs)
        client = Http.build(n)
    }

    val vpn = VpnController(app, prefs, viewModelScope) {
        // Ağ değişti: eski bağlantıları kapat ki yeni istekler VPN'den / VPN'siz geçsin
        runCatching { client.connectionPool.evictAll() }
    }

    /** Uygulama güncelleme denetimi (GitHub Releases). Yalnızca tam/APK sürümde etkindir; Play sürümlerinde boştur. */
    val updater = UpdateController(app, prefs, viewModelScope)

    // ---- Gezinme ----
    var stack by mutableStateOf<List<Screen>>(listOf(Screen.Login)); private set
    val screen: Screen get() = stack.last()

    fun navigate(s: Screen) { stack = stack + s }
    fun back(): Boolean {
        pinPickSlot = null
        if (stack.size <= 1) return false
        if (stack.last() == Screen.Player) prefs.edit().putBoolean(key("resumePlayer"), false).apply()
        stack = stack.dropLast(1)
        return true
    }

    // ---- Kullanıcılar (kayıtlı listeler) ----
    var profiles by mutableStateOf(ProfileStore.load(prefs)); private set
    var current by mutableStateOf<Profile?>(null); private set
    var loadingId by mutableStateOf<String?>(null); private set
    /** Liste yüklenirken kullanıcıya gösterilen aşama / ilerleme metni. */
    var loadStatus by mutableStateOf(""); private set
    val loading: Boolean get() = loadingId != null
    var error by mutableStateOf<String?>(null); private set
    var autoLogin by mutableStateOf(prefs.getBoolean("autoLogin", true)); private set

    /** Kullanıcı yasal metinleri kabul etti mi? (ilk açılış ekranı) */
    var tosAccepted by mutableStateOf(prefs.getInt("tosVersion", 0) >= Legal.TOS_VERSION); private set
    fun acceptTos() {
        tosAccepted = true
        prefs.edit().putInt("tosVersion", Legal.TOS_VERSION).apply()
        updater.autoCheckOnStart()
    }

    /** Android TV: daha kalın odak çerçevesi (kumanda). */
    var tvLargeFocus by mutableStateOf(prefs.getBoolean("tvLargeFocus", true)); private set
    fun changeTvLargeFocus(v: Boolean) { tvLargeFocus = v; prefs.edit().putBoolean("tvLargeFocus", v).apply() }

    /** Android TV: listelerde satır yüksekliğini artır (okunabilirlik). */
    var tvComfortableRows by mutableStateOf(prefs.getBoolean("tvComfortableRows", true)); private set
    fun changeTvComfortableRows(v: Boolean) { tvComfortableRows = v; prefs.edit().putBoolean("tvComfortableRows", v).apply() }

    /** Android TV: canlıda varsayılan tek ekran (çoklu ızgara kumandada zor). */
    var tvSingleLive by mutableStateOf(prefs.getBoolean("tvSingleLive", false)); private set
    fun changeTvSingleLive(v: Boolean) { tvSingleLive = v; prefs.edit().putBoolean("tvSingleLive", v).apply() }

    fun changeAutoLogin(v: Boolean) { autoLogin = v; prefs.edit().putBoolean("autoLogin", v).apply() }

    fun nextColor(): Int = profiles.size % ProfileGradients.size

    fun saveProfile(p: Profile) {
        val i = profiles.indexOfFirst { it.id == p.id }
        profiles = if (i >= 0) profiles.toMutableList().also { it[i] = p } else profiles + p
        ProfileStore.save(prefs, profiles)
        if (current?.id == p.id) {
            val urlChanged = current?.url != p.url || current?.epg != p.epg
            current = p
            if (urlChanged) load()
        }
    }

    fun deleteProfile(p: Profile) {
        profiles = profiles.filter { it.id != p.id }
        ProfileStore.save(prefs, profiles)
        val e = prefs.edit()
        prefs.all.keys.filter { it.endsWith(":${p.id}") || it.contains(":${p.id}:") }.forEach { e.remove(it) }
        e.apply()
        runCatching {
            val dir = getApplication<Application>().filesDir
            File(dir, "pl_${p.id}.m3u").delete()
            File(dir, "pl_${p.id}.bin").delete()
            File(dir, "pl_epg_${p.id}.xml").delete()
        }
        if (current?.id == p.id) {
            current = null
            clearLoaded()
            stack = listOf(Screen.Login)
        }
    }

    /** Kullanıcıyı seç: listeyi indir ve kategori menüsüne geç. */
    fun open(p: Profile) {
        if (loadingId == p.id) { cancelLoad(); return }
        if (current?.id == p.id && channels.isNotEmpty()) {
            stack = listOf(Screen.Login, Screen.Home)
            return
        }
        current = p
        prefs.edit().putString("lastProfile", p.id).apply()
        clearLoaded()
        loadListPrefs()
        load(force = false)
    }

    /** Süren liste yüklemesini iptal eder (yavaş sunucuda beklemek zorunda kalmayın). */
    fun cancelLoad() {
        loadJob?.cancel()
        loadToken = null
        loadingId = null
        loadStatus = ""
    }

    private fun clearLoaded() {
        loadJob?.cancel()
        refreshJob?.cancel()
        epgJob?.cancel(); epgLoading = false
        channels = emptyList(); sections = Sections.EMPTY; epg = emptyMap(); epgNames = emptyMap()
        for (i in tiles.indices) tiles[i] = null
        browseStates.clear()
        restored = false
        for (i in 0 until 5) pins[i] = null
        positions = null
        unlocked = emptySet()
        error = null
    }

    // ---- Liste ----
    var channels by mutableStateOf<List<Channel>>(emptyList()); private set
    var sections by mutableStateOf(Sections.EMPTY); private set
    var favorites by mutableStateOf(prefs.getStringSet("fav", emptySet()) ?: emptySet()); private set
    /** Alt kategori düzeni (Ayarlar → Alt kategoriler). */
    var groupOptions by mutableStateOf(readGroupOptions())
        private set
    private var loadJob: Job? = null
    private var refreshJob: Job? = null
    private var loadToken: Any? = null

    /** Seçili kullanıcının listesini (yeniden) indirir. */
    /**
     * Listeyi yükler. [force] false ise (açılış) 6 saatten yeni bir önbellek varsa indirme atlanır;
     * "Listeyi yenile" her zaman indirir. İndirme başarısız olursa eski önbellek kullanılır.
     */
    fun load(force: Boolean = true) {
        val p = current ?: return
        val url = p.url.trim()
        if (url.isBlank()) return
        loadJob?.cancel()
        refreshJob?.cancel()
        val token = Any()
        loadToken = token
        loadingId = p.id; error = null
        loadStatus = "Bağlanılıyor…"
        val c = client
        val opts = groupOptions
        loadJob = viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val (pl, sec, stale) = withContext(Dispatchers.IO) {
                    val cache = File(app.filesDir, "pl_${p.id}.m3u")
                    val bin = File(app.filesDir, "pl_${p.id}.bin")
                    val cancelled = { !isActive }
                    val parseCache = {
                        loadStatus = "Liste işleniyor…"
                        cache.bufferedReader().useLines { lines ->
                            M3uParser.parse(lines) { n ->
                                if (cancelled()) throw CancellationException()
                                loadStatus = "İşleniyor… $n içerik"
                            }
                        }
                    }
                    val saveBin = { x: Playlist -> runCatching { PlaylistBin.write(bin, cache, x) } }
                    val downloadAndParse = {
                        fetchToCache(c, url, cache, app, cancelled) { loadStatus = "İndiriliyor… ${"%.1f".format(java.util.Locale.US, it / 1048576.0)} MB" }
                        parseCache().also { saveBin(it) }
                    }
                    // Açılış / kullanıcı geçişi: ağı bekleme. Önbellek (eski olsa bile) varsa hemen onu kullan;
                    // eskiyse içerik açıldıktan sonra arka planda yenilenir. "Listeyi yenile" (force) her zaman indirir.
                    val useCache = !force && cache.exists() && cache.length() > 0
                    val isStale = useCache && System.currentTimeMillis() - cache.lastModified() >= CACHE_TTL_MS
                    val playlist = try {
                        if (useCache) {
                            loadStatus = "Önbellekten açılıyor…"
                            PlaylistBin.read(bin, cache) ?: parseCache().also { saveBin(it) }
                        } else downloadAndParse()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (useCache) downloadAndParse() // bozuk önbellek: yeniden indir
                        else if (cache.exists() && cache.length() > 0) parseCache() // ağ yok: son indirilen liste
                        else throw e
                    }
                    loadStatus = "Gruplar hazırlanıyor…"
                    Triple(playlist, buildSections(playlist.channels, opts), isStale)
                }
                if (pl.channels.isEmpty()) {
                    error = "“${p.name}” listesinde kanal bulunamadı."
                } else {
                    channels = pl.channels
                    headerEpg = pl.epgUrl
                    sections = sec
                    browseStates.clear()
                    restoreTiles()
                    loadPins()
                    loadPipPos()
                    loadEpg()
                    if (stale) refreshSilently(p)
                    // Kaldığı yerden devam: son oturum oynatıcıdayken kapandıysa doğrudan oynatıcıyı aç
                    val resume = startupPending && restoreLast && tiles.any { it != null } &&
                        prefs.getBoolean(key("resumePlayer"), false)
                    if (screen == Screen.Login) {
                        stack = if (resume) listOf(Screen.Login, Screen.Home, Screen.Player) else listOf(Screen.Login, Screen.Home)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "“${p.name}” açılamadı: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                if (loadToken === token) { loadingId = null; loadStatus = ""; startupPending = false }
            }
        }
    }

    /**
     * Önbellek eskiyse listeyi arka planda yeniler; ekranı kesmeden yeni içeriği yerine koyar.
     * Hata olursa sessizce geçilir (eski liste çalışmaya devam eder).
     */
    private fun refreshSilently(p: Profile) {
        refreshJob?.cancel()
        val c = client
        refreshJob = viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val (pl, sec) = withContext(Dispatchers.IO) {
                    val cache = File(app.filesDir, "pl_${p.id}.m3u")
                    val bin = File(app.filesDir, "pl_${p.id}.bin")
                    fetchToCache(c, p.url.trim(), cache, app, { !isActive }) { }
                    val playlist = cache.bufferedReader().useLines { M3uParser.parse(it) }
                    runCatching { PlaylistBin.write(bin, cache, playlist) }
                    playlist to buildSections(playlist.channels, groupOptions)
                }
                if (current?.id == p.id && pl.channels.isNotEmpty()) {
                    channels = pl.channels
                    headerEpg = pl.epgUrl
                    sections = sec
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // sessiz: bir sonraki açılışta yeniden denenir
            }
        }
    }

    /** http(s) adresini ya da cihazdaki dosyayı (content://) önbelleğe indirir; yarım kalan indirme eski önbelleği bozmaz. */
    private fun fetchToCache(
        c: OkHttpClient, url: String, dest: File, app: Application,
        cancelled: () -> Boolean, onBytes: (Long) -> Unit
    ) {
        val tmp = File(dest.path + ".tmp")
        try {
            if (url.startsWith("content://", ignoreCase = true)) {
                val input = app.contentResolver.openInputStream(android.net.Uri.parse(url))
                    ?: throw IllegalStateException("Dosya açılamadı")
                input.use { i -> tmp.outputStream().use { o -> copyCounting(i, o, cancelled, onBytes) } }
            } else {
                c.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    resp.body!!.byteStream().use { i -> tmp.outputStream().use { o -> copyCounting(i, o, cancelled, onBytes) } }
                }
            }
            if (!tmp.renameTo(dest)) { dest.delete(); tmp.renameTo(dest) }
        } finally {
            tmp.delete()
        }
    }

    private fun copyCounting(i: InputStream, o: OutputStream, cancelled: () -> Boolean, onBytes: (Long) -> Unit) {
        val buf = ByteArray(128 * 1024)
        var total = 0L
        var last = 0L
        while (true) {
            if (cancelled()) throw CancellationException()
            val n = i.read(buf)
            if (n < 0) break
            o.write(buf, 0, n)
            total += n
            val now = System.nanoTime()
            if (now - last > 250_000_000L) { onBytes(total); last = now }
        }
        onBytes(total)
    }

    private fun readGroupOptions(): GroupOptions {
        fun mode(k: String, def: GroupMode) =
            runCatching { GroupMode.valueOf(prefs.getString(k, def.name) ?: def.name) }.getOrDefault(def).allowed()
        return GroupOptions(
            live = mode("gm_live", GroupMode.AUTO),
            movies = mode("gm_movies", GroupMode.AUTO),
            series = mode("gm_series", GroupMode.AUTO),
            moviesRecent = prefs.getBoolean("gm_movies_recent", true),
            moviesNew = prefs.getBoolean("gm_movies_new", true),
            seriesRecent = prefs.getBoolean("gm_series_recent", true)
        )
    }

    /** Alt kategori düzenini değiştirir; liste yeniden indirilmeden gruplar yeniden kurulur. */
    fun changeGroupOptions(o: GroupOptions) {
        val n = o.copy(live = o.live.allowed(), movies = o.movies.allowed(), series = o.series.allowed())
        groupOptions = n
        prefs.edit()
            .putString("gm_live", n.live.name).putString("gm_movies", n.movies.name).putString("gm_series", n.series.name)
            .putBoolean("gm_movies_recent", n.moviesRecent).putBoolean("gm_movies_new", n.moviesNew)
            .putBoolean("gm_series_recent", n.seriesRecent)
            .apply()
        val ch = channels
        if (ch.isEmpty()) return
        viewModelScope.launch {
            sections = withContext(Dispatchers.Default) { buildSections(ch, n) }
            browseStates.clear()
        }
    }

    /** Kullanıcı seçim ekranına dön (indirilen liste bellekte kalır). */
    fun logout() { stack = listOf(Screen.Login) }

    /** Tüm kayıtlı veriyi siler (kullanıcılar, favoriler, ayarlar, VPN yapılandırması). */
    fun deleteAllData() {
        vpn.forget()
        prefs.edit().clear().apply()
        getApplication<Application>().filesDir.listFiles { f -> f.name.startsWith("pl_") }?.forEach { it.delete() }
        profiles = emptyList()
        current = null
        clearLoaded()
        favorites = emptySet()
        groupOrder = emptyMap(); hiddenGroups = emptyMap(); lockedGroups = emptySet()
        parentalPinHash = null
        autoLockAdult = true; hideLocked = false; protectSettings = false
        showClock = true; showSpeed = true; restoreLast = true; resizeMode = RESIZE_FIT; autoLogin = true
        groupOptions = GroupOptions()
        tvLargeFocus = true; tvComfortableRows = true; tvSingleLive = false
        updateNet(NetSettings())
        updater.changeAutoCheck(true)
        stack = listOf(Screen.Login)
    }

    // ---- Kategoriler / gruplar (kullanıcıya özel sıralama, gizleme, kilit) ----
    var groupOrder by mutableStateOf<Map<ContentType, List<String>>>(emptyMap()); private set
    var hiddenGroups by mutableStateOf<Map<ContentType, Set<String>>>(emptyMap()); private set
    var lockedGroups by mutableStateOf<Set<String>>(emptySet()); private set

    private fun key(name: String, kind: ContentType? = null): String =
        "$name:${current?.id ?: "-"}" + (kind?.let { ":$it" } ?: "")

    private fun loadListPrefs() {
        groupOrder = ContentType.values().toList().associateWith { kind ->
            (prefs.getString(key("order", kind), "") ?: "").split("\n").filter { it.isNotEmpty() }
        }
        hiddenGroups = ContentType.values().toList().associateWith { kind ->
            (prefs.getStringSet(key("hidden", kind), emptySet()) ?: emptySet()).toSet()
        }
        lockedGroups = (prefs.getStringSet(key("locked"), emptySet()) ?: emptySet()).toSet()
    }

    fun baseGroups(kind: ContentType): List<GroupInfo> = when (kind) {
        ContentType.LIVE -> sections.liveGroups
        ContentType.MOVIE -> sections.movieGroups
        ContentType.SERIES -> sections.seriesGroups
    }

    fun allEntries(kind: ContentType): List<Entry> = when (kind) {
        ContentType.LIVE -> sections.live
        ContentType.MOVIE -> sections.movies
        ContentType.SERIES -> sections.series
    }

    /** Kullanıcının belirlediği sıraya göre tüm gruplar (gizliler dahil). */
    fun orderedGroups(kind: ContentType): List<GroupInfo> {
        val base = baseGroups(kind)
        val order = groupOrder[kind].orEmpty()
        if (order.isEmpty()) return base
        val pos = HashMap<String, Int>()
        order.forEachIndexed { i, n -> pos[n] = i }
        return base.sortedBy { pos[it.name] ?: Int.MAX_VALUE }
    }

    /** Ekranda gösterilecek gruplar. */
    fun visibleGroups(kind: ContentType): List<GroupInfo> {
        val hidden = hiddenGroups[kind].orEmpty()
        return orderedGroups(kind).filter { g ->
            g.name !in hidden && !(hideLocked && isLocked(kind, g.name) && !isUnlocked(kind, g.name))
        }
    }

    /** "Tümü", favoriler ve aramada gösterilebilecek içerik (gizli ve kilitli gruplar hariç). */
    fun entriesOf(kind: ContentType): List<Entry> {
        val all = allEntries(kind)
        val hidden = hiddenGroups[kind].orEmpty()
        if (hidden.isEmpty() && !parentalOn) return all
        val ok = baseGroups(kind).map { it.name }
            .filter { it !in hidden && (!isLocked(kind, it) || isUnlocked(kind, it)) }
            .toHashSet()
        // LIVE'da kayıt grubu "Türkiye · Spor" biçiminde; ülke düzeyinde karşılaştır
        return all.filter { it.group.substringBefore(" · ") in ok }
    }

    /** "Son eklenenler" grubu gösterilsin mi? (filmler ve diziler) */
    fun hasRecent(kind: ContentType): Boolean = when (kind) {
        ContentType.MOVIE -> groupOptions.moviesRecent && sections.movies.isNotEmpty()
        ContentType.SERIES -> groupOptions.seriesRecent && sections.series.isNotEmpty()
        ContentType.LIVE -> false
    }

    /** "Yeni vizyon" grubu gösterilsin mi? (yalnızca filmler; yıl bilgisi olan film varsa) */
    fun hasNew(kind: ContentType): Boolean =
        kind == ContentType.MOVIE && groupOptions.moviesNew && sections.movies.any { it.year > 0 }

    /** Sanal grupların içeriği: en yeniler üstte. Gizli/kilitli gruplar dışarıda tutulur. */
    fun virtualEntries(kind: ContentType, key: String): List<Entry> {
        val base = entriesOf(kind)
        return when (key) {
            RECENT_KEY -> base.sortedByDescending { it.order }.take(RECENT_LIMIT)
            NEW_KEY -> {
                val y = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                var l = base.filter { it.year == y }
                if (l.size < 20) l = base.filter { it.year in (y - 1)..y }
                l.sortedByDescending { it.order }
            }
            else -> emptyList()
        }
    }

    /** Liste filtrelerinden biri değişince ekranların yeniden hesaplaması için anahtar. */
    val filterKey: Any
        get() = listOf(groupOrder, hiddenGroups, lockedGroups, unlocked, parentalPinHash, autoLockAdult, hideLocked)

    private fun setOrder(kind: ContentType, names: List<String>) {
        groupOrder = groupOrder + (kind to names)
        prefs.edit().putString(key("order", kind), names.joinToString("\n")).apply()
    }

    fun moveGroup(kind: ContentType, name: String, delta: Int) {
        val names = orderedGroups(kind).map { it.name }.toMutableList()
        val i = names.indexOf(name)
        val j = i + delta
        if (i < 0 || j !in names.indices) return
        java.util.Collections.swap(names, i, j)
        setOrder(kind, names)
    }

    fun sortGroupsAlphabetically(kind: ContentType) =
        setOrder(kind, baseGroups(kind).map { it.name }.sortedBy { it.lowercase() })

    fun resetGroupOrder(kind: ContentType) = setOrder(kind, emptyList())

    fun isHidden(kind: ContentType, name: String) = name in hiddenGroups[kind].orEmpty()

    fun toggleHidden(kind: ContentType, name: String) {
        val cur = hiddenGroups[kind].orEmpty()
        val next = if (name in cur) cur - name else cur + name
        hiddenGroups = hiddenGroups + (kind to next)
        prefs.edit().putStringSet(key("hidden", kind), next).apply()
    }

    fun showAllGroups(kind: ContentType) {
        hiddenGroups = hiddenGroups + (kind to emptySet())
        prefs.edit().remove(key("hidden", kind)).apply()
    }

    /** Tek alt grup varsa doğrudan içeriğe, birden fazlaysa alt grup listesine git. */
    fun openCategory(kind: ContentType) {
        navigate(
            if (visibleGroups(kind).size <= 1 && !hasRecent(kind) && !hasNew(kind)) Screen.Items(kind, null)
            else when (kind) {
                ContentType.LIVE -> Screen.Live
                ContentType.MOVIE -> Screen.Movies
                ContentType.SERIES -> Screen.SeriesList
            }
        )
    }

    /** Alt grubu aç; kilitliyse PIN sor. */
    fun openGroup(kind: ContentType, group: String) {
        val go = {
            // Canlı yayında her ülke için önce alt kategoriler (Spor, Haber, Müzik…)
            if (kind == ContentType.LIVE && subGroupsOf(group).isNotEmpty()) {
                navigate(Screen.SubGroups(kind, group))
            } else {
                navigate(Screen.Items(kind, group))
            }
        }
        if (isLocked(kind, group) && !isUnlocked(kind, group)) {
            withPin("“$group” kilitli") {
                unlocked = unlocked + "$kind|$group"
                go()
            }
        } else go()
    }

    /** Türkiye alt kategorileri: "Türkiye · Spor" → GroupInfo("Spor", …) */
    fun subGroupsOf(parent: String): List<GroupInfo> {
        val prefix = "$parent · "
        return sections.live
            .filter { it.group.startsWith(prefix) }
            .groupingBy { it.group.removePrefix(prefix) }
            .eachCount()
            .map { GroupInfo(it.key, it.value, null) }
            .sortedBy { it.name.lowercase() }
    }

    private val browseStates = HashMap<String, BrowseState>()
    fun browseState(kind: ContentType, group: String?): BrowseState =
        browseStates.getOrPut("$kind|$group") { BrowseState() }
    fun groupState(kind: ContentType): BrowseState =
        browseStates.getOrPut("groups|$kind") { BrowseState() }

    // ---- Ebeveyn denetimi ----
    var parentalPinHash by mutableStateOf(prefs.getString("pinHash", null)); private set
    val parentalOn: Boolean get() = parentalPinHash != null
    var autoLockAdult by mutableStateOf(prefs.getBoolean("autoLockAdult", true)); private set
    var hideLocked by mutableStateOf(prefs.getBoolean("hideLocked", false)); private set
    var protectSettings by mutableStateOf(prefs.getBoolean("protectSettings", false)); private set
    var unlocked by mutableStateOf<Set<String>>(emptySet()); private set
    var pinRequest by mutableStateOf<PinRequest?>(null); private set

    fun isLocked(kind: ContentType, group: String): Boolean {
        val g = group.substringBefore(" · ")
        return parentalOn && ("$kind|$g" in lockedGroups || (autoLockAdult && Parental.isAdult(g)))
    }

    fun isUnlocked(kind: ContentType, group: String) = "$kind|${group.substringBefore(" · ")}" in unlocked
    fun isManuallyLocked(kind: ContentType, group: String) = "$kind|$group" in lockedGroups

    fun toggleLock(kind: ContentType, group: String) {
        val k = "$kind|$group"
        lockedGroups = if (k in lockedGroups) lockedGroups - k else lockedGroups + k
        prefs.edit().putStringSet(key("locked"), lockedGroups).apply()
    }

    /** Ebeveyn denetimi açıksa PIN sorar, doğruysa işlemi yapar. */
    fun withPin(title: String, action: () -> Unit) {
        if (!parentalOn) action() else pinRequest = PinRequest(title, action)
    }

    private var pinFails = 0
    private var pinLockUntil = 0L

    /** Üst üste 5 yanlış denemeden sonra 60 sn beklenir. */
    val pinLocked: Boolean get() = System.currentTimeMillis() < pinLockUntil

    fun submitPin(pin: String): Boolean {
        val r = pinRequest ?: return false
        val now = System.currentTimeMillis()
        if (now < pinLockUntil) return false
        if (!Parental.verify(pin, parentalPinHash)) {
            if (++pinFails >= 5) { pinFails = 0; pinLockUntil = now + 60_000 }
            return false
        }
        pinFails = 0
        pinRequest = null
        r.onSuccess()
        return true
    }

    fun cancelPin() { pinRequest = null }

    fun setPin(pin: String) {
        parentalPinHash = Parental.create(pin)
        prefs.edit().putString("pinHash", parentalPinHash).apply()
        unlocked = emptySet()
    }

    fun removePin() {
        parentalPinHash = null
        protectSettings = false
        prefs.edit().remove("pinHash").putBoolean("protectSettings", false).apply()
        unlocked = emptySet()
    }

    fun relock() { unlocked = emptySet() }

    fun changeAutoLockAdult(v: Boolean) { autoLockAdult = v; prefs.edit().putBoolean("autoLockAdult", v).apply() }
    fun changeHideLocked(v: Boolean) { hideLocked = v; prefs.edit().putBoolean("hideLocked", v).apply() }
    fun changeProtectSettings(v: Boolean) { protectSettings = v; prefs.edit().putBoolean("protectSettings", v).apply() }

    /** Ayarları aç (korumalıysa PIN sorar). */
    fun openSettings(page: SettingsPage = SettingsPage.MAIN) {
        val go = { navigate(Screen.Settings(page)) }
        if (protectSettings) withPin("Ayarlar kilitli", go) else go()
    }

    /** Ebeveyn denetimi sayfası her zaman PIN ister (PIN tanımlıysa). */
    fun openParental() = withPin("Ebeveyn denetimi") { navigate(Screen.Settings(SettingsPage.PARENTAL)) }

    // ---- Oynatıcı ayarları ----
    var showClock by mutableStateOf(prefs.getBoolean("showClock", true)); private set
    var restoreLast by mutableStateOf(prefs.getBoolean("restoreLast", true)); private set
    var resizeMode by mutableStateOf(prefs.getInt("resize", RESIZE_FIT)); private set

    fun changeShowClock(v: Boolean) { showClock = v; prefs.edit().putBoolean("showClock", v).apply() }
    fun changeShowSpeed(v: Boolean) { showSpeed = v; prefs.edit().putBoolean("showSpeed", v).apply() }
    fun changeRestoreLast(v: Boolean) { restoreLast = v; prefs.edit().putBoolean("restoreLast", v).apply() }
    fun changeResizeMode(v: Int) { resizeMode = v; prefs.edit().putInt("resize", v).apply() }

    // ---- Bağlantı testi ----
    var testing by mutableStateOf(false); private set
    var testResult by mutableStateOf<String?>(null); private set

    fun testConnection() {
        if (testing) return
        testing = true; testResult = null
        val c = client
        val url = current?.url?.trim()
        viewModelScope.launch {
            testResult = withContext(Dispatchers.IO) {
                val out = ArrayList<String>()
                try {
                    val req = Request.Builder().url("https://ipinfo.io/json").build()
                    c.newCall(req).execute().use { r ->
                        val j = JSONObject(r.body?.string() ?: "{}")
                        out += "Görünen IP: ${j.optString("ip")} · ${j.optString("country")}"
                    }
                } catch (e: Exception) {
                    out += "IP bilgisi alınamadı: ${e.message ?: e.javaClass.simpleName}"
                }
                if (!url.isNullOrBlank()) {
                    val t0 = System.nanoTime()
                    try {
                        c.newCall(Request.Builder().url(url).build()).execute().use { r ->
                            val ms = (System.nanoTime() - t0) / 1_000_000
                            out += if (r.isSuccessful) "Liste sunucusu erişilebilir ($ms ms)" else "Liste sunucusu yanıtı: HTTP ${r.code}"
                        }
                    } catch (e: Exception) {
                        out += "Liste sunucusuna ulaşılamadı: ${e.message ?: e.javaClass.simpleName}"
                    }
                }
                out.joinToString("\n")
            }
            testing = false
        }
    }

    // ---- EPG ----
    var epg by mutableStateOf<Map<String, List<Programme>>>(emptyMap()); private set
    var epgLoading by mutableStateOf(false); private set
    private var headerEpg: String? = null
    private var epgJob: Job? = null
    private var epgNames: Map<String, String> = emptyMap()

    // ---- Çoklu ekran ----
    val tiles = mutableStateListOf<Channel?>(null, null, null, null, null, null)
    var tileCount by mutableStateOf(prefs.getInt("tiles", 1).coerceIn(1, MAX_TILES)); private set
    var activeTile by mutableStateOf(0); private set
    var audioTile by mutableStateOf(0); private set
    private var restored = false

    private var positions: LinkedHashMap<String, Long>? = null
    // ---- Başlangıçtan önce oluşturulması gereken durumlar (init içinden çağrılan open/clearLoaded kullanır) ----
    /** Seçili karenin kırmızı çerçevesi seçimden 3 sn sonra gizlenir. */
    var ringVisible by mutableStateOf(true)
    var ringNonce by mutableIntStateOf(0)
    val pipPos = mutableStateMapOf<Int, Pair<Float, Float>>()
    private val pipRendered = HashMap<Int, Pair<Float, Float>>()
    var pipMoving by mutableStateOf(false); private set
    /** Oynatıcıda anlık internet (indirme) hızını göster. */
    var showSpeed by mutableStateOf(prefs.getBoolean("showSpeed", true)); private set
    val pins = mutableStateListOf<Channel?>(null, null, null, null, null)
    var pinPickSlot by mutableStateOf<Int?>(null); private set

    /** Açılışta otomatik giriş sürerken kullanıcı seçim ekranı yerine yükleme ekranı gösterilir. */
    var startupPending by mutableStateOf(autoLogin && profiles.isNotEmpty()); private set

    init {
        if (tosAccepted) updater.autoCheckOnStart()
        val app0 = app
        viewModelScope.launch {
            var vpnFailed = false
            if (vpn.autoConnect && vpn.hasConfig) {
                if (VpnPlatform.permissionGranted(app0)) vpn.connectAndWait()
                vpnFailed = vpn.state != VpnState.ON
            }
            if (vpnFailed) {
                // VPN istenmişti ama kurulamadı: listeyi VPN'siz indirmeden kullanıcıyı uyar
                error = "VPN bağlanamadı; otomatik giriş durduruldu. VPN'i açıp listeyi seçin."
                startupPending = false
            } else if (autoLogin) {
                val last = prefs.getString("lastProfile", null)
                (profiles.firstOrNull { it.id == last } ?: profiles.singleOrNull())?.let { open(it) }
                if (current == null) startupPending = false
            } else startupPending = false
        }
    }

    override fun onCleared() {
        vpn.shutdown()
        super.onCleared()
    }

    private fun loadEpg() {
        val url = current?.epg?.trim().orEmpty().ifBlank { headerEpg ?: "" }
        val live = channels.filter { it.type == ContentType.LIVE }
        val wanted = live.mapNotNull { it.tvgId }.toSet()
        // tvg-id'si olmayan kanallar kanal adıyla eşleştirilir
        val wantedNames = live.filter { it.tvgId == null }.map { EpgParser.key(it.name) }.filter { it.isNotEmpty() }.toSet()
        if (url.isBlank() || (wanted.isEmpty() && wantedNames.isEmpty())) return
        val pid = current?.id ?: return
        epgJob?.cancel()
        epgLoading = true
        val c = client
        val app = getApplication<Application>()
        epgJob = viewModelScope.launch {
            try {
                // Açılışta önce kanal / liste öncelikli: rehber birkaç saniye sonra yüklenir
                delay(2500)
                val data = withContext(Dispatchers.IO) {
                    val file = File(app.filesDir, "pl_epg_$pid.xml")
                    val fresh = file.exists() && file.length() > 0 &&
                        System.currentTimeMillis() - file.lastModified() < EPG_TTL_MS
                    if (!fresh) {
                        val tmp = File(file.path + ".tmp")
                        try {
                            c.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                                resp.body!!.byteStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                            }
                            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // ağ yoksa eski rehber dosyası kullanılır
                            if (!file.exists() || file.length() == 0L) throw e
                        } finally {
                            tmp.delete()
                        }
                    }
                    val raw = BufferedInputStream(file.inputStream())
                    raw.mark(2)
                    val b1 = raw.read(); val b2 = raw.read()
                    raw.reset()
                    val stream: InputStream =
                        if (b1 == 0x1f && b2 == 0x8b) GZIPInputStream(raw) else raw
                    stream.use { EpgParser.parse(it, wanted, wantedNames) }
                }
                epg = data.byChannel
                epgNames = data.nameToId
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // EPG isteğe bağlı: hata olursa sessizce atla
            } finally { epgLoading = false }
        }
    }

    // ---- Kareler ----
    fun updateTileCount(n: Int) {
        tileCount = n.coerceIn(1, MAX_TILES)
        if (activeTile >= tileCount) activeTile = 0
        if (audioTile >= tileCount) audioTile = 0
        saveTiles()
    }


    fun selectTile(i: Int) { activeTile = i; audioTile = i; ringNonce++ }

    /** Çoklu ekranda ilk boş kareyi (yoksa yeni bir kareyi) seçip kanal listesine döner; seçilen kanal o kareye yüklenir. */
    fun addScreen() {
        val n = tileCount
        var target = (1 until n).firstOrNull { tiles[it] == null }
        if (target == null) {
            if (n >= MAX_TILES) return
            updateTileCount(n + 1)
            target = n
        }
        selectTile(target)
        back()
    }

    /** Ekranı (kareyi) tamamen kapatır: sonraki kareler öne kayar, ekran sayısı bir azalır. */
    fun removeTile(i: Int) {
        if (tileCount <= 1 || i !in 0 until tileCount) return
        for (k in i until MAX_TILES - 1) tiles[k] = tiles[k + 1]
        tiles[MAX_TILES - 1] = null
        val old = pipPos.toMap()
        pipPos.clear()
        old.forEach { (k, p) -> if (k < i) pipPos[k] = p else if (k > i) pipPos[k - 1] = p }
        savePipPos()
        updateTileCount(tileCount - 1)
        selectTile(i.coerceAtMost(tileCount - 1))
    }

    // ---- PiP: küçük pencerelerin özel konumları (0..1, ekran içinde göreli) ----

    /** VideoGrid, pencerenin o an çizildiği konumu bildirir (taşımaya buradan devam edilir). */
    fun reportPip(i: Int, x: Float, y: Float) { pipRendered[i] = x to y }

    fun startPipMove() { if (activeTile in 1 until tileCount) pipMoving = true }

    fun stopPipMove() { pipMoving = false; savePipPos() }

    fun movePip(dx: Float, dy: Float) {
        val i = activeTile
        if (i <= 0) return
        val cur = pipPos[i] ?: pipRendered[i] ?: (1f to 0f)
        pipPos[i] = (cur.first + dx).coerceIn(0f, 1f) to (cur.second + dy).coerceIn(0f, 1f)
    }

    fun resetPip() { pipPos.clear(); savePipPos() }

    fun savePipPos() {
        prefs.edit().putString("pipPos", pipPos.entries.joinToString(";") { "${it.key}:${it.value.first},${it.value.second}" }).apply()
    }

    private fun loadPipPos() {
        pipPos.clear()
        (prefs.getString("pipPos", "") ?: "").split(";").filter { it.isNotBlank() }.forEach { e ->
            val k = e.substringBefore(':').toIntOrNull()
            val xy = e.substringAfter(':').split(",")
            val x = xy.getOrNull(0)?.toFloatOrNull()
            val y = xy.getOrNull(1)?.toFloatOrNull()
            if (k != null && x != null && y != null) pipPos[k] = x to y
        }
    }

    /** Seçili küçük pencereyi ana ekranla yer değiştirir (PiP). */
    fun swapToMain() {
        val i = activeTile
        if (i <= 0 || i >= tileCount) return
        val a = tiles[0]
        tiles[0] = tiles[i]
        tiles[i] = a
        activeTile = 0
        audioTile = 0
        saveTiles()
    }

    // ---- Hızlı erişim: izleyicinin seçtiği en sevilen 5 kanal ----

    private fun loadPins() {
        val urls = (prefs.getString(key("pins"), "") ?: "").split("\n")
        val byUrl = channels.associateBy { it.url }
        for (i in 0 until 5) pins[i] = urls.getOrNull(i)?.let { byUrl[it] }
    }

    private fun savePins() {
        prefs.edit().putString(key("pins"), pins.joinToString("\n") { it?.url ?: "" }).apply()
    }

    /** Boş bir yuvaya kanal seçtirmek için canlı kanal listesini açar. */
    fun startPinPick(slot: Int) { pinPickSlot = slot; navigate(Screen.Items(ContentType.LIVE, null)) }

    fun finishPinPick(ch: Channel) {
        val s = pinPickSlot ?: return
        pins[s] = ch
        savePins()
        back()
    }

    fun unpin(slot: Int) { pins[slot] = null; savePins() }

    /** İlk boş yuvaya ekler; yer yoksa false. */
    fun pinToFirstFree(ch: Channel): Boolean {
        if (pins.any { it?.url == ch.url }) return true
        val i = pins.indexOfFirst { it == null }
        if (i < 0) return false
        pins[i] = ch
        savePins()
        return true
    }

    fun playPinned(slot: Int) {
        val ch = pins[slot] ?: return
        setQueue(pins.filterNotNull())
        playLive(ch)
    }

    // ---- Oynatıcıda yukarı/aşağı ile kanal (bölüm) değiştirme ----
    private var queue: List<Channel> = emptyList()

    /** Son açılan listenin oynatılabilir öğeleri (arama/favori süzgeci uygulanmış hâliyle). */
    fun setQueue(list: List<Channel>) { queue = list }

    /**
     * [delta] kadar önceki/sonraki kanalı oynatır. Canlıda liste baştan/sondan sarar, filmde/dizide sarmaz.
     * Ekranda gösterilecek kısa metni döner; liste yoksa null.
     */
    fun zap(delta: Int): String? {
        val cur = tiles[activeTile] ?: return null
        if (queue.size < 2) return null
        val i = queue.indexOfFirst { it.url == cur.url }
        if (i < 0) return null
        val live = cur.type == ContentType.LIVE
        var n = i + delta
        if (live) n = Math.floorMod(n, queue.size) else if (n !in queue.indices) return null
        val next = queue[n]
        if (live) playLive(next) else playVod(next)
        return "${n + 1}/${queue.size} · ${next.name}"
    }

    private fun assignToActive(ch: Channel) {
        tiles[activeTile] = ch
        if (tiles[audioTile] == null || audioTile >= tileCount) audioTile = activeTile
        val next = (1 until tileCount).map { (activeTile + it) % tileCount }.firstOrNull { tiles[it] == null }
        if (next != null) activeTile = next
        saveTiles()
    }

    private fun openPlayer() {
        prefs.edit().putBoolean(key("resumePlayer"), true).apply()
        val i = stack.indexOf(Screen.Player)
        stack = if (i >= 0) stack.take(i + 1) else stack + Screen.Player
    }

    /** Canlı kanal: seçili kareye koy ve oynatıcıyı aç. */
    fun playLive(ch: Channel) {
        if (isTv && tvSingleLive) {
            tileCount = 1
            activeTile = 0
            audioTile = 0
        }
        assignToActive(ch)
        openPlayer()
    }

    /** Film / dizi bölümü: tek ekranda oynat. */
    fun playVod(ch: Channel) {
        tileCount = 1
        tiles[0] = ch
        activeTile = 0; audioTile = 0
        saveTiles()
        openPlayer()
    }

    /** Dizi bölümü bittiğinde sıradaki bölümü oynatır. Son bölümde false döner. */
    fun playNextEpisode(current: Channel): Boolean {
        if (current.type != ContentType.SERIES) return false
        val title = current.seriesTitle ?: return false
        val eps = sections.episodes[title].orEmpty()
        if (eps.isEmpty()) return false
        val idx = eps.indexOfFirst { it.url == current.url }
        if (idx < 0 || idx >= eps.lastIndex) return false
        playVod(eps[idx + 1])
        return true
    }

    fun clearTile(i: Int) {
        tiles[i] = null
        activeTile = i
        saveTiles()
    }

    private fun saveTiles() {
        prefs.edit()
            .putInt("tiles", tileCount)
            .putString(key("tileUrls"), tiles.joinToString("\n") { it?.url ?: "" })
            .apply()
    }

    private fun restoreTiles() {
        if (restored) return
        restored = true
        if (!restoreLast) return
        val byUrl = channels.associateBy { it.url }
        (prefs.getString(key("tileUrls"), "") ?: "").split("\n").forEachIndexed { i, u ->
            if (i < MAX_TILES) tiles[i] = byUrl[u]?.takeIf { !isLocked(it.type, it.group) }
        }
    }

    // ---- Film / dizi: kaldığı yerden devam ----

    private fun posMap(): LinkedHashMap<String, Long> = positions ?: LinkedHashMap<String, Long>().also { m ->
        (prefs.getString(key("positions"), "") ?: "").split("\n").forEach { l ->
            val i = l.lastIndexOf('\t')
            if (i > 0) l.substring(i + 1).toLongOrNull()?.let { m[l.substring(0, i)] = it }
        }
        positions = m
    }

    fun resumePosition(ch: Channel): Long = if (ch.type == ContentType.LIVE) 0L else posMap()[ch.url] ?: 0L

    /** İlk 15 sn ve son 30 sn'de kayıt tutulmaz (bitmiş sayılır). */
    fun saveProgress(ch: Channel, pos: Long, dur: Long) {
        if (ch.type == ContentType.LIVE) return
        val m = posMap()
        m.remove(ch.url)
        if (pos > 15_000 && (dur <= 0 || pos < dur - 30_000)) {
            m[ch.url] = pos
            while (m.size > 200) m.remove(m.keys.first())
        }
        prefs.edit().putString(key("positions"), m.entries.joinToString("\n") { "${it.key}\t${it.value}" }).apply()
    }

    fun toggleFavorite(c: Channel) {
        favorites = if (c.url in favorites) favorites - c.url else favorites + c.url
        prefs.edit().putStringSet("fav", favorites).apply()
    }

    /** Kanalın program listesi (tvg-id ya da kanal adı eşleşmesiyle). */
    fun programmes(ch: Channel): List<Programme> {
        val id = ch.tvgId?.takeIf { it in epg } ?: epgNames[EpgParser.key(ch.name)]
        return id?.let { epg[it] } ?: emptyList()
    }

    fun nowNext(ch: Channel, t: Long): Pair<Programme?, Programme?> {
        val list = programmes(ch).ifEmpty { return null to null }
        val now = list.firstOrNull { it.start <= t && it.stop > t }
        val next = list.firstOrNull { it.start >= (now?.stop ?: t) }
        return now to next
    }
}
