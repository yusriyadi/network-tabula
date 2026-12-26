# Milestone 1 Compatibility Report (Template)

**Goal (PRD Gate):** Validate `NetworkStatsManager.querySummary()` per-UID behavior, `subscriberId = null` mobile behavior, and `PackageManager` UID resolution on physical Android devices before proceeding to Milestones 2–5.

## Build Configuration
- Application ID: `com.tellabs.networktabula`
- `minSdk`: 26 (Android 8.0)
- `compileSdk` / `targetSdk`: 35 (Android 15)
- Permissions declared: `android.permission.PACKAGE_USAGE_STATS` only
- Deliberately omitted: `INTERNET`, `READ_PHONE_STATE`, `QUERY_ALL_PACKAGES`, `VPNService`, `AccessibilityService`

## Test Matrix (Fill In After Physical Device Testing)

| Device / OEM | Android / API | Wi-Fi Status & Buckets | Mobile Status & Buckets | App / Shared / Special / Unresolved UIDs | Notes (Freshness, Matches System Settings?) |
|---|---|---|---|---|---|
| _Pending physical device_ | Android 8.0–9 (API 26–28) | | Expect `Limited (API<29)` or 0 without `READ_PHONE_STATE` | | |
| _Pending physical device_ | Android 10–12 (API 29–32) | | | | |
| _Pending physical device_ | Android 13–15+ (API 33–35+) | | | | |

## Questions to Verify on Device
1. Does `Wi-Fi` total approximately match Android **Settings → Network & internet / Wi-Fi data usage** for the same day?
2. Does `Mobile` total return real bytes with `subscriberId = null` on Android 10+ (API 29+)?
3. What proportion of returned UIDs are resolved to app names vs `Unresolved` without `QUERY_ALL_PACKAGES`?
4. Do any OEM customizations (Xiaomi HyperOS/MIUI, Samsung One UI, Oppo ColorOS, Vivo FuntouchOS) delay bucket updates or hide UIDs?
5. Does revoking Usage Access while the app is backgrounded immediately show the revoked state upon returning?
