package id.tabungku.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

private const val SEHARI = 86_400_000L

private data class DataInsight(
    val masuk: Long,
    val keluar: Long,
    val bersihBulanLalu: Long,
    val minggu: List<Pair<String, Long>>,
    val tertinggi: Long,
    val teksPerkiraan: String,
    val perKategoriMasuk: List<Pair<String, Long>>,
    val perKategoriKeluar: List<Pair<String, Long>>
)

private fun awalHari(mundur: Int): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -mundur)
}.timeInMillis

private fun nilai(t: Transaksi) = when {
    t.isTransfer -> 0L
    t.judul == "Tambah" -> t.jumlah
    else -> -t.jumlah
}

private fun perkiraan(riwayat: List<Transaksi>, saldo: Long, target: Long): String {
    if (target <= 0) return "Atur target untuk melihat perkiraan."
    if (saldo >= target) return "Target tercapai 🎉"
    val sekarang = System.currentTimeMillis()
    val bertanggal = riwayat.filter { !it.isTransfer && it.waktu > 0 }
    val pertama = bertanggal.minOfOrNull { it.waktu }
        ?: return "Nabung dulu supaya perkiraan muncul."
    val hari = ((sekarang - pertama) / SEHARI + 1).coerceIn(7L, 30L)
    val bersih = bertanggal.filter { it.waktu >= sekarang - 30 * SEHARI }.sumOf { nilai(it) }
    if (bersih <= 0) return "Belum ada tabungan bersih belakangan ini."
    val sisaHari = ceil((target - saldo).toDouble() * hari / bersih).toLong()
    if (sisaHari > 3650) return "Target masih lebih dari 10 tahun lagi."
    val tanggal = SimpleDateFormat("d MMM yyyy", Locale("in", "ID"))
        .format(sekarang + sisaHari * SEHARI)
    return "Target tercapai sekitar $tanggal ($sisaHari hari lagi)."
}

