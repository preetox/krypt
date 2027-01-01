<p align="center">
  <img src="assets/branding/symbol-silver-transparent.png" alt="KRYPT" width="112" />
</p>

<h1 align="center">KRYPT</h1>

<p align="center">
  Privacy-first Android browser and independent search engine.<br />
  No accounts. No ads. No telemetry.
</p>

<p align="center">
  <a href="https://github.com/preetox/krypt/releases/tag/v0.3.1-dev">Download <code>v0.3.1-dev</code></a> ·
  <a href="STATUS.md">Status</a> ·
  <a href="docs/PRIVACY.md">Privacy</a> ·
  <a href="docs/ARCHITECTURE.md">Architecture</a> ·
  <a href="search/README.md">KRYPT Search</a>
</p>

---

## Download

Latest prerelease: **[KRYPT 0.3.1-dev](https://github.com/preetox/krypt/releases/tag/v0.3.1-dev)**

- **`app-arm64-v8a-debug.apk` (105.88 MB)** — most modern Android phones & tablets
- **`app-x86_64-debug.apk` (112.51 MB)** — emulators & x86_64 devices

Unsigned debug builds for testing. Both APKs include per-ABI splits and compressed native libraries (down from 381.4 MB fat debug APK). Keeping full Mozilla GeckoView puts the physical size floor around ~90–106 MB because `libxul.so` + `omni.ja` alone account for most of that.

## What's inside

**Android browser** (Kotlin + Jetpack Compose + GeckoView + Rust core `libkrypt_ffi.so`):
- Pure-black AMOLED UI with dark metallic holographic glass controls (`KryptMath` concentric pill geometry & optical ring hierarchy)
- Home screen with minute-boundary clock, privacy shield counter, custom shortcuts (capped cleanly for tablets), clipboard link shortcut, and recently visited list
- Full GeckoView `152` rendering, back/forward/reload/stop, desktop site mode, bookmarks, history, and normal/private tab switching
- Custom non-Material Settings (Appearance, Privacy, Browser, Security, Advanced, About), Privacy Dashboard (real blocked counters only), and Library (search, sort, date grouping)
- Strict Enhanced Tracking Protection, cross-site cookie isolation, HTTPS-only mode, and optional DoH (`TRR_MODE_FIRST`)
- Rust core via UniFFI `0.33.0` (`krypt-core`, `krypt-url`, `krypt-config`, `krypt-theme`, `krypt-diagnostics`, `krypt-filter`, `krypt-privacy`, `krypt-sessions`)

**KRYPT Search** (`search/` — separate Rust workspace):
- Independent SQLite crawl frontier, RFC 9309 `robots.txt` parser, SSRF-safe HTTP fetcher, and HTML content extractor
- Four separate Tantivy `0.27.0` indexes: **Web**, **Images**, **Videos**, and **News** (freshness-aware ranking)
- Axum `0.8.9` API (`/v1/search/web`, `/v1/search/images`, `/v1/search/videos`, `/v1/search/news`, `/v1/suggest`, `/v1/search/status`, `/health`, `/ready`)

## Current state

This is an active early build (`0.3.1-dev`). Honest summary:
- Real pages load on device via GeckoView; the Rust `libkrypt_ffi.so` library is compiled and bundled.
- The `rust/` core has **24/24** tests passing and `search/` has **40/40** tests passing (including an end-to-end fixture crawl → robots → extract → Tantivy → Axum test).
- `search/` runs as a standalone single-node server right now — it is not an internet-wide index yet, and isn't wired as the default mobile search endpoint until hosted.
- Custom EasyList downloads and WebExtension-level subresource blocking are still planned.

Full breakdown lives in [STATUS.md](STATUS.md) and [docs/AUDIT.md](docs/AUDIT.md).

## Building from source

**Android app** (JDK 17/21, Android SDK API 36, NDK `27.3.13750724`, Rust `1.100.1`, `cargo-ndk 4.1.2`):

```sh
./gradlew :app:assembleDebug
```

**Rust core tests:**

```sh
cd rust && cargo test --workspace
```

**KRYPT Search server & tests:**

```sh
cd search && cargo test --workspace
cargo run -p krypt-search-api -- serve
```

## Privacy

- No accounts, no ads, no analytics, no telemetry.
- Invalid TLS certificates are never bypassed automatically.
- `javascript:`, `file:`, `data:`, `content:`, and `vbscript:` schemes are rejected as direct omnibox/intent navigation targets.
- Private tabs are excluded from saved history, recently closed tabs, and normal blocked-request stats.
- Details and honest limitations: [docs/PRIVACY.md](docs/PRIVACY.md).

## License

Original KRYPT code is licensed under the **Apache License 2.0** ([LICENSE](LICENSE)).
Third-party components — including Mozilla GeckoView (`MPL-2.0`) — are credited in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
