package com.cem.jarvis.media

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.ExoPlayer
import com.cem.jarvis.R
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class PlayerHud(val iconRes: Int, val label: String)

/*
 * Oynatıcı kontrolleri: başlık, kilit, 10 sn geri/ileri, oynat/duraklat, süre çubuğu,
 * Netlik, Hız, Ses, Altyazılar, Görüntü, Tam ekran, Bölüm, Sonraki Bölüm.
 * Sol yarıda parlaklık, sağ yarıda ses kaydırma. Çift dokunuş: sol yarı -10 sn, sağ yarı +10 sn.
 */
@Composable
fun PlayerControls(
    player: ExoPlayer, title: String, hasNext: Boolean,
    onNext: () -> Unit, onEpisodes: () -> Unit, onClose: () -> Unit,
    videoSize: String = "Büyük", onVideoSizeChange: (String) -> Unit = {},
    onFullscreen: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val act = remember(ctx) {
        var current: Context = ctx
        while (current !is Activity && current is ContextWrapper) current = current.baseContext
        current as? Activity
    }
    val originalBrightness = remember(act) { act?.window?.attributes?.screenBrightness ?: -1f }
    val prefs = remember { ctx.getSharedPreferences("aries_player", Context.MODE_PRIVATE) }
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var show by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(true) }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(prefs.getFloat("speed", 1f)) }
    var quality by remember { mutableStateOf("Otomatik") }
    var menu by remember { mutableStateOf<String?>(null) }
    var hud by remember { mutableStateOf<PlayerHud?>(null) }
    var volF by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)) }

    DisposableEffect(Unit) {
        act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            act?.window?.let { window ->
                val attributes = window.attributes
                attributes.screenBrightness = originalBrightness
                window.attributes = attributes
                WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    DisposableEffect(fullscreen) {
        val window = act?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen) controller.hide(WindowInsetsCompat.Type.systemBars())
            else controller.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { if (fullscreen && window != null) WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars()) }
    }
    LaunchedEffect(speed) { player.setPlaybackSpeed(speed); prefs.edit().putFloat("speed", speed).apply() }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                pos = player.currentPosition
                dur = player.duration.coerceAtLeast(0)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                pos = player.currentPosition
                dur = player.duration.coerceAtLeast(0)
                playing = player.isPlaying
            }
        }
        pos = player.currentPosition
        dur = player.duration.coerceAtLeast(0)
        playing = player.isPlaying
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, playing) {
        while (playing) {
            pos = player.currentPosition
            dur = player.duration.coerceAtLeast(0)
            delay(500)
        }
    }
    LaunchedEffect(show, playing, menu, pos / 4000) { if (show && playing && menu == null) { delay(3500); show = false } }
    LaunchedEffect(hud) { if (hud != null) { delay(900); hud = null } }

    fun seekBy(ms: Long) { player.seekTo((player.currentPosition + ms).coerceIn(0, dur)); pos = player.currentPosition }
    fun params(f: (androidx.media3.common.TrackSelectionParameters.Builder) -> Unit) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().also(f).build()
    }

    Box(
        Modifier.fillMaxSize()
            .pointerInput(locked) {
                detectTapGestures(
                    onTap = { show = !show; menu = null },
                    onDoubleTap = { o ->
                        if (!locked) {
                            val backward = o.x < size.width / 2
                            seekBy(if (backward) -10_000 else 10_000)
                            hud = PlayerHud(
                                if (backward) R.drawable.ic_replay_10 else R.drawable.ic_forward_10,
                                "10 sn"
                            )
                        }
                    }
                )
            }
            .pointerInput(locked) {
                if (locked) return@pointerInput
                detectVerticalDragGestures { change, dy ->
                    val d = -dy / size.height
                    if (change.position.x < size.width / 2) {
                        val w = act?.window ?: return@detectVerticalDragGestures
                        val lp = w.attributes
                        val cur = if (lp.screenBrightness < 0) 0.5f else lp.screenBrightness
                        lp.screenBrightness = (cur + d).coerceIn(0.02f, 1f); w.attributes = lp
                        hud = PlayerHud(R.drawable.ic_brightness, "${(lp.screenBrightness * 100).roundToInt()}%")
                    } else {
                        volF = (volF + d).coerceIn(0f, 1f)
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, (volF * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt(), 0)
                        hud = PlayerHud(R.drawable.ic_volume, "${(volF * 100).roundToInt()}%")
                    }
                }
            }
    ) {
        hud?.let { h ->
            Row(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 70.dp)
                    .background(Color(0xAA000000), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(h.iconRes), contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(h.label, color = Color.White, fontSize = 16.sp)
            }
        }

        if (show && locked) {
            IconButton(
                onClick = { locked = false },
                modifier = Modifier.align(Alignment.CenterEnd).padding(24.dp).defaultMinSize(48.dp, 48.dp)
            ) {
                Icon(painterResource(R.drawable.ic_lock), contentDescription = "Kilidi aç", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }

        if (show && !locked) Column(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xAA000000), Color.Transparent, Color(0xBB000000)))).padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Üst: geri, başlık, kilit
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                    Icon(painterResource(R.drawable.ic_chevron_left), contentDescription = "Geri", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Text(title, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1)
                IconButton(onClick = { locked = true; show = false }, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                    Icon(painterResource(R.drawable.ic_lock_open), contentDescription = "Ekranı kilitle", tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            // Orta: -10 / oynat / +10
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { seekBy(-10_000) }, modifier = Modifier.padding(horizontal = 12.dp).size(56.dp)) {
                    Icon(painterResource(R.drawable.ic_replay_10), contentDescription = "10 saniye geri", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(
                    onClick = { if (player.isPlaying) player.pause() else player.play(); playing = player.isPlaying },
                    modifier = Modifier.padding(horizontal = 12.dp).size(64.dp)
                ) {
                    Icon(
                        painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = if (playing) "Duraklat" else "Oynat",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
                IconButton(onClick = { seekBy(10_000) }, modifier = Modifier.padding(horizontal = 12.dp).size(56.dp)) {
                    Icon(painterResource(R.drawable.ic_forward_10), contentDescription = "10 saniye ileri", tint = Color.White, modifier = Modifier.size(34.dp))
                }
            }
            // Alt: süre çubuğu + seçenekler
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fmtTime(pos), color = Color.White, fontSize = 12.sp)
                    Slider(
                        value = if (dur > 0) pos.toFloat() / dur else 0f,
                        onValueChange = { player.seekTo((it * dur).toLong()); pos = player.currentPosition },
                        colors = SliderDefaults.colors(
                            thumbColor = Ap.Accent,
                            activeTrackColor = Ap.Accent,
                            inactiveTrackColor = Color(0x66FFFFFF)
                        ),
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    Text(fmtTime(dur), color = Color.White, fontSize = 12.sp)
                }
                val hasText = player.currentTracks.groups.any { it.type == C.TRACK_TYPE_TEXT }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
                    Opt("HD Netlik ($quality)") { menu = "q" }
                    Opt("Hız (${"%.2f".format(Locale.US, speed).trimEnd('0').trimEnd('.')}x)") { menu = "s" }
                    Opt("Ses") { menu = "a" }
                    Opt("Altyazılar", enabled = hasText) { menu = "t" }
                    Opt("Görüntü ($videoSize)") { menu = "v" }
                    Opt(if (fullscreen) "Tam ekrandan çık" else "Tam ekran") { fullscreen = !fullscreen; onFullscreen() }
                    Opt("Bölüm") { onEpisodes() }
                    if (hasNext) {
                        Row(
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { onNext() }.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sonraki Bölüm", color = Color.White, fontSize = 12.sp)
                            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Açılır menüler (aktif temaya ve vurgu rengine uyumlu)
        if (menu != null && !locked) Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 84.dp)
                .background(Ap.Card2, RoundedCornerShape(16.dp))
                .padding(8.dp)
        ) {
            when (menu) {
                "q" -> listOf("Otomatik" to 0, "360P" to 360, "540P" to 540, "720P" to 720, "1080P" to 1080).forEach { (l, h) ->
                    MenuItem(l, quality == l) {
                        quality = l
                        params { if (h == 0) it.clearVideoSizeConstraints() else it.setMaxVideoSize(Int.MAX_VALUE, h) }
                        menu = null
                    }
                }
                "s" -> listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v -> MenuItem("${"%.2f".format(Locale.US, v).trimEnd('0').trimEnd('.')}x", speed == v) { speed = v; menu = null } }
                "a" -> player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.forEachIndexed { i, g ->
                    MenuItem(g.getTrackFormat(0).language ?: "Ses ${i + 1}", g.isSelected) {
                        params { it.setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)) }; menu = null
                    }
                }
                "v" -> listOf("Küçük", "Orta", "Büyük", "Ekrana sığdır").forEach { size ->
                    MenuItem(size, videoSize == size || (size == "Ekrana sığdır" && videoSize == "Büyük")) {
                        onVideoSizeChange(if (size == "Ekrana sığdır") "Büyük" else size)
                        menu = null
                    }
                }
                "t" -> {
                    MenuItem("Kapalı", false) { params { it.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true) }; menu = null }
                    player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.forEachIndexed { i, g ->
                        MenuItem(g.getTrackFormat(0).language ?: "Altyazı ${i + 1}", g.isSelected) {
                            params { it.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)) }; menu = null
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Opt(text: String, enabled: Boolean = true, onClick: () -> Unit) =
    Box(
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (enabled) Color.White else Color(0x66FFFFFF), fontSize = 12.sp)
    }

@Composable private fun MenuItem(text: String, selected: Boolean, onClick: () -> Unit) =
    Text(
        text,
        color = if (selected) Ap.AccentText else Ap.Text,
        fontSize = 14.sp,
        modifier = Modifier.fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .background(if (selected) Ap.AccentSoft else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    )
