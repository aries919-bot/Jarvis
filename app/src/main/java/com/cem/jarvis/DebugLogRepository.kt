package com.cem.jarvis

import android.content.Context
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class WorkLiveState(val label: String, val sortOrder: Int) {
    RUNNING("Çalışıyor", 0),
    FAILED("Başarısız", 1),
    ENQUEUED("Sırada", 2),
    BLOCKED("Beklemede", 3),
    SUCCEEDED("Tamamlandı", 4),
    CANCELLED("İptal", 5)
}

data class WorkJobSnapshot(
    val id: String,
    val title: String,
    val moduleName: String,
    val workerClass: String,
    val tags: List<String>,
    val state: WorkLiveState,
    val runAttemptCount: Int,
    val nextScheduleAtMs: Long?,
    val isPeriodic: Boolean,
    val intervalMinutes: Long?,
    val stopReasonLabel: String?
)

object DebugLogMapper {
    private val trLocale = Locale("tr", "TR")
    private val istanbulTz: TimeZone = TimeZone.getTimeZone("Europe/Istanbul")

    fun mapState(state: WorkInfo.State): WorkLiveState = when (state) {
        WorkInfo.State.RUNNING -> WorkLiveState.RUNNING
        WorkInfo.State.FAILED -> WorkLiveState.FAILED
        WorkInfo.State.ENQUEUED -> WorkLiveState.ENQUEUED
        WorkInfo.State.BLOCKED -> WorkLiveState.BLOCKED
        WorkInfo.State.SUCCEEDED -> WorkLiveState.SUCCEEDED
        WorkInfo.State.CANCELLED -> WorkLiveState.CANCELLED
    }

    fun classifyWorker(tags: Set<String>): Triple<String, String, String> {
        val joined = tags.joinToString(" ")
        val workerClass = tags
            .firstOrNull { it.startsWith("com.cem.jarvis.") }
            ?.substringAfterLast('.')
            ?: tags.firstOrNull { it.contains('.') }?.substringAfterLast('.')
            ?: tags.firstOrNull().orEmpty().ifBlank { "Worker" }

        return when {
            joined.contains("NewsSyncWorker") || joined.contains("aries_news_sync") ->
                Triple("Haber & KPSS Senkronizasyonu", "Haberler", workerClass)
            joined.contains("FootballMatchWorker") || joined.contains("aries_football_match") ->
                Triple("Futbol Maç Takibi", "Spor", workerClass)
            joined.contains("CareerDailyWorker") ||
                joined.contains("aries_career_periodic") ||
                joined.contains("aries_career_manual") ->
                Triple("Kariyer İlan Taraması", "İş ve Kariyer", workerClass)
            joined.contains("CareerProcessReminderWorker") ->
                Triple("Kariyer Süreç Hatırlatıcısı", "İş ve Kariyer", workerClass)
            joined.contains("CareerApplicationFollowUpWorker") ->
                Triple("Başvuru Takip Hatırlatıcısı", "İş ve Kariyer", workerClass)
            joined.contains("FinanceAlertWorker") || joined.contains("aries_finance_alerts") ->
                Triple("Piyasa Fiyat Alarmları", "Piyasa", workerClass)
            joined.contains("ReminderFallbackWorker") ->
                Triple("Hatırlatıcı Yedek Görevi", "Hatırlatıcılar", workerClass)
            else ->
                Triple(workerClass, "Sistem", workerClass)
        }
    }

    fun formatStopReason(stopReason: Int): String? {
        if (stopReason == WorkInfo.STOP_REASON_NOT_STOPPED || stopReason < 0) return null
        return when (stopReason) {
            1 -> "Uygulama tarafından iptal/güncelleme"
            2 -> "Sistem tarafından duraklatıldı"
            3 -> "Zaman aşımı (timeout)"
            4 -> "Cihaz durumu kısıtı"
            5 -> "Pil seviyesi düşük kısıtı"
            6 -> "Şarj kısıtı"
            7 -> "Ağ bağlantısı kısıtı"
            8 -> "Boşta kalma kısıtı"
            9 -> "Depolama alanı düşük kısıtı"
            10 -> "Uygulama bekleme (App Standby)"
            11 -> "Kullanıcı/sistem durdurdu"
            else -> "Durdurulma kodu: $stopReason"
        }
    }

