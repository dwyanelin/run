# AGENTS.md — Engineering Guidelines & SOP

This file is the authoritative engineering rulebook for this repository. Every contributor and AI agent MUST follow these rules without exception.

## 1. Project Context & Language Policy
- **Product**: Personal Android running app — zero login, zero ads, 100% local-first, adaptive Light & Dark themes, Google-grade UI/UX.
- **Documentation**:
  - Before designing or implementing any change, consult `ROADMAP.md` and the relevant version specs under `docs/v*-spec.md`; where versions overlap, the latest effective spec is the source of truth for behavior, domain rules, and acceptance criteria.
  - Keep documentation synchronized conditionally based on change scope (pure bug fixes and internal refactors that preserve specified behavior require no doc edits):
    - **Specs (`docs/v*-spec.md`)**: Update the latest effective spec whenever user-visible behavior, domain rules, or acceptance criteria change; create a new `docs/vX.Y-spec.md` for a new version milestone.
    - **Roadmap (`ROADMAP.md`)**: Update when adding or adjusting version milestones, or when completing major capabilities.
    - **Architecture (`AGENTS.md` Section 3)**: Update when changing module structure, dependency boundaries, or core ports/adapters (single source of truth; NEVER create a parallel `docs/ARCHITECTURE.md`).
    - **README (`README.md`)**: Update when changing local build setup, common commands, or high-level highlights.
- **Language**:
  - Communicate with the user in **Taiwan Traditional Chinese (台灣繁體中文 / `zh-TW`)**.
  - Write all code, identifiers, comments, KDoc, commit messages, PR descriptions, and technical docs in **English** (except user-facing **Taiwan Traditional Chinese** UI strings in `strings.xml` and product docs where specified).
  - All user-facing UI strings MUST strictly follow **Taiwan Traditional Chinese (`zh-TW`)** conventions and terminology (e.g., `鎖定螢幕`, `背景`, `本機`, `網路`, `預設`, `應用程式`), avoiding Mainland China terms (e.g., `鎖屏`, `後台`, `本地`, `網絡`, `默認`, `應用`).

## 2. Tech Stack
- **Platform**: Native Android (`minSdk = 31`, `compileSdk = 37`, `targetSdk = 37`; Kotlin, single-platform).
- **UI**: Jetpack Compose + Material 3 (Adaptive Light & Dark Theme), Maps Compose (Google Maps SDK for Android), Compose `Canvas` (local trend charts & share cards).
- **Async & DI**: Kotlin Coroutines + `StateFlow`, Hilt.
- **Persistence & Export**: Room (SQLite) for workouts/segments/trackpoints; Preferences DataStore for detection and run-assist settings; local JSON backup & `GPX 1.1` / `TCX v2` export.
- **Location, Sensors & System Services**: `FusedLocationProviderClient` inside a `location`-type Android Foreground Service, hardware step counter (`TYPE_STEP_COUNTER`), offline Android `TextToSpeech` + `AudioFocus`, `PowerManager` Battery Saver monitor, Google Play In-App Updates API.
- **Quality Tooling**: Gradle Kotlin DSL (Gradle 9.6 / AGP 9.5), Kover (coverage), ktlint (Google Android Kotlin Style), Detekt, Android Lint, JUnit 5.

## 3. Architecture: DDD + Clean Architecture (Hexagonal)
Control and business rules MUST live strictly inside the pure Domain Core. Dependencies point **strictly inward**.

```text
:app                  -> Entry point, Navigation, DI assembly
:feature:run          -> Active run screen + UDF ViewModel
:feature:history      -> History list, local trends & summary detail (share/export) + UDF ViewModel
:feature:settings     -> Detection threshold, auto-lap & audio cue settings + UDF ViewModel
:core:designsystem    -> Material 3 Dark theme tokens, typography, shared UI components
:core:data            -> Adapters (Room, Foreground Location Service, Step Sensor, Offline TTS, Battery Saver Monitor, DataStore, Play In-App Updates)
:core:domain          -> Pure Kotlin JVM module (ZERO Android/framework dependencies)
```

### Hard Architectural Rules
1. **Pure `:core:domain`**:
   - MUST be a pure Kotlin JVM Gradle module (`kotlin("jvm")`).
   - **FORBIDDEN** imports in `:core:domain`: `android.*`, `androidx.*`, Room, Play Services, Compose, Hilt, Retrofit/OkHttp.
   - Houses Entities, Value Objects (`Pace`, `Distance`, `Speed`, `Segment`, `WorkoutSession`, `DetectionConfig`), Domain Services (`ActivityStateMachine`, `PaceCalculator`, `GpsFilter`), and Ports (repository, location stream, clock, updater interfaces).
   - Enable `explicitApi()` in `:core:domain` to keep public contracts intentional.
2. **Determinism**:
   - NEVER call `System.currentTimeMillis()`, `System.nanoTime()`, or `Instant.now()` directly inside domain logic. Always inject a `Clock` port so all time-dependent logic is 100% deterministic in tests.
