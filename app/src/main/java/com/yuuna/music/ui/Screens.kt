package com.yuuna.music.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.yuuna.music.*
import com.yuuna.music.core.*
import com.yuuna.music.data.Settings

@Composable
fun HomeScreen(library: LibraryState, playback: PlaybackState, onSource: (Source) -> Unit,
    onPlay: (Track, List<Track>) -> Unit, onMore: (Track) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Eyebrow("YOUR EVERYDAY SOUNDTRACK")
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp), tint = yuunaColors.accent)
                }
                Spacer(Modifier.height(26.dp))
                StarMark(Modifier.size(52.dp))
                Spacer(Modifier.height(23.dp))
                Text("A little rhythm.", fontFamily = FontFamily.Serif, fontSize = 35.sp, lineHeight = 40.sp, letterSpacing = (-1).sp)
                Text("A space to listen.", fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                    color = yuunaColors.accent, fontSize = 35.sp, lineHeight = 40.sp, letterSpacing = (-1).sp)
                Spacer(Modifier.height(17.dp))
                Text("Your music, gathered in one place. Find a familiar song or make room for something new.",
                    fontSize = 13.sp, lineHeight = 22.sp, color = yuunaColors.muted)
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("${library.local.size}", "ON DEVICE", Modifier.weight(1f))
                    Stat("${library.playlists.size}", "PLAYLISTS", Modifier.weight(1f))
                    Stat("${library.favorites.size}", "FAVORITES", Modifier.weight(1f))
                }
                Spacer(Modifier.height(24.dp))
                ActionButton("Explore your music", Icons.Rounded.ArrowForward, { onSource(Source.LOCAL) }, Modifier.fillMaxWidth())
            }
        }
        item { Eyebrow("THREE WAYS TO LISTEN") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Source.entries.forEach { source ->
                    Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { onSource(source) },
                        color = yuunaColors.surface, border = BorderStroke(1.dp, yuunaColors.border), shape = RoundedCornerShape(20.dp)) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            SourceIcon(source, Modifier.size(26.dp))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (source == Source.YOUTUBE) "YouTube Music" else source.label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text(when (source) { Source.LOCAL -> "Your collection, even offline"; Source.YOUTUBE -> "A song, a video, a new discovery"; Source.SPOTIFY -> "Connect to your Spotify world" },
                                    color = yuunaColors.muted, fontSize = 11.sp)
                            }
                            Icon(Icons.Rounded.ArrowOutward, null, Modifier.size(19.dp), tint = yuunaColors.muted)
                        }
                    }
                }
            }
        }
        if (library.recent.isNotEmpty()) {
            item { Eyebrow("RECENTLY PLAYED") }
            items(library.recent.take(8), key = { it.id }) { track ->
                TrackRow(track, playback.track?.id == track.id, track.id in library.favorites,
                    { onPlay(track, library.recent.filter { it.source == track.source }) }, { onMore(track) })
            }
        }
        item { Text("YUUNA  /  MAKE A LITTLE ROOM FOR MUSIC", Modifier.fillMaxWidth().padding(vertical = 14.dp),
            fontSize = 9.sp, letterSpacing = 1.sp, color = yuunaColors.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
    }
}
@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(15.dp)).background(yuunaColors.surface).border(1.dp, yuunaColors.border, RoundedCornerShape(15.dp)).padding(12.dp)) {
        Text(value, fontSize = 25.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 8.sp, letterSpacing = .6.sp, color = yuunaColors.muted)
    }
}

