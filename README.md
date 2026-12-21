# Shutterproof

One-tap, timestamped photo proof for the things you always double-check: the stove, the
front door, the hair straightener, where you parked. Snap it once and stop wondering.

**[Download the APK](https://github.com/klopem/Remido/raw/main/apk/shutterproof.apk)** (version 0.1.0, 3.6 MB, Android 8.0 or later) ·
[How to install](#install) · [All releases](https://github.com/klopem/Remido/releases)

- **One tap from anywhere:** home-screen widgets, a Quick Settings tile and launcher shortcuts
  open the camera straight on the right checkpoint. The volume keys work as a shutter.
- **The shutter says what you're proving:** the button reads "Stove is OFF", so every photo
  answers one question.
- **Leaving routine:** checks every routine checkpoint in one go as you head out.
- **Never stale:** a proof counts only until it expires, and its day and time are always shown
  with it, so an old photo can't pass for today's.
- **Photos delete themselves:** "until the day ends" proofs go when a new day starts (4 a.m. by
  default, and never sooner than 12 hours after the photo). "Until I clear it" proofs, for
  parking spots and lockers, stay until you clear them.

## Install

1. On your phone, tap **[Download the APK](https://github.com/klopem/Remido/raw/main/apk/shutterproof.apk)**, then open the downloaded file.
2. If Android asks, allow installing apps from your browser or Files app, then tap **Install**.
3. If Google Play Protect warns about an unknown app, tap **More details**, then
   **Install anyway**.

This is an early version that hasn't been tested on many phones yet.

In Brazil, Indonesia, Singapore and Thailand, Android blocks apps from unregistered developers
by default. There, install it from a computer with `adb install shutterproof.apk`, or turn on
Android's one-time "advanced flow" for apps from unverified developers.

Signing certificate SHA-256:
`06:51:B5:E5:8C:2C:14:E3:43:49:A5:82:3C:83:17:31:DA:65:61:16:B0:E2:D7:5B:22:A7:A1:AE:52:A5:52:7E`

## Privacy

Shutterproof is built so it *cannot* leak your photos:

| What | How |
| --- | --- |
| No network access | `INTERNET` is stripped from the merged manifest (`tools:node="remove"`), and the `verify<Variant>NoInternet` Gradle task fails any build whose merged manifest requests it. |
| No gallery, no shared storage | Photos live in the app's private `files/proofs` folder. No storage permission is requested. |
| No metadata | Photos are re-encoded from a bitmap, so they carry no EXIF (no location, no device details). |
| No backups or phone transfers | `allowBackup="false"` plus data-extraction rules that exclude everything. |
| No Recents thumbnails | On Android 13+ the app's screens are hidden from the Recents preview. |
| Automatic deletion | An inexact alarm deletes each proof when it expires, with a periodic WorkManager job as a safety net. The UI never relies on deletion having happened. |

**Permissions:** `CAMERA` is the only runtime permission. `RECEIVE_BOOT_COMPLETED` re-arms
deletion after a reboot. WorkManager (used by the Glance widgets) also adds `WAKE_LOCK`,
`FOREGROUND_SERVICE` and `ACCESS_NETWORK_STATE`. None of these allow network access.

## Build

Requirements: JDK 17 or newer and the Android SDK with platform 37.2 (Android Studio installs
both). Then:

```bash
./gradlew assembleDebug
```

The APK is in `app/build/outputs/apk/debug/`. Run the checks with:

```bash
./gradlew testDebugUnitTest lintDebug
```

The tests run on the JVM, so they need no device or emulator. The screen tests save screenshots
to `app/build/screenshots/`.

### Release APK

Every release must be signed with the same key, or it won't install over the previous version.
Keep the key file and its password outside the repository, and never commit them.

1. For an update, raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Put the key file and `keystore.properties` in the project root (both are in `.gitignore`):

   ```properties
   storeFile=shutterproof-release.jks
   storePassword=…
   keyAlias=shutterproof
   keyPassword=…
   ```

   For a fork, create your own key instead:

   ```bash
   keytool -genkeypair -v -keystore shutterproof-release.jks -alias shutterproof -keyalg RSA -keysize 4096 -validity 10000
   ```

3. Build:

   ```bash
   ./gradlew assembleRelease
   ```

4. Copy `app/build/outputs/apk/release/app-release.apk` to `apk/shutterproof.apk`, which the
   download link points to, and commit it.
5. To add it to the [releases page](https://github.com/klopem/Remido/releases), open the
   **Actions** tab, choose **Publish release** and click **Run workflow**. It checks the APK's
   version and signing key, then creates the release with the APK attached.

The package name is `io.github.klopem.shutterproof`. Keep it: Android treats a different package
name as a different app. Google's Android developer verification ties sideloaded apps to a
registered developer and package name. It applies in Brazil, Indonesia, Singapore and Thailand
since September 30, 2026, and worldwide from 2027; register before then, or people will need
`adb` or Android's advanced flow to install the app.

## How it fits together

```
app/src/main/java/app/shutterproof/
├── domain/        Expiry rules, checkpoint state, presets (pure Kotlin, unit-tested)
├── data/          Room database, photo storage, settings (DataStore), CheckRepository
├── capture/       CaptureActivity: CameraX screen for one checkpoint or the routine
├── ui/            Compose screens: board, viewer, checkpoints, editor, settings, onboarding
├── widget/        Glance widgets: status list and a 1×1 one-tap button
├── tile/          Quick Settings tile
├── shortcuts/     Launcher shortcuts
└── housekeeping/  Expiry alarm, boot/time-zone receivers, safety-net worker
```

- `CheckRepository` is the only code that changes data. After each change it asks
  `Housekeeping` to re-arm the alarm and refresh widgets, the tile and shortcuts.
- `CaptureActivity` runs in its own task and stays out of Recents, so closing it returns you to
  the home screen or app you came from.
- Unit tests cover the expiry rules, including daylight-saving changes. Screen tests
  (Robolectric) render the board, viewer, editor, settings and onboarding with sample data.
- Suggested emoji are limited to ones the phone's own font can draw, because widgets, the tile
  and shortcuts are drawn by the system and would show newer emoji as empty boxes.

## Ideas for later

- Optional app lock (biometric) for the viewer.
- A short history ("checked 3 times today") without keeping old photos.
- Location-based reminder to run the Leaving routine.
- Wear OS tile.
