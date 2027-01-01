# Contributing

Thanks for taking a look at KRYPT.

All active work happens on the `krypt-development` branch. Please do not open
pull requests against `main` unless explicitly asked to prepare a release.

## Local setup

Requirements:
- JDK 17 or 21
- Android SDK with API 36 platform installed
- Build tools 35.0.0+

Build a debug APK:

```sh
./gradlew :app:assembleDebug
```

Run unit tests:

```sh
./gradlew testDebugUnitTest test
```

## Guidelines

- Keep changes scoped. One logical change per pull request is easier to review
  and revert if something breaks.
- Keep GeckoView-specific APIs inside `:browser:engine-gecko`. UI modules and
  tab management should only depend on `:browser:engine-api`.
- Do not add analytics, crash-reporting SDKs, ads, or undocumented network calls.
- Do not add fabricated counters or placeholder data to user-facing screens. If
  a feature isn't wired up yet, say so in `STATUS.md`.
- Write unit tests for pure logic (URL parsing, filter matching, tab lifecycle).
- Never commit signing keys, keystores, `local.properties`, or credentials.

## Commit messages

Keep them short and factual, e.g.:
- `fix(tabs): avoid restoring private tabs after close`
- `feat(privacy): map GeckoView tracking events to dashboard stats`
- `docs: note GeckoView DoH configuration status`
