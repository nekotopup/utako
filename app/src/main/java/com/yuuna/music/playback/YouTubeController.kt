package com.yuuna.music.playback

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.yuuna.music.core.ProviderLinks

@SuppressLint("SetJavaScriptEnabled")
class YouTubeController(context: Context, private val events: Events) {
    interface Events {
        fun onYoutubeState(state: Int)
        fun onYoutubeTime(position: Long, duration: Long)
        fun onYoutubeError(message: String)
    }
    private val handler = Handler(Looper.getMainLooper())
    private var ready = false
    private var pendingVideo: String? = null
    private var destroyed = false
    val view = WebView(context).apply {
        setBackgroundColor(android.graphics.Color.BLACK)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // Keep top-level navigation inside the controlled embed document.
                return request.isForMainFrame
            }
        }
        addJavascriptInterface(object {
            @JavascriptInterface fun ready() = handler.post {
                ready = true
                pendingVideo?.let { load(it) }
            }
            @JavascriptInterface fun state(value: Int) = handler.post { if (!destroyed) events.onYoutubeState(value) }
            @JavascriptInterface fun time(position: Double, duration: Double) = handler.post {
                if (!destroyed) events.onYoutubeTime((position * 1000).toLong(), (duration * 1000).toLong())
            }
            @JavascriptInterface fun error(code: Int) = handler.post {
                if (!destroyed) events.onYoutubeError(when (code) {
                    100 -> "This YouTube video is unavailable."
                    101, 150 -> "The owner disabled embedding. Open this track in YouTube Music."
                    153 -> "YouTube could not verify the embed. Open this track in YouTube Music."
                    else -> "YouTube playback failed ($code). Try opening it in YouTube Music."
                })
            }
        }, "Yuuna")
        // A HTTPS base URL provides the origin and Referer required by YouTube embeds.
        loadDataWithBaseURL("https://com.yuuna.music/", HTML, "text/html", "UTF-8", null)
    }
    fun load(id: String) {
        if (ProviderLinks.youtubeVideoId(id) != id || destroyed) return
        pendingVideo = id
        if (ready) command("player.loadVideoById('$id')")
    }
    fun play() = command("player.playVideo()")
    fun pause() = command("player.pauseVideo()")
    fun seek(position: Long) = command("player.seekTo(${position.coerceAtLeast(0) / 1000.0}, true)")
    private fun command(script: String) {
        if (ready && !destroyed) view.evaluateJavascript("if(window.player){$script;}", null)
    }
    fun release() {
        destroyed = true
        view.removeJavascriptInterface("Yuuna")
        view.stopLoading()
        view.destroy()
    }
    companion object {
        private val HTML = """
            <!doctype html><html><head>
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <meta name="referrer" content="strict-origin-when-cross-origin">
            <style>html,body{margin:0;background:#000;height:100%;overflow:hidden}#player{width:100%;height:100%}</style>
            </head><body><div id="player"></div>
            <script src="https://www.youtube.com/iframe_api"></script>
            <script>
            var player;
            function onYouTubeIframeAPIReady(){
              player=new YT.Player('player',{width:'100%',height:'100%',playerVars:{
                playsinline:1,controls:1,rel:0,origin:'https://com.yuuna.music'
              },events:{
                onReady:function(){Yuuna.ready();},
                onStateChange:function(e){Yuuna.state(e.data);},
                onError:function(e){Yuuna.error(e.data);}
              }});
            }
            setInterval(function(){
              if(player && player.getCurrentTime) Yuuna.time(player.getCurrentTime(),player.getDuration());
            },500);
            </script></body></html>
        """.trimIndent()
    }
}
