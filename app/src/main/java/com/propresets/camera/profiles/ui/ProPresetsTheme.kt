package com.propresets.camera.profiles.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Central palette for Pro Presets V1. Controls keep Material semantics and contrast. */
enum class AppThemeMode { SYSTEM, DARK, LIGHT, OBSIDIANA, COSMOS, NATURALEZA, GOLDEN, NEON, CINEMA, MONO, ADVENTURE }

internal fun AppThemeMode.appearanceId(): String = when (this) {
    AppThemeMode.SYSTEM, AppThemeMode.DARK, AppThemeMode.LIGHT -> "original"
    else -> name.lowercase()
}

private val ProPresetsDarkColors = darkColorScheme(
    primary = Color(0xFF8EE6FF),
    onPrimary = Color(0xFF041525),
    primaryContainer = Color(0xFF123C5D),
    onPrimaryContainer = Color(0xFFD9F3FF),
    secondary = Color(0xFF63B5E7),
    onSecondary = Color(0xFF082033),
    secondaryContainer = Color(0xFF17364A),
    onSecondaryContainer = Color(0xFFD9F0FF),
    tertiary = Color(0xFFAABBD0),
    onTertiary = Color(0xFF1B2C3B),
    tertiaryContainer = Color(0xFF283A4B),
    onTertiaryContainer = Color(0xFFE1ECF5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    inversePrimary = Color(0xFF2A6C94),
    background = Color(0xFF030810),
    onBackground = Color(0xFFEAF5FF),
    surface = Color(0xFF071522),
    onSurface = Color(0xFFEAF5FF),
    inverseSurface = Color(0xFFE1E7EC),
    inverseOnSurface = Color(0xFF202A33),
    surfaceTint = Color(0xFF8EE6FF),
    surfaceVariant = Color(0xFF0B2032),
    onSurfaceVariant = Color(0xFFC4CDD7),
    outline = Color(0x668ACBFA),
    outlineVariant = Color(0x556BA9D3),
    surfaceContainerLowest = Color(0xFF030910),
    surfaceContainerLow = Color(0xFF071625),
    surfaceContainer = Color(0xFF0B2032),
    surfaceContainerHigh = Color(0xFF12334C),
    surfaceContainerHighest = Color(0xFF17354E),
)

private val ProPresetsLightColors = lightColorScheme(
    primary = Color(0xFF2A6C94),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7EEFC),
    onPrimaryContainer = Color(0xFF102D40),
    secondary = Color(0xFF3D789A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5EBF8),
    onSecondaryContainer = Color(0xFF153449),
    tertiary = Color(0xFF586F85),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCE7F0),
    onTertiaryContainer = Color(0xFF223442),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    inversePrimary = Color(0xFFB9E3FF),
    background = Color(0xFFF3F7FA),
    onBackground = Color(0xFF121A21),
    surface = Color(0xFFFAFCFE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FAFC),
    surfaceContainer = Color(0xFFF1F6FA),
    surfaceContainerHigh = Color(0xFFEAF1F6),
    surfaceContainerHighest = Color(0xFFE3EBF1),
    onSurface = Color(0xFF121A21),
    inverseSurface = Color(0xFF28313A),
    inverseOnSurface = Color(0xFFF0F3F6),
    surfaceTint = Color(0xFF2A6C94),
    surfaceVariant = Color(0xFFE3EBF1),
    onSurfaceVariant = Color(0xFF455563),
    outline = Color(0xFF788A98),
    outlineVariant = Color(0xFFC5D1DA),
)

private val ProPresetsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun ProPresetsTheme(mode: AppThemeMode = AppThemeMode.DARK, content: @Composable () -> Unit) {
    val appearance = glassAppearances.firstOrNull { it.id == mode.appearanceId() } ?: glassAppearances.first()
    val dark = when (mode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        else -> true
    }
    val colors = if (!dark) ProPresetsLightColors else ProPresetsDarkColors.copy(
        background = appearance.background, surface = appearance.surface,
        surfaceVariant = appearance.surface, primary = appearance.accent,
        onPrimary = Color(0xFF080B10), onSurface = appearance.text,
        onBackground = appearance.text, onSurfaceVariant = appearance.muted,
        outline = appearance.border, primaryContainer = appearance.surface,
    )
    CompositionLocalProvider(LocalGlassAppearance provides appearance) {
    MaterialTheme(
        colorScheme = colors,
        shapes = ProPresetsShapes,
        content = content,
    )
    }
}

@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val appearance = LocalGlassAppearance.current
    val borderColor = if (selected) appearance.selectedBorder else appearance.border.copy(alpha = .55f)
    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = if (selected) 12.dp else 8.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().background(
                Brush.linearGradient(
                    listOf(
                        appearance.accent.copy(alpha = .14f),
                        appearance.surface.copy(alpha = .13f),
                        appearance.accent.copy(alpha = .09f),
                    ),
                ),
            ),
            content = content,
        )
    }
}

@Composable
internal fun GlassCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val appearance = LocalGlassAppearance.current
    val borderColor = if (selected) {
        appearance.selectedBorder
    } else {
        appearance.border.copy(alpha = .55f)
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = if (selected) 12.dp else 8.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().background(
                Brush.linearGradient(
                    listOf(
                        appearance.accent.copy(alpha = .14f),
                        appearance.surface.copy(alpha = .13f),
                        appearance.accent.copy(alpha = .09f),
                    ),
                ),
            ),
            content = content,
        )
    }
}
