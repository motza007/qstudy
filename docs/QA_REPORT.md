# QStudy QA & Live Visual Report (`docs/QA_REPORT.md`)

**Package ID:** `com.pmdeveloper.qstudy`  
**Version:** `1.1.1` (`versionCode 3`)  
**Date:** 2026-12-06  
**Verdict:** `PASS`

## 1. Live Real-Device Visual Fix & Inspection (`SM-G770F` Unlocked)
- **Live Screenshot:** `docs/qa_qstudy_v111_live.png` (`213,365 bytes`, inspected visually on unlocked `SM-G770F`).
- **Fixes Applied & Verified on Hardware:**
  - Fixed `LinearLayout` `WRAP_CONTENT` + `Gravity.CENTER` alignment on `dockTab` icons & labels and replaced double-`dp` dock spacer with `spaceH(132)`, eliminating label-icon offset and `+ สแกนโน้ต` overlap.
  - Centered `buildWeekCalendarStrip()` day names and numbers inside every calendar pill.
  - Adjusted `Continue Study` / `Pomodoro` action button weights (`1.25f` / `1.05f`) so `จับเวลาอ่าน` displays cleanly.

## 2. Host Unit Tests & Packaging
- **HostStudyAnalyzerTest:** `12/12` passed (`failed=0`).
- **Signed AAB (`build/outputs/bundle/release/qstudy-release.aab`):** `jarsigner -verify` -> `jar verified.`
- **Signed APK (`build/outputs/apk/release/qstudy-release.apk`):** `zipalign -c -P 16 4` -> `exit 0`, `versionCode='3' versionName='1.1.1'`, `targetSdkVersion:'36'`.
- **SM-G770F Runtime:** `LaunchState: COLD` (`TotalTime: 712`), `12-06 15:21:02.016 I QStudyAI: nativeLoadText rc=0 nativeLoadNlp rc=0`, `0` crashes in `logcat -b crash`.
