# QStudy — Visual & UI Design Specification (`docs/UI_SPEC.md`)

- **KAIZEN-018 Reference Hubs & Archetype:**
  - Inspected mobile-native EdTech / Study kits across `https://dribbble.com/tags/mobile-ui-design`, `https://www.figma.com/community/mobile-apps?resource_type=files&editor_type=figma`, `https://www.pinterest.com/chisu26/ui-mobile/`, and `https://stock.adobe.com/th/search?k=mobile+ui`.
  - Selected **Archetype #2: EdTech / Study / Active Recall** (`v1.1.0`).
- **Layout Diff vs Prior App (`QCard`):**
  - Replaced `QCard`'s `Search -> 2-Box Bento -> Tag Pills -> Vertical List` skeleton completely.
  - **QStudy v1.1.0 Flow:** `Editorial Greeting + Amber Streak Pill` -> **`7-Day Horizontal Calendar Strip`** -> **`Canvas Circular Mastery Progress Ring Card`** (`MasteryRingView`) -> **`Horizontal Gradient Course Cover Carousel`** -> `Compact Search + Filter Pills + Notes List`.
  - **Study Mode Canvas & Stack:** Tactile 2-layer stacked flashcard deck (`wrapDeckStack`) + **`Canvas Circular Pomodoro Countdown Dial`** (`PomodoroDialView`).
- **Theme Tokens (Nordic Paper & Cobalt Ink — `KAIZEN-009`):**
  - **Light:** `#F7F6F2` paper canvas, `#FFFFFF` card, `#E5E2D9` border, `#1E40AF` Academic Cobalt, `#0F766E` Botanical Sage, `#FEF3C7` Highlighter Amber, `#18181B` ink.
  - **Dark:** `#0D1117` Night Slate, `#161B22` card, `#262D38` border, `#60A5FA` Cobalt glow, `#2DD4BF` Sage, `#F8FAFC` ink.
- **Navigation & Ergonomics (`KAIZEN-008`):**
  - Compact header + 3-line Menu (`ic_menu`) + Floating Bottom Dock (`Library` | `+ Scan Note` | `Study`), zero emojis on buttons/cards, 24dp monochrome VectorDrawables, zoomable note image modal.