    fun fromWorkInfo(info: WorkInfo): WorkJobSnapshot {
        val (title, moduleName, workerClass) = classifyWorker(info.tags)
        val periodicity = info.periodicityInfo
        val isPeriodic = periodicity != null
        val intervalMinutes = periodicity?.repeatIntervalMillis?.let { ms ->
            (ms / 60_000L).takeIf { it > 0L }
        }
        val nextMs = info.nextScheduleTimeMillis.takeIf { it in 1L until Long.MAX_VALUE }
        val cleanTags = info.tags
            .filterNot { it.startsWith("com.cem.jarvis.") }
            .sorted()
        return WorkJobSnapshot(
            id = info.id.toString(),
            title = title,
            moduleName = moduleName,
            workerClass = workerClass,
            tags = cleanTags,
            state = mapState(info.state),
            runAttemptCount = info.runAttemptCount,
            nextScheduleAtMs = nextMs,
            isPeriodic = isPeriodic,
            intervalMinutes = intervalMinutes,
            stopReasonLabel = formatStopReason(info.stopReason)
        )
    }

    fun sortSnapshots(items: List<WorkJobSnapshot>): List<WorkJobSnapshot> =
        items.sortedWith(
            compareBy<WorkJobSnapshot> { it.state.sortOrder }
                .thenBy { it.moduleName }
                .thenBy { it.title }
                .thenBy { it.id }
        )

    fun formatNextSchedule(nextAtMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (nextAtMs == null || nextAtMs <= 0L || nextAtMs == Long.MAX_VALUE) return "--"
        val nowCal = Calendar.getInstance(istanbulTz, trLocale).apply { timeInMillis = nowMs }
        val targetCal = Calendar.getInstance(istanbulTz, trLocale).apply { timeInMillis = nextAtMs }
        val sameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
        val pattern = if (sameDay) "HH:mm" else "dd.MM HH:mm"
        return SimpleDateFormat(pattern, trLocale).apply { timeZone = istanbulTz }
            .format(Date(nextAtMs))
    }

    fun formatInterval(isPeriodic: Boolean, intervalMinutes: Long?): String {
        if (!isPeriodic) return "Tek seferlik"
        val mins = intervalMinutes ?: return "Periyodik"
        return if (mins >= 60L && mins % 60L == 0L) {
            "Her ${mins / 60L} saatte"
        } else {
            "Her $mins dk"
        }
    }

    private fun escapeMdCell(raw: String): String =
        raw.replace("|", "\\|").replace("\n", " ").replace("\r", " ").trim()

