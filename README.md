# Azverta 🎧

Azverta is an Android music player with a dark glass-inspired interface.

## Current features
- Import audio files from device storage using Android's document picker.
- Play, pause, and skip through the imported queue.
- Glass-inspired dark UI built with Jetpack Compose.
- GitHub Actions workflow to build a debug APK.

## Tech stack
- Kotlin
- Jetpack Compose + Material 3
- AndroidX Media3 ExoPlayer
- Android SDK 36

## Build
Push to `main` or run the **Android APK** workflow manually in GitHub Actions.
The generated APK is available as the `Azverta-debug` workflow artifact.

## Status
Early development. Online catalog, background playback/media notification, library scanning, playlists, and full player screen are planned.
