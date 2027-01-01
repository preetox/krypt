<p align="center">
  <img src="assets/branding/logo-sheet.png" alt="KRYPT logo" width="680" />
</p>

# KRYPT

A small, privacy-first Android browser I'm building with Kotlin, Jetpack Compose, and Mozilla GeckoView.

No accounts. No ads. No telemetry. Just a fast, dark browser that gets out of your way.

## Where it's at

Early development (`0.1.0-dev`) on `krypt-development`.

What works right now:
- Home screen with a clock (updates once a minute), privacy shield counter, custom shortcuts, recent sites, and a clipboard link shortcut
- Omnibox that handles both direct URLs and search (DuckDuckGo by default; Brave, Startpage, Mojeek, Kagi, and Google are built in)
- Real page rendering via GeckoView 152, back/forward/reload/stop, loading bar, desktop mode toggle, bookmarks, and history
- Normal and private tabs with search, recently closed restore (normal tabs only), and LRU background suspension
- Strict tracking protection, cross-site cookie isolation, HTTPS-only mode, and optional DoH (`TRR_MODE_FIRST`) through GeckoView
- Privacy dashboard showing actual blocked events reported by GeckoView — no fake counters, and private tab counts never mix into normal totals

What's still missing:
- Full EasyList/EasyPrivacy filter list downloads (right now there's a starter rule parser + GeckoView's built-in ETP)
- Room database migration, full download manager, PDF viewer, reader mode
- Real-device testing, Perfetto traces, and R8 release verification

Full breakdown in [STATUS.md](STATUS.md).

## About APK size

KRYPT ships with Mozilla's full GeckoView engine (`libxul.so` + `omni.ja` + codecs + NSS) so websites render cleanly with real privacy controls and without leaning on Google's system WebView.

Because of GeckoView itself:
- A single fat debug APK with both `arm64-v8a` and `x86_64` uncompressed is **~381 MB**.
- With **per-ABI splits** (`arm64-v8a` / `x86_64`) and **compressed native libs** (`useLegacyPackaging = true`), each phone only gets one ABI and compressed `.so` binaries. (Exact measured sizes are recorded in [STATUS.md](STATUS.md) after every build.)
- Keeping GeckoView strictly under 50 MB without stripping engine features isn't physically possible — `libxul.so` alone is ~145 MB raw on arm64-v8a. The long-term escape hatch is `:browser:engine-api`, which keeps UI and tab logic engine-agnostic if we ever offer a lighter backend flavor later.

## Building it yourself

You'll need JDK 17 (or 21), the Android SDK with API 36 installed, and internet on the first build to grab GeckoView from `maven.mozilla.org`.

```sh
git checkout krypt-development
./gradlew :app:assembleDebug
```

APKs end up in `app/build/outputs/apk/debug/` (split by ABI: `arm64-v8a` for most phones, `x86_64` for emulators).

To run unit tests:

```sh
./gradlew :core:common:test :privacy:request-filter:test :browser:tabs:test
```

## Privacy notes

- Default protections come from GeckoView's Enhanced Tracking Protection (Strict), cross-site cookie isolation, and HTTPS-only mode.
- Invalid TLS certificates are never bypassed automatically.
- `javascript:`, `file:`, `data:`, and `content:` schemes are rejected as direct navigation input.
- Private tabs don't save history or appear in recently closed tabs, though private mode still can't hide traffic from websites, your Wi-Fi, or your ISP.
- More detail in [docs/PRIVACY.md](docs/PRIVACY.md).

## Layout & docs

- [STATUS.md](STATUS.md) — honest checklist of what's built, tested, and left to do
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — module layout and how GeckoView stays isolated
- [docs/PRIVACY.md](docs/PRIVACY.md) — what's enforced today and what's still limited
- [docs/ROADMAP.md](docs/ROADMAP.md) — planned milestones
- [CONTRIBUTING.md](CONTRIBUTING.md) — local setup and branch rules
- [SECURITY.md](SECURITY.md) — reporting issues and baseline rules

## License

Original KRYPT code is Apache-2.0 ([LICENSE](LICENSE)).
Mozilla GeckoView is MPL-2.0 — full attribution in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
