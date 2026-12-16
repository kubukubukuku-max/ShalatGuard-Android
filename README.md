# ShalatGuard (v1.1.0)

Aplikasi Android native (`com.kubukubukuku.shalatguard`) berbasis Kotlin, Jetpack Compose (Material 3), dan Gradle Kotlin DSL yang otomatis memblokir layar HP/tablet saat masuk waktu shalat agar pengguna fokus beribadah — **aman dan kompatibel dengan aplikasi mobile banking**.

## Fitur Utama

- **Perhitungan Jadwal Shalat Offline (Standar Kemenag RI)**
  - Parameter astronomi resmi Kemenag RI: **Subuh 20°**, **Isya 18°**, **Ashar Syafi'i**, serta koreksi **ihtiyat +2 menit** untuk Subuh, Dzuhur, Ashar, Maghrib, dan Isya.
  - Menggunakan lokasi GPS perangkat dengan fallback default **Pasar Minggu, Jakarta Selatan** (`-6.2846, 106.8414`).
  - Konfigurasi fleksibel jeda sebelum azan (default `1 menit`) dan durasi blokir (default `15 menit`) per waktu shalat.
- **Jadwal Khusus Hari Jumat (Jumatan)**
  - Mengganti jadwal Dzuhur setiap hari Jumat menjadi **Shalat Jumat** dengan jeda & durasi khusus (default `10 menit` sebelum azan, durasi blokir `45 menit`).
- **Auto Do Not Disturb (Jangan Ganggu Otomatis)**
  - Saat waktu shalat dimulai, notifikasi otomatis disenyapkan (`INTERRUPTION_FILTER_ALARMS`) agar alarm pagi tetap berbunyi, lalu dikembalikan ke mode normal saat waktu shalat selesai.
- **Pengingat Sebelum Blokir**
  - Mengirim notifikasi peringatan (default `5 menit` sebelum layar terkunci) agar aktivitas atau transaksi penting sempat diselesaikan.
- **Pengecualian Panggilan Masuk**
  - Mendeteksi status panggilan melalui `AudioManager.mode` (tanpa izin `READ_PHONE_STATE`) untuk otomatis menjeda overlay sementara saat telepon/VoIP berlangsung agar panggilan penting tetap dapat diangkat.
- **Penjadwalan Anti-Doze & Panduan Baterai OEM**
  - `AlarmManager.setAlarmClock()`, `WakeLock` singkat 10 detik di `PrayerAlarmReceiver`, `BootReceiver`, pengecekan status *Ignore Battery Optimization*, dan panduan khusus Xiaomi/OPPO/Realme/Vivo/Samsung.
- **Layar Blokir Ketat, Anti-Freeze & Aman untuk Mobile Banking**
  - `WindowManager` (`TYPE_APPLICATION_OVERLAY`) berbasis native Android Views, **tanpa `AccessibilityService`**, **tanpa `FLAG_KEEP_SCREEN_ON`**, dan menahan `KEYCODE_BACK`.
  - **Akses Darurat (Sementara) yang Ketat**: tidak ada tombol buka permanen atau alasan sekali klik; pengguna wajib mengetik alasan darurat minimal **10 karakter** (divalidasi kata-kata yang jelas) dan memilih durasi jeda **1–5 menit** (maksimal **1x per sesi**). Setelah jeda darurat berakhir, layar otomatis terkunci kembali (*auto re-lock*) dan Auto-DND diaktifkan ulang hingga waktu shalat selesai.
  - Saat layar blokir aktif, aplikasi yang sedang terbuka di latar belakang otomatis dipindahkan ke **Home Screen** (`Intent.CATEGORY_HOME`) dan pemutaran media aktif dijeda agar aplikasi media sosial/video berhenti sepenuhnya.
- **Manajemen Izin Otomatis (`ON_RESUME`) & Cek Pembaruan**
  - Status izin otomatis diperbarui 300ms saat kembali dari Pengaturan Android.
  - Fitur **Cek Pembaruan** terhubung ke `repos/kubukubukuku-max/ShalatGuard-Android/releases/latest` dan memasang APK via `FileProvider`.

## Cara Pakai APK & Publikasi ke GitHub

1. **Install APK langsung**: file siap pasang berada di `release/ShalatGuard-v1.1.0.apk`.
2. **Simpan backup Keystore**: folder `keystore-backup/` berisi keystore produksi yang dipakai menandatangani APK. Jangan hapus folder ini agar update versi berikutnya melalui fitur **Cek Pembaruan** selalu bisa menimpa tanpa uninstall.
3. **Publikasi otomatis ke GitHub (`kubukubukuku-max/ShalatGuard-Android`)**:
   Jalankan skrip PowerShell:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\publish-to-github.ps1
   ```
   Skrip tersebut akan login ke GitHub CLI, membuat repo `kubukubukuku-max/ShalatGuard-Android`, mengisi 4 GitHub Secrets dari `keystore-backup/`, lalu melakukan commit & push ke branch `main`.
