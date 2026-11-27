package com.metrolist.shared.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.utils.supportsNativeBlur

// Warm umber backdrop + coral accent (preview-homepage.jpg)
val LiquidGlassUmberTop = Color(0xFF2A1B15)
val LiquidGlassUmberMid = Color(0xFF3A241C)
val LiquidGlassUmberBottom = Color(0xFF15100E)
val LiquidGlassCoral = Color(0xFFE0795A)

const val GLASS_SURFACE_ALPHA = 0.62f
const val GLASS_BORDER_ALPHA = 0.20f
const val GLASS_GLOW_ALPHA = 0.16f
const val GLASS_FILL_ALPHA = 0.08f
const val GLASS_RIM_ALPHA = 0.28f
const val GLASS_RIM_SOFT_ALPHA = 0.12f
const val GLASS_RIM_WIDTH_DP = 1.5f
const val GLASS_RIM_SOFT_WIDTH_DP = 5f

/** True only when the toggle is on AND the platform can blur natively. */
@Composable
@ReadOnlyComposable
fun liquidGlassActive(): Boolean = Settings.shared.liquidGlass && supportsNativeBlur()

/**
 * ponytail: the surfaces here are translucent but not truly blurred; real backdrop blur behind
 * glass panels comes later (nativeBlurCompat / progressive blur) if the preview demands it.
 */

/** Dark scheme override: warm umber surfaces + coral accent, other slots inherited from [base]. */
fun warmDarkLiquidGlassColorScheme(base: ColorScheme): ColorScheme =
    base.copy(
        background = LiquidGlassUmberBottom,
        surface = LiquidGlassUmberMid,
        surfaceContainerLowest = LiquidGlassUmberBottom,
        surfaceContainerLow = LiquidGlassUmberTop,
        surfaceContainer = LiquidGlassUmberTop,
        surfaceContainerHigh = LiquidGlassUmberMid,
        surfaceContainerHighest = LiquidGlassUmberMid,
        primary = LiquidGlassCoral,
        onPrimary = Color(0xFF1A0E0A),
        // Checked chips and the nav indicator use primaryContainer, so it needs its own foreground.
        primaryContainer = LiquidGlassCoral.copy(alpha = 0.30f),
        onPrimaryContainer = Color(0xFFFFD9CC),
        onBackground = Color.White.copy(alpha = 0.95f),
        onSurface = Color.White.copy(alpha = 0.95f),
        onSurfaceVariant = Color.White.copy(alpha = 0.60f),
    )

/** Translucent dark glass pill / panel fill. */
@Composable
@ReadOnlyComposable
fun glassSurfaceColor(): Color = MaterialTheme.colorScheme.surface.copy(alpha = GLASS_SURFACE_ALPHA)

/** Hairline glass border. */
@Composable
@ReadOnlyComposable
fun glassBorderColor(): Color = Color.White.copy(alpha = GLASS_BORDER_ALPHA)

/**
 * White rim glow along the shape's edge: a soft wide pass plus a crisp hairline pass.
 * No-op when Liquid Glass is inactive.
 */
@Composable
fun Modifier.liquidGlassRimGlow(shape: Shape): Modifier {
    if (!liquidGlassActive()) return this
    return drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        val glowBrush =
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = GLASS_RIM_ALPHA),
                    Color.White.copy(alpha = GLASS_RIM_SOFT_ALPHA),
                ),
            )
        // ponytail: a centered stroke clips half its width at the edge; the wide pass keeps the
        // halo readable. Switch to an inset path stroke if it ever looks heavy.
        drawOutline(outline, color = Color.White.copy(alpha = GLASS_FILL_ALPHA))
        drawOutline(outline, brush = glowBrush, alpha = 0.85f, style = Stroke(GLASS_RIM_SOFT_WIDTH_DP.dp.toPx()))
        drawOutline(outline, brush = glowBrush, style = Stroke(GLASS_RIM_WIDTH_DP.dp.toPx()))
    }
}

/** Warm umber gradient backdrop + two coral glows. No-op when inactive. */
@Composable
@ReadOnlyComposable
fun Modifier.liquidGlassAmbientBackground(): Modifier {
    if (!liquidGlassActive()) return this
    return drawBehind {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(LiquidGlassUmberTop, LiquidGlassUmberMid, LiquidGlassUmberBottom),
            ),
        )
        val reach = maxOf(size.width, size.height) * 0.85f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(LiquidGlassCoral.copy(alpha = GLASS_GLOW_ALPHA), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * -0.05f),
                radius = reach,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(LiquidGlassCoral.copy(alpha = GLASS_GLOW_ALPHA * 0.75f), Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.78f),
                radius = reach,
            ),
        )
    }
}
