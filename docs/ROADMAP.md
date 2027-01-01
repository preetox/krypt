# Roadmap

Honest milestone plan for KRYPT. Current detailed status lives in `STATUS.md`.

- **M0 — Project foundation**: multi-module Gradle setup, `krypt-development` branch, design tokens, engine interfaces, unit test setup, base docs.
- **M1 — Functional browser core**: shared `GeckoRuntime`, real page loading, URL/search omnibox, navigation history, back/forward/reload/stop, error handling, tab switching.
- **M2 — Visual system**: AMOLED holographic glass design system (`KryptHoloButton`, `KryptHoloRing`, `KryptGlassSurface`, `KryptSearchField`), minimal home screen, browser toolbar, tab manager.
- **M3 — Privacy system**: downloadable EasyList/EasyPrivacy filter-list updates, WebExtension-based request filtering bridge for custom rules, strict-DoH option, expanded site exception controls.
- **M4 — Browser features**: Room database migration for history/bookmarks/downloads, full Android `DownloadManager` / scoped storage integration, PDF viewer, reader mode, offline page saving, session restoration across process death.
- **M5 — Performance**: Perfetto startup traces, cold/warm launch baseline, Compose recomposition audit, Baseline Profiles, memory profiling with 10+ tabs on real devices.
- **M6 — Security & reliability**: permission audit, dependency review, lifecycle and compatibility test matrix, automated UI tests on emulator/device.
- **M7 — Release prep**: signed release APK instructions, R8 keep-rule verification, reproducible build check, real device screenshots.
- **M8 — Independent engine research**: long-term exploratory track only; will not replace GeckoView unless genuinely ready.
