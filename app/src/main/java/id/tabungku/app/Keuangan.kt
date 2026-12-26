package id.tabungku.app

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
    val waktu: Long = System.currentTimeMillis()
)

private const val KUNCI_KEUANGAN = "keuangan"
private val KATEGORI_KELUAR = listOf("Makan", "Belanja", "Transport", "Tagihan", "Hiburan", "Lainnya")
private val KATEGORI_MASUK = listOf("Gaji", "Uang Saku", "Usaha", "Bonus", "Lainnya")

internal fun keuanganKeJson(daftar: List<CatatanUang>): JSONArray = JSONArray().apply {
    daftar.forEach {
        put(
            JSONObject().put("id", it.id).put("masuk", it.masuk).put("jumlah", it.jumlah)
                .put("kategori", it.kategori).put("catatan", it.catatan).put("waktu", it.waktu)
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
        waktu = o.optLong("waktu", System.currentTimeMillis())
    )
}

fun muatKeuangan(prefs: SharedPreferences): List<CatatanUang> = runCatching {
    parseKeuanganJson(JSONArray(prefs.getString(KUNCI_KEUANGAN, "[]")))
}.getOrDefault(emptyList())

fun simpanKeuangan(prefs: SharedPreferences, daftar: List<CatatanUang>) {
    prefs.edit().putString(KUNCI_KEUANGAN, keuanganKeJson(daftar).toString()).apply()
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
    sembunyikan: Boolean,
    latar: androidx.compose.ui.graphics.Brush,
    aksen: Color,
    onTutup: () -> Unit
) {
    val context = LocalContext.current
    var formTampil by rememberSaveable { mutableStateOf(false) }
    var masuk by rememberSaveable { mutableStateOf(false) }
    var nominal by rememberSaveable { mutableStateOf("") }
    var kategori by rememberSaveable { mutableStateOf(KATEGORI_KELUAR.first()) }
    var catatan by rememberSaveable { mutableStateOf("") }
    var pesan by rememberSaveable { mutableStateOf("") }
    var memindai by remember { mutableStateOf(false) }
    var fotoUri by rememberSaveable { mutableStateOf("") }
    var hapus by remember { mutableStateOf<CatatanUang?>(null) }

    BackHandler { if (formTampil) formTampil = false else onTutup() }

    fun bukaForm(pemasukan: Boolean) {
        masuk = pemasukan
        kategori = (if (pemasukan) KATEGORI_MASUK else KATEGORI_KELUAR).first()
        nominal = ""; catatan = ""; pesan = ""; formTampil = true
    }

    fun pindai(uri: Uri) {
        memindai = true
        bacaStruk(context, uri) { baris ->
            memindai = false
            bukaForm(false)
            kategori = "Belanja"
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

    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { berhasil ->
        if (berhasil && fotoUri.isNotEmpty()) pindai(Uri.parse(fotoUri))
    }
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pindai(uri)
    }

    val awalBulan = remember(daftar) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val bulanIni = daftar.filter { it.waktu >= awalBulan }
    val totalMasuk = bulanIni.filter { it.masuk }.sumOf { it.jumlah }
    val totalKeluar = bulanIni.filterNot { it.masuk }.sumOf { it.jumlah }
    val perKategori = bulanIni.filterNot { it.masuk }.groupBy { it.kategori }
        .mapValues { e -> e.value.sumOf { it.jumlah } }.entries.sortedByDescending { it.value }
    val pudar = Color(0xB8FFFFFF)
    val kartu = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0x24FFFFFF)).padding(18.dp)
    val tanggal = remember { SimpleDateFormat("d MMM, HH:mm", Locale("in", "ID")) }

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
                Column(kartu) {
                    Text("Sisa bulan ini", color = pudar)
                    Text(
                        (if (totalMasuk < totalKeluar && !sembunyikan) "− " else "") +
                            tampilNominal(kotlin.math.abs(totalMasuk - totalKeluar), sembunyikan),
                        color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold
                    )
                    Text("Masuk ${tampilNominal(totalMasuk, sembunyikan)}", color = Color(0xFF6EE7B7), fontSize = 13.sp)
                    Text("Keluar ${tampilNominal(totalKeluar, sembunyikan)}", color = Color(0xFFFCA5A5), fontSize = 13.sp)
                    perKategori.take(4).forEach { (nama, jumlah) ->
                        Spacer(Modifier.height(10.dp))
                        Row { Text(nama, color = pudar, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(tampilNominal(jumlah, sembunyikan), color = Color.White, fontSize = 13.sp) }
                        Bilah((jumlah.toFloat() / totalKeluar.coerceAtLeast(1L)).coerceIn(0f, 1f), aksen)
                    }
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
            if (daftar.isEmpty()) item { Text("Belum ada catatan. Mulai dari pengeluaran hari ini.", color = pudar) }
            items(daftar, key = { it.id }) { c ->
                Row(kartu.clickable { hapus = c }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.kategori, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOf(tanggal.format(Date(c.waktu)), c.catatan).filter { it.isNotBlank() }.joinToString(" • "),
                            color = pudar, fontSize = 12.sp
                        )
                    }
                    Text(
                        (if (c.masuk) "+ " else "− ") + tampilNominal(c.jumlah, sembunyikan),
                        color = if (c.masuk) Color(0xFF6EE7B7) else Color(0xFFFCA5A5), fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (formTampil) {
        AlertDialog(
            onDismissRequest = { formTampil = false },
            title = { Text(if (masuk) "Catat Pemasukan" else "Catat Pengeluaran") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        (if (masuk) KATEGORI_MASUK else KATEGORI_KELUAR).forEach { k ->
                            FilterChip(selected = kategori == k, onClick = { kategori = k }, label = { Text(k) })
                        }
                    }
                    OutlinedTextField(value = catatan, onValueChange = { catatan = it.take(60) }, label = { Text("Catatan") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = (nominal.toLongOrNull() ?: 0L) > 0L,
                    onClick = {
                        onUbah(listOf(CatatanUang(masuk = masuk, jumlah = nominal.toLong(), kategori = kategori, catatan = catatan.trim())) + daftar)
                        formTampil = false
                    }
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { formTampil = false }) { Text("Batal") } }
        )
    }

    hapus?.let { c ->
        AlertDialog(
            onDismissRequest = { hapus = null },
            title = { Text("Hapus catatan?") },
            text = { Text("${c.kategori} ${tampilNominal(c.jumlah, sembunyikan)}") },
            confirmButton = { TextButton(onClick = { onUbah(daftar.filterNot { it.id == c.id }); hapus = null }) { Text("Hapus") } },
            dismissButton = { TextButton(onClick = { hapus = null }) { Text("Batal") } }
        )
    }
}
