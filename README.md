# TabungKu (Android) — v4.5

**[⬇️ Unduh APK](https://github.com/muhhmadaidill-dev/TabungKuAndroid/releases/latest/download/TabungKu.apk)** · [Situs](https://muhhmadaidill-dev.github.io/TabungKu.Web/) · [Kebijakan Privasi](PRIVACY.md)

<p>
<img src="https://muhhmadaidill-dev.github.io/TabungKu.Web/beranda.jpg" width="200" alt="Beranda">
<img src="https://muhhmadaidill-dev.github.io/TabungKu.Web/target.jpg" width="200" alt="Target">
<img src="https://muhhmadaidill-dev.github.io/TabungKu.Web/riwayat.jpg" width="200" alt="Riwayat">
<img src="https://muhhmadaidill-dev.github.io/TabungKu.Web/setelan.jpg" width="200" alt="Setelan">
</p>

Aplikasi pencatat tabungan pribadi offline dengan tampilan *glassmorphism* modern berbasis Kotlin & Jetpack Compose.

## Fitur Utama
- **Catatan Keuangan** — pemasukan dan pengeluaran, riwayat per bulan, anggaran bulanan, grafik 7 hari, rincian kategori, serta ekspor CSV dan PDF.
- **Scan Struk** — total dibaca dari foto struk lalu diperiksa sebelum disimpan (memakai Google Play services; unduhan pertama butuh internet).
- **Multi-Dompet / Sumber Dana** — pisahkan saldo di *Tunai, BCA, GoPay, DANA, OVO*, atau tambahkan dompet kustom.
- **Multi-Target Tabungan** — lengkap dengan emoji, tenggat waktu (deadline), progres bar, animasi konfeti saat tercapai, dan transfer antar target.
- **Alokasi Otomatis (Split Nabung)** — simpan aturan pembagian persentase berdasarkan kategori (misal: *Gaji* → 50% Dana Darurat, 50% Liburan) dan terapkan 1 tap saat menabung.
- **Tantangan Nabung (Savings Challenge)** — tantangan *30 Hari*, *52 Minggu*, dan *Grid 20 Kotak* interaktif yang otomatis mencatat transaksi saat kotak dicentang.
- **Template Transaksi Cepat** — simpan preset transaksi harian agar pencatatan lebih praktis.
- **Kalkulator Simulasi Target** — hitung kebutuhan nabung per hari, minggu, dan bulan berdasarkan durasi target.
- **Transaksi Berulang & Lampiran Bukti** — jadwal nabung/ambil otomatis (Harian/Mingguan/Bulanan) dan lampiran foto struk.
- **Insight & Grafik Interaktif** — ringkasan bulanan, budget pengeluaran bulanan, grafik garis pertumbuhan saldo (1B/3B/1T), grafik batang 7 hari, serta **donut chart** distribusi kategori Masuk vs Keluar.
- **Laporan PDF Multi-Halaman, Kartu PNG, CSV & Backup JSON Lengkap**:
  - Ekspor PDF multi-halaman dengan pilihan periode (*Bulan Ini / Bulan Lalu / Semua*) dan ringkasan saldo per dompet.
  - Ekspor **Kartu Ringkasan Kaca (PNG)** untuk dibagikan.
  - Ekspor & **Impor CSV** (kompatibel Excel/Sheets).
  - Cadangkan **JSON Lengkap** (data transaksi, target, **dan** seluruh setelan/dompet/template/tantangan) dengan opsi pemulihan **Gabung (Merge)** atau **Timpa Semua**.
  - **Auto-Backup Lokal** ke file pilihan via Storage Access Framework (SAF).
- **Keamanan & Personalisasi** — kunci PIN 4 digit + biometrik, mode sembunyikan saldo, 4 tema kaca (*Emerald, Midnight, Purple, Sunset*), pengaturan transparansi kaca & skala teks, serta haptic feedback.
- **Pengingat Pintar, Widget, Shortcuts & Quick Tile**:
  - Pengingat harian/mingguan dengan opsi *"hanya jika hari ini belum nabung"*.
  - Otomatis terjadwal ulang setelah HP restart (`BOOT_COMPLETED`).
  - Widget layar utama, **App Shortcuts** (Nabung Cepat & Catat Ambil), dan **Quick Settings Tile**.
- **Penyimpanan Lokal SQLite** — menggunakan SQLite berindeks (`TabungKuDbHelper`) dengan migrasi otomatis dari SharedPreferences versi lama.

## Pengujian
```bash
gradle testDebugUnitTest
```

## Cara Membuka
1. Buka Android Studio.
2. Pilih **Open**, lalu arahkan ke folder `TabungKuAndroid`.
3. Tunggu Gradle selesai melakukan sinkronisasi.
4. Jalankan ke emulator atau perangkat Android.

## Catatan
Ini adalah aplikasi pencatat tabungan **offline** pribadi, bukan aplikasi bank. Aplikasi tidak terhubung ke rekening dan tidak memproses pembayaran. Buat cadangan data secara berkala.

## Kunci Rilis
Agar pembaruan bisa dipasang di atas versi lama, atur dua *secret* di **Settings → Secrets and variables → Actions**: `KUNCI_BASE64` (file kunci PKCS12 dalam base64, alias `tabungku`) dan `KUNCI_SANDI`. Jangan pernah memasukkan file kunci ke repo.

## Lisensi
[MIT](LICENSE)
