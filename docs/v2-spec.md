# v2 Product & Technical Specification

> **Status**: Finalized & Ready for Implementation (2026-12-21)  
> **App Name**: `PureRun`  
> **Application ID**: `com.dwyanelin.run`  
> **Baseline**: Extends [docs/v1.1-spec.md](v1.1-spec.md) (`minSdk = 31`, `compileSdk = 37`, `targetSdk = 37`, AGP 9.5+, Gradle 9.6+)  
> **Engineering Standards**: Strict adherence to [AGENTS.md](../AGENTS.md) — Pure `:core:domain` (100% line & branch coverage), Hexagonal Architecture, SOLID, UDF ViewModels, Material 3 Dark-First UI, zero login, zero ads, zero third-party SDKs/telemetry.

---

## 1. Release Goals

v2 upgrades `PureRun` from a pure real-time running tracker into a self-contained training companion with eyes-free coaching, interoperable open-standard track exports, and local longitudinal analytics — while preserving 100% local-first privacy and zero clutter on the Home Run screen:

1. **Distance-Based Auto-Lap & GPX/TCX Export (`F12`)**: Configurable pure-running auto-lap (`Off` / `400m` / `1 km` / `2 km`) that splits `RUNNING` segments automatically into `跑步 #N`, paired with zero-permission `GPX 1.1` and `TCX v2` export from the Summary screen for Strava, Garmin Connect, and external mapping tools.
2. **Offline Bluetooth Headphone Audio Pace Cues (`F13`)**: 100% offline Android `TextToSpeech` cues with `AudioFocus` music ducking and headset-only protection by default — announcing completed running splits and optional Run↔Walk transitions without looking at the phone.
3. **Local Weekly & Monthly Trend Charts (`F14`)**: Pure Jetpack Compose `Canvas` dark-OLED trend charts embedded cleanly inside the History screen (`紀錄` | `趨勢` Material 3 segmented switch), visualizing pure running distance and pace trends across the last 8 weeks or 6 months with zero cloud or charting library dependencies.

---

## 2. In-Scope Features & Acceptance Criteria

### F12. Distance-Based Auto-Lap & GPX / TCX Track Export

#### Product & UX Design
- **Distance-Based Auto-Lap**:
  - Default: **OFF** (`AutoLapOption.OFF`).
  - Configurable in `SettingsScreen` under a dedicated **「自動分段與語音播報」** card via Material 3 pill chips: `關閉` / `400m` / `1 km` / `2 km`.
  - **Pure-Running Segment Distance Rule**: When enabled, auto-lap measures the active **`RUNNING`** segment's accumulated distance ONLY (walking segments never accumulate toward or trigger an auto-lap).
  - When the active `RUNNING` segment's distance reaches or exceeds the configured lap target (`400m`, `1000m`, or `2000m`):
    1. Immediately finalizes the current `RUNNING` segment at the accepted `GeoPoint` timestamp (carrying the junction point into the new segment so polylines remain seamless with zero visual gap).
    2. Starts the next `RUNNING` segment (`跑步 #(N+1)`), reusing the exact same segment model, live breakdown sheet, Summary breakdown table, and Social Share Card splits.
    3. Triggers an immediate Room checkpoint and emits an `AudioCueEvent.SegmentCompleted` cue.
- **Single-Workout GPX / TCX Export**:
  - Entry point: A compact **「匯出軌跡檔案」** card/row at the bottom of `SummaryScreen` (beneath the segment breakdown list), keeping the `TopAppBar` clean with only Share Card and Delete actions.
  - Two clean actions: **`匯出 GPX`** (`.gpx`, `application/gpx+xml`) and **`匯出 TCX`** (`.tcx`, `application/vnd.garmin.tcx+xml`), dispatched via Android Storage Access Framework (`ActivityResultContracts.CreateDocument`, requiring **zero storage permissions**).
  - Displays snackbar confirmation (`已匯出 GPX 軌跡檔案` / `已匯出 TCX 軌跡檔案`, or failure message).

