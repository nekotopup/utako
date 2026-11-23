package com.yuuna.music.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MusicCoreTest {
    private fun track(id: String, source: Source = Source.LOCAL) = Track(id, id, "Artist", source, id)

    @Test fun repeatedLrcTimestampsAndFractionsAreSorted() {
        val lyrics = LrcParser.parse("[ar:Artist]\n[00:32.123][00:02.5]A line\n[00:15:25]Another")
        assertEquals(listOf(2500L, 15250L, 32123L), lyrics.lines.map { it.timeMs })
        assertEquals(listOf("A line", "Another", "A line"), lyrics.lines.map { it.text })
        assertEquals(-1, lyrics.activeLine(2000))
        assertEquals(0, lyrics.activeLine(2500))
        assertEquals(1, lyrics.activeLine(32000))
        assertEquals(2, lyrics.activeLine(100000))
    }

    @Test fun lrcOffsetIsGlobalAndNegativePositionsClamp() {
        val lyrics = LrcParser.parse("[00:01.00]First\n[offset:-2000]\n[00:05]Second")
        assertEquals(listOf(0L, 3000L), lyrics.lines.map { it.timeMs })
    }

    @Test fun rejectsInvalidSecondsAndKeepsPlainLyrics() {
        assertFalse(LrcParser.parse("[00:90]Invalid").synced)
        assertEquals("Hello\nWorld", LrcParser.parse("[ar:Artist]\nHello\nWorld").plain)
        assertEquals(0, LrcParser.parse("").lines.size)
    }

    @Test fun acceptsYoutubeMusicShortAndWatchLinks() {
        val id = "dQw4w9WgXcQ"
        for (url in listOf(id, "https://youtu.be/$id?si=x", "https://music.youtube.com/watch?v=$id&list=x",
            "https://www.youtube.com/shorts/$id", "https://www.youtube.com/embed/$id",
            "https://www.youtube.com/live/$id")) assertEquals(id, ProviderLinks.youtubeVideoId(url))
    }

    @Test fun rejectsSpoofedYoutubeHostsAndSchemes() {
        for (url in listOf("https://youtube.com.evil.com/watch?v=dQw4w9WgXcQ",
            "https://evil.com/?v=dQw4w9WgXcQ", "javascript:dQw4w9WgXcQ",
            "https://youtube.com/watch?v=bad", "https://youtu.be/../../bad", "")) {
            assertNull(ProviderLinks.youtubeVideoId(url))
        }
    }

    @Test fun parsesSpotifyTrackLinks() {
        val id = "4uLU6hMCjMI75M1A2tKUQC"
        assertEquals(id, ProviderLinks.spotifyTrackId("spotify:track:$id"))
        assertEquals(id, ProviderLinks.spotifyTrackId("https://open.spotify.com/track/$id?si=x"))
        assertEquals(id, ProviderLinks.spotifyTrackId("https://open.spotify.com/intl-id/track/$id"))
        assertNull(ProviderLinks.spotifyTrackId("https://open.spotify.com.evil.com/track/$id"))
        assertNull(ProviderLinks.spotifyTrackId("https://open.spotify.com/playlist/$id"))
    }

    @Test fun pkceMatchesRfc7636TestVector() {
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            Pkce.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
        val token = Pkce.randomToken()
        assertEquals(43, token.length)
        assertNotEquals(token, Pkce.randomToken())
    }

    @Test fun shuffleKeepsSelectedTrackAndNeverDuplicatesOrLosesTracks() {
        val tracks = (1..30).map { track(it.toString()) }
        val shuffled = shuffleKeepingCurrent(tracks, "12", Random(42))
        assertEquals("12", shuffled.first().id)
        assertEquals(tracks.map { it.id }.toSet(), shuffled.map { it.id }.toSet())
        assertEquals(tracks.size, shuffled.size)
        assertNotEquals(tracks, shuffled)
        assertTrue(shuffleKeepingCurrent(emptyList(), "12").isEmpty())
    }

    @Test fun playlistsDeduplicateAndEnforcePlayableSource() {
        val playlist = Playlist(name = "Evening").adding(track("1")).adding(track("1"))
        assertEquals(1, playlist.tracks.size)
        assertEquals(Source.LOCAL, playlist.source)
        assertTrue(playlist.removing("1").tracks.isEmpty())
        assertThrows(IllegalArgumentException::class.java) { playlist.adding(track("2", Source.SPOTIFY)) }
    }

    @Test fun durationHandlesUnknownAndLongTracks() {
        assertEquals("0:00", formatDuration(-1))
        assertEquals("3:05", formatDuration(185999))
        assertEquals("120:00", formatDuration(7200000))
    }
}
