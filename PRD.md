# PRD — Riz Pdf (Android)

Aplikasi PDF only, ringan, Material You. Fitur: baca PDF (dengan mode baca), recent + ingat halaman terakhir, image to PDF, PDF to images, buat PDF dari teks/gambar.

Nama aplikasi: **Riz Pdf**. Package: `com.rizpdf.app`.

---

## 0. Aturan untuk AI Agent (WAJIB)

1. Kode tanpa comment sama sekali. Nama variabel/fungsi natural dan jelas.
2. Minimal kode: YAGNI, reuse, one-liner kalau tetap terbaca. Jangan bikin abstraksi/interface/layer kalau cuma dipakai satu tempat.
3. Minimal dependency. Dilarang nambah library di luar daftar section 3 tanpa alasan kuat.
4. Kerjakan berurutan sesuai milestone (section 9). Tiap milestone harus bisa build dan jalan sebelum lanjut.
5. Semua "Pitfall" di PRD ini hasil riset. Wajib diikuti, jangan diganti pendekatan lain.
6. Jangan menambah fitur di luar scope (section 10).
7. Teks UI bahasa Indonesia.

---

## 1. Tujuan & Prinsip

- Ukuran APK target: **< 3 MB** (release, arm64-v8a).
- Tanpa permission storage, tanpa internet, tanpa analytics, tanpa iklan.
- Cepat buka, hemat RAM, aman buat PDF ratusan halaman.
- UI mengikuti Material 3 dengan dynamic color (Material You).

## 2. Keputusan Teknis Utama (hasil riset)

| Area | Keputusan | Alasan |
|---|---|---|
| Render PDF | `android.graphics.pdf.PdfRenderer` (bawaan Android) | Nol dependency, nol native lib, otomatis aman untuk device 16 KB page size. Library pihak ketiga (PdfiumAndroid / AndroidPdfViewer) bergantung native lib ~16 MB dan banyak fork yang baru belakangan di-patch buat 16 KB page size, rawan crash dan bikin APK bengkak. |
| Buat PDF | `android.graphics.pdf.PdfDocument` (bawaan) | Cukup untuk teks + gambar, tanpa dependency |
| UI | Jetpack Compose + Material3 **stable** | Material3 1.4.0 stable per Nov 2026. 1.5.0 masih RC, jangan dipakai. |
| Jetpack `androidx.pdf` | **Tidak dipakai di v1** | Masih beta (1.0.0-beta01, Agu 2026) dan UI viewer-nya bawaan, susah dikustom buat mode baca. Opsi evaluasi v2 untuk search/seleksi teks. |
| Penyimpanan data | DataStore Preferences + JSON (kotlinx.serialization) | Cuma list recent + setting, Room berlebihan |
| Navigasi | State-based sederhana (sealed class screen) | YAGNI, tanpa navigation-compose |
| Akses file | SAF (`OpenDocument`, `CreateDocument`), Photo Picker, MediaStore | Tanpa permission storage |

SDK: `minSdk 29`, `targetSdk` dan `compileSdk` mengikuti versi stabil terbaru yang disyaratkan Compose BOM yang dipakai (cek kompatibilitas AGP, jangan asal hardcode). Alasan minSdk 29: MediaStore tanpa permission, dynamic color tersedia mulai API 31 jadi **wajib ada fallback skema warna statis** untuk API 29-30.

## 3. Dependency (final)

- Compose BOM terbaru yang stabil: `ui`, `foundation`, `material3`, `ui-tooling-preview` (debug only: `ui-tooling`)
- `androidx.activity:activity-compose`
- `androidx.lifecycle:lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`
- `androidx.datastore:datastore-preferences`
- `org.jetbrains.kotlinx:kotlinx-serialization-json` (+ plugin)
- `org.jetbrains.kotlinx:kotlinx-coroutines-android`

Dilarang: `material-icons-extended` (besar). Pakai vector drawable sendiri untuk ikon yang perlu, atau `material-icons-core` seperlunya. Dilarang Glide/Coil (gambar dirender manual dari bitmap).

Build release: `minifyEnabled true`, `shrinkResources true`, `abiFilters "arm64-v8a"` (opsional tambah `x86_64` untuk emulator di build debug saja), R8 full mode.

## 4. Struktur Aplikasi

Satu module `app`. Package:

```
com.rizpdf.app
├─ MainActivity.kt
├─ ui/            (theme, komponen kecil dipakai ulang)
├─ home/          (recent + tombol buka)
├─ reader/        (viewer, mode baca, PdfPageSource)
├─ imagetopdf/
├─ pdftoimages/
├─ create/        (editor blok + exporter)
└─ data/          (RecentStore, SettingsStore)
```

Navigasi bawah (NavigationBar): **Beranda**, **Alat**. Layar Alat berisi 3 kartu: Gambar ke PDF, PDF ke Gambar, Buat PDF. Reader fullscreen terpisah (tanpa bottom bar).

---

## 5. Fitur

### 5.1 Beranda & Recent PDF

- Tombol utama "Buka PDF" (FAB extended) → `ActivityResultContracts.OpenDocument` mime `application/pdf`.
- Daftar recent (maks 50, urut terakhir dibuka): thumbnail halaman 1, nama file, "Hal. X dari Y", progress bar tipis, waktu terakhir dibuka.
- Aksi per item: buka, hapus dari recent (swipe atau menu), bagikan.
- Empty state sederhana.
- Data per entri: `uri`, `nama`, `jumlahHalaman`, `halamanTerakhir`, `offsetHalaman` (0f..1f), `terakhirDibuka`, `bisaDibukaUlang`.
- Thumbnail: render halaman 1 ukuran kecil (lebar ~256px) sekali, simpan PNG/WebP di `filesDir/thumbs/<hash uri>.png`. Dibuat di background, tampilkan placeholder dulu. Hapus file thumb saat entri dihapus.
- Dari intent `ACTION_VIEW` (buka dari file manager/WA/Drive) pdf harus bisa dibuka dan masuk recent.

**Pitfall:**
- Setelah pilih file, panggil `takePersistableUriPermission(READ)` dalam try/catch. Dari `ACTION_VIEW` sering izinnya cuma sementara dan `SecurityException`. Kalau gagal persist: tetap buka, tapi set `bisaDibukaUlang = false` dan salin file ke `cacheDir`? **Tidak**, cukup tandai dan saat dibuka ulang gagal tampilkan "File tidak bisa dibuka lagi, buka manual lewat Buka PDF" lalu tawarkan hapus dari recent.
- Batas persisted URI permission sistem terbatas. Saat entri dihapus dari recent atau melewati 50, panggil `releasePersistableUriPermission`.
- Saat membuka dari recent, selalu bungkus dengan try/catch (file dihapus/dipindah, izin dicabut). Jangan crash.
- Identitas entri = string URI. Kalau URI yang sama dibuka lagi, update entri (jangan duplikat).

### 5.2 Pembaca PDF

**Tampilan:**
- Scroll vertikal kontinu (`LazyColumn`, key = nomor halaman). Opsi mode horizontal per halaman (`HorizontalPager`) di setting reader.
- Pinch-zoom 1x–3x dan double tap zoom. Saat gesture selesai, render ulang halaman pada skala baru supaya tajam.
- Indikator "12 / 240" + slider/fast-scroll untuk lompat, dan dialog "Ke halaman…".
- Tap area tengah = tampil/sembunyi bar atas (judul, tombol mode baca, bagikan) dan bar bawah (slider halaman).
- Bar disembunyikan otomatis saat mulai scroll.

**Mode Baca (anti ganggu):**
- Tema halaman: **Normal**, **Sepia**, **Gelap** (invert), **Hitam AMOLED** (invert + kontras). Diterapkan lewat `ColorFilter`/`ColorMatrix` pada gambar halaman, jadi **tanpa render ulang**.
- Sakelar "Pertahankan warna gambar" pada tema gelap: tidak diwujudkan di v1 (YAGNI), cukup invert seluruh halaman.
- Slider kecerahan layar khusus reader (`window.attributes.screenBrightness`), kembalikan ke `BRIGHTNESS_OVERRIDE_NONE` saat keluar reader.
- Fullscreen immersive (sembunyikan status bar + nav bar) via `WindowInsetsControllerCompat`, muncul sementara dengan swipe dari tepi.
- Layar tetap menyala selama reader terbuka (`FLAG_KEEP_SCREEN_ON`), dilepas saat keluar.
- Pilihan tema dan kecerahan diingat (DataStore).
- Opsi kunci orientasi tidak ada di v1.

**Ingat halaman terakhir:**
- Simpan `halamanTerakhir` dan `offsetHalaman` ke recent: debounce ~500 ms saat scroll berhenti, dan **wajib** saat `onPause`/`onStop` dan saat keluar reader.
- Saat buka ulang: pulihkan ke halaman + offset. Kalau `halamanTerakhir >= jumlahHalaman` (file berubah), clamp ke halaman terakhir.
- Tampilkan snackbar singkat "Lanjut dari halaman X" saat dipulihkan.

