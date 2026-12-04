# Penganalisis Gaple AI

Aplikasi Android membungkus aplikasi web asli di `web/index.html`. Perubahan dikerjakan pada branch `android-app-foundation`.

## Build APK otomatis
1. Buka [GitHub Actions](https://github.com/abuthecat12-tech/Penganalisis-Gaple-AI/actions/workflows/android.yml).
2. Pilih workflow **Build Android APK**.
3. Setelah run selesai, unduh artifact `Penganalisis-Gaple-AI-debug`.
4. Ekstrak ZIP dan pasang `app-debug.apk`.

## Fitur Android
- WebView untuk aplikasi Gaple dan penyimpanan data permainan.
- Tangkap layar lintas aplikasi memakai Android MediaProjection; Android akan meminta izin setiap sesi.
- Analisis layar otomatis berkala (sekitar 8 detik) melalui backend AI lokal.
- Perintah suara Bahasa Indonesia memakai SpeechRecognizer Android.
- Hasil rekomendasi dibacakan memakai Text-to-Speech Android.
- Simulasi strategi lokal tetap berjalan di perangkat.

## Menjalankan backend AI di HP yang sama
APK mengirim gambar ke `http://127.0.0.1:8081`. Jadi backend ini dan FreeLLMAPI harus berjalan di HP yang sama.

1. Jalankan FreeLLMAPI pada port `3001`.
2. Di folder proyek, buat/pertahankan file `.env` lokal (jangan commit file ini) dengan:
   `FREELLMAPI_API_KEY=KUNCI_API_ANDA`
   Opsional: `FREELLMAPI_BASE_URL=http://127.0.0.1:3001`
3. Jalankan backend dari folder proyek:
   `node server.mjs`
4. Biarkan Termux berjalan saat menggunakan analisis gambar/layar.

Kunci API hanya dibaca backend dari file `.env`; kunci tidak ditanam di APK. Jangan kirim atau tempel kunci API ke chat atau GitHub.

## Batasan dan pemeriksaan
- Analisis layar memerlukan izin tangkap layar Android dan backend AI aktif.
- Pengenalan kartu dari gambar dapat keliru, terutama jika kartu kecil, tertutup, miring, atau resolusinya rendah. Selalu periksa hasil di tab Papan sebelum mengandalkannya.
- Perkiraan menang dari simulasi adalah estimasi berdasarkan catatan permainan, bukan jaminan hasil.
- Mode suara bergantung pada layanan pengenalan suara yang tersedia di perangkat.


## Asisten Live (pembaruan)
- Panel percakapan AI di aplikasi: ketuk tombol AI, lalu ketik atau gunakan mikrofon.
- Ucapan Bahasa Indonesia diteruskan ke endpoint `/api/public/assistant`; jawaban dapat dibacakan dengan Text-to-Speech.
- Saat langkah baru terdeteksi dengan cukup yakin dan giliran pengguna tiba, asisten dapat memberi saran proaktif.
- Dengan izin overlay Android, gelembung `AI` dapat tampil di atas aplikasi lain. Ketuk gelembung untuk kembali ke panel asisten.
- Percakapan dan saran AI memerlukan FreeLLMAPI aktif serta `node server.mjs` di Termux. Gelembung overlay adalah pintasan; tangkap layar tetap memerlukan izin MediaProjection.
