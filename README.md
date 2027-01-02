<img src="docs/assets/logo.png" alt="Flacify" width="64" height="64" />

# Flacify

An offline music player for Android, built for your local music collection.

[Download APK](https://github.com/santhoshh-r/Flacify/releases/latest/download/Flacify.apk) · [Website](https://santhoshh-r.github.io/Flacify/)

<p align="left">
  <img src="docs/assets/screenshots/now-playing.jpg" width="180" alt="Flacify Now Playing screen" />
  <img src="docs/assets/screenshots/home.jpg" width="180" alt="Flacify Home screen" />
  <img src="docs/assets/screenshots/songs.jpg" width="180" alt="Flacify Songs list" />
  <img src="docs/assets/screenshots/albums.jpg" width="180" alt="Flacify Albums grid" />
</p>

## Features

- Offline local playback with AndroidX Media3
- Lossless audio support (FLAC, WAV, ALAC, AIFF) and standard local formats
- Library browsing by songs, albums, artists, favorites and playlists
- Synchronized local `.lrc` lyrics and plain-text lyrics import
- Built-in equalizer, bass boost (when supported by device) and sleep timer
- Dark OLED and warm paper light themes with curated color palettes

## Build

Requires JDK 21 and Android SDK 36 (`minSdk 29`, `targetSdk 36`).

```bash
./gradlew testPlayDebugUnitTest testDirectDebugUnitTest
./gradlew bundlePlayRelease     # Google Play build (no self-updater)
./gradlew assembleDirectRelease # Direct GitHub sideload build
```

Play release output: `app/build/outputs/bundle/playRelease/app-play-release.aab` (requires `keystore.properties` or `FLACIFY_KEYSTORE_*` env vars; see `keystore.properties.example`).

## License

[Apache License 2.0](LICENSE) — Copyright 2026 Santhosh Reddy.
