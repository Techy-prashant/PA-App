# Privacy Policy for PA-App

**Effective Date:** TODO — Set upon public release (`Drafted: 2026-12-28`)  
**Application Name:** PA-App (`in.prashant.paapp`)  
**Developer / Contact:** `[TODO: Insert Developer Name or Legal Entity]`  
**Support Email:** `[TODO: Insert Verified Contact Email]`  
**Public Policy URL:** `[TODO: Host public non-editable HTTPS page before distribution]`

> **Notice:** Because developer legal identity, support email, and public hosting URL have not yet been supplied, this Privacy Policy is a draft prepared from an audit of the PA-App codebase and is **not yet publication-ready**.

---

## 1. Plain-Language Summary

PA-App is designed to run **locally on your device without requiring an account, login, cloud sync, advertising SDK, or analytics tracker**. Your tasks, timetable, reminders, alarms, profile details, and recorded activity routes are stored in private storage on your phone or tablet.

However, when you grant Location access for the Home street map, PA-App requests vector street map tiles over HTTPS from an external map tile service (**OpenFreeMap / OpenStreetMap**) so real streets can be displayed around you. This policy explains every data category accurately without hiding details.

---

## 2. Information PA-App Processes and Stores Locally

All information below is stored on your device unless specifically noted in Section 3:

1. **Profile & Personalisation Preferences** (Optional)
   - Preferred name, chosen companion illustration or picked profile photo, optional age, height (cm), weight (kg), preferred daily step or kilometre goal, wake/sleep/work rhythm, active weekdays, break interval, theme mode, notification tones, and local data retention setting.
   - **Purpose:** Personalising greetings, calculating conservative optional calorie estimates (which require weight), and keeping your preferences across restarts.
   - **Storage:** Stored locally in Android DataStore (`pa_app_profile`, `pa_app_preferences`) and private app storage (`files/profile_photos/`).

2. **Tasks, Timetable, Reminders & Focus Alarms**
   - Titles, optional notes, dates, times, weekly recurring weekday rules, occurrence completion/skip/reschedule states, reminder timing preferences, and alarm schedules.
   - **Purpose:** Displaying your schedule and triggering local notifications and focus alarms via Android WorkManager and AlarmManager.
   - **Storage:** Stored locally in an app-private SQLite Room database (`pa_app.db`). Never uploaded to a developer server.

3. **Activity Sessions, Routes & Steps** (User-Initiated Only)
   - Session type (Walk, Run, Travel & move), start/finish timestamps, duration, distance, filtered GPS route coordinates recorded **only** while an active session is running with GPS enabled, optional hardware step counter deltas (`Sensor.TYPE_STEP_COUNTER`), and estimated calories when body weight is set.
   - **Purpose:** Recording and reviewing your daily, weekly, and monthly sessions. PA-App never tracks continuous background routes outside an active, user-started session.
   - **Storage:** Stored locally in `pa_app.db`.

---

## 3. Location Usage & External Map Tile Services

PA-App uses location strictly in two ways — both **optional** and **foreground / session-controlled**:

1. **Home Live Street Map**
   - Requests location permission (`ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`) only when you choose to enable it.
   - Reads your current location only while Home is visible on screen (`ON_RESUME` to `ON_STOP`) so the map stays centred on your area and adjusts zoom based on distance from a saved local Home reference point (`home_ref_lat`, `home_ref_lon` stored locally in DataStore).
   - **What Map Providers Receive:** To draw real street geometry, PA-App uses **MapLibre Native Android** to fetch vector tiles from `https://tiles.openfreemap.org/planet` (OpenFreeMap / OpenMapTiles data derived from © OpenStreetMap contributors). Each tile request sends standard HTTP headers, your device IP address, and map tile coordinates (`z/x/y`) covering the visible area on screen. PA-App does **not** attach your name, profile, tasks, or device advertising identifiers to tile requests.
   - If you deny location permission or turn off device location services, Home stops requesting GPS fixes and renders an offline horizon instead without requesting map tiles around your position.

2. **User-Started Activity Route Recording**
   - Only when you tap **Start** in Activity with Route GPS turned on does `ActivityTrackingService` collect location fixes until you press **Pause** or **Finish**.
   - **No Background Location Permission:** PA-App never requests `ACCESS_BACKGROUND_LOCATION`.

3. **Google Play Services Location**
   - Location fixes are resolved using Android's `FusedLocationProviderClient` (`com.google.android.gms:play-services-location`). Subject to your Android OS location settings, Google Play Services may process nearby Wi-Fi/cell/GNSS signals according to your device's Google Location Services settings.

PA-App includes **no advertising SDKs, no crash/analytics trackers, and no developer-operated servers**.

---

## 4. Permissions PA-App May Request

All runtime permissions are optional:
- **Location (Approximate or Precise):** Home map centring and optional Activity GPS route recording.
- **Physical Activity (`ACTIVITY_RECOGNITION`):** Reading your device's hardware step counter during sessions and daily summaries.
- **Notifications (`POST_NOTIFICATIONS`):** Delivering gentle reminders, focus alarms, and the active workout status notification.
- **Alarms & Reminders (`SCHEDULE_EXACT_ALARM`) / Full-Screen Intent:** Exact-minute focus alarm delivery where granted in OS settings (falls back gracefully to approximate delivery if denied).

---

## 5. Device Backups, Retention & Deletion Rights

- **No Cloud Backups of Personal Database & Trails:** PA-App explicitly excludes its SQLite database, DataStore preferences, and local profile photos from Android cloud backup (`android:allowBackup="false"`, `data_extraction_rules.xml`, and `backup_rules.xml`) so sensitive movement history and tasks do not silently sync to external cloud backups.
- **Retention:** Your data stays on your device until you delete it. Choosing a retention period (`Weekly only` to `5 years`) lets you review and explicitly confirm cleanup of older completed history inside Settings → Access & Data (PA-App never deletes records silently).
- **Deletion & Export Controls:** Inside **Settings → Access & Data**, you can:
  - Delete individual tasks, reminders, alarms, or activity sessions (cascade-deleting linked route coordinates).
  - Export a portable JSON backup of your tasks, schedules, reminders, alarms, activity history, and profile preferences to a location you choose.
  - Delete only activity history, delete only planner items, or **Delete all local app data** to reset PA-App cleanly to first-launch onboarding.
- **External Provider Retention Note:** Deleting local PA-App data removes everything stored on your device. Standard server access/CDN logs or cached map tiles handled by third-party tile providers (`openfreemap.org`) or Google Play Services during prior use are governed by their respective policies.

---

## 6. Children's Privacy & Health Disclaimer

PA-App is a general personal productivity utility and is not directed to children under 13 (or applicable minimum age in your jurisdiction). Step counts and calorie calculations are informational estimates based on hardware sensors and basic formulas, **not** medical advice or diagnosis.

---

## 7. Contact

For privacy questions or corrections once published, contact: **`[TODO: Insert Support Email]`**.
