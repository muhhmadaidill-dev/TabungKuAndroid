package id.tabungku.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val perKategori: List<Pair<String, Long>>
)

private fun awalHari(mundur: Int): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -mundur)
}.timeInMillis

private fun nilai(t: Transaksi) = if (t.judul == "Tambah") t.jumlah else -t.jumlah

// Perkiraan kapan target tercapai, dari rata-rata maksimal 30 hari terakhir
private fun perkiraan(riwayat: List<Transaksi>, saldo: Long, target: Long): String {
    if (target <= 0) return "Atur target untuk melihat perkiraan."
    if (saldo >= target) return "Target tercapai 🎉"
    val sekarang = System.currentTimeMillis()
    val bertanggal = riwayat.filter { it.waktu > 0 }
    val pertama = bertanggal.minOfOrNull { it.waktu }
        ?: return "Nabung dulu supaya perkiraan muncul."
    // Minimal 7 hari agar perkiraan awal tidak terlalu optimistis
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
    val totalKategori = HashMap<String, Long>()
    for (t in riwayat) {
        if (t.waktu >= awalBulanIni) {
            if (t.judul == "Tambah") masuk += t.jumlah else keluar += t.jumlah
            val kat = t.kategori.ifBlank { "Umum" }
            totalKategori[kat] = (totalKategori[kat] ?: 0L) + t.jumlah
        } else if (t.waktu in awalBulanLalu until awalBulanIni) {
            bersihBulanLalu += nilai(t)
        }
    }

    val batasHari = LongArray(7) { awalHari(6 - it) }
    val totalHari = LongArray(7)
    for (t in riwayat) {
        if (t.judul != "Tambah") continue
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

    val perKategori = totalKategori.entries
        .sortedByDescending { it.value }
        .take(3)
        .map { it.key to it.value }

    return DataInsight(
        masuk = masuk,
        keluar = keluar,
        bersihBulanLalu = bersihBulanLalu,
        minggu = minggu,
        tertinggi = tertinggi,
        teksPerkiraan = perkiraan(riwayat, saldo, target),
        perKategori = perKategori
    )
}

@Composable
fun Insight(
    riwayat: List<Transaksi>,
    saldo: Long,
    target: Long,
    format: (Long) -> String,
    accent: Color = Color(0xFFFBBF24),
    modifier: Modifier = Modifier
) {
    val data = remember(riwayat, saldo, target) {
        hitungInsight(riwayat, saldo, target)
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
        Spacer(Modifier.height(14.dp))
        Text("Nabung 7 hari terakhir", color = Color(0xB3FFFFFF), fontSize = 13.sp)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            data.minggu.forEach { (hari, jumlah) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val tinggi = 4f + 70f * (jumlah.toFloat() / data.tertinggi)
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
        Text(data.teksPerkiraan, color = Color.White)

        if (data.perKategori.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("Kategori terbesar bulan ini", color = Color(0xB3FFFFFF), fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            data.perKategori.forEach { (nama, total) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${emojiUntukKategori(nama)} $nama", color = Color.White, fontSize = 13.sp)
                    Text(format(total), color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
