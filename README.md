# TabungKu (Android)

Aplikasi pencatat tabungan pribadi sederhana dengan tampilan modern.

## Fitur
- Saldo otomatis dihitung dari seluruh transaksi
- Tambah tabungan dan catat penarikan (dibatasi agar saldo tidak negatif)
- Kategori & catatan di setiap transaksi (misal: Gaji, Bonus, Jajan, Darurat)
- Edit atau hapus riwayat transaksi (saldo otomatis dihitung ulang)
- Banyak target tabungan (misal: HP Baru, Liburan, Dana Darurat) lengkap dengan progres per target
- Pencarian & filter riwayat berdasarkan jenis (Nabung/Ambil) dan kategori
- Insight keuangan bulanan, grafik 7 hari terakhir, perkiraan target tercapai, dan kategori terbesar
- Ekspor data ke CSV (Excel/Sheets), backup lengkap JSON, dan pulihkan data dari JSON
- Data tersimpan lokal di perangkat menggunakan SharedPreferences (dengan migrasi otomatis dari versi lama)

## Cara membuka
1. Ekstrak ZIP ini.
2. Buka Android Studio.
3. Pilih **Open**, lalu pilih folder `TabungKuAndroid`.
4. Tunggu Gradle selesai melakukan sinkronisasi.
5. Jalankan ke emulator atau HP Android melalui USB debugging.

## Catatan
Ini adalah aplikasi pencatat tabungan offline, bukan aplikasi bank. Aplikasi tidak terhubung ke rekening, tidak memproses pembayaran, dan data tersimpan hanya di perangkat. Untuk penggunaan nyata, buat cadangan data secara berkala.
