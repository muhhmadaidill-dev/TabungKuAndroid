package id.tabungku.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun LazyListScope.halamanSetelan(
    pengaturan: PengaturanApp,
    tema: TemaWarna,
    perangkatPunyaKunciLayar: Boolean,
    jumlahTransaksi: Int,
    jumlahTarget: Int,
    jumlahPencapaianTerbuka: Int,
    totalPencapaian: Int,
    kacaModifier: Modifier,
    onUbahNamaPanggilan: () -> Unit,
    onUbahTema: (String) -> Unit,
    onUbahIntensitasKaca: (Float) -> Unit,
    onUbahSkalaTeks: (Float) -> Unit,
    onUbahSembunyiSaldo: (Boolean) -> Unit,
    onUbahHaptic: (Boolean) -> Unit,
    onTogglePengingat: (Boolean) -> Unit,
    onToggleHariPengingat: (Int) -> Unit,
    onTogglePengingatSmart: (Boolean) -> Unit,
    onPilihJamPengingat: () -> Unit,
    onPilihNominalPengingat: () -> Unit,
    onBukaBudget: () -> Unit,
    onBukaKategoriKustom: () -> Unit,
    onBukaBerulang: () -> Unit,
    onBukaDompet: () -> Unit,
    onBukaTemplate: () -> Unit,
    onBukaAlokasi: () -> Unit,
    onBukaTantangan: () -> Unit,
    onBukaSimulasi: () -> Unit,
    onBukaTransfer: () -> Unit,
    onBukaPencapaian: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onUbahPin: () -> Unit,
    onToggleBiometrik: (Boolean) -> Unit,
    onBukaBackup: () -> Unit,
    onMintaResetData: () -> Unit,
    onBukaPusatKeuangan: () -> Unit
) {
    item(key = "setelan_header") {
        Text(
            "Setelan",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }

    // 1. Profil
    item(key = "setelan_profil") {
        Column(modifier = kacaModifier.padding(18.dp)) {
            BarisKlikSetelan(
                ikon = Icons.Rounded.Person,
                judul = "Nama Panggilan",
                nilai = pengaturan.namaPanggilan.ifBlank { "Atur" },
                onClick = onUbahNamaPanggilan
            )
        }
    }

    // Pusat Keuangan dibuat menonjol
    item(key = "setelan_pusat") {
        Row(
            modifier = kacaModifier
                .background(tema.aksen.copy(alpha = 0.18f))
                .border(1.dp, tema.aksen.copy(alpha = 0.60f), RoundedCornerShape(24.dp))
                .clickable(onClick = onBukaPusatKeuangan)
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = tema.aksen, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text("Pusat Keuangan", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Kalender, utang-piutang, dan analisis", color = Color(0xCCFFFFFF), fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tema.aksen)
        }
    }

    // Fitur menabung dalam petak dua kolom
    item(key = "setelan_menabung") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            JudulSeksiSetelan("Menabung", Icons.Rounded.Flag, tema.aksen)
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetakSetelan(
                    Icons.Rounded.Flag, "Tantangan Nabung", "${pengaturan.tantanganList.size} aktif",
                    tema.aksen, Modifier.weight(1f).fillMaxHeight().then(kacaModifier), onBukaTantangan
                )
                PetakSetelan(
                    Icons.Rounded.Calculate, "Simulasi Target", "Saran nabung",
                    tema.aksen, Modifier.weight(1f).fillMaxHeight().then(kacaModifier), onBukaSimulasi
                )
            }
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetakSetelan(
                    Icons.Rounded.CallSplit, "Alokasi Otomatis", "${pengaturan.aturanAlokasi.size} aturan",
                    tema.aksen, Modifier.weight(1f).fillMaxHeight().then(kacaModifier), onBukaAlokasi
                )
                PetakSetelan(
                    Icons.Rounded.EmojiEvents, "Pencapaian", "$jumlahPencapaianTerbuka dari $totalPencapaian",
                    tema.aksen, Modifier.weight(1f).fillMaxHeight().then(kacaModifier), onBukaPencapaian
                )
            }
            if (jumlahTarget >= 2) {
                PetakSetelan(
                    Icons.Rounded.SwapHoriz, "Transfer Antar Target", "Pindah saldo dengan aman",
                    tema.aksen, kacaModifier, onBukaTransfer
                )
            }
        }
    }

    item(key = "setelan_kelola") {
        Column(modifier = kacaModifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            JudulSeksiSetelan("Kelola Uang", Icons.Rounded.AccountBalanceWallet, tema.aksen)

            BarisKlikSetelan(
                ikon = Icons.Rounded.AccountBalanceWallet,
                judul = "Dompet & Sumber Dana",
                nilai = "${daftarDompet(pengaturan).size} dompet",
                onClick = onBukaDompet
            )
            GarisHalus()
            BarisKlikSetelan(
                ikon = Icons.Rounded.PieChart,
                judul = "Anggaran Bulanan",
                nilai = if (pengaturan.budgetBulanan > 0L) rupiah(pengaturan.budgetBulanan) else "Nonaktif",
                onClick = onBukaBudget
            )
            GarisHalus()
            BarisKlikSetelan(
                ikon = Icons.Rounded.Autorenew,
                judul = "Transaksi Berulang",
                nilai = "${pengaturan.transaksiBerulang.size} jadwal",
                onClick = onBukaBerulang
            )
            GarisHalus()
            BarisKlikSetelan(
                ikon = Icons.Rounded.Bolt,
                judul = "Template Cepat",
                nilai = "${pengaturan.templateTransaksi.size} preset",
                onClick = onBukaTemplate
            )
            GarisHalus()
            BarisKlikSetelan(
                ikon = Icons.Rounded.Category,
                judul = "Kategori Kustom",
                nilai = "${pengaturan.kategoriKustomMasuk.size + pengaturan.kategoriKustomKeluar.size} item",
                onClick = onBukaKategoriKustom
            )
        }
    }

    // 2. Tampilan
    item(key = "setelan_tampilan") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Tampilan", Icons.Rounded.Palette, tema.aksen)

            Text("Tema Warna", color = Color(0xCCFFFFFF), fontSize = 13.sp)
            DAFTAR_TEMA.chunked(2).forEach { baris ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    baris.forEach { opsi ->
                        val dipilih = pengaturan.tema.equals(opsi.nama, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (dipilih) Color(0x40FFFFFF) else Color(0x18FFFFFF))
                                .border(
                                    width = if (dipilih) 1.5.dp else 1.dp,
                                    color = if (dipilih) opsi.aksen else Color(0x33FFFFFF),
                                    shape = CircleShape
                                )
                                .clickable { onUbahTema(opsi.nama) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(opsi.previewDot)
                            )
                            Text(
                                opsi.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (dipilih) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            GarisHalus()

            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Transparansi Efek Kaca", color = Color(0xDDFFFFFF), fontSize = 13.sp)
                    Text("${(pengaturan.intensitasKaca * 100).toInt()}%", color = tema.aksen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = pengaturan.intensitasKaca,
                    onValueChange = onUbahIntensitasKaca,
                    valueRange = 0.10f..0.42f,
                    colors = SliderDefaults.colors(
                        thumbColor = tema.aksen,
                        activeTrackColor = tema.aksen,
                        inactiveTrackColor = Color(0x33FFFFFF)
                    )
                )
            }

            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ukuran Teks", color = Color(0xDDFFFFFF), fontSize = 13.sp)
                    Text("${(pengaturan.skalaTeks * 100).toInt()}%", color = tema.aksen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = pengaturan.skalaTeks,
                    onValueChange = onUbahSkalaTeks,
                    valueRange = 0.90f..1.15f,
                    colors = SliderDefaults.colors(
                        thumbColor = tema.aksen,
                        activeTrackColor = tema.aksen,
                        inactiveTrackColor = Color(0x33FFFFFF)
                    )
                )
            }

            GarisHalus()

            BarisToggleSetelan(
                ikon = Icons.Rounded.VisibilityOff,
                judul = "Sembunyikan Saldo",
                subjudul = "Ubah nominal menjadi Rp••••••",
                checked = pengaturan.sembunyikanSaldo,
                aksen = tema.aksen,
                onCheckedChange = onUbahSembunyiSaldo
            )

            GarisHalus()

            BarisToggleSetelan(
                ikon = Icons.Rounded.Vibration,
                judul = "Getar Halus (Haptic)",
                subjudul = "Umpan balik saat pindah tab & simpan",
                checked = pengaturan.hapticAktif,
                aksen = tema.aksen,
                onCheckedChange = onUbahHaptic
            )
        }
    }

    // 3. Pengingat Nabung (Harian & Mingguan + Pintar)
    item(key = "setelan_pengingat") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Pengingat Nabung", Icons.Rounded.Notifications, tema.aksen)

            BarisToggleSetelan(
                ikon = Icons.Rounded.Notifications,
                judul = "Aktifkan Pengingat",
                subjudul = "Notifikasi rutin agar konsisten nabung",
                checked = pengaturan.pengingatAktif,
                aksen = tema.aksen,
                onCheckedChange = onTogglePengingat
            )

            if (pengaturan.pengingatAktif) {
                GarisHalus()
                Text("Pilih Hari (Harian / Mingguan)", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(2, 3, 4, 5, 6, 7, 1).forEach { hari ->
                        val aktif = hari in pengaturan.pengingatHari
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (aktif) tema.aksen else Color(0x20FFFFFF))
                                .clickable { onToggleHariPengingat(hari) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                namaHariSingkat(hari),
                                color = if (aktif) Color(0xFF042F2E) else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                GarisHalus()
                BarisToggleSetelan(
                    ikon = Icons.Rounded.Notifications,
                    judul = "Mode Pintar",
                    subjudul = "Ingatkan hanya jika hari ini belum nabung",
                    checked = pengaturan.pengingatHanyaJikaBelumNabung,
                    aksen = tema.aksen,
                    onCheckedChange = onTogglePengingatSmart
                )
                GarisHalus()
                BarisKlikSetelan(
                    ikon = Icons.Rounded.Schedule,
                    judul = "Jam Pengingat",
                    nilai = formatJam(pengaturan.pengingatJam, pengaturan.pengingatMenit),
                    onClick = onPilihJamPengingat
                )
                GarisHalus()
                BarisKlikSetelan(
                    ikon = Icons.Rounded.Payments,
                    judul = "Target per Hari",
                    nilai = rupiah(pengaturan.pengingatNominal),
                    onClick = onPilihNominalPengingat
                )
            }
        }
    }

    // 4. Keamanan
    item(key = "setelan_keamanan") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Keamanan", Icons.Rounded.Lock, tema.aksen)

            BarisToggleSetelan(
                ikon = Icons.Rounded.Lock,
                judul = "Kunci Aplikasi (PIN 4 Digit)",
                subjudul = "Minta PIN setiap kali membuka TabungKu",
                checked = pengaturan.kunciPinAktif,
                aksen = tema.aksen,
                onCheckedChange = onTogglePin
            )

            if (pengaturan.kunciPinAktif) {
                GarisHalus()
                BarisKlikSetelan(
                    ikon = Icons.Rounded.Lock,
                    judul = "Ubah PIN",
                    nilai = "Ganti",
                    onClick = onUbahPin
                )
                if (perangkatPunyaKunciLayar) {
                    GarisHalus()
                    BarisToggleSetelan(
                        ikon = Icons.Rounded.Fingerprint,
                        judul = "Kunci Layar / Biometrik",
                        subjudul = "Gunakan sidik jari atau pola perangkat",
                        checked = pengaturan.biometrikAktif,
                        aksen = tema.aksen,
                        onCheckedChange = onToggleBiometrik
                    )
                }
            }
        }
    }

    // 5. Data & Laporan
    item(key = "setelan_data") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Data & Laporan", Icons.Rounded.Backup, tema.aksen)

            BarisKlikSetelan(
                ikon = Icons.Rounded.Backup,
                judul = "Laporan PDF, Kartu PNG & Backup",
                subjudul = "$jumlahTransaksi transaksi • $jumlahTarget target",
                onClick = onBukaBackup
            )

            GarisHalus()

            BarisKlikSetelan(
                ikon = Icons.Rounded.DeleteForever,
                judul = "Reset Semua Data",
                subjudul = "Hapus semua transaksi & target tabungan",
                warnaIkon = Color(0xFFFCA5A5),
                warnaJudul = Color(0xFFFCA5A5),
                onClick = onMintaResetData
            )
        }
    }

    // 6. Widget & Tentang
    item(key = "setelan_tentang") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Tentang", Icons.Rounded.Info, tema.aksen)

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Rounded.Widgets,
                    contentDescription = null,
                    tint = tema.aksen,
                    modifier = Modifier.size(20.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text("Widget Layar Utama", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Tekan tahan layar utama → Widget → TabungKu untuk menampilkan saldo & tombol + Nabung.",
                        color = Color(0xB3FFFFFF),
                        fontSize = 12.sp
                    )
                }
            }

            GarisHalus()

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("TabungKu", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("By Muhammad Aidil", color = Color(0xB3FFFFFF), fontSize = 12.sp)
                }
                Text(
                    "v4.2",
                    color = tema.aksen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x26FFFFFF))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun JudulSeksiSetelan(judul: String, ikon: ImageVector, aksen: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(ikon, contentDescription = null, tint = aksen, modifier = Modifier.size(18.dp))
        Text(judul, color = aksen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PetakSetelan(
    ikon: ImageVector,
    judul: String,
    nilai: String,
    aksen: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(ikon, contentDescription = null, tint = aksen, modifier = Modifier.size(24.dp))
        Text(judul, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(nilai, color = Color(0xB3FFFFFF), fontSize = 12.sp)
    }
}

@Composable
private fun GarisHalus() {
    HorizontalDivider(thickness = 0.7.dp, color = Color(0x24FFFFFF))
}

@Composable
private fun BarisToggleSetelan(
    ikon: ImageVector,
    judul: String,
    subjudul: String,
    checked: Boolean,
    aksen: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(ikon, contentDescription = null, tint = Color(0xDDFFFFFF), modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(judul, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subjudul, color = Color(0xB3FFFFFF), fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF042F2E),
                checkedTrackColor = aksen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0x33FFFFFF)
            )
        )
    }
}

@Composable
private fun BarisKlikSetelan(
    ikon: ImageVector,
    judul: String,
    subjudul: String? = null,
    nilai: String? = null,
    warnaIkon: Color = Color(0xDDFFFFFF),
    warnaJudul: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(ikon, contentDescription = null, tint = warnaIkon, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(judul, color = warnaJudul, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (!subjudul.isNullOrBlank()) {
                Text(subjudul, color = Color(0xB3FFFFFF), fontSize = 12.sp)
            }
        }
        if (!nilai.isNullOrBlank()) {
            Text(nilai, color = Color(0xCCFFFFFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color(0x88FFFFFF))
    }
}
