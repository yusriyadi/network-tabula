# Ringkasan Proyek: Network Tabula

Dokumen ini berisi hasil pemindaian lengkap terhadap struktur, arsitektur, fitur, dependensi, dan status pengembangan proyek **Network Tabula**.

---

## 1. Gambaran Umum

- **Nama Aplikasi:** Network Tabula
- **Application ID / Namespace:** `com.tellabs.networktabula`
- **Versi Saat Ini:** `0.1.1-m1` (`versionCode = 2`)
- **Platform:** Android (Native Kotlin + Jetpack Compose)
- **Status Pengembangan:** **Milestone 1 (M1.1 Probe — API Probe Proof of Concept)**
- **Tujuan:** Aplikasi pemantau penggunaan data harian per aplikasi secara *read-only* dan mengutamakan privasi, menggunakan API resmi Android `NetworkStatsManager`.

---

## 2. Tech Stack & Konfigurasi Build

| Komponen | Versi / Detail |
|---|---|
| **Android Gradle Plugin (AGP)** | `8.6.1` |
| **Kotlin** | `2.0.21` (JVM target `17`) |
| **KSP** | `2.0.21-1.0.27` |
| **SDK** | `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35` (Android 15) |
| **UI** | Jetpack Compose (BOM `2024.12.01`), Material 3, Edge-to-Edge |
| **Dependency Injection** | Dagger Hilt `2.52` + `hilt-navigation-compose` `1.2.0` |
| **Async / State** | Kotlin Coroutines `1.9.0`, `StateFlow`, `collectAsStateWithLifecycle` |
| **Arsitektur** | MVVM + Clean-ish Layering (`data`, `domain`, `presentation`, `di`) |
| **Testing** | JUnit 4 (`4.13.2`), `kotlinx-coroutines-test` (`1.9.0`) |
| **Release Build** | R8 minify & resource shrinking aktif (`isMinifyEnabled = true`, `isShrinkResources = true`); saat ini masih memakai `debug` signingConfig sementara |

**Perintah build & test:**
```bash
gradle testDebugUnitTest assembleDebug
```
Output APK debug: `app/build/outputs/apk/debug/app-debug.apk`.

---

## 3. Privasi & Izin (Permissions)

Proyek ini dirancang *local-only* dan sangat ketat terhadap izin:

- **Izin yang dideklarasikan:** Hanya `android.permission.PACKAGE_USAGE_STATS` (izin khusus *App-Op* yang harus diaktifkan user secara manual di *System Settings → Usage Access*).
- **Package Visibility (`<queries>`):** Hanya mendeklarasikan intent `MAIN`+`LAUNCHER` dan `VIEW` (`https`) agar bisa mengenali nama aplikasi yang umum dipakai tanpa izin penuh.
- **Sengaja TIDAK menggunakan:**
  - `INTERNET` (tidak ada koneksi jaringan sama sekali)
  - `READ_PHONE_STATE` (memanggil `querySummary` dengan `subscriberId = null`)
  - `QUERY_ALL_PACKAGES`
  - `VPNService`, `AccessibilityService`, root, analitik, maupun iklan
- `android:allowBackup="false"` di `AndroidManifest.xml`.

---

## 4. Struktur Direktori & Isi File

```text
network-tabula/
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   └── libs.versions.toml
├── docs/
│   └── milestone1_compatibility.md
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/tellabs/networktabula/
        │   │   ├── MainActivity.kt
        │   │   ├── NetworkTabulaApp.kt
        │   │   ├── di/
        │   │   │   └── AppModule.kt
        │   │   ├── data/networkstats/
        │   │   │   ├── NetworkStatsDataSource.kt
        │   │   │   ├── UsageAccessChecker.kt
        │   │   │   └── ProbeDebugLogger.kt
        │   │   ├── domain/
        │   │   │   ├── model/
        │   │   │   │   └── ProbeModels.kt
        │   │   │   └── util/
        │   │   │       ├── BucketAggregator.kt
        │   │   │       ├── ByteFormatter.kt
        │   │   │       ├── DayBounds.kt
        │   │   │       └── ProbeListFilter.kt
        │   │   └── presentation/
        │   │       ├── probe/
        │   │       │   ├── ProbeUiState.kt
        │   │       │   ├── ProbeViewModel.kt
        │   │       │   └── ProbeScreen.kt
        │   │       └── theme/
        │   │           ├── Color.kt
        │   │           └── Theme.kt
        │   └── res/
        │       ├── drawable/ (ic_launcher_background.xml, ic_launcher_foreground.xml)
        │       ├── mipmap-anydpi-v26/ (ic_launcher.xml, ic_launcher_round.xml)
        │       └── values/ (strings.xml, themes.xml)
        └── test/java/com/tellabs/networktabula/
            ├── BucketAggregationTest.kt
            ├── ByteFormatterTest.kt
            ├── DayBoundsTest.kt
            └── ProbeListFilterTest.kt
```

