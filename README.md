# LUNO AI — Evidence-Governed Crypto Market Intelligence (Android)

## Muat Turun & Pasang APK dari GitHub Actions (Download & Install Guide)

### Kenapa APK GitHub Actions sebelum ini gagal dipasang?
Masalah biasa *"App not installed"* / *"There was a problem parsing the package"* berlaku apabila:
1. Workflow menjalankan `assembleRelease` tanpa keystore tandatangan (`app-release-unsigned.apk`). Android **menolak** semua APK yang tidak ditandatangani.
2. Fail `debug.keystore` diabaikan oleh `.gitignore`, menyebabkan tetapan tandatangan gagal di GitHub Actions.
3. Fail `gradlew` / `gradle-wrapper.jar` tiada dalam repositori.

### Penyelesaian yang telah dibina dalam repositori ini:
1. **Gradle Wrapper lengkap (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar`)** sudah disertakan dan boleh dilaksanakan terus di Linux/macOS/Windows/GitHub Actions.
2. **Workflow `.github/workflows/android-apk.yml`**:
   - Memulihkan `debug.keystore` daripada `debug.keystore.base64` secara automatik (atau menjana keystore debug sah jika tiada).
   - Menjalankan ujian unit (`./gradlew testDebugUnitTest`).
   - Membina `./gradlew assembleDebug` yang **sentiasa bertandatangan sah (APK Signature Scheme v1/v2/v3)**.
   - Mengesahkan tandatangan APK menggunakan `apksigner verify --verbose` sebelum dimuat naik.
   - Memuat naik fail **`LunoAI-Installable.apk`** ke bahagian **Artifacts** (dan **Releases** jika tag `v*` ditolak).

### Cara Muat Turun di GitHub:
1. Buka tab **Actions** pada repositori GitHub anda.
2. Pilih workflow **Build & Sign Installable Android APK** (atau tekan **Run workflow**).
3. Muat turun artifact **`LunoAI-Android-Signed-APK`**, ekstrak ZIP, dan pasang **`LunoAI-Installable.apk`** terus pada telefon Android anda.
4. *(Pilihan untuk Release)* Jika anda mahu APK Release bertandatangan sendiri, tambah GitHub Secrets: `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, dan `KEY_PASSWORD`.

---

## Ciri Utama Platform (GEN8.4 / GEN9)
- **Data Pasaran Luno Sebenar**: Ticker langsung MYR/global, Buku Pesanan (`orderbook_top`), Dagangan Terkini (`trades`), serta sumber OHLCV awam dengan Pengawal Kualiti Data (`PASS` / `DEGRADED` / `STALE` / `CONFLICTED` / `INVALID` / `UNAVAILABLE`).
- **Enjin Teknikal & Kuantitatif Deterministik**: SMA, EMA, RSI(14), MACD, Bollinger Bands, ATR, OBV, VWAP, Struktur Pasaran, Pengesanan Regim, dan Skor Kualiti Setup (0–100) dengan dasar data hilang.
- **Penghalaan Dwi-Model AI (DeepSeek + Gemini)**:
  - **DeepSeek** (atau model pantas pilihan anda) sebagai enjin saringan rutin.
  - **Gemini (melalui Firebase AI Logic)** sebagai pengulas skeptikal & penyelidikan mendalam apabila syarat eskalasi dipenuhi atau apabila pengguna menekan *Analisis Mendalam*.
  - Menyokong muat naik tangkapan skrin carta menggunakan Android Photo Picker (tanpa kebenaran storan luas).
- **Laporan Standard 7-Bahagian & Label Bukti**: `[DIPERHATIKAN]`, `[DISIMPULKAN]`, `[BELUM DISAHKAN]`, `[DATA TIDAK MENCUKUPI]`.
- **Daftar Ramalan & Kalibrasi**: Rekod ramalan kekal, skor Brier/ketepatan selepas tempoh tamat.
- **Simulasi Kertas & Makmal Penyelidikan**: Ujian belakang kronologi (*walk-forward*, yuran, gelinciran, tanpa kebocoran masa depan). **Penyelidikan dan simulasi pendidikan sahaja — tiada pelaksanaan wang sebenar.**
