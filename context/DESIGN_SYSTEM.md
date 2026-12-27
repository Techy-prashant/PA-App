# Design System — Timetable Tracker

> **Implementation Target:** Jetpack Compose + Material 3 (`MaterialTheme` customised with Timetable Tracker design tokens).  
> All tokens must be centralised in a dedicated Compose theme package (e.g., `core/designsystem` or `ui/theme`) — never hardcoded in feature screens.

---

## 1. Colour Token Architecture

### Surface & Background Roles
| Token | Value / Direction | Usage |
|---|---|---|
| `background` | `#F8F5EC` (Warm Cream) | Root scaffold and screen canvas. |
| `surface` | `#FFFDF8` / `#FFFFFF` | Primary activity cards, sheets, dialogs. |
| `surfaceVariant` | `#EFECE2` (Soft Warm Sand) | Inactive chips, input backgrounds, subtle dividers. |
| `outline` | `#DDD8CA` | 1dp–1.5dp tactile card borders and hairlines. |

### Brand & Accent Roles
| Token | Value | On-Colour Ink | Usage |
|---|---|---|---|
| `primary` | `#777DE8` (Periwinkle) | `#FFFFFF` | Primary CTAs, active focus ring, selected navigation indicator. |
| `secondary` | `#247E78` (Teal) | `#FFFFFF` | Completed states, secondary routine tags, calm confirmations. |
| `tertiary` / `highlight` | `#D8F16A` (Lime) | `#1B1C1E` (Dark Ink) | Active day pill, "Now" / "Up Next" highlight tag, progress fill. |
| `alarmAccent` | `#F16A43` (Tangerine) | `#FFFFFF` (or `#1B1C1E` on soft tint) | Active alarm badge, alarm toggle on-state, urgent time cue. |
| `error` | `#C64E49` (Supporting Coral) | `#FFFFFF` | Form validation errors, destructive actions, missed state. |

### Text & Ink Roles
| Token | Direction | Usage |
|---|---|---|
| `onBackground` / `onSurface` | `#1B1C1E` (Warm Charcoal) | Primary titles, activity names, main timestamps. |
| `onSurfaceVariant` | `#5E5C54` (Warm Stone) | Subtitles, durations, secondary metadata. |
| `disabledInk` | `#9E9A8E` | Disabled labels and inactive controls. |

> **Unresolved Decision (`DS-01`):** Dark theme support (whether to launch Light-only on Warm Cream or also ship a warm dark palette in Phase 1).

---

## 2. Typography Scale

**Font Family:** `Manrope` or `Plus Jakarta Sans` (bundled as local font resources in `res/font/`).

| Role | Size / Line Height | Weight | Usage |
|---|---|---|---|
| `displaySmall` | 28sp / 34sp | Bold (700) | Onboarding headlines, hero "Now" timer if shown. |
| `headlineMedium` | 22sp / 28sp | Bold (700) | Screen titles ("Today", "Timetable"). |
| `titleLarge` | 18sp / 24sp | SemiBold (600) | Section headers ("Up Next", "Morning Routine"). |
| `titleMedium` | 16sp / 22sp | SemiBold (600) | Activity card titles. |
| `bodyMedium` | 14sp / 20sp | Regular/Medium (400–500) | Activity notes, descriptions, empty-state copy. |
| `labelLarge` | 14sp / 18sp | SemiBold (600) | Primary buttons, filter chips. |
| `labelSmall` | 11sp / 14sp | Medium/SemiBold (500–600) | Time badges, alarm/notification status pills. |

- **Tabular Numerals:** Apply `fontFeatureSettings = "tnum"` on all clock times (`08:30`, `14:00`) and countdowns.

---

## 3. Spacing & Layout Grid

Base unit: **4dp**.

- **Screen horizontal padding:** `20dp` (compact phones) / `24dp` (standard).
- **Vertical section spacing:** `20dp`–`24dp` between major groups.
- **Card internal padding:** `16dp` standard, `20dp` for featured "Up Next" card.
- **List item gap:** `12dp` between activity cards.
- **Minimum touch target:** `48dp × 48dp` for all interactive icons, toggles, and chips.

---

## 4. Shape, Surfaces & Cards

- **Small Chips / Tags:** `12dp` rounded corners (or full pill `50%`).
- **Standard Activity Cards:** `20dp` rounded corners, `#FFFFFF` surface on `#F8F5EC` canvas, `1dp` `#DDD8CA` border, minimal/zero drop shadow (elevation `0dp`–`1dp`) for a crisp, tactile paper-card feel.
- **Featured "Up Next" Card:** `24dp` rounded corners with subtle colour-coded left accent bar or tinted header pill.
- **Bottom Sheets & Dialogs:** `28dp` top corners.
- **Primary Buttons:** Full pill (`CircleShape` / `50%`), height `52dp`.

---

## 5. Core Component Behaviour

1. **Activity Card:**
   - Displays start–end time, activity title, optional category/routine tag, and clear icon indicators for **Alarm ON/OFF** (Tangerine bell/alarm icon) and **Notification ON/OFF**.
   - Tapping the card opens detail/edit; quick-toggling alarm/notification must have a `48dp` hit target.
2. **Day Selector Strip:**
   - Horizontal 7-day strip (Mon–Sun). Selected day uses Lime `#D8F16A` (with `#1B1C1E` text) or Periwinkle `#777DE8` (with `#FFFFFF` text) — keep one consistent active rule across the app.
3. **Inputs & Pickers:**
   - Rounded `16dp` containers with soft sand `#EFECE2` fill and clear Periwinkle focus border.
   - Time selection uses native Material 3 TimePicker or tactile wheel/dial with clear AM/PM or 24h formatting matching system settings.
4. **Navigation:**
   - Clean bottom navigation bar (maximum 3–4 destinations, e.g., Today, Timetable/Week, Alarms/Routines or Settings) with clear icons and labels.

---

## 6. Iconography

- Use **Material Symbols Rounded** (or custom rounded vector icons with consistent `1.75dp`–`2dp` stroke weight) to match the soft, friendly card geometry.
- Keep icon style uniform across navigation, cards, and settings.

---

## 7. Accessibility & Motion

### Accessibility
- **Contrast:** Verify WCAG AA (≥ 4.5:1 for normal text, ≥ 3:1 for large text/icons). Never place white text on Lime `#D8F16A` or Warm Cream `#F8F5EC`.
- **Screen Readers:** Provide meaningful `contentDescription` on all icon buttons, alarm toggles, and status badges (e.g., `"Alarm enabled for 07:30 Morning Run"`).
- **Font Scaling:** Layouts must wrap gracefully up to `1.5x`–`2.0x` system font scale without clipping timestamps or titles.

### Animation & Micro-Interactions
- **Purposeful Motion:** Use animations to clarify state changes (card completion, alarm toggle, sheet presentation), never as idle distraction.
- **Physics:** Subtle spring animations (`Spring.DampingRatioNoBouncy` or `DampingRatioLowBouncy` with `StiffnessMedium`) for card expansion and toggle states.
- **Reduced Motion:** Respect Android's `AnimatorDurationScale` / reduced motion preferences.
