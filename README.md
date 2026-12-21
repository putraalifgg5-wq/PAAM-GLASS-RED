# PAAM - asisten AI bergaya J.A.R.V.I.S. (Android)

Aplikasi obrolan AI dengan balon mengambang dan mode suara. Tanpa library tambahan.

## Isi aplikasi
- Obrolan seperti aplikasi AI (riwayat tersimpan), tombol mikrofon untuk dikte, dan tombol Mode suara.
- Pengaturan: PAAM Mengambang (hidup/mati), izin aksesibilitas, suara, API key Gemini, hapus riwayat.
- Mode suara: PAAM mendengar, menjawab dengan suara, lalu mendengar lagi, sampai tuan menekan Selesai.
- Balon merah "P" di atas semua aplikasi (memakai layanan aksesibilitas, tanpa izin overlay terpisah).

## Perintah
- buka WhatsApp / buka YouTube dan Chrome
- kembali, beranda, aplikasi terbaru, notifikasi, panel cepat, screenshot, kunci layar
- gulir bawah, gulir atas
- ketuk <tulisan di layar>
- baca layar (teks layar dikirim ke Gemini hanya saat diminta; kolom sandi dilewati)
- matikan balon, /reset
- selain itu: ngobrol dengan AI

## Cara membuat APK (tanpa Android Studio)
1. Buat akun github.com, buat repository baru.
2. Unggah seluruh isi folder ini (folder .github ikut) ke cabang main.
3. Buka tab Actions, tunggu "Build APK" selesai (3-5 menit).
4. Unduh artifact PAAM-apk, ekstrak, pasang app-debug.apk.

## API key otomatis terpasang
Key tidak ditulis di kode. Saat APK dibangun, key diambil dari GitHub Secret:
1. Repository > Settings > Secrets and variables > Actions > New repository secret.
2. Name: GEMINI_API_KEY, Secret: (isi key Gemini). Simpan.
3. Jalankan build (Actions > Build APK > Run workflow). APK hasilnya sudah berisi key.
Gunakan repository PRIVATE, dan jangan bagikan APK-nya ke orang lain.
Tanpa secret, APK tetap jadi dan key bisa ditempel manual di Pengaturan.
Build di komputer: tambahkan baris GEMINI_API_KEY=... ke local.properties.

## Cara pakai
1. Buka PAAM. Kalau key belum otomatis terpasang: ketuk roda gigi (Pengaturan), tempel API key Gemini, Simpan key.
2. Ketuk "Izin aksesibilitas", pilih PAAM, nyalakan.
   Kalau tombolnya abu-abu: Info Aplikasi PAAM > titik tiga > Izinkan pengaturan terbatas, lalu ulangi.
3. Nyalakan sakelar PAAM Mengambang. Balon merah muncul.
4. Beri izin mikrofon saat diminta (untuk suara).

Di HP Xiaomi/Oppo/Vivo, aktifkan juga "Tampilkan pop-up saat berjalan di latar belakang" untuk PAAM.
