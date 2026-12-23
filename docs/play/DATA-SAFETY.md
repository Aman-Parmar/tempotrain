# Data Safety answers — TempoTrain

Play Console > App content > Data safety. TempoTrain has **no INTERNET
permission**, no account, no analytics/ads SDKs, and no server. Nothing is
transmitted to the developer or any third party. Phone ↔ watch sync uses the
Wearable Data Layer between the user's own paired devices only.

## Does your app collect or share any of the required user data types?
**No — no data collected, no data shared.**

Justification: per Google's Data safety guidance, user data that is accessed
and processed only on the user's device and is not transmitted off the device
to the developer or a third party is not "collected". That is TempoTrain's
case for every data type below: workout data is created by the user and stored
only in the app's private on-device storage (syncing only between the user's
own paired phone and watch), and heart rate is read live on the watch,
displayed during the workout, and never stored, synced, or uploaded. The app
declares no INTERNET permission, so it cannot transmit data off-device. The
privacy policy states the same.

## Data types

| Type | Collected | Shared | On-device use |
|---|---|---|---|
| Health and fitness > Fitness info (workouts, sets, reps, weights, intervals) | No | No | App functionality: user-created training log stored locally in Room until the user deletes it |
| Health and fitness > Health info (heart rate, Wear OS only) | No | No | Optional, off by default, runtime permission; live bpm display on-watch during workouts only, processed ephemerally, never stored or synced |
| App activity / diagnostics / identifiers / location / personal info / financial info | No | No | Not accessed |

## Security practices (supporting notes)
- Data is encrypted in transit: **Not applicable** — no data is collected or
  transmitted by the app. (Wearable Data Layer traffic between the user's own
  paired devices is handled and encrypted by Google Play services / Bluetooth.)
- Users can request data deletion: **Yes** — in-app "Delete all history",
  per-session delete, uninstall removes app data; export before deleting is
  always free. No account exists, so no server-side deletion is needed.
- Data is processed ephemerally: heart rate yes (live display only, never
  stored); workout data is stored locally on-device until the user deletes it,
  and is not collected as defined above.
- Independent security review: No.

## Permissions justification (also for App content declarations)
- `POST_NOTIFICATIONS` (phone + watch): daily training reminder, only if the
  user enables reminders; runtime-requested at that moment.
- `VIBRATE`: rest/interval haptic cues.
- `WAKE_LOCK` (watch): keep the workout screen/timer responsive during a session.
- `BODY_SENSORS` (watch, target SDK 35): optional live heart rate during
  workouts via Health Services. Off by default, runtime-requested only when the
  user turns heart rate on in watch Settings, displayed live on-watch only;
  never stored, synced, or uploaded (ephemeral processing for this type). When the Wear target
  moves to API 36+, migrate to `android.permission.health.READ_HEART_RATE`
- No `INTERNET`, no location, no contacts, no Health Connect permissions in v1.

## Health declaration (cross-reference)
Health apps declaration stays **Activity and fitness** only — see
docs/play/DECLARATIONS.md. The Data Safety "No" above does not change that:
the app is a general fitness tracker with no medical claims, diagnosis,
treatment, or personalized health advice.
