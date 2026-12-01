# LokerRadar

**Your Personal Job Discovery Engine** — aplikasi Android personal untuk menemukan, mengumpulkan, menganalisis, dan melacak lowongan kerja, dengan prioritas Kabupaten Jeneponto, Sulawesi Selatan.

## Status paket

Paket ini adalah **fondasi implementasi V1.0 / build awal**. Alur utama UI, database lokal, pencarian Tavily, impor Share, OCR poster/PDF, deduplikasi dasar, WorkManager, backup JSON, dan GitHub Actions sudah disiapkan. Karena lingkungan pembuat source tidak memiliki Android SDK/Gradle, status kompilasi APK belum diklaim berhasil. Jalankan workflow CI untuk menghasilkan APK dan memvalidasi kompatibilitas dependency.

## Fitur yang tersedia pada source ini

- Dashboard dan navigasi Beranda, Jelajahi, Tersimpan, Lamaran, Discovery, Pengaturan.
- Room/SQLite untuk lowongan dan log sumber.
- DataStore untuk preferensi; API key dienkripsi dengan Android Keystore AES-GCM saat disimpan.
- Tavily Search API langsung dari perangkat (tanpa backend pribadi).
- Query rotation untuk variasi istilah dan lokasi; default empat kueri per siklus.
- Klasifikasi dasar kategori, lokasi, gaji, persyaratan, deadline, serta indikator lowongan mencurigakan.
- Deduplikasi dasar berdasarkan fingerprint judul/lokasi; sumber tambahan digabungkan.
- Android Share Intent untuk menerima teks/konten yang dibagikan.
- OCR gambar poster dan OCR sampai enam halaman PDF pertama.
- WorkManager dengan koneksi internet sebagai syarat; interval default enam jam.
- Status lamaran pribadi, simpan lowongan, backup/restore JSON.
- Log pencarian dan status sumber.
- GitHub Actions untuk unit test, lint, build APK debug, dan unggah artifact.

## Persiapan API pencarian gratis

1. Buat akun Tavily dan dapatkan API key dari dashboard resminya: https://app.tavily.com/
2. Paket gratis Tavily yang tercantum di halaman harga saat spesifikasi dibuat menyediakan 1.000 API credits per bulan tanpa kartu kredit. Kuota dapat berubah mengikuti kebijakan penyedia.
3. Buka LokerRadar → Pengaturan → Mesin pencarian web → masukkan API key.
4. Key disimpan terenkripsi di perangkat. Karena koneksi dilakukan langsung dari aplikasi Android, pemilik perangkat atau pihak yang berhasil memodifikasi/menganalisis APK masih mungkin mengekstraknya. Jangan membagikan key dan pantau kuotanya.

Referensi: https://www.tavily.com/pricing dan https://docs.tavily.com/

## Batas kuota yang disarankan

- Default: 4 kueri per pemindaian, setiap 6 jam.
- Dengan jadwal ideal 4 kali sehari, sekitar 480 kueri per 30 hari (belum termasuk pencarian manual). Pemakaian kredit aktual mengikuti ketentuan endpoint dan dashboard Tavily.
- Search API tidak menjamin menemukan semua lowongan atau seluruh konten media sosial. Konten login-only, privat, grup tertutup, Stories, CAPTCHA, dan sumber yang membatasi akses tidak diterobos.

## Build APK melalui GitHub Actions (direkomendasikan)

1. Buat repository GitHub kosong bernama `LokerRadar`.
2. Upload/push semua isi folder ini ke branch `main`.
3. Buka tab **Actions** pada repository.
4. Pilih workflow **Android Build & Checks** lalu jalankan **Run workflow** (workflow juga otomatis berjalan pada push ke `main`).
5. Tunggu sampai job berstatus hijau.
6. Buka hasil run → **Artifacts** → unduh `LokerRadar-debug-apk`.
7. Ekstrak ZIP artifact dan instal `app-debug.apk` pada Android.

APK dari workflow adalah **debug APK**, bukan APK Play Store yang ditandatangani dengan release keystore.

## Build dari Termux

Syarat: JDK 17, Android SDK platform 36 + Build Tools 36.0.0, dan koneksi untuk mengunduh dependency Gradle/Maven. Android SDK tidak otomatis disediakan oleh Gradle.

```bash
pkg update -y
pkg install -y git openjdk-17 curl unzip zip

# Masuk ke folder repository yang sudah di-clone
cd ~/LokerRadar

# Atur Android SDK sesuai lokasi instalasi pada perangkat
export JAVA_HOME="$PREFIX/opt/openjdk"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"

chmod +x ./gradlew
./gradlew --version
./gradlew clean testDebugUnitTest lintDebug assembleDebug
```

Jika Android SDK berada di lokasi lain, sesuaikan `ANDROID_HOME`. Script `gradlew` pada paket ini adalah bootstrap ringan tanpa wrapper JAR; ia menggunakan Gradle 8.13 yang terpasang, atau mengunduh distribusi Gradle 8.13 resmi ke cache Gradle.

## Struktur

```text
LokerRadar/
├── app/src/main/java/id/enzy/lokerradar/
│   ├── data/         # Room, preferences, backup
│   ├── search/       # Tavily adapter, query generator, analyzer
│   ├── worker/       # WorkManager dan notifikasi
│   ├── util/         # OCR gambar dan PDF
│   └── MainActivity.kt
├── app/src/test/     # Unit tests
├── .github/workflows/android.yml
├── docs/
└── README.md
```

## Catatan pengembangan lanjutan

- Analisis saat ini berbasis aturan/keyword, bukan AI classifier; semua field yang tidak ditemukan tetap `Tidak dicantumkan`.
- Status aktif/ditutup belum diverifikasi otomatis dengan membuka ulang setiap halaman sumber.
- Dukungan media sosial saat ini melalui indeks hasil pencarian publik dan Android Share, bukan API privat atau scraper yang melewati pembatasan.
- Radius saat ini menjadi petunjuk pada kueri pencarian, belum merupakan filter jarak geospasial akurat. Lokasi manual adalah sumber utama.
- Impor PDF menggunakan OCR pada maksimal enam halaman awal; PDF teks tidak diekstrak sebagai teks native pada build awal ini.
- Backup lokal tidak menyertakan API key.
- Tidak ada pengiriman otomatis lamaran, upload data pribadi, login, Firebase, VPS, atau backend pribadi.
# LokerRadar