### Penjelasan Komponen Utama

#### Entry Point & DI
- **`NetworkTabulaApp.kt`**: Kelas `Application` dengan anotasi `@HiltAndroidApp`.
- **`MainActivity.kt`**: `ComponentActivity` dengan `@AndroidEntryPoint`, mengaktifkan `enableEdgeToEdge()`, lalu me-render `NetworkTabulaTheme { ProbeScreen() }`.
- **`di/AppModule.kt`**: Menyediakan `CoroutineDispatcher` (`Dispatchers.IO`) lewat qualifier `@IoDispatcher`.

#### Data Layer (`data/networkstats/`)
- **`UsageAccessChecker.kt`**:
  - Mengecek status izin Usage Access menggunakan `AppOpsManager` (`unsafeCheckOpNoThrow` untuk Android 10+/API 29+, fallback `checkOpNoThrow` untuk API 26–28).
  - Membuat `Intent` ke `Settings.ACTION_USAGE_ACCESS_SETTINGS` (diarahkan langsung ke paket aplikasi jika didukung perangkat, atau fallback ke halaman daftar Usage Access umum).
- **`NetworkStatsDataSource.kt`**:
  - Menjalankan probe pada `ioDispatcher` secara terpisah untuk **Wi-Fi** (`TYPE_WIFI`) dan **Mobile** (`TYPE_MOBILE`) menggunakan `NetworkStatsManager.querySummary(networkType, null, start, end)`.
  - Menangani status hasil query (`SUCCESS`, `SUCCESS_EMPTY`, `SUCCESS_LIMITED_PRE_Q`, `PERMISSION_DENIED`, `FAILED`) beserta catatan khusus (misalnya catatan keterbatasan data seluler pada Android < 10 tanpa `READ_PHONE_STATE`).
  - Melakukan **resolusi UID dalam 4 tahap**:
    1. Special UID bawaan `NetworkStats.Bucket` (`UID_REMOVED`, `UID_TETHERING`, `UID_ALL`).
    2. Indeks aplikasi terlihat dari `<queries>` (`queryIntentActivities` untuk launcher & browser `https`).
    3. Fallback `PackageManager.getPackagesForUid(uid)` dan `getApplicationInfo`.
    4. Daftar *well-known system UID* (Root/Kernel, Android System, Phone/Radio, Bluetooth, Wi-Fi Service, Media Server, GPS, mDNS, DNS/Netd, Network Stack, Shell), deteksi multi-user/work profile/dual apps (`uid >= 100_000`), atau fallback `Unresolved UID <n>`.
  - Membedakan aplikasi sistem murni (`FLAG_SYSTEM` tanpa `FLAG_UPDATED_SYSTEM_APP`) agar aplikasi bawaan yang di-update seperti Chrome/YouTube tetap dianggap aplikasi user saat filter sistem dimatikan.
- **`ProbeDebugLogger.kt`**: Mencetak ringkasan diagnostik hasil probe ke Logcat (`tag = "NetworkTabulaProbe"`) **hanya pada build `DEBUG`** (`BuildConfig.DEBUG`).

#### Domain Layer (`domain/`)
- **`ProbeModels.kt`**: Mendefinisikan enum (`ProbeWindow`, `NetworkFilter`, `SortOption`, `TransportKind`, `UidResolutionStatus`, `NetworkQueryStatus`) dan data class (`RawBucket`, `UidBytes`, `NetworkProbeResult`, `ProbeUidRow`, `ProbeDeviceInfo`, `ProbeReport`).
- **`BucketAggregator.kt`**: Menggabungkan beberapa `RawBucket` per UID, melakukan clamp nilai negatif ke `0L`, dan tetap mempertahankan UID khusus/negatif.
- **`ByteFormatter.kt`**: Memformat byte menggunakan satuan desimal SI (basis 1000: `B`, `KB`, `MB`, `GB`).
- **`DayBounds.kt`**: Menghitung rentang waktu menggunakan `java.time` (`TODAY` mulai dari tengah malam waktu lokal sehingga aman terhadap transisi DST; `LAST_24_HOURS` mundur 24 jam dari waktu sekarang).
- **`ProbeListFilter.kt`**: Memfilter daftar UID berdasarkan jenis jaringan (`All`, `Wi-Fi`, `Mobile`) dan toggle aplikasi sistem, serta mengurutkan berdasarkan penggunaan terbesar (`Usage ↓`) atau nama (`Name A–Z`, case-insensitive).

