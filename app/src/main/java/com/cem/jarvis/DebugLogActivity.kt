package com.cem.jarvis

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DebugLogFilter(val label: String) {
    ALL("Tümü"),
    ACTIVE_JOBS("İşler"),
    ERRORS_24H("24s Hatalar")
}

sealed interface DebugLogUiState {
    data object Loading : DebugLogUiState
    data class Ready(
        val jobs: List<WorkJobSnapshot>,
        val errors24h: List<DiagnosticErrorEntry>,
        val filter: DebugLogFilter,
        val raporMarkdown: String,
        val lastUpdatedMs: Long
    ) : DebugLogUiState
}

class DebugLogViewModel(app: Application) : AndroidViewModel(app) {
    private val filterFlow = MutableStateFlow(DebugLogFilter.ALL)
    private val manualJobsFlow = MutableStateFlow<List<WorkJobSnapshot>?>(null)
    private val lastRefreshFlow = MutableStateFlow(System.currentTimeMillis())

    val uiState: StateFlow<DebugLogUiState> = combine(
        DebugLogRepository.observeWorkJobs(app),
        manualJobsFlow,
        DebugLogRepository.observeLast24hErrors(app),
        filterFlow,
        lastRefreshFlow
    ) { liveJobs, manualJobs, errors24h, filter, _ ->
        val jobs = if (liveJobs.isNotEmpty() || manualJobs == null) liveJobs else manualJobs
        val now = System.currentTimeMillis()
        DebugLogUiState.Ready(
            jobs = jobs,
            errors24h = errors24h,
            filter = filter,
            raporMarkdown = DebugLogMapper.buildRaporMdMarkdown(jobs, errors24h, now),
            lastUpdatedMs = now
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DebugLogUiState.Loading
    )

    fun setFilter(filter: DebugLogFilter) {
        filterFlow.value = filter
    }

    fun refreshNow() {
        viewModelScope.launch {
            manualJobsFlow.value = DebugLogRepository.fetchSnapshotNow(getApplication())
            lastRefreshFlow.value = System.currentTimeMillis()
        }
    }

    fun clearErrors() {
        AppDiagnostics.clear(getApplication())
        lastRefreshFlow.value = System.currentTimeMillis()
    }
}

class DebugLogActivity : ComponentActivity() {
    private val viewModel: DebugLogViewModel by viewModels()
    private var pendingRaporMarkdown: String = ""

