package se.snc.uhmolah.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Färger enligt designen: ljust tema (standard) och mörkt tema i Alif-stil. */
data class UhmColors(
    val ground: Color, val surface: Color, val line: Color, val subtle: Color,
    val ink: Color, val mute: Color, val accentInk: Color,
    val gold: Color = Color(0xFFE8B04A), val onGold: Color = Color(0xFF1A1408),
    val record: Color = Color(0xFFC8401F), val ok: Color, val warn: Color,
    val paper: Color = Color(0xFFFDFBF6), val paperInk: Color = Color(0xFF1B2230),
)

val LightUhm = UhmColors(
    ground = Color(0xFFF7F4EC), surface = Color.White, line = Color(0xFFE4DCC8), subtle = Color(0xFFEFE8D6),
    ink = Color(0xFF1A2326), mute = Color(0xFF5C6B69), accentInk = Color(0xFF8A5F10),
    ok = Color(0xFF2E7D4F), warn = Color(0xFFB23A1C),
)

val DarkUhm = UhmColors(
    ground = Color(0xFF0F1A1C), surface = Color(0xFF132225), line = Color(0xFF24393C), subtle = Color(0xFF1B2D30),
    ink = Color(0xFFEAF1EF), mute = Color(0xFFB7C6C3), accentInk = Color(0xFFE8B04A),
    ok = Color(0xFF7FD69E), warn = Color(0xFFFF8A6E),
)

val LocalUhm = staticCompositionLocalOf { LightUhm }

@Composable
fun UhmolahTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkUhm else LightUhm
    // Alla Material-färger satta, så att inga reglage blir mörkt-på-mörkt (av-lägen, kryssrutor, reglage, fältkanter)
    val mid = c.mute.copy(alpha = 0.55f)
    val scheme = if (dark) darkColorScheme(
        primary = c.gold, onPrimary = c.onGold, primaryContainer = c.gold.copy(alpha = 0.25f), onPrimaryContainer = c.ink,
        secondary = c.accentInk, onSecondary = c.onGold, secondaryContainer = mid, onSecondaryContainer = c.ink,
        tertiary = c.gold, onTertiary = c.onGold,
        background = c.ground, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
        surfaceVariant = c.subtle, onSurfaceVariant = c.mute, surfaceContainerHighest = mid, surfaceContainerHigh = c.subtle,
        surfaceContainer = c.surface, surfaceContainerLow = c.surface, surfaceContainerLowest = c.ground,
        outline = mid, outlineVariant = c.line, error = c.warn,
    ) else lightColorScheme(
        // Ljust tema: mörkare guld som huvudfärg, så att fokuserade fält, ledtexter och markeringar syns på vit bakgrund
        primary = c.accentInk, onPrimary = Color.White, primaryContainer = c.gold.copy(alpha = 0.25f), onPrimaryContainer = c.ink,
        secondary = c.accentInk, onSecondary = Color.White, secondaryContainer = mid, onSecondaryContainer = c.ink,
        tertiary = c.gold, onTertiary = c.onGold,
        background = c.ground, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
        surfaceVariant = c.subtle, onSurfaceVariant = c.mute, surfaceContainerHighest = mid, surfaceContainerHigh = c.subtle,
        surfaceContainer = c.surface, surfaceContainerLow = c.surface, surfaceContainerLowest = c.ground,
        outline = mid, outlineVariant = c.line, error = c.warn,
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalUhm provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