@Composable
fun LibraryScreen(source: Source, query: String, library: LibraryState, playback: PlaybackState,
    onSource: (Source) -> Unit, onQuery: (String) -> Unit, onScan: () -> Unit, onAddLink: () -> Unit,
    onExternalSearch: () -> Unit, onSettings: () -> Unit, onPlay: (Track, List<Track>) -> Unit, onMore: (Track) -> Unit) {
    val base = when (source) {
        Source.LOCAL -> library.local
        Source.YOUTUBE -> library.savedLinks.filter { it.source == Source.YOUTUBE }
        Source.SPOTIFY -> library.savedLinks.filter { it.source == Source.SPOTIFY }
    }
    val searchAvailable = when (source) { Source.LOCAL -> false; Source.YOUTUBE -> library.settings.youtubeApiKey.isNotBlank(); Source.SPOTIFY -> library.connected }
    var onlyFavorites by remember { mutableStateOf(false) }
    val matching = if (query.isNotBlank() && searchAvailable) library.results else base.filter {
        query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true)
    }
    val tracks = if (onlyFavorites) matching.filter { it.id in library.favorites } else matching
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Eyebrow("FIND YOUR NEXT FAVORITE")
            Spacer(Modifier.height(8.dp))
            Text("Your library.", fontFamily = FontFamily.Serif, fontSize = 34.sp, letterSpacing = (-.8).sp)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Source.entries.forEach { item ->
                    FilterChip(selected = source == item, onClick = { onSource(item) },
                        label = { Text(item.label, fontSize = 12.sp) },
                        leadingIcon = { SourceIcon(item, Modifier.size(16.dp)) }, modifier = Modifier.weight(1f))
                }
            }
        }
        item {
            OutlinedTextField(query, onQuery, Modifier.fillMaxWidth(), singleLine = true, shape = CircleShape,
                placeholder = { Text(if (searchAvailable) "Search ${source.label}…" else "Search your collection…", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (query.isNotEmpty()) { { IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Clear search") } } } else null)
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                FilterChip(onlyFavorites, { onlyFavorites = !onlyFavorites },
                    label = { Text("Favorites", fontSize = 11.sp) },
                    leadingIcon = { Icon(Icons.Rounded.FavoriteBorder, null, Modifier.size(15.dp)) })
                if (source == Source.LOCAL) TextButton(onScan) { Icon(Icons.Rounded.Refresh, null, Modifier.size(17.dp)); Text(" Refresh", fontSize = 12.sp) }
                else TextButton(onAddLink) { Icon(Icons.Rounded.Add, null, Modifier.size(17.dp)); Text(" Add link", fontSize = 12.sp) }
            }
        }
        if (source != Source.LOCAL && !searchAvailable) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(if (source == Source.SPOTIFY) "Bring Spotify along." else "Start with a song.", fontSize = 22.sp, fontFamily = FontFamily.Serif)
                    Spacer(Modifier.height(10.dp))
                    Text(if (source == Source.SPOTIFY)
                        "Add a Spotify client ID and connect your account for search, playlist import, and controls on an active Premium device."
                    else "Paste a YouTube Music video link to play here. Add a YouTube Data API key for search inside Yuuna.",
                        color = yuunaColors.muted, fontSize = 12.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onSettings) { Text("Set up", fontSize = 12.sp) }
                        TextButton(onExternalSearch) { Text("Search ${source.label}", fontSize = 12.sp); Icon(Icons.Rounded.OpenInNew, null, Modifier.size(14.dp)) }
                    }
                }
            }
        }
        if (source == Source.SPOTIFY && library.connected) item {
            Text("Playback uses Spotify Premium and an active device. Open Spotify and start a song first.",
                color = yuunaColors.muted, fontSize = 11.sp, lineHeight = 18.sp)
        }
        if (library.busy || library.scanning) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = yuunaColors.accent) }
        if (tracks.isEmpty() && !library.busy && !library.scanning) {
            item { EmptyState(if (query.isNotBlank()) "Nothing here yet." else "Room for your music.",
                when { query.isNotBlank() -> "Try another title or artist."
                    source == Source.LOCAL -> "Allow access to audio files to discover the music on your phone."
                    else -> "Save a music link to begin your collection." },
                action = { ActionButton(if (source == Source.LOCAL) "Find local music" else "Add a music link",
                    Icons.Rounded.Add, if (source == Source.LOCAL) onScan else onAddLink) }) }
        }
        items(tracks, key = { it.id }) { track ->
            TrackRow(track, playback.track?.id == track.id, track.id in library.favorites,
                { onPlay(track, tracks) }, { onMore(track) })
        }
    }
}

