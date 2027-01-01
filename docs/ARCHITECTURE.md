# Architecture

KRYPT is split into small Gradle modules so rendering-engine code, privacy rules,
tab state, and Compose UI stay separate and testable.

## Module layout

```text
app/                       Application shell, MainActivity, DI container, browser controller
core/
  common/                  Pure Kotlin URL parsing, search engine templates, shared models
  design-system/           AMOLED tokens, typography, vector icons, holographic glass components
  storage/                 DataStore preferences, shortcuts, bookmarks, non-private history
browser/
  engine-api/              Pure Kotlin interfaces (BrowserEngine, BrowserSession, observers)
  engine-gecko/            Mozilla GeckoView 152 adapter and GeckoSessionSurface Composable
  tabs/                    Engine-independent TabManager, groups, recently closed, suspension
privacy/
  request-filter/          PrivacySettings, real PrivacyStatsTracker, DomainFilterEngine
features/
  home/                    Minimal home screen with minute-boundary clock and shortcut grid
  browser/                 Web viewport, loading bar, error view, holographic glass toolbar
  tab-manager/             Normal/private tab grid, search, reopen closed
  settings/                Privacy dashboard, browser settings, bookmarks & history library
```

## Rendering engine boundary

Nothing outside `:browser:engine-gecko` imports `org.mozilla.geckoview.*`.
`:browser:tabs`, `:features:browser`, and `:features:tab-manager` talk strictly to
`:browser:engine-api` interfaces:

- `BrowserEngineFactory` / `BrowserEngine`
- `BrowserSession` / `BrowserNavigation`
- `BrowserSessionObserver`
- `BrowserPermissionHandler` / `BrowserDownloadHandler`

Swapping GeckoView for another backend in the future only requires a new adapter
module implementing these interfaces and wiring it in `KryptAppContainer`.

## Runtime & session lifecycle

- One shared `GeckoRuntime` is created lazily when the first browser session is
  actually requested, so launching straight to the home screen does not block on
  starting Gecko immediately.
- Each tab maps to a `BrowserSession` on demand. Switching tabs calls
  `GeckoView.releaseSession()` before attaching the newly selected session.
- `TabManager.tabsToSuspend(maxActiveBackgroundTabs)` identifies least-recently-used
  background tabs for `session.setActive(false)` and memory-pressure callbacks.
- Private sessions pass `usePrivateMode(true)` to GeckoView and are excluded from
  both DataStore history persistence and the recently-closed tab list.

## Persistence

Preferences, homepage shortcuts, bookmarks, and history currently live in
DataStore (`:core:storage`) using `org.json` serialization to keep the early
build small and free of annotation-processing overhead. History and downloads
are planned to migrate to Room SQLite in M4 once larger query and migration
needs justify it.
