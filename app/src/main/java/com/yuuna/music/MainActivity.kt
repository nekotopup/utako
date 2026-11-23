package com.yuuna.music

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.*
import com.yuuna.music.core.AppTheme
import com.yuuna.music.ui.*

class MainActivity : ComponentActivity() {
    private val model by lazy { ViewModelProvider(this)[MusicViewModel::class.java] }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleCallback(intent)
        setContent {
            val library by model.library.collectAsStateWithLifecycle()
            YuunaTheme(library.settings.theme) {
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = library.settings.theme == AppTheme.LIGHT
                        isAppearanceLightNavigationBars = library.settings.theme == AppTheme.LIGHT
                    }
                }
                MusicApp(model, ::openUrl)
            }
        }
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallback(intent)
    }
    private fun handleCallback(intent: Intent?) {
        intent?.data?.takeIf { it.scheme == "com.yuuna.music" && it.host == "spotify" && it.path == "/callback" }
            ?.let(model::spotifyCallback)
    }
    override fun onStart() { super.onStart(); model.setForeground(true) }
    override fun onStop() { model.setForeground(false); super.onStop() }
    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: ActivityNotFoundException) {
            if (url.startsWith("spotify:track:")) openUrl("https://open.spotify.com/track/" + url.removePrefix("spotify:track:"))
            else if (url == "spotify:") openUrl("https://open.spotify.com")
            else model.message("No app is available to open this link.")
        }
    }
}
