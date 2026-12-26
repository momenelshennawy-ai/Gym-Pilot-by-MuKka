# Gym Pilot by MuKka

A local-first, offline-ready native Android workout companion built with **Kotlin + Jetpack Compose + Room + DataStore**, tuned for portrait phones such as the **Samsung Galaxy Note20 Ultra** while adapting responsively across Android devices.

## Features

- **3-Day Structured Split (Free Selection + Smart Rotation)**
  - **Day 1 — Chest & Back**: 6 exercises preconfigured into 3 supersets (`1+2`, `3+4`, `5+6`).
  - **Day 2 — Full Arms**: 7 exercises suggested as `1+2`, `3+4`, `5+6`, and standalone `7` (including configurable Utility Bench).
  - **Day 3 — Full Legs**: 5 exercises suggested as `1+2`, `3+4`, and standalone `5`.
  - Editable exercise order, group membership, exercise explanations, target muscles, and default sets/reps.
- **Immediate Offline Set Persistence & Prefill**
  - Prefills last recorded weights & reps per exercise from Room SQLite.
  - Saves every set change immediately so no progress is lost if the app closes.
- **Superset Completion, Timestamp-Reliable 90s Rest Timer & Cardio Breaks**
  - Recomputes remaining countdown time from system elapsed realtime across lock/background resumes.
  - Plays completion tone, vibration/haptics, and posts a notification (if granted) or prominent in-app alert.
  - Logs default Treadmill (3 min @ Speed 7), Jumping Jacks, High Knees, Custom Cardio, or Skipped.
- **Weekly Plank Finisher Gate**
  - Workout days only complete after finishing the weekly plank countdown: `20 + ((weekNumber - 1) * 10)` seconds (Week 1 = 20s, +10s weekly, with manual override in Settings).
- **History, Progress Charts & JSON Backup**
  - Filter sessions by day, date range, and muscle group.
  - Exercise weight trend chart + dated table with increase/decrease/no-change indicators.
  - Muscle-group progress view across Day 1, Day 2, and Day 3 with strictly masculine anatomy highlighting.
  - Zero-permission JSON export & import via Android Storage Access Framework (SAF).
- **English & Arabic Localization Ready**
  - Complete string resources in `res/values/strings.xml` and `res/values-ar/strings.xml`, with instant in-app language switcher and RTL layout support.

## Running & Installing on Android

### In Google AI Studio
- Preview directly in the browser via the streaming Android emulator.
- Use the **Settings / Export** menu to download the project ZIP or generate an APK/AAB.

### Local Build with Android Studio / Gradle
1. Open this project folder in **Android Studio** (Arctic Fox / Ladybug / Meerkat or newer with JDK 17+).
2. Connect your Samsung Galaxy Note20 Ultra (or other Android phone, API 24+) with USB Debugging enabled, or launch an AVD.
3. Run the `app` configuration, or build a debug APK from the terminal:
   ```bash
   gradle :app:assembleDebug
   ```
4. The debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`. Transfer and install it on your phone (enable "Install unknown apps" if sideloading).

## Asset Integrity & Safety Checklist

- All 18 supplied exercise PNGs are copied byte-for-byte without re-encoding or alteration into `app/src/main/assets/gym_pilot_reference/{day1,day2,day3}/` and displayed with `ContentScale.Fit`.
- `style_reference_original.png` is preserved untouched in `app/src/main/assets/gym_pilot_reference/style/` for palette reference and is never rendered raw.
- All anatomical muscle diagrams (`MaleAnatomyDiagram.kt`) render strictly masculine anterior and posterior views sampled from the reference palette — no feminine anatomy view is shown anywhere in the app.
