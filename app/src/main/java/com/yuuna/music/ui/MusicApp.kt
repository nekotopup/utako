package com.yuuna.music.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yuuna.music.MusicViewModel
import com.yuuna.music.core.*
import com.yuuna.music.playback.YouTubeController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicApp(vm: MusicViewModel, openUrl: (String) -> Unit) {
    val library by vm.library.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableIntStateOf(0) }
    var sourceName by rememberSaveable { mutableStateOf(Source.LOCAL.name) }
    val source = Source.valueOf(sourceName)
    var query by rememberSaveable { mutableStateOf("") }
    var selectedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedPlaylist = library.playlists.firstOrNull { it.id == selectedPlaylistId }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var trackOptions by remember { mutableStateOf<Track?>(null) }
    var playlistPicker by remember { mutableStateOf<Track?>(null) }
    var nameDialog by remember { mutableStateOf(false) }
    var renameId by remember { mutableStateOf<String?>(null) }
    var deletePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var addLink by remember { mutableStateOf(false) }
    var editLyrics by remember { mutableStateOf<Track?>(null) }
    var importLyricsTrackId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants[audioPermission] == true || ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) vm.scanLocal()
        else vm.message("Audio permission is needed to find your local music. You can allow it in Android’s app settings.")
    }
    val scan = {
        val missing = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, audioPermission) != PackageManager.PERMISSION_GRANTED) missing += audioPermission
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) missing += Manifest.permission.POST_NOTIFICATIONS
        if (missing.isEmpty()) vm.scanLocal() else permissions.launch(missing.toTypedArray())
    }
    val document = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = importLyricsTrackId
        if (uri != null && id != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val buffer = CharArray(8192)
                        val text = StringBuilder()
                        while (true) {
                            val count = reader.read(buffer)
                            if (count < 0) break
                            text.append(buffer, 0, count)
                            require(text.length <= 500_000) { "This lyrics file is too large." }
                        }
                        text.toString()
                    } ?: error("Could not open this file.")
                }
                vm.importLyrics(id, text)
            } catch (e: Exception) { vm.message(e.message ?: "Could not read this lyrics file.") }
        }
        importLyricsTrackId = null
    }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED) vm.scanLocal()
    }
    LaunchedEffect(library.message) {
        library.message?.let { snackbar.showSnackbar(it); vm.clearMessage() }
    }
    LaunchedEffect(source, query, library.connected, library.settings.youtubeApiKey) {
        val canSearch = source == Source.SPOTIFY && library.connected ||
            source == Source.YOUTUBE && library.settings.youtubeApiKey.isNotBlank()
        vm.search(source, if (canSearch) query else "")
    }
    fun browse(item: Source) { sourceName = item.name; page = 1; query = ""; playerExpanded = false }
    fun external(track: Track) {
        val url = when (track.source) {
            Source.SPOTIFY -> track.uri
            Source.YOUTUBE -> "https://music.youtube.com/watch?v=${track.uri}"
            Source.LOCAL -> return
        }
        openUrl(url)
    }
    fun play(track: Track, queue: List<Track>) {
        if (track.source == Source.SPOTIFY && !library.connected) external(track)
        else {
            vm.play(track, queue)
            if (track.source == Source.YOUTUBE) playerExpanded = true
        }
    }
    BackHandler(playerExpanded || selectedPlaylistId != null || page != 0) {
        when { playerExpanded -> playerExpanded = false
            selectedPlaylistId != null -> selectedPlaylistId = null
            else -> page = 0 }
    }
    Box(Modifier.fillMaxSize()) {
        AmbientBackground()
        Scaffold(
            modifier = Modifier.imePadding(), containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                Column(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (playerExpanded) IconButton({ playerExpanded = false }, Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowDown, "Close player")
                        } else StarMark(Modifier.size(22.dp))
                        Spacer(Modifier.width(9.dp))
                        Text("YUUNA", fontSize = 12.sp, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                        Eyebrow(if (playerExpanded) "LISTENING" else "MUSIC")
                        IconButton({ page = 3; playerExpanded = false }) { Icon(Icons.Rounded.Tune, "Settings", Modifier.size(21.dp)) }
                    }
                    if (playback.track != null && library.settings.dynamicIsland && !playerExpanded)
                        DynamicIsland(playback, { playerExpanded = true }, vm::togglePlay, vm::next)
                    if (playback.track?.source == Source.YOUTUBE) YouTubePane(vm, { external(playback.track!!) })
                }
            },
            bottomBar = {
                Column(Modifier.navigationBarsPadding()) {
                    if (playback.track != null && !library.settings.dynamicIsland && !playerExpanded)
                        DynamicIsland(playback, { playerExpanded = true }, vm::togglePlay, vm::next)
                    if (!playerExpanded) NavigationBar(containerColor = yuunaColors.background.copy(alpha = .92f), tonalElevation = 0.dp) {
                        val labels = listOf("Home", "Library", "Playlists", "Settings")
                        val icons = listOf(Icons.Rounded.Home, Icons.Rounded.LibraryMusic, Icons.Rounded.QueueMusic, Icons.Rounded.Tune)
                        labels.forEachIndexed { index, label ->
                            NavigationBarItem(selected = page == index, onClick = { page = index; selectedPlaylistId = null },
                                icon = { Icon(icons[index], label, Modifier.size(21.dp)) },
                                label = { Text(label, fontSize = 10.sp) })
                        }
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                if (playerExpanded && playback.track != null) PlayerScreen(
                    playback, lyrics, playback.track!!.id in library.favorites,
                    vm::togglePlay, vm::next, vm::previous, vm::toggleShuffle, vm::cycleRepeat, vm::seek,
                    { vm.toggleFavorite(playback.track!!) }, { editLyrics = playback.track },
                    { play(it, playback.queue) }, { external(playback.track!!) }, { trackOptions = it },
                ) else when (page) {
                    0 -> HomeScreen(library, playback, ::browse, ::play, { trackOptions = it })
                    1 -> LibraryScreen(source, query, library, playback, { browse(it) }, { query = it }, scan,
                        { addLink = true }, {
                            openUrl(if (source == Source.YOUTUBE) "https://music.youtube.com/search?q=${Uri.encode(query)}"
                                else "https://open.spotify.com/search/${Uri.encode(query)}")
                        }, { page = 3 }, ::play, { trackOptions = it })
                    2 -> PlaylistsScreen(library, playback, selectedPlaylist, { selectedPlaylistId = it },
                        { renameId = null; nameDialog = true }, { renameId = it.id; nameDialog = true }, { deletePlaylist = it },
                        ::play, { trackOptions = it }, vm::refreshSpotifyPlaylists, vm::importSpotifyPlaylist, { browse(Source.LOCAL) })
                    3 -> SettingsScreen(library, vm::saveSettings, {
                        vm.authorizationUrl()?.let {
                            try { CustomTabsIntent.Builder().build().launchUrl(context, it) }
                            catch (_: android.content.ActivityNotFoundException) { openUrl(it.toString()) }
                        }
                    }, vm::disconnectSpotify, openUrl)
                }
            }
        }
    }
    trackOptions?.let { track ->
        ModalBottomSheet(onDismissRequest = { trackOptions = null }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 26.dp).navigationBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(track, Modifier.size(58.dp)); Spacer(Modifier.width(16.dp))
                    Column { Text(track.title, fontSize = 18.sp, fontFamily = FontFamily.Serif); Text(track.artist, fontSize = 12.sp, color = yuunaColors.muted) }
                }
                Spacer(Modifier.height(18.dp))
                MenuAction("Add to playlist", Icons.Rounded.PlaylistAdd) { playlistPicker = track; trackOptions = null }
                MenuAction(if (track.id in library.favorites) "Remove favorite" else "Add favorite", Icons.Rounded.FavoriteBorder) { vm.toggleFavorite(track); trackOptions = null }
                MenuAction("Add or edit lyrics", Icons.Rounded.Lyrics) { editLyrics = track; trackOptions = null }
                if (track.source != Source.LOCAL) MenuAction("Open in ${track.source.label}", Icons.Rounded.OpenInNew) { external(track); trackOptions = null }
                if (selectedPlaylist != null && selectedPlaylist.tracks.any { it.id == track.id })
                    MenuAction("Remove from playlist", Icons.Rounded.RemoveCircleOutline) { vm.removeFromPlaylist(selectedPlaylist.id, track.id); trackOptions = null }
                if (track in library.savedLinks) MenuAction("Remove saved link", Icons.Rounded.DeleteOutline) { vm.removeYoutubeLink(track); trackOptions = null }
                Spacer(Modifier.height(22.dp))
            }
        }
    }
    playlistPicker?.let { track ->
        var newName by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { playlistPicker = null }, title = { Text("Add to playlist", fontFamily = FontFamily.Serif) },
            text = {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    library.playlists.filter { it.source == null || it.source == track.source }.forEach { playlist ->
                        TextButton({ vm.addToPlaylist(playlist.id, track); playlistPicker = null }, Modifier.fillMaxWidth()) {
                            Text(playlist.name, Modifier.fillMaxWidth())
                        }
                    }
                    OutlinedTextField(newName, { newName = it }, label = { Text("New playlist name") }, singleLine = true)
                }
            }, confirmButton = {
                TextButton(enabled = newName.isNotBlank(), onClick = {
                    vm.createPlaylist(newName)
                    vm.library.value.playlists.lastOrNull()?.let { vm.addToPlaylist(it.id, track) }
                    playlistPicker = null
                }) { Text("Create & add") }
            }, dismissButton = { TextButton({ playlistPicker = null }) { Text("Cancel") } })
    }
    if (nameDialog) TextInputDialog(if (renameId == null) "New playlist" else "Rename playlist",
        "Playlist name", library.playlists.firstOrNull { it.id == renameId }?.name.orEmpty(),
        { nameDialog = false }) {
        if (renameId == null) vm.createPlaylist(it) else vm.renamePlaylist(renameId!!, it)
        nameDialog = false
    }
    deletePlaylist?.let { playlist ->
        AlertDialog(onDismissRequest = { deletePlaylist = null }, title = { Text("Delete ${playlist.name}?") },
            text = { Text("This removes the playlist from Yuuna. Your audio files stay on your device.") },
            confirmButton = { TextButton({ vm.deletePlaylist(playlist.id); selectedPlaylistId = null; deletePlaylist = null }) { Text("Delete") } },
            dismissButton = { TextButton({ deletePlaylist = null }) { Text("Cancel") } })
    }
    if (addLink) {
        var link by remember { mutableStateOf("") }
        var title by remember { mutableStateOf("") }
        var artist by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { addLink = false }, title = { Text("Add a ${source.label} link", fontFamily = FontFamily.Serif) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(link, { link = it }, label = { Text("Music link") }, singleLine = true)
                    if (source == Source.SPOTIFY) {
                        OutlinedTextField(title, { title = it }, label = { Text("Song title") }, singleLine = true)
                        OutlinedTextField(artist, { artist = it }, label = { Text("Artist") }, singleLine = true)
                    } else Text("Use a video link from YouTube or YouTube Music.", color = yuunaColors.muted, fontSize = 12.sp)
                }
            }, confirmButton = { TextButton(enabled = link.isNotBlank(), onClick = {
                if (source == Source.YOUTUBE) vm.addYoutubeLink(link) else vm.addSpotifyLink(link, title, artist)
                addLink = false
            }) { Text("Add") } }, dismissButton = { TextButton({ addLink = false }) { Text("Cancel") } })
    }
    editLyrics?.let { track ->
        var text by remember(track.id) { mutableStateOf(vm.customLyrics(track.id) ?: if (lyrics.trackId == track.id) lyrics.lyrics?.plain.orEmpty() else "") }
        AlertDialog(onDismissRequest = { editLyrics = null }, title = { Text("Lyrics for ${track.title}", fontFamily = FontFamily.Serif) },
            text = { Column {
                Text("Paste plain text or timestamped LRC lyrics.", color = yuunaColors.muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(text, { text = it.take(500_000) }, Modifier.fillMaxWidth().height(200.dp), placeholder = { Text("[00:12.50] Your lyrics…") })
                TextButton({ importLyricsTrackId = track.id; editLyrics = null; document.launch(arrayOf("*/*")) }) {
                    Icon(Icons.Rounded.UploadFile, null, Modifier.size(17.dp)); Text(" Import .lrc or .txt")
                }
            } }, confirmButton = { TextButton({ vm.importLyrics(track.id, text); editLyrics = null }) { Text("Save") } },
            dismissButton = { TextButton({ editLyrics = null }) { Text("Cancel") } })
    }
}
@Composable
private fun MenuAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        Icon(icon, null, Modifier.size(21.dp)); Spacer(Modifier.width(16.dp)); Text(text, Modifier.weight(1f), fontSize = 13.sp)
    }
}
@Composable
private fun TextInputDialog(title: String, label: String, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title, fontFamily = FontFamily.Serif) },
        text = { OutlinedTextField(value, { value = it.take(80) }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(enabled = value.isNotBlank(), onClick = { onSave(value) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } })
}
@Composable
private fun YouTubePane(vm: MusicViewModel, onExternal: () -> Unit) {
    val context = LocalContext.current
    val controller = remember(context, vm) { YouTubeController(context, vm) }
    DisposableEffect(controller) {
        vm.attachYoutube(controller)
        onDispose { vm.detachYoutube(controller); controller.release() }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        AndroidView(factory = { controller.view },
            modifier = Modifier.fillMaxWidth().height(220.dp).border(1.dp, yuunaColors.border, RoundedCornerShape(16.dp)))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("YouTube · foreground playback", Modifier.weight(1f), fontSize = 9.sp, color = yuunaColors.muted)
            TextButton(onExternal, contentPadding = PaddingValues(8.dp)) { Text("Open app", fontSize = 10.sp); Icon(Icons.Rounded.OpenInNew, null, Modifier.size(12.dp)) }
        }
    }
}
