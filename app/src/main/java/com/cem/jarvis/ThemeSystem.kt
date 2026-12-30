package com.cem.jarvis

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.Window
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.pow

enum class AriesThemeMode(val id: String, val label: String) {
    ULTRA_PURPLE("ultra_purple", "Ultra Purple"),
    DARK("dark", "Koyu"),
    BLUE_NIGHT("blue_night", "Mavi Gece"),
    LIGHT("light", "Açık"),
    SYSTEM("system", "Sistem");

    companion object {
        fun fromId(raw: String?): AriesThemeMode {
            val normalized = raw?.trim()?.lowercase()?.replace(' ', '_').orEmpty()
            return when (normalized) {
                "ultra_purple", "ultrapurple", "mor" -> ULTRA_PURPLE
                "dark", "koyu" -> DARK
                "blue_night", "bluenight", "mavi_gece", "mavi" -> BLUE_NIGHT
                "light", "acik", "açık" -> LIGHT
                "system", "sistem", "auto" -> SYSTEM
                else -> ULTRA_PURPLE
            }
        }
    }
}

enum class AriesAccent(
    val id: String,
    val label: String,
    val fillHex: String,
    val darkTextHex: String,
    val lightTextHex: String,
    val onAccentHex: String
) {
    PURPLE("purple", "Mor", "#8B5CF6", "#C4B5FD", "#6D28D9", "#0A0714"),
    BLUE("blue", "Mavi", "#60A5FA", "#60A5FA", "#1D4ED8", "#0A0714"),
    EMERALD("emerald", "Zümrüt", "#34D399", "#34D399", "#065F46", "#0A0714"),
    AMBER("amber", "Altın Amber", "#F5B455", "#F5B455", "#92400E", "#0A0714");

    companion object {
        fun fromId(raw: String?): AriesAccent {
            val normalized = raw?.trim()?.lowercase()?.replace(' ', '_').orEmpty()
            return when (normalized) {
                "purple", "mor", "lavanta", "#8b5cf6", "#c4b5fd" -> PURPLE
                "blue", "mavi", "#60a5fa", "#06b6d4", "#7db2ff" -> BLUE
                "emerald", "zumrut", "zümrüt", "yesil", "yeşil", "#34d399" -> EMERALD
                "amber", "altin_amber", "altın_amber", "altin", "altın", "#f5b455" -> AMBER
                else -> PURPLE
            }
        }
    }
}

enum class AriesFontScale(val id: String, val label: String, val scale: Float) {
    NORMAL("normal", "Normal", 1.0f),
    LARGE("large", "Büyük", 1.15f),
    XLARGE("xlarge", "Çok Büyük", 1.30f);

    companion object {
        fun fromId(raw: String?): AriesFontScale {
            val normalized = raw?.trim()?.lowercase()?.replace(' ', '_').orEmpty()
            return when (normalized) {
                "large", "buyuk", "büyük" -> LARGE
                "xlarge", "cok_buyuk", "çok_büyük", "xl" -> XLARGE
                else -> NORMAL
            }
        }
    }
}

