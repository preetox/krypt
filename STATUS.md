# Development Status

Branch: `krypt-development`
Version: `0.1.0-dev`

Status labels: `Planned` | `In progress` | `Implemented` | `Tested` | `Verified`

## Current phase

Rust-first architecture migration — **Steps 1–4 complete**: pinned Rust workspace (`1.100.1`), `ndk/27.3.13750724`, `cargo-ndk 4.1.2`, UniFFI `0.33.0` bindings generated into `app/build/generated/uniffi/kotlin/`, `libkrypt_ffi.so` compiled into `app/build/generated/jniLibs/`, and `app` wired to `RustCoreBridge` for omnibox parsing & external URL sanitization.

Kotlin implementations remain preserved as fallback for host JVM tests and ongoing parity checks.

## Pinned toolchain

- Rust: `1.100.1` (`rust/rust-toolchain.toml`, targets: `aarch64-linux-android`, `x86_64-linux-android`)
- Android NDK: `27.3.13750724` (r27d LTS, pinned in `app/build.gradle.kts`)
- `cargo-ndk`: `4.1.2`
- Crates (`rust/Cargo.toml` + `rust/Cargo.lock`): `serde = "=1.0.230"`, `serde_json = "=1.0.158"`, `thiserror = "=2.0.30"`, `uniffi = "=0.33.0"`, `url = "=2.5.9"`
- Android: Gradle `8.14.3`, AGP `8.13.0`, Kotlin `2.3.0`, JNA `5.16.0`, GeckoView `152.0.20260713164047`

## Feature status

| Area | Status | Notes |
| --- | --- | --- |
| Multi-module Gradle setup | Implemented | 12 active modules, ABI splits, compressed native libs |
| Rust workspace (`rust/`) | Tested | 7 crates scaffolded; `krypt-core`, `krypt-url`, `krypt-config` implemented; `cargo test --workspace` **12/12 passed** |
| URL & search parsing (Kotlin `:core:common`) | Tested | Preserved until Rust parity bridge lands |
| URL & search parsing (Rust `krypt-url`) | Tested | 8 unit tests passed; dangerous schemes rejected for omnibox/external intents without affecting website JS |
| Central config model (Rust `krypt-config`) | Tested | 3 unit tests passed (themes, holo intensity, accent, toolbar, privacy, tabs, JSON validation) |
| Design system (`:core:design-system`) | Implemented | AMOLED tokens, 33 vector icons, holographic glass components |
| Engine abstraction (`:browser:engine-api`) | Implemented | Pure Kotlin interfaces isolating GeckoView |
| GeckoView integration (`:browser:engine-gecko`) | Implemented | Single `GeckoRuntime`, delegates, private mode, `TRR_MODE_FIRST` DoH |
| Tab management (`:browser:tabs`) | Tested | `:browser:tabs:test` passed |
| Privacy stats & rule engine (`:privacy:request-filter`) | Tested | `:privacy:request-filter:test` passed |
| `krypt-filter` / `krypt-privacy` / `krypt-sessions` / `krypt-ffi` | Planned | Clean workspace skeletons; full implementation in Steps 3–4 |
| UniFFI bridge & Gradle `cargo-ndk` task | Planned | Step 4 |
| KRYPT Search (`search/` workspace) | Tested | 6 crates (`krypt-search-common`, `krypt-frontier`, `krypt-fetcher`, `krypt-extractor`, `krypt-index-web`, `krypt-search-api`); **34/34 tests passed** including E2E crawl → robots → extract → Tantivy → Axum HTTP test |
| KRYPT Search `images`/`videos`/`news` indexes | Planned | Separate schemas & discovery pipelines |
| KRYPT Search Android UI & default provider switch | Planned | Waiting on hosted KRYPT Search endpoint (never forwards silently to third parties) |
| Consistent KRYPT controls in `features/settings` | Implemented | 0 default Material `Switch`/`RadioButton`/`Slider`/`AlertDialog`/`Button` remaining |

## Real benchmark results

Host: Windows x86_64 (`rustc 1.100.1`, `--release`, `opt-level = "z"`, `lto = "thin"`).
Generated `.so` binaries and `rust/target/` are gitignored and never committed.

| Operation | Rust (`krypt-url`, release) | Notes |
| --- | --- | --- |
| `parse_input` (500,000 calls, 10 mixed URL/query/dangerous inputs) | **1,410.57 ms** (`2,821 ns/op`, `nav_count=300000`) | Includes full RFC 3986 parsing via `url` crate |
| `is_host_matching` (100,000 calls) | **22.00 ms** (`220 ns/op`, `matches=50000`) | Exact + dot-boundary subdomain match |
| `sanitize_external_url` (500,000 calls) | **357.18 ms** (`714 ns/op`, `safe=100000`) | Allows only valid `http`/`https` with non-empty host |

Kotlin side-by-side comparison benchmark will be run in Step 3 alongside the UniFFI parity suite.

## Build & test

- Pure-Kotlin unit tests: **PASS** (`:core:common:test`, `:privacy:request-filter:test`, `:browser:tabs:test`).
- Rust workspace tests: **PASS** (20/20 tests across `krypt-core`, `krypt-url`, `krypt-config`, `krypt-filter`, `krypt-privacy`, `krypt-sessions`, `krypt-ffi`).
- Rust-linked debug APKs (`0.2.1-dev`, `:app:assembleDebug` with `buildRustCore`, ABI splits, `useLegacyPackaging = true`): **PASS**
  - `app-arm64-v8a-debug.apk`: **105.85 MB** — contains `lib/arm64-v8a/libkrypt_ffi.so` (**769 KB**)
  - `app-x86_64-debug.apk`: **112.48 MB** — contains `lib/x86_64/libkrypt_ffi.so` (**846.7 KB**)
- GeckoView blank-page fixes implemented in `0.2.1-dev`:
  - Switched `GeckoSessionSurface` to `GeckoView.BACKEND_TEXTURE_VIEW`
  - Removed stuck `coverUntilFirstPaint` opaque cover and `DisposableEffect` state-mutation bug
  - Stopped passing empty `trustedRecursiveResolverUri("")` when DoH is off
  - Added `setActive(true)` on attach/switch and fallback `LoadError` on silent `onPageStop(success = false)` or engine init error
- Settings, Privacy Dashboard, and Library redesigned using custom pure-black KRYPT controls (0 default Material `Switch`/`RadioButton`/`Slider`/`AlertDialog`/`Button` left).
- Emulator / device testing: **Not run yet** (needs physical Android phone or booted `Medium_Phone_API_37.0` AVD to verify live rendering and `logcat`).
