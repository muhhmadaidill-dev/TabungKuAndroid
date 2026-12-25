package id.tabungku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale

data class Transaksi(val judul: String, val jumlah: Long, val waktu: Long = System.currentTimeMillis())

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

// Kartu mengecil dan memudar saat digeser keluar layar
private fun Modifier.efekScroll(daftar: LazyListState, kunci: Any) = graphicsLayer {
    val layar = daftar.layoutInfo
    val info = layar.visibleItemsInfo.firstOrNull { it.key == kunci } ?: return@graphicsLayer
    val tinggi = info.size.coerceAtLeast(1).toFloat()
    val keluar = (-info.offset / tinggi).coerceIn(0f, 1f)
    val masuk = ((layar.viewportEndOffset - info.offset) / tinggi).coerceIn(0f, 1f)
    val skala = (1f - 0.1f * keluar) * (0.9f + 0.1f * masuk)
    scaleX = skala
    scaleY = skala
    alpha = (1f - keluar) * (0.4f + 0.6f * masuk)
}

// Menampilkan titik ribuan saat mengetik: 3000000 -> 3.000.000
private val TitikRibuan = VisualTransformation { teks ->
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
                if (jumlah == null) null else Transaksi(bagian[0], jumlah, bagian.getOrNull(2)?.toLongOrNull() ?: 0L)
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
                    .putString("riwayat", riwayat.joinToString("\n") { "${it.judul}|${it.jumlah}|${it.waktu}" })
                    .apply()
                jenis = ""
            }

            MaterialTheme(colorScheme = darkColorScheme(primary = Emas)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(Latar))
                ) {
                    // Gelembung cahaya yang bergerak pelan
                    val gerak = rememberInfiniteTransition(label = "gerak")
                    val geserState = gerak.animateFloat(
                        initialValue = 0f,
                        targetValue = 60f,
                        animationSpec = infiniteRepeatable(tween(5000), RepeatMode.Reverse),
                        label = "geser"
                    )
                    // graphicsLayer: hanya posisi yang berubah, layar tidak disusun ulang
                    Box(
                        Modifier.offset(160.dp, 40.dp).size(300.dp)
                            .graphicsLayer { translationX = -geserState.value * density; translationY = geserState.value * density }
                            .background(Brush.radialGradient(listOf(Color(0x66FBBF24), Color.Transparent)))
                    )
                    Box(
                        Modifier.offset((-120).dp, 340.dp).size(360.dp)
                            .graphicsLayer { translationX = geserState.value * density; translationY = -geserState.value * density }
                            .background(Brush.radialGradient(listOf(Color(0x5534D399), Color.Transparent)))
                    )

                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
                        AnimatedContent(
                            targetState = halaman,
                            modifier = Modifier.weight(1f),
                            transitionSpec = {
                                (fadeIn(tween(300)) + scaleIn(tween(300), initialScale = 0.94f)) togetherWith
                                    fadeOut(tween(150))
                            },
                            label = "halaman"
                        ) { layar ->
                        val daftar = rememberLazyListState()
                        val judulKecil by remember {
                            derivedStateOf { daftar.firstVisibleItemIndex > 0 }
                        }
                        Box(Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = daftar,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(vertical = 16.dp)
                        ) {
                            item(key = "judul") {
                                Column(Modifier.efekScroll(daftar, "judul")) {
                                    Text("Halo 👋", color = Pudar)
                                    Text("TabungKu", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                                    Text("BY MUHAMMAD AIDIL", color = Emas, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                                }
                            }

                            if (layar == "Beranda") {
                                item(key = "saldo") {
                                    val progres = if (target > 0) (saldo.toFloat() / target).coerceIn(0f, 1f) else 0f
                                    val progresHalus by animateFloatAsState(
                                        progres, spring(stiffness = Spring.StiffnessLow), label = "progres"
                                    )
                                    Column(Modifier.efekScroll(daftar, "saldo").fillMaxWidth().kaca().padding(22.dp)) {
                                        Text("Total Tabungan", color = Pudar)
                                        AnimatedContent(
                                            targetState = saldo,
                                            transitionSpec = {
                                                (slideInVertically { it } + fadeIn()) togetherWith
                                                    (slideOutVertically { -it } + fadeOut())
                                            },
                                            label = "saldo"
                                        ) { nilai ->
                                            Text(rupiah(nilai), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.height(16.dp))
                                        Bilah(progresHalus.coerceIn(0f, 1f))
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            if (target > 0) "${(progres * 100).toInt()}% dari ${rupiah(target)}"
                                            else "Belum ada target",
                                            color = Pudar
                                        )
                                    }
                                }
                                item(key = "tombol") {
                                    Row(Modifier.efekScroll(daftar, "tombol").fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        Tombol("＋", "Nabung") { buka("Tambah") }
                                        Tombol("−", "Ambil") { buka("Ambil") }
                                        Tombol("◎", "Target") { buka("Target") }
                                    }
                                }
                                item(key = "insight") {
                                    Insight(riwayat, saldo, target, ::rupiah,
                                        Modifier.efekScroll(daftar, "insight").fillMaxWidth().kaca().padding(22.dp))
                                }
                            }

                            item {
                                Text("Riwayat", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            if (riwayat.isEmpty()) {
                                item { Text("Belum ada transaksi.", color = Pudar) }
                            }
                            itemsIndexed(
                                if (layar == "Beranda") riwayat.take(3) else riwayat,
                                key = { i, _ -> "t${riwayat.size - i}" }
                            ) { i, item ->
                                val kunci = "t${riwayat.size - i}"
                                val masuk = item.judul == "Tambah"
                                Row(
                                    Modifier.animateItem().efekScroll(daftar, kunci).fillMaxWidth().kaca().padding(18.dp),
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
                        JudulKaca(judulKecil, rupiah(saldo))
                        }
                        }

                        // Menu bawah melayang
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp).kaca(CircleShape).padding(6.dp)
                        ) {
                            listOf("Beranda", "Riwayat").forEach { nama ->
                                val aktif = halaman == nama
                                val warna by animateColorAsState(
                                    if (aktif) Emas else Color.Transparent, tween(300), label = "menu"
                                )
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(warna)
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
                                    onValueChange = { nominal = it.filter { c -> c.isDigit() }.take(15) },
                                    visualTransformation = TitikRibuan,
                                    prefix = { Text("Rp ") },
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
    val sentuh = remember { MutableInteractionSource() }
    val ditekan by sentuh.collectIsPressedAsState()
    val skala by animateFloatAsState(
        if (ditekan) 0.85f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skala"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(68.dp).scale(skala).kaca(CircleShape)
                .clickable(interactionSource = sentuh, indication = null, onClick = klik),
            contentAlignment = Alignment.Center
        ) {
            Text(ikon, color = Emas, fontSize = 28.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(nama, color = Color.White, fontSize = 13.sp)
    }
}

// Bilah judul kaca yang turun saat layar digeser
@Composable
private fun JudulKaca(tampil: Boolean, saldo: String) {
    AnimatedVisibility(
        visible = tampil,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(CircleShape)
                .background(Color(0xE6064E3B))
                .kaca(CircleShape)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text("TabungKu", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(saldo, color = Emas, fontWeight = FontWeight.Bold)
        }
    }
}
