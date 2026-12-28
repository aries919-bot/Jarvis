package com.cem.jarvis.media

import kotlinx.coroutines.flow.first
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.cem.jarvis.R
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

// ---------- Modeller ----------
data class NextEpisodeInfo(
    val episode_number: Int? = null,
    val season_number: Int? = null,
    val name: String? = null,
    val air_date: String? = null
)

data class TvInfo(
    val number_of_seasons: Int?,
    val next_episode_to_air: NextEpisodeInfo? = null
)

data class Ep(val episode_number: Int, val name: String?, val runtime: Int?)
data class Season(val episodes: List<Ep>?)

const val WATCHED_MOVIE_TAG = "movie"

data class Entry(
    val id: Int, val type: String, val title: String, val poster: String?,
    val favorite: Boolean = false,
    val season: Int = 1, val episode: Int = 1,
    val positionMs: Long = 0, val durationMs: Long = 0,
    val watched: List<String>? = null,            // "s1e3" veya film için "movie"
    val updatedAt: Long = 0,
    val upNext: Boolean = false,                  // bölüm bitti, sıradaki bekliyor
    val dismissed: Boolean = false,               // "Devam et"ten kaldırıldı
    val source: String? = null,
    val watchlist: Boolean = false                // "İzlemek istediklerim"
) {
    val progress get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val hasProgress get() = updatedAt > 0
    val isMovieWatched: Boolean get() = type == "movie" && WATCHED_MOVIE_TAG in watched.orEmpty()
    val watchedEpisodeCount: Int get() = watched.orEmpty().count { it.startsWith("s") && 'e' in it }
    fun toItem() = Item(
        id,
        if (type == "movie") title else null,
        if (type == "tv") title else null,
        null, poster, null, null, type, null, null, source = source
    )
}

// ---------- Depolama ----------
private val Context.libDs by preferencesDataStore("aries_library")

/** Genel arama için kütüphanedeki adlar. Diskten okur: arka planda çağrılır. */
internal fun libraryTitles(ctx: Context): List<Pair<String, String>> = runCatching {
    kotlinx.coroutines.runBlocking {
        val raw = ctx.applicationContext.libDs.data.first()[KEY] ?: "[]"
        (gson.fromJson<List<Entry>>(raw, listType) ?: emptyList())
            .map { it.title to if (it.type == "tv") "Dizi" else "Film" }
    }
}.getOrDefault(emptyList())
private val KEY = stringPreferencesKey("entries")
private val gson = Gson()
private val listType = object : TypeToken<List<Entry>>() {}.type

class LibraryVM(app: Application) : AndroidViewModel(app) {
    private val ds = app.libDs
    var entries by mutableStateOf<List<Entry>>(emptyList()); private set

    init {
        viewModelScope.launch {
            ds.data.map { p ->
                runCatching { gson.fromJson<List<Entry>>(p[KEY] ?: "[]", listType) ?: emptyList() }
                    .getOrDefault(emptyList())
            }.collect { entries = it }
        }
    }

    val favorites get() = entries.filter { it.favorite }
    val watchlistItems get() = entries.filter { it.watchlist }

    // %90 altı = yarım kalan, bitirilen diziler = "Sıradaki bölüm"
    val continueWatching get() = entries
        .filter { !it.dismissed && ((it.hasProgress && it.progress < 0.9f) || it.upNext) }
        .sortedByDescending { it.updatedAt }

    fun dismiss(id: Int) {
        val list = entries.map { if (it.id == id) it.copy(dismissed = true) else it }
        entries = list
        viewModelScope.launch { ds.edit { it[KEY] = gson.toJson(list) } }
    }

    fun get(id: Int) = entries.firstOrNull { it.id == id }

    private fun update(item: Item, change: (Entry) -> Entry) {
        val type = if (item.media_type == "movie" || item.title != null) "movie" else "tv"
        val base = get(item.id) ?: Entry(item.id, type, item.label, item.poster_path, source = item.source)
        val next = change(base).copy(
            title = item.label.ifBlank { base.title },
            poster = item.poster_path ?: base.poster,
            source = item.source ?: base.source
        )
        val list = listOf(next) + entries.filter { it.id != item.id }
        entries = list
        viewModelScope.launch { ds.edit { it[KEY] = gson.toJson(list) } }
    }

