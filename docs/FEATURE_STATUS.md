# Feature Status

Honest completion labels: `Planned` | `In progress` | `Implemented` | `Tested` | `Verified`

| Area | Feature | Status | Notes |
| --- | --- | --- | --- |
| Browser | Home screen, clock, shortcuts, clipboard chip | Implemented | Device testing pending |
| Browser | Omnibox URL vs search classification | Tested | Kotlin & Rust (`krypt-url`) unit tested; runtime calls Rust via UniFFI |
| Browser | GeckoView rendering & tab switching | Implemented | `0.2.1-dev` TextureView/lifecycle/DoH fix built; device verification pending |
| Browser | Private tabs isolation | Implemented | Excluded from history, recently closed, and normal stats |
| Browser | Tab groups & LRU suspension | Tested | Logic tested in `:browser:tabs` and `krypt-sessions`; UI groups not exposed yet |
| Browser | Bookmarks & History (Library) | Implemented | Search, bookmark sort, Today/Yesterday/Earlier grouping |
| Browser | Download manager | In progress | Basic handoff to Android `DownloadManager` only |
| Browser | Reader mode / Find on page / PDF viewer | Planned | Not started |
| UI | Custom AMOLED holographic controls | Implemented | `KryptHoloComponents` + `KryptControls` (0 default Material controls in Settings) |
| Theme | Global Rust theme engine (`krypt-theme`) | Tested | 8 built-in themes, WCAG contrast validation, JSON import/export |
| Theme | Theme Studio UI | Planned | Not started |
| Privacy | GeckoView ETP, cookie isolation, HTTPS-only, DoH | Implemented | Wired in `:browser:engine-gecko` |
| Privacy | Real blocked-request counters | Implemented | Fed only by GeckoView `onContentBlocked` |
| Privacy | Custom EasyList subscription & WebExtension filter | Planned | Requires bundled WebExtension for subresource blocking |
| Rust | `rust/` workspace (`krypt-core`, `url`, `config`, `theme`, `filter`, `privacy`, `sessions`, `ffi`) | Tested | All unit tests pass; `libkrypt_ffi.so` bundled in APK (`769 KB` arm64) |
| Rust | Slint Android UI prototype | Planned | Evaluation gate documented in `docs/RUST_MIGRATION.md` |
| Rust | Servo Android rendering prototype | Planned | Evaluation gate documented in `docs/RUST_MIGRATION.md` |
| Search | `search/` web vertical slice (frontier, robots, SSRF fetcher, extractor, Tantivy, Axum) | Tested | 34/34 tests pass including E2E fixture crawl-to-search |
| Search | Images, Videos, News indexes | Planned | Not started |
| Search | Browser default provider switch to KRYPT Search | Planned | Waiting for hosted endpoint |
| Ops | Diagnostics screen & admin interface | Planned | Not started |