#### Presentation Layer (`presentation/`)
- **`ProbeUiState.kt`**: Menyimpan state UI (`hasUsageAccess`, `permissionRevokedAfterProbe`, `selectedWindow`, `networkFilter`, `sortOption`, `showSystemApps`, `isLoading`, `report`, `errorMessage`) serta properti turunan `filteredRows` dan `systemRowCount`.
- **`ProbeViewModel.kt`**: Mengelola alur pengecekan izin (termasuk deteksi pencabutan izin saat aplikasi kembali dari background), pemilihan rentang waktu, filter, sorting, dan eksekusi `NetworkStatsDataSource.runProbe()`.
- **`ProbeScreen.kt`**: Layar tunggal berbasis `LazyColumn` yang mencakup:
  - Header dengan badge `M1.1 Probe`.
  - Lifecycle observer (`ON_RESUME`) yang otomatis mengecek ulang izin Usage Access saat user kembali dari Settings.
  - Kartu onboarding / peringatan izin dicabut (`UsageAccessOnboardingCard`).
  - Kontrol rentang waktu (`Today`, `Last 24h`) dan tombol refresh `Probe`.
  - Kartu ringkasan total penggunaan (`TotalSummaryCard`) dan pecahan **Wi-Fi vs Mobile** (`TransportBreakdownRow`).
  - Kartu catatan/peringatan (`NoticeCard`) dan diagnostik perangkat/UID (`DiagnosticsCard`).
  - Kartu filter & sorting (`ListFilterCard`) dengan checkbox `Show system apps`.
  - Daftar per-UID (`UidProbeRowCard`) dengan badge status (`App`, `Shared`, `Special`, `Unresolved`) dan tag `System`.
- **`theme/Color.kt` & `theme/Theme.kt`**: Palet warna *soft mint green* (`#F3FBF5`, `#CDEFD9`) dan *soft yellow* (`#FFF3BA`) dengan garis tepi tegas (`BorderInk = #2B3A32`, `1.5.dp`) yang disiapkan untuk evolusi gaya *brutalism*.

---

## 5. Unit Tests

Terdapat 4 berkas unit test di `app/src/test/java/com/tellabs/networktabula/`:

1. **`BucketAggregationTest.kt`**: Memverifikasi penggabungan beberapa bucket per UID, pemertahanan UID khusus negatif (`-4`, `-5`), dan clamp byte negatif.
2. **`ByteFormatterTest.kt`**: Memverifikasi format batas satuan desimal (`0 B` hingga `GB`, termasuk input negatif).
3. **`DayBoundsTest.kt`**: Memverifikasi awal hari lokal (`Asia/Jakarta`), penanganan hari DST 23 jam (`America/New_York`), dan rentang `LAST_24_HOURS`.
4. **`ProbeListFilterTest.kt`**: Memverifikasi filter Wi-Fi/Mobile/All, penyembunyian aplikasi sistem, dan pengurutan berdasarkan penggunaan maupun nama (case-insensitive).

---

## 6. Keterbatasan & Catatan Milestone 1

Berdasarkan `README.md` dan `docs/milestone1_compatibility.md`:
- **Android 8.0–9 (API 26–28):** Karena tidak meminta `READ_PHONE_STATE`, query data seluler memakai `subscriberId = null` sehingga total Mobile bisa terbaca `0` atau tidak lengkap (UI menampilkan pemberitahuan eksplisit `Limited (API<29)`).
- **Android 11+ (API 30+):** Tanpa `QUERY_ALL_PACKAGES`, sebagian UID (layanan non-launcher, profil kerja/clone, aplikasi terhapus) akan tampil sebagai `Unresolved UID <n>` atau `Other profile / clone app` dan tidak dibuang dari total.
- **Keterlambatan Data OS:** Android melakukan flush bucket `NetworkStats` secara *lazy* (sering kali tertunda 1–2 jam), sehingga aplikasi yang baru saja dipakai mungkin belum langsung muncul.
- **Validation Gate:** `docs/milestone1_compatibility.md` berisi matriks pengujian perangkat fisik (API 26–28, 29–32, 33–35+) yang masih *pending* untuk diisi sebelum melanjutkan ke Milestone 2–5.