    fun buildRaporMdMarkdown(
        jobs: List<WorkJobSnapshot>,
        errors24h: List<DiagnosticErrorEntry>,
        generatedAtMs: Long = System.currentTimeMillis(),
        appVersion: String = BuildConfig.VERSION_NAME
    ): String {
        val stamp = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", trLocale)
            .apply { timeZone = istanbulTz }
            .format(Date(generatedAtMs))
        val runningCount = jobs.count { it.state == WorkLiveState.RUNNING }
        val queuedCount = jobs.count { it.state == WorkLiveState.ENQUEUED || it.state == WorkLiveState.BLOCKED }
        val failedCount = jobs.count { it.state == WorkLiveState.FAILED }

        return buildString {
            appendLine("## WorkManager & Son 24 Saat Senkronizasyon Günlüğü (Debug)")
            appendLine()
            appendLine("- **Oluşturulma:** $stamp (Europe/Istanbul)")
            appendLine("- **Derleme:** Debug · Sürüm `$appVersion`")
            appendLine("- **Canlı Özet:** ${jobs.size} WorkManager işi · $runningCount çalışıyor · $queuedCount sırada/beklemede · $failedCount başarısız · **${errors24h.size} hata (son 24 saat)**")
            appendLine()
            appendLine("### WorkManager İş Durumları")
            if (jobs.isEmpty()) {
                appendLine("- Kayıtlı WorkManager işi bulunamadı.")
            } else {
                appendLine("| İş / Modül | Durum | Sıklık | Deneme | Sonraki Çalışma | Kısa ID |")
                appendLine("| :--- | :--- | :--- | :---: | :---: | :--- |")
                jobs.forEach { job ->
                    val nextStr = formatNextSchedule(job.nextScheduleAtMs, generatedAtMs)
                    val intervalStr = formatInterval(job.isPeriodic, job.intervalMinutes)
                    val stopNote = job.stopReasonLabel?.let { " (${escapeMdCell(it)})" }.orEmpty()
                    appendLine(
                        "| ${escapeMdCell("${job.moduleName} · ${job.title}")} | ${job.state.label}$stopNote | $intervalStr | ${job.runAttemptCount} | $nextStr | `${job.id.take(8)}` |"
                    )
                }
            }
            appendLine()
            appendLine("### Son 24 Saatlik Senkronizasyon Hataları (${errors24h.size})")
            if (errors24h.isEmpty()) {
                appendLine("- Son 24 saatte senkronizasyon hatası kaydedilmedi.")
            } else {
                appendLine("| Zaman | Modül | Kaynak | Hata Özeti |")
                appendLine("| :--- | :--- | :--- | :--- |")
                errors24h.forEach { err ->
                    val errTime = SimpleDateFormat("dd.MM.yyyy HH:mm", trLocale)
                        .apply { timeZone = istanbulTz }
                        .format(Date(err.timestampMs))
                    val safeReason = DiagnosticsSanitizer.maskReason(err.reason, 180)
                    appendLine(
                        "| $errTime | ${escapeMdCell(err.group)} | ${escapeMdCell(err.sourceName)} | ${escapeMdCell(safeReason)} |"
                    )
                }
            }
        }.trim()
    }
}

object DebugLogRepository {
    private fun allStatesQuery(): WorkQuery = WorkQuery.fromStates(
        listOf(
            WorkInfo.State.RUNNING,
            WorkInfo.State.ENQUEUED,
            WorkInfo.State.BLOCKED,
            WorkInfo.State.SUCCEEDED,
            WorkInfo.State.FAILED,
            WorkInfo.State.CANCELLED
        )
    )

    fun observeWorkJobs(context: Context): Flow<List<WorkJobSnapshot>> {
        val app = context.applicationContext
        return WorkManager.getInstance(app)
            .getWorkInfosFlow(allStatesQuery())
            .map { infos ->
                DebugLogMapper.sortSnapshots(infos.map { DebugLogMapper.fromWorkInfo(it) })
            }
    }

    fun observeLast24hErrors(context: Context): Flow<List<DiagnosticErrorEntry>> {
        val app = context.applicationContext
        val heartbeatFlow = flow {
            emit(0L)
            while (true) {
                delay(30_000L)
                emit(System.currentTimeMillis())
            }
        }
        return combine(AppDiagnostics.updateTick, heartbeatFlow) { _, _ ->
            AppDiagnostics.errorsLast24Hours(app)
        }
    }

    suspend fun fetchSnapshotNow(context: Context): List<WorkJobSnapshot> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val infos = runCatching {
            WorkManager.getInstance(app).getWorkInfos(allStatesQuery()).get()
        }.getOrDefault(emptyList())
        DebugLogMapper.sortSnapshots(infos.map { DebugLogMapper.fromWorkInfo(it) })
    }
}
