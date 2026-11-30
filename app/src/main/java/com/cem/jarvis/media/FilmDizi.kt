package com.cem.jarvis.media

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cem.jarvis.AppDiagnostics
import com.cem.jarvis.BuildConfig
import com.cem.jarvis.ExternalLinks
import com.cem.jarvis.MainActivity
import com.cem.jarvis.R
import com.cem.jarvis.Reminders
import com.cem.jarvis.SecureStore
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

internal const val TMDB_ATTRIBUTION =
    "Bu ürün TMDB API'sini kullanır ancak TMDB tarafından onaylanmamış veya sertifikalandırılmıştır."

data class Item(
    val id: Int, val title: String?, val name: String?, val overview: String?,
    val poster_path: String?, val vote_average: Double?, val popularity: Double?,
    val media_type: String?, val first_air_date: String?, val release_date: String?,
    val genre_ids: List<Int>? = null,
    val source: String? = null,
    val genres: List<String>? = null
) {
    val label get() = title ?: name ?: ""
    val year get() = (release_date ?: first_air_date ?: "").take(4)
}

data class Page(
    val page: Int = 1,
    val results: List<Item> = emptyList(),
    val total_pages: Int = 1
)

data class Video(val key: String, val site: String, val type: String)
data class Videos(val results: List<Video> = emptyList())
data class Provider(val provider_name: String, val logo_path: String? = null)
data class Region(
    val link: String? = null,
    val flatrate: List<Provider>? = null,
    val rent: List<Provider>? = null,
    val buy: List<Provider>? = null
)

data class Providers(val results: Map<String, Region>? = null)

interface Tmdb {
    @GET("trending/all/week") suspend fun trending(
        @Query("language") l: String = "tr-TR",
        @Query("page") page: Int = 1
    ): Page

    @GET("movie/popular") suspend fun movies(
        @Query("language") l: String = "tr-TR",
        @Query("page") page: Int = 1
    ): Page

    @GET("tv/popular") suspend fun series(
        @Query("language") l: String = "tr-TR",
        @Query("page") page: Int = 1
    ): Page

    @GET("discover/tv") suspend fun anime(
        @Query("with_genres") g: String = "16",
        @Query("with_original_language") o: String = "ja",
        @Query("sort_by") s: String = "popularity.desc",
        @Query("language") l: String = "tr-TR",
        @Query("page") page: Int = 1
    ): Page

    @GET("search/multi") suspend fun search(
        @Query("query") q: String,
        @Query("language") l: String = "tr-TR"
    ): Page

    @GET("tv/{id}") suspend fun tvInfo(
        @Path("id") id: Int,
        @Query("language") l: String = "tr-TR"
    ): TvInfo

    @GET("tv/{id}/season/{s}") suspend fun season(
        @Path("id") id: Int,
        @Path("s") s: Int,
        @Query("language") l: String = "tr-TR"
    ): Season

    @GET("{type}/{id}/videos") suspend fun videos(@Path("type") t: String, @Path("id") id: Int): Videos
    @GET("{type}/{id}/watch/providers") suspend fun providers(@Path("type") t: String, @Path("id") id: Int): Providers
    @GET("{type}/{id}/recommendations") suspend fun recommendations(
        @Path("type") t: String,
        @Path("id") id: Int,
        @Query("language") l: String = "tr-TR"
    ): Page
}

object TmdbAuth {
    @Volatile
    private var storedToken: String = ""

    fun refresh(context: Context) {
        storedToken = runCatching {
            SecureStore.get(context.applicationContext, "tmdb").trim()
        }.getOrDefault("")
    }

    fun resolveToken(): String {
        if (isUsableTmdbToken(storedToken)) return storedToken.trim()
        val buildCfg = BuildConfig.TMDB_TOKEN.trim()
        return if (isUsableTmdbToken(buildCfg)) buildCfg else ""
    }
}

internal fun isUsableTmdbToken(raw: String?): Boolean {
    val trimmed = raw?.trim().orEmpty()
    return trimmed.isNotEmpty() && trimmed != "your_tmdb_token_here"
}

