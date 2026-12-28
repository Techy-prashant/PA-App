# Terms of Use for PA-App

**Effective Date:** TODO — Set upon public release (`Drafted: 2026-12-28`)  
**Application Name:** PA-App (`in.prashant.paapp`)  
**Developer:** `[TODO: Insert Developer Name or Legal Entity]`  
**Contact:** `[TODO: Insert Verified Contact Email]`

> **Notice:** These Terms of Use are a draft prepared prior to distribution and remain **subject to owner legal review and completion of developer contact details**.

---

## 1. Nature of PA-App

PA-App is a local-first personal time management and activity companion for Android. It helps you organise tasks, weekly routines, gentle reminders, focus alarms, and self-started walking, running, or movement sessions.

## 2. Platform & Reliability Disclaimers

1. **Alarms & Notifications:** Android enforces battery optimization, Doze restrictions, OEM background limits, and Android 12–16+ permission controls (`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`). PA-App schedules alerts honestly using Android `AlarmManager` and `WorkManager`, and surfaces fallback status when OS permissions are restricted. **Do not rely solely on PA-App for safety-critical, medical, or emergency scheduling.**
2. **Activity, Step & Calorie Estimates:** GPS distance depends on device hardware, environmental signal quality, and user-granted location precision. Step counts depend on device hardware sensor availability. Calorie numbers are approximate estimates only when session duration and optional body weight are provided. PA-App provides **no medical, clinical, or fitness diagnosis advice**.
3. **Local Data Responsibility:** Because PA-App stores your data strictly on your device and excludes private databases from automatic cloud backups, uninstalling PA-App or clearing device storage permanently removes unexported local data. Use the built-in **Export JSON** feature before switching devices or wiping storage.

## 3. Third-Party Map Attribution

Street map geometry is rendered using **MapLibre Native** (BSD-2) and vector tile data from OpenFreeMap / OpenMapTiles and **© OpenStreetMap contributors** (`https://www.openstreetmap.org/copyright`). Map data is governed by the Open Database License (ODbL) and respective tile provider terms.

## 4. Prohibited Use

You agree not to use automated scraping against embedded third-party tile endpoints via modified builds or attempt to misuse attribution notices.

## 5. Limitation of Warranty

To the fullest extent permitted by applicable law, PA-App is provided "as is" and "as available" without warranties of uninterrupted alarm timing, unbroken GPS availability, or fitness for a particular medical or safety-critical purpose.

## 6. Updates & Contact

Developer contact for support or legal notices: **`[TODO: Insert Developer Name / Contact Email]`**.