**Pitfall render (WAJIB):**
1. `PdfRenderer` hanya boleh **satu halaman terbuka dalam satu waktu**. Bungkus dalam kelas `PdfPageSource` dengan satu `Mutex`; seluruh `openPage → render → close` dilakukan di dalam `withLock`. Dilarang akses `PdfRenderer` dari beberapa coroutine tanpa lock. `close()` page di `finally`.
2. Render **selalu di background** (`Dispatchers.Default`), tidak boleh di main thread.
3. `Bitmap` ARGB_8888 harus diisi putih (`eraseColor(Color.WHITE)`) sebelum `page.render`. Kalau tidak, hasil transparan jadi hitam.
4. Ukuran bitmap = lebar layar (px) × skala zoom, tinggi mengikuti rasio halaman. Batasi total piksel (mis. maks ~8 juta piksel) dan sisi terpanjang (maks 4096). Halaman berukuran raksasa harus di-downscale, jangan OOM.
5. Cache bitmap pakai `LruCache` berukuran sekitar 1/8 `Runtime.maxMemory()`, dihitung berdasarkan `byteCount`. Prefetch halaman ±1 dari yang terlihat. Batalkan job render halaman yang sudah keluar layar.
6. Tinggi placeholder halaman memakai rasio asli. Hitung ukuran semua halaman sekali di background (`openPage` ambil width/height lalu langsung `close`), simpan di memori. Halaman yang ukurannya belum diketahui pakai rasio halaman 1. **Pemulihan posisi terakhir harus menunggu ukuran halaman selesai dihitung** (tampilkan loading singkat), kalau tidak posisi scroll meloncat.
7. `PdfRenderer` butuh `ParcelFileDescriptor` yang **seekable**. Buka dengan `contentResolver.openFileDescriptor(uri, "r")`. Kalau melempar exception atau tidak seekable (sumber streaming), fallback: salin ke `cacheDir` lalu buka dari file, hapus cache saat reader ditutup.
8. PDF berpassword melempar `SecurityException`; PDF rusak melempar `IOException`. Keduanya tampilkan layar error ramah ("PDF terkunci/tidak didukung" atau "File rusak") dengan tombol kembali. **Tidak ada fitur input password di v1.**
9. `PdfRenderer` dan `ParcelFileDescriptor` ditutup saat ViewModel `onCleared`. Jangan bocor.
10. State reader (halaman, offset, zoom, tema) disimpan di `ViewModel` agar tahan rotasi layar. Aplikasi ikut edge-to-edge (target SDK 35 memaksa), jadi padding insets harus benar di semua bar.

### 5.3 Gambar ke PDF

Alur:
1. Pilih banyak gambar: `PickMultipleVisualMedia` (Photo Picker, tanpa permission).
2. Layar daftar thumbnail yang bisa diurutkan (tombol naik/turun per item) dan dihapus. Tombol "Tambah lagi".
3. Opsi: ukuran halaman (**A4**, **Sesuai gambar**), margin (Tanpa / Kecil / Sedang), kualitas (Normal / Tinggi).
4. Tombol "Buat PDF" → `CreateDocument("application/pdf")` dengan nama default `gambar_YYYYMMDD_HHmm.pdf`.
5. Progress per gambar, tombol batal. Selesai: snackbar dengan aksi **Buka** (langsung ke reader) dan **Bagikan**.

**Pitfall:**
- Decode gambar **satu per satu**, jangan semua sekaligus. Satu bitmap didecode → digambar ke page → `recycle()` → lanjut.
- Pakai `ImageDecoder` (`setTargetSize`/`setTargetSampleSize`) untuk downscale saat decode. Batas sisi: Normal ~1654×2339 (A4 ±200 dpi), Tinggi ~2480×3508 (±300 dpi). `PdfDocument` bawaan tidak mengompres gambar agresif, file hasil bisa besar, makanya downscale ini wajib.
- Orientasi EXIF: uji dengan foto portrait dari kamera. Hasil di PDF harus tegak. Kalau ada yang miring, koreksi dengan matrix rotasi dari `ExifInterface` (tambah `androidx.exifinterface` hanya jika benar-benar terbukti perlu).
- Mode A4: ukuran halaman 595×842 pt, gambar di-fit center dengan menjaga rasio. Mode "Sesuai gambar": ukuran page = ukuran gambar (dalam pt, sisi terpanjang dibatasi).
- Tulis ke `OutputStream` hasil `contentResolver.openOutputStream(uri)` di `Dispatchers.IO`, pakai `use {}`. `PdfDocument.close()` di `finally`. Bila gagal/dibatalkan, hapus file setengah jadi (`DocumentsContract.deleteDocument`).
- Gambar yang gagal didecode (format tidak didukung): lewati, lanjut, lalu beri tahu "N gambar dilewati".

