package com.yuuna.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.yuuna.music.core.AppTheme

data class YuunaColors(
    val background: Color, val surface: Color, val border: Color,
    val text: Color, val muted: Color, val accent: Color, val green: Color,
    val glass: Boolean,
)
val LocalYuunaColors = staticCompositionLocalOf {
    YuunaColors(Color(0xFF090B12), Color(0xFF181A24), Color(0xFF343541),
        Color(0xFFF1F2F7), Color(0xFFA4A9BC), Color(0xFFC5B9F3), Color(0xFF7ED7B0), true)
}
val yuunaColors: YuunaColors @Composable @ReadOnlyComposable get() = LocalYuunaColors.current

@Composable
fun YuunaTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val colors = when (theme) {
        AppTheme.GLASS -> YuunaColors(Color(0xFF090B12), Color.White.copy(alpha = .055f), Color.White.copy(alpha = .14f),
            Color(0xFFF1F2F7), Color(0xFFA4A9BC), Color(0xFFC5B9F3), Color(0xFF7ED7B0), true)
        AppTheme.DARK -> YuunaColors(Color(0xFF0E1016), Color(0xFF1A1D26), Color(0xFF30333E),
            Color(0xFFF1F2F7), Color(0xFF989FB2), Color(0xFFC5B9F3), Color(0xFF7ED7B0), false)
        AppTheme.LIGHT -> YuunaColors(Color(0xFFF5F3EE), Color(0xFFFFFEFA), Color(0xFFDCDDD5),
            Color(0xFF23251F), Color(0xFF62665E), Color(0xFF5B6751), Color(0xFF338260), false)
    }
    val scheme = if (theme == AppTheme.LIGHT) lightColorScheme(
        primary = colors.accent, onPrimary = Color.White, background = colors.background,
        onBackground = colors.text, surface = colors.surface, onSurface = colors.text,
        surfaceVariant = Color(0xFFEEEEE7), onSurfaceVariant = colors.muted, outline = colors.border,
    ) else darkColorScheme(
        primary = colors.accent, onPrimary = Color(0xFF171520), background = colors.background,
        onBackground = colors.text, surface = Color(0xFF181B27), onSurface = colors.text,
        surfaceVariant = Color(0xFF222537), onSurfaceVariant = colors.muted, outline = colors.border,
    )
    CompositionLocalProvider(LocalYuunaColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    val colors = yuunaColors
    Canvas(modifier.fillMaxSize().background(colors.background)) {
        if (colors.glass) {
            drawRect(Brush.radialGradient(listOf(Color(0xFF5755D9).copy(alpha = .29f), Color.Transparent),
                center = Offset(size.width * .08f, size.height * .12f), radius = size.width * 1.0f))
            drawRect(Brush.radialGradient(listOf(Color(0xFF479DBD).copy(alpha = .2f), Color.Transparent),
                center = Offset(size.width, size.height * .8f), radius = size.width * 1.1f))
        }
    }
}
