package id.tabungku.app

import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextAlign
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Catatan pemasukan/pengeluaran harian, terpisah dari saldo tabungan. */
data class CatatanUang(
    val id: String = UUID.randomUUID().toString(),
    val masuk: Boolean,
    val jumlah: Long,
    val kategori: String,
    val catatan: String = "",
    val waktu: Long = System.currentTimeMillis(),
    val foto: String = ""
)

private const val KUNCI_KEUANGAN = "keuangan"
private val UANG_KELUAR = listOf("Makan", "Belanja", "Transport", "Tagihan", "Hiburan", "Lainnya")
private val UANG_MASUK = listOf("Gaji", "Uang Saku", "Usaha", "Bonus", "Lainnya")

internal fun keuanganKeJson(daftar: List<CatatanUang>): JSONArray = JSONArray().apply {
    daftar.forEach {
        put(
            JSONObject().put("id", it.id).put("masuk", it.masuk).put("jumlah", it.jumlah)
                .put("kategori", it.kategori).put("catatan", it.catatan).put("waktu", it.waktu).put("foto", it.foto)
        )
    }
}

internal fun parseKeuanganJson(arr: JSONArray): List<CatatanUang> = (0 until arr.length()).mapNotNull { i ->
    val o = arr.optJSONObject(i) ?: return@mapNotNull null
    val jumlah = o.optLong("jumlah")
    if (jumlah <= 0L) return@mapNotNull null
    CatatanUang(
        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
        masuk = o.optBoolean("masuk"),
        jumlah = jumlah,
        kategori = o.optString("kategori").ifBlank { "Lainnya" },
        catatan = o.optString("catatan"),
        waktu = o.optLong("waktu", System.currentTimeMillis()),
        foto = o.optString("foto")
    )
}

fun muatKeuangan(prefs: SharedPreferences): List<CatatanUang> = runCatching {
    parseKeuanganJson(JSONArray(prefs.getString(KUNCI_KEUANGAN, "[]")))
}.getOrDefault(emptyList())

fun simpanKeuangan(prefs: SharedPreferences, daftar: List<CatatanUang>) {
    prefs.edit().putString(KUNCI_KEUANGAN, keuanganKeJson(daftar).toString()).apply()
}

data class RingkasanBulan(
    val catatan: List<CatatanUang>,
    val masuk: Long,
    val keluar: Long,
    val keluarPerKategori: List<Pair<String, Long>>,
    val terbesar: CatatanUang?
)

/** Awal bulan, digeser [geser] bulan dari [kini] (0 = bulan ini, -1 = bulan lalu). */
internal fun awalBulan(geser: Int, kini: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
    timeInMillis = kini
    set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    add(Calendar.MONTH, geser)
}.timeInMillis

internal fun ringkasBulan(daftar: List<CatatanUang>, geser: Int, kini: Long = System.currentTimeMillis()): RingkasanBulan {
    val mulai = awalBulan(geser, kini)
    val akhir = awalBulan(geser + 1, kini)
    val isi = daftar.filter { it.waktu >= mulai && it.waktu < akhir }.sortedByDescending { it.waktu }
    val keluar = isi.filterNot { it.masuk }
    return RingkasanBulan(
        catatan = isi,
        masuk = isi.filter { it.masuk }.sumOf { it.jumlah },
        keluar = keluar.sumOf { it.jumlah },
        keluarPerKategori = keluar.groupBy { it.kategori }.map { e -> e.key to e.value.sumOf { it.jumlah } }
            .sortedByDescending { it.second },
        terbesar = keluar.maxByOrNull { it.jumlah }
    )
}

/** Pengeluaran 7 hari terakhir, urut dari yang paling lama sampai hari ini. */
internal fun keluarTujuhHari(daftar: List<CatatanUang>, kini: Long = System.currentTimeMillis()): List<Long> {
    val batas = (-6..1).map { geser ->
        Calendar.getInstance().apply {
            timeInMillis = kini
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, geser)
        }.timeInMillis
    }
    return (0 until 7).map { i -> daftar.filter { !it.masuk && it.waktu >= batas[i] && it.waktu < batas[i + 1] }.sumOf { it.jumlah } }
}

