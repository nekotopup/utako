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
 * Liquid Glass (beta) draws translucent white surfaces over a dark ambient backdrop.
 * ponytail: no true backdrop blur — Compose cannot sample the layer behind a composable.
 * Upgrade to a RenderEffect backdrop pass if Android exposes one.
 */
@Composable
@ReadOnlyComposable
fun glassSurfaceColor(): Color =
    if (glassActive()) {
        GlassSurface
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

@Composable
@ReadOnlyComposable
fun glassBorderColor(): Color =
    if (glassActive()) {
        GlassBorder
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }

@Composable
@ReadOnlyComposable
fun glassSurfaceColorHigh(): Color =
    if (glassActive()) {
        GlassSurfaceHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

/** True when the Liquid Glass beta toggle is on and the device can blur. */
@Composable
@ReadOnlyComposable
fun glassActive(): Boolean = Settings.shared.liquidGlass && supportsNativeBlur()

/**
 * Ambient backdrop for the Liquid Glass look: the near-black base plus two soft
 * radial glows (violet upper-left, teal lower-right).
 * Returns [modifier] unchanged when the toggle is off or blur is unsupported.
 */
@Composable
@ReadOnlyComposable
fun Modifier.glassAmbientBackground(): Modifier {
    if (!glassActive()) return this
    return drawBehind {
        drawRect(GlassBackground)
        val reach = maxOf(size.width, size.height) * 0.85f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(GlassGlowViolet, Color.Transparent),
                center = Offset(size.width * 0.10f, size.height * -0.10f),
                radius = reach,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(GlassGlowTeal, Color.Transparent),
                center = Offset(size.width * 1.05f, size.height * 1.05f),
                radius = reach * 0.9f,
            ),
        )
    }
}

/** Cool violet highlight used for emphasised glass text and accents. */
val GlassAccent = Color(0xFFC5B9F3)

/** Near-black base the glass glows sit on. */
val GlassBackground = Color(0xFF090B12)

// White over the backdrop, matching the reference surface and border tokens.
private val GlassSurface = Color.White.copy(alpha = 0.047f)
private val GlassSurfaceHigh = Color.White.copy(alpha = 0.075f)
private val GlassBorder = Color.White.copy(alpha = 0.13f)

private val GlassGlowViolet = Color(0xFF5755D9).copy(alpha = 0.26f)
private val GlassGlowTeal = Color(0xFF479DBD).copy(alpha = 0.17f)
