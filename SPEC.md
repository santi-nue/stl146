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

Here is the requested SPEC.md content from section 6 onward in a single copyable Markdown block. It covers private app storage and backup behavior as documented by Android .

markdown


## 6. Project Structure

```text

app/src/main/
├── AndroidManifest.xml
├── java/com/example/nobackupdemo/
│ ├── MainActivity.kt
│ ├── VideoListActivity.kt
│ └── PlayerActivity.kt
└── res/
├── layout/
│ ├── activity_main.xml
│ ├── activity_video_list.xml
│ └── activity_player.xml
├── mipmap-*/
└── values/

```


---

## 7. Manifest Specification

### Activities

Declare:

```xml
<activity
    android:name=".MainActivity"
    android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity>

<activity
    android:name=".VideoListActivity"
    android:exported="false" />

<activity
    android:name=".PlayerActivity"
    android:exported="false"
    android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"
    android:theme="@style/Theme.AppCompat.NoActionBar" />
```

### Theme

Use an AppCompat theme:

```xml
<application
    android:allowBackup="true"
    android:label="NoBackup Video Manager"
    android:theme="@style/Theme.AppCompat.DayNight.NoActionBar">
```

Do not use a leading dot in resource references. Correct:

```xml
@style/Theme.AppCompat.DayNight.NoActionBar
```

Incorrect:

```xml
@style/.Theme.AppCompat.DayNight.NoActionBar
```

### Launcher Icon

Either generate a valid adaptive launcher icon through Android Studio, or omit `android:icon` to use the default. Do not reference `@mipmap/ic_launcher` unless the resource exists.

### Optional Permission

For Android 10 manual path reads only:

```xml
<uses-permission
    android:name="android.permission.READ_EXTERNAL_STORAGE"
    android:maxSdkVersion="29" />
```

and:

```xml
<application
    android:requestLegacyExternalStorage="true">
```

The SAF picker must not depend on this permission.

---

## 8. Storage Specification

Use `context.noBackupFilesDir` exclusively for all imported files.

Do not hardcode:

```kotlin
File("/data/data/com.example.nobackupdemo/no_backup")
```

Always resolve the directory through:

```kotlin
val storageDir = context.noBackupFilesDir
```

Files in this directory:

- Are private to the app.
- Are not included in Android Auto Backup.
- Are not restored on a new device.
- Are deleted on uninstall or clear-data.
- Do not require runtime storage permission to read or write.

---

## 9. MainActivity Specification

### Purpose

Provide the primary import, listing, and navigation screen.

### Layout: `activity_main.xml`

Required components, in vertical order:

| ID | Type | Label or hint |
|---|---|---|
| `sourcePathInput` | EditText | `/sdcard/Download/example.txt` |
| `selectFileButton` | Button | `Select file…` |
| `copyButton` | Button | `Copy to noBackupFilesDir` |
| `listButton` | Button | `List files` |
| `playVideoButton` | Button | `Play a video` |
| `statusText` | TextView | Empty initially |
| `fileListText` | TextView inside ScrollView | Empty initially |

The file list area should consume remaining vertical space using `layout_weight="1"`.

### Responsibilities

- Accept an absolute filesystem path through `sourcePathInput`.
- Open the system file picker through `selectFileButton`.
- Copy the chosen source into `noBackupFilesDir`.
- Display operation status in `statusText`.
- List all files in `noBackupFilesDir` with name and byte size in `fileListText`.
- Launch `VideoListActivity` through `playVideoButton`.
- Perform all file I/O on a background thread.
- Update UI only on the main thread.

### Manual Path Import Behavior

Input: absolute path string.

Validation order:

1. Trim input.
2. Reject empty input.
3. Verify file exists.
4. Verify path is a file, not a directory.
5. Verify the file is readable.
6. Reject copying a file onto itself.
7. Copy using buffered streams.
8. Report success with destination name, size, and absolute path.

Errors must be caught and shown in `statusText`. The app must not crash.

### SAF Import Behavior

Use:

```kotlin
ActivityResultContracts.OpenDocument()
```

Launch with:

```kotlin
arrayOf("video/*")
```

Use `arrayOf("*/*")` if all file types should be selectable.

On result:

1. Ignore null selection.
2. Resolve display name using `OpenableColumns.DISPLAY_NAME`.
3. Fall back to a timestamp-based filename if unavailable.
4. Sanitize the filename.
5. Generate a unique destination if a file with that name exists.
6. Open `contentResolver.openInputStream(uri)`.
7. Copy bytes into `noBackupFilesDir`.
8. Report success or error.

The launcher must be a class-level property:

```kotlin
private val pickFileLauncher = registerForActivityResult(
    ActivityResultContracts.OpenDocument()
) { uri -> ... }
```

Do not declare it inside `onCreate`.

### File Naming Rules

Sanitize invalid characters:

```text
\ / : * ? " < > |
```

Replace each with `_`.

If the resulting name is blank, use:

```text
selected_file
```

### Duplicate Handling

