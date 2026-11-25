/*
 * UtaKo Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.utils.supportsNativeBlur

/**
 * Liquid Glass uses a translucent surface tint over the app background.
 * ponytail: no true backdrop blur — Compose cannot sample the layer behind a
 * composable. Upgrade to a RenderEffect backdrop pass if Android exposes one.
 */
@Composable
@ReadOnlyComposable
fun glassSurfaceColor(): Color {
    val base = MaterialTheme.colorScheme.surfaceContainer
    return if (Settings.shared.liquidGlass && supportsNativeBlur()) {
        base.copy(alpha = GLASS_SURFACE_ALPHA)
    } else {
        base
    }
}

@Composable
@ReadOnlyComposable
fun glassBorderColor(): Color {
    val base = MaterialTheme.colorScheme.outline
    return if (Settings.shared.liquidGlass && supportsNativeBlur()) {
        base.copy(alpha = GLASS_BORDER_ALPHA)
    } else {
        base.copy(alpha = 0.25f)
    }
}

@Composable
@ReadOnlyComposable
fun glassSurfaceColorHigh(): Color {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    return if (Settings.shared.liquidGlass && supportsNativeBlur()) {
        base.copy(alpha = GLASS_SURFACE_ALPHA)
    } else {
        base
    }
}

/** True when the Liquid Glass toggle is on and the device can blur. */
@Composable
@ReadOnlyComposable
fun glassActive(): Boolean = Settings.shared.liquidGlass && supportsNativeBlur()

/**
 * Ambient backdrop for the Liquid Glass look: the theme surface plus two soft
 * radial glows (primary and secondary tint) bleeding in from opposite corners.
 * Returns [modifier] unchanged when the toggle is off or blur is unsupported.
 */
@Composable
@ReadOnlyComposable
fun Modifier.glassAmbientBackground(): Modifier {
    if (!glassActive()) return this
    val glowA = MaterialTheme.colorScheme.primary
    val glowB = MaterialTheme.colorScheme.secondary
    val base = MaterialTheme.colorScheme.surface
    return drawBehind {
        drawRect(base)
        val reach = maxOf(size.width, size.height) * 0.85f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(glowA.copy(alpha = GLASS_GLOW_ALPHA), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * -0.05f),
                radius = reach,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(glowB.copy(alpha = GLASS_GLOW_ALPHA), Color.Transparent),
                center = Offset(size.width * 1.02f, size.height * 1.02f),
                radius = reach * 0.9f,
            ),
        )
    }
}

private const val GLASS_SURFACE_ALPHA = 0.60f
private const val GLASS_BORDER_ALPHA = 0.30f
private const val GLASS_GLOW_ALPHA = 0.18f
