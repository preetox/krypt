# Rust-Native Migration Log

Branch: `krypt-development`

KRYPT is migrating toward a Rust-first architecture without deleting working functionality before its replacement is proven on real Android hardware.

## Honest framework evaluation gate

### UI framework candidate: Slint (`1.19.1`)
- **Strengths:** Pure-Rust declarative UI, mature Skia/software rendering, runs on Android via `android-activity`, good fit for custom AMOLED holographic glass drawing.
- **Verified limitations on Android (must be tested in a prototype before committing):**
  - Requires a small Java helper (`SlintAndroidJavaHelper.java`) for Android `InputMethodManager` (IME / soft keyboard). That is isolated platform glue, not pure Rust.
  - Known OEM `WindowInsetsAnimation` regressions affecting soft keyboard visibility on some Android 12+ devices.
  - Android **TalkBack / accessibility tree** support is still limited compared to native Android views because custom canvas rendering bypasses `android.view.View`.
- **Gate:** Build a small Slint Android prototype and test touch, IME composition, selection, clipboard, insets, rotation, and TalkBack on a physical phone before replacing Compose UI.

### Rendering engine candidate: Servo (`libservo` / `ServoView`)
- **Strengths:** Rust-native, memory-safe web engine with active Android `servoshell` progress (touch, software keyboard, pinch-to-zoom).
- **Verified limitations on Android (as of late 2026):**
  - Not a drop-in replacement for GeckoView or Android WebView; requires a custom JNI view/callback layer (`ServoView` + `JNIServo`).
  - Media playback relies on external dependencies (e.g., GStreamer), which increases cross-compilation and APK packaging complexity.
  - No drop-in equivalent yet for Mozilla GeckoView's mature Enhanced Tracking Protection, Safe Browsing, WebExtensions, and full modern web app compatibility.
- **Gate:** Keep GeckoView as the working engine until Servo passes compatibility, auth, media, and memory tests on real Android devices.

## Current Rust modules (19 `.rs` files)

### Browser core (`rust/`)
- `rust/crates/krypt-core/src/lib.rs` — shared errors, versioning, `CoreInfo` (**Tested**)
- `rust/crates/krypt-url/src/lib.rs` — URL normalization, search classification, host matching, scheme safety (**Tested + Benchmarked**)
- `rust/crates/krypt-config/src/lib.rs` — central validated configuration model (**Tested**)
- `rust/crates/krypt-theme/src/lib.rs` — global theme engine with 8 built-in themes, WCAG contrast checks, JSON import/export (**Tested**)
- `rust/crates/krypt-filter/src/lib.rs` — indexed Adblock-style domain matcher (**Tested**)
- `rust/crates/krypt-privacy/src/lib.rs` — isolated normal/private stats tracker & site exceptions (**Tested**)
- `rust/crates/krypt-sessions/src/lib.rs` — session policy, private exclusion, LRU suspension (**Tested**)
- `rust/crates/krypt-ffi/src/lib.rs` + `src/bin/uniffi-bindgen.rs` — UniFFI `0.33.0` bridge (**Tested + Bundled in APK**)

### Search backend (`search/`)
- `search/crates/krypt-search-common/src/lib.rs` — types, canonical URL norm, SHA-256 hashing (**Tested**)
- `search/crates/krypt-frontier/src/lib.rs` — durable SQLite crawl queue (**Tested**)
- `search/crates/krypt-fetcher/src/{lib,robots,ssrf}.rs` — RFC 9309 robots + SSRF-safe fetcher (**Tested**)
- `search/crates/krypt-extractor/src/lib.rs` — HTML extraction + boilerplate removal (**Tested**)
- `search/crates/krypt-index-web/src/lib.rs` — Tantivy `0.27.0` web index (**Tested**)
- `search/crates/krypt-search-api/src/{lib,main}.rs` + `tests/end_to_end.rs` — Axum `0.8.9` API + CLI + E2E test (**Tested**)

## Remaining Kotlin files (38 `.kt` files)

All 38 files remain intact until the Slint/Servo evaluation gate passes and Rust replacements are verified on device.

### App shell (5)
- `app/src/main/kotlin/dev/krypt/browser/KryptAppContainer.kt`
- `app/src/main/kotlin/dev/krypt/browser/KryptApplication.kt`
- `app/src/main/kotlin/dev/krypt/browser/KryptBrowserController.kt`
- `app/src/main/kotlin/dev/krypt/browser/MainActivity.kt`
- `app/src/main/kotlin/dev/krypt/browser/RustCoreBridge.kt` (platform bridge to `libkrypt_ffi.so`)

### Browser engine & tabs (9)
- `browser/engine-api/src/main/kotlin/dev/krypt/browser/engine/{BrowserEngine,EngineModels}.kt`
- `browser/engine-gecko/src/main/kotlin/dev/krypt/browser/gecko/{GeckoBrowserEngine,GeckoBrowserSession,GeckoPrivacyMapper,GeckoSessionSurface}.kt`
- `browser/tabs/src/main/kotlin/dev/krypt/browser/tabs/{TabManager,TabModels}.kt`
- `browser/tabs/src/test/kotlin/dev/krypt/browser/tabs/TabManagerTest.kt`

### Core (12)
- `core/common/src/main/kotlin/dev/krypt/core/common/{Models,SearchEngine,UrlUtils}.kt`
- `core/common/src/test/kotlin/dev/krypt/core/common/{SearchEngineTest,UrlUtilsTest}.kt`
- `core/design-system/src/main/kotlin/dev/krypt/core/designsystem/components/{KryptControls,KryptHoloComponents}.kt`
- `core/design-system/src/main/kotlin/dev/krypt/core/designsystem/icons/KryptIcons.kt`
- `core/design-system/src/main/kotlin/dev/krypt/core/designsystem/theme/{KryptTheme,KryptTokens}.kt`
- `core/storage/src/main/kotlin/dev/krypt/core/storage/{BrowserPreferences,KryptPreferencesRepository}.kt`

### Features & privacy (12)
- `features/home/src/main/kotlin/dev/krypt/features/home/HomeScreen.kt`
- `features/browser/src/main/kotlin/dev/krypt/features/browser/BrowserScreen.kt`
- `features/tab-manager/src/main/kotlin/dev/krypt/features/tabs/TabManagerScreen.kt`
- `features/settings/src/main/kotlin/dev/krypt/features/settings/{LibraryScreen,PrivacyDashboardScreen,SettingsComponents,SettingsScreen}.kt`
- `privacy/request-filter/src/main/kotlin/dev/krypt/privacy/{DomainFilterEngine,PrivacySettings,PrivacyStats}.kt`
- `privacy/request-filter/src/test/kotlin/dev/krypt/privacy/{DomainFilterEngineTest,PrivacyStatsTrackerTest}.kt`

## Migration status

**Not complete.** Android UI, lifecycle, storage, and GeckoView still run in Kotlin/Compose. Rust currently powers `libkrypt_ffi.so` (URL parsing & sanitization in runtime, plus tested `filter`/`privacy`/`sessions`/`config`/`theme` crates) and the entire standalone `search/` engine.
