# QStudy — Visual & UI Design Specification (`docs/UI_SPEC.md`)

- **Theme Concept (Nordic Paper & Cobalt Ink — KAIZEN-008/009):**
  - **Light Surface (Nordic Warm Paper):** `#F7F6F2` canvas, `#FFFFFF` card surface, `#E5E2D9` border, `#1E40AF` Academic Cobalt primary accent, `#0F766E` Botanical Sage mastery accent, `#FEF3C7` Highlighter Amber streak tile, `#18181B` ink text.
  - **Dark Surface (Night Study Slate):** `#0D1117` canvas, `#161B22` card surface, `#262D38` border, `#60A5FA` Cobalt glow, `#2DD4BF` Sage, `#F8FAFC` text.
- **Navigation & Ergonomics:**
  - Compact header (`QStudy`, daily scan quota, 3-line Menu `ic_menu` containing Theme toggle, `EN / TH` switch, QStudy Pro, Restore Purchase, AI Status).
  - **Asymmetric Bento Row:** Cobalt Hero (`Cards Mastered` + `Start Review` / `Pomodoro`) + Amber `Study Streak` / due cards tile.
  - **Floating Bottom Dock + Raised Scan FAB:** `Library` | `[ + Scan Note ]` | `Study` (no crowded top tabs).
  - Strictly 24dp monochrome `VectorDrawable` icons, zero emojis on buttons/cards, >= 44dp touch targets, edge-to-edge safe insets (`targetSdk 36`), zoomable original note photo modal (`Fit Screen` / `Zoom 100%`).
