# NoBackup Video Manager

An Android app that copies files into the app's private `noBackupFilesDir`, lists them, plays videos in immersive full screen with Media3 ExoPlayer, and deletes them safely.

Built for Android 10 (API 29) and newer. No root required.

---

## Overview

Android apps have several private storage locations under `/data/data/<package>/`. This project focuses on `noBackupFilesDir`, a directory that behaves like `filesDir` but is never included in Android Auto Backup.

The app provides a simple workflow:

1. Import a file by typing a filesystem path.
2. Import a file using the system document picker.
3. List every file stored in `noBackupFilesDir`.
4. Select a video and play it in full-screen immersive mode.
5. Delete a stored video with confirmation.

Because the files live in app-private storage, no storage permission is needed for normal operation.

---

## Features

- Copy a file from an absolute path into `noBackupFilesDir`.
- Pick a file through the Storage Access Framework (`OpenDocument`).
- Preserve the original filename, sanitized for filesystem safety.
- Avoid overwriting existing files by appending `(1)`, `(2)`, etc.
- List all stored files with sizes.
- Filter and display supported video files.
- Play videos with Media3 ExoPlayer.
- Hide status and navigation bars for true full-screen playback.
- Support display cutouts and notch areas.
- Tap the video to pause or resume.
- Delete a video through a confirmation dialog.
- Handle file I/O on a background thread.
- No root and no broad storage permission required.

---

## Requirements

| Item | Value |
|---|---|
| Minimum SDK | 21 or higher recommended |
| Target device | Android 10 (API 29) and newer |
| Language | Kotlin |
| UI | XML layouts with AppCompat |
| Video engine | AndroidX Media3 ExoPlayer |
| Root | Not required |

---

## Dependencies

Add these to `app/build.gradle.kts`:

```kotlin
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    implementation("androidx.media3:media3-ui:1.11.2")
}
```

Groovy equivalent:

```groovy
dependencies {
    implementation 'androidx.appcompat:appcompat:1.7.0'
    implementation 'androidx.core:core-ktx:1.13.1'
    implementation 'androidx.activity:activity-ktx:1.9.3'
    implementation 'androidx.media3:media3-exoplayer:1.11.2'
    implementation 'androidx.media3:media3-ui:1.11.2'
}
```

---

## Project Structure
