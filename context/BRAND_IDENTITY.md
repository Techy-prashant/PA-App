# Brand Identity — PA-App

> **Primary Visual Reference:** [Brainy Pop — AI Learning App UI/UX Case Study (Behance)](https://www.behance.net/gallery/255368279/Brainy-Pop-AI-Learning-App-UIUX-Case-Study/modules/1487391359)  
> *Use as design inspiration for visual storytelling, colour relationships, rounded card craft, and playful warmth — never as an asset source or template to copy.*

---

## 1. Brand Personality

PA-App should feel like a **thoughtful, encouraging personal time and activity companion** — combining:

1. **Minimal, clean, Apple-like usability** (clarity, generous whitespace, crisp hierarchy, zero clutter).
2. **A playful, illustrated visual identity** (warm, expressive, tactile cards and purposeful spot illustrations).
3. **A warm and welcoming productivity experience** (never cold, corporate, or anxiety-inducing).
4. **Excellent readability and information hierarchy** (time blocks and upcoming activities stand out immediately).
5. **Carefully executed micro-interactions** (tactile state changes, smooth transitions).

**Brand Archetype:** *The Friendly Organiser* — calm, reliable, structured, and quietly cheerful.

---

## 2. Initial Colour Palette & Roles

**Rule:** *Do not use every colour everywhere.* Warm Cream carries the majority of the canvas so saturated accents retain meaning and hierarchy.

| Swatch Name | Hex | Assigned Brand Role | Usage Guidance |
|---|---|---|---|
| **Warm Cream** | `#F8F5EC` | Primary Background / Canvas | Main app background, calm reading surface, illustration backdrop. |
| **Periwinkle** | `#777DE8` | Primary Brand & Focus Accent | Primary interactive elements, active timetable focus, key schedule highlights. |
| **Lime** | `#D8F16A` | High-Energy Highlight / Active State | Active day/filter pills, progress indicators, "Up Next" badges (pair with dark ink text for contrast). |
| **Teal** | `#247E78` | Secondary Calm / Routine & Completion | Completed states, steady routine tags, secondary actions, calm category accents. |
| **Tangerine** | `#F16A43` | Alarm, Urgency & Warm Spotlight | Alarm-enabled indicators, high-priority time cues, important callouts. |
| **Supporting Coral** | `#C64E49` | Semantic Error / Destructive / Missed | Validation errors, destructive confirmations (delete activity), missed/overdue alerts. |

### Neutral Supporting Tones (Derived for Readability)
- **Primary Ink (Warm Charcoal):** High-contrast dark neutral (e.g., `#1B1C1E` or `#1F1E1B`) instead of harsh pure `#000000` for body copy and headings.
- **Secondary Ink (Muted Slate/Stone):** Subdued neutral for timestamps, durations, and helper text.
- **Themes:** Support **Light** (Warm Cream `#F8F5EC`), **Dark** (warm charcoal/espresso surfaces that preserve brand warmth and contrast), and **System** theme following Android settings.

---

## 3. Typography Direction

- **Primary Font Family:** **Manrope** *(approved for PA-App; bundled as static font resources in `res/font/`)*.
- **Why these typefaces:** Both offer geometric warmth, clean open counters, high legibility at small mobile sizes, and strong numeric clarity for time-based schedules.
- **Numeric Precision:** Timestamps, durations, and countdowns should use tabular numerals (`tnum`) where supported so vertical time columns align cleanly.

---

## 4. Tone of Voice

- **Clear & Concise:** Short labels, scannable action verbs ("Set alarm", "Add activity", "Up next").
- **Encouraging, Not Pushy:** Warm empty states and gentle nudges rather than guilt-inducing alerts.
- **Direct & Dependable:** When configuring alarms or permissions, explain *why* plainly and honestly.

---

## 5. Visual Reference Takeaways (What to Adopt vs. Avoid)

### Adopt
- Soft warm cream backdrops paired with intentional, high-contrast colour blocks.
- Rounded, tactile card compositions (layered folder/card metaphors where helpful).
- Thick-stroke, friendly illustration energy that humanises daily routines.
- Clear visual separation between "current focus" and "upcoming items".

### Avoid
- Copying characters, layouts, or assets from the reference.
- Over-saturating every card with competing bright colours.
- Gamification bloat (e.g., noisy badges/XP systems) that distracts from managing a real timetable.
- Generic 3D renders, heavy drop shadows, or excessive gradients.
