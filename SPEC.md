# SPEC.md — NoBackup Video Manager

## 1. Project Summary

Build a native Android application in Kotlin that stores user-imported files in the app's private `noBackupFilesDir`, lists them, plays video files in immersive full-screen mode using Media3 ExoPlayer, and deletes selected videos with confirmation.

The app must work on Android 10 (API 29) and newer without root. It must not depend on access to the system `/data/` partition or other apps' private data.

Package name: `com.example.nobackupdemo`

App name: `NoBackup Video Manager`

---

## 2. Goals

- Demonstrate private app storage using `context.noBackupFilesDir`.
- Import files through two methods:
  - A manually typed absolute filesystem path.
  - The Android Storage Access Framework document picker.
- Display all stored files with names and sizes.
- Detect and list supported video files.
- Play selected videos with ExoPlayer in full-screen immersive mode.
- Provide standard playback controls: play, pause, seek, and time display.
- Delete stored videos safely with confirmation.
- Require no root access.
- Require no broad storage permission for the document-picker workflow.

---

## 3. Non-Goals

The generated app must not attempt to:

- Read the system `/data/` partition.
- Read other apps' private data.
- Bypass Android sandboxing or SELinux.
- Require root, Magisk, or Xposed.
- Request `MANAGE_EXTERNAL_STORAGE`.
- Implement cloud sync, backup, or restore.
- Implement video editing, transcoding, or streaming.
- Implement user accounts or networking.

---

## 4. Target Environment

| Item | Requirement |
|---|---|
| Language | Kotlin |
| UI | XML layouts with AppCompat |
| Minimum SDK | 23 |
| Compile SDK | 35 |
| Target SDK | 29 for legacy path support, or 34+ with SAF-only path behavior |
| Device tested | Android 10, non-rooted |
| Architecture | Simple Activity-based, no DI framework |
| Threading | Background executor for all file I/O |
| Persistence | App-private files only |

If `targetSdk` is greater than 29, the manual `/sdcard/...` path import cannot work on Android 11+ and must display a clear error. The SAF picker must remain fully functional.

---

## 5. Required Dependencies

Use these exact artifacts or compatible stable versions:

```kotlin
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    implementation("androidx.media3:media3-ui:1.11.2")
}
```

Do not add networking, database, Compose, Hilt, Room, or navigation libraries.

---

## 6. Project Structure