If a destination filename already exists, append a numeric suffix:

```text
movie.mp4
movie (1).mp4
movie (2).mp4
```

Never overwrite an existing file during SAF import.

### File Listing

List every regular file in `noBackupFilesDir`, sorted by name ascending, case-insensitive.

Display format:

```text
filename.ext  —  123456 bytes
```

If empty:

```text
(no files in noBackupFilesDir)
```

---

## 10. VideoListActivity Specification

### Purpose

Show only supported video files and allow playback or deletion.

### Layout: `activity_video_list.xml`

Required components:

| ID | Type | Content |
|---|---|---|
| `videoList` | ListView | Video entries |
| `emptyText` | TextView | `No video files found in noBackupFilesDir.` |
| `deleteVideoButton` | Button | `Delete a video` |

The `ListView` must use `layout_height="0dp"` and `layout_weight="1"`.

The delete button must be placed in this layout, not in `activity_main.xml`.

### Supported Extensions

Case-insensitive matching for:

```text
mp4, m4v, mkv, webm, avi, mov,
3gp, 3g2, ts, m2ts, mts, flv, wmv
```

### Behavior

- Load files in `onCreate` and refresh in `onResume`.
- Show only regular files with matching extensions.
- Sort by filename ascending.
- Display filename plus human-readable size.
- Tap an item to launch `PlayerActivity`.
- Disable the delete button when no videos exist.
- Show `emptyText` and hide the list when empty.

### Delete Flow

1. Tap `deleteVideoButton`.
2. If no videos exist, show a toast.
3. Show an `AlertDialog` listing filenames.
4. On selection, show a second confirmation dialog.
5. Confirmation message must include the filename and state that deletion is permanent.
6. On confirm, call `File.delete()`.
7. If successful, show a toast and refresh the list.
8. If unsuccessful, show a toast explaining the file may be in use.
9. Never delete without confirmation.

---

## 11. PlayerActivity Specification

### Purpose

Play a selected local video in immersive full-screen mode.

### Input

Receive the absolute file path through an intent extra:

```kotlin
const val EXTRA_VIDEO_PATH = "extra_video_path"
```

### Layout: `activity_player.xml`

A single full-screen `PlayerView`:

```xml
<androidx.media3.ui.PlayerView
    android:id="@+id/playerView"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@android:color/black"
    app:resize_mode="fit"
    app:surface_type="surface_view"
    app:use_controller="true" />
```

### Playback Requirements

- Build an `ExoPlayer` instance in `onStart`.
- Release it in `onStop`.
- Preserve playback position and play/pause state across stop/start.
- Set movie audio attributes with audio focus handling.
- Use `MediaItem.fromUri(file.toURI().toString())`.
- Set `repeatMode = Player.REPEAT_MODE_OFF`.
- Prepare and start playback.
- Show a toast on `PlaybackException`.

### Controls

- Use the default Media3 controller.
- Set:

```kotlin
playerView.useController = true
playerView.controllerAutoShow = true
playerView.controllerShowTimeoutMs = 3000
```

- Do not override the player surface click listener to toggle playback.
- The controller must provide play/pause, seek, and time display.
- Controls may hide after 3 seconds and reappear on tap.

### Full-Screen Requirements

- Call `WindowCompat.setDecorFitsSystemWindows(window, false)`.
- Hide status and navigation bars with `WindowInsetsControllerCompat`.
- Use `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`.
- Re-hide bars in `onWindowFocusChanged(true)`.
- Use `FLAG_KEEP_SCREEN_ON`.
- Allow display cutout rendering on Android 9+ with `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`.
- Do not show an action bar.

The player must remain edge-to-edge with no persistent system bars.

---

## 12. Threading and Lifecycle Rules

- All file reads, writes, deletes, and directory scans must run off the main thread.
- Use a single-thread executor or coroutine `Dispatchers.IO`.
- All UI updates must use `runOnUiThread` or dispatch to the main thread.
- Shut down the executor in `onDestroy`.
- Never leak an Activity through a background task.
- Release ExoPlayer in `onStop`.
- Do not access views from a background thread.

---

## 13. Error Handling Requirements

The app must handle these without crashing:

| Condition | Expected behavior |
|---|---|
| Empty source path | Show validation message |
| Source file missing | Show error message |
| Source is a directory | Show error message |
| Source unreadable | Show error message |
| SAF selection cancelled | Show “No file selected” or no-op |
| Input stream unavailable | Show copy failure |
| Destination write failure | Show copy failure |
| No videos present | Show empty state, disable delete |
| Delete fails | Show toast, keep file listed |
| Video missing at playback | Toast and finish player |
| Playback error | Toast with error code name |
| Missing intent extra | Finish activity safely |
| Permission denied | Explain that the path cannot be read |

No uncaught exceptions are allowed in normal user flows.

---

## 14. UI and UX Requirements

