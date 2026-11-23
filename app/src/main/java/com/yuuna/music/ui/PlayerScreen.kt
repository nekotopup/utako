package com.yuuna.music.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.yuuna.music.*
import com.yuuna.music.core.*
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(state: PlaybackState, lyricsState: LyricsState, favorite: Boolean, onToggle: () -> Unit,
    onNext: () -> Unit, onPrevious: () -> Unit, onShuffle: () -> Unit, onRepeat: () -> Unit,
    onSeek: (Long) -> Unit, onFavorite: () -> Unit, onEditLyrics: () -> Unit,
    onPlayQueued: (Track) -> Unit, onExternal: () -> Unit, onMore: (Track) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val track = state.track ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Eyebrow("NOW PLAYING  /  ${track.source.label}")
        Spacer(Modifier.height(18.dp))
        if (tab == 0 && track.source != Source.YOUTUBE) {
            Cover(track, Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f), 30.dp)
            Spacer(Modifier.height(25.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(track.title, fontFamily = FontFamily.Serif, fontSize = 27.sp, lineHeight = 33.sp)
                Spacer(Modifier.height(5.dp))
                Text(track.artist, color = yuunaColors.muted, fontSize = 13.sp)
            }
            IconButton(onFavorite) { Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (favorite) "Remove favorite" else "Add favorite", tint = yuunaColors.accent) }
            IconButton({ onMore(track) }) { Icon(Icons.Rounded.MoreHoriz, "Track options") }
        }
        Spacer(Modifier.height(14.dp))
        var scrubbing by remember(track.id) { mutableStateOf<Float?>(null) }
        val duration = state.durationMs.coerceAtLeast(1).toFloat()
        Slider(value = scrubbing ?: state.positionMs.toFloat().coerceIn(0f, duration),
            onValueChange = { scrubbing = it }, onValueChangeFinished = { scrubbing?.let { onSeek(it.toLong()) }; scrubbing = null },
            valueRange = 0f..duration, enabled = state.durationMs > 0, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(scrubbing?.toLong() ?: state.positionMs), color = yuunaColors.muted, fontSize = 10.sp)
            Text(formatDuration(state.durationMs), color = yuunaColors.muted, fontSize = 10.sp)
        }
        Spacer(Modifier.height(17.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onShuffle) { Icon(Icons.Rounded.Shuffle, if (state.shuffle) "Disable shuffle" else "Enable shuffle", tint = if (state.shuffle) yuunaColors.accent else yuunaColors.muted) }
            IconButton(onPrevious, Modifier.size(48.dp)) { Icon(Icons.Rounded.SkipPrevious, "Previous track", Modifier.size(30.dp)) }
            FilledIconButton(onToggle, Modifier.size(68.dp), shape = CircleShape) {
                Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.playing) "Pause" else "Play", Modifier.size(37.dp))
            }
            IconButton(onNext, Modifier.size(48.dp)) { Icon(Icons.Rounded.SkipNext, "Next track", Modifier.size(30.dp)) }
            IconButton(onRepeat) { Icon(if (state.repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                "Repeat: ${state.repeat.name.lowercase()}", tint = if (state.repeat == RepeatMode.OFF) yuunaColors.muted else yuunaColors.accent) }
        }
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(tab == 0, { tab = 0 }, label = { Text("Song", fontSize = 12.sp) })
            FilterChip(tab == 1, { tab = 1 }, label = { Text("Lyrics", fontSize = 12.sp) })
            FilterChip(tab == 2, { tab = 2 }, label = { Text("Queue", fontSize = 12.sp) })
        }
        Spacer(Modifier.height(12.dp))
        when (tab) {
            1 -> LyricsPanel(state, lyricsState, onSeek, onEditLyrics)
            2 -> {
                Eyebrow("${state.queue.size} TRACKS IN QUEUE")
                Spacer(Modifier.height(12.dp))
                state.queue.forEach { queued ->
                    TrackRow(queued, queued.id == track.id, false, { onPlayQueued(queued) }, { onMore(queued) })
                }
            }
        }
        if (track.source != Source.LOCAL) TextButton(onExternal) {
            Text("Open in ${if (track.source == Source.YOUTUBE) "YouTube Music" else "Spotify"}", fontSize = 12.sp)
            Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.OpenInNew, null, Modifier.size(15.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}
@Composable
private fun LyricsPanel(playback: PlaybackState, state: LyricsState, onSeek: (Long) -> Unit, onEdit: () -> Unit) {
    val lyrics = state.lyrics
    val scroll = androidx.compose.foundation.lazy.rememberLazyListState()
    val active = lyrics?.activeLine(playback.positionMs) ?: -1
    LaunchedEffect(active) {
        if (active >= 0 && !scroll.isScrollInProgress) scroll.animateScrollToItem((active - 1).coerceAtLeast(0))
    }
    if (state.loading) {
        CircularProgressIndicator(Modifier.padding(30.dp).size(26.dp), color = yuunaColors.accent)
    } else if (lyrics?.instrumental == true) {
        EmptyState("Just the music.", "This track is instrumental.", Icons.Rounded.GraphicEq)
    } else if (lyrics == null || lyrics.plain.isBlank()) {
        EmptyState("Words belong here.", "No lyrics found. Import an LRC file for synced lyrics, or paste the words yourself.",
            Icons.Rounded.Lyrics, { ActionButton("Add lyrics", Icons.Rounded.Add, onEdit) })
    } else {
        if (lyrics.synced) {
            LazyColumn(Modifier.fillMaxWidth().height(330.dp), state = scroll, contentPadding = PaddingValues(vertical = 36.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)) {
                itemsIndexed(lyrics.lines) { index, line ->
                    Text(line.text.ifBlank { "♪" }, Modifier.fillMaxWidth().clickable { onSeek(line.timeMs) },
                        fontSize = if (index == active) 26.sp else 22.sp, lineHeight = 33.sp,
                        fontWeight = if (index == active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (index == active) yuunaColors.accent else yuunaColors.muted.copy(alpha = .7f))
                }
            }
        } else Text(lyrics.plain, Modifier.fillMaxWidth().padding(vertical = 22.dp), fontSize = 21.sp, lineHeight = 34.sp, color = yuunaColors.text)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (lyrics.synced) "Synced lyrics · tap a line to seek" else "Lyrics", Modifier.weight(1f), color = yuunaColors.muted, fontSize = 10.sp)
            TextButton(onEdit) { Text("Edit", fontSize = 12.sp) }
        }
    }
}
