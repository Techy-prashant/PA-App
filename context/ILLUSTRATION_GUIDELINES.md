# Illustration Guidelines — PA-App

> **Purpose:** Establish a cohesive, original illustration language before any illustration assets are created or integrated.

---

## 1. Core Concept: *The Friendly Productivity Universe*

PA-App's visual world brings daily time and activity tracking to life through **warm, approachable, small-scale storytelling**. Instead of sterile calendar or fitness icons, key moments feature a cast of friendly, minimal characters and tactile everyday time-keeping objects interacting harmoniously with schedules and movement.

### Visual Vocabulary
- **Small Expressive Characters:** Minimal, rounded, thick-stroke companions (e.g., a calm morning-stretcher, a focused desk buddy, a cosy evening wind-down character) with simple, readable expressions.
- **Time-Keeping Objects:** Friendly analogue/digital clocks, ringing alarm bells, hourglasses, sunrise/moon cues.
- **Organised Stationery & Metaphors:** Layered folders, tabbed index cards, floating schedule cards, neat checkmarks, and ribbon bookmarks.
- **Progress & Rhythm Cues:** Small, restrained decorative accents (dotted arcs, tiny stars/sparkles, gentle motion lines) that communicate flow and completion.

---

## 2. Visual Style Rules

1. **Linework:** Clean, consistent medium-to-thick outlines in warm charcoal (`#1B1C1E` / `#2A2824`) — never pure `#000000`.
2. **Fills:** Flat matte colour blocks using the approved brand palette, with at most subtle 2-tone paper-cut shading.
3. **Geometry:** Rounded caps, rounded joins, friendly proportions.
4. **Simplicity:** Spot illustrations should read clearly at `80dp–180dp` on a phone screen without tiny unreadable details.

### Strictly Avoid
- Generic AI-generated-looking illustrations with inconsistent anatomy or noisy textures.
- Excessive multi-stop gradients, glassmorphism, or glossy 3D renders.
- Decorative clutter placed behind text or competing with timetable timestamps.

---

## 3. Colour Usage in Illustrations

- **Canvas:** Designed to sit naturally on **Warm Cream (`#F8F5EC`)** or **White (`#FFFFFF`)** cards.
- **Primary Fills:** Periwinkle (`#777DE8`) and Teal (`#247E78`) for objects, folders, and clothing/accents.
- **Energy & Time Cues:** Lime (`#D8F16A`) for progress/active highlights; Tangerine (`#F16A43`) for alarm bells and urgent cues.
- **Restraint:** Use at most **2–3 accent colours plus Warm Cream and Charcoal** in any single illustration.

---

## 4. Where Illustrations Should Be Used

Illustrations must **earn their space** and serve a clear UX purpose:

| Placement | Purpose | Example Subject |
|---|---|---|
| **Onboarding** | Explain core value warmly (schedule, "Up Next", alarms) | Floating schedule cards, friendly clock character |
| **Empty States** | Turn a blank day or empty routine list into an inviting prompt | Neat layered folder with a calm resting character |
| **Permission Rationales** | Explain *why* Exact Alarm / Notification permissions matter | Friendly alarm bell character gently waking a schedule card |
| **Completion / Milestones** | Quietly reward finishing a day's routine | Checked-off folder with a small celebratory star/arc |

**Never** place large illustrations inside dense daily timetable lists where they push upcoming activities off-screen.

---

## 5. Technical Asset Guidelines (Android)

- **Format & Ownership:** Original **Jetpack Compose `Canvas` thick-stroke vector illustrations** ("Pip & Time" character and time-keeping motif family in `core/design/Illustrations.kt`) for onboarding/empty states, combined with **24 official Google Noto Color Emoji 512px PNG illustrations** (`app/src/main/res/drawable-nodpi/avatar_*.png`, sourced from `googlefonts/noto-emoji` / `fonts.gstatic.com/s/e/notoemoji`, **Apache License 2.0**) for the avatar gallery.
- **Signature Navigation Icons:** Multi-part Compose `Canvas` animated icons in `core/navigation/SignatureBottomBar.kt` driven by `updateTransition` and spring physics, respecting system `ANIMATOR_DURATION_SCALE` reduced motion.
- **Accessibility:** Mark purely decorative illustrations with `contentDescription = null` so TalkBack focuses on the accompanying heading and action button.
