# QStudy Release Checklist (`docs/RELEASE_CHECKLIST.md`)

- **App Name:** QStudy: Offline Notes, Flashcards & Practice Quiz
- **Package ID:** `com.pmdeveloper.qstudy`
- **Version:** `1.0.0` (`versionCode 1`)
- **Play Console Account:** `PM.Developer` (`4674917186032183887`)
- **GitHub Repository:** `https://github.com/motza007/qstudy`
- **Privacy Policy Gist:** `https://gist.github.com/motza007/bee918020e87f0ac01a3fb79058acdfd`
- **Developer Website (`app-ads.txt`):** `https://motza007.github.io`

## Signed Release Artifacts & Integrity
- **AAB Path:** `build/outputs/bundle/release/qstudy-release.aab` (`29.64 MB`) — verified via `jarsigner -verify` (`jar verified.`)
- **APK Path:** `build/outputs/apk/release/qstudy-release.apk` (`29.84 MB`) — verified via `apksigner verify` & `zipalign -c -P 16 4` (`exit 0`, 16 KB page-aligned)
- **Upload Keystore SHA-256:** `a845e8737decbfb5b53e85a5ef20cfc1ff426db7e1eb246f1ea2a0c5ca4a7b98` (`A8:45:E8:73:7D:EC:BF:B5:B5:3E:85:A5:EF:20:CF:C1:FF:42:6D:B7:E1:EB:24:6F:1E:A2:A0:C5:CA:4A:7B:98`)
- **targetSdkVersion:** `36` (`arm64-v8a`, `useLegacyPackaging = false`, R8 `minifyEnabled true` + `shrinkResources true`)

## Play Billing & Permissions
- **One-Time Product SKU:** `qstudy_pro_lifetime` (Play Billing `8.0.0`, default `฿129` / `$3.99`)
- **Declared Permissions:** `CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE`, `com.android.vending.BILLING`
- **No Restricted Permissions:** Zero `READ_MEDIA_IMAGES`, zero `READ_EXTERNAL_STORAGE`.

## Store Graphics (`playstore_assets/`)
- App Icon: `playstore_assets/icon_512.png`
- Feature Graphic (EN / TH): `playstore_assets/feature_graphic_1024x500_en.png`, `playstore_assets/feature_graphic_1024x500_th.png`
- Phone Screenshots EN (`en/`): `01-library.png`, `02-flashcards.png`, `03-quiz-pomodoro.png`, `04-export-menu.png`
- Phone Screenshots TH (`th/`): `01-library.png`, `02-flashcards.png`, `03-quiz-pomodoro.png`, `04-export-menu.png`
