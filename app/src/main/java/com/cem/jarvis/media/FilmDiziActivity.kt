package com.cem.jarvis.media

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import com.cem.jarvis.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cem.jarvis.ThemeManager

class FilmDiziActivity : ComponentActivity() {
    private var resumeTick by androidx.compose.runtime.mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.init(this)
        TmdbAuth.refresh(this)
        TmdbDiagnostics.init(applicationContext)
        val initial = ThemeManager.current
        enableEdgeToEdge(
            statusBarStyle = if (initial.isLight) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = if (initial.isLight) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            val tokens by ThemeManager.tokensFlow.collectAsStateWithLifecycle()
            LaunchedEffect(tokens) {
                Ap.sync(tokens)
            }
            SideEffect {
                Ap.sync(tokens)
                ThemeManager.syncSystemBars(window, tokens)
            }

            val scheme = if (tokens.isLight) {
                lightColorScheme(
                    primary = Ap.Accent,
                    onPrimary = Ap.OnAccent,
                    secondary = Ap.AccentText,
                    background = Ap.Bg,
                    onBackground = Ap.Text,
                    surface = Ap.Card2,
                    onSurface = Ap.Text,
                    surfaceVariant = Ap.Raised,
                    onSurfaceVariant = Ap.Muted,
                    outline = Ap.Line,
                    error = Ap.Red
                )
            } else {
                darkColorScheme(
                    primary = Ap.Accent,
                    onPrimary = Ap.OnAccent,
                    secondary = Ap.AccentText,
                    background = Ap.Bg,
                    onBackground = Ap.Text,
                    surface = Ap.Card,
                    onSurface = Ap.Text,
                    surfaceVariant = Ap.Raised,
                    onSurfaceVariant = Ap.Muted,
                    outline = Ap.Line,
                    error = Ap.Red
                )
            }
            MaterialTheme(colorScheme = scheme, typography = ariesTypography) {
                MediaRoot(onExit = { finish() }, resumeTick = resumeTick)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ThemeManager.reload(this)
        TmdbAuth.refresh(this)
        resumeTick++
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ThemeManager.reload(this)
    }
}

/** Uygulamanın yazı tipi (Plus Jakarta Sans) Compose ekranlarında da kullanılır. */
private val ariesTypography: Typography by lazy {
    val family = FontFamily(
        Font(R.font.jakarta_regular, FontWeight.Normal),
        Font(R.font.jakarta_medium, FontWeight.Medium),
        Font(R.font.jakarta_semibold, FontWeight.SemiBold),
        Font(R.font.jakarta_bold, FontWeight.Bold)
    )
    val d = Typography()
    fun TextStyle.aries() = copy(fontFamily = family)
    Typography(
        displayLarge = d.displayLarge.aries(), displayMedium = d.displayMedium.aries(), displaySmall = d.displaySmall.aries(),
        headlineLarge = d.headlineLarge.aries(), headlineMedium = d.headlineMedium.aries(), headlineSmall = d.headlineSmall.aries(),
        titleLarge = d.titleLarge.aries(), titleMedium = d.titleMedium.aries(), titleSmall = d.titleSmall.aries(),
        bodyLarge = d.bodyLarge.aries(), bodyMedium = d.bodyMedium.aries(), bodySmall = d.bodySmall.aries(),
        labelLarge = d.labelLarge.aries(), labelMedium = d.labelMedium.aries(), labelSmall = d.labelSmall.aries()
    )
}
