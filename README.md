# Retro Fold

Two independent launcher experiences for a foldable Android phone.

- Folded: a minimalist essentials screen, with optional neon or Palm organizer styling.
- Unfolded: a conventional Samsung-style home using the phone's wallpaper and regular app icons, with home pages, a fixed dock, folders, widgets, and a swipe-up app drawer.

The inner screen does not use the cover's retro theme, pixel symbols, favorite list, or launch delay. No icon-pack purchase, account, network access, Accessibility service, or root is required.

## Install

Download the APK from Releases, install it, and open Retro Fold. On the cover use Setup > Set as default home. On the inner display, long-press empty home space > Home screen settings.

To return to Samsung's launcher: Android Settings > Apps > Choose default apps > Home app > One UI Home. The same page is linked in Retro Fold's settings.

Different debug signing keys can require uninstalling an earlier prototype first, which clears its settings. A stable private release-signing configuration is future work.

## Unfolded home

- Your system wallpaper, displayed through Android's wallpaper window without reading or copying wallpaper pixels.
- Six-column home pages and a fixed dock with five app/folder positions plus an Apps button.
- Swipe left/right for pages; swipe up for Apps. Page dots are tappable.
- Regular app icons, alphabetical app drawer, and bottom search field.
- Long-press a drawer app for Add to Home, Add to dock, or App info.
- Hold a home/dock icon to drag. Drop in an empty cell to move it. Drop an app on another home app to create a folder, or on a folder to add it. Hover over edge cells to change pages while dragging.
- Drag to Remove to remove a shortcut, or App info for Android's app details.
- Open a folder to rename it or add apps. Long-press an app inside a folder to move it back to Home.
- Long-press empty space for Widgets, Wallpaper and style, adding/removing pages, and home settings.
- Real Android AppWidgetHost support, including Android's binding permission and provider configuration. Currently one widget area per page, with compact/large sizing or removal on long-press.
- Inner pages, dock, folders, and widgets persist separately from cover favorites.

This follows familiar launcher conventions; it is not Samsung's proprietary One UI Home. It does not import your Samsung home layout, implement Samsung taskbar/Recents integrations or their animations, display notification badges, or provide Samsung's feed/assistant page. App-drawer folders and freeform widget resizing are not included. Only widget providers Android exposes to this host can be selected.

## Cover screen

Clock/date, battery, editable essentials, and a searchable app list. The optional three-second pause applies only to non-favorites launched from the cover launcher. Inner launches are immediate. Notification taps, Recents, and links can bypass the cover pause.

Cover Appearance and Icons settings affect only the cover. Neon and Palm styling never change the unfolded home.

## Folding and device checks

Automatic mode uses the short side of the full active display rather than the app window, with an adjustable 600 dp default boundary. This avoids treating inner-display split-screen resizing as folding. Manual previews and calibration are available in settings.

Physical Galaxy Z Fold8 behavior is not verified here. Fold/unfold transitions, display zoom, gesture navigation, and One UI interactions need device validation. Personal-profile apps only; work profiles, Secure Folder, and Private Space are not implemented.

## Build

JDK 17, Gradle 8.11.1, Android SDK platform 35/build tools 35.0.0. Open in Android Studio or set ANDROID_HOME / local.properties with sdk.dir=/path/to/sdk.

    ./gradlew testDebugUnitTest lintDebug assembleDebug
    ./gradlew connectedDebugAndroidTest

On Windows use .\gradlew.bat. APK output: app/build/outputs/apk/debug/app-debug.apk.

GitHub Actions builds, runs unit tests/lint, and runs API 35 emulator integration tests. Successful main builds publish an APK prerelease. The APK is also in the retro-fold-debug artifact.

## Source

- MainActivity: fold routing, cover UI, launch policies, and settings.
- StockHome: conventional inner home, native drawer, drag/drop, folders, and widget hosting.
- HomeLayout: persistent inner pages, folders, dock, and widget IDs.
- HomePager: horizontal pages and upward drawer gesture.
- AppCatalog: Android LauncherApps discovery and launching.
- PixelIcon / SkylineView: original cover-only artwork.

The UI is currently English. No artwork or code from SmarterPhone or third-party icon packs is bundled.
