package id.tabungku.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
    kacaModifier: Modifier,
    onUbahTema: (String) -> Unit,
    onUbahSembunyiSaldo: (Boolean) -> Unit,
    onUbahHaptic: (Boolean) -> Unit,
    onTogglePengingat: (Boolean) -> Unit,
    onPilihJamPengingat: () -> Unit,
    onPilihNominalPengingat: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onUbahPin: () -> Unit,
    onToggleBiometrik: (Boolean) -> Unit,
    onBukaBackup: () -> Unit,
    onMintaResetData: () -> Unit
) {
    item(key = "setelan_header") {
        Text(
            "Setelan",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }

    // 1. Tampilan
    item(key = "setelan_tampilan") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Tampilan", Icons.Rounded.Palette, tema.aksen)

            Text("Tema Warna", color = Color(0xCCFFFFFF), fontSize = 13.sp)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DAFTAR_TEMA.forEach { opsi ->
                    val dipilih = pengaturan.tema.equals(opsi.nama, ignoreCase = true)
                    Row(
                        modifier = Modifier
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

    // 2. Pengingat Nabung
    item(key = "setelan_pengingat") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Pengingat Nabung", Icons.Rounded.Notifications, tema.aksen)

            BarisToggleSetelan(
                ikon = Icons.Rounded.Notifications,
                judul = "Pengingat Harian",
                subjudul = "Notifikasi rutin agar konsisten nabung",
                checked = pengaturan.pengingatAktif,
                aksen = tema.aksen,
                onCheckedChange = onTogglePengingat
            )

            if (pengaturan.pengingatAktif) {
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

    // 3. Keamanan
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

    // 4. Data & Backup
    item(key = "setelan_data") {
        Column(
            modifier = kacaModifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            JudulSeksiSetelan("Data & Backup", Icons.Rounded.Backup, tema.aksen)

            BarisKlikSetelan(
                ikon = Icons.Rounded.Backup,
                judul = "Ekspor & Cadangkan Data",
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

    // 5. Widget & Tentang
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
                    "v2.1",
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
