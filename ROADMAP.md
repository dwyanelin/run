# Roadmap

High-level version plan for this project. Detailed requirements, domain rules, and acceptance criteria live in version-specific spec files under `docs/`.

## v1 — Personal Pure-Pace Running MVP (Current)
- **Spec**: [docs/v1-spec.md](docs/v1-spec.md)
- **Focus**:
  - Zero-login, zero-ad, dark-mode-first native Android app (Kotlin + Jetpack Compose + Material 3).
  - Screen-off background GPS recording via Foreground Service.
  - Automatic `RUNNING` ↔ `WALKING` segmentation with hysteresis, debounce, and retroactive split so walking never pollutes running pace.
  - Real-time dual-color Google Map polylines + current segment & 10s rolling pace + per-segment breakdown.
  - Local Room history persistence + minimal threshold settings.
  - Google-grade engineering SOP (DDD `:core:domain` 100% coverage, pre-commit & PR CI gates) + GitHub Releases in-app auto-updater.

## v2 — Future Ideas (Not Scheduled Yet)
- GPX / TCX export & local backup/restore.
- Optional audio pace cues via Bluetooth headphones.
- Optional manual Run/Walk override or auto-pause toggle.
- Monthly/weekly running distance & pace trend charts (100% local).
