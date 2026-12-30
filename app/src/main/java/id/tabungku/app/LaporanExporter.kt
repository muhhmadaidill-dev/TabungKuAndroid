package id.tabungku.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.Color as AColor
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Ekspor laporan bulanan rapi multi-halaman dalam format PDF (native Android PdfDocument)
fun eksporLaporanPdf(
    output: OutputStream,
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp,
    tahunFilter: Int? = null,
    bulanFilter: Int? = null // 0..11 (Calendar.JANUARY..DECEMBER), null = semua bulan
) {
    val pdf = PdfDocument()
    val pageW = 595
    val pageH = 842
    var nomorHalaman = 1
    var halaman = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, nomorHalaman).create())
    var canvas = halaman.canvas

    val saldo = hitungSaldo(riwayat)
    val totalTarget = targets.filter { it.diarsipkan == null }.sumOf { it.nominal }

    val labelPeriode: String
    val transaksiPeriode: List<Transaksi>
    if (tahunFilter != null && bulanFilter != null) {
        val calMulai = Calendar.getInstance().apply {
            set(tahunFilter, bulanFilter, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val calAkhir = Calendar.getInstance().apply {
            timeInMillis = calMulai.timeInMillis
            add(Calendar.MONTH, 1)
        }
        labelPeriode = SimpleDateFormat("MMMM yyyy", Locale("in", "ID")).format(Date(calMulai.timeInMillis))
        transaksiPeriode = riwayat.filter { it.waktu in calMulai.timeInMillis until calAkhir.timeInMillis }
    } else {
        labelPeriode = "Semua Periode"
        transaksiPeriode = riwayat
    }

    val nonTransfer = transaksiPeriode.filter { !it.isTransfer }
    val masuk = nonTransfer.filter { it.judul == "Tambah" }.sumOf { it.jumlah }
    val keluar = nonTransfer.filter { it.judul == "Ambil" }.sumOf { it.jumlah }

    val catJudul = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#042F2E")
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val catSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#475569")
        textSize = 11f
    }
    val catSeksi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#065F46")
        textSize = 13f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val catTeks = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#0F172A")
        textSize = 10f
    }
    val catTeksTebal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#0F172A")
        textSize = 10.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val catGaris = Paint().apply {
        color = AColor.parseColor("#CBD5E1")
        strokeWidth = 1f
    }
    val catKotak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#ECFDF5")
    }

    fun tulisFooter() {
        canvas.drawText("Dibuat oleh TabungKu v4.5 • By Muhammad Aidil", 44f, 822f, catSub)
        canvas.drawText("Hal. $nomorHalaman", 515f, 822f, catSub)
    }

    fun halamanBaru(): Float {
        tulisFooter()
        pdf.finishPage(halaman)
        nomorHalaman++
        halaman = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, nomorHalaman).create())
        canvas = halaman.canvas
        canvas.drawText("Laporan TabungKu — $labelPeriode (lanjutan)", 44f, 40f, catSub)
        canvas.drawLine(44f, 48f, 551f, 48f, catGaris)
        return 68f
    }

    var y = 54f
    canvas.drawText("Laporan TabungKu", 44f, y, catJudul)
    y += 18f
    val pemilik = pengaturan.namaPanggilan.ifBlank { "Pengguna TabungKu" }
    canvas.drawText("Periode: $labelPeriode • $pemilik", 44f, y, catSub)
    y += 20f

    canvas.drawRoundRect(RectF(44f, y, 551f, y + 86f), 12f, 12f, catKotak)
    canvas.drawText("Total Saldo: ${rupiah(saldo)}", 60f, y + 26f, catTeksTebal)
    canvas.drawText("Total Target: ${rupiah(totalTarget)}", 310f, y + 26f, catTeksTebal)
    canvas.drawText("Masuk Periode: ${rupiah(masuk)}", 60f, y + 50f, catTeks)
    canvas.drawText("Keluar Periode: ${rupiah(keluar)}", 310f, y + 50f, catTeks)
    canvas.drawText("Bersih Periode: ${rupiah(masuk - keluar)}", 60f, y + 72f, catTeksTebal)
    canvas.drawText("Jumlah Transaksi: ${transaksiPeriode.size}", 310f, y + 72f, catTeks)
    y += 110f

    // Ringkasan per Dompet
    val perDompet = saldoPerDompet(riwayat, pengaturan)
    canvas.drawText("Saldo per Dompet", 44f, y, catSeksi)
    y += 16f
    daftarDompet(pengaturan).filter { (perDompet[it.id] ?: 0L) != 0L || it.id == "tunai" }.forEach { d ->
        if (y > 780f) y = halamanBaru()
        canvas.drawText(d.nama, 44f, y, catTeksTebal)
        canvas.drawText(rupiah(perDompet[d.id] ?: 0L), 220f, y, catTeks)
        y += 15f
    }

    y += 8f
    canvas.drawLine(44f, y, 551f, y, catGaris)
    y += 18f

    canvas.drawText("Ringkasan Target", 44f, y, catSeksi)
    y += 16f
    if (targets.isEmpty()) {
        canvas.drawText("Belum ada target tabungan.", 44f, y, catSub)
        y += 16f
    } else {
        targets.forEach { t ->
            if (y > 780f) y = halamanBaru()
            val terkumpul = terkumpulUntukTarget(riwayat, t.id)
            val pct = ((terkumpul * 100L) / t.nominal.coerceAtLeast(1L)).coerceIn(0L, 100L)
            canvas.drawText("${t.nama} ($pct%)", 44f, y, catTeksTebal)
            canvas.drawText("${rupiah(terkumpul)} / ${rupiah(t.nominal)}", 320f, y, catTeks)
            y += 16f
        }
    }

    y += 10f
    canvas.drawLine(44f, y, 551f, y, catGaris)
    y += 20f
    canvas.drawText("Daftar Transaksi (${transaksiPeriode.size})", 44f, y, catSeksi)
    y += 16f

    val fmt = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("in", "ID"))
    if (transaksiPeriode.isEmpty()) {
        canvas.drawText("Tidak ada transaksi pada periode ini.", 44f, y, catSub)
    } else {
        transaksiPeriode.forEach { t ->
            if (y > 785f) y = halamanBaru()
            val jenis = when {
                t.isTransfer -> "Transfer"
                t.judul == "Tambah" -> "Nabung"
                else -> "Ambil"
            }
            val tgl = if (t.waktu > 0L) fmt.format(Date(t.waktu)) else "-"
            val dompet = dompetUntuk(t.dompetId, pengaturan).nama
            val tanda = if (t.judul == "Tambah") "+" else "−"
            canvas.drawText("$tgl • $jenis (${t.kategori}) • $dompet", 44f, y, catTeks)
            canvas.drawText("$tanda ${rupiah(t.jumlah)}", 430f, y, catTeksTebal)
            y += 15f
        }
    }

    tulisFooter()
    pdf.finishPage(halaman)
    pdf.writeTo(output)
    pdf.close()
}

