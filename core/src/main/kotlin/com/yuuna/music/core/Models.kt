package com.yuuna.music.core

import java.util.UUID
import kotlin.random.Random

enum class Source(val label: String) { LOCAL("Local"), YOUTUBE("YouTube"), SPOTIFY("Spotify") }
enum class AppTheme(val label: String) { DARK("Dark"), LIGHT("Light"), GLASS("Liquid glass") }
enum class RepeatMode { OFF, ALL, ONE }

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val source: Source,
    val uri: String,
    val durationMs: Long = 0,
    val artwork: String? = null,
    val album: String = "",
)

data class Playlist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val tracks: List<Track> = emptyList(),
) {
    val source: Source? get() = tracks.firstOrNull()?.source
    fun adding(track: Track): Playlist {
        require(source == null || source == track.source) {
            "This playlist uses ${source?.label}. Create a ${track.source.label} playlist for this track."
        }
        return if (tracks.any { it.id == track.id }) this else copy(tracks = tracks + track)
    }
    fun removing(trackId: String) = copy(tracks = tracks.filterNot { it.id == trackId })
}

fun shuffleKeepingCurrent(tracks: List<Track>, currentId: String, random: Random = Random.Default): List<Track> {
    val current = tracks.firstOrNull { it.id == currentId } ?: return tracks.shuffled(random)
    return listOf(current) + tracks.filterNot { it.id == currentId }.shuffled(random)
}

fun formatDuration(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