data class ThemeTokens(
    val requestedMode: AriesThemeMode,
    val resolvedMode: AriesThemeMode,
    val accentChoice: AriesAccent,
    val fontScale: AriesFontScale,
    val followSystem: Boolean,
    val isLight: Boolean,
    val bgHex: String,
    val cardHex: String,
    val card2Hex: String,
    val raisedHex: String,
    val lineHex: String,
    val mediaBgHex: String,
    val textHex: String,
    val mutedHex: String,
    val accentHex: String,
    val accentTextHex: String,
    val onAccentHex: String,
    val accentSoftHex: String,
    val accentSelHex: String,
    val blueHex: String,
    val greenHex: String,
    val greenFillHex: String,
    val amberHex: String,
    val amberFillHex: String,
    val redHex: String,
    val bubbleMeHex: String,
    val glowPrimaryHex: String,
    val glowSecondaryHex: String,
    val glassSurfaceHex: String,
    val scrimHex: String,
    val glowStrength: Float
) {
    val bg: Int get() = Color.parseColor(bgHex)
    val card: Int get() = Color.parseColor(cardHex)
    val card2: Int get() = Color.parseColor(card2Hex)
    val raised: Int get() = Color.parseColor(raisedHex)
    val line: Int get() = Color.parseColor(lineHex)
    val mediaBg: Int get() = Color.parseColor(mediaBgHex)
    val text: Int get() = Color.parseColor(textHex)
    val muted: Int get() = Color.parseColor(mutedHex)
    val accent: Int get() = Color.parseColor(accentHex)
    val accentText: Int get() = Color.parseColor(accentTextHex)
    val onAccent: Int get() = Color.parseColor(onAccentHex)
    val accentSoft: Int get() = Color.parseColor(accentSoftHex)
    val accentSel: Int get() = Color.parseColor(accentSelHex)
    val blue: Int get() = Color.parseColor(blueHex)
    val green: Int get() = Color.parseColor(greenHex)
    val greenFill: Int get() = Color.parseColor(greenFillHex)
    val amber: Int get() = Color.parseColor(amberHex)
    val amberFill: Int get() = Color.parseColor(amberFillHex)
    val red: Int get() = Color.parseColor(redHex)
    val bubbleMe: Int get() = Color.parseColor(bubbleMeHex)
    val glowPrimary: Int get() = Color.parseColor(glowPrimaryHex)
    val glowSecondary: Int get() = Color.parseColor(glowSecondaryHex)
    val glassSurface: Int get() = Color.parseColor(glassSurfaceHex)
    val scrim: Int get() = Color.parseColor(scrimHex)

    fun scaledSp(baseSp: Float): Float = (baseSp * fontScale.scale).coerceAtLeast(12f * fontScale.scale)
}

data class CareerTabTarget(
    val tabIndex: Int,
    val applicationsSegment: Int = 0
)

object CareerTabMapper {
    const val TAB_LISTINGS = 0
    const val TAB_SEARCHES = 1
    const val TAB_TRACKING = 2
    const val TAB_CV = 3
    const val TAB_EXPIRED = 4
    const val TAB_NEWS = 5
    const val TAB_APPLICATIONS = 6
    const val TAB_KPSS = 7

    const val SEGMENT_ACTIVE = 0
    const val SEGMENT_FINISHED = 1

    fun mapLegacyTab(legacyIndex: Int): CareerTabTarget = when (legacyIndex) {
        0 -> CareerTabTarget(TAB_LISTINGS, SEGMENT_ACTIVE)
        1 -> CareerTabTarget(TAB_CV, SEGMENT_ACTIVE)
        2 -> CareerTabTarget(TAB_TRACKING, SEGMENT_ACTIVE)
        3 -> CareerTabTarget(TAB_APPLICATIONS, SEGMENT_ACTIVE)
        4 -> CareerTabTarget(TAB_APPLICATIONS, SEGMENT_FINISHED)
        5 -> CareerTabTarget(TAB_LISTINGS, SEGMENT_ACTIVE)
        else -> CareerTabTarget(TAB_LISTINGS, SEGMENT_ACTIVE)
    }
}

object ThemeContrast {
    fun relativeLuminance(hex: String): Double {
        val clean = hex.trim().removePrefix("#")
        val rgb = when (clean.length) {
            8 -> clean.substring(2)
            6 -> clean
            else -> return 0.0
        }
        fun chan(start: Int): Double {
            val srgb = rgb.substring(start, start + 2).toInt(16) / 255.0
            return if (srgb <= 0.03928) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * chan(0) + 0.7152 * chan(2) + 0.0722 * chan(4)
    }

    fun contrastRatio(fgHex: String, bgHex: String): Double {
        val l1 = relativeLuminance(fgHex)
        val l2 = relativeLuminance(bgHex)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }
}

object ThemeManager {
    const val PREF_NAME = "j"
    const val KEY_THEME_MODE = "aries_theme_mode"
    const val KEY_DARK_FALLBACK = "aries_dark_theme_mode"
    const val KEY_ACCENT = "aries_accent_choice"
    const val KEY_FONT_SCALE = "aries_font_scale"
    const val KEY_FOLLOW_SYSTEM = "aries_follow_system_theme"
    private const val KEY_MIGRATED = "aries_theme_migrated_v1"
    private const val KEY_WEB_DESIGN = "aries_web_design_v2"

    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    @Volatile
    var current: ThemeTokens = buildTokens(
        requestedMode = AriesThemeMode.ULTRA_PURPLE,
        accent = AriesAccent.PURPLE,
        fontScale = AriesFontScale.NORMAL,
        systemDark = true,
        lastDarkMode = AriesThemeMode.ULTRA_PURPLE
    )
        private set

