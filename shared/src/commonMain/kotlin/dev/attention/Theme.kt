package dev.attention

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.attention.resources.*
import org.jetbrains.compose.resources.Font

@Immutable
internal data class Paints(
    val dark: Boolean,
    val paper: Color, val surface: Color, val quiet: Color, val stroke: Color,
    val ink: Color, val secondary: Color, val accent: Color, val onAccent: Color,
    val mint: Color, val sun: Color, val warm: Color, val warning: Color, val danger: Color,
)

private val Day = Paints(
    false, Color(0xFFFCF7ED), Color(0xFFFFFDF7), Color(0xFFF2EEE4), Color(0xFFE2DFD4),
    Color(0xFF152F2B), Color(0xFF576961), Color(0xFF0D5849), Color(0xFFFFFCF4),
    Color(0xFFDCEDE3), Color(0xFFDE622F), Color(0xFFFBE7CC), Color(0xFF90401E), Color(0xFFAB3428)
)
private val Night = Paints(
    true, Color(0xFF0C2121), Color(0xFF152F2F), Color(0xFF203B3A), Color(0xFF314C49),
    Color(0xFFF7F3E9), Color(0xFFABC2BC), Color(0xFF9CE3C8), Color(0xFF0D322C),
    Color(0xFF204A40), Color(0xFFFFAC68), Color(0xFF503321), Color(0xFFFFBA87), Color(0xFFFFA698)
)

private val LocalPaints = staticCompositionLocalOf { Day }
internal val paints: Paints @Composable @ReadOnlyComposable get() = LocalPaints.current
internal val editorial: FontFamily @Composable @ReadOnlyComposable get() =
    MaterialTheme.typography.headlineLarge.fontFamily ?: FontFamily.Serif
internal val Intervals = listOf(15 to 5, 25 to 5, 45 to 10, 60 to 15)
internal val Gutter = 22.dp
internal val MaxWidth = 580.dp
internal val Forest = Color(0xFF0D302D)
internal val MoonForest = Color(0xFF051C1C)
internal val Paints.forest get() = if (dark) MoonForest else Forest
internal val Cream = Color(0xFFFFFAEF)
internal val Pollen = Color(0xFFFFD698)

@Composable
private fun attentionTypography(): Typography {
    val sans = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
        Font(Res.font.inter_bold, FontWeight.Bold),
    )
    val title = FontFamily(Font(Res.font.newsreader))
    return remember(sans, title) {
        fun sansStyle(size: Int, line: Int, weight: FontWeight, spacing: Float = 0f) = TextStyle(
            fontFamily = sans, fontWeight = weight, fontSize = size.sp,
            lineHeight = line.sp, letterSpacing = spacing.sp, fontFeatureSettings = "tnum",
        )
        fun display(size: Int, line: Int) = TextStyle(fontFamily = title,
            fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-.6f).sp)
        Typography(
            headlineLarge = display(37, 46), headlineMedium = display(29, 38),
            headlineSmall = display(25, 34),
            titleLarge = sansStyle(21, 28, FontWeight.SemiBold, -.5f),
            titleMedium = sansStyle(16, 23, FontWeight.SemiBold, -.25f),
            titleSmall = sansStyle(14, 20, FontWeight.SemiBold),
            bodyLarge = sansStyle(16, 24, FontWeight.Normal, -.15f),
            bodyMedium = sansStyle(14, 21, FontWeight.Normal),
            bodySmall = sansStyle(13, 19, FontWeight.Normal),
            labelLarge = sansStyle(16, 22, FontWeight.SemiBold, -.2f),
            labelMedium = sansStyle(13, 18, FontWeight.Medium),
            labelSmall = sansStyle(11, 16, FontWeight.SemiBold, 1.45f),
        )
    }
}

@Composable
internal fun AttentionTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val dark = when (appearance) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.DARK -> true
        Appearance.LIGHT -> false
    }
    val colors = if (dark) Night else Day
    val scheme = remember(colors) {
        (if (dark) darkColorScheme() else lightColorScheme()).copy(
            primary = colors.accent, onPrimary = colors.onAccent, primaryContainer = colors.mint,
            onPrimaryContainer = colors.accent, secondary = colors.accent,
            onSecondary = colors.onAccent, secondaryContainer = colors.mint,
            onSecondaryContainer = colors.accent, background = colors.paper, onBackground = colors.ink,
            surface = colors.surface, onSurface = colors.ink, surfaceVariant = colors.quiet,
            onSurfaceVariant = colors.secondary, surfaceContainer = colors.quiet, surfaceContainerLow = colors.paper,
            surfaceContainerHigh = colors.surface, surfaceContainerHighest = colors.quiet,
            surfaceContainerLowest = colors.surface, surfaceDim = colors.quiet, surfaceBright = colors.surface,
            outline = colors.secondary, outlineVariant = colors.stroke, error = colors.danger,
            inverseSurface = colors.ink, inverseOnSurface = colors.paper,
        )
    }
    CompositionLocalProvider(LocalPaints provides colors, LocalContentColor provides colors.ink) {
        MaterialTheme(colorScheme = scheme, typography = attentionTypography(), content = content)
    }
}