internal fun keuanganKeCsv(daftar: List<CatatanUang>): String {
    val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    fun aman(v: String): String {
        // Cegah teks dianggap rumus oleh Excel/Sheets
        val isi = if (v.firstOrNull() in listOf('=', '+', '-', '@')) "'$v" else v
        return "\"" + isi.replace("\"", "\"\"") + "\""
    }
    return buildString {
        append("tanggal,jenis,kategori,nominal,catatan\n")
        daftar.sortedBy { it.waktu }.forEach {
            append(format.format(Date(it.waktu))).append(',').append(if (it.masuk) "Masuk" else "Keluar").append(',')
                .append(aman(it.kategori)).append(',').append(it.jumlah).append(',').append(aman(it.catatan)).append('\n')
        }
    }
}

private fun tulisPdf(keluaran: OutputStream, judul: String, r: RingkasanBulan) {
    val dok = PdfDocument()
    val kuas = Paint().apply { textSize = 11f; isAntiAlias = true }
    val tanggal = SimpleDateFormat("d MMM", Locale("in", "ID"))
    val baris = listOf("Pemasukan: ${rupiah(r.masuk)}", "Pengeluaran: ${rupiah(r.keluar)}", "") +
        r.catatan.map {
            "${tanggal.format(Date(it.waktu))}   ${if (it.masuk) "+" else "-"} ${rupiah(it.jumlah)}   ${it.kategori}   ${it.catatan.take(40)}"
        }
    baris.chunked(44).forEachIndexed { nomor, isi ->
        val halaman = dok.startPage(PdfDocument.PageInfo.Builder(595, 842, nomor + 1).create())
        kuas.textSize = 18f
        halaman.canvas.drawText(judul, 40f, 50f, kuas)
        kuas.textSize = 11f
        isi.forEachIndexed { i, teks -> halaman.canvas.drawText(teks, 40f, 84f + i * 16f, kuas) }
        dok.finishPage(halaman)
    }
    dok.writeTo(keluaran)
    dok.close()
}

private fun folderFoto(context: Context) = File(context.filesDir, "struk_keuangan")

/** Simpan salinan kecil foto struk di penyimpanan aplikasi. */
private fun simpanFotoStruk(context: Context, uri: Uri): String =
    simpanFotoKecil(context, uri, folderFoto(context))

/** Simpan foto diperkecil (maks. 1600 px) di [folder]; mengembalikan nama file. */
internal fun simpanFotoKecil(context: Context, uri: Uri, folder: File): String = runCatching {
    val ukur = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, ukur) }
    var skala = 1
    while (maxOf(ukur.outWidth, ukur.outHeight) / skala > 1600) skala *= 2
    var gambar = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = skala })
    } ?: return ""
    // Putar sesuai orientasi kamera
    val derajat = context.contentResolver.openInputStream(uri)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f
        }
    } ?: 0f
    if (derajat != 0f) {
        gambar = Bitmap.createBitmap(gambar, 0, 0, gambar.width, gambar.height, Matrix().apply { postRotate(derajat) }, true)
    }
    val berkas = File(folder.apply { mkdirs() }, "${UUID.randomUUID()}.jpg")
    berkas.outputStream().use { gambar.compress(Bitmap.CompressFormat.JPEG, 80, it) }
    berkas.name
}.getOrDefault("")

fun hapusSemuaFotoStruk(context: Context) {
    folderFoto(context).listFiles()?.forEach { it.delete() }
}

private val POLA_ANGKA = Regex("""\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{2})?(?!\d)|(?<![\d.,])\d{3,9}(?![\d.,])""")

private fun angkaDalam(baris: String): List<Long> = POLA_ANGKA.findAll(baris).mapNotNull { m ->
    // Buang sen (",00") sebelum menghapus pemisah ribuan
    m.value.replace(Regex("""[.,]\d{2}$"""), "").filter { it.isDigit() }.toLongOrNull()
}.filter { it in 100L..999_999_999L }.toList()

/** Menebak total belanja dari baris teks struk. Hasilnya tetap harus diperiksa pengguna. */
fun tebakTotalStruk(baris: List<String>): Long? {
    val kecil = baris.map { it.lowercase() }
    val kunci = listOf("grand total", "total belanja", "total bayar", "total", "jumlah", "tagihan")
    val bukan = listOf("subtotal", "sub total", "total item", "total qty", "total disc", "total diskon", "total hemat")
    for (k in kunci) {
        for (i in kecil.indices.reversed()) {
            if (k !in kecil[i] || bukan.any { it in kecil[i] }) continue
            val nilai = angkaDalam(kecil[i]).lastOrNull()
                ?: kecil.getOrNull(i + 1)?.let { angkaDalam(it).lastOrNull() }
            if (nilai != null) return nilai
        }
    }
    // Cadangan: angka terbesar yang berformat ribuan, di luar uang tunai dan kembalian
    val abaikan = listOf("tunai", "cash", "kembali", "npwp", "telp", "no.")
    return kecil.filter { b -> abaikan.none { it in b } && Regex("""\d[.,]\d{3}""").containsMatchIn(b) }
        .flatMap { angkaDalam(it) }.maxOrNull()
}

