# Wave Launcher

A real Android home-screen launcher (native Kotlin, no third-party dependencies, fully offline).

- Package: `com.wavetech.launcher`
- Min SDK 23 · Target/Compile SDK 32 (built for Android 12 / XOS 12, e.g. Infinix X669C)

## Features
- Registers as a **HOME** app (`MAIN` + `HOME` + `DEFAULT` intent filter) and appears in Android's default-home picker
- Live clock and date, search bar, glass dock (up to 5 apps), app-drawer button, settings shortcut
- App drawer: auto-discovers launchable apps (real names and icons), alphabetical, instant search, "no results" state, long-press for dock / app info / uninstall
- Android 12 package visibility handled with a `<queries>` block (no `QUERY_ALL_PACKAGES` needed)
- Settings: dark/light theme, 4 animated wave wallpapers or your own gallery photo, dock customisation; everything is saved across restarts
- Back button closes the drawer, rotation and safe areas (status bar, nav bar, keyboard) are handled
- No root, no bootloader unlock, no ADB, no internet, no accounts

Gestures: swipe up on home = app drawer · long-press home = settings.

## Build the APK

### Option A: Android Studio (recommended)
1. Install Android Studio (Electric Eel 2022.1 or newer; it bundles the required JDK).
2. **File > Open** and choose the `WaveLauncher` folder.
3. Let Gradle sync finish. It downloads Gradle 7.5.1 and the Android Gradle Plugin 7.4.2, so the first sync needs internet. If Studio asks for the Android SDK Platform 32, accept the install.
4. **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

### Option B: command line
Needs JDK 11 or 17, the Android SDK (set `ANDROID_HOME` or `local.properties` with `sdk.dir=...`) and Gradle 7.5.1+:

    gradle wrapper --gradle-version 7.5.1
    ./gradlew assembleDebug

(`gradle-wrapper.jar` is not bundled, so run `gradle wrapper` once. Android Studio does not need this.)

## Install on your phone
1. Copy `app-debug.apk` to the phone (USB, cloud drive, etc.) and open it.
2. If asked, allow **Install unknown apps** for the app you opened it from. If Play Protect warns about an unrecognised app, choose **Install anyway**.

## Set Wave Launcher as the default launcher
1. Press Home. Android asks which Home app to use. Pick **Wave Launcher** and choose **Always**.
2. Or go to **Settings > Apps > Default apps > Home app** (on XOS this can be under *Apps > Default apps* or *Home screen*) and select **Wave Launcher**.
3. Or open Wave Launcher > Settings (top-right icon) > **Choose default home app**.

To go back to your old launcher, choose it in the same Home app setting.

## Project layout
    WaveLauncher/
      settings.gradle · build.gradle · gradle.properties · gradle/wrapper/gradle-wrapper.properties
      app/build.gradle
      app/src/main/AndroidManifest.xml
      app/src/main/java/com/wavetech/launcher/
        MainActivity.kt        home screen + drawer
        SettingsActivity.kt    settings
        AppRepository.kt       installed-app discovery
        AppGridAdapter.kt      drawer grid
        WaveBackgroundView.kt  animated wave background
        WaveTheme.kt           palettes + glass drawables
        Prefs.kt               persisted preferences
      app/src/main/res/        layout, drawables, icons, strings, styles
      app/src/main/assets/about.txt

## Troubleshooting
- *Sync fails with "SDK location not found"*: Android Studio creates `local.properties` automatically; on CLI add `sdk.dir=/path/to/Android/Sdk`.
- *Unsupported Java version*: use JDK 11 or 17 (Studio > Settings > Build Tools > Gradle > Gradle JDK).
- *Dock is empty on first run*: your phone has no default phone/messages/browser/camera app that was detected. Long-press any app in the drawer > **Add to dock**.
