# KRYPT

An independent Android web browser built with Kotlin, Jetpack Compose, and Mozilla GeckoView.

No account, no ads, no application telemetry.

## Current status

Early development (`0.1.0-dev`) on the `krypt-development` branch.
The initial vertical slice is wired up: launch home screen, enter a URL or search query, load a real site in GeckoView, navigate back/forward/reload/stop, open and switch normal or private tabs, view real content-blocking counts, manage bookmarks/history, and adjust privacy settings.

See [STATUS.md](STATUS.md) for what is implemented, tested, and still pending.

## Technical choices

- **Language & UI:** Kotlin 2.3, Jetpack Compose (AMOLED dark holographic glass design system)
- **Rendering engine:** Mozilla GeckoView (`152.0.20260713164047`) behind an engine abstraction (`:browser:engine-api`)
- **State & concurrency:** Kotlin Coroutines and `StateFlow`
- **Persistence:** AndroidX DataStore (`:core:storage`) for preferences, shortcuts, bookmarks, and non-private history
- **Architecture:** Modular Gradle project (`app`, `core/*`, `browser/*`, `privacy/*`, `features/*`)

## Requirements

- JDK 17 or 21
- Android SDK with platform API 36 (`compileSdk = 36`, `targetSdk = 35`, `minSdk = 26`)
- Internet access on first build to fetch dependencies from Google Maven, Maven Central, and `https://maven.mozilla.org/maven2/`

## Build & test

Build a debug APK:

```sh
./gradlew :app:assembleDebug
```

Run unit tests:

```sh
./gradlew testDebugUnitTest test
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
Release signing keys are never committed; configure signing locally when building a release APK.

## Privacy

- Enhanced Tracking Protection (Strict), cross-site cookie isolation, and HTTPS-only mode are enabled by default through GeckoView.
- Blocked-request counters come from GeckoView's `ContentBlocking.Delegate.onContentBlocked` callbacks. Private-tab counts are kept in memory only and excluded from normal totals.
- Private tabs are excluded from saved history and the recently-closed list.
- See [docs/PRIVACY.md](docs/PRIVACY.md) for current limitations (notably full EasyList subscription updates and GeckoView DoH wiring are not implemented yet).

## Documentation

- [STATUS.md](STATUS.md) — milestone status, build/test results, known issues
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — module layout and engine boundary
- [docs/PRIVACY.md](docs/PRIVACY.md) — privacy model and honest limitations
- [docs/ROADMAP.md](docs/ROADMAP.md) — upcoming phases
- [CONTRIBUTING.md](CONTRIBUTING.md) — setup and branch rules
- [SECURITY.md](SECURITY.md) — vulnerability reporting and baseline controls

## License

Original KRYPT code is licensed under Apache License 2.0 ([LICENSE](LICENSE)).
Third-party components, including Mozilla GeckoView (MPL-2.0), are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
