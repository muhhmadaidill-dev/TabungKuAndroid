package id.tabungku.app

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

// Menampilkan titik ribuan saat mengetik: 3000000 -> 3.000.000
val TitikRibuan = VisualTransformation { teks ->
    val angka = teks.text
    val hasil = angka.reversed().chunked(3).joinToString(".").reversed()
    val posisi = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int =
            offset + (1 until offset).count { (angka.length - it) % 3 == 0 }

        override fun transformedToOriginal(offset: Int): Int =
            offset - hasil.take(offset).count { it == '.' }
    }
    TransformedText(AnnotatedString(hasil), posisi)
}

private fun labelNominalCepat(nilai: Long): String = when {
    nilai >= 1_000_000L -> "+${nilai / 1_000_000L}jt"
    nilai >= 1_000L -> "+${nilai / 1_000L}rb"
    else -> "+$nilai"
}

@Composable
fun DialogTransaksi(
    jenisAwal: String,
    transaksiEdit: Transaksi?,
    targetDefaultId: String?,
    targets: List<TargetTabungan>,
    saldoSaatIni: Long,
    sembunyikanSaldo: Boolean = false,
    onSimpan: (jenis: String, nominal: Long, kategori: String, catatan: String, targetId: String?) -> String?,
    onHapus: (() -> Unit)?,
    onTutup: () -> Unit
) {
    var jenis by remember(transaksiEdit, jenisAwal) {
        mutableStateOf(transaksiEdit?.judul ?: jenisAwal)
    }
    var nominal by remember(transaksiEdit) {
        mutableStateOf(transaksiEdit?.jumlah?.toString().orEmpty())
    }
    var kategori by remember(transaksiEdit, jenisAwal) {
        mutableStateOf(transaksiEdit?.kategori ?: kategoriUntuk(transaksiEdit?.judul ?: jenisAwal).first())
    }
    var catatan by remember(transaksiEdit) {
        mutableStateOf(transaksiEdit?.catatan.orEmpty())
    }
    var targetId by remember(transaksiEdit, targetDefaultId) {
        mutableStateOf(transaksiEdit?.targetId ?: targetDefaultId)
    }
    var pesan by remember { mutableStateOf("") }
    var konfirmasiHapus by remember { mutableStateOf(false) }

    val daftarKategori = kategoriUntuk(jenis)
    LaunchedEffect(jenis) {
        if (kategori !in daftarKategori) kategori = daftarKategori.first()
    }

    if (konfirmasiHapus && onHapus != null) {
        AlertDialog(
            onDismissRequest = { konfirmasiHapus = false },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Saldo total akan otomatis dihitung ulang setelah transaksi ini dihapus.") },
            confirmButton = {
                TextButton(onClick = {
                    konfirmasiHapus = false
                    onHapus()
                }) {
                    Text("Hapus", color = Color(0xFFFCA5A5))
                }
            },
            dismissButton = {
                TextButton(onClick = { konfirmasiHapus = false }) { Text("Batal") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onTutup,
        title = {
            Text(
                when {
                    transaksiEdit != null -> "Edit Transaksi"
                    jenis == "Tambah" -> "Nabung"
                    else -> "Ambil Tabungan"
                }
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (transaksiEdit != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = jenis == "Tambah",
                            onClick = { jenis = "Tambah"; pesan = "" },
                            label = { Text("Nabung") }
                        )
                        FilterChip(
                            selected = jenis == "Ambil",
                            onClick = { jenis = "Ambil"; pesan = "" },
                            label = { Text("Ambil") }
                        )
                    }
                }

                OutlinedTextField(
                    value = nominal,
                    onValueChange = {
                        nominal = it.filter { c -> c.isDigit() }.take(15)
                        pesan = ""
                    },
                    visualTransformation = TitikRibuan,
                    prefix = { Text("Rp ") },
                    label = { Text("Nominal Rupiah") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Tombol nominal cepat (Quick Add)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NOMINAL_CEPAT.forEach { tambah ->
                        AssistChip(
                            onClick = {
                                val sekarang = nominal.toLongOrNull() ?: 0L
                                val baru = (sekarang + tambah).coerceAtMost(999_999_999_999L)
                                nominal = baru.toString()
                                pesan = ""
                            },
                            label = { Text(labelNominalCepat(tambah), fontSize = 12.sp) }
                        )
                    }
                }

                Text("Kategori", fontSize = 12.sp, color = Color(0xB3FFFFFF))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    daftarKategori.forEach { item ->
                        FilterChip(
                            selected = kategori == item,
                            onClick = { kategori = item },
                            label = { Text("${emojiUntukKategori(item)} $item") }
                        )
                    }
                }

                if (targets.isNotEmpty()) {
                    Text("Target Tabungan (opsional)", fontSize = 12.sp, color = Color(0xB3FFFFFF))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = targetId == null,
                            onClick = { targetId = null },
                            label = { Text("Umum") }
                        )
                        targets.forEach { t ->
                            FilterChip(
                                selected = targetId == t.id,
                                onClick = { targetId = t.id },
                                label = { Text("${t.emoji} ${t.nama}") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it.take(80) },
                    label = { Text("Catatan (opsional)") },
                    placeholder = { Text("Misal: Gaji bulanan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "Saldo saat ini: ${tampilNominal(saldoSaatIni, sembunyikanSaldo)}",
                    fontSize = 12.sp,
                    color = Color(0xB3FFFFFF)
                )

                if (pesan.isNotEmpty()) {
                    Text(pesan, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (transaksiEdit != null && onHapus != null) {
                    IconButton(onClick = { konfirmasiHapus = true }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Hapus transaksi",
                            tint = Color(0xFFFCA5A5)
                        )
                    }
                }
                TextButton(onClick = {
                    val angka = nominal.toLongOrNull()
                    if (angka == null || angka <= 0L) {
                        pesan = "Masukkan nominal yang benar."
                        return@TextButton
                    }
                    val error = onSimpan(jenis, angka, kategori, catatan.trim(), targetId)
                    if (error != null) pesan = error
                }) {
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onTutup) { Text("Batal") }
        }
    )
}

@Composable
fun DialogTarget(
    targetEdit: TargetTabungan?,
    onSimpan: (nama: String, nominal: Long, emoji: String, deadline: Long?) -> Unit,
    onHapus: (() -> Unit)?,
    onTutup: () -> Unit
) {
    val context = LocalContext.current
    var nama by remember(targetEdit) { mutableStateOf(targetEdit?.nama.orEmpty()) }
    var nominal by remember(targetEdit) { mutableStateOf(targetEdit?.nominal?.toString().orEmpty()) }
    var emoji by remember(targetEdit) { mutableStateOf(targetEdit?.emoji ?: "🎯") }
    var deadline by remember(targetEdit) { mutableStateOf(targetEdit?.deadline) }
    var pesan by remember { mutableStateOf("") }
    var konfirmasiHapus by remember { mutableStateOf(false) }

    if (konfirmasiHapus && onHapus != null) {
        AlertDialog(
            onDismissRequest = { konfirmasiHapus = false },
            title = { Text("Hapus Target?") },
            text = { Text("Riwayat transaksi tetap aman dan tidak akan ikut terhapus.") },
            confirmButton = {
                TextButton(onClick = {
                    konfirmasiHapus = false
                    onHapus()
                }) {
                    Text("Hapus", color = Color(0xFFFCA5A5))
                }
            },
            dismissButton = {
                TextButton(onClick = { konfirmasiHapus = false }) { Text("Batal") }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text(if (targetEdit == null) "Target Baru" else "Edit Target") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Ikon Target", fontSize = 12.sp, color = Color(0xB3FFFFFF))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EMOJI_TARGET.forEach { simbol ->
                        val dipilih = emoji == simbol
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (dipilih) Color(0x44FBBF24) else Color(0x1FFFFFFF))
                                .border(
                                    width = if (dipilih) 1.5.dp else 1.dp,
                                    color = if (dipilih) Color(0xFFFBBF24) else Color(0x33FFFFFF),
                                    shape = CircleShape
                                )
                                .clickable { emoji = simbol },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(simbol, fontSize = 19.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it.take(40); pesan = "" },
                    label = { Text("Nama Target") },
                    placeholder = { Text("Misal: HP Baru, Liburan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nominal,
                    onValueChange = { nominal = it.filter { c -> c.isDigit() }.take(15); pesan = "" },
                    visualTransformation = TitikRibuan,
                    prefix = { Text("Rp ") },
                    label = { Text("Nominal Target") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tenggat Waktu (opsional)", fontSize = 12.sp, color = Color(0xB3FFFFFF))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply {
                                deadline?.let { timeInMillis = it }
                            }
                            DatePickerDialog(
                                context,
                                { _, tahun, bulan, hari ->
                                    val dipilih = Calendar.getInstance().apply {
                                        set(tahun, bulan, hari, 23, 59, 59)
                                        set(Calendar.MILLISECOND, 0)
                                    }.timeInMillis
                                    deadline = dipilih
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(deadline?.let { formatTanggalPendek(it) } ?: "Pilih Tanggal")
                    }
                    if (deadline != null) {
                        IconButton(onClick = { deadline = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus tenggat")
                        }
                    }
                }

                val angkaPreview = nominal.toLongOrNull() ?: 0L
                if (angkaPreview > 0L && deadline != null) {
                    val info = hitungKebutuhanDeadline(
                        TargetTabungan(nama = nama, nominal = angkaPreview, emoji = emoji, deadline = deadline),
                        terkumpul = 0L
                    )
                    if (!info.isNullOrBlank()) {
                        Text("💡 $info", fontSize = 12.sp, color = Color(0xFF6EE7B7))
                    }
                }

                if (pesan.isNotEmpty()) {
                    Text(pesan, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (targetEdit != null && onHapus != null) {
                    IconButton(onClick = { konfirmasiHapus = true }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Hapus target",
                            tint = Color(0xFFFCA5A5)
                        )
                    }
                }
                TextButton(onClick = {
                    val namaBersih = nama.trim()
                    val angka = nominal.toLongOrNull()
                    if (namaBersih.isEmpty()) {
                        pesan = "Nama target tidak boleh kosong."
                        return@TextButton
                    }
                    if (angka == null || angka <= 0L) {
                        pesan = "Masukkan nominal target yang benar."
                        return@TextButton
                    }
                    onSimpan(namaBersih, angka, emoji, deadline)
                }) {
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onTutup) { Text("Batal") }
        }
    )
}

@Composable
fun DialogBackup(
    jumlahTransaksi: Int,
    jumlahTarget: Int,
    onEksporCsv: () -> Unit,
    onEksporJson: () -> Unit,
    onImporJson: () -> Unit,
    onTutup: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Ekspor & Cadangkan Data") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Saat ini tersimpan $jumlahTransaksi transaksi dan $jumlahTarget target tabungan.",
                    fontSize = 13.sp,
                    color = Color(0xB3FFFFFF)
                )
                OutlinedButton(
                    onClick = onEksporCsv,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ekspor CSV (Excel / Sheets)")
                }
                OutlinedButton(
                    onClick = onEksporJson,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Cadangkan JSON (Lengkap)")
                }
                Button(
                    onClick = onImporJson,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pulihkan dari Backup JSON")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onTutup) { Text("Tutup") }
        }
    )
}

@Composable
fun DialogNominalPengingat(
    nominalAwal: Long,
    onSimpan: (Long) -> Unit,
    onTutup: () -> Unit
) {
    var teks by remember { mutableStateOf(nominalAwal.toString()) }
    var pesan by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Nominal Pengingat Harian") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = teks,
                    onValueChange = {
                        teks = it.filter { c -> c.isDigit() }.take(12)
                        pesan = ""
                    },
                    visualTransformation = TitikRibuan,
                    prefix = { Text("Rp ") },
                    label = { Text("Target Nabung / Hari") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10_000L, 20_000L, 50_000L, 100_000L).forEach { opsi ->
                        FilterChip(
                            selected = teks.toLongOrNull() == opsi,
                            onClick = { teks = opsi.toString(); pesan = "" },
                            label = { Text(labelNominalCepat(opsi).removePrefix("+")) }
                        )
                    }
                }
                if (pesan.isNotEmpty()) {
                    Text(pesan, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val angka = teks.toLongOrNull()
                if (angka == null || angka < 1_000L) {
                    pesan = "Minimal Rp1.000."
                    return@TextButton
                }
                onSimpan(angka)
            }) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onTutup) { Text("Batal") }
        }
    )
}

@Composable
fun DialogPin(
    judul: String,
    deskripsi: String,
    onSelesai: (String) -> String?,
    onTutup: (() -> Unit)? = null,
    tombolBiometrik: (@Composable () -> Unit)? = null
) {
    var pin by remember { mutableStateOf("") }
    var pesan by remember { mutableStateOf("") }

    fun tekanAngka(digit: String) {
        if (pin.length >= 4) return
        val baru = pin + digit
        pin = baru
        pesan = ""
        if (baru.length == 4) {
            val err = onSelesai(baru)
            if (err != null) {
                pesan = err
                pin = ""
            }
        }
    }

    AlertDialog(
        onDismissRequest = { onTutup?.invoke() },
        title = { Text(judul) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(deskripsi, fontSize = 13.sp, color = Color(0xB3FFFFFF))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { i ->
                        val terisi = i < pin.length
                        Box(
                            Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (terisi) Color(0xFFFBBF24) else Color(0x33FFFFFF))
                        )
                    }
                }
                if (pesan.isNotEmpty()) {
                    Text(pesan, color = Color(0xFFFCA5A5), fontSize = 12.sp)
                }

                // Keypad angka 3x4
                val baris = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    baris.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { tombol ->
                                when (tombol) {
                                    "" -> Spacer(Modifier.size(56.dp))
                                    "DEL" -> Box(
                                        Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x22FFFFFF))
                                            .clickable {
                                                if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Backspace,
                                            contentDescription = "Hapus digit",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    else -> Box(
                                        Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x26FFFFFF))
                                            .clickable { tekanAngka(tombol) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            tombol,
                                            color = Color.White,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                tombolBiometrik?.invoke()
            }
        },
        confirmButton = {
            if (onTutup != null) {
                TextButton(onClick = onTutup) { Text("Batal") }
            }
        }
    )
}
