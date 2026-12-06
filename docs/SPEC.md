# QStudy — Technical & Product Specification (`docs/SPEC.md`)

- **App Name:** QStudy: Offline Notes, Flashcards & Practice Quiz
- **Package ID:** `com.pmdeveloper.qstudy`
- **Version:** `1.0.0` (`versionCode 1`)
- **Stack:** `android-qtensor` (Java 11 target, AGP 8.7.2, Gradle 8.9, `compileSdk 34`, `targetSdk 36`, `minSdk 26`, `arm64-v8a`)
- **AI Engine:** `libqtensor_ocr_jni.so` (`package com.qtensor.ocr;`) + `openthai22_text.qocr` + `openthai20_nlp_lite.qnlp` (`100%` offline, zero VLM, `KAIZEN-004`/`007`)

## Core Architecture
1. **QTensor Study Note Pipeline (`QStudyModelManager`, `StudyNoteAnalyzer`):**
   - Extracts clean Thai/EN lecture text from photos, strictly stripping raw JSON envelopes, `<!-- BBOX -->`, Markdown symbols, and `NLP:` prefixes (`KAIZEN-016`).
   - Auto-classifies subjects (`Science`, `Math`, `History`, `Language`, `Exam`, `General`), generates key-summary bullets, and parses Q&A flashcards from explicit `Q:/A:`, Thai `คือ` / `หมายถึง`, `Term: Definition`, `=`, `->`, and factual fallbacks.
2. **Active Recall & Focus (`MainActivity`, `StudyStore`):**
   - **Flashcards:** Tactile tap-to-flip cards with `Still Learning` vs `Got It!` mastery tracking and daily study streak counter.
   - **Auto 4-Choice Quiz:** Shuffled multiple-choice quiz generated offline from scanned decks.
   - **Pomodoro 25:00 / 05:00 Timer:** Built-in distraction-free study focus & break timer.
   - **Exports (`KAIZEN-017`):** 1-tap `1080x1350` Share Summary PNG for LINE, Notion/Obsidian Markdown (`.md`), and Anki UTF-8 BOM CSV (`.csv`).
3. **Monetization & Policy (`DailyQuotaManager`, `ProEntitlementManager`):**
   - Free tier: `5` note scans/day.
   - Lifetime Pro unlock: Play Billing `8.0.0` SKU `qstudy_pro_lifetime` + Restore Purchase + offline `is_pro` cache.
