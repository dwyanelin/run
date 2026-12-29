# Roadmap

High-level version plan for this project. Detailed requirements, domain rules, and acceptance criteria live in version-specific spec files under `docs/`.

## v1 — Personal Pure-Pace Running MVP (Completed)
- **Spec**: [docs/v1-spec.md](docs/v1-spec.md)
- **Focus**:
  - Zero-login, zero-ad, dark-mode-first native Android app (Kotlin + Jetpack Compose + Material 3).
  - Screen-off background GPS recording via Foreground Service.
  - Automatic `RUNNING` ↔ `WALKING` segmentation with hysteresis, debounce, and retroactive split so walking never pollutes running pace.
  - Real-time dual-color Google Map polylines + current segment & 10s rolling pace + per-segment breakdown.
  - Local Room history persistence, local JSON backup export/import, and minimal threshold settings.
  - Google-grade engineering SOP (DDD `:core:domain` 100% coverage, pre-commit & PR CI gates) + Google Play Internal Testing CD & Play In-App Updates.

## v1.1 — Pro Interval Splits, Step Cadence & Social Share Cards (Completed)
- **Spec**: [docs/v1.1-spec.md](docs/v1.1-spec.md)
- **Focus**:
  - Hardware low-power step counting (`TYPE_STEP_COUNTER`) with symmetrical top-right floating pill during runs, per-segment step attribution, and Summary KPIs (`總步數` + `純跑步頻 spm`).
  - Pro-runner manual Next Segment (`下一段`) in a zero-extra-height Material 3 Split Action Row (universal interval split from either Running or Walking, 2s anti-double-tap cooldown, polyline continuity).
  - Long-press Stop refined from `1.2s` to `1.0s`.
  - Flagship zero-SDK Social Share Card (`4:5` / adaptive `9:16` with pure-running breakdown table & IG safe-zone centering, Privacy Pure Route Poster / pixel-locked Dark Map / Transparent PNG Sticker) via Android System Sharesheet & `MediaStore`.
  - Android 17 (`compileSdk = 37`, `targetSdk = 37`) + AGP 9.5 / Gradle 9.6 toolchain upgrade and instant centered cold-start map lock.

## v2 — Auto-Lap, GPX/TCX Export, Offline Audio Pace Cues & Local Trends (Completed)
- **Spec**: [docs/v2-spec.md](docs/v2-spec.md)
- **Focus**:
  - Distance-based auto-lap (`Off` / `400m` / `1 km` / `2 km`, counting pure running segment distance) & industry-standard `GPX 1.1` / `TCX v2` single-workout track export for Strava / Garmin / external tools.
  - 100% offline Bluetooth/wired headphone audio pace cues via Android `TextToSpeech` + `AudioFocus` music ducking (headset-only safeguard by default, announces completed splits and optional Run↔Walk transitions).
  - 100% local Weekly (last 8 weeks) & Monthly (last 6 months) pure running distance bar charts and pace trend line charts integrated inside History via Material 3 segmented tabs.

## v2.1 — Summary Segment Breakdown Filter (Completed)
- **Spec**: [docs/v2.1-spec.md](docs/v2.1-spec.md)
- **Focus**:
  - Inline Material 3 `FilterChip` (`只看跑步`) on the Summary screen's `分段明細` header row with zero extra vertical height, dynamic `(R / N)` count, smooth item transitions, and progressive disclosure (shown only for mixed Run+Walk workouts).
  - Pure `:core:domain` `SegmentFilter` & `WorkoutSession` filtering contract with 100% Kover line & branch coverage; strictly local to the segment list with zero coupling to the map snapshot or KPIs.

## v2.2 — Battery Saver Screen-Off GPS Guard (Completed)
- **Spec**: [docs/v2.2-spec.md](docs/v2.2-spec.md)
- **Focus**:
  - Real-time system Battery Saver monitoring (`PowerManager.isPowerSaveMode` + `ACTION_POWER_SAVE_MODE_CHANGED`) via `:core:domain` `PowerSaveMonitor` port and `:core:data` adapter.
  - Non-blocking Material 3 warning banner on the Run screen (`省電模式可能在鎖定螢幕時暫停 GPS` + one-tap `前往關閉` shortcut to system Battery Saver settings) and synchronized ongoing workout notification warning; 100% invisible when Battery Saver is off.
  - Explicit Taiwan Traditional Chinese (`zh-TW`) UI copy standards codified in `AGENTS.md`.

## v2.3 — Adaptive Light Mode, Material You & System Theme (Completed)
- **Spec**: [docs/v2.3-spec.md](docs/v2.3-spec.md)
- **Focus**:
  - Material 3 Adaptive Light & Dark Theme (`跟隨系統` / `淺色` / `深色`, default `跟隨系統`) plus optional Android 12+ Material You Dynamic Color (`動態色彩（跟隨桌布）`, default off) in Settings (`外觀顯示`, below `自動分段與語音播報`) with zero clutter added to the Run screen.
  - Outdoor high-contrast cool-neutral daylight palette + dual-mode semantic Running/Walking/Danger tokens (WCAG AA+ >= 4.5:1), symmetric minimal `LightMapStyle`, dynamic edge-to-edge system bars, and theme-aware Social Share Cards (`PURE_ROUTE` & map card follow theme; `TRANSPARENT_STICKER` stays white + shadow).
  - Pure `:core:domain` `AppThemeMode`, `ThemeConfig` & `ThemePreferenceRepository` with 100% Kover coverage and Preferences DataStore persistence.

## v3 — Future Ideas (Planned)
- Optional auto-pause toggle when standing still.
