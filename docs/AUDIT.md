# KRYPT Project Health Audit

Audited on branch `krypt-development` at commit `64536dd`.
No fabricated findings or untested device claims are included below.

## Summary

- Kotlin files remaining (excluding `build/`): **38** (33 source + 5 unit test files)
- Rust files currently in repo (excluding `target/`): **19** (9 in `rust/` + 10 in `search/`)
- Android APK (`0.2.1-dev`): builds cleanly (`105.85 MB` arm64-v8a / `112.48 MB` x86_64) with `libkrypt_ffi.so` bundled.
- Rust tests: **20/20** passing in `rust/` + **34/34** passing in `search/`.
- Real Android device testing: **not yet executed in this environment** (no device attached via ADB; ~1 GB free RAM prevents booting an x86_64 AVD alongside builds).

## Findings

### [Critical] Blank page rendering on device not yet verified after `0.2.1-dev` fix
- **Component:** `browser/engine-gecko/src/main/kotlin/dev/krypt/browser/gecko/GeckoSessionSurface.kt`, `GeckoBrowserEngine.kt`, `GeckoBrowserSession.kt`
- **Description:** Previous builds (`0.2.0-dev`) could show a permanent blank `#050507` surface due to `SurfaceView` z-ordering in Compose, a stuck `coverUntilFirstPaint` overlay, a `DisposableEffect` state-mutation bug in `AndroidView.factory`, and empty `trustedRecursiveResolverUri("")`. Fixes shipped in `cf0a1fa` (`0.2.1-dev`).
- **Reproduction:** Install `0.2.0-dev` on Android, enter a public URL (e.g., `https://example.com`).
- **Evidence:** Code audit of `GeckoSessionSurface.kt` lines 23–55 and `GeckoBrowserEngine.kt` lines 149–157 prior to `cf0a1fa`.
- **Proposed fix:** Shipped `BACKEND_TEXTURE_VIEW`, removed stuck cover, removed `DisposableEffect` bug, guarded empty DoH URI, added `setActive(true)` and fallback `LoadError` + `KryptGecko*` logcat output.
- **Verification method:** Install `0.2.1-dev` on a physical Android device, load 5+ real websites, switch tabs, background/foreground app, and capture `adb logcat -s KryptGeckoEngine KryptGeckoSession KryptGeckoSurface KryptController`. **Status: Pending device verification.**

### [High] Android app is still Kotlin/Compose with a Rust FFI core (not yet Rust-native UI)
- **Component:** `app/`, `core/design-system/`, `features/*`, `browser/engine-gecko/`
- **Description:** 38 `.kt` files still own the Android UI, lifecycle, navigation chrome, and GeckoView integration. Only URL parsing and external URL sanitization currently route through `libkrypt_ffi.so` at runtime.
- **Proposed fix:** Follow the Slint/Servo evaluation gate in [RUST_MIGRATION.md](RUST_MIGRATION.md) before replacing working Android UI or GeckoView.
- **Verification method:** Side-by-side Rust-native Android prototype tested on a physical phone for IME, insets, TalkBack, and real page rendering.

### [High] KRYPT Search is not yet wired to the Android browser default provider
- **Component:** `core/common/src/main/kotlin/dev/krypt/core/common/SearchEngine.kt`, `search/`
- **Description:** `search/` implements the independent web vertical slice (`krypt-search-common`, `krypt-frontier`, `krypt-fetcher`, `krypt-extractor`, `krypt-index-web`, `krypt-search-api`), but `SearchEngine` in the Android app still defaults to DuckDuckGo because no hosted KRYPT Search endpoint exists yet.
- **Proposed fix:** Add a `KRYPT Search` endpoint configuration option once a dev/prod server is running; never silently fall back to Google or other third parties.
- **Verification method:** Run `krypt-search-server` against a crawled corpus and verify omnibox queries hit `/v1/search/web`.

### [High] No subresource custom ad-blocking hook in GeckoView Java API
- **Component:** `browser/engine-gecko/`, `privacy/request-filter/`, `rust/crates/krypt-filter/`
- **Description:** GeckoView's public Java API provides Enhanced Tracking Protection (`ContentBlocking`), Safe Browsing, cookie isolation, and `onContentBlocked` reporting, but no generic synchronous subresource interception hook for custom EasyList rules without a bundled WebExtension (`webRequest.onBeforeRequest`).
- **Proposed fix:** Keep documentation honest about this boundary; build a bundled WebExtension bridge when moving to custom filter-list enforcement.
- **Verification method:** Automated privacy test loading a fixture page with known blocked third-party scripts and confirming actual network blocking.

### [Medium] `TabManager.kt` has 5 Kotlin 2.4 future-error warnings
- **Component:** `browser/tabs/src/main/kotlin/dev/krypt/browser/tabs/TabManager.kt`
- **Description:** Functions using expression bodies with `synchronized(lock)` and early `return` produce compiler warnings that become errors in Kotlin 2.4.
- **Proposed fix:** Convert to block bodies when touching `TabManager.kt` (or retire once `krypt-sessions` replaces it).
- **Verification method:** `./gradlew :browser:tabs:compileKotlin` emits 0 warnings.

### [Medium] `images`, `videos`, and `news` search indexes are not built yet
- **Component:** `search/`
- **Description:** Only the `web` Tantivy index and API routes exist today. Specialized vertical schemas, media metadata extractors, and freshness-aware news ranking are still planned.
- **Verification method:** Add dedicated crates (`krypt-index-images`, `krypt-index-videos`, `krypt-index-news`) with unit and E2E tests.

### [Medium] `core/storage` uses DataStore + JSON rather than a transactional Rust/SQLite store
- **Component:** `core/storage/src/main/kotlin/dev/krypt/core/storage/KryptPreferencesRepository.kt`
- **Description:** Bookmarks, shortcuts, and up to 250 history entries are JSON-serialized inside DataStore Preferences. Works for small data sets, does not scale to bookmark folders, large history, or downloads.
- **Proposed fix:** Move persistent data to a Rust SQLite crate (`krypt-storage`) as part of the Rust migration.

### [Low] Unstripped/fat dependency size from GeckoView (`105.85 MB` arm64-v8a)
- **Component:** `browser/engine-gecko/`, `app/build.gradle.kts`
- **Description:** `libxul.so` (`145.11 MB` raw on arm64-v8a) plus `omni.ja` (`13.92 MB`) dominates APK size. Rust `libkrypt_ffi.so` is only `769 KB` raw (`~0.54 MB` compressed).
- **Proposed fix:** Evaluate release R8 shrink numbers and continue evaluating Servo binary size on Android.
