# Flaneur Android

A native, one-thumb Android home-screen launcher built with Kotlin and Jetpack Compose. Sister project to [Flaneur for macOS](https://github.com/YajanaRao/flaneur).

## Install and update

Download [Flaneur.apk](https://github.com/YajanaRao/flaneur-android/releases/latest/download/Flaneur.apk) on Android 10 or later. Install it and select Flaneur as your default Home app.

Release builds check GitHub for stable releases on resume at most once every 24 hours. Long-press empty wallpaper and scroll to **About** to disable automatic checks or check manually. GitHub receives normal network request metadata, not your launcher content. Downloads start only when you tap **Download & install**. Allow installs from Flaneur if prompted, return and tap again. Flaneur checks the SHA-256 digest, package, version and signing certificate before Android asks you to confirm.

Older locally signed builds using the original package ID cannot be upgraded with a different key. Record your pins before uninstalling such a build; uninstalling clears its data.

## Principles

> Collapse the distance between having an intent and being there / doing it — adapted to one-thumb mobile physics.

1. **Dashboard first.** Home shows the clock, calendar, next alarm, battery, Android widgets and quick actions. Tap the time or date to open alarms or calendar. Pins stay in a fixed order in Apps.
2. **Destinations, not bare apps.** Swipe right on any app row to unfold its vertical trunk of real Android shortcuts (`ShortcutInfo`) — WhatsApp chats, Slack threads, CRED *Scan & Pay*, Chrome *Incognito*, Camera modes.
3. **1-tap thumb strip for reflex actions.** Put zero-reach actions right above the search pill (`CRED Scan` / any pinned shortcut, `☾ DND` toggle, `◉ Camera`) so you never stretch to the top of a 6.5" screen.
4. **One gesture grammar that respects Android.**
   - **Tap** — open destination
   - **Swipe right on a pin** (or tap its chevron) — expand its Android shortcuts. Swipe left on the pin to collapse.
   - **Long-press wallpaper → Add widget** — search by app or widget name, preview the placement, then tap **Place widget**. **Edit dashboard** moves, resizes or removes cards. Long-press the alarm and battery card to edit it directly; restore it by searching for “battery.”
   - **Long-press** — action sheet (never fights Android's edge-back gesture)
   - **Right-edge A–Z scrub** — 1-thumb jump to any app, no keyboard
   - **Swipe up** — pinned apps, recent launches and the alphabetical list. Swipe down at the top to return Home.
   - **Long swipe up or tap the search pill** — search with the keyboard ready. Swipe down on a short list or tap empty wallpaper to dismiss.
5. **Bottom-up search with recents & query-as-data.** Empty search surfaces your 5 most recent non-pinned apps right above the keyboard. Typed queries use deterministic contiguous/prefix fuzzy matching alongside inline math (`18% of 2400`), `dnd` toggle, contacts (`WA` / `☎`), direct shortcuts, URL intent + ghost completion, and web fallback.
6. **Zero bloat, local-first.** Pure Kotlin + Jetpack Compose + Android platform APIs (`minSdk 29`, `targetSdk 35`). No telemetry or embedded ML runtime.

## Themes

Long-press empty wallpaper space (or search `settings` / `theme`) to switch:
- **Obsidian** *(default)* — dark tint with full-color app icons and Android system accents on Android 12+
- **Monochrome** — editorial B&W with unified monochrome icons and vermilion accent
- **Warm Paper** — daylight `#F6F5F0` canvas with crisp dark ink
- **Misty Forest** — Flaneur's sage-green dark theme with unified icons

Sisyphus is an optional time-of-day live wallpaper in the same APK. A figure pushes a boulder from the bottom of the hill at day start (06:00 by default) to the summit at day end (23:00). At day end he rests, the boulder rolls back down, and he sleeps beside it until the next day start. The sky shifts from dawn to night. During the light daytime the hill and figure are dark silhouettes; otherwise they take the active theme tint. Long-press empty wallpaper, set **Day start** and **Day end**, then tap **Set time-of-day wallpaper**. You can also pick Sisyphus from Android's live wallpaper list.

## Build, Test & Install

Requires JDK 17 and Android SDK 35 (`local.properties` sets `sdk.dir`).

```sh
export JAVA_HOME="/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="/opt/homebrew/share/android-commandlinetools"

# Unit tests (pure JVM, core/)
./gradlew testDebugUnitTest

# Debug APK
./gradlew assembleDebug

# Sideload over USB (with USB Debugging enabled)
"$ANDROID_HOME/platform-tools/adb" install -r app/build/outputs/apk/debug/app-debug.apk
```

## Publishing

Pull requests and pushes to `main` run unit tests, lint and a debug build (`.debug`, updater disabled). To publish from a tested commit:

```sh
git tag v1.0.1
git push origin v1.0.1
```

Use increasing `vMAJOR.MINOR.PATCH` tags (major 1–999, minor and patch 0–999). Gradle uses the tag without `v` for the version name and `major × 1000000 + minor × 1000 + patch` for the version code. For local release builds pass `-PreleaseVersion=1.0.1`.

The release job signs the minified APK using Actions secrets `RELEASE_KEYSTORE` (base64 PKCS12, one key) and `RELEASE_PASSWORD` (same password for store and key). Keep a separate secure backup of both. GitHub Releases hosts the APK, SHA-256 checksum and generated notes.

## Optional setup

Every permission degrades gracefully and can be granted via 1-tap links in the Settings sheet (long-press empty wallpaper):

- **Default Home App** — enables Home button handling and unlocks `LauncherApps.getShortcuts` for swipe-right trunks and Quick-Action Slot 1.
- **Do Not Disturb Policy Access** — 1-tap `☾ DND` toggle in the quick strip and search.
- **Usage Access** — recent non-pinned apps in empty search (`UsageStatsManager`).
- **Contacts** — people search with direct `WA` and `☎` actions.
- **Sisyphus wallpaper** — optional live wallpaper. Set day start and day end in the Settings sheet, then tap **Set time-of-day wallpaper**.
