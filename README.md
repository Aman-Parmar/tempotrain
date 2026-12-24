# TempoTrain — Strength & Interval Training

Watch-first strength + interval training for Android and Wear OS. No account,
no ads, no server: the app declares **no INTERNET permission** and everything
(Room database, settings, history) stays on your devices. Phone and watch sync
over the Wearable Data Layer only.

- Package: `com.singhsec.tempotrain` (phone + Wear OS, same listing)
- Phone: compile/target SDK 36, minSdk 26. Watch: target SDK 35, minSdk 30.
- Stack: Kotlin, Jetpack Compose + Material 3, Room, DataStore, WorkManager,
  Glance widget, Wear Compose, Tiles, complications, Health Services
  (optional heart rate), Play Billing 8.
- Pro: $5.99/mo, $34.99/yr (7-day trial), $69.99 lifetime. Free: interval
  timer core, 4 routines, logging, full history, CSV/JSON export+import
  (export is always free, history is never locked).
- General fitness tracking only. Not medical advice; estimates (1RM, overload
  suggestions) are labelled as estimates/suggestions.

## Build

CI (GitHub Actions) is the build machine: unit tests, lint, assembleDebug,
bundleRelease (phone + wear), merged-manifest INTERNET-absent check, and
Roborazzi screenshots uploaded as an artifact and committed under
`docs/screenshots/`. Locally: `./gradlew :app:assembleDebug :wear:assembleDebug`
with JDK 17 and Android SDK 36.

## Docs

- `docs/play/` — listing copy, privacy policy HTML, Data Safety, declarations,
  billing products.
- `docs/screenshots/` — Roborazzi renders (fictional seeded training data).

## Status

v1 feature-complete and CI-green: unit tests, lint, debug APKs, release AABs
(phone + wear), merged-manifest no-INTERNET check, Roborazzi screenshots
(8 phone + 5 watch, seeded fictional data, in `docs/screenshots/`).
Submission pack in `docs/play/` + upload-ready `website/` pages
(https://tempotrain.singhsec.com/tempotrain-privacy and /tempotrain-support).
Remaining steps are the owner's (Play account, signing, products, closed test,
real-device pass).

Deferred deliberately: Health Connect (permission surface), social/feed
features, nutrition, AI program generation, iOS. Watch heart-rate history
charts and rest-timer background notification are v1.1 candidates.

## Honest boundaries

CI proves: compilation, unit tests (interval engine, rest timer, 1RM/plate/
warm-up math, overload rules, PR detection, unit conversion), lint, AAB
packaging, no-INTERNET merged manifest, screenshot renders. Real hardware is
still needed to prove: watch heart-rate accuracy, haptic feel/timing, Data
Layer sync between a specific phone/watch pair, Tile/complication rendering
on a watch face, and Play Billing purchase flows in a Play track.

## License

Proprietary. All rights reserved. See [LICENSE](LICENSE). No commercial use without written permission.