internal fun hasTmdbToken(): Boolean = TmdbAuth.resolveToken().isNotBlank()

internal object TmdbDiagnostics {
    @Volatile
    private var appCtx: Context? = null

    fun init(context: Context) {
        appCtx = context.applicationContext
    }

    fun success(source: String, count: Int) {
        val ctx = appCtx ?: return
        AppDiagnostics.recordSuccess(ctx, "Film ve Dizi", source, 200, count, "TMDB verisi alındı")
    }

    fun error(source: String, error: Throwable) {
        val ctx = appCtx ?: return
        val httpCode = (error as? HttpException)?.code()
        val reason = error.message?.take(160).orEmpty().ifBlank { error.javaClass.simpleName }
        AppDiagnostics.recordError(ctx, "Film ve Dizi", source, httpCode, reason)
    }
}

internal fun formatTmdbRating(voteAverage: Double?): String =
    voteAverage?.takeIf { it.isFinite() && it > 0.0 }
        ?.let { String.format(Locale.US, "%.1f", it) }
        ?: "--"

internal fun extractTrWatchProviders(providers: Providers?): Region? =
    providers?.results?.get("TR")

internal fun formatTmdbAirDateTr(airDate: String?): String {
    val clean = airDate?.trim().orEmpty()
    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) return "--"
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val date = runCatching { parser.parse(clean) }.getOrNull() ?: return "--"
    return SimpleDateFormat("d MMMM yyyy", Locale("tr", "TR")).format(date)
}

internal fun computeEpisodeReminderTimeMs(
    airDate: String?,
    nowMs: Long = System.currentTimeMillis()
): Long? {
    val clean = airDate?.trim().orEmpty()
    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(clean)) return null
    val parts = clean.split("-")
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Europe/Istanbul")).apply {
        isLenient = false
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, d)
        set(Calendar.HOUR_OF_DAY, 10)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val triggerMs = runCatching { cal.timeInMillis }.getOrNull() ?: return null
    return if (triggerMs > nowMs) triggerMs else null
}

internal fun buildEpisodeReminderLabel(showTitle: String, nextEp: NextEpisodeInfo): String {
    val s = nextEp.season_number ?: 1
    val e = nextEp.episode_number ?: 1
    val safeTitle = showTitle.trim().ifBlank { "Dizi" }
    return "Yeni bölüm: $safeTitle S${s}E${e}"
}

data class TmdbCacheEntry(
    val items: List<Item>,
    val nextPage: Int,
    val totalPages: Int,
    val fetchedAtMs: Long
)

class TmdbCatalogCache(
    private val ttlMs: Long = 10 * 60_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val entries = HashMap<String, TmdbCacheEntry>()

    @Synchronized
    fun get(key: String): TmdbCacheEntry? {
        val entry = entries[key] ?: return null
        if (clockMs() - entry.fetchedAtMs >= ttlMs) {
            entries.remove(key)
            return null
        }
        return entry
    }

    @Synchronized
    fun put(key: String, items: List<Item>, nextPage: Int, totalPages: Int) {
        entries[key] = TmdbCacheEntry(
            items = items,
            nextPage = nextPage,
            totalPages = totalPages.coerceAtLeast(1),
            fetchedAtMs = clockMs()
        )
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}

internal val api: Tmdb = Retrofit.Builder()
    .baseUrl("https://api.themoviedb.org/3/")
    .client(
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = TmdbAuth.resolveToken()
                val original = chain.request()
                val builder = original.newBuilder()
                if (token.length > 40) {
                    builder.header("Authorization", "Bearer $token")
                } else if (token.isNotBlank()) {
                    builder.url(original.url.newBuilder().addQueryParameter("api_key", token).build())
                }
                chain.proceed(builder.build())
            }
            .build()
    )
    .addConverterFactory(GsonConverterFactory.create())
    .build().create(Tmdb::class.java)

