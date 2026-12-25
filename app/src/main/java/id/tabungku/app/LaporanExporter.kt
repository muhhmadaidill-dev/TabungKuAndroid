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

// Ekspor laporan bulanan rapi dalam format PDF (native Android PdfDocument)
fun eksporLaporanPdf(
    output: OutputStream,
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp
) {
    val pdf = PdfDocument()
    val halamanInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val halaman = pdf.startPage(halamanInfo)
    val canvas = halaman.canvas

    val saldo = hitungSaldo(riwayat)
    val totalTarget = targets.sumOf { it.nominal }
    val awalBulan = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        set(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis
    val bulanIni = riwayat.filter { !it.isTransfer && it.waktu >= awalBulan }
    val masuk = bulanIni.filter { it.judul == "Tambah" }.sumOf { it.jumlah }
    val keluar = bulanIni.filter { it.judul == "Ambil" }.sumOf { it.jumlah }
    val namaBulan = SimpleDateFormat("MMMM yyyy", Locale("in", "ID")).format(Date())

    val catJudul = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#042F2E")
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val catSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#475569")
        textSize = 12f
    }
    val catSeksi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#065F46")
        textSize = 14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val catTeks = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#0F172A")
        textSize = 11f
    }
    val catTeksTebal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#0F172A")
        textSize = 12f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val catGaris = Paint().apply {
        color = AColor.parseColor("#CBD5E1")
        strokeWidth = 1f
    }
    val catKotak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AColor.parseColor("#ECFDF5")
    }

    var y = 56f
    canvas.drawText("Laporan TabungKu", 44f, y, catJudul)
    y += 20f
    val pemilik = pengaturan.namaPanggilan.ifBlank { "Pengguna TabungKu" }
    canvas.drawText("Periode: $namaBulan • $pemilik", 44f, y, catSub)
    y += 24f

    canvas.drawRoundRect(RectF(44f, y, 551f, y + 86f), 12f, 12f, catKotak)
    canvas.drawText("Total Saldo: ${rupiah(saldo)}", 60f, y + 28f, catTeksTebal)
    canvas.drawText("Total Target: ${rupiah(totalTarget)}", 310f, y + 28f, catTeksTebal)
    canvas.drawText("Masuk Bulan Ini: ${rupiah(masuk)}", 60f, y + 54f, catTeks)
    canvas.drawText("Keluar Bulan Ini: ${rupiah(keluar)}", 310f, y + 54f, catTeks)
    canvas.drawText("Bersih Bulan Ini: ${rupiah(masuk - keluar)}", 60f, y + 74f, catTeksTebal)
    y += 116f

    canvas.drawText("Ringkasan Target", 44f, y, catSeksi)
    y += 18f
    if (targets.isEmpty()) {
        canvas.drawText("Belum ada target tabungan.", 44f, y, catSub)
        y += 20f
    } else {
        targets.take(6).forEach { t ->
            val terkumpul = terkumpulUntukTarget(riwayat, t.id)
            val pct = ((terkumpul * 100L) / t.nominal.coerceAtLeast(1L)).coerceIn(0L, 100L)
            canvas.drawText("${t.nama} ($pct%)", 44f, y, catTeksTebal)
            canvas.drawText("${rupiah(terkumpul)} / ${rupiah(t.nominal)}", 330f, y, catTeks)
            y += 18f
        }
    }

    y += 14f
    canvas.drawLine(44f, y, 551f, y, catGaris)
    y += 22f
    canvas.drawText("Transaksi Terbaru (Maks. 22)", 44f, y, catSeksi)
    y += 18f

    val fmt = SimpleDateFormat("d MMM, HH:mm", Locale("in", "ID"))
    val daftarCetak = riwayat.take(22)
    if (daftarCetak.isEmpty()) {
        canvas.drawText("Belum ada transaksi.", 44f, y, catSub)
    } else {
        daftarCetak.forEach { t ->
            if (y > 800f) return@forEach
            val jenis = when {
                t.isTransfer -> "Transfer"
                t.judul == "Tambah" -> "Nabung"
                else -> "Ambil"
            }
            val tgl = if (t.waktu > 0L) fmt.format(Date(t.waktu)) else "-"
            val tanda = if (t.judul == "Tambah") "+" else "−"
            canvas.drawText("$tgl • $jenis (${t.kategori})", 44f, y, catTeks)
            canvas.drawText("$tanda ${rupiah(t.jumlah)}", 420f, y, catTeksTebal)
            y += 18f
        }
    }

    canvas.drawText("Dibuat oleh TabungKu • By Muhammad Aidil", 44f, 820f, catSub)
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
    val totalTarget = targets.sumOf { it.nominal }
    val pct = if (totalTarget > 0L) ((saldo * 100L) / totalTarget).toInt().coerceIn(0, 100) else 0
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
