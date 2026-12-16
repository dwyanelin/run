# v1 Product & Technical Specification

> **Status**: Finalized & Ready for Implementation (2026-12-11)  
> **App Name**: `PureRun`  
> **Application ID**: `com.dwyanelin.run`  
> **Target Platform**: Android (Native Kotlin + Jetpack Compose + Material 3; `minSdk = 31`, `compileSdk = 36`, `targetSdk = 36`; primary device: Android 17)  
> **Repository & Distribution**: Public GitHub (`dwyanelin/run`) → Signed AAB auto-deployed to Google Play Internal Testing + Google Play In-App Updates  
> **GCP Project (Maps SDK)**: Dedicated project (e.g., `dwyane-purerun`) linked to Billing Account `REDACTED_BILLING_ACCOUNT_ID` (`REDACTED_BILLING_CARD`)

---

## 1. Vision & Principles

A personal, distraction-free Android running app built to eliminate the bloat of mainstream fitness apps.

- **Zero Login, Zero Onboarding, Zero Ads**: Open the app, tap Start, and run.
- **100% Local-First**: All workout records and GPS tracks live solely on-device in SQLite (Room).
- **Pure Running Pace**: Automatically separates running and walking into independent segments so walking breaks never pollute running pace.
- **Google-Grade Craft**: Dark-mode-first Material 3 UI, rock-solid background GPS with screen off, and strict DDD engineering quality.

---

## 2. In-Scope Features & Acceptance Criteria

