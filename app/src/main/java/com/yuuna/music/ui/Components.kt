package com.yuuna.music.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import com.yuuna.music.PlaybackState
import com.yuuna.music.core.*

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = yuunaColors
    Surface(modifier, shape = RoundedCornerShape(if (colors.glass) 28.dp else 20.dp),
        color = colors.surface, contentColor = colors.text, border = BorderStroke(1.dp, colors.border)) {
        Column(Modifier.padding(22.dp), content = content)
    }
}
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, fontSize = 10.sp, fontWeight = FontWeight.Bold,
        letterSpacing = 1.7.sp, color = yuunaColors.muted)
}
@Composable
fun StarMark(modifier: Modifier = Modifier) {
    val color = yuunaColors.accent
    Canvas(modifier.size(30.dp)) {
        val cx = size.width / 2; val cy = size.height / 2
        val path = Path().apply {
            moveTo(cx, 0f); lineTo(cx * 1.22f, cy * .78f); lineTo(size.width, cy)
            lineTo(cx * 1.22f, cy * 1.22f); lineTo(cx, size.height); lineTo(cx * .78f, cy * 1.22f)
            lineTo(0f, cy); lineTo(cx * .78f, cy * .78f); close()
        }
        drawPath(path, color)
    }
}
@Composable
fun Cover(track: Track?, modifier: Modifier = Modifier, radius: Dp = 16.dp) {
    val colors = yuunaColors
    Box(modifier.clip(RoundedCornerShape(radius)).background(
        Brush.linearGradient(listOf(colors.accent.copy(alpha = .22f), colors.green.copy(alpha = .12f)))),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.size(28.dp), tint = colors.accent)
        if (!track?.artwork.isNullOrBlank()) AsyncImage(
            model = track?.artwork, contentDescription = track?.let { "Artwork for ${it.title}" },
            modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    }
}
@Composable
fun TrackRow(track: Track, active: Boolean, favorite: Boolean, onPlay: () -> Unit, onMore: () -> Unit) {
    val colors = yuunaColors
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onPlay).padding(vertical = 9.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Cover(track, Modifier.size(52.dp), 13.dp)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (active) colors.accent else colors.text,
                fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.muted, fontSize = 12.sp)
        }
        if (favorite) Icon(Icons.Rounded.Favorite, "Favorite", Modifier.size(14.dp), tint = colors.accent)
        IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreHoriz, "Track options", tint = colors.muted) }
    }
}
@Composable
fun SourceIcon(source: Source, modifier: Modifier = Modifier) {
    Icon(when (source) { Source.LOCAL -> Icons.Rounded.LibraryMusic; Source.YOUTUBE -> Icons.Rounded.SmartDisplay; Source.SPOTIFY -> Icons.Rounded.GraphicEq },
        source.label, modifier, tint = when (source) { Source.SPOTIFY -> yuunaColors.green; Source.YOUTUBE -> Color(0xFFEE8F99); Source.LOCAL -> yuunaColors.accent })
}
@Composable
fun ActionButton(text: String, icon: ImageVector? = null, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = CircleShape) {
        if (icon != null) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
@Composable
fun EmptyState(title: String, detail: String, icon: ImageVector = Icons.Rounded.MusicNote, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(38.dp), tint = yuunaColors.accent)
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 23.sp, fontFamily = FontFamily.Serif)
        Spacer(Modifier.height(8.dp))
        Text(detail, color = yuunaColors.muted, fontSize = 13.sp, lineHeight = 21.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(18.dp)); action() }
    }
}
@Composable
fun DynamicIsland(state: PlaybackState, onExpand: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    val colors = yuunaColors
    Surface(modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 8.dp),
        shape = CircleShape, color = Color(0xFF080A10), contentColor = Color(0xFFF1F2F7),
        border = BorderStroke(1.dp, Color.White.copy(alpha = .16f)), shadowElevation = 12.dp) {
        Row(Modifier.clickable(onClick = onExpand).padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Cover(state.track, Modifier.size(38.dp), 20.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(state.track?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(state.track?.artist.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp, color = Color(0xFFA4A9BC))
            }
            Waveform(state.playing, colors.accent)
            IconButton(onClick = onToggle, modifier = Modifier.size(48.dp)) { Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.playing) "Pause" else "Play") }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) { Icon(Icons.Rounded.SkipNext, "Next track") }
        }
    }
}
@Composable
private fun Waveform(playing: Boolean, color: Color) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val height by transition.animateFloat(.35f, 1f, infiniteRepeatable(tween(620), androidx.compose.animation.core.RepeatMode.Reverse), label = "waveHeight")
    Row(Modifier.height(22.dp).width(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(4) { i ->
            val scale = if (playing) ((height + i * .2f) % .8f + .2f) else .2f
            Box(Modifier.width(2.dp).height((22 * scale).dp).clip(CircleShape).background(color))
        }
    }
}
