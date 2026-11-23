package com.yuuna.music

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.yuuna.music.core.*
import com.yuuna.music.data.*
import com.yuuna.music.playback.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class LibraryState(
    val settings: Settings = Settings(),
    val local: List<Track> = emptyList(),
    val savedLinks: List<Track> = emptyList(),
    val recent: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val results: List<Track> = emptyList(),
    val spotifyPlaylists: List<SpotifyPlaylist> = emptyList(),
    val connected: Boolean = false,
    val busy: Boolean = false,
    val scanning: Boolean = false,
    val message: String? = null,
)
data class PlaybackState(
    val track: Track? = null,
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val queue: List<Track> = emptyList(),
    val ready: Boolean = false,
)
data class LyricsState(val trackId: String? = null, val lyrics: Lyrics? = null, val loading: Boolean = false)

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class MusicViewModel(application: Application) : AndroidViewModel(application), YouTubeController.Events {
    private val app = application as MusicApplication
    private val store = app.store
    private val _library = MutableStateFlow(LibraryState(settings = store.settings(), savedLinks = store.savedLinks(),
        recent = store.recentTracks(), playlists = store.playlists(), favorites = store.favorites(), connected = app.spotify.connected()))
    val library: StateFlow<LibraryState> = _library.asStateFlow()
    private val _playback = MutableStateFlow(PlaybackState())
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()
    private val _lyrics = MutableStateFlow(LyricsState())
    val lyrics: StateFlow<LyricsState> = _lyrics.asStateFlow()
    private var controller: MediaController? = null
    private val controllerFuture = MediaController.Builder(app, SessionToken(app, ComponentName(app, LocalPlaybackService::class.java))).buildAsync()
    private var youtube: YouTubeController? = null
    private var foreground = true
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var unshuffledQueue: List<Track> = emptyList()
    private var playbackGeneration = 0L
    private var spotifyFailures = 0
    private var spotifySyncTime = android.os.SystemClock.elapsedRealtime()
    private var spotifyPositionAtSync = 0L
    private val lyricsCache = mutableMapOf<String, Lyrics>()

    init {
        controllerFuture.addListener({
            runCatching { controllerFuture.get() }.onSuccess { player ->
                controller = player
                player.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = syncLocal()
                    override fun onPlayerError(error: PlaybackException) { message("Cannot play this file. It may be missing or unsupported.") }
                })
                _playback.update { it.copy(ready = true) }
                syncLocal()
            }.onFailure { message("The local player could not connect. Restart the app.") }
        }, ContextCompat.getMainExecutor(app))
        viewModelScope.launch {
            while (isActive) {
                if (_playback.value.track?.source == Source.LOCAL) syncLocal()
                if (_playback.value.track?.source == Source.SPOTIFY && _playback.value.playing) {
                    val position = spotifyPositionAtSync + android.os.SystemClock.elapsedRealtime() - spotifySyncTime
                    _playback.update { it.copy(positionMs = position.coerceIn(0, it.durationMs.coerceAtLeast(0))) }
                }
                delay(500)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                if (foreground && _playback.value.track?.source == Source.SPOTIFY && app.spotify.connected()) {
                    try {
                        app.spotify.playback()?.let { remote ->
                            if (playback.value.track?.source != Source.SPOTIFY) return@let
                            spotifySyncTime = android.os.SystemClock.elapsedRealtime()
                            spotifyPositionAtSync = remote.progressMs
                            _playback.update { it.copy(track = remote.track ?: it.track, playing = remote.playing,
                                positionMs = remote.progressMs, durationMs = remote.track?.durationMs ?: it.durationMs,
                                shuffle = remote.shuffle, repeat = remote.repeat) }
                            remote.track?.let(::trackChanged)
                        }
                        spotifyFailures = 0
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) {
                        if (++spotifyFailures == 1) message(e.message ?: "Spotify connection interrupted.")
                    }
                }
                delay(3000)
            }
        }
    }
    fun message(text: String) { _library.update { it.copy(message = text) } }
    fun clearMessage() { _library.update { it.copy(message = null) } }
    fun saveSettings(settings: Settings) {
        if (settings.spotifyClientId.trim() != library.value.settings.spotifyClientId) {
            app.spotify.disconnect()
            _library.update { it.copy(connected = false, spotifyPlaylists = emptyList()) }
        }
        store.saveSettings(settings)
        _library.update { it.copy(settings = store.settings()) }
        if (!settings.automaticLyrics) lyricsJob?.cancel()
        playback.value.track?.let(::loadLyrics)
    }
    fun scanLocal() {
        if (_library.value.scanning) return
        viewModelScope.launch {
            _library.update { it.copy(scanning = true) }
            try {
                val tracks = app.localLibrary.scan()
                _library.update { it.copy(local = tracks) }
                if (tracks.isEmpty()) message("No music found. Add audio files to your phone’s Music folder and refresh.")
            } catch (e: SecurityException) { message("Allow audio access to find local music.") }
            catch (e: Exception) { message("Could not scan music: ${e.message}") }
            finally { _library.update { it.copy(scanning = false) } }
        }
    }
    fun search(source: Source, query: String) {
        searchJob?.cancel()
        _library.update { it.copy(results = emptyList(), busy = false) }
        if (query.isBlank() || source == Source.LOCAL) return
        searchJob = viewModelScope.launch {
            delay(650)
            _library.update { it.copy(busy = true) }
            try {
                val results = when (source) {
                    Source.YOUTUBE -> app.onlineLibrary.youtubeSearch(query, library.value.settings.youtubeApiKey)
                    Source.SPOTIFY -> app.spotify.search(query)
                    Source.LOCAL -> emptyList()
                }
                _library.update { it.copy(results = results) }
                if (results.isEmpty()) message("No tracks found. Try a different search.")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message(e.message ?: "Search failed. Check your connection.") }
            finally { _library.update { it.copy(busy = false) } }
        }
    }
    fun addYoutubeLink(input: String) = task {
        val track = app.onlineLibrary.youtubeLink(input)
        val links = (listOf(track) + library.value.savedLinks).distinctBy { it.id }
        store.saveLinks(links)
        _library.update { it.copy(savedLinks = links) }
        message("Added ${track.title}")
    }
    fun addSpotifyLink(input: String, title: String, artist: String) {
        val id = ProviderLinks.spotifyTrackId(input) ?: return message("Paste a valid Spotify track link.")
        val track = Track("spotify:$id", title.trim().ifBlank { "Spotify track" }, artist.trim().ifBlank { "Spotify" },
            Source.SPOTIFY, "spotify:track:$id")
        val links = (listOf(track) + library.value.savedLinks).distinctBy { it.id }
        store.saveLinks(links)
        _library.update { it.copy(savedLinks = links) }
        message("Spotify link saved")
    }
    fun customLyrics(trackId: String): String? = store.customLyrics(trackId)
    fun removeYoutubeLink(track: Track) {
        val links = library.value.savedLinks.filterNot { it.id == track.id }
        store.saveLinks(links)
        _library.update { it.copy(savedLinks = links) }
    }
    fun authorizationUrl(): Uri? = runCatching { app.spotify.authorizationUrl() }
        .onFailure { message(it.message ?: "Could not start Spotify login.") }.getOrNull()
    fun spotifyCallback(uri: Uri) = task {
        app.spotify.completeLogin(uri)
        _library.update { it.copy(connected = true) }
        message("Spotify connected. Open Spotify and start a song to activate a playback device.")
        refreshSpotifyPlaylists()
    }
    fun disconnectSpotify() {
        app.spotify.disconnect()
        _library.update { it.copy(connected = false, spotifyPlaylists = emptyList(), results = emptyList()) }
        if (playback.value.track?.source == Source.SPOTIFY) _playback.update { it.copy(track = null, playing = false) }
    }
    fun refreshSpotifyPlaylists() = task {
        val playlists = app.spotify.playlists()
        _library.update { it.copy(spotifyPlaylists = playlists) }
    }
    fun importSpotifyPlaylist(playlist: SpotifyPlaylist) = task {
        val tracks = app.spotify.playlistTracks(playlist.id)
        savePlaylists((library.value.playlists.filterNot { it.id == "spotify-playlist:${playlist.id}" } +
            Playlist("spotify-playlist:${playlist.id}", playlist.name, tracks)))
        message("Imported ${tracks.size} tracks from ${playlist.name}.")
    }
    fun createPlaylist(name: String) {
        val clean = name.trim().take(80)
        if (clean.isNotBlank()) savePlaylists(library.value.playlists + Playlist(name = clean))
    }
    fun renamePlaylist(id: String, name: String) {
        if (name.isBlank()) return
        savePlaylists(library.value.playlists.map { if (it.id == id) it.copy(name = name.trim().take(80)) else it })
    }
    fun deletePlaylist(id: String) = savePlaylists(library.value.playlists.filterNot { it.id == id })
    fun addToPlaylist(id: String, track: Track) {
        runCatching { savePlaylists(library.value.playlists.map { if (it.id == id) it.adding(track) else it }) }
            .onSuccess { message("Added to playlist") }.onFailure { message(it.message.orEmpty()) }
    }
    fun removeFromPlaylist(id: String, trackId: String) =
        savePlaylists(library.value.playlists.map { if (it.id == id) it.removing(trackId) else it })
    private fun savePlaylists(playlists: List<Playlist>) {
        store.savePlaylists(playlists)
        _library.update { it.copy(playlists = playlists) }
    }
    fun toggleFavorite(track: Track) {
        val ids = library.value.favorites.toMutableSet()
        if (!ids.add(track.id)) ids.remove(track.id)
        else if (track.source != Source.LOCAL && library.value.savedLinks.none { it.id == track.id }) {
            val links = listOf(track) + library.value.savedLinks
            store.saveLinks(links)
            _library.update { it.copy(savedLinks = links) }
        }
        store.saveFavorites(ids)
        _library.update { it.copy(favorites = ids) }
    }

    fun play(track: Track, tracks: List<Track> = listOf(track)) {
        val requestGeneration = ++playbackGeneration
        val queue = tracks.filter { it.source == track.source }.distinctBy { it.id }.ifEmpty { listOf(track) }
        when (track.source) {
            Source.LOCAL -> {
                val player = controller ?: return message("The player is still connecting. Try again in a moment.")
                youtube?.pause()
                pauseSpotifyWhenSwitching()
                unshuffledQueue = queue
                player.setMediaItems(queue.map(::mediaItem), queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0), 0)
                player.shuffleModeEnabled = playback.value.shuffle
                player.repeatMode = playback.value.repeat.toPlayerRepeat()
                _playback.update { it.copy(track = track, queue = queue, positionMs = 0, durationMs = track.durationMs) }
                player.prepare()
                player.play()
            }
            Source.YOUTUBE -> {
                controller?.pause()
                pauseSpotifyWhenSwitching()
                unshuffledQueue = queue
                val ordered = if (playback.value.shuffle) shuffleKeepingCurrent(queue, track.id) else queue
                _playback.update { it.copy(track = track, queue = ordered, playing = false, positionMs = 0, durationMs = 0) }
                youtube?.load(track.uri)
            }
            Source.SPOTIFY -> {
                if (!app.spotify.connected()) return message("Connect Spotify in Settings, or open this track in Spotify.")
                task {
                    app.spotify.play(queue, track)
                    if (requestGeneration != playbackGeneration) {
                        if (playback.value.track?.source != Source.SPOTIFY) app.spotify.pause()
                        return@task
                    }
                    controller?.pause()
                    youtube?.pause()
                    spotifySyncTime = android.os.SystemClock.elapsedRealtime()
                    spotifyPositionAtSync = 0
                    _playback.update { it.copy(track = track, queue = queue.take(100), playing = true, positionMs = 0, durationMs = track.durationMs) }
                    unshuffledQueue = queue.take(100)
                    trackChanged(track)
                    app.spotify.setShuffle(playback.value.shuffle)
                    app.spotify.setRepeat(playback.value.repeat)
                }
                return
            }
        }
        trackChanged(track)
    }
    fun togglePlay() {
        when (playback.value.track?.source) {
            Source.LOCAL -> controller?.let { if (it.isPlaying) it.pause() else it.play() }
            Source.YOUTUBE -> if (playback.value.playing) youtube?.pause() else youtube?.play()
            Source.SPOTIFY -> task { if (playback.value.playing) app.spotify.pause() else app.spotify.resume() }
            null -> Unit
        }
    }
    fun next() {
        when (playback.value.track?.source) {
            Source.LOCAL -> controller?.seekToNextMediaItem()
            Source.YOUTUBE -> youtubeStep(1)
            Source.SPOTIFY -> task { app.spotify.next() }
            null -> Unit
        }
    }
    fun previous() {
        when (playback.value.track?.source) {
            Source.LOCAL -> controller?.seekToPrevious()
            Source.YOUTUBE -> if (playback.value.positionMs > 3000) youtube?.seek(0) else youtubeStep(-1)
            Source.SPOTIFY -> task { app.spotify.previous() }
            null -> Unit
        }
    }
    fun seek(position: Long) {
        val safe = position.coerceIn(0, playback.value.durationMs.coerceAtLeast(0))
        when (playback.value.track?.source) {
            Source.LOCAL -> controller?.seekTo(safe)
            Source.YOUTUBE -> youtube?.seek(safe)
            Source.SPOTIFY -> task {
                app.spotify.seek(safe)
                spotifySyncTime = android.os.SystemClock.elapsedRealtime()
                spotifyPositionAtSync = safe
            }
            null -> Unit
        }
        _playback.update { it.copy(positionMs = safe) }
    }
    fun toggleShuffle() {
        val enabled = !playback.value.shuffle
        when (playback.value.track?.source) {
            Source.LOCAL -> controller?.shuffleModeEnabled = enabled
            Source.SPOTIFY -> {
                task { app.spotify.setShuffle(enabled); _playback.update { it.copy(shuffle = enabled) } }
                return
            }
            Source.YOUTUBE -> {
                val queue = if (enabled) shuffleKeepingCurrent(unshuffledQueue, playback.value.track!!.id) else unshuffledQueue
                _playback.update { it.copy(queue = queue) }
            }
            null -> Unit
        }
        _playback.update { it.copy(shuffle = enabled) }
    }
    fun cycleRepeat() {
        val mode = RepeatMode.entries[(playback.value.repeat.ordinal + 1) % RepeatMode.entries.size]
        when (playback.value.track?.source) {
            Source.LOCAL -> controller?.repeatMode = mode.toPlayerRepeat()
            Source.SPOTIFY -> {
                task { app.spotify.setRepeat(mode); _playback.update { it.copy(repeat = mode) } }
                return
            }
            else -> Unit
        }
        _playback.update { it.copy(repeat = mode) }
    }
    private fun youtubeStep(delta: Int, automatic: Boolean = false) {
        val state = playback.value
        val current = state.queue.indexOfFirst { it.id == state.track?.id }
        var index = current + delta
        if (automatic && state.repeat == RepeatMode.ONE) {
            youtube?.seek(0); youtube?.play(); return
        }
        if (index !in state.queue.indices) {
            if (state.repeat != RepeatMode.ALL || state.queue.isEmpty()) return
            index = if (delta > 0) 0 else state.queue.lastIndex
        }
        val track = state.queue[index]
        _playback.update { it.copy(track = track, playing = false, positionMs = 0, durationMs = 0) }
        youtube?.load(track.uri)
        trackChanged(track)
    }
    fun attachYoutube(controller: YouTubeController) {
        youtube = controller
        playback.value.track?.takeIf { it.source == Source.YOUTUBE }?.let { controller.load(it.uri) }
    }
    fun detachYoutube(controller: YouTubeController) {
        if (youtube === controller) youtube = null
        if (playback.value.track?.source == Source.YOUTUBE) _playback.update { it.copy(playing = false) }
    }
    fun setForeground(value: Boolean) {
        foreground = value
        if (!value && playback.value.track?.source == Source.YOUTUBE) youtube?.pause()
    }
    override fun onYoutubeState(state: Int) {
        if (playback.value.track?.source != Source.YOUTUBE) return
        _playback.update { it.copy(playing = state == 1) }
        if (state == 0) youtubeStep(1, automatic = true)
        if (state == 1 && !foreground) youtube?.pause()
    }
    override fun onYoutubeTime(position: Long, duration: Long) {
        if (playback.value.track?.source == Source.YOUTUBE) _playback.update { it.copy(positionMs = position, durationMs = duration) }
    }
    override fun onYoutubeError(message: String) { this.message(message) }
    private fun pauseSpotifyWhenSwitching() {
        if (playback.value.track?.source == Source.SPOTIFY) viewModelScope.launch {
            try { app.spotify.pause() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
        }
    }
    private fun syncLocal() {
        val player = controller ?: return
        if (playback.value.track != null && playback.value.track?.source != Source.LOCAL) return
        val item = player.currentMediaItem ?: return
        if (playback.value.queue.isEmpty() && player.mediaItemCount > 0) {
            val queue = (0 until player.mediaItemCount).map { index -> trackFromItem(player.getMediaItemAt(index)) }
            unshuffledQueue = queue
            _playback.update { it.copy(queue = queue) }
        }
        val track = playback.value.queue.firstOrNull { it.id == item.mediaId } ?: trackFromItem(item)
        val duration = player.duration.takeIf { it > 0 } ?: track.durationMs
        _playback.update { it.copy(track = track, playing = player.isPlaying, positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = duration, shuffle = player.shuffleModeEnabled, repeat = player.repeatMode.fromPlayerRepeat()) }
        trackChanged(track)
    }
    private fun trackChanged(track: Track) {
        if (lyrics.value.trackId == track.id) return
        store.recordRecent(track)
        _library.update { it.copy(recent = store.recentTracks()) }
        loadLyrics(track)
    }
    private fun loadLyrics(track: Track) {
        lyricsJob?.cancel()
        val custom = store.customLyrics(track.id)
        val cached = custom?.let(LrcParser::parse) ?: lyricsCache[track.id]
        _lyrics.value = LyricsState(track.id, cached)
        if (cached != null || !library.value.settings.automaticLyrics) return
        lyricsJob = viewModelScope.launch {
            _lyrics.update { it.copy(loading = true) }
            try {
                val found = app.onlineLibrary.lyrics(track)
                lyricsCache[track.id] = found
                _lyrics.value = LyricsState(track.id, found)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _lyrics.value = LyricsState(track.id, Lyrics(emptyList(), "")) }
        }
    }
    fun importLyrics(trackId: String, text: String) {
        if (text.length > 500_000) return message("This lyrics file is too large.")
        store.saveLyrics(trackId, text)
        playback.value.track?.takeIf { it.id == trackId }?.let(::loadLyrics)
        message("Lyrics saved for this track")
    }
    private fun task(action: suspend () -> Unit) {
        viewModelScope.launch {
            _library.update { it.copy(busy = true) }
            try { action() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message(e.message ?: "Something went wrong. Try again.") }
            finally { _library.update { it.copy(busy = false) } }
        }
    }
    private fun trackFromItem(item: MediaItem): Track {
        val metadata = item.mediaMetadata
        return Track(item.mediaId, metadata.title?.toString() ?: "Untitled", metadata.artist?.toString() ?: "Unknown artist",
            Source.LOCAL, metadata.extras?.getString("uri") ?: item.localConfiguration?.uri?.toString().orEmpty(),
            metadata.extras?.getLong("duration") ?: 0, metadata.artworkUri?.toString(), metadata.albumTitle?.toString().orEmpty())
    }
    private fun mediaItem(track: Track) = MediaItem.Builder().setMediaId(track.id).setUri(track.uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album)
            .setArtworkUri(track.artwork?.let(Uri::parse)).setExtras(android.os.Bundle().apply {
                putString("uri", track.uri); putLong("duration", track.durationMs)
            }).build()).build()
    override fun onCleared() {
        lyricsJob?.cancel()
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }
}
private fun RepeatMode.toPlayerRepeat() = when (this) { RepeatMode.OFF -> Player.REPEAT_MODE_OFF; RepeatMode.ALL -> Player.REPEAT_MODE_ALL; RepeatMode.ONE -> Player.REPEAT_MODE_ONE }
private fun Int.fromPlayerRepeat() = when (this) { Player.REPEAT_MODE_ALL -> RepeatMode.ALL; Player.REPEAT_MODE_ONE -> RepeatMode.ONE; else -> RepeatMode.OFF }
