# QStudy QA & Live Visual Report (`docs/QA_REPORT.md`)

**Package ID:** `com.pmdeveloper.qstudy`  
**Version:** `1.2.1` (`versionCode 5`)  
**Date:** 2026-12-06  
**Verdict:** `PASS`

## 1. Live Home + Interactive Modal Dialog QA (`SM-G770F` Unlocked)
- **Live Home Screen (`docs/qa_qstudy_v121_home_live.png`, `842,562 bytes`):** Inspected visually — confirms 4-orb Pastel Aurora backdrop (`AuroraBackdropView`), frosted translucent glass cards with luminous white specular rims, centered 7-day calendar strip, `SweepGradient` mastery ring (`MasteryRingView`), centered bottom dock (`สมุดโน้ต` | `+ สแกนโน้ต` | `โหมดทบทวน`).
- **Live Modal Dialog (`docs/qa_qstudy_v121_modal_live.png`, `324,202 bytes`):** Tapped `+ สแกนโน้ต` -> `สร้างชุดโน้ตเปล่าเอง` to open `ตรวจสอบและบันทึกชุดโน้ต` on hardware. Verified **zero background text bleed-through** via high-opacity frosted `modalSurface()` (`#F50F172A`/`#FAFFFFFF`), `FLAG_DIM_BEHIND` (`dimAmount=0.76f`), API 31+ `setBackgroundBlurRadius(22dp)`, and high-contrast `modalInput()` fields.

## 2. Host Unit Tests & Release Packaging
- **HostStudyAnalyzerTest:** `12/12` passed (`failed=0`).
- **Signed AAB (`build/outputs/bundle/release/qstudy-release.aab`, `29.65 MB`):** `jarsigner -verify` -> `jar verified.`
- **Signed APK (`build/outputs/apk/release/qstudy-release.apk`, `29.84 MB`):** `zipalign -c -P 16 4` -> `exit 0`, `versionCode='5' versionName='1.2.1'`, `targetSdkVersion:'36'`, `arm64-v8a`.
- **SM-G770F Launch & Crash Watch:** `LaunchState: COLD` (`TotalTime: 679`, `Status: ok`), `0` crashes in `logcat -b crash`.
