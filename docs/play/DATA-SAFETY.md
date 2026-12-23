# Data Safety answers — TempoTrain

Play Console > App content > Data safety. TempoTrain has **no INTERNET
permission**, no account, no analytics/ads SDKs, and no server. Nothing is
transmitted off the user's devices by the app. Phone ↔ watch sync uses the
Wearable Data Layer between the user's own paired devices.

## Does your app collect or share any of the required user data types?
**Yes** (conservative declaration because workout data is recorded
on-device at the user's direction and heart rate is read live on-watch; if Play's current guidance treats purely
on-device, never-transmitted data as "not collected", answering No with the
same details in the privacy policy is also defensible — pick one and keep the
privacy policy consistent).

## Data types

| Type | Collected | Shared | Purpose | Optional? |
|---|---|---|---|---|
| Health and fitness > Fitness info (workouts, sets, reps, weights, intervals) | Yes, on-device only | No | App functionality | Required for core logging; user creates it |
| Health and fitness > Health info (heart rate, Wear OS only) | Yes, on-device only | No | App functionality (live bpm display during workouts) | **Optional, off by default**, runtime permission, only while user enables it |
| App activity / diagnostics / identifiers / location / personal info / financial info | No | No | — | — |

## Security practices
- Data is encrypted in transit: **Not applicable / No** — data is not transmitted
  by the app. (Wearable Data Layer traffic between paired devices is handled
  and encrypted by Google Play services / Bluetooth.)
- Users can request data deletion: **Yes** — in-app "Delete all history",
  per-session delete, uninstall removes app data; export before deleting is
  always free. No account exists, so no server-side deletion is needed.
- Data is processed ephemerally: No (stored locally in Room until user deletes).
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
