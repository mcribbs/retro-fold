# Retro Fold

An Android launcher prototype for a book-style foldable: a quiet, minimalist cover screen and a familiar home screen with a searchable app drawer when open.

Original neon pixel symbols, a dusk skyline, and an optional Palm-style green LCD theme. No paid icon packs, accounts, ads, network access, Accessibility service, or root required.

## Try it on your Fold

1. Install `retro-fold-0.1.0-debug.apk`. Android will ask you to allow installation from the app you use to open the APK.
2. Open **Retro Fold** from your existing launcher.
3. Tap **Setup → Set as default home** and select Retro Fold.
4. Tap **Edit** to choose the apps you want on Home. Favorites are stored locally.
5. Fold and unfold. **Setup → Layout** also lets you preview each layout manually; return to **Automatic** afterward.
6. Pick **Neon dusk** or **Palm organizer** in Setup. Choose original pixel symbols or regular app icons independently.

To switch back: Android **Settings → Apps → Choose default apps → Home app → One UI Home**. The same Android Home app settings page is linked from Retro Fold's Setup panel.

## Prototype behavior

- Cover: clock/date, battery, essential apps, a searchable app drawer, and an optional three-second pause before opening other apps. You still explicitly tap **Open app** after the pause.
- Open: a larger home grid, clock/date, and a full searchable drawer. All app launches are immediate.
- Long-press an app for favorite and app-info actions. Favorite order follows the order in which you add apps.
- Automatic layout uses the short side of the **full active display**, rather than the current app window, with a 600 dp default boundary. This prevents ordinary split-screen resizing from being treated as folding. The boundary is adjustable from 480–840 dp; Setup shows the measured display value.
- Search text and drawer state survive screen configuration changes. Pressing Home or Back returns to the home screen.
- Only apps in the current personal profile are listed. Work profiles, Secure Folder, and Private Space are not supported in this prototype.
- The pause applies only to launches from this launcher. Notification taps, links, Recents, and other launch paths can bypass it.

The Galaxy Z Fold8 has not been physically tested here. Automatic screen switching and One UI interactions need validation on that device. The size boundary is a heuristic, not a Samsung-specific fold-state API. Large-screen changes due to display zoom or connected displays can require calibration.

Widgets, movable icons, folders, custom wallpaper selection, and Samsung taskbar/Recents integration are future work. This is a working launcher prototype, not a full One UI replacement.

## Build

Requires JDK 17 and Android SDK platform 35/build tools 35.0.0. Android Studio can open this directory. Set `ANDROID_HOME` or use an untracked `local.properties` containing `sdk.dir=/path/to/sdk`.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

On Windows:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Device/emulator checks:

```sh
./gradlew connectedDebugAndroidTest
```

The GitHub Actions workflow builds the APK, runs unit tests and Android lint, and runs instrumentation tests in an API 35 emulator. Successful pushes to main publish a prerelease with an APK attached under **Releases**. The APK is also available in the `retro-fold-debug` artifact from a successful **Build Android prototype** run. Debug signing keys can differ between local and CI builds, or between fresh CI runners; switching signing keys requires uninstalling the previous prototype first, which clears its favorites/settings. A stable private release-signing configuration is future work.

## Structure

- `MainActivity`: native home UI, drawer, settings, lifecycle, and local preferences.
- `ModePolicy`: display selection and cover pause policy.
- `AppCatalog`: Android `LauncherApps` discovery and launching.
- `PixelIcon` / `SkylineView`: original artwork drawn in code.
- Unit tests: fold boundary, manual modes, and pause bypass behavior.
- Instrumentation: home/drawer/search, favorite persistence, cover pause, and theme screenshots.

The UI is currently English. The original artwork takes broad inspiration from handheld organizers and neon pixel art; it includes no artwork or code from SmarterPhone or Moertel's icon packs.
