package id.tabungku.app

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DialogTransferTarget(
    targets: List<TargetTabungan>,
    terkumpulMap: Map<String, Long>,
    tema: TemaWarna,
    onTransfer: (asalId: String, tujuanId: String, nominal: Long, catatan: String) -> String?,
    onTutup: () -> Unit
) {
    var asalId by remember { mutableStateOf(targets.firstOrNull()?.id) }
    var tujuanId by remember { mutableStateOf(targets.getOrNull(1)?.id) }
    var nominal by remember { mutableStateOf("") }
    var catatan by remember { mutableStateOf("") }
    var pesan by remember { mutableStateOf("") }

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp)
                .clip(CircleShape).background(Color(0x55FFFFFF))
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("⇄ Transfer Antar Target", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onTutup) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
            }
        }
        Text(
            "Pindahkan dana antar target tanpa mengubah total saldo atau grafik masuk/keluar.",
            color = Color(0xB3FFFFFF),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))

        Text("Dari Target", color = Color(0xB8FFFFFF), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            targets.forEach { t ->
                val aktif = asalId == t.id
                FilterChip(
                    selected = aktif,
                    onClick = { asalId = t.id; pesan = "" },
                    label = { Text("${t.emoji} ${t.nama} (${rupiah(terkumpulMap[t.id] ?: 0L)})") }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("Ke Target", color = Color(0xB8FFFFFF), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            targets.forEach { t ->
                val aktif = tujuanId == t.id
                FilterChip(
                    selected = aktif,
                    onClick = { tujuanId = t.id; pesan = "" },
                    label = { Text("${t.emoji} ${t.nama}") }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = nominal,
            onValueChange = { nominal = it.filter { c -> c.isDigit() }.take(13); pesan = "" },
            visualTransformation = TitikRibuan,
            prefix = { Text("Rp ") },
            label = { Text("Nominal Transfer") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = catatan,
            onValueChange = { catatan = it.take(60) },
            label = { Text("Catatan (opsional)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (pesan.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(pesan, color = Color(0xFFFCA5A5), fontSize = 13.sp)
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                val a = asalId
                val b = tujuanId
                val n = nominal.toLongOrNull() ?: 0L
                val err = when {
                    a == null || b == null -> "Pilih target asal dan tujuan."
                    a == b -> "Target asal dan tujuan tidak boleh sama."
                    n <= 0L -> "Masukkan nominal transfer yang benar."
                    else -> onTransfer(a, b, n, catatan.trim())
                }
                if (err != null) pesan = err
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = tema.aksen, contentColor = Color(0xFF042F2E)),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Pindahkan Dana", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun DialogBudget(
    budgetAwal: Long,
    onSimpan: (Long) -> Unit,
    onTutup: () -> Unit
) {
    var teks by remember { mutableStateOf(if (budgetAwal > 0L) budgetAwal.toString() else "") }
    LembarForm(
        onDismissRequest = onTutup,
        title = { Text("Anggaran Pengeluaran Bulanan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Batas maksimal pengambilan ('Ambil') per bulan. Isi 0 untuk mematikan anggaran.",
                    fontSize = 12.sp,
                    color = Color(0xB3FFFFFF)
                )
                OutlinedTextField(
                    value = teks,
                    onValueChange = { teks = it.filter { c -> c.isDigit() }.take(13) },
                    visualTransformation = TitikRibuan,
                    prefix = { Text("Rp ") },
                    label = { Text("Batas / Bulan") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0L, 250_000L, 500_000L, 1_000_000L, 2_000_000L).forEach { opsi ->
                        FilterChip(
                            selected = (teks.toLongOrNull() ?: 0L) == opsi,
                            onClick = { teks = if (opsi == 0L) "" else opsi.toString() },
                            label = { Text(if (opsi == 0L) "Nonaktif" else labelNominalCepat(opsi).removePrefix("+")) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSimpan(teks.toLongOrNull() ?: 0L) }) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal") } }
    )
}

@Composable
fun DialogKategoriKustom(
    pengaturan: PengaturanApp,
    onSimpan: (masuk: List<KategoriItem>, keluar: List<KategoriItem>) -> Unit,
    onTutup: () -> Unit
) {
    var tabJenis by remember { mutableStateOf("Tambah") }
    var nama by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(EMOJI_KATEGORI.first()) }
    var listMasuk by remember { mutableStateOf(pengaturan.kategoriKustomMasuk) }
    var listKeluar by remember { mutableStateOf(pengaturan.kategoriKustomKeluar) }
    val daftarSaatIni = if (tabJenis == "Tambah") listMasuk else listKeluar

    LembarForm(
        onDismissRequest = onTutup,
        title = { Text("Kategori Kustom") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tabJenis == "Tambah", onClick = { tabJenis = "Tambah" }, label = { Text("Nabung") })
                    FilterChip(selected = tabJenis == "Ambil", onClick = { tabJenis = "Ambil" }, label = { Text("Ambil") })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EMOJI_KATEGORI.forEach { e ->
                        val aktif = emoji == e
                        Box(
                            Modifier.size(36.dp).clip(CircleShape)
                                .background(if (aktif) Color(0x44FBBF24) else Color(0x1FFFFFFF))
                                .border(if (aktif) 1.5.dp else 1.dp, if (aktif) Color(0xFFFBBF24) else Color(0x33FFFFFF), CircleShape)
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 16.sp) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nama,
                        onValueChange = { nama = it.take(18) },
                        label = { Text("Nama kategori") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(onClick = {
                        val bersih = nama.trim()
                        if (bersih.isNotEmpty()) {
                            val item = KategoriItem(bersih, emoji)
                            if (tabJenis == "Tambah") listMasuk = (listMasuk + item).distinctBy { it.nama.lowercase() }
                            else listKeluar = (listKeluar + item).distinctBy { it.nama.lowercase() }
                            nama = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tambah kategori")
                    }
                }
                if (daftarSaatIni.isEmpty()) {
                    Text("Belum ada kategori kustom.", fontSize = 12.sp, color = Color(0xB3FFFFFF))
                } else {
                    daftarSaatIni.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x1AFFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${item.emoji} ${item.nama}", color = Color.White, fontSize = 13.sp)
                            IconButton(
                                onClick = {
                                    if (tabJenis == "Tambah") listMasuk = listMasuk.filterNot { it.nama == item.nama }
                                    else listKeluar = listKeluar.filterNot { it.nama == item.nama }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSimpan(listMasuk, listKeluar) }) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal") } }
    )
}

@Composable
fun DialogTransaksiBerulang(
    pengaturan: PengaturanApp,
    targets: List<TargetTabungan>,
    onSimpan: (List<TransaksiBerulang>) -> Unit,
    onTutup: () -> Unit
) {
    var list by remember { mutableStateOf(pengaturan.transaksiBerulang) }
    var jenis by remember { mutableStateOf("Tambah") }
    var nominal by remember { mutableStateOf("") }
    var catatan by remember { mutableStateOf("") }
    var frekuensi by remember { mutableStateOf("Mingguan") }
    var hariEksekusi by remember { mutableStateOf(2) }
    var targetId by remember { mutableStateOf<String?>(null) }

    LembarForm(
        onDismissRequest = onTutup,
        title = { Text("Transaksi Berulang") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Otomatis dicatat saat aplikasi dibuka sesuai jadwal.",
                    fontSize = 12.sp,
                    color = Color(0xB3FFFFFF)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = jenis == "Tambah", onClick = { jenis = "Tambah" }, label = { Text("Nabung") })
                    FilterChip(selected = jenis == "Ambil", onClick = { jenis = "Ambil" }, label = { Text("Ambil") })
                }
                OutlinedTextField(
                    value = nominal,
                    onValueChange = { nominal = it.filter { c -> c.isDigit() }.take(12) },
                    visualTransformation = TitikRibuan,
                    prefix = { Text("Rp ") },
                    label = { Text("Nominal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Harian", "Mingguan", "Bulanan").forEach { f ->
                        FilterChip(selected = frekuensi == f, onClick = { frekuensi = f }, label = { Text(f) })
                    }
                }
                if (frekuensi == "Mingguan") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        (1..7).forEach { h ->
                            val aktif = hariEksekusi == h
                            Box(
                                Modifier.size(38.dp).clip(CircleShape)
                                    .background(if (aktif) MaterialTheme.colorScheme.primary else Color(0x1FFFFFFF))
                                    .clickable { hariEksekusi = h },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    namaHariSingkat(h), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    color = if (aktif) MaterialTheme.colorScheme.onPrimary else Color.White
                                )
                            }
                        }
                    }
                } else if (frekuensi == "Bulanan") {
                    OutlinedTextField(
                        value = hariEksekusi.coerceIn(1, 28).toString(),
                        onValueChange = { hariEksekusi = (it.toIntOrNull() ?: 1).coerceIn(1, 28) },
                        label = { Text("Setiap tanggal (1–28)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (targets.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = targetId == null, onClick = { targetId = null }, label = { Text("Umum") })
                        targets.forEach { t ->
                            FilterChip(selected = targetId == t.id, onClick = { targetId = t.id }, label = { Text("${t.emoji} ${t.nama}") })
                        }
                    }
                }
                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it.take(40) },
                    label = { Text("Catatan (mis. Nabung Jumat)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val n = nominal.toLongOrNull() ?: return@Button
                        if (n <= 0L) return@Button
                        list = list + TransaksiBerulang(
                            judul = jenis,
                            jumlah = n,
                            kategori = kategoriUntuk(jenis, pengaturan).first(),
                            targetId = targetId,
                            catatan = catatan.trim(),
                            frekuensi = frekuensi,
                            hariEksekusi = hariEksekusi.coerceIn(1, 28)
                        )
                        nominal = ""
                        catatan = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Jadwal")
                }

                list.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0x1AFFFFFF)).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${if (item.judul == "Tambah") "Nabung" else "Ambil"} ${rupiah(item.jumlah)}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${item.frekuensi} • ${item.catatan.ifBlank { item.kategori }}",
                                color = Color(0xB3FFFFFF),
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = { list = list.filterNot { it.id == item.id } },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSimpan(list) }) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal") } }
    )
}

@Composable
fun DialogPencapaian(
    daftar: List<Pencapaian>,
    tema: TemaWarna,
    onTutup: () -> Unit
) {
    val terbuka = daftar.count { it.terbuka }
    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        Box(
            Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp)
                .clip(CircleShape).background(Color(0x55FFFFFF))
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("🏅 Pencapaian", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("$terbuka dari ${daftar.size} badge terbuka", color = tema.aksen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = onTutup) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier.fillMaxWidth().heightIn(max = 390.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            daftar.forEach { badge ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (badge.terbuka) tema.aksen.copy(alpha = 0.16f) else Color(0x14FFFFFF))
                        .border(1.dp, if (badge.terbuka) tema.aksen.copy(alpha = 0.55f) else Color(0x26FFFFFF), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(if (badge.terbuka) badge.emoji else "🔒", fontSize = 24.sp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            badge.judul,
                            color = if (badge.terbuka) Color.White else Color(0x99FFFFFF),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            badge.deskripsi,
                            color = Color(0xB3FFFFFF),
                            fontSize = 12.sp
                        )
                    }
                    if (badge.terbuka) {
                        Text("✓", color = Color(0xFF6EE7B7), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