    private val saveRaporLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val content = pendingRaporMarkdown
        if (uri == null || content.isBlank()) return@registerForActivityResult
        val ok = runCatching {
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null
        }.getOrDefault(false)
        Toast.makeText(
            this,
            if (ok) "RAPOR.md dosyası kaydedildi." else "RAPOR.md dosyası yazılamadı.",
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (!BuildConfig.DEBUG) {
            finish()
            return
        }
        ThemeManager.init(this)
        val initial = ThemeManager.current
        enableEdgeToEdge(
            statusBarStyle = if (initial.isLight) {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (initial.isLight) {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            }
        )
        super.onCreate(savedInstanceState)

        setContent {
            val tokens by ThemeManager.tokensFlow.collectAsStateWithLifecycle()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SideEffect {
                ThemeManager.syncSystemBars(window, tokens)
            }

            val scheme = if (tokens.isLight) {
                lightColorScheme(
                    primary = Color(tokens.accent),
                    onPrimary = Color(tokens.onAccent),
                    secondary = Color(tokens.accentText),
                    background = Color(tokens.bg),
                    onBackground = Color(tokens.text),
                    surface = Color(tokens.card2),
                    onSurface = Color(tokens.text),
                    surfaceVariant = Color(tokens.raised),
                    onSurfaceVariant = Color(tokens.muted),
                    outline = Color(tokens.line),
                    error = Color(tokens.red)
                )
            } else {
                darkColorScheme(
                    primary = Color(tokens.accent),
                    onPrimary = Color(tokens.onAccent),
                    secondary = Color(tokens.accentText),
                    background = Color(tokens.bg),
                    onBackground = Color(tokens.text),
                    surface = Color(tokens.card),
                    onSurface = Color(tokens.text),
                    surfaceVariant = Color(tokens.raised),
                    onSurfaceVariant = Color(tokens.muted),
                    outline = Color(tokens.line),
                    error = Color(tokens.red)
                )
            }

            MaterialTheme(colorScheme = scheme) {
                DebugLogScreen(
                    tokens = tokens,
                    uiState = uiState,
                    onBack = { finish() },
                    onRefresh = { viewModel.refreshNow() },
                    onSelectFilter = { viewModel.setFilter(it) },
                    onClearErrors = {
                        viewModel.clearErrors()
                        Toast.makeText(this, "Hata günlüğü temizlendi.", Toast.LENGTH_SHORT).show()
                    },
                    onCopyRapor = { markdown ->
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("aries_rapor_md", markdown))
                        Toast.makeText(this, "RAPOR.md verisi panoya kopyalandı.", Toast.LENGTH_SHORT).show()
                    },
                    onSaveRaporFile = { markdown ->
                        pendingRaporMarkdown = markdown
                        runCatching { saveRaporLauncher.launch("RAPOR.md") }
                    },
                    onShareRapor = { markdown ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Aries Debug Log — RAPOR.md Verisi")
                            putExtra(Intent.EXTRA_TEXT, markdown)
                        }
                        runCatching {
                            startActivity(Intent.createChooser(intent, "RAPOR.md verisini paylaş"))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DebugLogScreen(
    tokens: ThemeTokens,
    uiState: DebugLogUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectFilter: (DebugLogFilter) -> Unit,
    onClearErrors: () -> Unit,
    onCopyRapor: (String) -> Unit,
    onSaveRaporFile: (String) -> Unit,
    onShareRapor: (String) -> Unit
) {
    val bgColor = Color(tokens.bg)
    val glowPrimary = Color(tokens.glowPrimary)
    val cardColor = Color(tokens.card)
    val raisedColor = Color(tokens.raised)
    val lineColor = Color(tokens.line)
    val textColor = Color(tokens.text)
    val mutedColor = Color(tokens.muted)
    val accentColor = Color(tokens.accent)
    val accentTextColor = Color(tokens.accentText)
    val onAccentColor = Color(tokens.onAccent)

    var showMarkdownPreview by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = bgColor,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("debug_log_back_btn")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Geri",
                        tint = textColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Debug Log",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(tokens.amberFill))
                                .border(1.dp, Color(tokens.amber).copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "DEBUG",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(tokens.amber)
                            )
                        }
                    }
                    Text(
                        text = "Canlı WorkManager · 24s Senkronizasyon",
                        fontSize = 12.sp,
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("debug_log_refresh_btn")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_refresh),
                        contentDescription = "Durumu yenile",
                        tint = accentTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        bottomBar = {
            if (uiState is DebugLogUiState.Ready) {
                Surface(
                    color = cardColor.copy(alpha = 0.96f),
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, lineColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onCopyRapor(uiState.raporMarkdown) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = onAccentColor
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("debug_log_copy_rapor_btn")
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_copy),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "RAPOR.md Kopyala",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { onSaveRaporFile(uiState.raporMarkdown) },
                            border = BorderStroke(1.dp, lineColor),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("debug_log_save_rapor_btn")
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_file),
                                contentDescription = "RAPOR.md kaydet",
                                tint = textColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kaydet",
                                fontSize = 12.sp,
                                color = textColor,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { onShareRapor(uiState.raporMarkdown) },
                            border = BorderStroke(1.dp, lineColor),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("debug_log_share_rapor_btn")
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_open_external),
                                contentDescription = "Paylaş",
                                tint = textColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Paylaş",
                                fontSize = 12.sp,
                                color = textColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glowPrimary.copy(alpha = if (tokens.isLight) 0.08f else 0.16f),
                            bgColor,
                            bgColor
                        )
                    )
                )
                .padding(innerPadding)
        ) {
            when (uiState) {
                DebugLogUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "WorkManager akışı bağlanıyor…",
                            fontSize = 14.sp,
                            color = mutedColor
                        )
                    }
                }

                is DebugLogUiState.Ready -> {
                    val showJobs = uiState.filter == DebugLogFilter.ALL || uiState.filter == DebugLogFilter.ACTIVE_JOBS
                    val showErrors = uiState.filter == DebugLogFilter.ALL || uiState.filter == DebugLogFilter.ERRORS_24H

                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .align(Alignment.TopCenter)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "hero") {
                            LiveSummaryHeroCard(
                                tokens = tokens,
                                state = uiState
                            )
                        }

