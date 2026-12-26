# Network Tabula (`com.tellabs.networktabula`)

Read-only Android daily app data usage monitor built incrementally per `daily_app_data_usage_prd.md`.

## Current Status: Milestone 1 — API Probe Proof of Concept
- **Stack:** Kotlin 2.0.21, Jetpack Compose (Material 3), Hilt 2.52 (KSP), MVVM, Coroutines/StateFlow
- **SDK:** `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`
- **UI:** Minimal soft mint green & soft yellow design (clean flat bordered cards ready for future brutalism styling)
- **Permissions:** Only `android.permission.PACKAGE_USAGE_STATS` (Usage Access App-Op)
- **No** `INTERNET`, `READ_PHONE_STATE`, `QUERY_ALL_PACKAGES`, `VPNService`, `AccessibilityService`, analytics, ads, or root

## Build & Test
```bash
gradle testDebugUnitTest assembleDebug
```
Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Known Limitations
- **Android 8.0–9 (API 26–28):** `NetworkStatsManager.querySummary(TYPE_MOBILE, null, ...)` is queried without `READ_PHONE_STATE`, so mobile totals may read `0` or incomplete. The UI displays an explicit notice rather than fabricating values.
- **Package visibility (Android 11+ / API 30+):** Without `QUERY_ALL_PACKAGES`, some returned UIDs may appear as `Unresolved UID <n>` rather than being dropped.
- **Validation gate:** See `docs/milestone1_compatibility.md` to record physical-device results before proceeding to Milestone 2.
