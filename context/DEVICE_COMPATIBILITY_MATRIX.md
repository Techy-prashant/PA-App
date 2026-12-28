# DEVICE COMPATIBILITY MATRIX — PA-App

> Evidence-based compatibility ledger for Phase 07. Only configurations directly built, tested in Compose/JVM tests, or verified on emulator/hardware are marked verified. Physical hardware variants without local devices are explicitly marked unverified.

---

## 1. Adaptive Breakpoint Architecture

Defined in `core/design/AdaptiveLayout.kt` (`PAAppWidthClass`, `PAAppAdaptiveSpec`, `computeAdaptiveSpec`, `AdaptiveLayoutContainer`) and `core/navigation/SignatureBottomBar.kt`:

| Width Class | Breakpoint | Content Max Width | Bottom Dock Max Width | Layout Behaviour |
|---|---|---|---|---|
| **Compact** | `< 600 dp` | Unbounded (screen margins `20 dp`) | Unbounded | Single-column editorial feed, full-width floating pill dock + `+` FAB |
| **Medium** | `600 dp – 839 dp` | `760 dp` centered | `460 dp` centered | Centered single pane `< 700 dp`; two-pane split `>= 700 dp` (e.g., phone landscape / unfolded small tablet) |
| **Expanded** | `>= 840 dp` | `1120 dp` centered | `460 dp` centered | Two-pane side-by-side layouts across Home, Planner, and Activity; Onboarding constrained to `640 dp` centered reading width |
| **Short Landscape** | `maxHeight < 480 dp && maxWidth >= 560 dp` | `760 dp` / `1120 dp` | `460 dp` centered | Reduced vertical map header height (`192 dp`) and scrollable side-by-side panes so controls never get trapped behind the floating dock |

---

## 2. Verified Configurations

| Surface / Form Factor | Configuration Tested | Verification Method | Result | Notes |
|---|---|---|---|---|
| **Compact Phone (Portrait)** | `Medium_Phone_API_37.0` (`1080×2400`, `420 dpi`, Android API 37) | Manual emulator walkthrough (`p7_compact_home.png`, `p7_final_home.png`) + `connectedDebugAndroidTest` (`26/26` pass) | **Verified complete** | Onboarding, Home live map, Planner, Activity, Privacy Centre, and dialogs render cleanly |
| **Compact Phone (Landscape)** | `Medium_Phone_API_37.0` (`user_rotation = 1`, `isShortLandscape = true`) | Manual emulator walkthrough (`p7_landscape_home.png`, `p7_landscape_planner.png`) | **Verified complete** | Fixed `widthIn` modifier order so the floating dock caps cleanly at `460 dp`; Home switches to two-pane split |
| **Expanded Tablet / Unfolded Foldable** | `wm size 2208x1768`, `wm density 420` (`~841×673 dp` Expanded class) | Manual emulator walkthrough (`p7_tablet_home.png`, `p7_tablet_planner.png`, `p7_tablet_activity.png`) | **Verified complete** | Two-pane Activity, Planner, and Home layouts render side by side with centered `460 dp` dock and zero clipping |
| **Compose Simulated Tablet + Large Font** | `1000×700 dp`, `fontScale = 1.5f` | `PrivacyAndAdaptiveUiTest.expandedTablet_andLargeFontScale_renderBothPanesWithoutOverflow` | **Verified complete** | Verified both panes and bottom tabs render simultaneously with enlarged font scale |
| **Enlarged System Font Scaling** | `Medium_Phone_API_37.0` with `font_scale = 1.5` | Manual emulator walkthrough (`p7_large_font_home.png`) | **Verified complete** | Attribution pill, metric rings, task rows, and navigation pills wrap cleanly without truncation |
| **Light & Dark Theme Parity** | `ThemeMode.LIGHT`, `ThemeMode.DARK`, and system dark toggle | Manual emulator walkthrough (`p7_dark_home.png`, `p7_leave_home.png`) | **Verified complete** | Dedicated warm-cream Light palette and deep charcoal/teal Dark map style and cards |
| **Reduced Motion / Animator Scale** | `rememberPrefersReducedMotion()` | Verified via code audit + responsive Compose tests | **Verified in code** | Animations degrade cleanly via `snap()` / reduced transitions |
| **Adaptive Spec Boundaries** | Compact, Medium, Landscape, Expanded, Foldable widths | `AdaptiveLayoutTest` (JVM unit test suite) | **Verified complete** | Asserts `widthClass`, `isTwoPane`, `isShortLandscape`, and `dockMaxWidth` bounds |
| **Launcher Icon & Splash Screen** | Pixel Launcher (`mipmap-anydpi` + monochrome + `mdpi`–`xxxhdpi` PNGs; `core-splashscreen:1.2.0` `Theme.PAApp.Starting`) | Visual inspection on `Medium_Phone_API_37.0` (`ic_launcher_round.png`, `final_home.png`) | **Verified complete** | Adaptive round & legacy masks render cleanly; SplashScreen transitions into Onboarding/Home without blank frame |
| **Alarm Audio & 12h/24h Clock** | `pa_chime_calm`, `pa_chime_bright`, `pa_pulse_focus` + `TimeFormatPreference` (`System`/`12h`/`24h`) | Emulator `dumpsys media.audio_flinger` / `dumpsys audio` (`Track-1755`, `USAGE_ALARM`), `FocusAlarmAudioPolicyTest`, & `PAAppBackupDataManagerTest` | **Verified complete** | Verified live 44.1 kHz PCM `MediaPlayer` alarm audio track on emulator; unit-tested DND & stream-mute policies |

---

## 3. Hardware & OS Variants Requiring Physical Device / Additional Emulator Testing

| Target Configuration | Current Status | Gap / Action Needed |
|---|---|---|
| **API 26–35 (Android 8.0–15) runtime devices / AVDs** | **Unverified** | Local environment currently only has `Medium_Phone_API_37.0` AVD installed |
| **Physical GPS / GNSS outdoors** | **Unverified** | Emulator only tests simulated coordinates (`adb emu geo fix`); real GPS warm-up, indoor drift, and tile loading on cellular/Wi-Fi need a physical phone |
| **Physical Step Sensor (`TYPE_STEP_COUNTER` / `TYPE_STEP_DETECTOR`)** | **Unverified** | `Medium_Phone_API_37.0` reports `NO HARDWARE STEP SENSOR`; honest `"Unavailable"` fallback is verified, while real hardware step increments require a physical phone |
| **Physical Foldable Hinge Transitions & Split-Screen Multi-Window** | **Unverified** | `2208×1768` emulated unfolded viewport and Compose resize tests pass, but real foldable fold/unfold lifecycle continuity needs physical foldable or foldable AVD testing |
| **OEM Aggressive Battery Optimisation (Samsung / Xiaomi / OnePlus)** | **Unverified** | Exact alarm & reboot rescheduling should be checked across real OEM power savers before public distribution |