#### Domain & Technical Rules (`:core:domain`)
- `AutoLapOption` enum: `OFF(null)`, `METERS_400(400.0)`, `KM_1(1_000.0)`, `KM_2(2_000.0)`.
- `WorkoutTrackExporter` pure domain service:
  - `exportGpx(session: WorkoutSession): String`: Standards-compliant **GPX 1.1** XML with `<metadata><time>`, `<trk><name>`, and one `<trkseg>` per segment containing `<trkpt lat="..." lon=""><time>ISO-8601 UTC</time></trkpt>`.
  - `exportTcx(session: WorkoutSession): String`: Standards-compliant **TrainingCenterDatabase v2 (TCX)** XML with `<Activity Sport="Running">`, `<Id>`, and one `<Lap StartTime="...">` per segment including `<TotalTimeSeconds>`, `<DistanceMeters>`, `<Intensity>` (`Active` for `RUNNING`, `Resting` for `WALKING`), and `<Track>` with cumulative `<DistanceMeters>` per `<Trackpoint>`.
  - Safe XML escaping and deterministic UTC formatting (`Instant.ofEpochMilli`).

#### Acceptance Criteria
- With `1 km` auto-lap enabled, running `1.00 km` automatically freezes `跑步 #1` and enters `跑步 #2` with zero polyline gap; walking `1.00 km` never triggers an auto-lap.
- Exporting a workout as `.gpx` or `.tcx` produces well-formed XML preserving every GPS point, timestamp, segment boundary, and Run/Walk intensity metadata without requesting storage permissions.

---

### F13. Offline Audio Pace Cues (Bluetooth / Wired Headphones)

#### Product & UX Design
- **Settings Controls** (inside **「自動分段與語音播報」** card in `SettingsScreen`):
  - Master toggle: **`語音配速播報`** (default: **OFF**).
  - When enabled, reveals two clean sub-options + preview button:
    - **`僅連接耳機時播報`** (default: **ON**) — prevents embarrassing phone speaker announcements in public.
    - **`跑走切換時語音提醒`** (default: **ON**) — announces when auto-detection transitions to `跑步 #N` or `走路恢復`.
    - **`試聽語音播報`** button — speaks a short sample cue so runners can verify volume & audio ducking before starting a run; non-reentrant while playing (button disables and shows `正在播放試聽…` until playback completes).
- **Trigger Events**:
  1. **Completed Running Split (`AudioCueEvent.SegmentCompleted`)**: Triggered on auto-lap or when manually tapping `下一段` from a `RUNNING` segment. Speaks segment number, finalized pace, and distance (e.g., `跑步第 1 段完成，配速 5 分 38 秒，距離 1.00 公里`).
  2. **Mode Transition (`AudioCueEvent.ModeTransition`)**: Triggered on auto Run↔Walk transition or tapping `下一段` from `WALKING` (when `announceModeTransitions` is enabled). Speaks e.g. `進入跑步第 2 段` or `進入走路恢復`.
- **Audio Focus Ducking**:
  - Uses Android `AudioManager.requestAudioFocus` with `AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` and `AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE` / `CONTENT_TYPE_SPEECH` so background music smoothly lowers volume while speaking and restores immediately on completion.
- **Headset Detection (Zero Extra Permissions)**:
  - Queries `AudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)` for `TYPE_BLUETOOTH_A2DP`, `TYPE_BLUETOOTH_SCO`, `TYPE_BLE_HEADSET`, `TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, `TYPE_USB_HEADSET` — requires **zero Bluetooth runtime permissions**.

#### Domain & Data Architecture
- `:core:domain`:
  - `AudioCueConfig(enabled: Boolean, headsetOnly: Boolean, announceModeTransitions: Boolean)`
  - `RunAssistConfig(autoLapOption: AutoLapOption, audioCueConfig: AudioCueConfig)`
  - `AudioCueEvent` sealed interface (`SegmentCompleted`, `ModeTransition`)
  - `RunAssistConfigRepository` port (`observeConfig`, `getConfig`, `updateConfig`)
  - `AudioCueSpeaker` port (`speak(event: AudioCueEvent, config: AudioCueConfig)`, `speakSample(config: AudioCueConfig)`)
  - `ActivityStateMachine` exposes `updateAutoLapOption(option: AutoLapOption)` and `consumeAudioCueEvents(): List<AudioCueEvent>` deterministically.
- `:core:data`:
  - `DataStoreRunAssistConfigRepository` persisting v2 settings in Preferences DataStore.
  - `AndroidAudioCueSpeaker` wrapping offline `TextToSpeech` + `AudioManager` ducking + headset check + pure testable `AudioCueSpeechFormatter`.

#### Acceptance Criteria
- With cues enabled and `僅連接耳機時播報` ON, cues speak over Bluetooth/wired headphones while ducking music and remain silent when disconnected from headphones.
- Disabling cues produces zero `TextToSpeech` or `AudioFocus` calls.
- Zero network calls, zero Bluetooth permissions added to `AndroidManifest.xml`.

---

### F14. Local Weekly & Monthly Running Distance & Pace Trend Charts

#### Product & UX Design
- **Navigation Integration (Zero Home-Screen Clutter)**:
  - Embedded directly at the top of `HistoryScreen` using a clean Material 3 **Segmented Tab Bar**: **`紀錄`** | **`趨勢`**.
  - Home Run screen top-right overlay keeps strictly `[History, Settings]` (0 extra buttons).
- **Trends View (`趨勢`)**:
  - Granularity selector pills: **`近 8 週`** (`WEEKLY`) | **`近 6 個月`** (`MONTHLY`).
  - Period KPI summary row (`tnum`): **累積純跑距離 (`km`)**, **平均純跑配速 (`/km`)**, **跑步次數**.
  - **Chart 1 — 純跑步距離柱狀圖 (`RunningDistanceBarChart`)**:
    - Pure Jetpack Compose `Canvas` in OLED dark surface (`#161B22`) with electric lime (`#A8FF60`) rounded bars, subtle horizontal reference grid, X-axis period labels (`M/d` for weeks, `M月` for months), and interactive bar tap selection highlighting exact `km` + run count.
  - **Chart 2 — 純跑步平均配速趨勢線 (`RunningPaceTrendChart`)**:
    - Pure Jetpack Compose `Canvas` with **inverted Y-axis** (faster pace = higher point on chart — standard pro-running visualization), crisp electric lime stroke, interactive data points, dashed period-average guide line, and clean dashed breaks across empty periods with zero workouts.
  - Empty state when no completed workouts exist in the selected window.

