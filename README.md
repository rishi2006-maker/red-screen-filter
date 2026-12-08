# RED: deep red screen filter for Android

RED puts an adjustable deep red filter over your whole screen. That is all it does.

- One big **ON/OFF** button
- **Intensity** slider (0–100%) with presets: 25% Mild · 50% Medium · 75% Strong · 100% Maximum
- Optional **daily schedule** (on time / off time). Schedules that cross midnight work, such as 21:00 → 07:00.
- Stays on when you leave the app and comes back after a reboot
- Free and offline. No ads, no analytics, no accounts, and no `INTERNET` permission at all.

Requires Android 8.0 (API 26) or newer.

## ⬇️ Download

**[Download RED.apk](https://github.com/rishi2006-maker/red-screen-filter/releases/latest/download/RED.apk)**. Open this link on your phone, then see the install steps below.

---

## Install the APK on your phone

1. Copy the APK to your phone, for example by USB, a cloud drive or email to yourself.
   - Use `app-debug.apk`, or `app-release.apk` if you built a signed release.
   - Do **not** use `app-release-unsigned.apk`. Android refuses to install unsigned APKs.
2. Open the APK in the phone's **Files** app.
3. Android asks you to allow installs from that app (**Settings → Install unknown apps**). Allow it, go back and tap **Install**.
4. If Google Play Protect warns that it doesn't recognise the app, tap **More details → Install anyway**. This is normal for any app that isn't from the Play Store.

You can also install over USB with debugging enabled:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### First run

1. Tap **ON**. Android opens **Display over other apps**. Enable it for RED and press Back.
   The filter turns on automatically.
   **If the switch is greyed out** (Android 13+ "Restricted setting" for apps installed from an APK):
   open **Settings → Apps → RED**, tap **⋮** in the top-right corner, choose **Allow restricted settings**
   and confirm. Then tap **ON** in RED again. The **Open App info** button in RED takes you straight there.
2. On Android 13+, allow notifications. RED then shows a small "Red filter is on" notification
   with a **Turn off** button. The filter works even if you decline.
3. If you use the schedule on Android 12+, tap the hint to allow **Alarms & reminders**. The
   filter then switches exactly on time. Without it, Android may delay the switch by up to 10 minutes.

---

## Build it yourself

### Option A: Android Studio (easiest)

1. Install [Android Studio](https://developer.android.com/studio) (Ladybug 2024.2 or newer).
2. **File → Open** and select this `RED` folder. Let Gradle sync. It downloads everything it needs.
3. **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. Click **locate** in the popup. The APK is at:

```
app/build/outputs/apk/debug/app-debug.apk
```

### Option B: command line

Requirements: JDK 17 or newer, and the Android SDK with Platform 35 (Android Studio installs it).
Point Gradle at the SDK with `ANDROID_HOME` or a `local.properties` file containing
`sdk.dir=/path/to/Android/Sdk`.

```bash
./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # schedule logic unit tests
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

### Option C: GitHub Actions (no local setup)

Push this folder to a GitHub repository. The included workflow
(`.github/workflows/build-apk.yml`) runs the tests and builds the APKs on every push.
Download them from the run's **Artifacts** section as `RED-apk.zip`.

### APK output paths

| Build | Path |
|---|---|
| Debug | `app/build/outputs/apk/debug/app-debug.apk` |
| Release (signed) | `app/build/outputs/apk/release/app-release.apk` |
| Release (no key configured) | `app/build/outputs/apk/release/app-release-unsigned.apk` (not installable) |

The debug APK is signed with the standard debug key and installs fine. The release APK is
shrunk with R8, which makes it considerably smaller.

### Signed release APK

```bash
./make-release-key.sh     # creates release.jks + keystore.properties (both git-ignored)
./gradlew assembleRelease
```

Or create `keystore.properties` by hand:

```properties
storeFile=release.jks
storePassword=...
keyAlias=red
keyPassword=...
```

**Back up `release.jks` and its password.** Android only installs an update over an existing
install if it is signed with the same key.

To sign in GitHub Actions, add these repository secrets: `RED_KEYSTORE_BASE64`
(the output of `base64 -w0 release.jks`), `RED_KEYSTORE_PASSWORD`, `RED_KEY_ALIAS` and `RED_KEY_PASSWORD`.

---

## How it works

| File | Role |
|---|---|
| `OverlayService.kt` | Foreground service that adds a full-screen `TYPE_APPLICATION_OVERLAY` window. The window is `FLAG_NOT_TOUCHABLE` and `FLAG_NOT_FOCUSABLE`, so every touch passes through. Intensity sets the window alpha and updates live. |
| `FilterController.kt` | Turns the filter on and off, checks the permission, and keeps the saved state and the service in sync. |
| `Scheduler.kt` / `ScheduleMath.kt` | Two `AlarmManager` alarms per day. Each one re-arms itself for the next day. Nothing runs between alarms. |
| `AlarmReceiver.kt` | Handles the on/off alarms. |
| `SystemEventReceiver.kt` | Re-arms alarms and restores the filter after a reboot, an app update, or a time or time-zone change. |
| `Prefs.kt` | `SharedPreferences` holding enabled, intensity, schedule and times. |
| `MainActivity.kt` / `RedScreen.kt` | The single Compose screen. |

### Reliability details

- **Touches never blocked.** Android 12+ silently blocks touches through other apps' overlays that are more than 80% opaque. RED caps the window alpha at 0.79, so 100% intensity is the strongest filter that still lets every touch through.
- **Permission revoked while running.** The service watches the overlay permission through `AppOpsManager` and shuts down cleanly. Opening the app re-checks it as well.
- **Process killed.** The service is `START_STICKY`, and opening the app restarts it if the filter should be on.
- **Background start refused** (Android 12+ restrictions, mostly when exact alarms aren't allowed). RED posts a "Tap to turn the red filter on" notification instead of crashing.
- **Android Go devices** don't support overlays at all. RED shows a message instead of crashing.

### Known platform limits

- Android always draws the notification shade, the lock screen and some system dialogs (such as permission prompts) above app overlays. The filter can't tint those. This applies to every overlay-based filter.
- Screenshots don't include the overlay.
- A colour overlay tints the screen. It can't remove blue light the way a display-level
  colour matrix does. On many phones, the built-in **Settings → Accessibility → Colour correction / Colour filter** can be combined with RED for even stronger results.

## Permissions

| Permission | Why |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Draw the filter over other apps |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the filter alive in the background |
| `POST_NOTIFICATIONS` | "Filter is on" notification with a Turn off button (optional) |
| `RECEIVE_BOOT_COMPLETED` | Restore the filter and schedule after a reboot |
| `SCHEDULE_EXACT_ALARM` | Switch the schedule on time (optional) |

`INTERNET` is explicitly removed from the merged manifest.