### F1. Ready-to-Run Home & Active Session Control
- **Home Screen**:
  - Opens directly into the dark-themed dashboard showing current GPS readiness indicator, a prominent **"開始跑步"** primary CTA, and subtle top-bar navigation to **歷史紀錄** and **設定**.
  - Requests runtime location permissions (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`) gracefully only when needed, with clear rationale if denied.
- **Background Execution (Screen-Off Survival)**:
  - Starting a run launches an Android `ForegroundService` (`foregroundServiceType="location"`) with a persistent ongoing notification showing live elapsed time, total distance, current state (跑步中 / 走路中), and current segment pace.
  - Tracking MUST continue uninterrupted when the screen is locked or the app is backgrounded.
  - Periodic checkpointing persists active session state/points to Room so OS process death does not lose the run.
- **Ending a Run**:
  - Stopping requires a **long-press** ("長按結束", e.g., 1.2s with circular/linear fill progress) to prevent accidental taps while running.
  - **AC**: Locking the screen for 30+ minutes during an outdoor run produces a continuous GPS track with no gaps; brief accidental taps on Stop do not terminate the session.

### F2. Automatic Run ↔ Walk Segmentation Engine (`:core:domain`)
- **2-State Machine**: `SegmentType.RUNNING` and `SegmentType.WALKING`.
  - Total elapsed timer runs continuously throughout the workout (no auto-pause state in v1).
  - Session starts in `RUNNING` (user explicitly tapped "開始跑步").
- **GPS Noise Filtering (`GpsFilter`)**:
  - Discard samples with horizontal accuracy worse than `25m` (configurable domain constant).
  - Discard physically impossible teleport spikes (implied speed > `12.0 m/s`, i.e., faster than world-record sprint).
  - Compute smoothed speed over a short rolling window (e.g., last 5 seconds of valid samples) to eliminate single-point GPS jitter.
- **Dual-Threshold Hysteresis + Debounce**:
  - Default `runToWalkThresholdKmh`: `7.0 km/h` (`8'34"/km`)
  - Default `walkToRunThresholdKmh`: `8.0 km/h` (`7'30"/km`)
  - Default `debounceSeconds`: `5 seconds`
  - **Transition Rule**:
    - While `RUNNING`: if smoothed speed drops `< runToWalkThresholdKmh` continuously for `debounceSeconds`, transition to `WALKING`.
    - While `WALKING`: if smoothed speed rises `> walkToRunThresholdKmh` continuously for `debounceSeconds`, transition to `RUNNING`.
    - If speed returns inside/across before `debounceSeconds` completes, cancel the pending transition cleanly.
- **Retroactive Split (Pure Pace Guarantee)**:
  - Once a transition is confirmed after `debounceSeconds`, the split boundary MUST be placed retroactively at the **first sample where the speed crossed the threshold** (`pendingTransitionStart`), NOT at confirmation time.
  - All trackpoints in the transition buffer are moved to the newly created segment.
  - The completed segment is immediately finalized and frozen; subsequent segments are numbered sequentially (`跑步 #1`, `走路 #1`, `跑步 #2`, `走路 #2`, ...).
- **AC**:
  - Running at `6'30"/km` then slowing to `10'00"/km` for > 5s creates `跑步 #1` (~`6'30"/km`, unpolluted by deceleration buffer) and switches to `走路 #1`.
  - Accelerating back to `6'00"/km` for > 5s creates `跑步 #2` starting fresh at ~`6'00"/km` while `跑步 #1` remains unchanged.
  - A 2-second GPS speed dip during steady running does NOT trigger a false walk segment.

### F3. Pace, Distance & Duration Metrics
- **Primary Metric (Large Display)**:
  - During `RUNNING`: **Current running segment's average pace**, formatted as `m'ss"/km` (e.g., `6'30"/km`).
  - Startup stabilization: Display `--'--"` until the current segment accumulates at least `20m` and `5s` to avoid extreme spikes.
  - During `WALKING`: Clearly indicate walking state (e.g., `走路中` badge + dimmed/paused running pace indicator) so it never mixes with running pace.
- **Secondary Metric**:
  - **10-second rolling instantaneous pace** (`m'ss"/km`), displaying `--'--"` if insufficient recent movement.
- **Session Totals**:
  - **Total Distance** (`0.00 km`, two decimal places) and **Total Elapsed Time** (`MM:SS`, switching to `H:MM:SS` at 1 hour).
- **Typography**: All live numeric readouts use tabular numerals (`tnum`).
- **AC**: Switching from `跑步 #1` to `走路 #1` freezes `跑步 #1`'s pace; entering `跑步 #2` displays `跑步 #2`'s own pace independently.

### F4. Split Dark Dashboard & Real-Time Dual-Color Google Map
- **Theme & Branding**:
  - Forced Material 3 Dark Theme with high outdoor legibility.
  - All user-facing strings in Traditional Chinese (`res/values/strings.xml`).
  - Custom minimalist dark Material 3 vector Adaptive Icon (no default Android placeholder icon).
- **Upper Section — Live Google Map**:
  - Custom dark JSON map style for clean visual contrast against route lines.
  - Draws live **dual-color polylines**:
    - `RUNNING` segments: high-visibility primary accent (e.g., Electric Lime `#A8FF60` or Google Cyan `#4DD0E1`).
    - `WALKING` segments: distinct secondary color (e.g., Warm Amber `#FFB74D` or Muted Slate-Blue `#78909C`).
  - Auto-follows user location; if user pans manually, shows a subtle "置中" recenter button.
- **Lower Section — Metrics & Expandable Segment Sheet**:
  - Fixed high-contrast metrics card (Current Segment Pace, 10s Instant Pace, Total Distance, Total Time, Current Mode Pill).
  - Draggable/expandable bottom sheet displaying the ordered list of all segments so far, each row showing:
    - Segment label + color dot (`跑步 #1`, `走路 #1`, `跑步 #2`, ...)
    - Segment average pace (`m'ss"/km`)
    - Segment distance (`km`)
    - Segment duration (`MM:SS`)
- **AC**: Both active and completed segments are visibly distinguished by color on the live map and accurately listed with pace, distance, and duration in the expandable sheet.

### F5. Local Persistence, Post-Run Summary & History
- **Persistence (Room)**:
  - Stores `WorkoutSession`, `WorkoutSegment` (foreign key to session), and `TrackPoint` (foreign key to segment, ordered by timestamp) locally.
- **Post-Run Summary Screen**:
  - Shown automatically upon finishing a run (and when opening any item from History).
  - Full dual-color Google Map auto-zoomed to fit the entire route bounds.
  - Summary KPIs: Total Distance, Total Time, Total Running Distance, Overall Running Average Pace (excluding walk segments), Total Walking Time.
  - Complete per-segment breakdown list (pace, distance, duration).
- **History List Screen**:
  - Reverse-chronological list of completed workouts showing date/time, total distance, total duration, and average running pace.
  - Tap to open Summary Screen; Delete action with confirmation dialog.
- **AC**: Killing and reopening the app preserves all saved workouts with full route polylines and segment splits intact.

### F6. Minimal Settings Screen
- Accessible via a subtle gear icon on the Home screen (never shown as a first-run wizard).
- Editable settings persisted in Preferences DataStore:
  - **跑 → 走速度門檻** (`runToWalkThresholdKmh`, default `7.0 km/h`, with live `m'ss"/km` preview).
  - **走 → 跑速度門檻** (`walkToRunThresholdKmh`, default `8.0 km/h`, with live `m'ss"/km` preview).
  - Validation rule: `walkToRunThresholdKmh` MUST stay strictly greater than `runToWalkThresholdKmh` (minimum `0.5 km/h` hysteresis gap).
  - **防抖確認秒數** (`debounceSeconds`, default `5s`, range `3s–15s`).
  - **恢復預設值** button.
  - **版本資訊 & 檢查更新** row.
- **AC**: Adjusting thresholds persists across app restarts and immediately takes effect on the next workout session.

### F7. CI/CD & Google Play In-App Updates (Internal Testing Track)
- **CD Pipeline (GitHub Actions on merge to `main`)**:
  - Automatically increments/derives `versionCode` & `versionName`.
  - Builds signed Release AAB (`bundleRelease`) with full R8 shrinking, obfuscation, and `mapping.txt` using the upload keystore from GitHub Actions Secrets.
  - Verifies the AAB upload signature with `jarsigner`, uploads the `.aab` + `mapping.txt` automatically to Google Play **Internal Testing (`internal`)** track via Google Play Developer API (`PLAY_SERVICE_ACCOUNT_JSON`), and archives the `.aab` + SHA-256 `checksums.txt` on GitHub Releases.
- **In-App Update Flow (Google Play Core)**:
  - Google Play manages background auto-updates automatically with Play App Signing trust and zero Play Protect warnings.
  - On app launch (silent check) and on user tap in Settings ("檢查更新"), PureRun queries Google Play's official **In-App Updates API (`AppUpdateType.FLEXIBLE`)**.
  - If a newer release is available: displays a Material 3 dialog and launches Google Play's native flexible update flow (`startUpdateFlowForResult`).
  - Once downloaded in the background: prompts the user to restart and apply (`completeUpdate()`) seamlessly without losing Room workout data.
  - Strictly avoids `REQUEST_INSTALL_PACKAGES` and custom APK installers to comply with Google Play's Device and Network Abuse policy.
- **AC**: Merging a PR to `main` publishes a signed AAB + `mapping.txt` to Google Play Internal Testing; installed devices receive seamless Play updates and in-app flexible update prompts without losing Room workout data.

---

## 3. Out of Scope (Explicitly Excluded from v1)

- User accounts, authentication, cloud backup, or social/sharing features.
- Ads, tracking SDKs, or telemetry.
- Light theme (Dark mode only in v1).
- Auto-pause state when standing still (2-state Run/Walk only in v1).
- Manual Run/Walk toggle button (pure auto-detection in v1).
- Voice/audio pace cues, WearOS companion, heart-rate/BLE sensors, GPX export, or training plans.

---

## 4. Core Domain Model Reference (`:core:domain`)

| Concept | Type | Responsibility |
| :--- | :--- | :--- |
| `GeoPoint` | Value Object | `latitude`, `longitude`, `accuracyMeters`, `speedMps`, `timestampMillis` |
| `Distance` / `Speed` / `Pace` | Value Objects | Type-safe units & formatting (`m'ss"/km`), zero-division & boundary safety |
| `DetectionConfig` | Value Object | `runToWalkThresholdKmh`, `walkToRunThresholdKmh`, `debounceMillis` (invariant-checked) |
| `SegmentType` | Enum | `RUNNING`, `WALKING` |
| `WorkoutSegment` | Entity | `id`, `index`, `type`, `startTime`, `endTime`, `points`, `distance`, `duration`, `averagePace` |
| `WorkoutSession` | Aggregate Root | Owns ordered `segments`, session timestamps, summary metrics, and active state |
| `GpsFilter` | Domain Service | Filters inaccurate/impossible GPS samples |
| `ActivityStateMachine` | Domain Service | Pure function/stateful engine processing incoming `GeoPoint`s with hysteresis, debounce, and retroactive splitting |
| `PaceCalculator` | Domain Service | Computes segment average pace and 10s rolling instantaneous pace |

---

## 5. Non-Functional Requirements

- **Battery & GPS**: Balanced 1s–2s `PRIORITY_HIGH_ACCURACY` location updates only while a workout is active; immediately release location listeners when stopped.
- **Process-Death Resilience**: Active workout checkpoints persisted periodically to Room so Android killing the UI process never drops recorded data.
- **Reliability**: `:core:domain` achieves **100% line & branch test coverage** enforced on both pre-commit and PR CI.
- **Security**: Zero secrets in Git; Maps API key restricted by package + SHA-1; APK updates verified by SHA-256 + Android signing certificate check.

---

## 6. Implementation Milestones

Each milestone MUST be developed on a short-lived branch (`feat/m<N>-...`), verified locally (pre-commit + full tests), opened as a GitHub PR, verified green by GitHub Actions PR CI, and squash-merged to `main`.

1. **M0 — Repo, Cloud Infra & Quality Foundation**:
   - Create Public GitHub repo (`dwyanelin/run`), generate external release keystore (`~/.android/purerun-release.jks`), provision dedicated GCP project linked to Billing Account `REDACTED_BILLING_ACCOUNT_ID` with Maps SDK for Android + package/SHA-1-restricted API Key, configure `local.properties` & GitHub Secrets (`gh secret set`), and enable `main` Branch Protection (status checks required, force-push blocked, solo-maintainer merge without external review).
   - Gradle multi-module scaffold (`minSdk = 31`, `compileSdk = 36`, `targetSdk = 36`), Kotlin `-Werror`, ktlint, Detekt, Kover, `.githooks/pre-commit`, GitHub Actions PR CI & Release CD workflows.
2. **M1 — Pure Domain Core (TDD, 100% Coverage)**: Value objects, `GpsFilter`, `PaceCalculator`, `ActivityStateMachine` (hysteresis + retroactive split), ports — strictly enforced 100% line & branch coverage via Kover.
3. **M2 — Data & Background Location**: Room DB schema + DAOs, Preferences DataStore, `LocationForegroundService` (`foregroundServiceType="location"`) with lock-screen notification & crash-recovery checkpointing.
4. **M3 — Dark UI, Adaptive Icon & Live Google Map**: Material 3 design system, minimalist dark vector Adaptive Icon, Split Dark Dashboard, live dual-color Google Map polylines, expandable segment sheet, long-press Stop.
5. **M4 — Summary, History & Minimal Settings**: Post-run summary map/table, History list/delete, threshold settings with live pace preview.
6. **M5 — In-App GitHub Updater, Release R8 Build & Live CD Verification**: GitHub Releases client + SHA-256 verifier + `FileProvider` installer, verified `assembleRelease` (R8/ProGuard rules verified), live GitHub Actions Release CD producing signed APK + matching `checksums.txt`, ready for real outdoor field test on Android 17.