#### Domain Architecture (`:core:domain`)
- `TrendGranularity` enum (`WEEKLY`, `MONTHLY`).
- `TrendBucket(year, month, dayOfMonth, runningDistance, runningDurationMillis, averageRunningPace, workoutCount)`.
- `WorkoutTrendSummary(granularity, buckets, totalRunningDistance, overallAverageRunningPace, totalWorkouts)`.
- `WorkoutTrendCalculator` pure domain service:
  - Deterministic bucketing using injected `nowMillis` and `zoneOffsetMinutes` (zero `System.currentTimeMillis()` / `ZoneId.systemDefault()` inside domain!).
  - `WEEKLY`: 8 consecutive Monday-start ISO weeks ending with the week containing `nowMillis`.
  - `MONTHLY`: 6 consecutive calendar months ending with the month containing `nowMillis`.
  - Ignores active (incomplete) workouts; computes pure running distance and pace strictly from `SegmentType.RUNNING` segments.

#### Acceptance Criteria
- Switching between `紀錄` and `趨勢`, and between `近 8 週` and `近 6 個月`, updates KPIs and both charts instantaneously using 100% local Room data.
- Walking segments never distort the pure running distance bars or pace trend line.
- Faster average paces plot higher on the pace trend chart; tapping any bar/point highlights its exact `tnum` metrics.

---

## 3. Implementation Milestones (v2)

1. **M10 — Domain Core v2 (TDD, 100% Line & Branch Coverage)**:
   - `AutoLapOption`, `AudioCueConfig`, `RunAssistConfig`, `AudioCueEvent`, `RunAssistConfigRepository`, `AudioCueSpeaker`.
   - `ActivityStateMachine` distance auto-lap + deterministic `consumeAudioCueEvents()`.
   - `WorkoutTrackExporter` (`GPX 1.1` & `TCX v2`) and `WorkoutTrendCalculator` (`WEEKLY` / `MONTHLY`).
   - Full JUnit 5 test suite maintaining 100% Kover line & branch coverage.
2. **M11 — Data Layer, Preferences DataStore & Offline Audio Cue Engine**:
   - `DataStoreRunAssistConfigRepository`, `AndroidAudioCueSpeaker` (offline `TextToSpeech` + `AudioFocus` ducking + headset output check + `AudioCueSpeechFormatter`), DI bindings, and `RunSessionCoordinator` integration + tests.
3. **M12 — Settings UI (Auto-Lap & Audio Cues) & Summary GPX/TCX Export UI**:
   - `SettingsScreen` / `SettingsViewModel` new **「自動分段與語音播報」** card with sample cue test.
   - `SummaryScreen` / `SummaryViewModel` bottom **「匯出軌跡檔案（GPX / TCX）」** actions via SAF `CreateDocument` + unit tests.
4. **M13 — Local Weekly / Monthly Trend Charts UI**:
   - `HistoryScreen` / `HistoryViewModel` `紀錄` | `趨勢` segmented tab, period KPIs, custom Compose `Canvas` distance bar chart & inverted-Y pace trend line chart + unit tests.