@Composable
fun PlaylistsScreen(library: LibraryState, playback: PlaybackState, selected: Playlist?, onSelect: (String?) -> Unit,
    onCreate: () -> Unit, onRename: (Playlist) -> Unit, onDelete: (Playlist) -> Unit,
    onPlay: (Track, List<Track>) -> Unit, onMore: (Track) -> Unit, onRefreshSpotify: () -> Unit,
    onImport: (com.yuuna.music.data.SpotifyPlaylist) -> Unit, onBrowse: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            if (selected != null) TextButton(onClick = { onSelect(null) }) {
                Icon(Icons.Rounded.ArrowBack, null, Modifier.size(18.dp)); Text(" Playlists", fontSize = 12.sp)
            } else Eyebrow("LITTLE COLLECTIONS, BIG FEELINGS")
            Text(selected?.name ?: "Made by you.", fontFamily = FontFamily.Serif, fontSize = 34.sp)
        }
        if (selected != null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${selected.tracks.size} tracks · ${selected.source?.label ?: "Empty playlist"}",
                        Modifier.weight(1f), color = yuunaColors.muted, fontSize = 12.sp)
                    IconButton({ onRename(selected) }) { Icon(Icons.Rounded.Edit, "Rename playlist") }
                    IconButton({ onDelete(selected) }) { Icon(Icons.Rounded.DeleteOutline, "Delete playlist") }
                }
                if (selected.tracks.isNotEmpty()) ActionButton("Play playlist", Icons.Rounded.PlayArrow,
                    { onPlay(selected.tracks.first(), selected.tracks) }, Modifier.fillMaxWidth())
            }
            if (selected.tracks.isEmpty()) item {
                EmptyState("A fresh beginning.", "Open a track’s options in your library and choose Add to playlist.",
                    Icons.Rounded.QueueMusic, { ActionButton("Browse music", Icons.Rounded.ArrowForward, onBrowse) })
            }
            items(selected.tracks, key = { it.id }) { track ->
                TrackRow(track, playback.track?.id == track.id, track.id in library.favorites,
                    { onPlay(track, selected.tracks) }, { onMore(track) })
            }
        } else {
            item { ActionButton("New playlist", Icons.Rounded.Add, onCreate, Modifier.fillMaxWidth()) }
            if (library.playlists.isEmpty()) item {
                EmptyState("Keep a feeling.", "Make a playlist for slow mornings, long walks, or anything in between.", Icons.Rounded.QueueMusic)
            }
            items(library.playlists, key = { it.id }) { playlist ->
                Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable { onSelect(playlist.id) },
                    color = yuunaColors.surface, shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, yuunaColors.border)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Cover(playlist.tracks.firstOrNull(), Modifier.size(62.dp))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(playlist.name, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(5.dp))
                            Text("${playlist.tracks.size} tracks · ${playlist.source?.label ?: "Your next collection"}", fontSize = 11.sp, color = yuunaColors.muted)
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = yuunaColors.muted)
                    }
                }
            }
            if (library.connected) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow("FROM SPOTIFY", Modifier.weight(1f))
                        TextButton(onRefreshSpotify) { Text("Refresh", fontSize = 12.sp) }
                    }
                    Text("Import a copy into Yuuna. Your Spotify playlists stay managed in Spotify.",
                        fontSize = 11.sp, color = yuunaColors.muted, lineHeight = 18.sp)
                }
                if (library.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                items(library.spotifyPlaylists, key = { "remote:${it.id}" }) { playlist ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.QueueMusic, null, Modifier.padding(12.dp), tint = yuunaColors.green)
                        Text(playlist.name, Modifier.weight(1f), fontSize = 14.sp)
                        TextButton(onClick = { onImport(playlist) }, enabled = !library.busy) { Text("Import", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(library: LibraryState, onSettings: (Settings) -> Unit, onConnect: () -> Unit, onDisconnect: () -> Unit,
    onExternal: (String) -> Unit) {
    var spotifyId by remember(library.settings.spotifyClientId) { mutableStateOf(library.settings.spotifyClientId) }
    var youtubeKey by remember(library.settings.youtubeApiKey) { mutableStateOf(library.settings.youtubeApiKey) }
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        item {
            Eyebrow("MAKE IT YOURS")
            Spacer(Modifier.height(8.dp))
            Text("Your listening space.", fontFamily = FontFamily.Serif, fontSize = 32.sp)
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Eyebrow("APPEARANCE")
                Spacer(Modifier.height(16.dp))
                AppTheme.entries.forEach { theme ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).clickable { onSettings(library.settings.copy(theme = theme)) }.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(library.settings.theme == theme, { onSettings(library.settings.copy(theme = theme)) })
                        Column(Modifier.weight(1f)) {
                            Text(theme.label, fontSize = 14.sp)
                            Text(when (theme) { AppTheme.DARK -> "Quiet, deep, and easy on the eyes"; AppTheme.LIGHT -> "Warm paper and a softer contrast"; AppTheme.GLASS -> "Lavender light through translucent layers" },
                                fontSize = 10.sp, color = yuunaColors.muted)
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = yuunaColors.border)
                SettingSwitch("Dynamic Island", "Keep your music in a floating pill.", library.settings.dynamicIsland) {
                    onSettings(library.settings.copy(dynamicIsland = it))
                }
                SettingSwitch("Automatic lyrics", "Look up song titles and artists on LRCLIB.", library.settings.automaticLyrics) {
                    onSettings(library.settings.copy(automaticLyrics = it))
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) { SourceIcon(Source.SPOTIFY, Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)); Eyebrow("SPOTIFY") }
                Spacer(Modifier.height(14.dp))
                Text("Create an app in the Spotify Developer Dashboard. Register this exact redirect URI:",
                    fontSize = 12.sp, color = yuunaColors.muted, lineHeight = 20.sp)
                Spacer(Modifier.height(10.dp))
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(com.yuuna.music.data.SpotifyApi.REDIRECT, fontSize = 11.sp, color = yuunaColors.accent)
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(spotifyId, { spotifyId = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Client ID", fontSize = 12.sp) },
                    singleLine = true, shape = RoundedCornerShape(14.dp))
                Spacer(Modifier.height(12.dp))
                Text("No client secret is needed. Playback controls require Premium and an active Spotify device. Development apps may require you to add your account to their allowlist.",
                    fontSize = 11.sp, color = yuunaColors.muted, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))
                ActionButton(if (library.connected) "Disconnect Spotify" else "Save & connect Spotify",
                    if (library.connected) Icons.Rounded.LinkOff else Icons.Rounded.Link,
                    { if (library.connected) onDisconnect() else { onSettings(library.settings.copy(spotifyClientId = spotifyId)); onConnect() } },
                    Modifier.fillMaxWidth(), enabled = !library.busy && (library.connected || spotifyId.isNotBlank()))
                TextButton({ onExternal("https://developer.spotify.com/dashboard") }) { Text("Developer dashboard", fontSize = 12.sp); Icon(Icons.Rounded.OpenInNew, null, Modifier.size(14.dp)) }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) { SourceIcon(Source.YOUTUBE, Modifier.size(20.dp)); Spacer(Modifier.width(10.dp)); Eyebrow("YOUTUBE MUSIC") }
                Spacer(Modifier.height(14.dp))
                Text("Music links work without a key. For in-app search, enable YouTube Data API v3 in Google Cloud and enter an API key.",
                    fontSize = 12.sp, color = yuunaColors.muted, lineHeight = 20.sp)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(youtubeKey, { youtubeKey = it.trim() }, Modifier.fillMaxWidth(), label = { Text("YouTube API key (optional)", fontSize = 12.sp) },
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                Spacer(Modifier.height(14.dp))
                ActionButton("Save API credentials", Icons.Rounded.Check,
                    { onSettings(library.settings.copy(spotifyClientId = spotifyId, youtubeApiKey = youtubeKey)) }, Modifier.fillMaxWidth())
                TextButton({ onExternal("https://console.cloud.google.com/apis/library/youtube.googleapis.com") }) { Text("Enable YouTube API", fontSize = 12.sp); Icon(Icons.Rounded.OpenInNew, null, Modifier.size(14.dp)) }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Eyebrow("A LITTLE TRANSPARENCY")
                Spacer(Modifier.height(12.dp))
                Text("Local audio and playlists stay on your phone. Spotify tokens are encrypted with Android Keystore. Online search, video playback, artwork, and automatic lyrics contact their respective services.",
                    fontSize = 12.sp, lineHeight = 21.sp, color = yuunaColors.muted)
                Spacer(Modifier.height(12.dp))
                Text("YouTube uses its visible official player and pauses when you leave Yuuna. Dynamic Island is an in-app mini-player.",
                    fontSize = 12.sp, lineHeight = 21.sp, color = yuunaColors.muted)
                Spacer(Modifier.height(16.dp))
                Text("YUUNA MUSIC  /  1.0.0", fontSize = 9.sp, letterSpacing = 1.4.sp, color = yuunaColors.accent)
            }
        }
    }
}
@Composable
private fun SettingSwitch(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontSize = 13.sp); Text(detail, fontSize = 10.sp, color = yuunaColors.muted, lineHeight = 17.sp) }
        Switch(checked, onChange)
    }
}
