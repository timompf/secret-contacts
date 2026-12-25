package de.timompf.secretcontacts.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Palette from DESIGN.md. Fixed on purpose: „hidden“ must look the same everywhere.
private val Light = lightColorScheme(
    primary = Color(0xFF0B6B66),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDEBE7),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF5B4FCF),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E0FF),
    onSecondaryContainer = Color(0xFF17124D),
    tertiary = Color(0xFF5B4FCF),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFAFAF7),
    onBackground = Color(0xFF1A1C1B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C1B),
    surfaceVariant = Color(0xFFEEF1EE),
    onSurfaceVariant = Color(0xFF5A605E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF4F6F3),
    surfaceContainerHighest = Color(0xFFEEF1EE),
    outline = Color(0xFF8A918E),
    outlineVariant = Color(0xFFC4C9C6),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7FD6CE),
    onPrimary = Color(0xFF003734),
    primaryContainer = Color(0xFF00504C),
    onPrimaryContainer = Color(0xFFCDEBE7),
    secondary = Color(0xFFC5BFFF),
    onSecondary = Color(0xFF2A2380),
    secondaryContainer = Color(0xFF413A99),
    onSecondaryContainer = Color(0xFFE4E0FF),
    tertiary = Color(0xFFC5BFFF),
    onTertiary = Color(0xFF2A2380),
    background = Color(0xFF101413),
    onBackground = Color(0xFFE1E3E1),
    surface = Color(0xFF171C1B),
    onSurface = Color(0xFFE1E3E1),
    surfaceVariant = Color(0xFF232928),
    onSurfaceVariant = Color(0xFFA9B0AD),
    surfaceContainerLowest = Color(0xFF101413),
    surfaceContainerLow = Color(0xFF171C1B),
    surfaceContainer = Color(0xFF171C1B),
    surfaceContainerHigh = Color(0xFF1E2423),
    surfaceContainerHighest = Color(0xFF232928),
    outline = Color(0xFF737B78),
    outlineVariant = Color(0xFF3F4745),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Eight selectable colors for address books (dot next to the name). */
val BookColors = listOf(
    Color(0xFF0B6B66), Color(0xFF5B4FCF), Color(0xFFB3541E), Color(0xFF2E6FB7),
    Color(0xFF8A2E7A), Color(0xFF4F7A28), Color(0xFFA63A4B), Color(0xFF5A605E),
)

/** Six muted avatar backgrounds, light and dark. */
private val AvatarLight = listOf(
    Color(0xFFCDEBE7), Color(0xFFE4E0FF), Color(0xFFFBE3D2), Color(0xFFD7E6F8), Color(0xFFF3DCEF), Color(0xFFDFECCF),
)
private val AvatarDark = listOf(
    Color(0xFF00504C), Color(0xFF413A99), Color(0xFF6B3A1C), Color(0xFF24507F), Color(0xFF5E2A55), Color(0xFF3A5520),
)

@Composable
fun avatarColor(name: String): Color {
    val palette = if (isSystemInDarkTheme()) AvatarDark else AvatarLight
    return palette[(name.hashCode() and 0x7fffffff) % palette.size]
}

@Composable
fun SecretContactsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        shapes = AppShapes,
        content = content,
    )
}