3. **Unidirectional Data Flow (UDF)**:
   - Every ViewModel exposes a single immutable `StateFlow<UiState>` and receives explicit user intents/events.
   - Business rules (pace math, Run/Walk state transitions, GPS filtering) MUST NOT live in ViewModels, Composables, Services, or Room DAOs.
4. **Module Isolation**:
   - `:feature:*` modules depend on `:core:domain` and `:core:designsystem` ONLY — never on concrete classes in `:core:data`.

## 4. UI/UX Standards (Google-Tier Material 3)
- **Adaptive High-Contrast Themes & Material You**: Supports `SYSTEM` (default), `LIGHT`, and `DARK` modes plus optional Android 12+ Material You Dynamic Color (`dynamicLightColorScheme` / `dynamicDarkColorScheme`, default off) using Material 3 `colorScheme` tokens (never hardcoded dark hex constants in UI). Dual-mode semantic accents (`LocalPureRunSemanticColors`) preserve WCAG AA+ (>= 4.5:1) Running/Walking/Danger distinction across both brand and wallpaper palettes.
- **Tabular Numerals**: All live changing numeric metrics (pace, distance, timer) MUST use `fontFeatureSettings = "tnum"` so digits never jitter horizontally.
- **Zero Friction**: App opens directly to the ready-to-run state. Never add login gates, onboarding wizards, permission nag walls before needed, or ads.
- **Progressive Disclosure & Non-Blocking Guards**: Contextual warnings (such as Battery Saver GPS alerts) appear strictly when the condition is active, never block primary flows, avoid shifting active dashboard controls, and provide a direct one-tap resolution shortcut.
- **Mistake Prevention**: Ending an active run requires a **long-press** gesture with visual progress feedback; deleting a workout requires explicit confirmation.

## 5. Quality Gates & Engineering SOP (Non-Negotiable)

### Static Analysis & Type Safety
- Kotlin compiler **`allWarningsAsErrors = true`** (`-Werror`) across all modules.
- **ktlint** enforcing the official Android Kotlin Style Guide.
- **Detekt** with strict ruleset; zero unresolved findings.
- **Android Lint** with `warningsAsErrors = true` on PR CI.
- Do NOT add `@Suppress` or rule exclusions without an inline comment explaining why it is unavoidable.

### Testing & Coverage Policy
- **`:core:domain`**: **100% line AND branch coverage** strictly enforced by Kover.
  - Write behavior-driven tests covering edge cases (GPS accuracy spikes, hysteresis boundary oscillation, retroactive split boundary math, zero-distance pace, process recovery).
  - Do NOT game coverage with meaningless assertions or Kover exclusion hacks.
- **`:core:data` & `:feature:*`**: Behavior-focused unit tests (ViewModels, Room DAOs, mappers, Play In-App Updates adapter) and Compose UI tests for critical user flows (target >= 80% meaningful coverage).
- **TDD Preference**: Implement `:core:domain` models, services, and 100% covered tests *before* wiring Android adapters or Compose UI.

### Git Workflow, Hooks & CI/CD
- **Trunk-Based Development**: `main` is always releasable and protected by the Protect main GitHub Ruleset.
- **Branches & Commits**: Short-lived branches (`feat/...`, `fix/...`, `chore/...`), small reviewable PRs, **Conventional Commits** (`feat(domain): ...`, `fix(run): ...`, `test(domain): ...`).
- **Local Pre-Commit Hook** (versioned in `.githooks/pre-commit`, fast ~3–8s):
  1. `:core:domain` compilation (`-Werror`)
  2. `ktlintCheck` + `detekt`
  3. `:core:domain` unit tests + Kover **100% line & branch coverage** check
  - Bypassing hooks (`git commit --no-verify`) is **FORBIDDEN**.
- **PR CI Gate** (GitHub Actions — mandatory before merge):
  1. Full multi-module compile (`-Werror`)
  2. `ktlintCheck`, `detekt`, Android `lint`
  3. `:core:domain` 100% line & branch coverage gate + all module tests
  4. Release build verification
- **CD on Merge to `main`**:
  - Builds signed Release AAB (`bundleRelease`) with R8 obfuscation (`mapping.txt`), uploads automatically to Google Play **Internal Testing** track via Play Developer API, and archives the signed AAB + SHA-256 `checksums.txt` on GitHub Releases.

## 6. Security & Privacy Hard Rules (Public Repository)
- This repository is **PUBLIC**. **NEVER** commit:
  - Google Maps API Keys
  - Android Release Keystores (`.jks`, `.keystore`) or signing passwords
  - Personal tokens, credentials, billing account IDs, or personal GPS logs
- Store secrets strictly in gitignored `local.properties` (local) and GitHub Actions Secrets (CI).
- Restrict the Google Maps API Key by Android package name and signing certificate SHA-1.
- Distribution and in-app updates MUST go strictly through **Google Play** (Internal Testing track + official Google Play In-App Updates API). NEVER declare `REQUEST_INSTALL_PACKAGES` or build custom APK self-installers.
- Zero third-party analytics, crash-reporting SDKs, or cloud telemetry.
