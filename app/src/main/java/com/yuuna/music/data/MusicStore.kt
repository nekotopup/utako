package com.yuuna.music.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.yuuna.music.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class Settings(
    val theme: AppTheme = AppTheme.GLASS,
    val spotifyClientId: String = "",
    val youtubeApiKey: String = "",
    val automaticLyrics: Boolean = true,
    val dynamicIsland: Boolean = true,
)

class MusicStore(context: Context) {
    private val prefs = context.getSharedPreferences("music_library", Context.MODE_PRIVATE)
    fun settings() = Settings(
        theme = runCatching { AppTheme.valueOf(prefs.getString("theme", "GLASS")!!) }.getOrDefault(AppTheme.GLASS),
        spotifyClientId = prefs.getString("spotify_client_id", "").orEmpty(),
        youtubeApiKey = prefs.getString("youtube_api_key", "").orEmpty(),
        automaticLyrics = prefs.getBoolean("auto_lyrics", true),
        dynamicIsland = prefs.getBoolean("island", true),
    )
    fun saveSettings(value: Settings) {
        prefs.edit().putString("theme", value.theme.name).putString("spotify_client_id", value.spotifyClientId.trim())
            .putString("youtube_api_key", value.youtubeApiKey.trim()).putBoolean("auto_lyrics", value.automaticLyrics)
            .putBoolean("island", value.dynamicIsland).apply()
    }
    fun playlists(): List<Playlist> = readArray("playlists").mapNotNull { value ->
        runCatching {
            val obj = value as JSONObject
            Playlist(obj.getString("id"), obj.getString("name"), decodeTracks(obj.getJSONArray("tracks")))
        }.getOrNull()
    }
    fun savePlaylists(playlists: List<Playlist>) {
        val array = JSONArray()
        playlists.forEach { playlist ->
            array.put(JSONObject().put("id", playlist.id).put("name", playlist.name)
                .put("tracks", JSONArray().also { a -> playlist.tracks.forEach { a.put(it.toJson()) } }))
        }
        prefs.edit().putString("playlists", array.toString()).apply()
    }
    fun savedLinks(): List<Track> = runCatching { decodeTracks(JSONArray(prefs.getString("links", "[]"))) }.getOrDefault(emptyList())
    fun saveLinks(tracks: List<Track>) = saveTracks("links", tracks)
    fun recentTracks(): List<Track> = runCatching { decodeTracks(JSONArray(prefs.getString("recent", "[]"))) }.getOrDefault(emptyList())
    fun recordRecent(track: Track) = saveTracks("recent", (listOf(track) + recentTracks().filterNot { it.id == track.id }).take(30))
    fun favorites(): Set<String> = prefs.getStringSet("favorites", emptySet()).orEmpty().toSet()
    fun saveFavorites(ids: Set<String>) { prefs.edit().putStringSet("favorites", ids).apply() }
    fun customLyrics(id: String): String? = prefs.getString("lyrics_$id", null)
    fun saveLyrics(id: String, text: String) { prefs.edit().putString("lyrics_$id", text).apply() }
    private fun saveTracks(key: String, tracks: List<Track>) {
        prefs.edit().putString(key, JSONArray().also { a -> tracks.forEach { a.put(it.toJson()) } }.toString()).apply()
    }
    private fun readArray(key: String): List<Any> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]"))
        (0 until array.length()).map { array.get(it) }
    }.getOrDefault(emptyList())
}

fun Track.toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("artist", artist)
    .put("source", source.name).put("uri", uri).put("duration", durationMs).put("artwork", artwork).put("album", album)

private fun decodeTracks(array: JSONArray): List<Track> = (0 until array.length()).mapNotNull { index ->
    runCatching {
        val obj = array.getJSONObject(index)
        Track(obj.getString("id"), obj.getString("title"), obj.getString("artist"), Source.valueOf(obj.getString("source")),
            obj.getString("uri"), obj.optLong("duration"), obj.optString("artwork").takeIf { it.isNotBlank() && it != "null" },
            obj.optString("album"))
    }.getOrNull()
}

class LocalLibrary(private val context: Context) {
    suspend fun scan(): List<Track> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION)
        context.contentResolver.query(collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (cursor.moveToNext()) {
                val audioId = cursor.getLong(id)
                result += Track("local:$audioId", cursor.getString(title).orEmpty().ifBlank { "Untitled" },
                    cursor.getString(artist).orEmpty().replace("<unknown>", "Unknown artist"), Source.LOCAL,
                    ContentUris.withAppendedId(collection, audioId).toString(), cursor.getLong(duration),
                    ContentUris.withAppendedId(android.net.Uri.parse("content://media/external/audio/albumart"),
                        cursor.getLong(albumId)).toString(), cursor.getString(album).orEmpty())
            }
        }
        result
    }
}
