package id.tabungku.app

import android.app.DatePickerDialog
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToLong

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

fun labelNominalCepat(nilai: Long): String = when {
    nilai >= 1_000_000L -> "+${nilai / 1_000_000L}jt"
    nilai >= 1_000L -> "+${nilai / 1_000L}rb"
    else -> "+$nilai"
}

// Helper background sheet kaca modern yang selaras dengan tema aktif
@Composable
fun GlassSheetContainer(
    tema: TemaWarna,
    onTutup: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetBg = remember(tema.nama) {
        Brush.verticalGradient(
            listOf(
                tema.latar[1].copy(alpha = 0.96f),
                tema.latar[0].copy(alpha = 0.98f)
            )
        )
    }
    val sheetBorder = remember(tema.nama) {
        Brush.verticalGradient(
            listOf(Color(0x88FFFFFF), Color(0x22FFFFFF), Color(0x10FFFFFF))
        )
    }
    val bentuk = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

    Dialog(
        onDismissRequest = onTutup,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTutup
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .imePadding()
                    .navigationBarsPadding()
                    .clip(bentuk)
                    .background(sheetBg)
                    .border(1.dp, sheetBorder, bentuk)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                content = content
            )
        }
    }
}

@Composable
fun DialogTransaksi(
    jenisAwal: String,
    transaksiEdit: Transaksi?,
    targetDefaultId: String?,
    targets: List<TargetTabungan>,
    saldoSaatIni: Long,
    pengaturan: PengaturanApp,
    tema: TemaWarna,
    onSimpan: (
        jenis: String,
        nominal: Long,
        kategori: String,
        catatan: String,
        targetId: String?,
        lampiranPath: String?,
        dompetId: String
    ) -> String?,
    onSimpanSplit: (
        nominalTotal: Long,
        kategori: String,
        catatan: String,
        alokasi: List<Pair<String, Long>>,
        lampiranPath: String?,
        dompetId: String
    ) -> String?,
    onHapus: (() -> Unit)?,
    onTutup: () -> Unit
) {
    val context = LocalContext.current
    val sembunyikanSaldo = pengaturan.sembunyikanSaldo
    val aksen = tema.aksen
    val bisaSplit = transaksiEdit == null && targets.size >= 2

    // modeTab: "Tambah", "Ambil", atau "Split"
    var modeTab by remember(transaksiEdit, jenisAwal) {
        mutableStateOf(transaksiEdit?.judul ?: jenisAwal)
    }
    val jenisEfektif = if (modeTab == "Ambil") "Ambil" else "Tambah"

    var nominal by remember(transaksiEdit) {
        mutableStateOf(transaksiEdit?.jumlah?.toString().orEmpty())
    }
    var kategori by remember(transaksiEdit, jenisAwal) {
        mutableStateOf(
            transaksiEdit?.kategori ?: kategoriUntuk(
                transaksiEdit?.judul ?: jenisAwal,
                pengaturan
            ).first()
        )
    }
    var catatan by remember(transaksiEdit) {
        mutableStateOf(transaksiEdit?.catatan.orEmpty())
    }
    var targetId by remember(transaksiEdit, targetDefaultId) {
        mutableStateOf(transaksiEdit?.targetId ?: targetDefaultId)
    }
    var dompetId by remember(transaksiEdit) {
        mutableStateOf(transaksiEdit?.dompetId?.ifBlank { "tunai" } ?: "tunai")
    }
    var lampiranPath by remember(transaksiEdit) {
        mutableStateOf(transaksiEdit?.lampiranPath)
    }
    val listDompet = remember(pengaturan.dompetKustom) { daftarDompet(pengaturan) }
    var pesan by remember { mutableStateOf("") }
    var konfirmasiHapus by remember { mutableStateOf(false) }

    // Bobot persen untuk mode Split
    val persenSplit = remember(targets) {
        mutableStateMapOf<String, Float>().apply {
            if (targets.isNotEmpty()) {
                val rata = (100f / targets.size)
                targets.forEach { put(it.id, rata) }
            }
        }
    }

    val daftarKategori = kategoriUntuk(jenisEfektif, pengaturan)
    LaunchedEffect(jenisEfektif) {
        if (kategori !in daftarKategori) kategori = daftarKategori.first()
    }

    val scope = rememberCoroutineScope()
    val pilihFotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { simpanGambarStruk(context, uri) }
                if (saved != null) lampiranPath = saved else pesan = "Gagal memuat gambar struk."
            }
        }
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
                    Text("Hapus", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { konfirmasiHapus = false }) { Text("Batal") }
            }
        )
        return
    }

    val warnaMode = if (modeTab == "Ambil") Color(0xFFFCA5A5) else aksen

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        // Drag handle tipis ala iOS
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color(0x55FFFFFF))
        )
        Spacer(Modifier.height(14.dp))

        // Header modern dengan ikon bercahaya & tombol tutup
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(warnaMode.copy(alpha = 0.22f))
                    .border(1.dp, warnaMode.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (modeTab) {
                        "Ambil" -> "−"
                        "Split" -> "⇄"
                        else -> "＋"
                    },
                    color = warnaMode,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = when {
                        transaksiEdit != null -> "Edit Transaksi"
                        modeTab == "Split" -> "Split ke Target"
                        modeTab == "Ambil" -> "Ambil Tabungan"
                        else -> "Nabung"
                    },
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Saldo: ${tampilNominal(saldoSaatIni, sembunyikanSaldo)}",
                    color = Color(0xB8FFFFFF),
                    fontSize = 12.sp
                )
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0x22FFFFFF))
                    .border(1.dp, Color(0x33FFFFFF), CircleShape)
                    .clickable(onClick = onTutup),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Tutup",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Segmented glass toggle (Nabung | Ambil | Split)
        val opsiMode = if (bisaSplit) listOf("Tambah", "Ambil", "Split") else listOf("Tambah", "Ambil")
        Row(
            Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Color(0x1FFFFFFF))
                .border(1.dp, Color(0x30FFFFFF), CircleShape)
                .padding(4.dp)
        ) {
            opsiMode.forEach { opsi ->
                val aktif = modeTab == opsi
                val warnaBg = when {
                    !aktif -> Color.Transparent
                    opsi == "Ambil" -> Color(0x4DF87171)
                    else -> Color(0x38FFFFFF)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(warnaBg)
                        .border(
                            width = if (aktif) 1.dp else 0.dp,
                            color = if (aktif) Color(0x55FFFFFF) else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable { modeTab = opsi; pesan = "" }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (opsi) {
                            "Tambah" -> "Nabung"
                            "Ambil" -> "Ambil"
                            else -> "Split"
                        },
                        color = if (aktif) Color.White else Color(0xAAFFFFFF),
                        fontSize = 13.sp,
                        fontWeight = if (aktif) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 430.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero nominal input card ala fintech modern
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0x22FFFFFF))
                    .border(1.2.dp, warnaMode.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (modeTab == "Ambil") "Jumlah yang diambil" else "Jumlah tabungan",
                    color = Color(0xB8FFFFFF),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Rp",
                        color = warnaMode,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(contentAlignment = Alignment.Center) {
                        if (nominal.isEmpty()) {
                            Text(
                                "0",
                                color = Color(0x66FFFFFF),
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        BasicTextField(
                            value = nominal,
                            onValueChange = {
                                nominal = it.filter { c -> c.isDigit() }.take(13)
                                pesan = ""
                            },
                            singleLine = true,
                            visualTransformation = TitikRibuan,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            cursorBrush = SolidColor(warnaMode),
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier.widthIn(min = 60.dp, max = 260.dp)
                        )
                    }
                }
            }

            // Quick Add Glass Chips + Reset
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NOMINAL_CEPAT.forEach { tambah ->
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(Color(0x20FFFFFF))
                            .border(1.dp, Color(0x38FFFFFF), CircleShape)
                            .clickable {
                                val sekarang = nominal.toLongOrNull() ?: 0L
                                val baru = (sekarang + tambah).coerceAtMost(999_999_999_999L)
                                nominal = baru.toString()
                                pesan = ""
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            labelNominalCepat(tambah),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (nominal.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0x22FFFFFF))
                            .border(1.dp, Color(0x33FFFFFF), CircleShape)
                            .clickable { nominal = "" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Reset nominal",
                            tint = Color(0xDDFFFFFF),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Kategori Pills (mendukung kategori kustom)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kategori", fontSize = 12.sp, color = Color(0xB8FFFFFF), fontWeight = FontWeight.Medium)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    daftarKategori.forEach { item ->
                        val aktif = kategori == item
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (aktif) warnaMode.copy(alpha = 0.28f) else Color(0x18FFFFFF))
                                .border(
                                    width = if (aktif) 1.4.dp else 1.dp,
                                    color = if (aktif) warnaMode else Color(0x30FFFFFF),
                                    shape = CircleShape
                                )
                                .clickable { kategori = item }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                "${emojiUntukKategori(item, pengaturan)} $item",
                                color = if (aktif) Color.White else Color(0xCCFFFFFF),
                                fontSize = 13.sp,
                                fontWeight = if (aktif) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Target Selector atau Split Target Otomatis
            if (modeTab == "Split") {
                val totalAngka = nominal.toLongOrNull() ?: 0L
                val totalBobot = targets.sumOf { (persenSplit[it.id] ?: 0f).toDouble() }.coerceAtLeast(1.0)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0x1CFFFFFF))
                        .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Pembagian Otomatis ke Target",
                        color = aksen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    targets.forEach { t ->
                        val bobot = persenSplit[t.id] ?: 0f
                        val rasio = (bobot / totalBobot).toFloat()
                        val bagianRupiah = (totalAngka * rasio).roundToLong()
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${t.emoji} ${t.nama}",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${(rasio * 100).toInt()}% • ${rupiah(bagianRupiah)}",
                                    color = aksen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Slider(
                                value = bobot,
                                onValueChange = { persenSplit[t.id] = it },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = aksen,
                                    activeTrackColor = aksen,
                                    inactiveTrackColor = Color(0x33FFFFFF)
                                )
                            )
                        }
                    }
                }
            } else if (targets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Target Tabungan (opsional)", fontSize = 12.sp, color = Color(0xB8FFFFFF), fontWeight = FontWeight.Medium)
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val umumAktif = targetId == null
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (umumAktif) Color(0x38FFFFFF) else Color(0x18FFFFFF))
                                .border(
                                    width = if (umumAktif) 1.4.dp else 1.dp,
                                    color = if (umumAktif) Color.White else Color(0x30FFFFFF),
                                    shape = CircleShape
                                )
                                .clickable { targetId = null }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                "Umum",
                                color = if (umumAktif) Color.White else Color(0xCCFFFFFF),
                                fontSize = 13.sp,
                                fontWeight = if (umumAktif) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                        targets.forEach { t ->
                            val aktif = targetId == t.id
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(if (aktif) aksen.copy(alpha = 0.28f) else Color(0x18FFFFFF))
                                    .border(
                                        width = if (aktif) 1.4.dp else 1.dp,
                                        color = if (aktif) aksen else Color(0x30FFFFFF),
                                        shape = CircleShape
                                    )
                                    .clickable { targetId = t.id }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    "${t.emoji} ${t.nama}",
                                    color = if (aktif) Color.White else Color(0xCCFFFFFF),
                                    fontSize = 13.sp,
                                    fontWeight = if (aktif) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Pilih Dompet / Sumber Dana
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Dompet / Sumber Dana", fontSize = 12.sp, color = Color(0xB8FFFFFF), fontWeight = FontWeight.Medium)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listDompet.forEach { d ->
                        val aktif = dompetId == d.id
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (aktif) aksen.copy(alpha = 0.28f) else Color(0x18FFFFFF))
                                .border(
                                    width = if (aktif) 1.4.dp else 1.dp,
                                    color = if (aktif) aksen else Color(0x30FFFFFF),
                                    shape = CircleShape
                                )
                                .clickable { dompetId = d.id }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                "${d.emoji} ${d.nama}",
                                color = if (aktif) Color.White else Color(0xCCFFFFFF),
                                fontSize = 12.sp,
                                fontWeight = if (aktif) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Tombol cepat terapkan aturan alokasi otomatis jika cocok dengan kategori
            if (transaksiEdit == null && modeTab == "Tambah" && targets.size >= 2) {
                val aturanCocok = pengaturan.aturanAlokasi.firstOrNull {
                    it.aktif && (it.kategoriPemicu == "Semua" || it.kategoriPemicu.equals(kategori, ignoreCase = true))
                }
                if (aturanCocok != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(aksen.copy(alpha = 0.16f))
                            .border(1.dp, aksen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .clickable {
                                targets.forEach { t -> persenSplit[t.id] = 0f }
                                aturanCocok.pembagian.forEach { item ->
                                    persenSplit[item.targetId] = item.persen.toFloat()
                                }
                                modeTab = "Split"
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "🔀 Pakai aturan \"${aturanCocok.nama}\"",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Terapkan", color = aksen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Input catatan bergaya kaca + Lampiran Struk
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Catatan & Bukti Struk (opsional)", fontSize = 12.sp, color = Color(0xB8FFFFFF), fontWeight = FontWeight.Medium)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x1AFFFFFF))
                        .border(1.dp, Color(0x30FFFFFF), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        if (catatan.isEmpty()) {
                            Text(
                                "Misal: Gaji bulanan, sisih jajan...",
                                color = Color(0x77FFFFFF),
                                fontSize = 14.sp
                            )
                        }
                        BasicTextField(
                            value = catatan,
                            onValueChange = { catatan = it.take(80) },
                            singleLine = true,
                            cursorBrush = SolidColor(warnaMode),
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0x26FFFFFF))
                            .clickable { pilihFotoLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = "Lampirkan foto struk",
                            tint = if (lampiranPath != null) aksen else Color(0xCCFFFFFF),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Pratinjau struk bila ada
                val previewDimuat by produceState<android.graphics.Bitmap?>(null, lampiranPath) {
                    value = withContext(Dispatchers.IO) {
                        lampiranPath?.takeIf { File(it).exists() }
                            ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
                    }
                }
                val previewBmp = previewDimuat
                if (previewBmp != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Foto struk",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0x99000000))
                                .clickable { lampiranPath = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Hapus struk",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (pesan.isNotEmpty()) {
                Text(
                    pesan,
                    color = Color(0xFFFCA5A5),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Baris Tombol Aksi Utama (Full-width CTA Pill)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (transaksiEdit != null && onHapus != null) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0x33EF4444))
                        .border(1.dp, Color(0x66FCA5A5), CircleShape)
                        .clickable { konfirmasiHapus = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Hapus transaksi",
                        tint = Color(0xFFFCA5A5)
                    )
                }
            }
            Button(
                onClick = {
                    val angka = nominal.toLongOrNull()
                    if (angka == null || angka <= 0L) {
                        pesan = "Masukkan nominal yang benar."
                        return@Button
                    }
                    val error = if (modeTab == "Split") {
                        val totalBobot = targets.sumOf { (persenSplit[it.id] ?: 0f).toDouble() }
                        if (totalBobot <= 0.0) {
                            "Atur minimal satu persentase target di atas 0%."
                        } else {
                            var sisa = angka
                            val list = targets.mapNotNull { t ->
                                val b = (persenSplit[t.id] ?: 0f).toDouble()
                                if (b <= 0.0) null else t.id to b
                            }
                            val alokasi = list.mapIndexed { idx, (tid, b) ->
                                if (idx == list.lastIndex) {
                                    tid to sisa.coerceAtLeast(0L)
                                } else {
                                    val bagian = (angka * (b / totalBobot)).roundToLong().coerceAtMost(sisa)
                                    sisa -= bagian
                                    tid to bagian
                                }
                            }.filter { it.second > 0L }
                            if (alokasi.isEmpty()) "Alokasi split kosong."
                            else onSimpanSplit(angka, kategori, catatan.trim(), alokasi, lampiranPath, dompetId)
                        }
                    } else {
                        onSimpan(jenisEfektif, angka, kategori, catatan.trim(), targetId, lampiranPath, dompetId)
                    }
                    if (error != null) pesan = error
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = warnaMode,
                    contentColor = Color(0xFF042F2E)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text(
                    text = when {
                        transaksiEdit != null -> "Simpan Perubahan"
                        modeTab == "Split" -> "Bagikan ke Target"
                        modeTab == "Ambil" -> "Simpan Pengambilan"
                        else -> "Simpan Tabungan"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun DialogTarget(
    targetEdit: TargetTabungan?,
    tema: TemaWarna,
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

    GlassSheetContainer(tema = tema, onTutup = onTutup) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(Color(0x55FFFFFF))
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                if (targetEdit == null) "Target Baru" else "Edit Target",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0x22FFFFFF))
                    .clickable(onClick = onTutup),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(12.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Ikon Target", fontSize = 12.sp, color = Color(0xB8FFFFFF))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EMOJI_TARGET.forEach { simbol ->
                    val dipilih = emoji == simbol
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (dipilih) tema.aksen.copy(alpha = 0.28f) else Color(0x1CFFFFFF))
                            .border(
                                width = if (dipilih) 1.5.dp else 1.dp,
                                color = if (dipilih) tema.aksen else Color(0x30FFFFFF),
                                shape = CircleShape
                            )
                            .clickable { emoji = simbol },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(simbol, fontSize = 20.sp)
                    }
                }
            }

            OutlinedTextField(
                value = nama,
                onValueChange = { nama = it.take(40); pesan = "" },
                label = { Text("Nama Target") },
                placeholder = { Text("Misal: HP Baru, Liburan") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Tenggat Waktu (opsional)", fontSize = 12.sp, color = Color(0xB8FFFFFF))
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
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(deadline?.let { formatTanggalPendek(it) } ?: "Pilih Tanggal")
                }
                if (deadline != null) {
                    IconButton(onClick = { deadline = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Hapus tenggat", tint = Color.White)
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

        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (targetEdit != null && onHapus != null) {
                Box(
                    Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0x33EF4444))
                        .border(1.dp, Color(0x66FCA5A5), CircleShape)
                        .clickable { konfirmasiHapus = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Hapus target", tint = Color(0xFFFCA5A5))
                }
            }
            Button(
                onClick = {
                    val namaBersih = nama.trim()
                    val angka = nominal.toLongOrNull()
                    if (namaBersih.isEmpty()) {
                        pesan = "Nama target tidak boleh kosong."
                        return@Button
                    }
                    if (angka == null || angka <= 0L) {
                        pesan = "Masukkan nominal target yang benar."
                        return@Button
                    }
                    onSimpan(namaBersih, angka, emoji, deadline)
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = tema.aksen, contentColor = Color(0xFF042F2E)),
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Text("Simpan Target", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun DialogBackup(
    jumlahTransaksi: Int,
    jumlahTarget: Int,
    autoBackupAktif: Boolean,
    autoBackupTerakhir: Long,
    onEksporCsv: () -> Unit,
    onImporCsv: () -> Unit,
    onEksporJson: () -> Unit,
    onEksporPdf: (tahun: Int?, bulan: Int?) -> Unit,
    onEksporKartuPng: () -> Unit,
    onImporJson: () -> Unit,
    onAturAutoBackup: () -> Unit,
    onTutup: () -> Unit
) {
    val calSekarang = remember { Calendar.getInstance() }
    var modePdf by remember { mutableStateOf("BulanIni") } // "BulanIni", "BulanLalu", "Semua"

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Laporan, Ekspor & Backup") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Tersimpan $jumlahTransaksi transaksi dan $jumlahTarget target tabungan.",
                    fontSize = 13.sp,
                    color = Color(0xB3FFFFFF)
                )
                Text("Periode Laporan PDF:", fontSize = 12.sp, color = Color(0xCCFFFFFF))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "BulanIni" to "Bulan Ini",
                        "BulanLalu" to "Bulan Lalu",
                        "Semua" to "Semua"
                    ).forEach { (kode, label) ->
                        FilterChip(
                            selected = modePdf == kode,
                            onClick = { modePdf = kode },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        when (modePdf) {
                            "BulanIni" -> onEksporPdf(
                                calSekarang.get(Calendar.YEAR),
                                calSekarang.get(Calendar.MONTH)
                            )
                            "BulanLalu" -> {
                                val lalu = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
                                onEksporPdf(lalu.get(Calendar.YEAR), lalu.get(Calendar.MONTH))
                            }
                            else -> onEksporPdf(null, null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ekspor Laporan PDF (Multi-Halaman)")
                }
                OutlinedButton(
                    onClick = onEksporKartuPng,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kartu Ringkasan Kaca (PNG)")
                }
                HorizontalDivider(color = Color(0x26FFFFFF))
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
                    onClick = onImporCsv,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Impor Transaksi dari CSV")
                }
                HorizontalDivider(color = Color(0x26FFFFFF))
                OutlinedButton(
                    onClick = onEksporJson,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Cadangkan JSON (Data + Setelan)")
                }
                OutlinedButton(
                    onClick = onAturAutoBackup,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (autoBackupAktif && autoBackupTerakhir > 0L) {
                            "Auto-Backup Aktif (${formatTanggalPendek(autoBackupTerakhir)})"
                        } else {
                            "Atur Auto-Backup Lokal"
                        }
                    )
                }
                Button(
                    onClick = onImporJson,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pulihkan Backup JSON (Gabung / Timpa)")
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
    onSelesai: suspend (String) -> String?,
    onTutup: (() -> Unit)? = null,
    tombolBiometrik: (@Composable () -> Unit)? = null
) {
    var pin by remember { mutableStateOf("") }
    var pesan by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    fun tekanAngka(digit: String) {
        if (pin.length >= 4) return
        val baru = pin + digit
        pin = baru
        pesan = ""
        if (baru.length == 4) {
            scope.launch {
                val err = onSelesai(baru)
                if (err != null) {
                    pesan = err
                    pin = ""
                }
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
                                                if (pin.length in 1..3) pin = pin.dropLast(1)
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