private fun bacaStruk(context: Context, uri: Uri, selesai: (List<String>?) -> Unit) {
    val gambar = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull() ?: return selesai(null)
    val pembaca = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    pembaca.process(gambar)
        .addOnSuccessListener { teks ->
            // Gabungkan potongan teks yang sejajar agar "TOTAL" dan nominalnya jadi satu baris
            val potongan = teks.textBlocks.flatMap { it.lines }
                .filter { it.boundingBox != null }
                .sortedBy { it.boundingBox!!.centerY() }
            val baris = mutableListOf<MutableList<com.google.mlkit.vision.text.Text.Line>>()
            potongan.forEach { p ->
                val kotak = p.boundingBox!!
                val akhir = baris.lastOrNull()
                if (akhir != null && kotak.centerY() - akhir.first().boundingBox!!.centerY() < kotak.height() * 0.6f) {
                    akhir.add(p)
                } else baris.add(mutableListOf(p))
            }
            selesai(baris.map { b -> b.sortedBy { it.boundingBox!!.left }.joinToString(" ") { it.text } })
        }
        .addOnFailureListener { selesai(null) }
        .addOnCompleteListener { pembaca.close() }
}

@Composable
fun LayarKeuangan(
    daftar: List<CatatanUang>,
    onUbah: (List<CatatanUang>) -> Unit,
    budget: Long,
    onUbahBudget: (Long) -> Unit,
    saldoTabungan: Long,
    onNabung: () -> Unit,
    sembunyikan: Boolean,
    latar: androidx.compose.ui.graphics.Brush,
    aksen: Color,
    onTutup: () -> Unit
) {
    val context = LocalContext.current
    var formTampil by rememberSaveable { mutableStateOf(false) }
    var idEdit by rememberSaveable { mutableStateOf("") }
    var masuk by rememberSaveable { mutableStateOf(false) }
    var nominal by rememberSaveable { mutableStateOf("") }
    var kategori by rememberSaveable { mutableStateOf(UANG_KELUAR.first()) }
    var catatan by rememberSaveable { mutableStateOf("") }
    var foto by rememberSaveable { mutableStateOf("") }
    var waktu by rememberSaveable { mutableStateOf(0L) }
    var pesan by rememberSaveable { mutableStateOf("") }
    var memindai by remember { mutableStateOf(false) }
    var fotoUri by rememberSaveable { mutableStateOf("") }
    var geser by rememberSaveable { mutableStateOf(0) }
    var cari by rememberSaveable { mutableStateOf("") }
    var formBudget by rememberSaveable { mutableStateOf(false) }
    var lihatFoto by rememberSaveable { mutableStateOf("") }
    var konfirmasiHapus by rememberSaveable { mutableStateOf(false) }

    fun buangFotoBaru() {
        if (foto.isNotEmpty() && daftar.none { it.foto == foto }) File(folderFoto(context), foto).delete()
    }
    fun tutupForm() {
        buangFotoBaru(); formTampil = false
    }

    BackHandler { if (formTampil) tutupForm() else onTutup() }

    fun bukaForm(pemasukan: Boolean) {
        idEdit = ""; masuk = pemasukan
        kategori = (if (pemasukan) UANG_MASUK else UANG_KELUAR).first()
        nominal = ""; catatan = ""; foto = ""; pesan = ""; waktu = System.currentTimeMillis(); formTampil = true
    }

    fun bukaEdit(c: CatatanUang) {
        idEdit = c.id; masuk = c.masuk; kategori = c.kategori; nominal = c.jumlah.toString()
        catatan = c.catatan; foto = c.foto; pesan = ""; waktu = c.waktu; konfirmasiHapus = false; formTampil = true
    }

    val scope = rememberCoroutineScope()

    fun pindai(uri: Uri) {
        memindai = true
        bacaStruk(context, uri) { baris ->
          scope.launch {
            val tersimpan = withContext(Dispatchers.IO) { simpanFotoStruk(context, uri) }
            memindai = false
            bukaForm(false)
            kategori = "Belanja"
            foto = tersimpan
            val total = baris?.let { tebakTotalStruk(it) }
            if (total != null) nominal = total.toString()
            catatan = baris?.firstOrNull { b -> b.count { it.isLetter() } >= 4 }?.take(40).orEmpty()
            pesan = when {
                baris == null -> "Struk belum bisa dibaca. Kalau baru pertama kali, sambungkan internet lalu coba lagi."
                total == null -> "Total tidak ditemukan. Isi nominalnya sendiri."
                else -> "Periksa lagi nominalnya sebelum disimpan."
            }
          }
        }
    }

    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { berhasil ->
        if (berhasil && fotoUri.isNotEmpty()) pindai(Uri.parse(fotoUri))
    }
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pindai(uri)
    }

    val r = remember(daftar, geser) { ringkasBulan(daftar, geser) }
    val lalu = remember(daftar, geser) { ringkasBulan(daftar, geser - 1) }
    val mingguan = remember(daftar) { keluarTujuhHari(daftar) }
    val namaBulan = SimpleDateFormat("MMMM yyyy", Locale("in", "ID")).format(Date(awalBulan(geser)))

    fun ekspor(uri: Uri?, tulis: (OutputStream) -> Unit) {
        if (uri == null) return
        val berhasil = runCatching { context.contentResolver.openOutputStream(uri)!!.use(tulis) }.isSuccess
        Toast.makeText(context, if (berhasil) "File tersimpan." else "Gagal menyimpan file.", Toast.LENGTH_SHORT).show()
    }
    val simpanCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        ekspor(uri) { it.write(keuanganKeCsv(r.catatan).toByteArray(Charsets.UTF_8)) }
    }
    val simpanPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        ekspor(uri) { tulisPdf(it, "Keuangan $namaBulan", r) }
    }

    val pudar = Color(0xB8FFFFFF)
    val hijau = Color(0xFF6EE7B7)
    val merah = Color(0xFFFCA5A5)
    val kartu = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0x24FFFFFF)).padding(18.dp)
    val tanggal = remember { SimpleDateFormat("d MMM, HH:mm", Locale("in", "ID")) }
    fun uang(n: Long) = tampilNominal(n, sembunyikan)
    val terlihat = r.catatan.filter { cari.isBlank() || it.kategori.contains(cari, true) || it.catatan.contains(cari, true) }

    // clickable kosong: cegah sentuhan menembus ke layar di belakang
    Box(Modifier.fillMaxSize().background(latar).clickable(enabled = true, onClick = {}).safeDrawingPadding()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onTutup) { Text("‹ Kembali", color = aksen) }
                    Spacer(Modifier.weight(1f))
                    Text("Keuangan", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { geser-- }) { Text("‹", color = aksen, fontSize = 24.sp) }
                    Text(namaBulan, color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    TextButton(onClick = { geser++ }, enabled = geser < 0) { Text("›", color = if (geser < 0) aksen else pudar, fontSize = 24.sp) }
                }
            }
            item {
                Column(kartu) {
                    Text("Sisa bulan ini".takeIf { geser == 0 } ?: "Sisa bulan $namaBulan", color = pudar)
                    Text(
                        (if (r.masuk < r.keluar && !sembunyikan) "− " else "") + uang(kotlin.math.abs(r.masuk - r.keluar)),
                        color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold
                    )
                    Text("Masuk ${uang(r.masuk)}", color = hijau, fontSize = 13.sp)
                    Text("Keluar ${uang(r.keluar)}", color = merah, fontSize = 13.sp)
                    if (lalu.keluar > 0 && !sembunyikan) {
                        val beda = (r.keluar - lalu.keluar) * 100 / lalu.keluar
                        Text(
                            "Pengeluaran ${if (beda > 0) "naik $beda%" else "turun ${-beda}%"} dari bulan sebelumnya",
                            color = pudar, fontSize = 12.sp
                        )
                    }
                }
            }
            item {
                Column(kartu.clickable { formBudget = true }) {
                    Text("Anggaran bulanan", color = Color.White, fontWeight = FontWeight.SemiBold)
                    if (budget <= 0L) {
                        Text("Ketuk untuk mengatur batas pengeluaran.", color = pudar, fontSize = 13.sp)
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Bilah((r.keluar.toFloat() / budget).coerceIn(0f, 1f), if (r.keluar > budget) merah else aksen)
                        Spacer(Modifier.height(6.dp))
                        val sisaHari = Calendar.getInstance().let { it.getActualMaximum(Calendar.DAY_OF_MONTH) - it.get(Calendar.DAY_OF_MONTH) + 1 }
                        Text(
                            when {
                                r.keluar > budget -> "⚠️ Lewat ${uang(r.keluar - budget)} dari ${uang(budget)}"
                                r.keluar * 100 >= budget * 80 -> "⚠️ Sudah ${r.keluar * 100 / budget}% dari ${uang(budget)}"
                                else -> "Terpakai ${uang(r.keluar)} dari ${uang(budget)}"
                            },
                            color = if (r.keluar * 100 >= budget * 80) merah else pudar, fontSize = 13.sp
                        )
                        if (geser == 0 && r.keluar < budget) {
                            Text("Aman dipakai ${uang((budget - r.keluar) / sisaHari)} per hari", color = hijau, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (geser == 0) item {
                Column(kartu) {
                    Text("Pengeluaran 7 hari", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Rata-rata ${uang(mingguan.sum() / 7)} per hari", color = pudar, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    val puncak = mingguan.max().coerceAtLeast(1L)
                    val hari = SimpleDateFormat("EEE", Locale("in", "ID"))
                    Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        mingguan.forEachIndexed { i, nilai ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.fillMaxWidth().height((4 + 80 * nilai / puncak).toInt().dp)
                                        .clip(RoundedCornerShape(8.dp)).background(if (i == 6) aksen else Color(0x66FFFFFF))
                                )
                                Text(hari.format(Date(System.currentTimeMillis() - (6 - i) * 86_400_000L)), color = pudar, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            if (r.keluarPerKategori.isNotEmpty()) item {
                Column(kartu) {
                    Text("Per kategori", color = Color.White, fontWeight = FontWeight.SemiBold)
                    r.keluarPerKategori.forEach { (nama, jumlah) ->
                        Spacer(Modifier.height(10.dp))
                        Row {
                            Text("$nama • ${jumlah * 100 / r.keluar.coerceAtLeast(1L)}%", color = pudar, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(uang(jumlah), color = Color.White, fontSize = 13.sp)
                        }
                        Bilah((jumlah.toFloat() / r.keluar.coerceAtLeast(1L)).coerceIn(0f, 1f), aksen)
                    }
                    r.terbesar?.let {
                        Spacer(Modifier.height(10.dp))
                        Text("Pengeluaran terbesar: ${it.kategori} ${uang(it.jumlah)}", color = pudar, fontSize = 12.sp)
                    }
                }
            }
            if (geser == 0 && r.masuk > r.keluar) item {
                Column(kartu) {
                    Text("Ada sisa ${uang(r.masuk - r.keluar)}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Total tabunganmu ${uang(saldoTabungan)}", color = pudar, fontSize = 13.sp)
                    TextButton(onClick = onNabung) { Text("Tabung sekarang ›", color = aksen, fontWeight = FontWeight.Bold) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { bukaForm(true) }, modifier = Modifier.weight(1f)) { Text("＋ Masuk", color = Color.White) }
                    OutlinedButton(onClick = { bukaForm(false) }, modifier = Modifier.weight(1f)) { Text("− Keluar", color = Color.White) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            runCatching {
                                val berkas = File(File(context.cacheDir, "struk").apply { mkdirs() }, "pindai.jpg")
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.berkas", berkas)
                                fotoUri = uri.toString()
                                kamera.launch(uri)
                            }.onFailure { bukaForm(false); pesan = "Kamera tidak bisa dibuka." }
                        },
                        enabled = !memindai,
                        colors = ButtonDefaults.buttonColors(containerColor = aksen, contentColor = Color(0xFF042F2E)),
                        modifier = Modifier.weight(1f)
                    ) { Text(if (memindai) "Membaca…" else "📷 Scan Struk", fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { galeri.launch("image/*") }, enabled = !memindai, modifier = Modifier.weight(1f)) {
                        Text("Dari Galeri", color = Color.White)
                    }
                }
            }
            if (r.catatan.isNotEmpty()) item {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { simpanCsv.launch("Keuangan $namaBulan.csv") }) { Text("Ekspor CSV", color = aksen) }
                        TextButton(onClick = { simpanPdf.launch("Keuangan $namaBulan.pdf") }) { Text("Ekspor PDF", color = aksen) }
                    }
                    OutlinedTextField(
                        value = cari, onValueChange = { cari = it },
                        label = { Text("Cari catatan atau kategori", color = pudar) },
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (terlihat.isEmpty()) item { Text("Tidak ada catatan.", color = pudar) }
            items(terlihat, key = { it.id }) { c ->
                Row(kartu.clickable { bukaEdit(c) }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.kategori + if (c.foto.isNotEmpty()) " 🧾" else "", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOf(tanggal.format(Date(c.waktu)), c.catatan).filter { it.isNotBlank() }.joinToString(" • "),
                            color = pudar, fontSize = 12.sp
                        )
                    }
                    Text((if (c.masuk) "+ " else "− ") + uang(c.jumlah), color = if (c.masuk) hijau else merah, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (formTampil) {
        AlertDialog(
            onDismissRequest = { tutupForm() },
            title = { Text((if (idEdit.isEmpty()) "Catat " else "Ubah ") + if (masuk) "Pemasukan" else "Pengeluaran") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (pesan.isNotEmpty()) Text(pesan, fontSize = 13.sp)
                    OutlinedTextField(
                        value = nominal,
                        onValueChange = { v -> nominal = v.filter { it.isDigit() }.take(9) },
                        label = { Text("Nominal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        supportingText = { nominal.toLongOrNull()?.let { Text(rupiah(it)) } },
                        singleLine = true
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (if (masuk) UANG_MASUK else UANG_KELUAR).forEach { k ->
                            FilterChip(selected = kategori == k, onClick = { kategori = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(value = catatan, onValueChange = { catatan = it.take(60) }, label = { Text("Catatan") }, singleLine = true)
                    TextButton(onClick = {
                        val kal = Calendar.getInstance().apply { timeInMillis = waktu }
                        DatePickerDialog(context, { _, t, b, h ->
                            kal.set(t, b, h); waktu = kal.timeInMillis
                        }, kal.get(Calendar.YEAR), kal.get(Calendar.MONTH), kal.get(Calendar.DAY_OF_MONTH)).show()
                    }) { Text("📅 " + tanggal.format(Date(waktu))) }
                    if (foto.isNotEmpty()) TextButton(onClick = { lihatFoto = foto }) { Text("🧾 Lihat foto struk") }
                    if (idEdit.isNotEmpty()) TextButton(onClick = {
                        if (!konfirmasiHapus) konfirmasiHapus = true else {
                            daftar.firstOrNull { it.id == idEdit }?.foto?.takeIf { it.isNotEmpty() }?.let { File(folderFoto(context), it).delete() }
                            onUbah(daftar.filterNot { it.id == idEdit }); formTampil = false
                        }
                    }) { Text(if (konfirmasiHapus) "Ketuk sekali lagi untuk menghapus" else "Hapus catatan", color = Color(0xFFB3261E)) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = (nominal.toLongOrNull() ?: 0L) > 0L,
                    onClick = {
                        val baru = CatatanUang(
                            id = idEdit.ifEmpty { UUID.randomUUID().toString() }, masuk = masuk, jumlah = nominal.toLong(),
                            kategori = kategori, catatan = catatan.trim(), waktu = waktu, foto = foto
                        )
                        onUbah((daftar.filterNot { it.id == baru.id } + baru).sortedByDescending { it.waktu })
                        formTampil = false
                    }
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { tutupForm() }) { Text("Batal") } }
        )
    }

    if (lihatFoto.isNotEmpty()) {
        val gambar by produceState<Bitmap?>(null, lihatFoto) {
            value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(File(folderFoto(context), lihatFoto).path) }
        }
        AlertDialog(
            onDismissRequest = { lihatFoto = "" },
            text = {
                if (gambar == null) Text("Foto tidak tersedia di HP ini.")
                else Image(gambar!!.asImageBitmap(), contentDescription = "Foto struk", modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp))
            },
            confirmButton = { TextButton(onClick = { lihatFoto = "" }) { Text("Tutup") } }
        )
    }

    if (formBudget) {
        var isi by rememberSaveable { mutableStateOf(if (budget > 0) budget.toString() else "") }
        AlertDialog(
            onDismissRequest = { formBudget = false },
            title = { Text("Anggaran bulanan") },
            text = {
                OutlinedTextField(
                    value = isi, onValueChange = { v -> isi = v.filter { it.isDigit() }.take(10) },
                    label = { Text("Batas (Rp), kosongkan untuk mematikan") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true
                )
            },
            confirmButton = { TextButton(onClick = { onUbahBudget(isi.toLongOrNull() ?: 0L); formBudget = false }) { Text("Simpan") } },
            dismissButton = { TextButton(onClick = { formBudget = false }) { Text("Batal") } }
        )
    }
}
