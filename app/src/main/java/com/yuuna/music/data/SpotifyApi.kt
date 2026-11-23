package com.yuuna.music.data

import android.net.Uri
import com.yuuna.music.core.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class SpotifyPlaylist(val id: String, val name: String, val artwork: String?)
data class SpotifyPlayback(val track: Track?, val playing: Boolean, val progressMs: Long, val shuffle: Boolean, val repeat: RepeatMode)

class SpotifyApi(private val vault: SecureVault, private val clientId: () -> String) {
    companion object { const val REDIRECT = "com.yuuna.music://spotify/callback" }
    private val refreshMutex = Mutex()
    fun connected(): Boolean = !vault.get("refresh").isNullOrBlank()
    fun disconnect() = vault.clear()

    fun authorizationUrl(): Uri {
        require(clientId().matches(Regex("[A-Za-z0-9]{32}"))) { "Enter your Spotify client ID in Settings first." }
        val verifier = Pkce.randomToken()
        val state = Pkce.randomToken()
        vault.put("pending", JSONObject().put("verifier", verifier).put("state", state)
            .put("created", System.currentTimeMillis()).put("client", clientId()).toString())
        return Uri.parse("https://accounts.spotify.com/authorize").buildUpon()
            .appendQueryParameter("client_id", clientId()).appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT).appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", Pkce.challenge(verifier)).appendQueryParameter("state", state)
            .appendQueryParameter("scope", "user-read-private playlist-read-private playlist-read-collaborative user-read-playback-state user-modify-playback-state")
            .build()
    }

    suspend fun completeLogin(uri: Uri) {
        require(uri.scheme == "com.yuuna.music" && uri.host == "spotify" && uri.path == "/callback") { "Invalid login callback." }
        val pending = vault.get("pending")?.let { JSONObject(it) } ?: error("Login expired. Connect Spotify again.")
        require(uri.getQueryParameter("state") == pending.getString("state") &&
            System.currentTimeMillis() - pending.getLong("created") in 0..600_000 &&
            pending.getString("client") == clientId()) { "Login expired or could not be verified. Connect Spotify again." }
        vault.remove("pending")
        if (uri.getQueryParameter("error") != null) error("Spotify login was cancelled.")
        val code = uri.getQueryParameter("code") ?: error("Spotify did not return an authorization code.")
        token(FormBody.Builder().add("grant_type", "authorization_code").add("code", code)
            .add("redirect_uri", REDIRECT).add("client_id", clientId())
            .add("code_verifier", pending.getString("verifier")).build())
    }

    private suspend fun token(body: FormBody) {
        val (code, response) = musicHttpClient.send(Request.Builder().url("https://accounts.spotify.com/api/token").post(body).build())
        val obj = JSONObject(requireSuccess(code, response))
        vault.put("access", obj.getString("access_token"))
        obj.optString("refresh_token").takeIf { it.isNotBlank() }?.let { vault.put("refresh", it) }
        vault.put("expiry", (System.currentTimeMillis() + obj.getLong("expires_in") * 1000).toString())
    }
    private suspend fun accessToken(force: Boolean = false): String = refreshMutex.withLock {
        if (force || System.currentTimeMillis() >= (vault.get("expiry")?.toLongOrNull() ?: 0) - 60_000) {
            val refresh = vault.get("refresh") ?: error("Connect Spotify in Settings first.")
            token(FormBody.Builder().add("grant_type", "refresh_token").add("refresh_token", refresh).add("client_id", clientId()).build())
        }
        vault.get("access") ?: error("Connect Spotify in Settings first.")
    }
    private suspend fun api(path: String, method: String = "GET", body: JSONObject? = null): String {
        // Pagination URLs are never accepted from untrusted responses.
        require(path.startsWith("/") && !path.startsWith("//"))
        fun request(token: String) = Request.Builder().url("https://api.spotify.com/v1$path")
            .header("Authorization", "Bearer $token")
            .method(method, if (method == "GET") null else (body?.toString() ?: "").toRequestBody("application/json".toMediaType())).build()
        var result = musicHttpClient.send(request(accessToken()))
        if (result.first == 401) result = musicHttpClient.send(request(accessToken(force = true)))
        return requireSuccess(result.first, result.second)
    }

    suspend fun search(query: String): List<Track> {
        val url = "https://api.spotify.com/v1/search".toHttpUrl().newBuilder().addQueryParameter("q", query)
            .addQueryParameter("type", "track").addQueryParameter("limit", "10").build()
        val items = JSONObject(api(url.encodedPath.removePrefix("/v1") + "?" + url.encodedQuery)).getJSONObject("tracks").getJSONArray("items")
        return tracks(items)
    }
    suspend fun playlists(): List<SpotifyPlaylist> {
        val result = mutableListOf<SpotifyPlaylist>()
        var offset = 0
        do {
            val obj = JSONObject(api("/me/playlists?limit=50&offset=$offset"))
            val items = obj.getJSONArray("items")
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                result += SpotifyPlaylist(item.getString("id"), item.getString("name"), image(item.optJSONArray("images")))
            }
            offset += items.length()
        } while (!obj.isNull("next") && items.length() > 0 && offset < 1000)
        return result
    }
    suspend fun playlistTracks(id: String): List<Track> {
        require(id.matches(Regex("[A-Za-z0-9]+")))
        val result = mutableListOf<Track>()
        var offset = 0
        do {
            val obj = try { JSONObject(api("/playlists/$id/items?limit=50&offset=$offset")) }
                catch (e: ApiException) {
                    if (e.status != 404) throw e
                    JSONObject(api("/playlists/$id/tracks?limit=50&offset=$offset"))
                }
            val items = obj.getJSONArray("items")
            for (i in 0 until items.length()) {
                val wrapper = items.optJSONObject(i) ?: continue
                val item = wrapper.optJSONObject("item") ?: wrapper.optJSONObject("track") ?: continue
                if (item.optString("type") == "track" && !item.optBoolean("is_local")) parseTrack(item)?.let(result::add)
            }
            offset += items.length()
        } while (!obj.isNull("next") && items.length() > 0 && offset < 5000)
        return result.distinctBy { it.id }
    }
    suspend fun play(tracks: List<Track>, selected: Track) {
        val playable = tracks.filter { it.source == Source.SPOTIFY }.take(100)
        val index = playable.indexOfFirst { it.id == selected.id }
        require(index >= 0) { "Choose a track among the first 100 songs in this queue." }
        api("/me/player/play", "PUT", JSONObject().put("uris", JSONArray(playable.map { it.uri }))
            .put("offset", JSONObject().put("position", index)))
    }
    suspend fun pause() { api("/me/player/pause", "PUT") }
    suspend fun resume() { api("/me/player/play", "PUT") }
    suspend fun next() { api("/me/player/next", "POST") }
    suspend fun previous() { api("/me/player/previous", "POST") }
    suspend fun seek(position: Long) { api("/me/player/seek?position_ms=${position.coerceAtLeast(0)}", "PUT") }
    suspend fun setShuffle(enabled: Boolean) { api("/me/player/shuffle?state=$enabled", "PUT") }
    suspend fun setRepeat(mode: RepeatMode) {
        val state = when (mode) { RepeatMode.OFF -> "off"; RepeatMode.ALL -> "context"; RepeatMode.ONE -> "track" }
        api("/me/player/repeat?state=$state", "PUT")
    }
    suspend fun playback(): SpotifyPlayback? {
        val response = api("/me/player")
        if (response.isBlank()) return null
        val obj = JSONObject(response)
        val repeat = when (obj.optString("repeat_state")) { "track" -> RepeatMode.ONE; "context" -> RepeatMode.ALL; else -> RepeatMode.OFF }
        return SpotifyPlayback(obj.optJSONObject("item")?.let(::parseTrack), obj.optBoolean("is_playing"),
            obj.optLong("progress_ms"), obj.optBoolean("shuffle_state"), repeat)
    }
    private fun tracks(array: JSONArray) = (0 until array.length()).mapNotNull { parseTrack(array.getJSONObject(it)) }
    private fun parseTrack(obj: JSONObject): Track? {
        if (obj.optString("type", "track") != "track") return null
        val id = obj.optString("id").takeIf { it.matches(Regex("[A-Za-z0-9]{22}")) } ?: return null
        val artists = obj.optJSONArray("artists")
        val artist = if (artists == null) "Spotify" else (0 until artists.length()).joinToString(", ") { artists.getJSONObject(it).optString("name") }
        val album = obj.optJSONObject("album")
        return Track("spotify:$id", obj.optString("name"), artist, Source.SPOTIFY, "spotify:track:$id",
            obj.optLong("duration_ms"), image(album?.optJSONArray("images")), album?.optString("name").orEmpty())
    }
    private fun image(array: JSONArray?): String? = array?.optJSONObject(0)?.optString("url")?.takeIf { it.startsWith("https://") }
}
