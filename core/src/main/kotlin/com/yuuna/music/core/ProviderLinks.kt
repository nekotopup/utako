package com.yuuna.music.core

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object ProviderLinks {
    private val youtubeId = Regex("[A-Za-z0-9_-]{11}")
    private val spotifyId = Regex("[A-Za-z0-9]{22}")
    fun youtubeVideoId(input: String): String? {
        val trimmed = input.trim()
        if (youtubeId.matches(trimmed)) return trimmed
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (uri.scheme !in listOf("https", "http")) return null
        val host = uri.host?.lowercase() ?: return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        val id = when (host) {
            "youtu.be", "www.youtu.be" -> segments.firstOrNull()
            "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "www.youtube-nocookie.com" ->
                when (segments.firstOrNull()) {
                    "watch" -> uri.rawQuery.orEmpty().split('&').firstNotNullOfOrNull { pair ->
                        val parts = pair.split('=', limit = 2)
                        if (parts[0] == "v" && parts.size == 2)
                            runCatching { URLDecoder.decode(parts[1], StandardCharsets.UTF_8.name()) }.getOrNull()
                        else null
                    }
                    "embed", "shorts", "live" -> segments.getOrNull(1)
                    else -> null
                }
            else -> null
        }
        return id?.takeIf { youtubeId.matches(it) }
    }

    fun spotifyTrackId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.startsWith("spotify:track:"))
            return trimmed.removePrefix("spotify:track:").takeIf { spotifyId.matches(it) }
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (uri.scheme != "https" || uri.host != "open.spotify.com") return null
        val parts = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        val index = parts.indexOf("track")
        return if (index >= 0) parts.getOrNull(index + 1)?.takeIf { spotifyId.matches(it) } else null
    }
}

object Pkce {
    fun randomToken(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
    fun challenge(verifier: String): String = Base64.getUrlEncoder().withoutPadding().encodeToString(
        MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(StandardCharsets.US_ASCII))
    )
}
