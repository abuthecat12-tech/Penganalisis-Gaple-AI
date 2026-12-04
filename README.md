# Penganalisis Gaple AI

Aplikasi web asli berada di `web/index.html`. Fondasi Android berada di folder `app/`.

## Build APK otomatis
1. Buka tab **Actions** pada repositori GitHub.
2. Pilih workflow **Build Android APK**.
3. Jalankan **Run workflow** pada branch `android-app-foundation` jika belum berjalan otomatis.
4. Setelah status selesai, buka hasil run dan unduh artifact `Penganalisis-Gaple-AI-debug`.
5. Ekstrak ZIP dan pasang `app-debug.apk` di Android.

Workflow menyalin `web/index.html` asli ke Android assets saat proses build. File web asli tidak diubah.

## Status kemampuan Android
- Fondasi Android WebView: tersedia.
- JavaScript dan penyimpanan lokal WebView: aktif.
- Pemilih gambar/file: tersedia.
- Izin mikrofon/kamera WebView: disiapkan.
- Integrasi API AI: belum disambungkan pada aplikasi Android.
- Berbagi layar lintas aplikasi Android (MediaProjection): belum diimplementasikan.

**Catatan keamanan:** jangan simpan API key FreeLLMAPI langsung di APK atau commit ke repositori. APK yang didistribusikan memerlukan endpoint backend yang aman atau konfigurasi lokal yang hanya berjalan di perangkat pengguna.