### 5.4 PDF ke Gambar

Alur:
1. Pilih PDF (dari recent, atau `OpenDocument`) atau dari tombol di reader ("Simpan sebagai gambar").
2. Pilih halaman: Semua / Rentang (dari–sampai) / Halaman ini (jika dari reader).
3. Opsi: format **PNG** atau **JPEG** (slider kualitas 60–100, default 90), resolusi **Normal (150 dpi)** / **Tinggi (300 dpi)**.
4. Simpan ke `Pictures/Riz Pdf/<nama pdf>/` lewat **MediaStore** (`RELATIVE_PATH`, `IS_PENDING = 1` saat menulis lalu set 0). Tanpa permission storage.
5. Progress per halaman, tombol batal. Selesai: snackbar "N gambar tersimpan" + aksi **Bagikan** (`ACTION_SEND_MULTIPLE`).

**Pitfall:**
- Piksel = ukuran halaman (pt) × dpi/72. Batasi sisi terpanjang maks 8192 dan total piksel agar tidak OOM. Halaman yang melebihi batas di-downscale, dan ditampilkan peringatan.
- Pakai **satu** bitmap yang dipakai ulang jika ukuran halaman sama, atau `recycle()` tiap halaman. Putihkan background sebelum render. Untuk JPEG wajib background putih (JPEG tidak punya alpha).
- Render lewat `PdfPageSource` yang sama dengan reader (Mutex), jangan buat renderer kedua untuk file yang sama.
- Nama file: `<nama>_halaman_001.png` (zero-padded sesuai jumlah digit total halaman). Sanitasi karakter ilegal pada nama folder.
- Insert MediaStore gagal di tengah: hapus entri yang sudah dibuat untuk halaman itu, lanjut/hentikan dengan pesan jelas.

### 5.5 Buat PDF (versi lite)

Editor dokumen berbasis **blok** sederhana (bukan rich text penuh).

Jenis blok: **Judul**, **Sub-judul**, **Paragraf**, **Poin (bullet)**, **Gambar**.
Per blok: rata kiri/tengah/kanan; untuk teks: **tebal** dan *miring* satu gaya per blok (bukan per kata, YAGNI).
Pengaturan dokumen: ukuran kertas (A4 / Letter), margin, ukuran font dasar (kecil/sedang/besar).

UI: daftar blok di `LazyColumn`, tiap blok `TextField` biasa, tombol tambah blok di bawah, tombol hapus/naik/turun per blok. Gambar via Photo Picker.

Ekspor: tombol "Simpan PDF" → `CreateDocument`. Setelah selesai: Buka / Bagikan.

Draft: simpan otomatis sebagai JSON di file internal (satu draft saja, debounce), pulihkan saat aplikasi dibuka lagi. Tombol "Dokumen baru" mengosongkan draft setelah konfirmasi.

**Pitfall (pagination teks):**
- `PdfDocument` tidak punya layout otomatis. Pakai `StaticLayout` per blok dengan lebar = lebar halaman − margin kiri/kanan.
- Algoritma: jaga `yBerjalan`. Untuk tiap blok, hitung `StaticLayout`. Jika tinggi blok muat di sisa halaman, gambar utuh. Jika tidak, pecah per baris: gunakan `layout.getLineForVertical` untuk menentukan baris terakhir yang muat, gambar potongan itu dengan `canvas.translate`/`clipRect`, `finishPage`, mulai halaman baru dengan sisa baris. Pastikan **tidak ada baris terpotong setengah** dan **tidak ada loop tak berujung** bila satu baris lebih tinggi dari halaman (paksa tetap digambar).
- Gambar yang lebih tinggi dari sisa halaman: pindah ke halaman baru; kalau masih lebih tinggi dari satu halaman, skala turun hingga muat.
- Font: hanya font sistem (Roboto). Karakter yang tidak didukung (emoji dll) mungkin tampil kotak, tidak perlu ditangani di v1.
- `finishPage` harus dipanggil untuk setiap `startPage`; `PdfDocument.close()` di `finally`.
- Dokumen kosong (tanpa teks sama sekali): tolak ekspor dengan pesan "Dokumen masih kosong".