- Use clear button labels.
- Show a visible status message after every import attempt.
- Use toasts for short confirmations and dialogs for destructive actions.
- Use black background for the player.
- Use monospace font for the file listing.
- Keep the delete button at the bottom of the video list screen.
- Disable controls that cannot act, such as delete when no videos exist.
- Do not block the UI during large copies.

---

## 15. Security and Privacy Requirements

- Do not request `MANAGE_EXTERNAL_STORAGE`.
- Do not use root commands.
- Do not read `/data/data/<other.package>`.
- Do not add internet permission.
- Do not include analytics, ads, or trackers.
- Keep all imported files inside `noBackupFilesDir`.
- Use SAF for shared-storage access.
- Never log full file contents.
- Do not expose files through a `FileProvider` unless explicitly added later.

---

## 16. Build Configuration

The app module must:

- Apply `com.android.application`.
- Apply `org.jetbrains.kotlin.android`.
- Set `namespace = "com.example.nobackupdemo"`.
- Set `compileSdk = 35`.
- Set `minSdk = 23`.
- Set `targetSdk = 29` if legacy path support is required, otherwise 34+.
- Enable View Binding only if the implementation uses it; otherwise use `findViewById`.
- Build without unresolved references or missing resources.

---

## 17. Acceptance Criteria

The implementation is complete when all of the following are true:

- [ ] The project builds and installs on Android 10.
- [ ] The app launches without crashing.
- [ ] A valid absolute path can be copied into `noBackupFilesDir`.
- [ ] An invalid path produces a readable error and no crash.
- [ ] The SAF picker opens and returns a file.
- [ ] A picked file is copied with its original display name.
- [ ] Duplicate filenames receive numeric suffixes.
- [ ] The main screen lists stored files with sizes.
- [ ] The Play a video button opens the video list.
- [ ] Only supported video extensions appear.
- [ ] Tapping a video opens the player.
- [ ] Video playback starts automatically.
- [ ] Play/pause controls are visible and functional.
- [ ] Controls auto-hide after approximately 3 seconds.
- [ ] Status and navigation bars are hidden during playback.
- [ ] Swiping from an edge temporarily reveals system bars.
- [ ] Rotating the device does not crash the player.
- [ ] Playback position is preserved after stop/start.
- [ ] The delete flow requires confirmation.
- [ ] Deleted videos disappear from the list.
- [ ] Deleting a missing or locked file does not crash.
- [ ] No storage permission is requested for SAF import.
- [ ] No root access is required.
- [ ] `README.md` documents setup and usage.

---

## 18. Test Cases

### Import Tests

1. Copy a valid text file by path.
2. Copy a valid MP4 by path.
3. Enter an empty path.
4. Enter a nonexistent path.
5. Enter a directory path.
6. Enter an unreadable path.
7. Select a file using SAF.
8. Cancel the SAF picker.
9. Import two files with the same name.
10. Import a file with invalid filename characters.

### Listing Tests

1. List an empty directory.
2. List one file.
3. List multiple files and verify sorting.
4. Verify byte sizes are correct.

### Playback Tests

1. Play an MP4.
2. Play an MKV.
3. Play a file with no video track.
4. Play a corrupted file.
5. Rotate during playback.
6. Background and resume the app.
7. Verify controls appear on tap.
8. Verify controls hide after timeout.
9. Verify no system bars are visible.

### Deletion Tests

1. Delete with confirmation.
2. Cancel deletion.
3. Delete when no videos exist.
4. Attempt to delete a file held open by the player.

---

## 19. Documentation Deliverables

Generate:

- `README.md` with overview, features, dependencies, setup, usage, troubleshooting, and limitations.
- `SPEC.md` containing this specification.
- Source code with no placeholder comments such as `TODO` or `implement later`.
- All imports resolved.
- All string resources or hardcoded strings consistent with this spec.

---

## 20. LLM Generation Constraints

When generating the project, the LLM must:

- Produce complete compilable Kotlin files.
- Include all required imports.
- Declare every Activity in the manifest.
- Place `deleteVideoButton` in `activity_video_list.xml`.
- Use `context.noBackupFilesDir`, never a hardcoded `/data/data/...` path.
- Use `registerForActivityResult` as a class-level property.
- Extend `AppCompatActivity`, not plain `Activity`.
- Avoid `@style/.Theme...` typos.
- Avoid `@mipmap/ic_launcher` unless the icon exists.
- Enable the ExoPlayer controller.
- Hide system bars without hiding the controller.
- Handle all file operations off the main thread.
- Catch and report all expected exceptions.
- Avoid requesting unnecessary permissions.
- Keep the implementation dependency-light.
- Ensure every acceptance criterion is satisfied.

---

## 21. Future Enhancements

Not required for the initial build:

- Copy progress bar.
- Video thumbnails.
- Rename and multi-select delete.
- Resume playback per file.
- Subtitle and audio-track selection.
- Gesture seeking and double-tap to skip.
- Export to shared storage through MediaStore.
- Unit tests for sanitization and collision handling.

---

## 22. License

MIT License. Include the standard MIT text in `README.md`.