// Buat kartu ringkasan estetik bertema kaca (PNG) untuk dibagikan
fun eksporKartuRingkasanPng(
    output: OutputStream,
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp,
    tema: TemaWarna
) {
    val w = 1080
    val h = 1080
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    val c0 = android.graphics.Color.argb(
        255,
        (tema.latar[0].red * 255).toInt(),
        (tema.latar[0].green * 255).toInt(),
        (tema.latar[0].blue * 255).toInt()
    )
    val c1 = android.graphics.Color.argb(
        255,
        (tema.latar[1].red * 255).toInt(),
        (tema.latar[1].green * 255).toInt(),
        (tema.latar[1].blue * 255).toInt()
    )
    val c2 = android.graphics.Color.argb(
        255,
        (tema.latar[2].red * 255).toInt(),
        (tema.latar[2].green * 255).toInt(),
        (tema.latar[2].blue * 255).toInt()
    )
    val cAksen = android.graphics.Color.argb(
        255,
        (tema.aksen.red * 255).toInt(),
        (tema.aksen.green * 255).toInt(),
        (tema.aksen.blue * 255).toInt()
    )

    val bgPaint = Paint().apply {
        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), intArrayOf(c0, c1, c2), null, Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

    val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.argb(46, 255, 255, 255)
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.argb(90, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    val rect = RectF(84f, 120f, 996f, 960f)
    canvas.drawRoundRect(rect, 56f, 56f, cardPaint)
    canvas.drawRoundRect(rect, 56f, 56f, borderPaint)

    val saldo = hitungSaldo(riwayat)
    val streak = hitungStreak(riwayat)
    val totalTarget = targets.filter { it.diarsipkan == null }.sumOf { it.nominal }
    val pct = if (totalTarget > 0L) ((saldoTargetAktif(riwayat, targets) * 100L) / totalTarget).toInt().coerceIn(0, 100) else 0
    val namaBulan = SimpleDateFormat("MMMM yyyy", Locale("in", "ID")).format(Date())

    val pBrand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = cAksen
        textSize = 36f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.argb(190, 255, 255, 255)
        textSize = 34f
    }
    val pHero = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.WHITE
        textSize = 86f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val pStat = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.WHITE
        textSize = 38f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    canvas.drawText("TABUNGKU • $namaBulan", 140f, 220f, pBrand)
    val sapaan = pengaturan.namaPanggilan.ifBlank { "Perjalanan Tabungan" }
    canvas.drawText(sapaan, 140f, 285f, pLabel)

    canvas.drawText("Total Tabungan", 140f, 430f, pLabel)
    canvas.drawText(tampilNominal(saldo, pengaturan.sembunyikanSaldo), 140f, 530f, pHero)

    // Bilah progres
    val barTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.argb(70, 255, 255, 255) }
    val barFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cAksen }
    canvas.drawRoundRect(RectF(140f, 595f, 940f, 625f), 15f, 15f, barTrack)
    val fillW = (800f * (pct / 100f)).coerceAtLeast(if (pct > 0) 30f else 0f)
    if (fillW > 0f) {
        canvas.drawRoundRect(RectF(140f, 595f, 140f + fillW, 625f), 15f, 15f, barFill)
    }

    canvas.drawText("Progres Target: $pct% (${targets.size} target)", 140f, 690f, pLabel)
    canvas.drawText("Streak: $streak hari beruntun", 140f, 775f, pStat)
    canvas.drawText("Total Transaksi: ${riwayat.size}", 140f, 835f, pLabel)
    canvas.drawText("By Muhammad Aidil", 140f, 905f, pBrand)

    bmp.compress(Bitmap.CompressFormat.PNG, 100, output)
    bmp.recycle()
}
