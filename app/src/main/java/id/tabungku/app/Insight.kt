package id.tabungku.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

@Composable
fun Insight(
    riwayat: List<Transaksi>,
    saldo: Long,
    target: Long,
    format: (Long) -> String,
    modifier: Modifier = Modifier
) {
    val awalBulan = Calendar.getInstance().apply {
        timeInMillis = awalHari(0)
        set(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis
    val bulanIni = riwayat.filter { it.waktu >= awalBulan }
    val masuk = bulanIni.filter { it.judul == "Tambah" }.sumOf { it.jumlah }
    val keluar = bulanIni.filter { it.judul == "Ambil" }.sumOf { it.jumlah }

    val namaHari = SimpleDateFormat("EEE", Locale("in", "ID"))
    val minggu = (6 downTo 0).map { mundur ->
        val mulai = awalHari(mundur)
        val selesai = if (mundur == 0) Long.MAX_VALUE else awalHari(mundur - 1)
        namaHari.format(mulai) to riwayat
            .filter { it.judul == "Tambah" && it.waktu >= mulai && it.waktu < selesai }
            .sumOf { it.jumlah }
    }
    val tertinggi = minggu.maxOf { it.second }.coerceAtLeast(1L)

    Column(modifier) {
        Text("Insight Keuangan", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("Masuk bulan ini: ${format(masuk)}", color = Color(0xFF6EE7B7))
        Text("Keluar bulan ini: ${format(keluar)}", color = Color(0xFFFCA5A5))
        Spacer(Modifier.height(14.dp))
        Text("Nabung 7 hari terakhir", color = Color(0xB3FFFFFF), fontSize = 13.sp)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            minggu.forEach { (hari, jumlah) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val tinggi = 4f + 70f * (jumlah.toFloat() / tertinggi)
                    Box(
                        Modifier.width(22.dp).height(tinggi.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (jumlah > 0) Color(0xFFFBBF24) else Color(0x33FFFFFF))
                    )
                    Text(hari, color = Color(0xB3FFFFFF), fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(perkiraan(riwayat, saldo, target), color = Color.White)

        val perKategori = bulanIni
            .groupBy { it.kategori.ifBlank { "Umum" } }
            .mapValues { (_, list) -> list.sumOf { it.jumlah } }
            .entries
            .sortedByDescending { it.value }
            .take(3)
        if (perKategori.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("Kategori terbesar bulan ini", color = Color(0xB3FFFFFF), fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            perKategori.forEach { (nama, total) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(nama, color = Color.White, fontSize = 13.sp)
                    Text(format(total), color = Color(0xFFFBBF24), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
