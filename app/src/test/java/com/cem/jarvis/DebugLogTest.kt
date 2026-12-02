package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugLogTest {

    @Test
    fun snapshotErrorsWithin24Hours_filtersOldEntriesAndSortsNewestFirst() {
        val nowMs = 1_764_500_000_000L
        val buffer = DiagnosticsBuffer(maxErrors = 20)
        // 30 saat önce -> dışarıda kalmalı
        buffer.recordError("Haberler", "TRT", 500, "Eski hata", nowMs - 30L * 3_600_000L)
        // 5 saat önce -> dahil edilmeli
        buffer.recordError("Futbol", "TFF", 503, "TFF zaman aşımı", nowMs - 5L * 3_600_000L)
        // 30 dakika önce -> en üstte olmalı
        buffer.recordError("Piyasa", "Yahoo BIST", null, "Bağlantı koptu", nowMs - 30L * 60_000L)

        val recent = buffer.snapshotErrorsWithin(AppDiagnostics.TWENTY_FOUR_HOURS_MS, nowMs)
        assertEquals(2, recent.size)
        assertEquals("Yahoo BIST", recent[0].sourceName)
        assertEquals("TFF", recent[1].sourceName)
    }

    @Test
    fun classifyWorker_mapsAllAriesWorkersToTurkishLabels() {
        assertEquals(
            "Haber & KPSS Senkronizasyonu",
            DebugLogMapper.classifyWorker(setOf("com.cem.jarvis.NewsSyncWorker")).first
        )
        assertEquals(
            "Futbol Maç Takibi",
            DebugLogMapper.classifyWorker(setOf("com.cem.jarvis.FootballMatchWorker")).first
        )
        assertEquals(
            "Kariyer İlan Taraması",
            DebugLogMapper.classifyWorker(setOf("com.cem.jarvis.CareerDailyWorker", "aries_career_periodic_6h")).first
        )
        assertEquals(
            "Piyasa Fiyat Alarmları",
            DebugLogMapper.classifyWorker(setOf("com.cem.jarvis.FinanceAlertWorker")).first
        )
        assertEquals(
            "Hatırlatıcı Yedek Görevi",
            DebugLogMapper.classifyWorker(setOf("com.cem.jarvis.ReminderFallbackWorker")).first
        )
    }

    @Test
    fun buildRaporMdMarkdown_formatsLiveJobs24hErrorsAndMasksSecrets() {
        val nowMs = 1_764_500_000_000L
        val jobs = listOf(
            WorkJobSnapshot(
                id = "abcdef12-3456-7890-abcd-ef1234567890",
                title = "Haber & KPSS Senkronizasyonu",
                moduleName = "Haberler",
                workerClass = "NewsSyncWorker",
                tags = listOf("aries_news_sync_6h"),
                state = WorkLiveState.RUNNING,
                runAttemptCount = 1,
                nextScheduleAtMs = nowMs + 6L * 3_600_000L,
                isPeriodic = true,
                intervalMinutes = 360L,
                stopReasonLabel = null
            ),
            WorkJobSnapshot(
                id = "11112222-3333-4444-5555-666677778888",
                title = "Kariyer İlan Taraması",
                moduleName = "İş ve Kariyer",
                workerClass = "CareerDailyWorker",
                tags = emptyList(),
                state = WorkLiveState.ENQUEUED,
                runAttemptCount = 0,
                nextScheduleAtMs = null,
                isPeriodic = true,
                intervalMinutes = 360L,
                stopReasonLabel = null
            )
        )
        val errors = listOf(
            DiagnosticErrorEntry(
                timestampMs = nowMs - 600_000L,
                group = "Piyasa",
                sourceName = "Finnhub",
                reason = "HTTP 401 token=secret12345"
            )
        )

        val md = DebugLogMapper.buildRaporMdMarkdown(jobs, errors, generatedAtMs = nowMs, appVersion = "1.23")
        assertTrue(md.contains("## WorkManager & Son 24 Saat Senkronizasyon Günlüğü (Debug)"))
        assertTrue(md.contains("Haberler · Haber & KPSS Senkronizasyonu"))
        assertTrue(md.contains("Çalışıyor"))
        assertTrue(md.contains("Her 6 saatte"))
        assertTrue(md.contains("Son 24 Saatlik Senkronizasyon Hataları (1)"))
        assertTrue(md.contains("Finnhub"))
        assertFalse(md.contains("secret12345"))
        assertTrue(md.contains("[GIZLI]"))

        val emptyMd = DebugLogMapper.buildRaporMdMarkdown(emptyList(), emptyList(), generatedAtMs = nowMs, appVersion = "1.23")
        assertTrue(emptyMd.contains("Son 24 saatte senkronizasyon hatası kaydedilmedi."))
    }

    @Test
    fun sortSnapshots_prioritizesRunningAndFailedBeforeEnqueuedAndCancelled() {
        val enqueued = WorkJobSnapshot("2", "B", "Piyasa", "W", emptyList(), WorkLiveState.ENQUEUED, 0, null, false, null, null)
        val running = WorkJobSnapshot("1", "A", "Haberler", "W", emptyList(), WorkLiveState.RUNNING, 0, null, false, null, null)
        val failed = WorkJobSnapshot("3", "C", "Futbol", "W", emptyList(), WorkLiveState.FAILED, 1, null, false, null, null)
        val cancelled = WorkJobSnapshot("4", "D", "Sistem", "W", emptyList(), WorkLiveState.CANCELLED, 0, null, false, null, null)

        val sorted = DebugLogMapper.sortSnapshots(listOf(cancelled, enqueued, failed, running))
        assertEquals(listOf("1", "3", "2", "4"), sorted.map { it.id })
    }
}
