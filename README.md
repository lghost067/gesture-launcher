# Gesture Launcher 🖐️📱

An Android home screen launcher that will (eventually) be controlled with air gestures through the front camera.

## Current status: Step 1 — basic launcher ✅
- Shows every installed app in a grid on top of your wallpaper
- Tap to open, long-press for App info
- Search bar to filter apps
- Back button clears search (launchers don't "go back")
- Refreshes the app list whenever you return home

## Run it
1. Open the `GestureLauncher` folder in **Android Studio** (File → Open). Let Gradle sync; accept any version-upgrade prompts.
2. Plug in your phone (USB debugging on) and hit **Run ▶**.
3. Press the Home button — Android will ask which launcher to use. Pick **Gesture Launcher**.
   - Or: Settings → Apps → Default apps → Home app.
4. To go back to your normal launcher, switch it back in that same setting.

> No `gradlew` script is included. Android Studio handles it, or run `gradle wrapper` once if you want to build from the terminal.

## Project layout
```
app/src/main/java/com/victor/gesturelauncher/
├── MainActivity.kt          # entry point
├── data/
│   ├── AppInfo.kt           # model for one app
│   ├── AppRepository.kt     # asks Android for installed apps
│   └── AppLauncher.kt       # opens apps / app info
└── ui/
    ├── LauncherViewModel.kt # app list + search state
    ├── LauncherScreen.kt    # the home screen grid
    └── theme/Theme.kt
```

## Roadmap
- [x] 1. Basic launcher
- [ ] 2. CameraX + MediaPipe hand tracking → on-screen cursor
- [ ] 3. Pinch to open apps
- [ ] 4. Gesture scrolling + drag to rearrange (save layout with DataStore/Room)
- [ ] 5. Polish, settings, battery tweaks (gesture-mode toggle)
