package id.tabungku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

data class Transaksi(val judul: String, val jumlah: Long)

// Warna tema: ubah di sini kalau mau ganti
private val Latar = listOf(Color(0xFF042F2E), Color(0xFF065F46), Color(0xFF0F766E))
private val Emas = Color(0xFFFBBF24)
private val Pudar = Color(0xB3FFFFFF)

// Efek kaca: putih transparan + garis tepi tipis
private fun Modifier.kaca(bentuk: Shape = RoundedCornerShape(24.dp)) = this
    .clip(bentuk)
    .background(Brush.linearGradient(listOf(Color(0x38FFFFFF), Color(0x14FFFFFF))))
    .border(1.dp, Color(0x40FFFFFF), bentuk)

private fun rupiah(angka: Long): String =
    NumberFormat.getCurrencyInstance(Locale("in", "ID"))
        .apply { maximumFractionDigits = 0 }
        .format(angka)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val data = getSharedPreferences("tabungku", MODE_PRIVATE)
        val saldoAwal = data.getLong("saldo", 0L)
        val targetAwal = data.getLong("target", 0L)
        val riwayatAwal = data.getString("riwayat", "").orEmpty()
            .lines()
            .mapNotNull { baris ->
                val bagian = baris.split("|")
                val jumlah = bagian.getOrNull(1)?.toLongOrNull()
                if (jumlah == null) null else Transaksi(bagian[0], jumlah)
            }

        setContent {
            var saldo by remember { mutableLongStateOf(saldoAwal) }
            var target by remember { mutableLongStateOf(targetAwal) }
            var riwayat by remember { mutableStateOf(riwayatAwal) }
            var halaman by remember { mutableStateOf("Beranda") }
            var jenis by remember { mutableStateOf("") } // kosong = dialog tertutup
            var nominal by remember { mutableStateOf("") }
            var pesan by remember { mutableStateOf("") }

            fun buka(pilihan: String) {
                jenis = pilihan
                nominal = ""
                pesan = ""
            }

            fun simpan() {
                val angka = nominal.toLongOrNull()
                if (angka == null || angka <= 0) {
                    pesan = "Masukkan nominal yang benar."
                    return
                }
                if (jenis == "Ambil" && angka > saldo) {
                    pesan = "Saldo tidak mencukupi."
                    return
                }
                if (jenis == "Target") {
                    target = angka
                } else {
                    saldo += if (jenis == "Ambil") -angka else angka
                    riwayat = listOf(Transaksi(jenis, angka)) + riwayat
                }
                data.edit()
                    .putLong("saldo", saldo)
                    .putLong("target", target)
                    .putString("riwayat", riwayat.joinToString("\n") { "${it.judul}|${it.jumlah}" })
                    .apply()
                jenis = ""
            }

            MaterialTheme(colorScheme = darkColorScheme(primary = Emas)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(Latar))
                ) {
                    // Lingkaran hiasan di belakang kaca
                    Box(Modifier.offset(180.dp, 60.dp).size(220.dp).clip(CircleShape).background(Color(0x55FBBF24)))
                    Box(Modifier.offset((-90).dp, 360.dp).size(260.dp).clip(CircleShape).background(Color(0x4434D399)))

                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(vertical = 16.dp)
                        ) {
                            item {
                                Text("Halo 👋", color = Pudar)
                                Text("TabungKu", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            }

                            if (halaman == "Beranda") {
                                item {
                                    val progres = if (target > 0) (saldo.toFloat() / target).coerceIn(0f, 1f) else 0f
                                    Column(Modifier.fillMaxWidth().kaca().padding(22.dp)) {
                                        Text("Total Tabungan", color = Pudar)
                                        Text(rupiah(saldo), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(16.dp))
                                        Bilah(progres)
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            if (target > 0) "${(progres * 100).toInt()}% dari ${rupiah(target)}"
                                            else "Belum ada target",
                                            color = Pudar
                                        )
                                    }
                                }
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        Tombol("＋", "Nabung") { buka("Tambah") }
                                        Tombol("−", "Ambil") { buka("Ambil") }
                                        Tombol("◎", "Target") { buka("Target") }
                                    }
                                }
                            }

                            item {
                                Text("Riwayat", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            if (riwayat.isEmpty()) {
                                item { Text("Belum ada transaksi.", color = Pudar) }
                            }
                            items(if (halaman == "Beranda") riwayat.take(3) else riwayat) { item ->
                                val masuk = item.judul == "Tambah"
                                Row(
                                    Modifier.fillMaxWidth().kaca().padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (masuk) "Nabung" else "Ambil",
                                        color = Color.White,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        (if (masuk) "+ " else "− ") + rupiah(item.jumlah),
                                        color = if (masuk) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Menu bawah melayang
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp).kaca(CircleShape).padding(6.dp)
                        ) {
                            listOf("Beranda", "Riwayat").forEach { nama ->
                                val aktif = halaman == nama
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (aktif) Emas else Color.Transparent)
                                        .clickable { halaman = nama }
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(nama, color = if (aktif) Latar[0] else Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (jenis.isNotEmpty()) {
                    AlertDialog(
                        onDismissRequest = { jenis = "" },
                        title = { Text(if (jenis == "Target") "Atur Target" else "$jenis Tabungan") },
                        text = {
                            Column {
                                OutlinedTextField(
                                    value = nominal,
                                    onValueChange = { nominal = it.filter { c -> c.isDigit() } },
                                    label = { Text("Nominal Rupiah") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true
                                )
                                if (pesan.isNotEmpty()) Text(pesan)
                            }
                        },
                        confirmButton = { TextButton(onClick = { simpan() }) { Text("Simpan") } },
                        dismissButton = { TextButton(onClick = { jenis = "" }) { Text("Batal") } }
                    )
                }
            }
        }
    }
}

@Composable
private fun Bilah(progres: Float) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0x33FFFFFF))) {
        Box(Modifier.fillMaxWidth(progres).fillMaxHeight().background(Emas))
    }
}

@Composable
private fun Tombol(ikon: String, nama: String, klik: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(68.dp).kaca(CircleShape).clickable(onClick = klik),
            contentAlignment = Alignment.Center
        ) {
            Text(ikon, color = Emas, fontSize = 28.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(nama, color = Color.White, fontSize = 13.sp)
    }
}