    private val _tokensFlow = MutableStateFlow(current)
    val tokensFlow: StateFlow<ThemeTokens> = _tokensFlow.asStateFlow()

    fun init(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        migrateLegacyPreferences(prefs)
        applyWebDesignOnce(prefs)
        reload(context)
    }

    fun migrateLegacyPreferences(prefs: SharedPreferences) {
        if (prefs.getBoolean(KEY_MIGRATED, false)) return
        val editor = prefs.edit()

        if (!prefs.contains(KEY_THEME_MODE)) {
            val legacyTheme = prefs.getString("tema", null)
                ?: prefs.getString("theme", null)
                ?: prefs.getString("theme_mode", null)
            val resolved = when {
                !legacyTheme.isNullOrBlank() -> AriesThemeMode.fromId(legacyTheme)
                prefs.contains("koyu_tema") && !prefs.getBoolean("koyu_tema", true) -> AriesThemeMode.LIGHT
                prefs.contains("dark_theme") && !prefs.getBoolean("dark_theme", true) -> AriesThemeMode.LIGHT
                else -> AriesThemeMode.ULTRA_PURPLE
            }
            editor.putString(KEY_THEME_MODE, resolved.id)
            if (resolved != AriesThemeMode.LIGHT && resolved != AriesThemeMode.SYSTEM) {
                editor.putString(KEY_DARK_FALLBACK, resolved.id)
            }
            editor.putBoolean(KEY_FOLLOW_SYSTEM, resolved == AriesThemeMode.SYSTEM)
        }

        if (!prefs.contains(KEY_ACCENT)) {
            val legacyAccent = prefs.getString("vurgu_rengi", null)
                ?: prefs.getString("vurgu", null)
                ?: prefs.getString("accent", null)
                ?: prefs.getString("accent_color", null)
            val resolvedAccent = if (!legacyAccent.isNullOrBlank()) AriesAccent.fromId(legacyAccent) else AriesAccent.PURPLE
            editor.putString(KEY_ACCENT, resolvedAccent.id)
        }

        if (!prefs.contains(KEY_FONT_SCALE)) {
            val legacyFont = prefs.getString("yazi_boyutu", null)
                ?: prefs.getString("font_scale", null)
            editor.putString(KEY_FONT_SCALE, AriesFontScale.fromId(legacyFont).id)
        }

        editor.putBoolean(KEY_MIGRATED, true).apply()
    }

