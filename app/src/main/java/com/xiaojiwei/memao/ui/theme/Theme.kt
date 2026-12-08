package com.xiaojiwei.memao.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.xiaojiwei.memao.model.ThemePalette

@OptIn(ExperimentalMaterial3Api::class)
private val MemaoRippleConfiguration = RippleDefaults.RippleAlpha.let { defaults ->
    RippleConfiguration(rippleAlpha = RippleAlpha(
        draggedAlpha = defaults.draggedAlpha,
        focusedAlpha = defaults.focusedAlpha,
        hoveredAlpha = defaults.hoveredAlpha,
        pressedAlpha = 0f,
    ))
}

/** Material supplies text/selection primitives; visible components use Memao's own styling. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemaoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.DEFAULT,
    content: @Composable () -> Unit,
) {
    val c = memaoColors(darkTheme, palette)
    val scheme = if (darkTheme) darkColorScheme(
        primary = c.ink, onPrimary = c.background, secondary = c.secondary,
        background = c.background, onBackground = c.ink, surface = c.background,
        onSurface = c.ink, surfaceVariant = c.soft, onSurfaceVariant = c.secondary,
        outline = c.divider, error = c.danger,
    ) else lightColorScheme(
        primary = c.ink, onPrimary = c.background, secondary = c.secondary,
        background = c.background, onBackground = c.ink, surface = c.background,
        onSurface = c.ink, surfaceVariant = c.soft, onSurfaceVariant = c.secondary,
        outline = c.divider, error = c.danger,
    )
    CompositionLocalProvider(
        LocalMemaoColors provides c,
        LocalRippleConfiguration provides MemaoRippleConfiguration,
    ) {
        MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
    }
}
