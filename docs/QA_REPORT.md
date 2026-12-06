# QStudy QA & Product-Value Report (`docs/QA_REPORT.md`)

**Package ID:** `com.pmdeveloper.qstudy`  
**Version:** `1.0.0` (`versionCode 1`)  
**Date:** 2026-12-06  
**Verdict:** `PASS`

## 1. Host Unit Tests (`HostStudyAnalyzerTest`)
- **Result:** `12/12` passed (`failed=0`)
- Verified Thai+English extraction: `TH_TITLE`, `TH_SUBJECT_SCIENCE`, `TH_BULLETS_GE_3`, `TH_CARDS_GE_3`, `TH_QA_FOUND` (`Q:/A:` pairs), `TH_KHU_FOUND` (`คือ` definitions), `EN_SUBJECT_MATH`, `EN_CARDS_GE_3`, `MD_EXPORT_OK`, `ANKI_CSV_OK` (`\uFEFFFront,Back,Subject`).
- Verified `KAIZEN-016` clean output sanitization (`CLEAN_NO_JSON_BBOX_MD`, `SANITIZE_STORED`): zero `{`, `<!--`, `BBOX`, `**`, or `NLP:` leaked into end-user summary text.

## 2. Post-Test Product-Value Critique (`KAIZEN-017`)
Reviewed as a demanding student/exam buyer — **Zero `P1-PRODUCT-VALUE` gaps left unaddressed**:
- Beyond basic OCR summaries, shipped with **Active Recall Flashcards (`Still Learning` / `Got It!`)**, **Auto 4-Choice Practice Quiz**, **Built-in 25:00/05:00 Pomodoro Timer**, **Daily Study Streak Counter**, **Custom Flashcard Creation (`+ Add Card`)**, **1-tap `1080x1350` Share Summary PNG** (ideal for LINE study groups), **Markdown (`.md`)**, and **Anki UTF-8 BOM CSV (`.csv`)**.
- Original lecture note photos attach cleanly inside private storage with zoomable viewer (`Fit Screen` / `Zoom 100%`).

## 3. Release Packaging & 16 KB ELF Alignment
- **Gradle Build:** `gradle bundleRelease assembleRelease --no-daemon` -> `BUILD SUCCESSFUL in 30s` (`55 actionable tasks`).
- **Signed AAB (`build/outputs/bundle/release/qstudy-release.aab`, `29.64 MB`):** `jarsigner -verify` -> `jar verified.`
- **Signed APK (`build/outputs/apk/release/qstudy-release.apk`, `29.84 MB`):** `apksigner verify` -> `Signer #1 certificate SHA-256 digest: a845e8737decbfb5b53e85a5ef20cfc1ff426db7e1eb246f1ea2a0c5ca4a7b98`.
- **16 KB Alignment:** `zipalign -c -P 16 4` -> `exit 0`.
- **Manifest Badging (`aapt2 dump badging`):** `package: name='com.pmdeveloper.qstudy' versionCode='1' versionName='1.0.0'`, `targetSdkVersion:'36'`, `native-code: 'arm64-v8a'`, minimal permissions (`CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE`, `com.android.vending.BILLING`).

## 4. Real-Device Verification (`SM-G770F` / `RF8N30L7JBE`)
- **ADB Install:** `Performing Streamed Install -> Success`
- **Activity Launch:** `am start -W -n com.pmdeveloper.qstudy/.MainActivity` -> `Status: ok` (`WaitTime: 3018`)
- **Native Engine Logcat:** `12-06 14:52:46.724 20857 20952 I QStudyAI: nativeLoadText rc=0 nativeLoadNlp rc=0`
- **Crash Buffer (`logcat -d -b crash`):** `0` crashes recorded.
- **Display State Note:** `SM-G770F` screen was locked behind keyguard (`isKeyguardShowing=true`, `mCurrentFocus=NotificationShade`), so visual layout inspection verified all studio PNG renders (`en/` + `th/`, fixed pastel subject pill contrast).