    /**
     * AI Studio görünümüne geçiş: koyu bir tema seçiliyse bir kez Ultra Purple'a alınır.
     * Açık ve Sistem tercihine dokunulmaz; kullanıcı ayarlardan yine değiştirebilir.
     */
    fun applyWebDesignOnce(prefs: SharedPreferences) {
        if (prefs.getBoolean(KEY_WEB_DESIGN, false)) return
        val mode = AriesThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AriesThemeMode.ULTRA_PURPLE.id))
        val editor = prefs.edit().putBoolean(KEY_WEB_DESIGN, true)
        if (mode == AriesThemeMode.DARK || mode == AriesThemeMode.BLUE_NIGHT) {
            editor.putString(KEY_THEME_MODE, AriesThemeMode.ULTRA_PURPLE.id)
                .putString(KEY_DARK_FALLBACK, AriesThemeMode.ULTRA_PURPLE.id)
        }
        editor.apply()
    }

    fun reload(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val systemDark = isSystemNightMode(context)
        val requested = AriesThemeMode.fromId(prefs.getString(KEY_THEME_MODE, AriesThemeMode.ULTRA_PURPLE.id))
        val darkFallback = AriesThemeMode.fromId(prefs.getString(KEY_DARK_FALLBACK, AriesThemeMode.ULTRA_PURPLE.id))
            .takeIf { it != AriesThemeMode.LIGHT && it != AriesThemeMode.SYSTEM }
            ?: AriesThemeMode.ULTRA_PURPLE
        val accent = AriesAccent.fromId(prefs.getString(KEY_ACCENT, AriesAccent.PURPLE.id))
        val fontScale = AriesFontScale.fromId(prefs.getString(KEY_FONT_SCALE, AriesFontScale.NORMAL.id))
        publish(buildTokens(requested, accent, fontScale, systemDark, darkFallback))
    }

    fun setThemeMode(context: Context, mode: AriesThemeMode) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString(KEY_THEME_MODE, mode.id)
            .putBoolean(KEY_FOLLOW_SYSTEM, mode == AriesThemeMode.SYSTEM)
        if (mode != AriesThemeMode.LIGHT && mode != AriesThemeMode.SYSTEM) {
            editor.putString(KEY_DARK_FALLBACK, mode.id)
        }
        editor.apply()
        reload(context)
    }

    fun setFollowSystem(context: Context, follow: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (follow) {
            setThemeMode(context, AriesThemeMode.SYSTEM)
        } else {
            val fallback = AriesThemeMode.fromId(prefs.getString(KEY_DARK_FALLBACK, AriesThemeMode.ULTRA_PURPLE.id))
                .takeIf { it != AriesThemeMode.SYSTEM } ?: AriesThemeMode.ULTRA_PURPLE
            setThemeMode(context, fallback)
        }
    }

    fun setAccent(context: Context, accent: AriesAccent) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ACCENT, accent.id).apply()
        reload(context)
    }

    fun setFontScale(context: Context, fontScale: AriesFontScale) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_FONT_SCALE, fontScale.id).apply()
        reload(context)
    }

    fun updateDirectForTest(
        requestedMode: AriesThemeMode,
        accent: AriesAccent,
        fontScale: AriesFontScale = AriesFontScale.NORMAL,
        systemDark: Boolean = true
    ) {
        publish(buildTokens(requestedMode, accent, fontScale, systemDark, AriesThemeMode.ULTRA_PURPLE))
    }

    private fun publish(tokens: ThemeTokens) {
        current = tokens
        _tokensFlow.value = tokens
        listeners.forEach { listener -> runCatching { listener() } }
    }

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    fun isSystemNightMode(context: Context): Boolean {
        val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mask != Configuration.UI_MODE_NIGHT_NO
    }

    fun syncSystemBars(window: Window, tokens: ThemeTokens = current) {
        // Sistem bileşenleri (metin, onay kutusu, liste) seçili temanın renklerini alır.
        window.context.theme.applyStyle(
            if (tokens.isLight) R.style.AriesLightWidgets else R.style.AriesDarkWidgets, true
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = tokens.isLight
            isAppearanceLightNavigationBars = tokens.isLight
        }
    }

    fun shouldAnimate(context: Context): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        return scale > 0f
    }

    @Suppress("DEPRECATION")
    fun isSystemHapticEnabled(context: Context): Boolean {
        val enabled = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1)
        }.getOrDefault(1)
        return enabled != 0
    }

    fun shouldPerformHaptic(hapticSettingEnabled: Boolean, animatorScale: Float): Boolean =
        hapticSettingEnabled && animatorScale > 0f

    fun performHaptic(view: View?, feedbackConstant: Int = HapticFeedbackConstants.KEYBOARD_TAP) {
        if (view == null) return
        val ctx = view.context ?: return
        if (!shouldAnimate(ctx) || !isSystemHapticEnabled(ctx)) return
        view.performHapticFeedback(feedbackConstant)
    }

    fun buildTokens(
        requestedMode: AriesThemeMode,
        accent: AriesAccent,
        fontScale: AriesFontScale = AriesFontScale.NORMAL,
        systemDark: Boolean = true,
        lastDarkMode: AriesThemeMode = AriesThemeMode.ULTRA_PURPLE
    ): ThemeTokens {
        val resolved = when (requestedMode) {
            AriesThemeMode.SYSTEM -> if (systemDark) {
                if (lastDarkMode == AriesThemeMode.LIGHT || lastDarkMode == AriesThemeMode.SYSTEM) {
                    AriesThemeMode.ULTRA_PURPLE
                } else lastDarkMode
            } else AriesThemeMode.LIGHT
            else -> requestedMode
        }

        val isLight = resolved == AriesThemeMode.LIGHT
        val accentFill = accent.fillHex
        val accentText = if (isLight) accent.lightTextHex else accent.darkTextHex

        val softBg = when (resolved) {
            AriesThemeMode.ULTRA_PURPLE -> when (accent) {
                AriesAccent.PURPLE -> "#271B4B"
                AriesAccent.BLUE -> "#1A2947"
                AriesAccent.EMERALD -> "#14332C"
                AriesAccent.AMBER -> "#342718"
            }
            AriesThemeMode.DARK -> when (accent) {
                AriesAccent.PURPLE -> "#272046"
                AriesAccent.BLUE -> "#1B2A42"
                AriesAccent.EMERALD -> "#153029"
                AriesAccent.AMBER -> "#332615"
            }
            AriesThemeMode.BLUE_NIGHT -> when (accent) {
                AriesAccent.PURPLE -> "#23254D"
                AriesAccent.BLUE -> "#16354D"
                AriesAccent.EMERALD -> "#133634"
                AriesAccent.AMBER -> "#332A1B"
            }
            AriesThemeMode.LIGHT, AriesThemeMode.SYSTEM -> when (accent) {
                AriesAccent.PURPLE -> "#EDE9FE"
                AriesAccent.BLUE -> "#DBEAFE"
                AriesAccent.EMERALD -> "#D1FAE5"
                AriesAccent.AMBER -> "#FEF3C7"
            }
        }

        val selBg = when (resolved) {
            AriesThemeMode.ULTRA_PURPLE -> when (accent) {
                AriesAccent.PURPLE -> "#3B286E"
                AriesAccent.BLUE -> "#233C69"
                AriesAccent.EMERALD -> "#1C4B3E"
                AriesAccent.AMBER -> "#4A361F"
            }
            AriesThemeMode.DARK -> "#3B3366"
            AriesThemeMode.BLUE_NIGHT -> "#254969"
            AriesThemeMode.LIGHT, AriesThemeMode.SYSTEM -> when (accent) {
                AriesAccent.PURPLE -> "#DDD6FE"
                AriesAccent.BLUE -> "#BFDBFE"
                AriesAccent.EMERALD -> "#A7F3D0"
                AriesAccent.AMBER -> "#FDE68A"
            }
        }

        return when (resolved) {
            AriesThemeMode.ULTRA_PURPLE, AriesThemeMode.SYSTEM -> ThemeTokens(
                requestedMode = requestedMode,
                resolvedMode = AriesThemeMode.ULTRA_PURPLE,
                accentChoice = accent,
                fontScale = fontScale,
                followSystem = requestedMode == AriesThemeMode.SYSTEM,
                isLight = false,
                bgHex = "#0A0714",
                cardHex = "#E6130D24",
                card2Hex = "#F01B1333",
                raisedHex = "#261B47",
                lineHex = "#3C2A6E",
                mediaBgHex = "#140E28",
                textHex = "#F5F3FF",
                mutedHex = "#B8AEDC",
                accentHex = accentFill,
                accentTextHex = accentText,
                onAccentHex = accent.onAccentHex,
                accentSoftHex = softBg,
                accentSelHex = selBg,
                blueHex = "#60A5FA",
                greenHex = "#34D399",
                greenFillHex = "#34D399",
                amberHex = "#F5B455",
                amberFillHex = "#F5B455",
                redHex = "#FF6B6B",
                bubbleMeHex = "#241942",
                glowPrimaryHex = "#6D28D9",
                glowSecondaryHex = "#4C1D95",
                glassSurfaceHex = "#CC140E26",
                scrimHex = "#B305030B",
                glowStrength = 1.0f
            )
            AriesThemeMode.DARK -> ThemeTokens(
                requestedMode = requestedMode,
                resolvedMode = AriesThemeMode.DARK,
                accentChoice = accent,
                fontScale = fontScale,
                followSystem = requestedMode == AriesThemeMode.SYSTEM,
                isLight = false,
                bgHex = "#0B0D12",
                cardHex = "#E612151C",
                card2Hex = "#F01A1F2B",
                raisedHex = "#222838",
                lineHex = "#2B3245",
                mediaBgHex = "#17122B",
                textHex = "#EDEFF5",
                mutedHex = "#9AA3B8",
                accentHex = accentFill,
                accentTextHex = accentText,
                onAccentHex = accent.onAccentHex,
                accentSoftHex = softBg,
                accentSelHex = selBg,
                blueHex = "#7DB2FF",
                greenHex = "#34D399",
                greenFillHex = "#34D399",
                amberHex = "#F5B455",
                amberFillHex = "#F5B455",
                redHex = "#FF6B6B",
                bubbleMeHex = "#1E1B2E",
                glowPrimaryHex = "#4C1D95",
                glowSecondaryHex = "#312E81",
                glassSurfaceHex = "#CC12151C",
                scrimHex = "#B304060A",
                glowStrength = 0.65f
            )
            AriesThemeMode.BLUE_NIGHT -> ThemeTokens(
                requestedMode = requestedMode,
                resolvedMode = AriesThemeMode.BLUE_NIGHT,
                accentChoice = accent,
                fontScale = fontScale,
                followSystem = requestedMode == AriesThemeMode.SYSTEM,
                isLight = false,
                bgHex = "#0C1420",
                cardHex = "#E6132033",
                card2Hex = "#F01B2A3F",
                raisedHex = "#24374F",
                lineHex = "#2F4A63",
                mediaBgHex = "#0E1F33",
                textHex = "#ECF4FF",
                mutedHex = "#94ADC7",
                accentHex = accentFill,
                accentTextHex = accentText,
                onAccentHex = accent.onAccentHex,
                accentSoftHex = softBg,
                accentSelHex = selBg,
                blueHex = "#06B6D4",
                greenHex = "#34D399",
                greenFillHex = "#34D399",
                amberHex = "#F5B455",
                amberFillHex = "#F5B455",
                redHex = "#FF6B6B",
                bubbleMeHex = "#162A45",
                glowPrimaryHex = "#0284C7",
                glowSecondaryHex = "#0369A1",
                glassSurfaceHex = "#CC132033",
                scrimHex = "#B3040B14",
                glowStrength = 0.85f
            )
            AriesThemeMode.LIGHT -> ThemeTokens(
                requestedMode = requestedMode,
                resolvedMode = AriesThemeMode.LIGHT,
                accentChoice = accent,
                fontScale = fontScale,
                followSystem = requestedMode == AriesThemeMode.SYSTEM,
                isLight = true,
                bgHex = "#F8FAFC",
                cardHex = "#EEF2F7",
                card2Hex = "#FFFFFF",
                raisedHex = "#E3E8F0",
                lineHex = "#D1D8E6",
                mediaBgHex = "#F8F5FF",
                textHex = "#0F172A",
                mutedHex = "#475569",
                accentHex = accentFill,
                accentTextHex = accentText,
                onAccentHex = accent.onAccentHex,
                accentSoftHex = softBg,
                accentSelHex = selBg,
                blueHex = "#1D4ED8",
                greenHex = "#065F46",
                greenFillHex = "#34D399",
                amberHex = "#92400E",
                amberFillHex = "#F5B455",
                redHex = "#B91C1C",
                bubbleMeHex = "#EDE9FE",
                glowPrimaryHex = "#DDD6FE",
                glowSecondaryHex = "#E0E7FF",
                glassSurfaceHex = "#EDF8FAFC",
                scrimHex = "#660F172A",
                glowStrength = 0.22f
            )
        }
    }
}
