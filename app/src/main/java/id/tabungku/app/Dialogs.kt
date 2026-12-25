package id.tabungku.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

@Composable
fun DialogTransaksi(
    jenisAwal: String,
    transaksiEdit: Transaksi?,
    targetDefaultId: String?,
    targets: List<TargetTabungan>,
    saldoSaatIni: Long,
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

                Text("Kategori", fontSize = 12.sp, color = Color(0xB3FFFFFF))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    daftarKategori.forEach { item ->
                        FilterChip(
                            selected = kategori == item,
                            onClick = { kategori = item },
                            label = { Text(item) }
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
                                label = { Text(t.nama) }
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
                    "Saldo saat ini: ${rupiah(saldoSaatIni)}",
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
    onSimpan: (nama: String, nominal: Long) -> Unit,
    onHapus: (() -> Unit)?,
    onTutup: () -> Unit
) {
    var nama by remember(targetEdit) { mutableStateOf(targetEdit?.nama.orEmpty()) }
    var nominal by remember(targetEdit) { mutableStateOf(targetEdit?.nominal?.toString().orEmpty()) }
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    onSimpan(namaBersih, angka)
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
