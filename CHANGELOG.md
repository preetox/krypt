# Changelog

## 0.1.0-dev

- Swapped in the official KRYPT branding assets (`assets/branding/`), launcher icons (`mdpi`–`xxxhdpi` + adaptive round/square icons), and the silver emblem in the home header.
- Enabled per-ABI APK splits (`arm64-v8a`, `x86_64`) and compressed native library packaging (`useLegacyPackaging = true`), plus R8 minification & resource shrinking for release builds.
- Built the initial 12-module Android browser slice: Kotlin 2.3, Jetpack Compose AMOLED holographic glass UI, GeckoView `152.0.20260713164047` engine adapter, tab manager, DataStore persistence, real `PrivacyStatsTracker`, privacy dashboard, settings, bookmarks, and history.
- Unit tests passing for URL parsing, search encoding, domain filter rules, privacy stats isolation, and tab lifecycle.
