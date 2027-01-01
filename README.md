<p align="center">
  <img src="assets/logo-banner.svg" alt="MediaFlow Banner" width="100%" />
</p>

# MediaFlow — Android Video & Audio Downloader & Offline Media Converter

**MediaFlow** (`com.mediaflow.downloader`) is a native Android application built with Kotlin and Jetpack Compose (Material 3) for downloading video/audio from supported links using bundled `yt-dlp` (`youtubedl-android`) and converting local media files offline with bundled `FFmpeg`.

## Features

- **URL Preview & Video Downloader**
  - Inspect video, social, and web links via `yt-dlp` (`youtubedl-android`) to preview thumbnail, title, creator, extractor badge, duration, max resolution, and estimated file sizes.
  - Download MP4 video in selectable quality: **Best Available**, **1080p**, **720p**, **480p**, or **360p**.
  - Receive links directly from the Android system Share menu (`Intent.ACTION_SEND`, `text/plain`).
- **Audio Extraction**
  - Extract audio tracks to **MP3**, **M4A**, or lossless **WAV** (16-bit 44.1 kHz stereo PCM).
  - Selectable bitrate (**320 kbps**, **192 kbps**, **128 kbps**) with embedded metadata and thumbnails for MP3/M4A.
- **Offline Local File Converter**
  - Pick local `video/*` or `audio/*` files through Android's Storage Access Framework (`OpenDocument`).
  - Inspect file size and duration via `MediaMetadataRetriever` and transcode offline on-device using bundled `libffmpeg.so` (`libmp3lame`, `aac`, `pcm_s16le`, `libx264` + `+faststart`) with live progress parsed from `-progress pipe:1`.
- **Batch Queue & Foreground Processing**
  - Multi-line batch URL enqueue bottom sheet.
  - Persistent queue & history backed by **Room** (up to 2 concurrent jobs).
  - Android 14/15 compliant `dataSync` foreground service (`MediaProcessingService`) with live notification progress.
  - Cancel, retry, delete, clear finished, and Open/Share actions for completed items saved to `Downloads/MediaFlow/`.
- **In-App Engine Updater**
  - View `yt-dlp` and FFmpeg readiness status and update the `yt-dlp` extractor from the in-app **Engine & Storage** sheet.

## Tech Stack

- **Language:** Kotlin `2.0.21` (Java 17 bytecode)
- **UI:** Jetpack Compose + Material 3 (BOM `2024.12.01`), Navigation Compose, Coil `2.7.0`
- **Persistence:** Room `2.6.1` with KSP `2.0.21-1.0.28`
- **Async:** Kotlin Coroutines & `StateFlow`
- **Media Engine:** `io.github.junkfood02.youtubedl-android:library:0.18.1` & `ffmpeg:0.18.1`
- **Android SDK:** `minSdk = 24`, `compileSdk = 35`, `targetSdk = 35`

## Project Structure

```text
media-downloader/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/mediaflow/downloader/
│       │   │   ├── MediaFlowApp.kt
│       │   │   ├── MainActivity.kt
│       │   │   ├── data/          # Room DB, MediaEngineManager, MediaStorageExporter
│       │   │   ├── domain/        # Models, YtDlpOptionBuilder, FfmpegCommandBuilder, utils
│       │   │   ├── service/       # MediaTaskQueueManager, MediaProcessingService
│       │   │   └── ui/            # MainViewModel, Material 3 theme, Compose screens
│       │   └── res/               # Adaptive icons, FileProvider paths, strings, themes
│       └── test/
│           └── java/com/mediaflow/downloader/
│               ├── FfmpegCommandBuilderTest.kt
│               ├── UrlAndFormatUtilsTest.kt
│               └── YtDlpOptionBuilderTest.kt
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
└── settings.gradle.kts
```

## Prerequisites

- **JDK 17+** (tested with OpenJDK 21)
- **Android SDK** with **Platform 35** and **Build-Tools 35.0.0**
- Configure your SDK path via `ANDROID_HOME` or a local `local.properties` file:
  ```properties
  sdk.dir=/path/to/Android/Sdk
  ```

## Build, Test & Install

```bash
# Run unit tests, Android Lint, and build debug APKs (per-ABI + universal)
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Generated debug APKs appear under `app/build/outputs/apk/debug/`:
- `app-arm64-v8a-debug.apk` (recommended for most modern Android phones)
- `app-armeabi-v7a-debug.apk` (older 32-bit ARM devices)
- `app-x86_64-debug.apk` / `app-x86-debug.apk` (emulators & x86 devices)
- `app-universal-debug.apk` (all ABIs bundled)

Install on a connected device with USB debugging enabled:

```bash
adb install app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

## Responsible Use Notice

Download and convert only media that you own, created, or have explicit permission to save for offline use, and comply with applicable copyright laws and each platform's terms of service.
