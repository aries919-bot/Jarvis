package com.cem.jarvis

import android.content.SharedPreferences
import com.cem.jarvis.media.Ap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSystemTest {

    @Test
    fun allThemeModesAndSystemResolutionProduceExpectedPalettes() {
        val ultra = ThemeManager.buildTokens(AriesThemeMode.ULTRA_PURPLE, AriesAccent.PURPLE)
        assertEquals("#0A0714", ultra.bgHex)
        assertEquals("#8B5CF6", ultra.accentHex)
        assertEquals("#C4B5FD", ultra.accentTextHex)
        assertFalse(ultra.isLight)

        val dark = ThemeManager.buildTokens(AriesThemeMode.DARK, AriesAccent.PURPLE)
        assertEquals("#0B0D12", dark.bgHex)
        assertEquals("#12151C", "#" + dark.cardHex.takeLast(6))
        assertFalse(dark.isLight)

        val blueNight = ThemeManager.buildTokens(AriesThemeMode.BLUE_NIGHT, AriesAccent.BLUE)
        assertEquals("#0C1420", blueNight.bgHex)
        assertEquals("#06B6D4", blueNight.blueHex)
        assertFalse(blueNight.isLight)

        val light = ThemeManager.buildTokens(AriesThemeMode.LIGHT, AriesAccent.PURPLE)
        assertEquals("#F8FAFC", light.bgHex)
        assertEquals("#EEF2F7", light.cardHex)
        assertEquals("#FFFFFF", light.card2Hex)
        assertEquals("#E3E8F0", light.raisedHex)
        assertEquals("#D1D8E6", light.lineHex)
        assertTrue(light.isLight)

        val sysLight = ThemeManager.buildTokens(
            requestedMode = AriesThemeMode.SYSTEM,
            accent = AriesAccent.EMERALD,
            systemDark = false,
            lastDarkMode = AriesThemeMode.BLUE_NIGHT
        )
        assertTrue(sysLight.isLight)
        assertEquals(AriesThemeMode.LIGHT, sysLight.resolvedMode)

        val sysDark = ThemeManager.buildTokens(
            requestedMode = AriesThemeMode.SYSTEM,
            accent = AriesAccent.EMERALD,
            systemDark = true,
            lastDarkMode = AriesThemeMode.BLUE_NIGHT
        )
        assertFalse(sysDark.isLight)
        assertEquals(AriesThemeMode.BLUE_NIGHT, sysDark.resolvedMode)
    }

    @Test
    fun lightThemeUsesDarkTextVariantsForEmeraldAndAmberWithHighContrast() {
        val emeraldLight = ThemeManager.buildTokens(AriesThemeMode.LIGHT, AriesAccent.EMERALD)
        assertEquals("#34D399", emeraldLight.accentHex)
        assertEquals("#065F46", emeraldLight.accentTextHex)
        assertNotEquals(emeraldLight.accentHex, emeraldLight.accentTextHex)

        val amberLight = ThemeManager.buildTokens(AriesThemeMode.LIGHT, AriesAccent.AMBER)
        assertEquals("#F5B455", amberLight.accentHex)
        assertEquals("#92400E", amberLight.accentTextHex)
        assertNotEquals(amberLight.accentHex, amberLight.accentTextHex)
    }

    @Test
    fun allThemeAndAccentCombinationsMeetWcagContrastMinimum() {
        val modes = listOf(
            AriesThemeMode.ULTRA_PURPLE,
            AriesThemeMode.DARK,
            AriesThemeMode.BLUE_NIGHT,
            AriesThemeMode.LIGHT
        )
        for (mode in modes) {
            for (accent in AriesAccent.entries) {
                val t = ThemeManager.buildTokens(mode, accent)
                assertTrue(
                    "text on bg contrast for $mode/$accent",
                    ThemeContrast.contrastRatio(t.textHex, t.bgHex) >= 4.5
                )
                assertTrue(
                    "text on raised contrast for $mode/$accent",
                    ThemeContrast.contrastRatio(t.textHex, t.raisedHex) >= 4.5
                )
                assertTrue(
                    "muted on card2 contrast for $mode/$accent",
                    ThemeContrast.contrastRatio(t.mutedHex, t.card2Hex) >= 4.5
                )
                assertTrue(
                    "muted on raised contrast for $mode/$accent",
                    ThemeContrast.contrastRatio(t.mutedHex, t.raisedHex) >= 4.5
                )
                assertTrue(
                    "accentText on bg contrast for $mode/$accent",
                    ThemeContrast.contrastRatio(t.accentTextHex, t.bgHex) >= 4.5
                )
                assertTrue(
                    "accentText on raised contrast for $mode/$accent",
                    ThemeContrast.contrastRatio(t.accentTextHex, t.raisedHex) >= 4.5
                )
                assertTrue(
                    "onAccent on accent contrast for $mode/$accent",
                    ThemeContrast.contrastRatio(t.onAccentHex, t.accentHex) >= 4.5
                )
            }
        }
    }

    @Test
    fun themeAndAccentChangesPropagateImmediatelyToViewsAndMediaPlayerTokens() {
        var listenerCalls = 0
        val listener: () -> Unit = { listenerCalls++ }
        ThemeManager.addListener(listener)
        try {
            ThemeManager.updateDirectForTest(AriesThemeMode.BLUE_NIGHT, AriesAccent.EMERALD)
            val blueTokens = ThemeManager.tokensFlow.value
            Ap.sync(blueTokens)

            assertEquals(1, listenerCalls)
            assertEquals("#0C1420", blueTokens.bgHex)
            assertEquals("#34D399", blueTokens.accentHex)
            assertEquals("#0C1420", Ap.tokens.bgHex)
            assertEquals("#34D399", Ap.tokens.accentHex)
            assertFalse(Ap.IsLight)

            ThemeManager.updateDirectForTest(AriesThemeMode.LIGHT, AriesAccent.AMBER)
            val lightTokens = ThemeManager.tokensFlow.value
            Ap.sync(lightTokens)

            assertEquals(2, listenerCalls)
            assertEquals("#F8FAFC", Ap.tokens.bgHex)
            assertEquals("#F5B455", Ap.tokens.accentHex)
            assertEquals("#92400E", Ap.tokens.accentTextHex)
            assertTrue(Ap.IsLight)
        } finally {
            ThemeManager.removeListener(listener)
            ThemeManager.updateDirectForTest(AriesThemeMode.ULTRA_PURPLE, AriesAccent.PURPLE)
            Ap.sync(ThemeManager.current)
        }
    }

    @Test
    fun legacyPreferencesMigrateWithoutLosingExistingSelection() {
        val prefs = InMemoryPrefs(
            mutableMapOf(
                "tema" to "koyu",
                "vurgu" to "zümrüt",
                "yazi_boyutu" to "büyük"
            )
        )
        ThemeManager.migrateLegacyPreferences(prefs)
        assertEquals(AriesThemeMode.DARK.id, prefs.getString(ThemeManager.KEY_THEME_MODE, null))
        assertEquals(AriesAccent.EMERALD.id, prefs.getString(ThemeManager.KEY_ACCENT, null))
        assertEquals(AriesFontScale.LARGE.id, prefs.getString(ThemeManager.KEY_FONT_SCALE, null))

        val lightPrefs = InMemoryPrefs(mutableMapOf("koyu_tema" to false))
        ThemeManager.migrateLegacyPreferences(lightPrefs)
        assertEquals(AriesThemeMode.LIGHT.id, lightPrefs.getString(ThemeManager.KEY_THEME_MODE, null))
    }

    @Test
    fun careerTabMapperPreservesSavedLegacyIndicesAcrossFiveTabs() {
        assertEquals(CareerTabTarget(CareerTabMapper.TAB_LISTINGS, 0), CareerTabMapper.mapLegacyTab(0))
        assertEquals(CareerTabTarget(CareerTabMapper.TAB_CV, 0), CareerTabMapper.mapLegacyTab(1))
        assertEquals(CareerTabTarget(CareerTabMapper.TAB_TRACKING, 0), CareerTabMapper.mapLegacyTab(2))
        assertEquals(CareerTabTarget(CareerTabMapper.TAB_APPLICATIONS, CareerTabMapper.SEGMENT_ACTIVE), CareerTabMapper.mapLegacyTab(3))
        assertEquals(CareerTabTarget(CareerTabMapper.TAB_APPLICATIONS, CareerTabMapper.SEGMENT_FINISHED), CareerTabMapper.mapLegacyTab(4))
        assertEquals(CareerTabTarget(CareerTabMapper.TAB_LISTINGS, 0), CareerTabMapper.mapLegacyTab(5))
    }

    @Test
    fun hapticPolicyRespectsBothSystemHapticAndReducedMotion() {
        assertTrue(ThemeManager.shouldPerformHaptic(hapticSettingEnabled = true, animatorScale = 1f))
        assertFalse(ThemeManager.shouldPerformHaptic(hapticSettingEnabled = false, animatorScale = 1f))
        assertFalse(ThemeManager.shouldPerformHaptic(hapticSettingEnabled = true, animatorScale = 0f))
        assertFalse(ThemeManager.shouldPerformHaptic(hapticSettingEnabled = false, animatorScale = 0f))
    }

    @Test
    fun cvMetricsComputesCompletionAndExtractsPlaceholders() {
        val empty = CareerCvMetrics.analyze("   ")
        assertEquals(0, empty.wordCount)
        assertEquals(0, empty.completionPercent)
        assertTrue(empty.missingPlaceholders.isEmpty())

        val partial = CareerCvMetrics.analyze("Elektrik teknisyeniyim. Okul: [OKUL EKLE] Telefon: [EKLE]")
        assertEquals(2, partial.missingPlaceholders.size)
        assertEquals("[OKUL EKLE]", partial.missingPlaceholders[0])
        assertEquals("[EKLE]", partial.missingPlaceholders[1])
        assertTrue(partial.completionPercent in 10..94)

        val completeText = List(40) { "deneyim" }.joinToString(" ")
        val complete = CareerCvMetrics.analyze(completeText)
        assertEquals(40, complete.wordCount)
        assertTrue(complete.missingPlaceholders.isEmpty())
        assertEquals(100, complete.completionPercent)
    }

    private class InMemoryPrefs(
        private val map: MutableMap<String, Any?> = mutableMapOf()
    ) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = map
        override fun getString(key: String?, defValue: String?): String? = map[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (map[key] as? MutableSet<String> ?: defValues)
        override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var cleared = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { cleared = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (cleared) map.clear()
                for ((k, v) in pending) {
                    if (v == null) map.remove(k) else map[k] = v
                }
            }
        }
    }
}