---

## 6. UI/UX

- Material 3 + **dynamic color** (`dynamicLightColorScheme`/`dynamicDarkColorScheme`) jika API ≥ 31, selain itu skema statis hardcode (terang & gelap). Ikuti mode terang/gelap sistem.
- Komponen standar M3 saja: `Scaffold`, `NavigationBar`, `LargeTopAppBar` di Beranda, `ExtendedFloatingActionButton`, `Card`, `FilterChip`/`SegmentedButton` untuk opsi, `Snackbar`.
- Bentuk membulat besar khas Material You. Animasi bawaan M3 saja, tanpa library animasi tambahan.
- Reader memakai latar yang mengikuti tema mode baca (bukan tema sistem) supaya nyaman dibaca.
- Predictive back: `android:enableOnBackInvokedCallback="true"` dan pastikan back dari reader menyimpan posisi dulu.
- Ikon aplikasi: adaptive icon dengan monochrome layer (themed icon).

## 7. Manifest & Permission

- **Tanpa permission** (tidak ada `READ/WRITE_EXTERNAL_STORAGE`, tidak ada `INTERNET`).
- `MainActivity` `exported`, `launchMode="singleTask"`, dengan intent-filter:
  - `ACTION_VIEW` + `CATEGORY_DEFAULT` + `CATEGORY_BROWSABLE`, mime `application/pdf`, scheme `content` dan `file`.
- Tangani `onNewIntent` agar PDF baru dari luar membuka reader tanpa menumpuk activity.
- `android:allowBackup="false"` (draft & recent tidak perlu di-backup, dan menghindari crash restore URI usang).

## 8. Non-Functional

- Cold start < 1 detik di Poco M7 Pro 5G. Tidak ada pekerjaan berat di `Application.onCreate`.
- Reader tetap mulus (tanpa jank terlihat) pada PDF 500+ halaman dan PDF scan berukuran besar.
- Tidak ada crash saat: rotasi, ganti tema sistem, low memory, file dihapus saat dibuka, proses di-kill lalu dibuka lagi.
- Semua operasi file/render di luar main thread.
- Tidak ada memory leak bitmap/renderer/descriptor (ditutup di `onCleared`/`finally`).

## 9. Milestone (urutan eksekusi)

1. **Fondasi**: project, tema M3 + dynamic color fallback, nav Beranda/Alat, build release bisa jalan.
2. **Reader inti**: `PdfPageSource` (Mutex, cache, ukuran halaman), buka PDF via SAF, scroll kontinu, zoom, error PDF rusak/terkunci.
3. **Recent + ingat halaman**: `RecentStore`, thumbnail, persist URI, pulihkan halaman+offset, intent `ACTION_VIEW`.
4. **Mode baca**: tema Normal/Sepia/Gelap/AMOLED, kecerahan, immersive, keep screen on, indikator & lompat halaman.
5. **PDF ke Gambar**.
6. **Gambar ke PDF**.
7. **Buat PDF**.
8. **Polish**: optimasi ukuran APK (R8), pengujian matriks section 11, perbaikan bug.

## 10. Di Luar Scope (jangan dikerjakan)

Edit isi PDF yang sudah ada, anotasi/highlight, cari teks & seleksi teks, OCR, form PDF, merge/split, kompres PDF, password (buka/kunci), cloud sync, akun, iklan, analytics, widget, tablet layout khusus, bahasa selain Indonesia.

## 11. Matriks Pengujian (wajib lulus sebelum selesai)

**Reader**
- PDF 1 halaman, PDF 500+ halaman, PDF scan (gambar besar), PDF ukuran halaman campur, PDF halaman berotasi, halaman ukuran raksasa.
- PDF berpassword → layar error, tidak crash. File korup → layar error, tidak crash.
- Buka dari: tombol Buka PDF, recent, intent VIEW (file manager, WhatsApp, Drive).
- Tutup di halaman 123 → buka ulang → kembali ke halaman 123 dan posisi yang sama. Setelah kill proses juga sama.
- Rotasi layar saat zoom/di tengah dokumen: posisi tidak hilang.
- File dihapus lalu dibuka dari recent → pesan jelas, bisa hapus entri.
- Setiap tema mode baca terlihat benar; kecerahan kembali normal setelah keluar reader.
- Mode gelap sistem + dynamic color aktif dan nonaktif (API < 31 fallback).