class MediaVM : ViewModel() {
    val tabs = listOf("Trendler", "Filmler", "Diziler", "Anime")
    var tab by mutableIntStateOf(0)
    var list by mutableStateOf<List<Item>>(emptyList())
    var loading by mutableStateOf(false)
    var loadingMore by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var moreError by mutableStateOf<String?>(null)
    var missingToken by mutableStateOf(false)
    var history by mutableStateOf(listOf<String>())
    var searching by mutableStateOf(false)
    var lastQuery by mutableStateOf("")
    var hasMore by mutableStateOf(false)

    private val cache = TmdbCatalogCache()
    private val inFlightPages = HashSet<String>()
    private var loadJob: Job? = null
    private var nextPage = 2
    private var totalPages = 1

    init {
        load(0)
    }

    fun load(i: Int, forceRefresh: Boolean = false) {
        val targetTab = i.coerceIn(0, tabs.lastIndex)
        val sameContext = !searching && tab == targetTab
        tab = targetTab
        searching = false
        moreError = null

        if (!hasTmdbToken()) {
            loadJob?.cancel()
            missingToken = true
            loading = false
            loadingMore = false
            error = null
            list = emptyList()
            hasMore = false
            return
        }
        missingToken = false

        val cacheKey = "tab:$targetTab"
        if (!forceRefresh) {
            cache.get(cacheKey)?.let { cached ->
                loadJob?.cancel()
                list = cached.items
                nextPage = cached.nextPage
                totalPages = cached.totalPages
                hasMore = nextPage <= totalPages
                loading = false
                error = null
                return
            }
        }

        fetch(cacheKey = cacheKey, preserveExistingOnError = forceRefresh && sameContext) {
            fetchTabPage(targetTab, page = 1)
        }
    }

    fun search(q: String, forceRefresh: Boolean = false, addToHistory: Boolean = true) {
        val trimmed = q.trim()
        if (trimmed.isEmpty()) return
        val sameContext = searching && lastQuery.equals(trimmed, ignoreCase = true)
        if (addToHistory) {
            history = (listOf(trimmed) + history.filter { it != trimmed }).take(5)
        }
        searching = true
        lastQuery = trimmed
        moreError = null

        if (!hasTmdbToken()) {
            loadJob?.cancel()
            missingToken = true
            loading = false
            loadingMore = false
            error = null
            list = emptyList()
            hasMore = false
            return
        }
        missingToken = false

        val cacheKey = "search:${trimmed.lowercase(Locale.ROOT)}"
        if (!forceRefresh) {
            cache.get(cacheKey)?.let { cached ->
                loadJob?.cancel()
                list = cached.items
                nextPage = cached.nextPage
                totalPages = cached.totalPages
                hasMore = false
                loading = false
                error = null
                return
            }
        }

        fetch(
            cacheKey = cacheKey,
            sourceLabel = "TMDB Arama",
            preserveExistingOnError = forceRefresh && sameContext
        ) {
            val raw = api.search(trimmed)
            raw.copy(results = raw.results.filter { it.media_type != "person" })
        }
    }

    fun syncTokenState() {
        val hasNow = hasTmdbToken()
        if (missingToken && hasNow) {
            refresh()
        } else if (!missingToken && !hasNow) {
            loadJob?.cancel()
            missingToken = true
            loading = false
            loadingMore = false
            list = emptyList()
            hasMore = false
        }
    }

    fun refresh() {
        if (searching && lastQuery.isNotBlank()) search(lastQuery, forceRefresh = true)
        else load(tab, forceRefresh = true)
    }

