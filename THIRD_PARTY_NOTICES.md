# Third-Party Notices

KRYPT's original source code is licensed under Apache License 2.0 (see `LICENSE`).
The compiled Android application bundles or depends on the following third-party
components, each distributed under its own license:

## Mozilla GeckoView
- Artifact: `org.mozilla.geckoview:geckoview:152.0.20260713164047`
- Project: https://geckoview.dev
- Source: https://hg.mozilla.org/releases/mozilla-release
- License: Mozilla Public License, v. 2.0 (MPL-2.0) — https://www.mozilla.org/en-US/MPL/2.0/
- Note: GeckoView is linked as an unmodified binary AAR from Mozilla's Maven repository.
  MPL-2.0 obligations apply to GeckoView source files themselves and any modifications
  made directly to MPL-2.0 files.

## Kotlin Standard Library & Coroutines
- Artifacts: `org.jetbrains.kotlin:kotlin-stdlib`, `org.jetbrains.kotlinx:kotlinx-coroutines-*`
- License: Apache License 2.0

## AndroidX & Jetpack Compose
- Artifacts: `androidx.core:core-ktx`, `androidx.activity:activity-compose`,
  `androidx.lifecycle:*`, `androidx.datastore:datastore-preferences`,
  `androidx.compose.*`
- License: Apache License 2.0

## Transitive dependencies pulled by GeckoView
- `androidx.media3:*` — Apache License 2.0
- `org.yaml:snakeyaml` — Apache License 2.0
- `com.google.android.gms:play-services-fido` — Android Software Development Kit License (transitive runtime dependency declared by Mozilla's GeckoView POM; KRYPT does not directly invoke Google Play Services)

## Testing
- `junit:junit:4.13.2` — Eclipse Public License 1.0 (test scope only, not bundled in APK)

If a dependency is added, updated, or removed, update this file in the same commit.
