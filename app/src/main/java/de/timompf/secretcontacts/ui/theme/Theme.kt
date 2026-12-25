package de.timompf.secretcontacts.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.timompf.secretcontacts.R

// Palette from DESIGN.md. There are two „worlds“: everything other apps can see is light,
// everything hidden is dark. Both also exist in a version for the dark system theme.
// Coral marks the one main action. It is a fill (primaryContainer), as text it is only readable on dark ground.
private val Coral = Color(0xFFFF8A66)
private val OnCoral = Color(0xFF2B0F06)

private fun lightWorld() = lightColorScheme(
    primary = Color(0xFF0E2B2A),
    onPrimary = Color(0xFFEAF3F0),
    primaryContainer = Coral,
    onPrimaryContainer = OnCoral,
    secondary = Color(0xFF46605D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC3D6D1),
    onSecondaryContainer = Color(0xFF0E2B2A),
    tertiary = Color(0xFF46605D),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFEAF3F0),
    onBackground = Color(0xFF0E2B2A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E2B2A),
    surfaceVariant = Color(0xFFC3D6D1),
    onSurfaceVariant = Color(0xFF46605D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFEAF3F0),
    outline = Color(0xFF6B8480),
    outlineVariant = Color(0xFFC3D6D1),
    error = Color(0xFFA3261C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private fun darkWorld(background: Color, surface: Color, line: Color, text: Color, muted: Color, primary: Color = Coral) = darkColorScheme(
    primary = primary,
    onPrimary = OnCoral,
    primaryContainer = Coral,
    onPrimaryContainer = OnCoral,
    secondary = muted,
    onSecondary = background,
    secondaryContainer = line,
    onSecondaryContainer = text,
    tertiary = muted,
    onTertiary = background,
    background = background,
    onBackground = text,
    surface = surface,
    onSurface = text,
    surfaceVariant = line,
    onSurfaceVariant = muted,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surface,
    surfaceContainerHigh = surface,
    surfaceContainerHighest = line,
    outline = muted,
    outlineVariant = line,
    error = Color(0xFFFFC2B3),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

// The visible world of the dark theme is too bright for coral text, so its primary color is the text color.
private val VisibleLight = lightWorld()
private val HiddenLight = darkWorld(Color(0xFF0E2B2A), Color(0xFF1A3B39), Color(0xFF2B4B49), Color(0xFFEAF3F0), Color(0xFFA6C2BD))
private val VisibleDark = darkWorld(Color(0xFF28514D), Color(0xFF386560), Color(0xFF456C68), Color(0xFFF0F7F5), Color(0xFFD3E4E0), primary = Color(0xFFF0F7F5))
private val HiddenDark = darkWorld(Color(0xFF0B1A19), Color(0xFF172B29), Color(0xFF263B39), Color(0xFFE3EDEA), Color(0xFF9DB5B0))

/** Area behind the tabs of the contact list, belongs to neither world. */
@Composable
fun frameColor(): Color = if (isSystemInDarkTheme()) Color(0xFF050D0C) else Color(0xFFBFD6CF)

@Composable
fun onFrameColor(): Color = if (isSystemInDarkTheme()) Color(0xFFE3EDEA) else Color(0xFF0E2B2A)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val InstrumentSans = FontFamily(
    Font(R.font.instrument_sans_regular, FontWeight.Normal),
    Font(R.font.instrument_sans_medium, FontWeight.Medium),
    Font(R.font.instrument_sans_semibold, FontWeight.SemiBold),
    Font(R.font.instrument_sans_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double = 0.0) =
    TextStyle(fontFamily = InstrumentSans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp)

private val AppTypography = Typography(
    displaySmall = style(32, 38, FontWeight.Bold, -0.6),
    headlineMedium = style(32, 38, FontWeight.Bold, -0.6),
    headlineSmall = style(24, 30, FontWeight.Bold, -0.3),
    titleLarge = style(21, 26, FontWeight.Bold, -0.2),
    titleMedium = style(17, 22, FontWeight.SemiBold),
    titleSmall = style(15, 20, FontWeight.Bold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(15, 20, FontWeight.Bold),
    labelMedium = style(13, 16, FontWeight.Medium),
    labelSmall = style(13, 16, FontWeight.Medium),
)

@Composable
private fun worldScheme(hidden: Boolean): ColorScheme {
    val dark = isSystemInDarkTheme()
    return when {
        hidden && dark -> HiddenDark
        hidden -> HiddenLight
        dark -> VisibleDark
        else -> VisibleLight
    }
}

@Composable
fun worldBackground(hidden: Boolean): Color = worldScheme(hidden).background

/** Colors for one of the two worlds: [hidden] things are always the dark ones. */
@Composable
fun World(hidden: Boolean, content: @Composable () -> Unit) {
    val scheme = worldScheme(hidden)
    MaterialTheme(colorScheme = scheme, shapes = AppShapes, typography = AppTypography) {
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}

@Composable
fun SecretContactsTheme(content: @Composable () -> Unit) = World(hidden = false, content = content)

/**
 * Matches the system bar icons to the colors behind them. A hidden contact is dark even in the light
 * system theme, so the default of the system does not fit there.
 */
@Composable
fun SystemBarIcons(top: Color, bottom: Color) {
    val view = LocalView.current
    LifecycleResumeEffect(top, bottom, view) {
        (view.context as? Activity)?.window?.let { window ->
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = top.luminance() > 0.4f
            controller.isAppearanceLightNavigationBars = bottom.luminance() > 0.4f
        }
        onPauseOrDispose { }
    }
}
