package com.music.bitchord.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.LocalScriptFontFamilies
import com.music.bitchord.ui.components.ScriptFontFamilies

val AccentRed = NColor.Accent

private val DarkColors = darkColorScheme(
    primary = NColor.Accent,
    onPrimary = NColor.White,
    primaryContainer = NColor.AccentContainerDark,
    onPrimaryContainer = NColor.TextDark,
    background = NColor.Black,
    onBackground = NColor.TextDark,
    surface = NColor.Carbon,
    onSurface = NColor.TextDark,
    surfaceVariant = NColor.CarbonElevated,
    onSurfaceVariant = NColor.MutedDark,
    surfaceContainer = NColor.Carbon,
    surfaceContainerHigh = NColor.CarbonElevated,
    outline = NColor.BorderDark,
)

private val LightColors = lightColorScheme(
    primary = NColor.Accent,
    onPrimary = NColor.White,
    primaryContainer = NColor.AccentContainerLight,
    onPrimaryContainer = NColor.Ink,
    background = NColor.Paper,
    onBackground = NColor.Ink,
    surface = NColor.White,
    onSurface = NColor.Ink,
    surfaceVariant = NColor.PaperElevated,
    onSurfaceVariant = NColor.MutedLight,
    surfaceContainer = NColor.White,
    surfaceContainerHigh = NColor.PaperElevated,
    outline = NColor.BorderLight,
)

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    tracking: Double = 0.0,
) = TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, letterSpacing = tracking.sp)

// docs/NCHORD_DESIGN_LANGUAGE.md §4.
private val NChordTypography = Typography().withFamily(NGrotesk).copy(
    displayLarge = style(NDoto, FontWeight.W700, 40),
    headlineLarge = style(NDoto, FontWeight.W700, 28),
    headlineMedium = style(NGrotesk, FontWeight.W700, 22, -0.2),
    titleLarge = style(NGrotesk, FontWeight.W600, 18, -0.1),
    titleMedium = style(NGrotesk, FontWeight.W600, 16),
    bodyLarge = style(NGrotesk, FontWeight.W400, 15),
    bodyMedium = style(NGrotesk, FontWeight.W400, 14),
    labelMedium = style(NGrotesk, FontWeight.W500, 12, 0.02),
    labelSmall = style(NGrotesk, FontWeight.W500, 11, 0.08),
)

/** Applies [family] to every style in the scale, so nothing is left on Roboto. */
private fun Typography.withFamily(family: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

/**
 * The app's own theme.
 *
 * The face is the listener's to choose: the default is the one Apple Music
 * sets its text in, and the others — the platform's, a serif, the Classipod
 * face, one of their own — are all here. The faces for Arabic and Urdu are
 * provided alongside, so a song in those scripts is set in a face that can
 * actually set it.
 */
@Composable
fun BitChordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val fontChoice by AppSettings.appFont.collectAsStateWithLifecycle()
    val customPath by AppSettings.customFontPath.collectAsStateWithLifecycle()
    val scriptFonts by AppSettings.scriptFonts.collectAsStateWithLifecycle()
    val family = remember(fontChoice, customPath) {
        AppFonts.family(fontChoice, customPath)
    }
    val scriptFamilies = remember(scriptFonts) {
        if (scriptFonts) {
            ScriptFontFamilies(arabic = AppFonts.Arabic, urdu = AppFonts.Urdu)
        } else {
            ScriptFontFamilies()
        }
    }
    CompositionLocalProvider(LocalScriptFontFamilies provides scriptFamilies) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            // The default face keeps Doto titles; a chosen face replaces everything.
            typography = if (family == NGrotesk) NChordTypography else NChordTypography.withFamily(family),
            shapes = NShapes,
            content = content,
        )
    }
}

/**
 * Draws the status and navigation bar glyphs dark or light.
 *
 * `enableEdgeToEdge()` decides this from the *system* dark-mode setting, which
 * is the wrong input the moment the in-app theme disagrees with it: Light theme
 * on a phone in dark mode left white icons on a white bar, invisible. The bars
 * have to follow the content the app is actually painting. The player supplies
 * its own stable light-icon value and paints contrast behind it; every other
 * surface follows the theme. Hence a parameter rather than reading it here.
 */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

