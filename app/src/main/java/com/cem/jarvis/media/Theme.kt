package com.cem.jarvis.media

import android.graphics.Color as AndroidColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.cem.jarvis.ThemeManager
import com.cem.jarvis.ThemeTokens

/**
 * Film & Dizi + Oynatıcı (Compose) renkleri.
 * Merkezi ThemeManager jetonlarıyla senkronize edilir; tema veya vurgu değiştiğinde
 * Compose durumu anında güncellenir ve tüm açık medya/oynatıcı ekranlarını yeniden çizer.
 */
internal object Ap {
    var tokens: ThemeTokens by mutableStateOf(ThemeManager.current)
        private set

    fun sync(newTokens: ThemeTokens = ThemeManager.current) {
        tokens = newTokens
    }

    private fun c(hex: String): Color = Color(AndroidColor.parseColor(hex))

    val IsLight: Boolean get() = tokens.isLight
    val Bg: Color get() = c(tokens.bgHex)
    val MediaBg: Color get() = c(tokens.mediaBgHex)
    val Card: Color get() = c(tokens.cardHex)
    val Card2: Color get() = c(tokens.card2Hex)
    val Raised: Color get() = c(tokens.raisedHex)
    val Line: Color get() = c(tokens.lineHex)
    val Text: Color get() = c(tokens.textHex)
    val Muted: Color get() = c(tokens.mutedHex)
    val Accent: Color get() = c(tokens.accentHex)
    val AccentText: Color get() = c(tokens.accentTextHex)
    val OnAccent: Color get() = c(tokens.onAccentHex)
    val AccentSoft: Color get() = c(tokens.accentSoftHex)
    val AccentSel: Color get() = c(tokens.accentSelHex)
    val Amber: Color get() = c(tokens.amberHex)
    val Red: Color get() = c(tokens.redHex)
    val Green: Color get() = c(tokens.greenHex)
    val GreenFill: Color get() = c(tokens.greenFillHex)
}
