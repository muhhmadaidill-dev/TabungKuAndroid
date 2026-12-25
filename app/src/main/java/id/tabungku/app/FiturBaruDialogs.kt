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
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

// =========================
// 1. MULTI-DOMPET / SUMBER DANA
// =========================
@Composable
fun DialogDompet(
    riwayat: List<Transaksi>,
    pengaturan: PengaturanApp,
    tema: TemaWarna,
    onSimpanDompetKustom: (List<DompetItem>) -> Unit,
    onTutup: () -> Unit
) {
    var nama by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(EMOJI_DOMPET.first()) }
    var kustom by remember { mutableStateOf(pengaturan.dompetKustom) }
    val saldoMap = remember(riwayat, kustom) {
        saldoPerDompet(riwayat, pengaturan.copy(dompetKustom = kustom))
    }
    val semua = remember(kustom) { (DOMPET_DEFAULT + kustom).distinctBy { it.id } }

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        SheetHandle()
        SheetHeader("💳 Dompet & Sumber Dana", onTutup)
        Text(
            "Pantau saldo di tiap rekening/e-wallet dan tambahkan dompet kustom sesuai kebutuhan.",
            color = Color(0xB3FFFFFF),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(12.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            semua.forEach { d ->
                val s = saldoMap[d.id] ?: 0L
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x1EFFFFFF))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(d.emoji, fontSize = 18.sp)
                        Column {
                            Text(d.nama, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (d.bawaan) "Dompet bawaan" else "Dompet kustom",
                                color = Color(0x99FFFFFF),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            tampilNominal(s, pengaturan.sembunyikanSaldo),
                            color = if (s < 0L) Color(0xFFFCA5A5) else tema.aksen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (!d.bawaan) {
                            IconButton(
                                onClick = { kustom = kustom.filterNot { it.id == d.id } },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus dompet", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Tambah Dompet Baru", color = Color(0xCCFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EMOJI_DOMPET.forEach { e ->
                val aktif = emoji == e
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (aktif) tema.aksen.copy(alpha = 0.35f) else Color(0x1FFFFFFF))
                        .border(if (aktif) 1.5.dp else 1.dp, if (aktif) tema.aksen else Color(0x33FFFFFF), CircleShape)
                        .clickable { emoji = e },
                    contentAlignment = Alignment.Center
                ) { Text(e, fontSize = 15.sp) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = nama,
                onValueChange = { nama = it.take(18) },
                label = { Text("Nama dompet (misal: Mandiri)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            FilledTonalIconButton(onClick = {
                val bersih = nama.trim()
                if (bersih.isNotEmpty()) {
                    val idBaru = bersih.lowercase().replace(Regex("[^a-z0-9]+"), "_") + "_" + (System.currentTimeMillis() % 1000)
                    kustom = kustom + DompetItem(id = idBaru, nama = bersih, emoji = emoji, bawaan = false)
                    nama = ""
                }
            }) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah dompet")
            }
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                onSimpanDompetKustom(kustom)
                onTutup()
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = tema.aksen, contentColor = Color(0xFF042F2E)),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Simpan Dompet", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
    }
}

// =========================
// 2. TEMPLATE TRANSAKSI CEPAT (1-TAP PRESET)
// =========================
@Composable
fun DialogTemplate(
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp,
    tema: TemaWarna,
    onSimpan: (List<TemplateTransaksi>) -> Unit,
    onTutup: () -> Unit
) {
    var daftar by remember { mutableStateOf(pengaturan.templateTransaksi) }
    var nama by remember { mutableStateOf("") }
    var jenis by remember { mutableStateOf("Tambah") }
    var nominal by remember { mutableStateOf("20000") }
    var kategori by remember { mutableStateOf(kategoriUntuk("Tambah", pengaturan).first()) }
    var dompetId by remember { mutableStateOf("tunai") }
    var targetId by remember { mutableStateOf<String?>(null) }

    val daftarKategori = kategoriUntuk(jenis, pengaturan)
    LaunchedEffect(jenis) {
        if (kategori !in daftarKategori) kategori = daftarKategori.first()
    }
    val dompetList = remember(pengaturan.dompetKustom) { daftarDompet(pengaturan) }

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        SheetHandle()
        SheetHeader("⚡ Template Transaksi Cepat", onTutup)
        Text(
            "Simpan preset agar bisa catat nabung/jajan harian cukup 1 tap dari Beranda.",
            color = Color(0xB3FFFFFF),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (daftar.isNotEmpty()) {
                daftar.forEach { t ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x1EFFFFFF))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("${t.emoji} ${t.nama}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${if (t.judul == "Tambah") "Nabung" else "Ambil"} ${rupiah(t.jumlah)} • ${t.kategori} • ${dompetUntuk(t.dompetId, pengaturan).nama}",
                                color = Color(0xB3FFFFFF),
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = { daftar = daftar.filterNot { it.id == t.id } },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = Color(0x26FFFFFF))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = jenis == "Tambah", onClick = { jenis = "Tambah" }, label = { Text("Nabung") })
                FilterChip(selected = jenis == "Ambil", onClick = { jenis = "Ambil" }, label = { Text("Ambil") })
            }
            OutlinedTextField(
                value = nama,
                onValueChange = { nama = it.take(22) },
                label = { Text("Nama preset (misal: Nabung Pagi)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = nominal,
                onValueChange = { nominal = it.filter { c -> c.isDigit() }.take(13) },
                visualTransformation = TitikRibuan,
                prefix = { Text("Rp ") },
                label = { Text("Nominal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                daftarKategori.forEach { k ->
                    FilterChip(
                        selected = kategori == k,
                        onClick = { kategori = k },
                        label = { Text("${emojiUntukKategori(k, pengaturan)} $k", fontSize = 11.sp) }
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                dompetList.forEach { d ->
                    FilterChip(
                        selected = dompetId == d.id,
                        onClick = { dompetId = d.id },
                        label = { Text("${d.emoji} ${d.nama}", fontSize = 11.sp) }
                    )
                }
            }
            if (targets.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = targetId == null, onClick = { targetId = null }, label = { Text("Umum", fontSize = 11.sp) })
                    targets.forEach { tgt ->
                        FilterChip(
                            selected = targetId == tgt.id,
                            onClick = { targetId = tgt.id },
                            label = { Text("${tgt.emoji} ${tgt.nama}", fontSize = 11.sp) }
                        )
                    }
                }
            }
            FilledTonalButton(
                onClick = {
                    val j = nominal.toLongOrNull() ?: 0L
                    val n = nama.trim().ifBlank { "$kategori ${labelNominalCepat(j).removePrefix("+")}" }
                    if (j > 0L) {
                        daftar = daftar + TemplateTransaksi(
                            nama = n,
                            judul = jenis,
                            jumlah = j,
                            kategori = kategori,
                            targetId = targetId,
                            dompetId = dompetId,
                            emoji = if (jenis == "Tambah") "⚡" else "🍜"
                        )
                        nama = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Tambah Template")
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                onSimpan(daftar)
                onTutup()
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = tema.aksen, contentColor = Color(0xFF042F2E)),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Simpan Template", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
    }
}

// =========================
// 3. ALOKASI OTOMATIS (SPLIT NABUNG)
// =========================
@Composable
fun DialogAlokasiOtomatis(
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp,
    tema: TemaWarna,
    onSimpan: (List<AturanAlokasi>) -> Unit,
    onTutup: () -> Unit
) {
    var daftar by remember { mutableStateOf(pengaturan.aturanAlokasi) }
    var nama by remember { mutableStateOf("") }
    var kategoriPemicu by remember { mutableStateOf("Gaji") }
    val persenMap = remember(targets) {
        mutableStateMapOf<String, Int>().apply {
            if (targets.isNotEmpty()) {
                val per = (100 / targets.size).coerceAtLeast(1)
                targets.forEachIndexed { idx, t ->
                    put(t.id, if (idx == targets.lastIndex) (100 - per * idx).coerceAtLeast(0) else per)
                }
            }
        }
    }
    var pesan by remember { mutableStateOf("") }
    val totalPersen = targets.sumOf { persenMap[it.id] ?: 0 }

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        SheetHandle()
        SheetHeader("🔀 Alokasi Otomatis", onTutup)
        Text(
            "Buat aturan pembagian otomatis saat mencatat tabungan masuk (misal: Gaji → 50% Dana Darurat, 50% Liburan).",
            color = Color(0xB3FFFFFF),
            fontSize = 12.sp
        )
        Spacer(Modifier.height(10.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (daftar.isNotEmpty()) {
                daftar.forEach { aturan ->
                    val ringkas = aturan.pembagian.mapNotNull { item ->
                        val tgt = targets.firstOrNull { it.id == item.targetId } ?: return@mapNotNull null
                        "${tgt.emoji} ${item.persen}%"
                    }.joinToString(" • ")
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x1EFFFFFF))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(aturan.nama, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Pemicu: ${aturan.kategoriPemicu} • $ringkas", color = Color(0xB3FFFFFF), fontSize = 11.sp)
                        }
                        IconButton(
                            onClick = { daftar = daftar.filterNot { it.id == aturan.id } },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                        }
                    }
                }
                HorizontalDivider(color = Color(0x26FFFFFF))
            }

            if (targets.size < 2) {
                Text(
                    "Tambahkan minimal 2 target tabungan terlebih dahulu untuk membuat aturan alokasi.",
                    color = Color(0xFFFDE68A),
                    fontSize = 12.sp
                )
            } else {
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it.take(24) },
                    label = { Text("Nama aturan (misal: Bagi Gaji)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kategori Pemicu", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("Semua") + kategoriUntuk("Tambah", pengaturan)).forEach { k ->
                        FilterChip(
                            selected = kategoriPemicu == k,
                            onClick = { kategoriPemicu = k },
                            label = { Text(k, fontSize = 11.sp) }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pembagian Persen", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                    Text(
                        "Total: $totalPersen%",
                        color = if (totalPersen == 100) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                targets.forEach { tgt ->
                    val valP = persenMap[tgt.id] ?: 0
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${tgt.emoji} ${tgt.nama}", color = Color.White, fontSize = 12.sp)
                            Text("$valP%", color = tema.aksen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = valP.toFloat(),
                            onValueChange = { persenMap[tgt.id] = (it.toInt() / 5) * 5; pesan = "" },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(thumbColor = tema.aksen, activeTrackColor = tema.aksen)
                        )
                    }
                }
                if (pesan.isNotEmpty()) Text(pesan, color = Color(0xFFFCA5A5), fontSize = 12.sp)
                FilledTonalButton(
                    onClick = {
                        val pembagian = targets.mapNotNull { t ->
                            val p = persenMap[t.id] ?: 0
                            if (p > 0) AturanAlokasiItem(t.id, p) else null
                        }
                        if (pembagian.isEmpty() || totalPersen != 100) {
                            pesan = "Total persentase harus tepat 100%."
                        } else {
                            daftar = daftar + AturanAlokasi(
                                nama = nama.trim().ifBlank { "Aturan $kategoriPemicu" },
                                kategoriPemicu = kategoriPemicu,
                                pembagian = pembagian
                            )
                            nama = ""
                            pesan = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Aturan")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                onSimpan(daftar)
                onTutup()
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = tema.aksen, contentColor = Color(0xFF042F2E)),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Simpan Aturan", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(4.dp))
    }
}

// =========================
// 4. TANTANGAN NABUNG (SAVINGS CHALLENGE)
// =========================
@Composable
fun DialogTantangan(
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp,
    tema: TemaWarna,
    onToggleItem: (tantanganId: String, indeks: Int, catatTransaksi: Boolean) -> Unit,
    onSimpanDaftar: (List<TantanganNabung>) -> Unit,
    onTutup: () -> Unit
) {
    var modeTambah by remember { mutableStateOf(pengaturan.tantanganList.isEmpty()) }
    var tantanganAktifId by remember(pengaturan.tantanganList) {
        mutableStateOf(pengaturan.tantanganList.firstOrNull()?.id)
    }
    var namaBaru by remember { mutableStateOf("Tantangan 30 Hari") }
    var jenisBaru by remember { mutableStateOf("30_HARI") }
    var nominalBaru by remember { mutableStateOf("20000") }
    var targetIdBaru by remember { mutableStateOf<String?>(null) }

    val tantanganAktif = pengaturan.tantanganList.firstOrNull { it.id == tantanganAktifId }
        ?: pengaturan.tantanganList.firstOrNull()

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        SheetHandle()
        SheetHeader("🏆 Tantangan Nabung", onTutup)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !modeTambah,
                onClick = { modeTambah = false },
                enabled = pengaturan.tantanganList.isNotEmpty(),
                label = { Text("Daftar (${pengaturan.tantanganList.size})") }
            )
            FilterChip(
                selected = modeTambah,
                onClick = { modeTambah = true },
                label = { Text("+ Buat Baru") }
            )
        }
        Spacer(Modifier.height(10.dp))

        if (modeTambah) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("30_HARI", "30 Hari", "Tantangan 30 Hari"),
                        Triple("52_MINGGU", "52 Minggu", "Tantangan 52 Minggu"),
                        Triple("GRID_BEBAS", "Grid 20 Kotak", "Tabungan Grid 20")
                    ).forEach { (kode, label, defaultNama) ->
                        FilterChip(
                            selected = jenisBaru == kode,
                            onClick = {
                                jenisBaru = kode
                                namaBaru = defaultNama
                                nominalBaru = if (kode == "52_MINGGU") "10000" else "20000"
                            },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = namaBaru,
                    onValueChange = { namaBaru = it.take(28) },
                    label = { Text("Nama tantangan") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nominalBaru,
                    onValueChange = { nominalBaru = it.filter { c -> c.isDigit() }.take(10) },
                    visualTransformation = TitikRibuan,
                    prefix = { Text("Rp ") },
                    label = {
                        Text(if (jenisBaru == "52_MINGGU") "Kelipatan minggu (misal Rp10.000)" else "Nominal per kotak")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (targets.isNotEmpty()) {
                    Text("Masuk ke target (opsional)", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = targetIdBaru == null, onClick = { targetIdBaru = null }, label = { Text("Umum", fontSize = 11.sp) })
                        targets.forEach { t ->
                            FilterChip(
                                selected = targetIdBaru == t.id,
                                onClick = { targetIdBaru = t.id },
                                label = { Text("${t.emoji} ${t.nama}", fontSize = 11.sp) }
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        val nom = nominalBaru.toLongOrNull() ?: 0L
                        if (nom > 0L) {
                            val totalKotak = when (jenisBaru) {
                                "52_MINGGU" -> 52
                                "GRID_BEBAS" -> 20
                                else -> 30
                            }
                            val baru = TantanganNabung(
                                id = UUID.randomUUID().toString(),
                                nama = namaBaru.trim().ifBlank { "Tantangan Baru" },
                                jenis = jenisBaru,
                                nominalPerItem = nom,
                                totalItem = totalKotak,
                                targetId = targetIdBaru
                            )
                            onSimpanDaftar(pengaturan.tantanganList + baru)
                            tantanganAktifId = baru.id
                            modeTambah = false
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = tema.aksen, contentColor = Color(0xFF042F2E)),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Mulai Tantangan", fontWeight = FontWeight.Bold)
                }
            }
        } else if (tantanganAktif != null) {
            if (pengaturan.tantanganList.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pengaturan.tantanganList.forEach { c ->
                        FilterChip(
                            selected = c.id == tantanganAktif.id,
                            onClick = { tantanganAktifId = c.id },
                            label = { Text(c.nama, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            val pct = if (tantanganAktif.totalItem > 0) {
                (tantanganAktif.itemSelesai.size.toFloat() / tantanganAktif.totalItem).coerceIn(0f, 1f)
            } else 0f

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(tantanganAktif.nama, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${tantanganAktif.itemSelesai.size}/${tantanganAktif.totalItem} • ${tampilNominal(tantanganAktif.totalTerkumpul, pengaturan.sembunyikanSaldo)} / ${tampilNominal(tantanganAktif.totalTarget, pengaturan.sembunyikanSaldo)}",
                        color = tema.aksen,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = {
                    onSimpanDaftar(pengaturan.tantanganList.filterNot { it.id == tantanganAktif.id })
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus tantangan", tint = Color(0xFFFCA5A5))
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(pct).fillMaxHeight().background(tema.aksen))
            }
            Spacer(Modifier.height(6.dp))
            Text("Tap kotak untuk menandai selesai & otomatis catat tabungan.", color = Color(0xAAFFFFFF), fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))

            val kolom = 5
            val rows = (1..tantanganAktif.totalItem).chunked(kolom)
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowItems.forEach { idx ->
                            val selesai = idx in tantanganAktif.itemSelesai
                            val nomItem = tantanganAktif.nominalUntukItem(idx)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selesai) tema.aksen else Color(0x1FFFFFFF))
                                    .border(0.8.dp, if (selesai) tema.aksen else Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                                    .clickable { onToggleItem(tantanganAktif.id, idx, !selesai) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (selesai) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF042F2E), modifier = Modifier.size(16.dp))
                                    } else {
                                        Text("#$idx", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(
                                        labelNominalCepat(nomItem).removePrefix("+"),
                                        color = if (selesai) Color(0xFF042F2E) else Color(0xCCFFFFFF),
                                        fontSize = 9.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        repeat(kolom - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

// =========================
// 5. KALKULATOR SIMULASI TARGET
// =========================
@Composable
fun DialogSimulasiTarget(
    targets: List<TargetTabungan>,
    terkumpulMap: Map<String, Long>,
    tema: TemaWarna,
    onTutup: () -> Unit
) {
    var nominalTeks by remember { mutableStateOf(targets.firstOrNull()?.nominal?.toString() ?: "5000000") }
    var terkumpulTeks by remember {
        mutableStateOf(targets.firstOrNull()?.let { (terkumpulMap[it.id] ?: 0L).toString() } ?: "0")
    }
    var durasiHari by remember { mutableStateOf(180f) }

    val hasil = remember(nominalTeks, terkumpulTeks, durasiHari) {
        hitungSimulasiTarget(
            nominalTarget = nominalTeks.toLongOrNull() ?: 0L,
            terkumpul = terkumpulTeks.toLongOrNull() ?: 0L,
            durasiHari = durasiHari.toInt().coerceAtLeast(1)
        )
    }

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        SheetHandle()
        SheetHeader("🧮 Kalkulator Simulasi Target", onTutup)

        if (targets.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                targets.forEach { t ->
                    FilterChip(
                        selected = nominalTeks == t.nominal.toString(),
                        onClick = {
                            nominalTeks = t.nominal.toString()
                            terkumpulTeks = (terkumpulMap[t.id] ?: 0L).toString()
                        },
                        label = { Text("${t.emoji} ${t.nama}", fontSize = 11.sp) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = nominalTeks,
            onValueChange = { nominalTeks = it.filter { c -> c.isDigit() }.take(13) },
            visualTransformation = TitikRibuan,
            prefix = { Text("Rp ") },
            label = { Text("Nominal Target") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = terkumpulTeks,
            onValueChange = { terkumpulTeks = it.filter { c -> c.isDigit() }.take(13) },
            visualTransformation = TitikRibuan,
            prefix = { Text("Rp ") },
            label = { Text("Sudah Terkumpul") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Durasi Waktu", color = Color(0xCCFFFFFF), fontSize = 13.sp)
            Text(
                "${durasiHari.toInt()} hari (~${String.format("%.1f", durasiHari / 30f)} bln)",
                color = tema.aksen,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = durasiHari,
            onValueChange = { durasiHari = it },
            valueRange = 7f..730f,
            colors = SliderDefaults.colors(thumbColor = tema.aksen, activeTrackColor = tema.aksen)
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(30 to "1 Bln", 90 to "3 Bln", 180 to "6 Bln", 365 to "1 Thn", 730 to "2 Thn").forEach { (h, lbl) ->
                FilterChip(selected = durasiHari.toInt() == h, onClick = { durasiHari = h.toFloat() }, label = { Text(lbl, fontSize = 11.sp) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x22FFFFFF))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hasil.sisa == 0L) {
                Text("Target sudah tercapai! 🎉", color = Color(0xFF6EE7B7), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            } else {
                Text("Sisa yang dibutuhkan: ${rupiah(hasil.sisa)}", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                Text("• Per hari: ${rupiah(hasil.perHari)}", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("• Per minggu: ${rupiah(hasil.perMinggu)}", color = tema.aksen, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("• Per bulan: ${rupiah(hasil.perBulan)}", color = Color(0xFF6EE7B7), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ColumnScope.SheetHandle() {
    Box(
        Modifier
            .align(Alignment.CenterHorizontally)
            .width(40.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(Color(0x55FFFFFF))
    )
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun SheetHeader(judul: String, onTutup: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(judul, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        IconButton(onClick = onTutup) {
            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
        }
    }
}