                        item(key = "filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DebugLogFilter.entries.forEach { filter ->
                                    val selected = uiState.filter == filter
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (selected) accentColor else raisedColor)
                                            .border(
                                                1.dp,
                                                if (selected) accentColor else lineColor,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clickable { onSelectFilter(filter) }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .testTag("debug_log_filter_${filter.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = filter.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) onAccentColor else textColor
                                        )
                                    }
                                }
                            }
                        }

                        if (showJobs) {
                            item(key = "jobs_header") {
                                SectionHeaderRow(
                                    title = "WorkManager İşlemleri (${uiState.jobs.size})",
                                    subtitle = "Canlı durum akışı",
                                    tokens = tokens
                                )
                            }
                            if (uiState.jobs.isEmpty()) {
                                item(key = "jobs_empty") {
                                    EmptyStateCard(
                                        tokens = tokens,
                                        iconRes = R.drawable.ic_info,
                                        title = "Henüz kuyrukta WorkManager işi yok",
                                        description = "Haberler, Futbol, Kariyer veya Fiyat Alarmları zamanlandığında canlı durumları burada listelenir."
                                    )
                                }
                            } else {
                                items(uiState.jobs, key = { "job_${it.id}" }) { job ->
                                    WorkJobCard(job = job, tokens = tokens)
                                }
                            }
                        }

                        if (showErrors) {
                            item(key = "errors_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SectionHeaderRow(
                                        title = "Son 24 Saat Senkronizasyon Hataları (${uiState.errors24h.size})",
                                        subtitle = "Son 24 saatteki başarısız senkronizasyonlar",
                                        tokens = tokens,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (uiState.errors24h.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(onClick = onClearErrors)
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                                .testTag("debug_log_clear_errors_btn"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_trash),
                                                    contentDescription = "Hataları temizle",
                                                    tint = Color(tokens.red),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Temizle",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(tokens.red)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (uiState.errors24h.isEmpty()) {
                                item(key = "errors_empty") {
                                    EmptyStateCard(
                                        tokens = tokens,
                                        iconRes = R.drawable.ic_check,
                                        title = "Son 24 saatte hata yok",
                                        description = "Tüm arka plan ve canlı senkronizasyon denemeleri temiz görünüyor."
                                    )
                                }
                            } else {
                                items(
                                    items = uiState.errors24h,
                                    key = { "err_${it.timestampMs}_${it.sourceName}_${it.reason.hashCode()}" }
                                ) { err ->
                                    SyncErrorCard(err = err, tokens = tokens)
                                }
                            }
                        }

                        item(key = "rapor_preview") {
                            Surface(
                                color = cardColor,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, lineColor),
                                tonalElevation = 2.dp
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clickable { showMarkdownPreview = !showMarkdownPreview }
                                            .testTag("debug_log_toggle_preview_btn"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "RAPOR.md Veri Çıktısı (Markdown)",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textColor
                                            )
                                            Text(
                                                text = if (showMarkdownPreview) "Önizlemeyi gizlemek için dokun" else "RAPOR.md bölümünü önizlemek için dokun",
                                                fontSize = 12.sp,
                                                color = mutedColor
                                            )
                                        }
                                        Icon(
                                            painter = painterResource(
                                                if (showMarkdownPreview) R.drawable.ic_jup else R.drawable.ic_expand_more
                                            ),
                                            contentDescription = "Markdown önizlemeyi aç/kapat",
                                            tint = accentTextColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    AnimatedVisibility(visible = showMarkdownPreview) {
                                        Column(modifier = Modifier.padding(top = 10.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 260.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(tokens.bg))
                                                    .border(1.dp, lineColor, RoundedCornerShape(12.dp))
                                                    .verticalScroll(rememberScrollState())
                                                    .padding(12.dp)
                                            ) {
                                                Text(
                                                    text = uiState.raporMarkdown,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 11.sp,
                                                    lineHeight = 16.sp,
                                                    color = textColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveSummaryHeroCard(
    tokens: ThemeTokens,
    state: DebugLogUiState.Ready
) {
    val running = state.jobs.count { it.state == WorkLiveState.RUNNING }
    val queued = state.jobs.count { it.state == WorkLiveState.ENQUEUED || it.state == WorkLiveState.BLOCKED }
    val failed = state.jobs.count { it.state == WorkLiveState.FAILED }
    val errCount = state.errors24h.size

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        color = Color(tokens.card),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color(tokens.line)),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .alpha(if (running > 0) pulseAlpha else 1f)
                            .clip(CircleShape)
                            .background(
                                if (running > 0) Color(tokens.green) else Color(tokens.accent)
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (running > 0) "$running iş şu anda çalışıyor" else "Canlı akış dinleniyor",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(tokens.text)
                    )
                }
                Text(
                    text = AppDiagnostics.formatTime(state.lastUpdatedMs).substringAfter(" "),
                    fontSize = 12.sp,
                    color = Color(tokens.muted)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStatTile(
                    label = "Çalışan",
                    value = running.toString(),
                    tint = Color(tokens.green),
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatTile(
                    label = "Sırada",
                    value = queued.toString(),
                    tint = Color(tokens.blue),
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatTile(
                    label = "Hatalı İş",
                    value = failed.toString(),
                    tint = if (failed > 0) Color(tokens.red) else Color(tokens.muted),
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatTile(
                    label = "24s Hata",
                    value = errCount.toString(),
                    tint = if (errCount > 0) Color(tokens.amber) else Color(tokens.green),
                    tokens = tokens,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    label: String,
    value: String,
    tint: Color,
    tokens: ThemeTokens,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(tokens.raised))
            .border(1.dp, Color(tokens.line), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = tint
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color(tokens.muted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    subtitle: String,
    tokens: ThemeTokens,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(top = 4.dp)) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color(tokens.text)
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = Color(tokens.muted)
        )
    }
}

@Composable
private fun WorkJobCard(
    job: WorkJobSnapshot,
    tokens: ThemeTokens
) {
    val stateFg: Color
    val stateBg: Color
    when (job.state) {
        WorkLiveState.RUNNING -> {
            stateFg = Color(tokens.green)
            stateBg = Color(tokens.greenFill)
        }
        WorkLiveState.FAILED -> {
            stateFg = Color(tokens.red)
            stateBg = Color(tokens.red).copy(alpha = 0.14f)
        }
        WorkLiveState.ENQUEUED -> {
            stateFg = Color(tokens.blue)
            stateBg = Color(tokens.blue).copy(alpha = 0.14f)
        }
        WorkLiveState.BLOCKED -> {
            stateFg = Color(tokens.amber)
            stateBg = Color(tokens.amberFill)
        }
        WorkLiveState.SUCCEEDED -> {
            stateFg = Color(tokens.accentText)
            stateBg = Color(tokens.accentSoft)
        }
        WorkLiveState.CANCELLED -> {
            stateFg = Color(tokens.muted)
            stateBg = Color(tokens.raised)
        }
    }

    Surface(
        color = Color(tokens.card2),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(tokens.line))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(tokens.text),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${job.moduleName} · ${job.workerClass}",
                        fontSize = 12.sp,
                        color = Color(tokens.muted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(stateBg)
                        .border(1.dp, stateFg.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = job.state.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = stateFg
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val nextStr = DebugLogMapper.formatNextSchedule(job.nextScheduleAtMs)
            val intervalStr = DebugLogMapper.formatInterval(job.isPeriodic, job.intervalMinutes)
            Text(
                text = "$intervalStr · Deneme: ${job.runAttemptCount} · Sonraki: $nextStr · #${job.id.take(8)}",
                fontSize = 12.sp,
                color = Color(tokens.muted)
            )

            if (!job.stopReasonLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Durma nedeni: ${job.stopReasonLabel}",
                    fontSize = 12.sp,
                    color = Color(tokens.amber)
                )
            }
        }
    }
}

@Composable
private fun SyncErrorCard(
    err: DiagnosticErrorEntry,
    tokens: ThemeTokens
) {
    Surface(
        color = Color(tokens.card2),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(tokens.red).copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${err.group} · ${err.sourceName}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(tokens.text),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = AppDiagnostics.formatTime(err.timestampMs),
                    fontSize = 11.sp,
                    color = Color(tokens.muted)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = err.reason,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = Color(tokens.red)
            )
        }
    }
}

@Composable
private fun EmptyStateCard(
    tokens: ThemeTokens,
    iconRes: Int,
    title: String,
    description: String
) {
    Surface(
        color = Color(tokens.card),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(tokens.line))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(tokens.raised)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = Color(tokens.accentText),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(tokens.text)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = Color(tokens.muted)
                )
            }
        }
    }
}
