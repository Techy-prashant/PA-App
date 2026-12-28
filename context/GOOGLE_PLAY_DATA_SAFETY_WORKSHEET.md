# PA-App — Google Play Data Safety Worksheet (Evidence-Based Draft)

> **Status:** Draft preparation for Play Console review based on codebase audit (`2026-12-28`, `in.prashant.paapp`).  
> **Important:** Completing this worksheet does **NOT** certify Google Play approval or legal compliance. Developer contact details, published Privacy Policy URL, App Access / Exact-Alarm / Full-Screen-Intent / Foreground-Service declarations in Play Console remain **TODO — Awaiting Owner Input**.

---

## 1. Account & Data Deletion Policy Answers

| Play Console Question | Evidence-Based Answer | Notes / Owner Action |
|---|---|---|
| Does your app support account creation? | **No** | PA-App has no login, sign-up, backend server, or cloud account. Users do not need account deletion; PA-App provides **one-tap full local data deletion** in Settings → Privacy & Data. |
| Does your app collect or share data? | **Collects = No / Minimal Ephemeral (See §2 SDK Caveat); Shares = No** | PA-App itself never sends personal data off-device. However, MapLibre requests OSM vector tiles over HTTPS when Home live map displays, and Google Play Services `FusedLocationProviderClient` resolves location fixes on-device. Review Google Play Data Safety SDK disclosures cleanly before submission. |
| Is all data encrypted in transit? | **Yes (HTTPS / TLS)** | Only external endpoint (`https://tiles.openfreemap.org/planet` and `https://www.openstreetmap.org/copyright`) uses HTTPS. |

---

## 2. Category-by-Category Data Safety Mapping

Per Google Play Data Safety definitions: *"Collected"* means transmitted off the user's device by your app or integrated third-party SDKs (data stored purely on-device is generally **not** "collected" under Play policy, **except** network requests / SDK telemetry).

| Play Data Category | Stored Locally On-Device? | Transmitted Off-Device ("Collected")? | "Shared" with Third Parties? | Required or Optional? | Purpose & SDK Evidence |
|---|---|---|---|---|---|
| **Personal info (Name, optional Age)** | Yes (`pa_app_profile` DataStore) | **No** | **No** | Optional | App functionality (personalised greeting). Never transmitted. |
| **Health & fitness (Height, Weight, Steps, Estimated Calories)** | Yes (`pa_app_profile` & Room `activity_sessions`) | **No** | **No** | Optional | App functionality (optional calorie MET estimation & step/distance goal rings). Never transmitted. |
| **Location — Approximate Location** | In-memory during Home / session (`pa_app_preferences` holds optional Home base point) | **Yes — Ephemeral (Tile Requests / GMS)** when Home map / GPS active | **No** (not sold/shared for ads or cross-app tracking; sent only to OpenFreeMap tile CDN as viewport `z/x/y` tile requests, plus GMS device location service) | Optional (user-granted) | App functionality (local street map display & approximate activity tracking). |
| **Location — Precise Location** | Yes during user-started route sessions (`activity_route_points`) & optional Home reference (`pa_app_preferences`) | **Ephemeral viewport tile requests only** (raw GPS coordinates & route history stay strictly on-device!) | **No** | Optional (user-granted) | App functionality (2D street map centering, distance-based zoom, user-started route paths). |
| **Calendar / Schedule / User-Generated Tasks, Reminders, Alarms** | Yes (Room `pa_app.db`) | **No** | **No** | User-created core data | App functionality (local planner, WorkManager/AlarmManager alerts). |
| **Photos (Optional Profile Picture)** | Yes (`files/profile_photos/avatar_*.jpg` selected via Android Photo Picker) | **No** | **No** | Optional | Personalisation (local avatar display). |
| **Device or other IDs / Diagnostics / Crash logs** | **No** | **No** | **No** | N/A | Zero analytics, zero ad ID, zero crash SDKs integrated (`releaseRuntimeClasspath` verified). |
| **App interactions / In-app search / Web browsing** | **No** | **No** | **No** | N/A | None tracked. |

---

## 3. Sensitive Permission Declarations Required in Play Console

Before submitting a release bundle (`.aab`) to Google Play, the owner must complete these Play Console App Content declarations:

1. **Privacy Policy URL:** **TODO** — Host `PRIVACY_POLICY.md` as a static non-editable public HTML page and enter its HTTPS URL in Play Console.
2. **Exact Alarm Permission (`SCHEDULE_EXACT_ALARM`):** Explain time-specific Focus Alarms & optional exact reminders (or verify target SDK Play policy allowance for calendar/planner apps; note `USE_EXACT_ALARM` is deliberately NOT requested).
3. **Full-Screen Intent (`USE_FULL_SCREEN_INTENT`):** Declare Focus Alarm ringing screen utility or accept OS Android 14+ user-opt-in fallback (`NotificationManager.canUseFullScreenIntent()` already handled safely if revoked).
4. **Foreground Service Permissions (`FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_HEALTH`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`):** Prepare Play Console video walkthrough showing:
   - `mediaPlayback`: User sets Focus Alarm → alarm rings with sound + Snooze/Dismiss controls.
   - `location` / `health`: User explicitly presses Start Walk/Run → ongoing tracking notification + live distance/time → Pause/Finish stops service immediately.
5. **Health App Declaration (`Google Play Health Apps` category):** Review Play Console Health Content & Services declaration if declaring step counting & calorie estimates (note clear non-medical estimation disclaimers).

---

## 4. Open Items Blocking Play Console Submission

- `[ ]` **TODO:** Owner public support email & legal entity / developer name.
- `[ ]` **TODO:** Publicly hosted non-editable HTTPS URL for Privacy Policy & Terms of Use.
- `[ ]` **TODO:** Upload key / release signing keystore (never commit to Git).
- `[ ]` **TODO:** Play Console video demonstrations for `FOREGROUND_SERVICE_*`, `SCHEDULE_EXACT_ALARM`, and `USE_FULL_SCREEN_INTENT`.
- `[ ]` **TODO:** Physical-device verification of step sensor (`TYPE_STEP_COUNTER`), outdoor GNSS route tracking, and OEM battery/alarm behavior.