    fun more() {
        if (loading || loadingMore || searching || !hasTmdbToken() || nextPage > totalPages) return
        val requestedTab = tab
        val requestedPage = nextPage
        val dedupKey = "tab:$requestedTab:$requestedPage"
        if (!inFlightPages.add(dedupKey)) return

        viewModelScope.launch {
            loadingMore = true
            moreError = null
            try {
                val pageResult = fetchTabPage(requestedTab, requestedPage)
                if (!searching && tab == requestedTab) {
                    val existingIds = list.mapTo(HashSet()) { it.id }
                    val merged = list + pageResult.results.filter { existingIds.add(it.id) }
                    list = merged
                    totalPages = pageResult.total_pages.coerceAtLeast(1)
                    nextPage = requestedPage + 1
                    hasMore = nextPage <= totalPages
                    cache.put("tab:$requestedTab", merged, nextPage, totalPages)
                    TmdbDiagnostics.success("TMDB (${tabs.getOrElse(requestedTab) { "Liste" }})", merged.size)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                TmdbDiagnostics.error("TMDB Sayfalama", e)
                moreError = "Daha fazla içerik yüklenemedi. Tekrar dene."
            } finally {
                inFlightPages.remove(dedupKey)
                loadingMore = false
            }
        }
    }

    fun removeHistory(q: String) {
        history = history - q
    }

    private suspend fun fetchTabPage(targetTab: Int, page: Int): Page = when (targetTab) {
        0 -> api.trending(page = page)
        1 -> api.movies(page = page)
        2 -> api.series(page = page)
        else -> api.anime(page = page)
    }

    private fun fetch(
        cacheKey: String,
        sourceLabel: String = "TMDB (${tabs.getOrElse(tab) { "Katalog" }})",
        preserveExistingOnError: Boolean,
        block: suspend () -> Page
    ) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            loading = true
            error = null
            try {
                val result = block()
                val items = result.results
                val pages = result.total_pages.coerceAtLeast(1)
                list = items
                totalPages = pages
                nextPage = 2
                hasMore = !searching && nextPage <= totalPages
                cache.put(cacheKey, items, nextPage, totalPages)
                TmdbDiagnostics.success(sourceLabel, items.size)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                TmdbDiagnostics.error(sourceLabel, e)
                if (preserveExistingOnError && list.isNotEmpty()) {
                    error = "Yenilenemedi. Bağlantını kontrol edip tekrar dene."
                } else {
                    list = emptyList()
                    hasMore = false
                    error = "Bağlantı kurulamadı. İnternetini kontrol edip tekrar dene."
                }
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun FilmDiziCard(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Ap.AccentSoft).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Ap.Accent),
            Alignment.Center
        ) {
            Icon(
                painterResource(R.drawable.ic_play),
                contentDescription = "Film ve Dizi",
                tint = Ap.OnAccent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Film ve Dizi", color = Ap.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Ara, keşfet, takip et", color = Ap.Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun MediaRoot(
    onExit: () -> Unit,
    resumeTick: Int = 0,
    vm: MediaVM = viewModel(),
    lib: LibraryVM = viewModel()
) {
    val ctx = LocalContext.current
    LaunchedEffect(resumeTick) {
        TmdbDiagnostics.init(ctx)
        TmdbAuth.refresh(ctx)
        vm.syncTokenState()
    }
    var detail by remember { mutableStateOf<Item?>(null) }
    var trailer by remember { mutableStateOf<String?>(null) }
    BackHandler(enabled = trailer != null || detail != null || vm.searching) {
        when {
            trailer != null -> trailer = null
            detail != null -> detail = null
            vm.searching -> vm.load(vm.tab)
        }
    }
    when {
        trailer != null -> TrailerPlayer(trailer!!) { trailer = null }
        detail != null -> DetailScreen(
            detail!!, vm, lib,
            onBack = { detail = null },
            onOpen = { detail = it },
            onTrailer = { trailer = it }
        )
        else -> SearchScreen(vm, lib, onBack = onExit, onOpen = { detail = it })
    }
}

@Composable
fun SearchScreen(vm: MediaVM, lib: LibraryVM, onBack: () -> Unit, onOpen: (Item) -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var showInfoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(q) {
        val trimmed = q.trim()
        if (trimmed.length >= 2 && !trimmed.equals(vm.lastQuery, ignoreCase = true) && hasTmdbToken()) {
            delay(400L)
            vm.search(trimmed, addToHistory = false)
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Film ve Dizi · Bilgi", color = Ap.Text) },
            text = {
                Text(
                    "$TMDB_ATTRIBUTION\n\nKatalog yalnızca TMDB API anahtarı Ayarlar > API Anahtarları bölümünden eklendiğinde çalışır. Ağ bağlantısı kesildiğinde önbellekteki içerikler gösterilir.",
                    color = Ap.Muted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showInfoDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Kapat", color = Ap.AccentText)
                }
            },
            containerColor = Ap.Card2
        )
    }

    Column(
        Modifier.fillMaxSize().background(Ap.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { if (vm.searching) vm.load(vm.tab) else onBack() },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_chevron_left),
                    contentDescription = "Geri",
                    tint = Ap.Text,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                if (vm.searching) "Arama Sonuçları" else "Film ve Dizi",
                color = Ap.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { showInfoDialog = true },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_info),
                    contentDescription = "Katalog bilgisi",
                    tint = Ap.Muted,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = {
                    TmdbAuth.refresh(ctx)
                    vm.refresh()
                },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_refresh),
                    contentDescription = "Yenile",
                    tint = Ap.AccentText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        LazyColumn(Modifier.weight(1f)) {
            if (!vm.searching) {
                item {
                    ContinueRow(lib) { onOpen(it.toItem()) }
                    WatchlistRow(lib) { onOpen(it.toItem()) }
                    FavoritesRow(lib) { onOpen(it.toItem()) }
                }
            }
            if (vm.history.isNotEmpty() && !vm.searching) {
                item {
                    Text(
                        "Geçmiş", color = Ap.Text, fontSize = 18.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp)
                    )
                }
                items(vm.history) { h ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            h, color = Ap.Text,
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                .clickable { q = h; vm.search(h) }.padding(vertical = 14.dp)
                        )
                        IconButton(
                            onClick = { vm.removeHistory(h) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_jclose),
                                contentDescription = "Geçmişten sil",
                                tint = Ap.Muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    if (vm.searching) "Sonuçlar" else "Popülerlik Sıralaması",
                    color = Ap.Text, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                )
                if (!vm.searching) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        items(vm.tabs.size) { i ->
                            Text(
                                vm.tabs[i],
                                fontSize = 16.sp,
                                fontWeight = if (i == vm.tab) FontWeight.Bold else FontWeight.Normal,
                                color = if (i == vm.tab) Ap.AccentText else Ap.Muted,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    .clickable { vm.load(i) }.padding(vertical = 12.dp)
                            )
                        }
                    }
                }
            }
            if (vm.missingToken) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp)
                            .clip(RoundedCornerShape(16.dp)).background(Ap.Card2).padding(16.dp)
                    ) {
                        Text(
                            "TMDB için anahtar eklenmemiş.",
                            color = Ap.Text,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                ctx.startActivity(
                                    Intent(ctx, MainActivity::class.java)
                                        .putExtra(MainActivity.EXTRA_OPEN_PAGE, MainActivity.PAGE_SETTINGS)
                                        .putExtra(MainActivity.EXTRA_SETTINGS_SECTION, MainActivity.SECTION_API_KEYS)
                                )
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Ayarlar'a git")
                        }
                    }
                }
            }
            if (vm.loading && vm.list.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Ap.Accent)
                    }
                }
            }
            vm.error?.let { e ->
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp)).background(Ap.Card2).padding(14.dp)
                    ) {
                        Text(e, color = Ap.Red, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { vm.refresh() },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            border = BorderStroke(1.dp, Ap.Line)
                        ) {
                            Text("Yeniden dene", color = Ap.AccentText)
                        }
                    }
                }
            }
            if (!vm.loading && !vm.missingToken && vm.error == null && vm.list.isEmpty()) {
                item {
                    Text(
                        "Sonuç bulunamadı. Başka bir ad dene.",
                        color = Ap.Muted, modifier = Modifier.padding(16.dp)
                    )
                }
            }
            if (vm.searching) {
                items(vm.list) { SearchResultCard(it) { onOpen(it) } }
            } else {
                items(vm.list.size) { i -> RankRow(i + 1, vm.list[i]) { onOpen(vm.list[i]) } }
            }
            if (!vm.searching && vm.hasMore && vm.list.isNotEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        vm.moreError?.let { me ->
                            Text(me, color = Ap.Red, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        }
                        if (vm.loadingMore) {
                            CircularProgressIndicator(color = Ap.Accent, modifier = Modifier.padding(8.dp))
                        } else {
                            Button(
                                onClick = { vm.more() },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Daha fazla göster")
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    TMDB_ATTRIBUTION,
                    color = Ap.Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ap.Raised)
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                q, { q = it }, Modifier.weight(1f), singleLine = true,
                placeholder = { Text("Film veya dizi ara", color = Ap.Muted) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.search(q) }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = Ap.Text,
                    unfocusedTextColor = Ap.Text
                )
            )
            Button(
                onClick = { vm.search(q) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Ara")
            }
        }
    }
}

