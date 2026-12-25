# Pulse — Native GPU Android App in Blood

**Pulse** is a kinetic breathwork, focus timer, and GPU reaction-speed lab built with the **[Blood](https://blood-lang.org) programming language (`v0.0.22`)**, rendered natively on Android via **Vulkan 1.1** (`ui.android` + `BloodView`).

All app state, layout, GPU canvas drawing, timing, PRNG, and snapshot serialization live in pure Blood — zero Java UI logic, zero AndroidX dependencies.

## Features

- **Breathe** — Guided breathwork visualizer with four patterns (`Box 4-4`, `4-7-8`, `Flow`, `Deep`), live GPU-animated concentric rings, spinning orbital arcs, phase countdown, and calm cycle stats.
- **Focus** — Precision focus timer (`15m`, `25m Flow`, `45m`, `5m Break`) with a GPU radial progress arc, `+5m` extension, streak badge, and daily completion counters.
- **Lab** — Monotonic-nanosecond **Reaction Speed Lab** with false-start detection, best/average tracking, and sparkline history chart — plus an interactive **Vulkan Constellation** canvas that attracts orbiting nodes toward your finger while reporting live FPS and frame time.
- **Persistence** — Tab, pattern, counters, focus progress, and reaction scores survive rotation and activity recreation via `blood_android_snapshot`.
- **Edge-to-edge** — Consumes `EV_EDGES` insets and supports predictive Back navigation back to the home tab.

## Download APK

Grab the signed `arm64-v8a` APK from the **[Releases](../../releases)** page (requires Android 9 / API 28+, `arm64-v8a`, Vulkan 1.1).

From v1.0.3 the app updates itself: it checks the latest GitHub release when it opens and shows an **UPDATE** button in the header (`Updater.java`).

To release, raise `versionCode` and `versionName` in `android/AndroidManifest.xml`, rewrite `RELEASE_NOTES.md`, and push a matching tag such as `v1.0.4`. Pushing to `main` does not publish.

## Project Structure

| File | Purpose |
| --- | --- |
| `package.blood` | Blood manifest declaring `ui`, `ui.android`, `ui.tokens`, and the C23 Android host |
| `state.blood` | Pure-Blood state machine, breathwork/focus/reaction engines, binary snapshot codec |
| `draw.blood` | Obsidian dark-mode UI layout and `ui.canvas` GPU renderers |
| `main.blood` | `@export` JNI / `BloodView` bridge (`JNI_OnLoad`, `blood_android_*`) |
| `tests.blood` | Pure-Blood unit and headless `ui.Scene` tests |
| `android/host/` | Vendored Blood `v0.0.22` C23 Vulkan 1.1 + JNI host |
| `android/java/` | Vendored `org.bloodlang.ui.BloodView` + minimal `MainActivity.java` |
| `.github/workflows/android-release.yml` | Builds `libapp.so` via Blood `0.0.22` + NDK, packages & signs APK, publishes GitHub Release |

## Local Check & Test

```sh
blood pkg lock
blood check
blood test
```

## Build APK (Linux / CI with Android NDK + SDK)

```sh
blood build pulse.main --emit cdylib --target android-arm64 -o build/stage/lib/arm64-v8a/libapp.so
```

See [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml) for the complete `aapt2` + `javac` + `d8` + `zipalign` + `apksigner` pipeline.

## License

MIT. Blood host sources under `android/host/` and `android/java/org/bloodlang/ui/` are from [`anomalyco/blood`](https://github.com/anomalyco/blood) (`v0.0.22`, MIT).