private fun hitungInsight(riwayat: List<Transaksi>, saldo: Long, target: Long): DataInsight {
    val awalBulanIni = Calendar.getInstance().apply {
        timeInMillis = awalHari(0)
        set(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis
    val awalBulanLalu = Calendar.getInstance().apply {
        timeInMillis = awalBulanIni
        add(Calendar.MONTH, -1)
    }.timeInMillis

    var masuk = 0L
    var keluar = 0L
    var bersihBulanLalu = 0L
    val katMasukMap = HashMap<String, Long>()
    val katKeluarMap = HashMap<String, Long>()
    for (t in riwayat) {
        if (t.isTransfer) continue
        if (t.waktu >= awalBulanIni) {
            val kat = t.kategori.ifBlank { "Umum" }
            if (t.judul == "Tambah") {
                masuk += t.jumlah
                katMasukMap[kat] = (katMasukMap[kat] ?: 0L) + t.jumlah
            } else {
                keluar += t.jumlah
                katKeluarMap[kat] = (katKeluarMap[kat] ?: 0L) + t.jumlah
            }
        } else if (t.waktu in awalBulanLalu until awalBulanIni) {
            bersihBulanLalu += nilai(t)
        }
    }

    val batasHari = LongArray(7) { awalHari(6 - it) }
    val totalHari = LongArray(7)
    for (t in riwayat) {
        if (t.isTransfer || t.judul != "Tambah") continue
        val w = t.waktu
        if (w < batasHari[0]) continue
        for (i in 6 downTo 0) {
            if (w >= batasHari[i]) {
                totalHari[i] += t.jumlah
                break
            }
        }
    }
    val namaHari = SimpleDateFormat("EEE", Locale("in", "ID"))
    val minggu = List(7) { i -> namaHari.format(batasHari[i]) to totalHari[i] }
    val tertinggi = (totalHari.maxOrNull() ?: 0L).coerceAtLeast(1L)

    val perKategoriMasuk = katMasukMap.entries
        .sortedByDescending { it.value }
        .take(5)
        .map { it.key to it.value }

    val perKategoriKeluar = katKeluarMap.entries
        .sortedByDescending { it.value }
        .take(5)
        .map { it.key to it.value }

    return DataInsight(
        masuk = masuk,
        keluar = keluar,
        bersihBulanLalu = bersihBulanLalu,
        minggu = minggu,
        tertinggi = tertinggi,
        teksPerkiraan = perkiraan(riwayat, saldo, target),
        perKategoriMasuk = perKategoriMasuk,
        perKategoriKeluar = perKategoriKeluar
    )
}

// Hitung titik saldo harian kumulatif untuk grafik garis
private fun hitungTitikSaldo(riwayat: List<Transaksi>, jumlahHari: Int): List<Long> {
    val nonTransfer = riwayat.filter { !it.isTransfer && it.waktu > 0L }.sortedBy { it.waktu }
    if (nonTransfer.isEmpty()) return List(jumlahHari.coerceAtMost(12)) { 0L }

    val titik = mutableListOf<Long>()
    val step = when {
        jumlahHari <= 30 -> 2
        jumlahHari <= 90 -> 6
        else -> 30
    }
    val sekarang = awalHari(0) + SEHARI - 1L
    val mulai = awalHari(jumlahHari - 1)
    var saldoJalan = nonTransfer.filter { it.waktu < mulai }.sumOf { nilai(it) }
    var idx = nonTransfer.indexOfFirst { it.waktu >= mulai }.let { if (it < 0) nonTransfer.size else it }

    var t = mulai
    while (t <= sekarang) {
        val akhir = (t + step * SEHARI).coerceAtMost(sekarang + 1L)
        while (idx < nonTransfer.size && nonTransfer[idx].waktu < akhir) {
            saldoJalan += nilai(nonTransfer[idx])
            idx++
        }
        titik.add(saldoJalan.coerceAtLeast(0L))
        t = akhir
    }
    if (titik.size < 2) {
        val akhirSaldo = nonTransfer.sumOf { nilai(it) }.coerceAtLeast(0L)
        return listOf(0L, akhirSaldo)
    }
    return titik
}

@Composable
fun Insight(
    riwayat: List<Transaksi>,
    saldo: Long,
    target: Long,
    pengaturan: PengaturanApp,
    format: (Long) -> String,
    accent: Color = Color(0xFFFBBF24),
    modifier: Modifier = Modifier
) {
    var rentang by remember { mutableStateOf("1B") }
    val data = remember(riwayat, saldo, target) {
        hitungInsight(riwayat, saldo, target)
    }
    val titikGrafik = remember(riwayat, rentang) {
        val hari = when (rentang) {
            "3B" -> 90
            "1T" -> 365
            else -> 30
        }
        hitungTitikSaldo(riwayat, hari)
    }
    val bersihBulanIni = data.masuk - data.keluar
    val selisih = bersihBulanIni - data.bersihBulanLalu

    Column(modifier) {
        Text("Insight Keuangan", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("Masuk bulan ini: ${format(data.masuk)}", color = Color(0xFF6EE7B7))
        Text("Keluar bulan ini: ${format(data.keluar)}", color = Color(0xFFFCA5A5))
        Spacer(Modifier.height(6.dp))
        Text(
            "Bersih bulan ini: ${format(bersihBulanIni)}",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            when {
                data.bersihBulanLalu == 0L -> "Bulan lalu: ${format(0L)}"
                selisih > 0L -> "📈 Naik ${format(selisih)} dibanding bulan lalu"
                selisih < 0L -> "📉 Turun ${format(-selisih)} dibanding bulan lalu"
                else -> "Stabil dibanding bulan lalu"
            },
            color = when {
                selisih > 0L -> Color(0xFF6EE7B7)
                selisih < 0L -> Color(0xFFFCA5A5)
                else -> Color(0xB3FFFFFF)
            },
            fontSize = 12.sp
        )

        // Anggaran Pengeluaran Bulanan (Budget)
        if (pengaturan.budgetBulanan > 0L) {
            val terpakai = data.keluar
            val rasio = (terpakai.toFloat() / pengaturan.budgetBulanan.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val warnaBudget = when {
                rasio >= 1f -> Color(0xFFFCA5A5)
                rasio >= 0.8f -> Color(0xFFFBBF24)
                else -> Color(0xFF6EE7B7)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Budget Keluar Bulan Ini", color = Color(0xCCFFFFFF), fontSize = 12.sp)
                Text("${(rasio * 100).toInt()}%", color = warnaBudget, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxWidth(rasio).fillMaxHeight().background(warnaBudget))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    terpakai >= pengaturan.budgetBulanan -> "⚠️ Melebihi batas ${format(pengaturan.budgetBulanan)}"
                    rasio >= 0.8f -> "Mendekati batas ${format(pengaturan.budgetBulanan)}"
                    else -> "${format(terpakai)} / ${format(pengaturan.budgetBulanan)}"
                },
                color = warnaBudget,
                fontSize = 11.sp
            )
        }

        // Grafik Pertumbuhan Saldo (Line / Area Chart)
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Pertumbuhan Saldo", color = Color(0xB3FFFFFF), fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("1B", "3B", "1T").forEach { opsi ->
                    val aktif = rentang == opsi
                    Text(
                        opsi,
                        color = if (aktif) Color(0xFF042F2E) else Color(0xCCFFFFFF),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (aktif) accent else Color(0x22FFFFFF))
                            .border(0.7.dp, if (aktif) accent else Color(0x33FFFFFF), CircleShape)
                            .clickable { rentang = opsi }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        GrafikGarisSaldo(
            titik = titikGrafik,
            aksen = accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x16FFFFFF))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        )

        Spacer(Modifier.height(14.dp))
        Text("Nabung 7 hari terakhir", color = Color(0xB3FFFFFF), fontSize = 13.sp)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            data.minggu.forEach { (hari, jumlah) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val tinggi = 4f + 64f * (jumlah.toFloat() / data.tertinggi)
                    Box(
                        Modifier.width(22.dp).height(tinggi.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (jumlah > 0) accent else Color(0x33FFFFFF))
                    )
                    Text(hari, color = Color(0xB3FFFFFF), fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(data.teksPerkiraan, color = Color.White, fontSize = 13.sp)

        val hasKatMasuk = data.perKategoriMasuk.isNotEmpty()
        val hasKatKeluar = data.perKategoriKeluar.isNotEmpty()
        if (hasKatMasuk || hasKatKeluar) {
            var modeDonut by remember { mutableStateOf(if (hasKatKeluar) "Keluar" else "Masuk") }
            val daftarAktif = if (modeDonut == "Keluar" && hasKatKeluar) {
                data.perKategoriKeluar
            } else if (hasKatMasuk) {
                data.perKategoriMasuk
            } else {
                data.perKategoriKeluar
            }
            val totalDonut = daftarAktif.sumOf { it.second }.coerceAtLeast(1L)
            val palet = remember(accent) {
                listOf(
                    accent,
                    Color(0xFF34D399),
                    Color(0xFF38BDF8),
                    Color(0xFFF472B6),
                    Color(0xFFA78BFA)
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Distribusi Kategori", color = Color(0xB3FFFFFF), fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Masuk", "Keluar").forEach { opsi ->
                        val aktif = modeDonut == opsi
                        Text(
                            opsi,
                            color = if (aktif) Color(0xFF042F2E) else Color(0xCCFFFFFF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (aktif) accent else Color(0x22FFFFFF))
                                .border(0.7.dp, if (aktif) accent else Color(0x33FFFFFF), CircleShape)
                                .clickable { modeDonut = opsi }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x16FFFFFF))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GrafikDonutKategori(
                    items = daftarAktif,
                    palet = palet,
                    modifier = Modifier.size(92.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    daftarAktif.forEachIndexed { idx, (nama, total) ->
                        val persen = ((total * 100L) / totalDonut).toInt()
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(palet[idx % palet.size])
                                )
                                Text(
                                    "${emojiUntukKategori(nama, pengaturan)} $nama",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                            Text(
                                "$persen%",
                                color = palet[idx % palet.size],
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrafikDonutKategori(
    items: List<Pair<String, Long>>,
    palet: List<Color>,
    modifier: Modifier = Modifier
) {
    val total = items.sumOf { it.second }.coerceAtLeast(1L).toFloat()
    Canvas(modifier = modifier) {
        val strokeWidth = 14.dp.toPx()
        var startAngle = -90f
        items.forEachIndexed { idx, (_, nilaiItem) ->
            val sweep = (nilaiItem.toFloat() / total) * 360f
            drawArc(
                color = palet[idx % palet.size],
                startAngle = startAngle,
                sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            startAngle += sweep
        }
    }
}

@Composable
private fun GrafikGarisSaldo(
    titik: List<Long>,
    aksen: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = (titik.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val minVal = (titik.minOrNull() ?: 0L)
    val range = (maxVal - minVal).coerceAtLeast(1L)

    Canvas(modifier = modifier) {
        if (titik.size < 2) return@Canvas
        val w = size.width
        val h = size.height
        val stepX = w / (titik.size - 1).coerceAtLeast(1)

        val points = titik.mapIndexed { idx, v ->
            val x = idx * stepX
            val y = h - (((v - minVal).toFloat() / range) * (h * 0.85f)) - (h * 0.07f)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(aksen.copy(alpha = 0.35f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = aksen,
            style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        val last = points.last()
        drawCircle(color = aksen, radius = 6f, center = last)
        drawCircle(color = Color.White, radius = 3f, center = last)
    }
}