    fun toggleFavorite(item: Item) = update(item) { it.copy(favorite = !it.favorite) }

    fun toggleWatchlist(item: Item) = update(item) { it.copy(watchlist = !it.watchlist) }

    fun toggleWatched(item: Item, s: Int, e: Int) = update(item) {
        val tag = "s${s}e$e"; val w = it.watched.orEmpty()
        it.copy(watched = if (tag in w) w - tag else w + tag, season = s, episode = e)
    }

    fun toggleMovieWatched(item: Item) = update(item) {
        val w = it.watched.orEmpty()
        it.copy(watched = if (WATCHED_MOVIE_TAG in w) w - WATCHED_MOVIE_TAG else w + WATCHED_MOVIE_TAG)
    }

    /** %90'ı geçince veya bitince "izlendi" sayılır; dizide sıradaki bölüme geçilir, konum sıfırlanır. */
    fun saveProgress(item: Item, s: Int, e: Int, pos: Long, dur: Long, ended: Boolean = false) = update(item) {
        val now = System.currentTimeMillis()
        val done = ended || (dur > 0 && pos >= dur * 0.9)
        when {
            done && it.type == "tv" -> it.copy(
                watched = (it.watched.orEmpty() + "s${s}e$e").distinct(),
                season = s, episode = e + 1, positionMs = 0, durationMs = 0,
                upNext = true, dismissed = false, updatedAt = now
            )
            done -> it.copy(positionMs = 0, durationMs = 0, updatedAt = 0, upNext = false)
            else -> it.copy(
                season = s, episode = e, positionMs = pos, durationMs = dur,
                upNext = false, dismissed = false, updatedAt = now
            )
        }
    }
}

// ---------- Favori ve İzleme Listesi butonları ----------
@Composable
fun FavoriteButton(item: Item, lib: LibraryVM) {
    val fav = lib.get(item.id)?.favorite == true
    OutlinedButton(
        onClick = { lib.toggleFavorite(item) },
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ap.AccentText),
        border = androidx.compose.foundation.BorderStroke(1.dp, Ap.Line)
    ) {
        Icon(
            painterResource(if (fav) R.drawable.ic_star_filled else R.drawable.ic_star_outline),
            contentDescription = null,
            tint = Ap.AccentText,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(if (fav) "Favorilerde" else "Favorilere ekle", color = Ap.AccentText)
    }
}

@Composable
fun WatchlistButton(item: Item, lib: LibraryVM) {
    val inWatchlist = lib.get(item.id)?.watchlist == true
    OutlinedButton(
        onClick = { lib.toggleWatchlist(item) },
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ap.AccentText),
        border = androidx.compose.foundation.BorderStroke(1.dp, Ap.Line)
    ) {
        Icon(
            painterResource(if (inWatchlist) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline),
            contentDescription = null,
            tint = Ap.AccentText,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(if (inWatchlist) "İzleme listemde" else "İzlemek istediklerime ekle", color = Ap.AccentText)
    }
}

@Composable
fun MovieWatchedButton(item: Item, lib: LibraryVM) {
    val watched = lib.get(item.id)?.isMovieWatched == true
    OutlinedButton(
        onClick = { lib.toggleMovieWatched(item) },
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (watched) Ap.Green else Ap.AccentText
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (watched) Ap.Green else Ap.Line)
    ) {
        Icon(
            painterResource(if (watched) R.drawable.ic_check else R.drawable.ic_star_outline),
            contentDescription = null,
            tint = if (watched) Ap.Green else Ap.AccentText,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (watched) "İzlendi" else "İzledim olarak işaretle",
            color = if (watched) Ap.Green else Ap.AccentText
        )
    }
}

