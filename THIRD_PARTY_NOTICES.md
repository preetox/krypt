# Third-Party Notices

KRYPT's original source code is licensed under the Apache License 2.0 (`LICENSE`).
Third-party libraries bundled or depended on by KRYPT keep their own licenses:

## Android app
- **Mozilla GeckoView** (`org.mozilla.geckoview:geckoview:152.0.20260713164047`) — MPL-2.0 (`https://www.mozilla.org/en-US/MPL/2.0/`). Linked unmodified from Mozilla's Maven repository.
- **AndroidX & Jetpack Compose** (`core-ktx`, `activity-compose`, `lifecycle`, `datastore-preferences`, `compose-bom:2025.09.00`) — Apache-2.0.
- **Kotlin stdlib & coroutines** — Apache-2.0.
- **JNA** (`net.java.dev.jna:jna:5.16.0`) — Apache-2.0 / LGPL-2.1 (dual-licensed; used under Apache-2.0 for UniFFI Kotlin bindings).
- **GeckoView transitive runtime deps:** `androidx.media3:*` (Apache-2.0), `org.yaml:snakeyaml` (Apache-2.0), `com.google.android.gms:play-services-fido` (Android SDK License; KRYPT does not invoke Play Services directly).
- **Testing:** `junit:junit:4.13.2` — EPL-1.0 (test scope only).

## Rust browser core (`rust/`)
- `uniffi` (`0.33.0`) — MPL-2.0
- `serde` (`1.0.230`), `serde_json` (`1.0.158`), `thiserror` (`2.0.30`), `url` (`2.5.9`) — MIT OR Apache-2.0

## KRYPT Search (`search/`)
- `tantivy` (`0.27.0`), `axum` (`0.8.9`), `tokio` (`1.55.1`), `reqwest` (`0.13.6`), `rusqlite` (`0.44.0`), `sha2` (`0.11.3`), `tracing` (`0.1.45`), `tracing-subscriber` (`0.3.24`) — MIT / Apache-2.0
- `scraper` (`0.29.0`) — ISC

Update this file whenever dependencies change.
