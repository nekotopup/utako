package com.yuuna.music

import android.app.Application
import com.yuuna.music.data.*

class MusicApplication : Application() {
    val store by lazy { MusicStore(this) }
    val localLibrary by lazy { LocalLibrary(this) }
    val onlineLibrary by lazy { OnlineLibrary() }
    val spotify by lazy { SpotifyApi(SecureVault(this)) { store.settings().spotifyClientId } }
}