**Gambar ke PDF**
- 1 gambar, 30+ gambar, foto kamera portrait (EXIF), gambar PNG transparan (background jadi putih), gambar rusak (dilewati).
- Batalkan di tengah → tidak ada file setengah jadi.
- Hasil terbuka normal di reader dan di aplikasi PDF lain.

**PDF ke Gambar**
- Semua halaman, rentang, satu halaman. PNG & JPEG. 150 & 300 dpi. PDF berhalaman raksasa tidak OOM.
- File muncul di Galeri di folder yang benar; nama terurut.

**Buat PDF**
- Teks sangat panjang (puluhan halaman) tanpa baris terpotong dan tanpa loop tak berujung.
- Gambar lebih tinggi dari halaman. Dokumen kosong ditolak. Draft pulih setelah aplikasi ditutup.

**Umum**
- Ukuran APK release < 3 MB. Tidak ada permission di manifest. Tidak ada warning lint kritikal.

## 12. Definition of Done

Semua fitur section 5 berfungsi sesuai spesifikasi, matriks section 11 lulus, APK release ter-sign dan bisa dipasang di Poco M7 Pro 5G, tidak ada TODO/comment tersisa di kode.

---

## 13. CI/CD (GitHub Actions) & Release Signing

Build APK lewat GitHub Actions. Agent wajib membuat dua workflow dan konfigurasi signing di bawah.

### 13.1 Workflow debug — `.github/workflows/build-debug.yml`

```yaml
name: Build Debug
on:
  push:
    branches: [main]
  workflow_dispatch:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - uses: gradle/actions/setup-gradle@v4
      - run: chmod +x gradlew
      - run: ./gradlew assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: riz-pdf-debug
          path: app/build/outputs/apk/debug/*.apk
```

### 13.2 Workflow release — `.github/workflows/build-release.yml`

```yaml
name: Build Release
on:
  workflow_dispatch:
  push:
    tags: ["v*"]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - uses: gradle/actions/setup-gradle@v4
      - run: chmod +x gradlew
      - run: echo "${{ secrets.KEYSTORE_BASE64 }}" | base64 -d > "$RUNNER_TEMP/release.jks"
      - run: ./gradlew assembleRelease
        env:
          KEYSTORE_PATH: ${{ runner.temp }}/release.jks
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${{ secrets.KEY_PASSWORD }}
      - uses: actions/upload-artifact@v4
        with:
          name: riz-pdf-release
          path: app/build/outputs/apk/release/*.apk
```

Jika versi action di atas sudah usang saat eksekusi, pakai major version stabil terbaru, jangan pakai `@master`/`@main`.

### 13.3 Signing di `app/build.gradle.kts`

- Buat `signingConfigs.release` yang membaca `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` dari environment variable.
- `buildTypes.release` memakai signing config tersebut **hanya jika** `KEYSTORE_PATH` ada. Kalau tidak ada (build lokal tanpa keystore), tetap bisa build dan hasilnya unsigned, tidak boleh error.
- Dilarang hardcode password/alias di repo.

### 13.4 Secrets (diisi manual oleh user di GitHub → Settings → Secrets and variables → Actions)

| Secret | Isi |
|---|---|
| `KEYSTORE_BASE64` | isi file `release.jks` yang sudah di-base64 (satu baris) |
| `KEYSTORE_PASSWORD` | password keystore |
| `KEY_ALIAS` | alias key |
| `KEY_PASSWORD` | password key |

Keystore dibuat oleh user sendiri, bukan oleh agent:

```
keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias rizpdf
base64 -w0 release.jks
```

### 13.5 Aturan

- `release.jks`, `*.jks`, `*.keystore`, `local.properties` masuk `.gitignore`. Jangan pernah di-commit.
- `gradlew`, `gradlew.bat`, dan folder `gradle/wrapper/` wajib ikut di-commit.
- **Keystore yang sama harus dipakai terus.** Kalau hilang atau diganti, APK baru tidak bisa meng-update APK lama yang sudah terpasang (harus uninstall dulu).
- Naikkan `versionCode` setiap rilis agar bisa update di atas versi lama.
- Pengecekan ukuran: step tambahan di workflow release boleh gagal jika APK release > 3 MB (cukup `stat` file dan bandingkan). Opsional, jangan menambah dependency untuk ini.
- Tambahkan milestone 9 di section 9: **CI**: kedua workflow berjalan hijau, APK release ter-sign terpasang di Poco M7 Pro 5G.
