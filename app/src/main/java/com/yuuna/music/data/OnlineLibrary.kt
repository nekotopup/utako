package com.yuuna.music.data

import android.text.Html
import com.yuuna.music.core.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject

class OnlineLibrary {
    suspend fun youtubeSearch(query: String, apiKey: String): List<Track> {
        require(apiKey.isNotBlank()) { "Add a YouTube Data API key in Settings, or paste a YouTube Music link." }
        val url = "https://www.googleapis.com/youtube/v3/search".toHttpUrl().newBuilder()
            .addQueryParameter("part", "snippet").addQueryParameter("q", query).addQueryParameter("type", "video")
            .addQueryParameter("videoEmbeddable", "true").addQueryParameter("maxResults", "20")
            .addQueryParameter("key", apiKey).build()
        val (code, response) = musicHttpClient.send(Request.Builder().url(url).build())
        val array = JSONObject(requireSuccess(code, response)).getJSONArray("items")
        return (0 until array.length()).mapNotNull { index ->
            val item = array.getJSONObject(index)
            val id = item.getJSONObject("id").optString("videoId")
            if (ProviderLinks.youtubeVideoId(id) == null) return@mapNotNull null
            val snippet = item.getJSONObject("snippet")
            Track("youtube:$id", Html.fromHtml(snippet.getString("title"), Html.FROM_HTML_MODE_LEGACY).toString(),
                snippet.optString("channelTitle"), Source.YOUTUBE, id, artwork = "https://i.ytimg.com/vi/$id/hqdefault.jpg")
        }
    }
    suspend fun youtubeLink(input: String): Track {
        val id = ProviderLinks.youtubeVideoId(input) ?: error("Paste a valid YouTube or YouTube Music video link.")
        val url = "https://www.youtube.com/oembed".toHttpUrl().newBuilder()
            .addQueryParameter("url", "https://www.youtube.com/watch?v=$id").addQueryParameter("format", "json").build()
        val (code, response) = musicHttpClient.send(Request.Builder().url(url).build())
        val obj = if (code == 200) JSONObject(response) else JSONObject()
        return Track("youtube:$id", obj.optString("title").ifBlank { "YouTube video · $id" },
            obj.optString("author_name").ifBlank { "YouTube" }, Source.YOUTUBE, id,
            artwork = "https://i.ytimg.com/vi/$id/hqdefault.jpg")
    }
    suspend fun lyrics(track: Track): Lyrics {
        val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder().addQueryParameter("track_name", track.title)
            .addQueryParameter("artist_name", track.artist)
        if (track.album.isNotBlank()) url.addQueryParameter("album_name", track.album)
        if (track.durationMs > 0) url.addQueryParameter("duration", (track.durationMs / 1000).toString())
        val (code, response) = musicHttpClient.send(Request.Builder().url(url.build())
            .header("User-Agent", "YuunaMusic/1.0").build())
        if (code == 404) return Lyrics(emptyList(), "")
        val obj = JSONObject(requireSuccess(code, response))
        if (obj.optBoolean("instrumental")) return Lyrics(emptyList(), "", instrumental = true)
        return LrcParser.parse(obj.optString("syncedLyrics").takeUnless { it == "null" || it.isBlank() }
            ?: obj.optString("plainLyrics").takeUnless { it == "null" }.orEmpty())
    }
}
