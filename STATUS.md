# Development Status

Branch: `krypt-development`
Version: `0.1.0-dev`

Status labels: `Planned` | `In progress` | `Implemented` | `Tested` | `Verified`

## Current phase

M0 / M1 / M2 vertical slice (foundation, GeckoView core, holographic UI shell, initial privacy dashboard & settings).

## Feature status

| Area | Status | Notes |
| --- | --- | --- |
| Multi-module Gradle setup | Implemented | 12 active modules, Gradle 8.14.3 wrapper, AGP 8.13.0, Kotlin 2.3.0 |
| URL & search parsing (`:core:common`) | Tested | Compiled; `:core:common:test` passed |
| Design system (`:core:design-system`) | Implemented | AMOLED tokens, 33 vector icons, holographic glass components; compiled cleanly |
| Engine abstraction (`:browser:engine-api`) | Implemented | Pure Kotlin interfaces isolating rendering engine; compiled cleanly |
| GeckoView integration (`:browser:engine-gecko`) | Implemented | GeckoView `152.0.20260713164047`, shared `GeckoRuntime`, delegates, private mode, `TRR_MODE_FIRST` DoH; compiled cleanly |
| Tab management (`:browser:tabs`) | Tested | Groups, recently closed (normal only), LRU suspension; `:browser:tabs:test` passed |
| Privacy stats & rule engine (`:privacy:request-filter`) | Tested | Real event tracker + starter rule parser; `:privacy:request-filter:test` passed |
| Storage (`:core:storage`) | Implemented | DataStore for prefs, shortcuts (using `DefaultShortcuts`), bookmarks, non-private history; compiled cleanly |
| Home screen (`:features:home`) | Implemented | Minute-boundary clock, search/URL field, shortcuts, recently visited, holo pill dock; compiled cleanly |
| Browser screen (`:features:browser`) | Implemented | Full-bleed GeckoView, loading bar, error view, holographic glass toolbar; compiled cleanly |
| Tab manager (`:features:tab-manager`) | Implemented | Normal/private grid, search, reopen closed; compiled cleanly |
| Privacy dashboard & settings (`:features:settings`) | Implemented | Real counters, exceptions, controls, bookmarks/history library; compiled cleanly |
| App shell (`:app`) | Implemented | `MainActivity`, `KryptApplication`, `KryptBrowserController`, adaptive icon; `:app:compileDebugKotlin`, `:app:dexBuilderDebug`, `:app:mergeExtDexDebug` passed |
| EasyList/EasyPrivacy subscription downloads | Planned | M3 |
| Room SQLite migration | Planned | M4 |
| Full download manager & PDF viewer | Planned | M4 (basic `DownloadManager` handoff exists in `KryptBrowserController`) |
| Reader mode & offline reading | Planned | M4 |
| Perfetto / Macrobenchmark profiling | Planned | M5 |
| Device compatibility & UI tests | Planned | M6 |
| Release signing & R8 verification | Planned | M7 |

## Build & test

- Pure-Kotlin unit tests: **PASS** (`:core:common:test`, `:privacy:request-filter:test`, `:browser:tabs:test`).
- Kotlin compilation: **PASS** across all 12 modules.
- Debug APKs (`:app:assembleDebug` with ABI splits + `useLegacyPackaging = true`): **PASS**
  - `app-arm64-v8a-debug.apk`: **105.26 MB** (down from 381.4 MB fat APK)
  - `app-x86_64-debug.apk`: **111.86 MB**
- Why not under 50 MB? Mozilla GeckoView `152.0.20260713164047` itself (`libxul.so` + `omni.ja` + codecs + NSS) takes ~90 MB even compressed on `arm64-v8a`. No features were removed.
- Emulator / device testing: Not run yet.

## Known warnings & cleanup items

- `TabManager.kt`: 5 Kotlin 2.4 future-error warnings (`return` in expression body with `synchronized(lock)`).
- `PrivacyDashboardScreen.kt`: 1 redundant always-true condition warning on line 272.
- `GeckoBrowserSession.kt`: `onAndroidPermissionsRequest` parameter nullability (`Array<out String>?`) should be double-checked when updating GeckoView.
- No independent security audit or benchmark measurements exist yet.
