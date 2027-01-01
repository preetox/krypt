# Changelog

Notable changes on `krypt-development`.

## Unreleased (`0.1.0-dev`)

### Added
- Multi-module Android project scaffold (`app`, `core:common`, `core:design-system`, `core:storage`, `browser:engine-api`, `browser:engine-gecko`, `browser:tabs`, `privacy:request-filter`, `features:home`, `features:browser`, `features:tab-manager`, `features:settings`).
- Engine-agnostic browser interfaces in `:browser:engine-api` and GeckoView `152.0.20260713164047` implementation in `:browser:engine-gecko`.
- AMOLED dark holographic design system (`KryptHoloRing`, `KryptHoloButton`, `KryptGlassSurface`, `KryptNavigationButton`, `KryptToolbarButton`, `KryptActionButton`, `KryptSearchField`, custom vector icons).
- Minimal home screen with minute-boundary clock, privacy shield status, customizable shortcuts, recently visited links, and holographic bottom pill dock.
- Core browsing screen with loading progress, error view distinguishing network/TLS/engine errors, inline address/search bar, back/forward/reload/stop/home/bookmark/tab-count/menu controls.
- Tab manager with normal/private separation, tab search, recently closed restore, and memory-aware suspension selection.
- Real `PrivacyStatsTracker` fed by GeckoView `ContentBlocking.Delegate.onContentBlocked` events, plus `DomainFilterEngine` rule parser and unit tests.
- DataStore-backed preferences, bookmarks, shortcuts, and non-private history.
- Unit tests for URL parsing, search engine encoding, domain filter rules, privacy stats isolation, and tab lifecycle.
