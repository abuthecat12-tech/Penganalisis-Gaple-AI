# Penganalisis Gaple AI

Aplikasi Android untuk mencatat permainan Gaple, menganalisis kartu/papan, dan memberi saran strategi. Pengembangan Android berada di branch `android-app-foundation`.

## Build APK otomatis

1. Buka [GitHub Actions](https://github.com/abuthecat12-tech/Penganalisis-Gaple-AI/actions/workflows/android.yml).
2. Pilih workflow **Build Android APK**.
3. Setelah status build menjadi **Success**, unduh artifact `Penganalisis-Gaple-AI-debug`.
4. Ekstrak ZIP dan pasang `app-debug.apk` di Android.

## Fitur Android

- Antarmuka Gaple dan penyimpanan catatan permainan di perangkat.
- Tangkap layar lintas aplikasi memakai izin Android MediaProjection.
- Analisis gambar layar berkala melalui Cloudflare Worker.
- Panel asisten mengambang di atas aplikasi lain (izin overlay diperlukan).
- Perintah suara Bahasa Indonesia memakai SpeechRecognizer Android.
- Jawaban dapat dibacakan memakai Text-to-Speech Android.
- Simulasi strategi lokal tetap berjalan di perangkat.

## Backend online

Aplikasi Android memakai endpoint Worker:
- Status: https://penganalisis-gaple-ai.abuthecat12.workers.dev/health
- Analisis layar: `/api/public/screen`
- Asisten: `/api/public/assistant`
- Scan kartu tangan: `/api/public/scan`

Worker membaca dua variable rahasia yang harus diatur di Cloudflare Dashboard > Workers & Pages > penganalisis-gaple-ai > Settings > Variables and Secrets:
- `FREELLMAPI_BASE_URL`: URL FreeLLMAPI yang dapat dijangkau dari internet. Jangan isi dengan `localhost` atau `127.0.0.1`.
- `FREELLMAPI_API_KEY`: API key FreeLLMAPI.

Jangan commit API key ke GitHub, jangan masukkan ke kode APK, dan jangan kirim API key ke chat. Saat kedua variable belum diatur, Worker tetap dapat menampilkan website dan endpoint `/health`, tetapi fitur AI akan mengembalikan pesan bahwa backend belum dikonfigurasi.

## Catatan

- Build APK yang berhasil hanya memastikan proyek Android berhasil dikompilasi; belum membuktikan analisis AI berjalan.
- Analisis layar memerlukan izin tangkap layar Android dan koneksi internet.
- FreeLLMAPI harus memiliki URL publik yang dapat dijangkau Cloudflare Worker. Alamat lokal Termux seperti `http://127.0.0.1:3001` tidak dapat dipakai oleh Worker di cloud.
- Pembacaan kartu dari gambar dapat keliru. Selalu periksa catatan di tab Papan sebelum mengandalkannya.
- Peluang dari simulasi adalah estimasi, bukan jaminan kemenangan.
- Endpoint suara WAV belum diimplementasikan pada Worker; untuk sementara gunakan pengenalan suara bawaan Android/keyboard.
