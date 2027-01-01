# Security Policy

## Reporting a vulnerability

If you find a security issue in KRYPT — for example URL scheme handling bypass,
private-mode data leaking to disk, TLS warning bypass, or unsafe external intent
handling — please open a private security advisory on GitHub rather than a public
issue, or describe the reproduction steps privately to the repository maintainer.

Do not include sensitive personal data, private credentials, or live exploit
payloads targeting real users in public reports.

## Security baseline

KRYPT is early-stage (`0.1.0-dev`). Current baseline rules enforced in code:

- No certificate validation bypasses. Invalid TLS errors surface an error page
  and are never auto-accepted.
- User omnibox input and external `ACTION_VIEW` intents are restricted to safe
  `http`/`https` schemes (and `about:blank` internally). `javascript:`, `file:`,
  `data:`, and `content:` schemes are rejected as direct navigation targets.
- Private tab history is excluded from DataStore history persistence and from the
  recently-closed tab list.
- `android:allowBackup="false"` is set in the manifest.
- `about:config` and remote debugging are disabled in non-debug builds.
- No application telemetry, no account system, and no custom JavaScript bridges.

## Known limitations

- KRYPT relies on Mozilla GeckoView's process sandboxing and TLS stack. Security
  fixes in the rendering engine depend on updating the GeckoView version in
  `gradle/libs.versions.toml`.
- Request filtering currently uses GeckoView's Enhanced Tracking Protection plus
  a small starter domain rule engine. Full EasyList/EasyPrivacy subscription
  management is not yet implemented.
- No independent third-party security audit has been performed.
