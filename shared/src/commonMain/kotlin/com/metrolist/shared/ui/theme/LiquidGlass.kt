/*
 * UtaKo Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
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

private const val GLASS_SURFACE_ALPHA = 0.72f
private const val GLASS_BORDER_ALPHA = 0.45f