@Composable
fun RankRow(rank: Int, media: Item, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick).padding(vertical = 10.dp)
    ) {
        Box(
            Modifier.size(58.dp, 82.dp).clip(RoundedCornerShape(10.dp)).background(Ap.Raised)
        ) {
            if (!media.poster_path.isNullOrBlank()) {
                AsyncImage(webImg(media.poster_path), media.label, Modifier.fillMaxSize())
            }
            Text(
                "$rank", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                modifier = Modifier
                    .background(
                        if (rank == 1) Color(0xFFFF5A3C) else Color(0xFFD8A21A),
                        RoundedCornerShape(bottomEnd = 8.dp)
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(media.label, color = Ap.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                val typeLabel = if (media.media_type == "movie" || media.title != null) "Film" else "TV Dizisi"
                val yearLabel = media.year.ifBlank { "--" }
                Text("$yearLabel · $typeLabel · ", color = Ap.Muted, fontSize = 13.sp)
                Icon(
                    painterResource(R.drawable.ic_star_filled),
                    contentDescription = "Puan",
                    tint = Ap.Amber,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(formatTmdbRating(media.vote_average), color = Ap.Muted, fontSize = 13.sp)
            }
            Text(
                media.overview.orEmpty().ifBlank { "Özet bulunamadı." },
                color = Ap.Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DetailScreen(
    media: Item,
    vm: MediaVM,
    lib: LibraryVM,
    onBack: () -> Unit,
    onOpen: (Item) -> Unit,
    onTrailer: (String) -> Unit
) {
    val ctx = LocalContext.current
    val type = if (media.media_type == "movie" || media.title != null) "movie" else "tv"
    var trailerKey by remember(media.id) { mutableStateOf<String?>(null) }
    var trRegion by remember(media.id) { mutableStateOf<Region?>(null) }
    var providersLoaded by remember(media.id) { mutableStateOf(false) }
    var nextEpisode by remember(media.id) { mutableStateOf<NextEpisodeInfo?>(null) }
    var reminderSet by remember(media.id) { mutableStateOf(false) }
    var recs by remember(media.id) { mutableStateOf<List<Item>>(emptyList()) }
    var recsLoaded by remember(media.id) { mutableStateOf(false) }
    var recsError by remember(media.id) { mutableStateOf(false) }

    LaunchedEffect(media.id) {
        if (!hasTmdbToken()) {
            providersLoaded = true
            recsLoaded = true
            return@LaunchedEffect
        }
        runCatching {
            trailerKey = api.videos(type, media.id).results
                .firstOrNull { it.site == "YouTube" && it.type == "Trailer" }?.key
        }
        runCatching {
            trRegion = extractTrWatchProviders(api.providers(type, media.id))
        }
        providersLoaded = true
        runCatching {
            recs = api.recommendations(type, media.id).results
                .filter { it.id != media.id }
                .take(12)
        }.onFailure {
            recs = emptyList()
            recsError = true
        }
        recsLoaded = true
        if (type == "tv") {
            runCatching {
                val info = api.tvInfo(media.id)
                nextEpisode = info.next_episode_to_air
                nextEpisode?.let { ep ->
                    val label = buildEpisodeReminderLabel(media.label, ep)
                    reminderSet = Reminders.upcoming(ctx).any { it.text == label }
                }
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Ap.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp)
    ) {
        item {
            IconButton(
                onClick = onBack,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    painterResource(R.drawable.ic_chevron_left),
                    contentDescription = "Geri",
                    tint = Ap.Text,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        item {
            Row(Modifier.padding(vertical = 12.dp)) {
                Box(
                    Modifier.size(120.dp, 175.dp).clip(RoundedCornerShape(14.dp)).background(Ap.Raised),
                    contentAlignment = Alignment.Center
                ) {
                    if (!media.poster_path.isNullOrBlank()) {
                        AsyncImage(webImg(media.poster_path), media.label, Modifier.fillMaxSize())
                    } else {
                        Icon(painterResource(R.drawable.ic_media), contentDescription = media.label, tint = Ap.Muted, modifier = Modifier.size(36.dp))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(media.label, color = Ap.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${media.year.ifBlank { "--" }} · ", color = Ap.Muted, fontSize = 14.sp)
                        Icon(
                            painterResource(R.drawable.ic_star_filled),
                            contentDescription = "Puan",
                            tint = Ap.Amber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(formatTmdbRating(media.vote_average), color = Ap.Muted, fontSize = 14.sp)
                    }
                }
            }
            Text(media.overview.orEmpty().ifBlank { "Özet bulunamadı." }, color = Ap.Text, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { trailerKey?.let(onTrailer) },
                enabled = trailerKey != null,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
            ) {
                if (trailerKey != null) {
                    Icon(
                        painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        tint = Ap.OnAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (trailerKey != null) "Fragmanı oynat" else "Fragman bulunamadı")
            }

            Spacer(Modifier.height(10.dp))
            FavoriteButton(media, lib)
            Spacer(Modifier.height(8.dp))
            WatchlistButton(media, lib)
            if (type == "movie") {
                Spacer(Modifier.height(8.dp))
                MovieWatchedButton(media, lib)
            }

            // Nerede izlenir (TR)
            Spacer(Modifier.height(16.dp))
            WatchProvidersCard(region = trRegion, loaded = providersLoaded) { link ->
                ExternalLinks.openExternalHttpsUrl(ctx, link)
            }

            // Sonraki bölüm yayın tarihi & hatırlatıcı
            nextEpisode?.let { ep ->
                Spacer(Modifier.height(12.dp))
                NextEpisodeCard(
                    showTitle = media.label,
                    ep = ep,
                    reminderSet = reminderSet,
                    onScheduleReminder = {
                        val triggerMs = computeEpisodeReminderTimeMs(ep.air_date)
                        if (triggerMs == null) {
                            Toast.makeText(ctx, "Bu bölümün yayın tarihi henüz gelecekte değil.", Toast.LENGTH_SHORT).show()
                        } else {
                            val label = buildEpisodeReminderLabel(media.label, ep)
                            var usedFallback = false
                            try {
                                Reminders.add(ctx, triggerMs, label)
                            } catch (_: SecurityException) {
                                usedFallback = true
                                Reminders.addFallbackWithWorkManager(ctx, triggerMs, label)
                            }
                            reminderSet = true
                            val msg = if (usedFallback) "Hatırlatıcı eklendi (yaklaşık zamanlama)." else "Bölüm hatırlatıcısı kuruldu."
                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            if (type == "tv" && hasTmdbToken()) {
                val watchedCount = lib.get(media.id)?.watchedEpisodeCount ?: 0
                if (watchedCount > 0) {
                    Text(
                        "İzlenen bölüm: $watchedCount",
                        color = Ap.Green,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                EpisodeList(media, lib)
            }

            Text(
                "Benzerler",
                color = Ap.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
            )
        }
        item {
            when {
                !recsLoaded -> Text("Benzer içerikler yükleniyor...", color = Ap.Muted, fontSize = 13.sp)
                recs.isEmpty() -> Text(
                    if (recsError) "Benzer içerik yüklenemedi." else "Benzer içerik bulunamadı.",
                    color = Ap.Muted,
                    fontSize = 13.sp
                )
                else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recs) { s ->
                        Column(Modifier.width(110.dp).clickable { onOpen(s) }) {
                            AsyncImage(
                                webImg(s.poster_path), s.label,
                                Modifier.size(110.dp, 160.dp).clip(RoundedCornerShape(12.dp)).background(Ap.Raised)
                            )
                            Text(s.label, color = Ap.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        item {
            Text(
                TMDB_ATTRIBUTION,
                color = Ap.Muted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun WatchProvidersCard(
    region: Region?,
    loaded: Boolean,
    onOpenLink: (String) -> Unit
) {
    val flatrate = region?.flatrate.orEmpty().map { it.provider_name }.distinct()
    val rent = region?.rent.orEmpty().map { it.provider_name }.distinct()
    val buy = region?.buy.orEmpty().map { it.provider_name }.distinct()
    val hasAny = flatrate.isNotEmpty() || rent.isNotEmpty() || buy.isNotEmpty()

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ap.Card2).padding(14.dp)
    ) {
        Text("Nerede izlenir (TR)", color = Ap.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        when {
            !loaded -> Text("Platform bilgisi kontrol ediliyor...", color = Ap.Muted, fontSize = 13.sp)
            !hasAny -> Text("Türkiye için kayıtlı platform bilgisi bulunamadı.", color = Ap.Muted, fontSize = 13.sp)
            else -> {
                if (flatrate.isNotEmpty()) ProviderGroup("Abonelik", flatrate)
                if (rent.isNotEmpty()) ProviderGroup("Kiralama", rent)
                if (buy.isNotEmpty()) ProviderGroup("Satın alma", buy)
            }
        }
        val link = region?.link?.takeIf { it.startsWith("https://") }
        if (link != null) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onOpenLink(link) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                border = BorderStroke(1.dp, Ap.Line)
            ) {
                Icon(
                    painterResource(R.drawable.ic_open_external),
                    contentDescription = null,
                    tint = Ap.AccentText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("TMDB sayfasında gör", color = Ap.AccentText, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ProviderGroup(title: String, names: List<String>) {
    Text(title, color = Ap.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(names) { name ->
            Text(
                name,
                color = Ap.Text,
                fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Ap.Raised)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun NextEpisodeCard(
    showTitle: String,
    ep: NextEpisodeInfo,
    reminderSet: Boolean,
    onScheduleReminder: () -> Unit
) {
    val formattedDate = formatTmdbAirDateTr(ep.air_date)
    val seasonNum = ep.season_number ?: 1
    val epNum = ep.episode_number ?: 1
    val epTitle = ep.name?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    val canRemind = computeEpisodeReminderTimeMs(ep.air_date) != null

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ap.Card2).padding(14.dp)
    ) {
        Text("Sonraki bölüm", color = Ap.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("Sezon $seasonNum · Bölüm $epNum$epTitle", color = Ap.Text, fontSize = 13.sp)
        Text("Yayın tarihi: $formattedDate", color = Ap.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        if (canRemind) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onScheduleReminder,
                enabled = !reminderSet,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                border = BorderStroke(1.dp, Ap.Line)
            ) {
                Icon(
                    painterResource(if (reminderSet) R.drawable.ic_check else R.drawable.ic_bell),
                    contentDescription = null,
                    tint = Ap.AccentText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (reminderSet) "Hatırlatıcı kuruldu ($showTitle)" else "Bölüm hatırlatıcısı kur",
                    color = Ap.AccentText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TrailerPlayer(key: String, onClose: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
            YouTubePlayerView(ctx).apply {
                owner.lifecycle.addObserver(this)
                addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) { youTubePlayer.loadVideo(key, 0f) }
                })
            }
        })
        IconButton(
            onClick = onClose,
            modifier = Modifier.statusBarsPadding().padding(8.dp).defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(
                painterResource(R.drawable.ic_chevron_left),
                contentDescription = "Fragmanı kapat",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}
