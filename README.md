# PureRun

Personal, distraction-free Android running app (`com.dwyanelin.run`) — zero login, zero ads, 100% local-first, dark-mode-first, built with Kotlin, Jetpack Compose, and Material 3.

## Highlights (`v2.2`)

- **Pure Running Pace**: Automatically separates `RUNNING` and `WALKING` segments with hysteresis, debounce, and retroactive splitting so walking breaks never pollute running pace.
- **Screen-Off GPS & Battery Saver Guard**: Records tracks via a `location`-type Foreground Service with a non-blocking Material 3 warning banner and lock-screen notification alert whenever Android Battery Saver is active.
- **Interval & Live Run Controls**: Dual-color live Google Map polylines, current segment & 10s rolling pace, manual Next Segment (`下一段`) split with cooldown, and 1.0s long-press Stop.
- **Step Count & Pure Running Cadence**: Hardware low-power step counting (`TYPE_STEP_COUNTER`), per-segment step attribution, and Summary KPIs (`總步數` / `純跑步頻 spm`).
- **Auto-Lap & Offline Audio Cues**: Distance-based pure-running auto-lap (`Off` / `400m` / `1 km` / `2 km`) and 100% offline Android `TextToSpeech` headset pace cues with `AudioFocus` music ducking.
- **Local History, Trends, Share & Export**: Room (SQLite) persistence, running-only split filter (`只看跑步`), local weekly/monthly trend charts, zero-SDK social share cards (`4:5` / `9:16` / transparent PNG sticker), JSON backup/restore, and `GPX 1.1` / `TCX v2` export.

## Architecture & Documentation

PureRun follows DDD + Clean Architecture (Hexagonal) with a pure Kotlin JVM `:core:domain` module enforced at **100% line & branch coverage** via Kover:

- [`AGENTS.md`](AGENTS.md) — Engineering guidelines, module architecture, quality gates, and security rules.
- [`ROADMAP.md`](ROADMAP.md) — Version milestones (`v1` through `v2.2` and future ideas).
- [`docs/`](docs/) — Version-specific product & technical specifications (`v1-spec.md` – `v2.2-spec.md`) and [`privacy-policy.html`](docs/privacy-policy.html).

## Local Development Setup

### Prerequisites
- **JDK 17** (Temurin recommended)
- **Android SDK**: `platform-tools`, `platforms;android-37.0`, `build-tools;37.0.0` (`minSdk = 31`, `compileSdk = 37`, `targetSdk = 37`)
- **Gradle Wrapper**: `./gradlew` (Gradle 9.6.1 / AGP 9.5.3)

### Configure Local Secrets & Git Hooks
1. Create or update gitignored `local.properties` in the repo root:
   ```properties
   sdk.dir=/path/to/Android/sdk
   MAPS_API_KEY=your_package_and_sha1_restricted_google_maps_api_key
   ```
2. Enable the versioned pre-commit quality gate (runs `-Werror`, `ktlintCheck`, `detekt`, `:core:domain:test`, and 100% Kover check):
   ```bash
   git config core.hooksPath .githooks
   ```
3. *(Optional)* For local signed release builds, set `PURERUN_KEYSTORE_PATH`, `PURERUN_STORE_PASSWORD`, `PURERUN_KEY_ALIAS`, and `PURERUN_KEY_PASSWORD` as environment variables or in `~/.android/purerun-signing.env`.

### Common Commands
```bash
# Build debug APK
./gradlew :app:assembleDebug

# Fast quality gate (same checks as .githooks/pre-commit)
./gradlew ktlintCheck detekt :core:domain:test :core:domain:koverVerify

# Full CI verification suite
./gradlew ktlintCheck detekt lint :core:domain:test :core:domain:koverVerify testDebugUnitTest assembleRelease bundleRelease
```

## Privacy & Distribution

- **Zero Telemetry**: All workouts, tracks, and preferences stay strictly on-device with zero third-party analytics or crash-reporting SDKs.
- **Google Play CD**: Merges to `main` automatically build a signed, R8-minified Release AAB, publish to the Google Play **Internal Testing** track, and archive the AAB + SHA-256 `checksums.txt` on GitHub Releases. In-app updates use the official Google Play In-App Updates API.
