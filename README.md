# SIKULI UMRI Mobile

Aplikasi Android untuk membantu mahasiswa UMRI melihat informasi akademik dari portal SIKULI UMRI: `https://sikuli.umri.ac.id`.

Aplikasi mengambil data dari halaman web SIKULI, bukan dari API publik. Perubahan pada portal dapat memengaruhi login, pembacaan data, atau pengumpulan tugas.
## Download & Instalasi (Android)

Unduh APK versi terbaru dari bagian **Releases** pada repository ini jika sudah tersedia.

**Cara memasang:**
## Download & Instalasi (Android)

👉 **[Download SIKULI UMRI Mobile v1.0 (APK)](https://github.com/BoyValen/Aplikasi-Android-SIKULI-UMRI/raw/main/android/app/release/app-release.apk)**

*Cara memasang:*
1. Klik link **Download** di atas untuk langsung mengunduh file `app-release.apk`.
2. Buka file yang sudah terunduh di HP Android Anda.
3. Jika muncul peringatan keamanan, aktifkan izin *Izinkan dari sumber ini* (*Install unknown apps*), lalu tekan *Instal*.

## Spek minimum untuk memasang dan membuka aplikasi

- **Android 7.0 (API 24) atau lebih baru.** Ini mengikuti nilai `minSdk` proyek.
- **Koneksi internet** untuk login dan mengambil data terbaru.
- **Akun SIKULI UMRI yang valid** untuk melihat data akun.
- **Ruang penyimpanan yang cukup** untuk APK dan cache aplikasi. Kebutuhan RAM dan ukuran penyimpanan minimum khusus belum diukur atau ditetapkan.
- Pada Android 13 atau lebih baru, izinkan notifikasi jika ingin menerima pemberitahuan.

Source code di repo ini tidak otomatis menyediakan file APK. Jika APK belum tersedia pada bagian **Releases**, buat APK sendiri mengikuti panduan di bawah. APK `debug` ditujukan untuk uji coba, bukan rilis resmi Play Store.

## Fungsi aplikasi

- **Jadwal:** melihat jadwal kuliah dan memilih semester.
- **Presensi:** melihat status pertemuan dan melakukan aksi presensi jika sesi portal masih tersedia.
- **Tugas:** melihat tugas, status, dan tenggat.
- **Materi:** melihat materi atau aktivitas perkuliahan yang berhasil dibaca dari portal.
- **Nilai:** melihat nilai yang tersedia di portal.
- **Penyegaran dan cache:** tombol muat ulang mengambil data terbaru; data yang sudah tersimpan lokal dapat ditampilkan saat jaringan tidak tersedia.
- **Notifikasi:** pemberitahuan presensi terbuka, tugas, dan tenggat. Interval sinkronisasi dapat diatur di Pengaturan; Android dapat menunda pekerjaan latar belakang.

## Tutorial login dan memakai aplikasi

1. Pasang dan buka aplikasi.
2. Pada halaman login, masukkan NIM dan kata sandi akun SIKULI UMRI, lalu tekan **Login**.
3. Setelah berhasil, buka menu Jadwal, Presensi, Tugas, Materi, atau Nilai.
4. Tekan tombol muat ulang untuk mengambil data terbaru.
5. Izinkan notifikasi bila diminta. Atur jenis notifikasi, interval sinkronisasi, dan peringatan tenggat dari menu Pengaturan.
6. Untuk mengumpulkan tugas, buka tugas yang memiliki formulir pengumpulan, pilih berkas yang didukung (maksimal 5 MiB), lalu unggah. Periksa kembali statusnya di portal SIKULI.

Masukkan kredensial hanya di aplikasi. Jangan membagikan kata sandi, NIM, tangkapan layar akun, atau log aplikasi yang mungkin memuat data pribadi. Kredensial disimpan di perangkat menggunakan AndroidX EncryptedSharedPreferences.

## Membuat dan memasang APK dari source

### Yang diperlukan di komputer

- Android Studio.
- JDK 17 atau JDK yang kompatibel dengan Android Gradle Plugin 8.7.3.
- Android SDK Platform 34.
- Koneksi internet untuk mengunduh Gradle dan dependensi.

### Cara build melalui Android Studio

1. Clone repository ini, lalu buka folder proyek hasil clone.
2. Di Android Studio, pilih **Open**, lalu buka folder `android`.
3. Tunggu **Gradle Sync** selesai. Jika diminta, pasang Android SDK Platform 34 melalui **Tools > SDK Manager**.
4. Pilih konfigurasi `app` dan tekan **Run** untuk memasang aplikasi di emulator atau ponsel yang terhubung.
5. Untuk membuat APK, pilih **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

### Cara build melalui PowerShell

Jalankan dari folder utama hasil clone:

```powershell
Set-Location .\SIKULI-UMRI\android
.\gradlew.bat assembleDebug
```

APK hasil build berada di:

```text
SIKULI-UMRI/android/app/build/outputs/apk/debug/app-debug.apk
```

Salin APK ke ponsel, buka file tersebut, lalu ikuti konfirmasi Android. Jika Android meminta izin memasang aplikasi dari sumber tersebut, pastikan APK berasal dari repo atau rilis yang Anda percaya.

### Versi teknologi proyek

- Kotlin 1.9.24
- Android Gradle Plugin 8.7.3
- Gradle Wrapper 8.9
- `compileSdk` 34, `targetSdk` 34, dan `minSdk` 24
- AndroidX, Material Components, ViewModel, LiveData, WorkManager, Room, OkHttp, dan Jsoup

## Batasan dan bantuan

- Data dibaca dari HTML portal SIKULI. Jika portal mengubah halaman atau proses login, parser aplikasi mungkin perlu diperbarui.
- Sinkronisasi latar belakang bergantung pada internet dan kebijakan baterai Android; waktu notifikasi tidak selalu persis sesuai interval.
- Jika login gagal, pastikan portal dapat dibuka di browser dan kredensial benar. Jika data kosong, coba muat ulang dan periksa koneksi.
- Repo ini belum menyertakan file `LICENSE`. Visibilitas publik tidak otomatis memberi izin penggunaan ulang kode.
