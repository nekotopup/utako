# Yuuna Music

A native Android music app built with Kotlin, Jetpack Compose, and Media3. Android 8.0 or newer.

The liquid glass theme takes inspiration from [the Yuuna website](https://yuuna-san-web.vercel.app): lavender and teal ambient light, translucent rounded surfaces, thin borders, and serif headings. Dark and warm light themes are also included.

## Build an APK on GitHub

1. Push this entire project directory to a GitHub repository, including the hidden `.github/workflows/android.yml` file and `gradle/wrapper/gradle-wrapper.jar`.
2. Put the workflow on the repository's default branch, then open **Actions → Build Android APK → Run workflow**. Leave **signed_release** unchecked for the first build. The workflow also runs on pushes and pull requests.
3. Once it succeeds, download **Yuuna-Music-debug-…** from the run’s **Artifacts**.
4. Extract the ZIP and install `app-debug.apk` on your Android phone.

No API credentials or signing secrets are required for the debug APK. The workflow runs core unit tests and Android lint before building. It uses Java 17, Gradle 8.11.1, Android Gradle Plugin 8.9.2, Kotlin 2.1.20, and Android SDK 35.

If a run fails, open its failed step to see the error and download **Android-check-reports-…** when available. If **Run workflow** is missing, check that `.github/workflows/android.yml` is on the default branch and that GitHub Actions is enabled for the repository.

## Features

- Scan and play local audio with background playback, audio focus, headphone disconnect handling, lock-screen controls, and a media notification.
- Save YouTube Music links and play videos through the official visible YouTube embedded player.
- Optional YouTube Data API search.
- Connect Spotify using OAuth with PKCE. Search tracks, import accessible playlists, and control playback on an active Spotify device.
- Add Spotify track links and open them in Spotify without API credentials.
- Persistent playlists, favorites, and recently played songs.
- Shuffle, repeat all, repeat one, seeking, and queue controls.
- Automatic plain or synchronized lyrics from LRCLIB; import `.lrc` / `.txt` or paste your own lyrics. Tap synchronized lines to seek.
- Dark, light, and liquid glass themes.
- A Dynamic Island style mini-player inside the app, configurable in Settings.

## Set up Spotify

1. Create an app in the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard).
2. Register **exactly** this redirect URI:

   `com.yuuna.music://spotify/callback`

3. In Yuuna **Settings**, enter the app’s **Client ID**, then select **Save & connect Spotify**.
4. Open Spotify and start a song on your phone or another Spotify Connect device before using playback controls in Yuuna.

A client secret is never needed or stored. Spotify tokens and the OAuth verifier are encrypted using Android Keystore. Developer-mode apps are subject to Spotify’s current account eligibility, user allowlist, quota, and endpoint restrictions. Add your Spotify account to your developer app’s allowlist when required. Spotify playback controls require **Premium** and an **active device**; audio plays through Spotify. This project does not extract or download Spotify audio.

Imported playlists are copies saved inside Yuuna. Editing them changes the Yuuna copy. Spotify remote queues use up to 100 tracks per play request. The API supports the current playlist items endpoint and falls back to the older tracks endpoint where available.

## Set up YouTube Music

Music links work without a key. In **Library → YouTube → Add link**, paste a video URL from `music.youtube.com`, `youtube.com`, or `youtu.be`.

For search inside Yuuna, enable **YouTube Data API v3** in [Google Cloud](https://console.cloud.google.com/apis/library/youtube.googleapis.com), create an API key, and save it in **Settings**. Restrict the key to YouTube Data API v3 and configure quotas appropriate to your use. Credentials are supplied by each user and are never bundled in the APK.

YouTube Music has no public API for full account-library playback. This app integrates video links, official YouTube search, and the official embedded player. YouTube playback stays visible and pauses when Yuuna goes into the background. Videos with embedding disabled can be opened in YouTube Music instead. Automatic matching of lyrics for YouTube videos can be less accurate because titles and channel names may differ from song metadata.

## Playlists and lyrics

Create a playlist in **Playlists**, then open a track’s **⋯ → Add to playlist**. A playlist uses the provider of its first track, so its entire queue can play through that provider. You can rename playlists, remove tracks, or delete a playlist without deleting audio files.

In the full player, choose **Lyrics**. If automatic lookup finds no lyrics, choose **Add lyrics**, paste text, or import a file. Lyrics are saved per track. Example LRC:

```lrc
[00:12.50]The first line
[00:18.00]The next line
```

Favorites are marked in the library; use the Favorites filter to see them. Recent tracks appear on Home. Theme, player, and lyrics preferences persist between launches.

## Optional signed release

The default workflow produces an installable APK with Android’s debug signing key. For a stable release signing identity, create your own keystore and add these GitHub repository **Actions secrets**:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Your keystore encoded as base64 |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Signing key alias |
| `ANDROID_KEY_PASSWORD` | Signing key password |

Run the workflow with **signed_release** enabled, or push a `v*` tag. Download the additional **Yuuna-Music-release-…** artifact. Keep your keystore backed up to sign future app updates. A requested release fails if its signing secrets are incomplete; it never falls back to a debug key. The workflow uploads build artifacts and does not publish a store release.

## Local development

With Java 17 and Android SDK 35 installed:

```sh
./gradlew :core:test :app:lintDebug :app:assembleDebug
```

Windows: use `gradlew.bat`. Android Studio can import the repository directly. Keep your SDK path in an untracked `local.properties` file or set `ANDROID_HOME`.

## Privacy

Local library metadata, playlists, favorites, imported lyrics, settings, and recent history stay in app-private storage. App backup is disabled. Online artwork contacts the artwork host; search and playback contact Google/YouTube or Spotify. Automatic lyric lookup sends song title, artist, album, and duration to [LRCLIB](https://lrclib.net). Automatic lyrics can be turned off in Settings. No analytics or advertising SDKs are included.

This is an independent app and is not affiliated with Spotify, YouTube, or Apple.