// ---------- Kaldığın yerden devam ----------
@Composable
fun ContinueRow(lib: LibraryVM, onOpen: (Entry) -> Unit) {
    val list = lib.continueWatching
    if (list.isEmpty()) return
    Column(Modifier.padding(top = 16.dp)) {
        Text("Devam et", color = Ap.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list) { e ->
                Column(Modifier.width(120.dp).clickable { onOpen(e) }) {
                    Box {
                        AsyncImage(webImg(e.poster), e.title, Modifier.size(120.dp, 170.dp).clip(RoundedCornerShape(12.dp)).background(Ap.Raised))
                        IconButton(
                            onClick = { lib.dismiss(e.id) },
                            modifier = Modifier.align(Alignment.TopEnd).defaultMinSize(48.dp, 48.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(26.dp).background(Color(0xAA000000), RoundedCornerShape(50)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(painterResource(R.drawable.ic_jclose), contentDescription = "Listeden kaldır", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    if (!e.upNext) LinearProgressIndicator(
                        progress = { e.progress },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        color = Ap.Accent,
                        trackColor = Ap.Raised
                    )
                    Text(e.title, color = Ap.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val ep = if (e.type == "tv") "Sezon ${e.season} · Bölüm ${e.episode}" else ""
                    Text(
                        if (e.upNext) "Sıradaki: $ep" else listOf(ep, fmtRemaining(e.durationMs - e.positionMs)).filter { it.isNotEmpty() }.joinToString(" · "),
                        color = Ap.Muted, fontSize = 11.sp, maxLines = 2
                    )
                }
            }
        }
    }
}

// ---------- İzlemek İstediklerim ----------
@Composable
fun WatchlistRow(lib: LibraryVM, onOpen: (Entry) -> Unit) {
    val all = lib.watchlistItems
    if (all.isEmpty()) return
    var filter by remember { mutableIntStateOf(0) }
    val filtered = when (filter) {
        1 -> all.filter { it.type == "movie" }
        2 -> all.filter { it.type == "tv" }
        else -> all
    }
    Column(Modifier.padding(top = 16.dp)) {
        Text("İzlemek istediklerim", color = Ap.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            items(listOf("Tümü (${all.size})", "Filmler", "Diziler").indices.toList()) { idx ->
                val lbl = when (idx) {
                    1 -> "Filmler"
                    2 -> "Diziler"
                    else -> "Tümü (${all.size})"
                }
                FilterChip(
                    selected = filter == idx,
                    onClick = { filter = idx },
                    label = { Text(lbl, fontSize = 12.sp) }
                )
            }
        }
        if (filtered.isEmpty()) {
            Text("Bu kategoride kayıtlı içerik yok.", color = Ap.Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(filtered) { e ->
                    Column(Modifier.width(100.dp).clickable { onOpen(e) }) {
                        Box {
                            AsyncImage(webImg(e.poster), e.title, Modifier.size(100.dp, 145.dp).clip(RoundedCornerShape(12.dp)).background(Ap.Raised))
                            val badge = when {
                                e.isMovieWatched -> "İzlendi"
                                e.type == "tv" && e.watchedEpisodeCount > 0 -> "${e.watchedEpisodeCount} blm"
                                else -> null
                            }
                            if (badge != null) {
                                Text(
                                    badge,
                                    color = Ap.OnAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Ap.GreenFill)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(e.title, color = Ap.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }
}

// ---------- Favoriler ----------
@Composable
fun FavoritesRow(lib: LibraryVM, onOpen: (Entry) -> Unit) {
    val list = lib.favorites
    if (list.isEmpty()) return
    Column(Modifier.padding(top = 16.dp)) {
        Text("Favorilerim", color = Ap.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list) { e ->
                Column(Modifier.width(100.dp).clickable { onOpen(e) }) {
                    AsyncImage(webImg(e.poster), e.title, Modifier.size(100.dp, 145.dp).clip(RoundedCornerShape(12.dp)).background(Ap.Raised))
                    Text(e.title, color = Ap.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

// ---------- Bölüm listesi (TMDB) ve izleme işareti ----------
@Composable
fun EpisodeList(
    item: Item,
    lib: LibraryVM,
    onPlay: ((season: Int, episode: Int, totalEpisodes: Int) -> Unit)? = null
) {
    var seasons by remember(item.id) { mutableIntStateOf(1) }
    var season by remember(item.id) { mutableIntStateOf(lib.get(item.id)?.season ?: 1) }
    var eps by remember(item.id, season) { mutableStateOf<List<Ep>>(emptyList()) }
    var loadError by remember(item.id, season) { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        if (!hasTmdbToken()) return@LaunchedEffect
        runCatching {
            seasons = (api.tvInfo(item.id).number_of_seasons ?: 1).coerceAtLeast(1)
        }
    }
    LaunchedEffect(item.id, season) {
        if (!hasTmdbToken()) return@LaunchedEffect
        loadError = false
        runCatching {
            eps = api.season(item.id, season).episodes.orEmpty()
        }.onFailure {
            eps = emptyList()
            loadError = true
        }
    }
    val watched = lib.get(item.id)?.watched.orEmpty()
    val distinctEpisodeRuntimes = eps.mapNotNull { it.runtime?.takeIf { runtime -> runtime > 0 } }.distinct()
    val showEpisodeRuntime = distinctEpisodeRuntimes.size > 1

    Column {
        Text("Bölümler", color = Ap.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items((1..seasons).toList()) { s ->
                FilterChip(selected = s == season, onClick = { season = s }, label = { Text("Sezon $s") })
            }
        }
        if (eps.isEmpty()) {
            Text(
                if (loadError) "Bu sezonun bölüm bilgileri yüklenemedi." else "Bölüm bilgisi bulunamadı.",
                color = Ap.Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        eps.forEach { ep ->
            val done = "s${season}e${ep.episode_number}" in watched
            Row(
                Modifier.fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable {
                        if (onPlay != null) onPlay(season, ep.episode_number, eps.size)
                        else lib.toggleWatched(item, season, ep.episode_number)
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (done) Ap.GreenFill else Ap.Raised),
                    Alignment.Center
                ) {
                    if (done) {
                        Icon(painterResource(R.drawable.ic_check), contentDescription = "İzlendi", tint = Ap.OnAccent, modifier = Modifier.size(18.dp))
                    } else {
                        Text("${ep.episode_number}", color = Ap.Text)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(ep.name ?: "Bölüm ${ep.episode_number}", color = Ap.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (showEpisodeRuntime) ep.runtime?.takeIf { it > 0 }?.let {
                        Text("$it dk", color = Ap.Muted, fontSize = 12.sp)
                    }
                }
                TextButton(
                    onClick = { lib.toggleWatched(item, season, ep.episode_number) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Ap.AccentText)
                ) {
                    if (done) {
                        Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Ap.AccentText, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(if (done) "İzlendi" else "İşaretle", fontSize = 12.sp, color = Ap.AccentText)
                }
            }
        }
    }
}

// ---------- Süre biçimleri ----------
/** 4330000 ms -> "1:12:10", 612000 -> "10:12" */
fun fmtTime(ms: Long): String {
    val t = ms / 1000; val h = t / 3600; val m = (t % 3600) / 60; val sec = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

/** "1 sa 12 dk kaldı", "53 dk kaldı", "1 dk'dan az kaldı" */
fun fmtRemaining(ms: Long): String {
    val min = (ms / 60000).coerceAtLeast(0)
    return when {
        min >= 60 -> "${min / 60} sa ${min % 60} dk kaldı"
        min >= 1 -> "$min dk kaldı"
        else -> "1 dk'dan az kaldı"
    }
}

// ---------- Kaldığın yerden oynatan oynatıcı ----------
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun ResumePlayer(
    url: String, item: Item, season: Int, episode: Int, lib: LibraryVM,
    hasNext: Boolean, onNext: () -> Unit, onClose: () -> Unit,
    onEpisodes: () -> Unit = onClose,
    requestHeaders: Map<String, String> = emptyMap(),
    mimeType: String? = null,
    onPlaybackError: (PlaybackException) -> Unit = {},
    onPlaybackTimeout: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val saved = remember(item.id, season, episode) {
        lib.get(item.id)?.takeIf { it.season == season && it.episode == episode && it.positionMs > 30_000 && it.progress < 0.9f }
    }
    var banner by remember(item.id, season, episode) { mutableStateOf(saved != null) }
    var ended by remember(item.id, season, episode) { mutableStateOf(false) }
    var videoSize by remember { mutableStateOf("Büyük") }

    val detectedServerMime = remember(url, requestHeaders, mimeType) { AtomicReference<String?>(null) }
    var retriedWithServerMime by remember(url, requestHeaders, mimeType) { mutableStateOf(false) }
    var currentAttemptMime by remember(url, requestHeaders, mimeType) {
        mutableStateOf(StreamResolver.resolveStreamMimeType(url, mimeType))
    }

    val player = remember(url, requestHeaders, mimeType) {
        val normalizedHeaders = StreamResolver.normalizeMediaRequestHeaders(requestHeaders)
        val userAgent = normalizedHeaders.entries
            .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
            ?.value
            ?: "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(normalizedHeaders)
        val guardedHttpFactory = ValidatingHttpDataSourceFactory(httpFactory, detectedServerMime)
        val dataSourceFactory = DefaultDataSource.Factory(ctx, guardedHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val initialMime = StreamResolver.resolveStreamMimeType(url, mimeType)
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                val mediaItem = MediaItem.Builder().setUri(url).apply {
                    initialMime?.takeIf { it.isNotBlank() }?.let { setMimeType(it) }
                }.build()
                setMediaItem(mediaItem)
                prepare()
                if (saved != null) seekTo((saved.positionMs - 5000).coerceAtLeast(0))
                playWhenReady = true
            }
    }
    fun save() { if (player.duration > 0) lib.saveProgress(item, season, episode, player.currentPosition, player.duration, ended) }

    LaunchedEffect(player) {
        var bufferingSince = 0L
        while (true) {
            if (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING) {
                if (bufferingSince == 0L) bufferingSince = SystemClock.elapsedRealtime()
                if (SystemClock.elapsedRealtime() - bufferingSince >= 25_000L) {
                    android.widget.Toast.makeText(ctx, "Video uzun süre yüklenemedi; başka kaynak deneniyor.", android.widget.Toast.LENGTH_SHORT).show()
                    onPlaybackTimeout()
                    break
                }
            } else {
                bufferingSince = 0L
            }
            delay(1000)
        }
    }
    LaunchedEffect(player) { while (true) { delay(5000); save() } }
    LaunchedEffect(banner) { if (banner) { delay(6000); banner = false } }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) { ended = true; save() } }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val isUnrecognized = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                    error.cause is UnrecognizedInputFormatException
                val serverMime = detectedServerMime.get()
                if (isUnrecognized && !retriedWithServerMime && !serverMime.isNullOrBlank() && serverMime != currentAttemptMime) {
                    retriedWithServerMime = true
                    currentAttemptMime = serverMime
                    val retryItem = MediaItem.Builder().setUri(url).setMimeType(serverMime).build()
                    player.setMediaItem(retryItem)
                    player.prepare()
                    if (saved != null) player.seekTo((saved.positionMs - 5000).coerceAtLeast(0))
                    player.playWhenReady = true
                    return
                }
                val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("video kaynağı")
                val msg = if (isUnrecognized || error.cause is HttpDataSource.InvalidContentTypeException) {
                    "Bu akış biçimi oynatılamadı ($host); sıradaki kaynak deneniyor."
                } else {
                    "Oynatma başarısız: ${error.errorCodeName} ($host)"
                }
                android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show()
                onPlaybackError(error)
            }
        }
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_PAUSE) save() }
        player.addListener(l); owner.lifecycle.addObserver(obs)
        onDispose { save(); owner.lifecycle.removeObserver(obs); player.removeListener(l); player.release() }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val videoModifier = when (videoSize) {
            "Küçük" -> Modifier.fillMaxWidth(0.60f).aspectRatio(16f / 9f).align(Alignment.Center)
            "Orta" -> Modifier.fillMaxWidth(0.80f).aspectRatio(16f / 9f).align(Alignment.Center)
            else -> Modifier.fillMaxSize()
        }
        AndroidView(
            factory = { PlayerView(it).apply {
                this.player = player
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            } },
            modifier = videoModifier,
            update = { it.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT; it.player = player }
        )
        PlayerControls(
            player, "${item.label}${if (item.title == null) " ($episode)" else ""}",
            hasNext, onNext, onEpisodes, onClose,
            videoSize = videoSize,
            onVideoSizeChange = { videoSize = it },
            onFullscreen = { videoSize = "Büyük" }
        )

        if (banner && saved != null) Row(
            Modifier.align(Alignment.TopCenter).padding(top = 60.dp).background(Color(0xCC000000), RoundedCornerShape(14.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Kaldığın yerden devam: ${fmtTime(saved.positionMs)}", color = Color.White, fontSize = 13.sp)
            Spacer(Modifier.width(12.dp))
            TextButton(
                onClick = { player.seekTo(0); banner = false },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) { Text("Baştan başla") }
        }
        if (ended && hasNext) {
            Button(onClick = onNext, modifier = Modifier.align(Alignment.Center).defaultMinSize(minHeight = 48.dp)) {
                Text("Sonraki bölüm")
                Spacer(Modifier.width(4.dp))
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ---------- Aries ana sayfası: tek dokunuşla "Kaldığın yerden devam et" kartı ----------
@Composable
fun HomeContinueCard(lib: LibraryVM, onResume: (Entry) -> Unit) {
    val e = lib.continueWatching.firstOrNull() ?: return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Ap.Card)
            .clickable { onResume(e) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(webImg(e.poster), e.title, Modifier.size(56.dp, 80.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Kaldığın yerden devam et", color = Ap.Muted, fontSize = 11.sp)
            Text(e.title, color = Ap.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val ep = if (e.type == "tv") "Sezon ${e.season} · Bölüm ${e.episode}" else ""
            Text(
                if (e.upNext) "Sıradaki: $ep"
                else listOf(ep, fmtRemaining(e.durationMs - e.positionMs)).filter { it.isNotEmpty() }.joinToString(" · "),
                color = Ap.Muted, fontSize = 12.sp
            )
            if (!e.upNext) LinearProgressIndicator(
                progress = { e.progress },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                color = Ap.Accent,
                trackColor = Ap.Raised
            )
        }
        Icon(
            painterResource(R.drawable.ic_play),
            contentDescription = "Devam et",
            tint = Ap.AccentText,
            modifier = Modifier.padding(start = 10.dp).size(24.dp)
        )
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private class ValidatingHttpDataSourceFactory(
    private val upstream: HttpDataSource.Factory,
    private val detectedMimeRef: AtomicReference<String?>
) : DataSource.Factory {
    override fun createDataSource(): DataSource = ValidatingHttpDataSource(upstream.createDataSource(), detectedMimeRef)
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private class ValidatingHttpDataSource(
    private val upstream: HttpDataSource,
    private val detectedMimeRef: AtomicReference<String?>
) : DataSource {
    private var currentUri: String = ""
    private var checkedHead = false

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        currentUri = dataSpec.uri.toString()
        checkedHead = dataSpec.position > 0L
        val length = upstream.open(dataSpec)
        val contentType = upstream.responseHeaders.entries
            .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
            ?.value?.firstOrNull()
        if (StreamResolver.isNonMediaContentType(contentType)) {
            runCatching { upstream.close() }
            throw HttpDataSource.InvalidContentTypeException(contentType.orEmpty(), dataSpec)
        }
        StreamResolver.resolveStreamMimeType(currentUri, contentType)?.let { resolved ->
            detectedMimeRef.compareAndSet(null, resolved)
        }
        return length
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val count = upstream.read(buffer, offset, length)
        if (!checkedHead && count > 0) {
            checkedHead = true
            val head = String(buffer, offset, minOf(count, 96), Charsets.UTF_8)
                .trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            val lower = head.lowercase(Locale.ROOT)
            when {
                head.startsWith("#EXTM3U") ->
                    detectedMimeRef.compareAndSet(null, androidx.media3.common.MimeTypes.APPLICATION_M3U8)
                lower.startsWith("<mpd") || lower.contains("<mpd ") ->
                    detectedMimeRef.compareAndSet(null, androidx.media3.common.MimeTypes.APPLICATION_MPD)
                lower.startsWith("<!doctype html") || lower.startsWith("<html") ->
                    throw IOException("Sunucu video yerine HTML sayfası döndürdü.")
            }
        }
        return count
    }

    override fun getUri(): Uri? = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        upstream.close()
    }
}
