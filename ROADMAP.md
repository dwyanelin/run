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

## v1.1 — Pro Interval Splits, Step Cadence & Social Share Cards (Current)
- **Spec**: [docs/v1.1-spec.md](docs/v1.1-spec.md)
- **Focus**:
  - Hardware low-power step counting (`TYPE_STEP_COUNTER`) with symmetrical top-right floating pill during runs, per-segment step attribution, and Summary KPIs (`總步數` + `純跑步頻 spm`).
  - Pro-runner manual Next Segment (`下一段`) in a zero-extra-height Material 3 Split Action Row (universal interval split from either Running or Walking, 2s anti-double-tap cooldown, polyline continuity).
  - Long-press Stop refined from `1.2s` to `1.0s`.
  - Flagship zero-SDK Social Share Card (`4:5` / `9:16`, Privacy Pure Route Poster / Dark Map / Transparent PNG Sticker, optional running splits) via Android System Sharesheet & `MediaStore`.

## v2 — Future Ideas (Not Scheduled Yet)
- GPX / TCX export & distance-based auto-lap (e.g. every 1 km).
- Optional audio pace cues via Bluetooth headphones.
- Optional auto-pause toggle when standing still.
- Monthly/weekly running distance & pace trend charts (100% local).
