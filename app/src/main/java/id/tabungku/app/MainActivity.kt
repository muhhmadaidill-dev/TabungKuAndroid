package id.tabungku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Warna tema: ubah di sini kalau mau ganti
private val Latar = listOf(Color(0xFF042F2E), Color(0xFF065F46), Color(0xFF0F766E))
private val Emas = Color(0xFFFBBF24)
private val Pudar = Color(0xB3FFFFFF)
private val HijauMuda = Color(0xFF6EE7B7)
private val MerahMuda = Color(0xFFFCA5A5)

// Cache brush & bentuk agar tidak dibuat ulang setiap recomposition/frame
private val LatarBrush = Brush.verticalGradient(Latar)
private val KacaBrush = Brush.linearGradient(listOf(Color(0x38FFFFFF), Color(0x14FFFFFF)))
private val KacaBorderColor = Color(0x40FFFFFF)
private val KacaBentukDefault = RoundedCornerShape(24.dp)
private val GelembungEmasBrush = Brush.radialGradient(listOf(Color(0x55FBBF24), Color.Transparent))
private val GelembungHijauBrush = Brush.radialGradient(listOf(Color(0x4434D399), Color.Transparent))

// Cache brush khusus menu kaca bawah bergaya iOS Liquid Glass
private val DaftarMenu = listOf("Beranda", "Target", "Riwayat")
private val MenuKacaDasarBrush = Brush.verticalGradient(
    listOf(Color(0x88042F2E), Color(0x66064E3B))
)
private val MenuKacaOverlayBrush = Brush.linearGradient(
    listOf(Color(0x36FFFFFF), Color(0x0DFFFFFF), Color(0x24FFFFFF))
)
private val MenuKacaBorderBrush = Brush.linearGradient(
    listOf(Color(0x8CFFFFFF), Color(0x26FFFFFF), Color(0x4DFFFFFF))
)
private val PillKacaFillBrush = Brush.verticalGradient(
    listOf(Color(0x5CFFFFFF), Color(0x26FFFFFF), Color(0x3DFBBF24))
)
private val PillKacaBorderBrush = Brush.linearGradient(
    listOf(Color(0xEBFFFFFF), Color(0x40FFFFFF), Color(0x99FBBF24))
)
private val PillKacaKilauBrush = Brush.horizontalGradient(
    listOf(Color.Transparent, Color(0xAAFFFFFF), Color.Transparent)
)
private val WarnaTeksMenuMati = Color(0xB8FFFFFF)
private val WarnaTeksMenuAktif = Color(0xFFFEF3C7)

// Efek kaca: putih transparan + garis tepi tipis (tanpa alokasi Brush ulang)
private fun Modifier.kaca(bentuk: Shape = KacaBentukDefault) = this
    .clip(bentuk)
    .background(KacaBrush)
    .border(1.dp, KacaBorderColor, bentuk)

// Kartu mengecil halus saat digeser keluar layar tanpa memicu offscreen alpha layer
private fun Modifier.efekScroll(daftar: LazyListState, kunci: Any) = graphicsLayer {
    val items = daftar.layoutInfo.visibleItemsInfo
    var offset = 0
    var ukuran = 0
    var ketemu = false
    for (i in items.indices) {
        val info = items[i]
        if (info.key == kunci) {
            offset = info.offset
            ukuran = info.size
            ketemu = true
            break
        }
    }
    if (!ketemu || ukuran <= 0) return@graphicsLayer
    val tinggi = ukuran.toFloat()
    val keluar = (-offset / tinggi).coerceIn(0f, 1f)
    val skala = 1f - 0.06f * keluar
    scaleX = skala
    scaleY = skala
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val prefs = getSharedPreferences("tabungku", MODE_PRIVATE)
        val (riwayatAwal, targetsAwal) = muatData(prefs)

        setContent {
            var riwayat by remember { mutableStateOf(riwayatAwal) }
            var targets by remember { mutableStateOf(targetsAwal) }
            val saldo = remember(riwayat) { hitungSaldo(riwayat) }
            val totalTarget = remember(targets) { targets.sumOf { it.nominal } }
            val namaTarget = remember(targets) { targets.associate { it.id to it.nama } }
            val terkumpulPerTarget = remember(riwayat) {
                val map = HashMap<String, Long>()
                for (t in riwayat) {
                    val tid = t.targetId ?: continue
                    val delta = if (t.judul == "Tambah") t.jumlah else -t.jumlah
                    map[tid] = (map[tid] ?: 0L) + delta
                }
                map.mapValues { it.value.coerceAtLeast(0L) }
            }

            var halaman by remember { mutableStateOf("Beranda") }

            // State dialog
            var tampilDialogTransaksi by remember { mutableStateOf(false) }
            var jenisDialog by remember { mutableStateOf("Tambah") }
            var transaksiEdit by remember { mutableStateOf<Transaksi?>(null) }
            var targetDefaultId by remember { mutableStateOf<String?>(null) }

            var tampilDialogTarget by remember { mutableStateOf(false) }
            var targetEdit by remember { mutableStateOf<TargetTabungan?>(null) }

            var tampilDialogBackup by remember { mutableStateOf(false) }

            // State filter & pencarian Riwayat
            var kataKunci by remember { mutableStateOf("") }
            var filterJenis by remember { mutableStateOf("Semua") }
            var filterKategori by remember { mutableStateOf("Semua") }
            var filterTarget by remember { mutableStateOf<String?>(null) } // null = semua target

            val snackbar = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            fun beriTahu(pesan: String) {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(pesan)
                }
            }

            fun simpanSemua(riwayatBaru: List<Transaksi>, targetsBaru: List<TargetTabungan>) {
                riwayat = riwayatBaru
                targets = targetsBaru
                simpanData(prefs, riwayatBaru, targetsBaru)
            }

            fun bukaTambahTransaksi(jenis: String, targetId: String? = null) {
                transaksiEdit = null
                jenisDialog = jenis
                targetDefaultId = targetId
                tampilDialogTransaksi = true
            }

            fun bukaEditTransaksi(item: Transaksi) {
                transaksiEdit = item
                jenisDialog = item.judul
                targetDefaultId = item.targetId
                tampilDialogTransaksi = true
            }

            fun bukaTambahTarget() {
                targetEdit = null
                tampilDialogTarget = true
            }

            fun bukaEditTarget(target: TargetTabungan) {
                targetEdit = target
                tampilDialogTarget = true
            }

            // Storage Access Framework untuk ekspor/cadangkan CSV & JSON
            val eksporCsvLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/csv")
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(eksporCsv(riwayat, targets).toByteArray(Charsets.UTF_8))
                    } ?: error("Gagal membuka file.")
                }.onSuccess {
                    beriTahu("Berhasil mengekspor data ke CSV.")
                }.onFailure {
                    beriTahu("Gagal mengekspor CSV: ${it.message}")
                }
            }

            val eksporJsonLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(eksporJson(riwayat, targets).toByteArray(Charsets.UTF_8))
                    } ?: error("Gagal membuka file.")
                }.onSuccess {
                    beriTahu("Backup JSON berhasil disimpan.")
                }.onFailure {
                    beriTahu("Gagal menyimpan backup: ${it.message}")
                }
            }

            val imporJsonLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                runCatching {
                    val isi = contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Gagal membaca file.")
                    imporJson(isi)
                }.onSuccess { (riwayatBaru, targetsBaru) ->
                    simpanSemua(riwayatBaru, targetsBaru)
                    tampilDialogBackup = false
                    beriTahu("Backup dipulihkan: ${riwayatBaru.size} transaksi, ${targetsBaru.size} target.")
                }.onFailure {
                    beriTahu("Gagal memulihkan backup: ${it.message}")
                }
            }

            val daftarKategoriFilter = remember(riwayat) {
                listOf("Semua") + (riwayat.map { it.kategori.ifBlank { "Umum" } } + KATEGORI_MASUK + KATEGORI_KELUAR).distinct()
            }

            val riwayatTerfilter = remember(riwayat, kataKunci, filterJenis, filterKategori, filterTarget, namaTarget) {
                val query = kataKunci.trim().lowercase(Locale.getDefault())
                riwayat.filter { item ->
                    val cocokJenis = when (filterJenis) {
                        "Nabung" -> item.judul == "Tambah"
                        "Ambil" -> item.judul == "Ambil"
                        else -> true
                    }
                    val cocokKategori = filterKategori == "Semua" ||
                        item.kategori.equals(filterKategori, ignoreCase = true)
                    val cocokTarget = filterTarget == null || item.targetId == filterTarget
                    val targetTeks = item.targetId?.let { namaTarget[it].orEmpty() }.orEmpty()
                    val cocokCari = query.isEmpty() ||
                        item.catatan.lowercase(Locale.getDefault()).contains(query) ||
                        item.kategori.lowercase(Locale.getDefault()).contains(query) ||
                        targetTeks.lowercase(Locale.getDefault()).contains(query) ||
                        item.jumlah.toString().contains(query)
                    cocokJenis && cocokKategori && cocokTarget && cocokCari
                }
            }

            MaterialTheme(colorScheme = darkColorScheme(primary = Emas)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(LatarBrush)
                ) {
                    // Gelembung cahaya statis (tanpa redraw terus-menerus di GPU)
                    Box(
                        Modifier.offset(140.dp, 56.dp).size(300.dp)
                            .background(GelembungEmasBrush)
                    )
                    Box(
                        Modifier.offset((-100).dp, 320.dp).size(360.dp)
                            .background(GelembungHijauBrush)
                    )

                    val daftarBeranda = rememberLazyListState()
                    val daftarTarget = rememberLazyListState()
                    val daftarRiwayat = rememberLazyListState()

                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
                        val layar = halaman
                        val daftar = when (layar) {
                            "Target" -> daftarTarget
                            "Riwayat" -> daftarRiwayat
                            else -> daftarBeranda
                        }
                        val judulKecil by remember(daftar) {
                            derivedStateOf { daftar.firstVisibleItemIndex > 0 }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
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

                                when (layar) {
                                    "Beranda" -> {
                                        item(key = "saldo") {
                                            val progres = if (totalTarget > 0) (saldo.toFloat() / totalTarget).coerceIn(0f, 1f) else 0f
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
                                                        if (totalTarget > 0) {
                                                            val label = if (targets.size > 1) "${targets.size} target" else targets.first().nama
                                                            "${(progres * 100).toInt()}% dari ${rupiah(totalTarget)} ($label)"
                                                        } else {
                                                            "Belum ada target"
                                                        },
                                                        color = Pudar,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            }

                                            item(key = "tombol") {
                                                Row(
                                                    Modifier.efekScroll(daftar, "tombol").fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceEvenly
                                                ) {
                                                    Tombol("＋", "Nabung") { bukaTambahTransaksi("Tambah") }
                                                    Tombol("−", "Ambil") { bukaTambahTransaksi("Ambil") }
                                                    Tombol("◎", "Target") { bukaTambahTarget() }
                                                }
                                            }

                                            if (targets.isNotEmpty()) {
                                                item(key = "ringkas_target_judul") {
                                                    Row(
                                                        Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("Target Aktif", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                                        Text(
                                                            "Lihat semua",
                                                            color = Emas,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.clickable { halaman = "Target" }
                                                        )
                                                    }
                                                }
                                                items(targets.take(2), key = { "bt_${it.id}" }) { t ->
                                                    val terkumpul = terkumpulPerTarget[t.id] ?: 0L
                                                    KartuTarget(
                                                        target = t,
                                                        terkumpul = terkumpul,
                                                        modifier = Modifier.animateItem(),
                                                        onEdit = { bukaEditTarget(t) },
                                                        onNabung = { bukaTambahTransaksi("Tambah", t.id) }
                                                    )
                                                }
                                            }

                                            item(key = "insight") {
                                                Insight(
                                                    riwayat = riwayat,
                                                    saldo = saldo,
                                                    target = totalTarget,
                                                    format = ::rupiah,
                                                    modifier = Modifier.efekScroll(daftar, "insight").fillMaxWidth().kaca().padding(22.dp)
                                                )
                                            }

                                            item(key = "judul_riwayat_beranda") {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("Riwayat Terbaru", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                                    if (riwayat.size > 3) {
                                                        Text(
                                                            "Semua",
                                                            color = Emas,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.clickable { halaman = "Riwayat" }
                                                        )
                                                    }
                                                }
                                            }
                                            if (riwayat.isEmpty()) {
                                                item(key = "kosong_beranda") { Text("Belum ada transaksi.", color = Pudar) }
                                            } else {
                                                items(riwayat.take(3), key = { "br_${it.id}" }) { item ->
                                                    KartuTransaksi(
                                                        item = item,
                                                        namaTarget = item.targetId?.let { namaTarget[it] },
                                                        modifier = Modifier.animateItem(),
                                                        onClick = { bukaEditTransaksi(item) }
                                                    )
                                                }
                                            }
                                        }

                                        "Target" -> {
                                            item(key = "target_header") {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("Target Tabungan", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                                    Button(
                                                        onClick = { bukaTambahTarget() },
                                                        colors = ButtonDefaults.buttonColors(containerColor = Emas, contentColor = Latar[0]),
                                                        shape = CircleShape,
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Baru", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }

                                            item(key = "target_ringkasan") {
                                                val progres = if (totalTarget > 0) (saldo.toFloat() / totalTarget).coerceIn(0f, 1f) else 0f
                                                Column(Modifier.fillMaxWidth().kaca().padding(20.dp)) {
                                                    Text("Total Semua Target", color = Pudar, fontSize = 13.sp)
                                                    Text(rupiah(totalTarget), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                                    Spacer(Modifier.height(10.dp))
                                                    Bilah(progres)
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        "Saldo total: ${rupiah(saldo)} (${(progres * 100).toInt()}%)",
                                                        color = Pudar,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            }

                                            if (targets.isEmpty()) {
                                                item(key = "target_kosong") {
                                                    Column(
                                                        Modifier.fillMaxWidth().kaca().padding(22.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Text("Belum ada target tabungan.", color = Color.White, fontWeight = FontWeight.SemiBold)
                                                        Spacer(Modifier.height(6.dp))
                                                        Text(
                                                            "Tambahkan target seperti HP Baru, Liburan, atau Dana Darurat.",
                                                            color = Pudar,
                                                            fontSize = 13.sp
                                                        )
                                                    }
                                                }
                                            } else {
                                                items(targets, key = { "tg_${it.id}" }) { t ->
                                                    val terkumpul = terkumpulPerTarget[t.id] ?: 0L
                                                    KartuTarget(
                                                        target = t,
                                                        terkumpul = terkumpul,
                                                        modifier = Modifier.animateItem(),
                                                        onEdit = { bukaEditTarget(t) },
                                                        onNabung = { bukaTambahTransaksi("Tambah", t.id) }
                                                    )
                                                }
                                            }
                                        }

                                        "Riwayat" -> {
                                            item(key = "riwayat_header") {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("Riwayat Transaksi", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                                    FilledTonalIconButton(
                                                        onClick = { tampilDialogBackup = true },
                                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                            containerColor = Color(0x33FFFFFF),
                                                            contentColor = Emas
                                                        )
                                                    ) {
                                                        Icon(Icons.Rounded.Download, contentDescription = "Ekspor & Backup")
                                                    }
                                                }
                                            }

                                            item(key = "riwayat_cari") {
                                                OutlinedTextField(
                                                    value = kataKunci,
                                                    onValueChange = { kataKunci = it },
                                                    placeholder = { Text("Cari catatan, kategori, target...", color = Pudar) },
                                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Pudar) },
                                                    trailingIcon = {
                                                        if (kataKunci.isNotEmpty()) {
                                                            IconButton(onClick = { kataKunci = "" }) {
                                                                Icon(Icons.Rounded.Close, contentDescription = "Bersihkan", tint = Pudar)
                                                            }
                                                        }
                                                    },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(18.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = Emas,
                                                        unfocusedBorderColor = Color(0x40FFFFFF),
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    ),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }

                                            item(key = "riwayat_filter") {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Row(
                                                        Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        listOf("Semua", "Nabung", "Ambil").forEach { opsi ->
                                                            FilterChip(
                                                                selected = filterJenis == opsi,
                                                                onClick = { filterJenis = opsi },
                                                                label = { Text(opsi) }
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        daftarKategoriFilter.forEach { kat ->
                                                            FilterChip(
                                                                selected = filterKategori == kat,
                                                                onClick = { filterKategori = kat },
                                                                label = { Text(kat) }
                                                            )
                                                        }
                                                    }
                                                    if (targets.isNotEmpty()) {
                                                        Row(
                                                            Modifier.horizontalScroll(rememberScrollState()),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            FilterChip(
                                                                selected = filterTarget == null,
                                                                onClick = { filterTarget = null },
                                                                label = { Text("Semua Target") }
                                                            )
                                                            targets.forEach { t ->
                                                                FilterChip(
                                                                    selected = filterTarget == t.id,
                                                                    onClick = { filterTarget = t.id },
                                                                    label = { Text(t.nama) }
                                                                )
                                                            }
                                                        }
                                                    }
                                                    val totalFilter = hitungSaldo(riwayatTerfilter)
                                                    Text(
                                                        "${riwayatTerfilter.size} transaksi • Bersih: ${rupiah(totalFilter)}",
                                                        color = Pudar,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }

                                            if (riwayatTerfilter.isEmpty()) {
                                                item(key = "riwayat_kosong") {
                                                    Text(
                                                        if (riwayat.isEmpty()) "Belum ada transaksi." else "Tidak ada transaksi yang cocok dengan filter.",
                                                        color = Pudar
                                                    )
                                                }
                                            } else {
                                                items(riwayatTerfilter, key = { "rw_${it.id}" }) { item ->
                                                    KartuTransaksi(
                                                        item = item,
                                                        namaTarget = item.targetId?.let { namaTarget[it] },
                                                        modifier = Modifier.animateItem(),
                                                        onClick = { bukaEditTransaksi(item) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                JudulKaca(judulKecil, rupiah(saldo))
                            }

                        // Menu bawah melayang bergaya iOS Liquid Glass
                        MenuKacaBawah(
                            halaman = halaman,
                            onPilih = { halaman = it },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                        )
                    }

                    SnackbarHost(
                        hostState = snackbar,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .safeDrawingPadding()
                            .padding(bottom = 76.dp, start = 20.dp, end = 20.dp)
                    )
                }

                if (tampilDialogTransaksi) {
                    DialogTransaksi(
                        jenisAwal = jenisDialog,
                        transaksiEdit = transaksiEdit,
                        targetDefaultId = targetDefaultId,
                        targets = targets,
                        saldoSaatIni = saldo,
                        onSimpan = { jenis, nominal, kategori, catatan, targetId ->
                            val edit = transaksiEdit
                            val riwayatBaru = if (edit == null) {
                                listOf(
                                    Transaksi(
                                        judul = jenis,
                                        jumlah = nominal,
                                        kategori = kategori,
                                        catatan = catatan,
                                        targetId = targetId
                                    )
                                ) + riwayat
                            } else {
                                riwayat.map {
                                    if (it.id == edit.id) {
                                        it.copy(
                                            judul = jenis,
                                            jumlah = nominal,
                                            kategori = kategori,
                                            catatan = catatan,
                                            targetId = targetId
                                        )
                                    } else it
                                }
                            }

                            if (hitungSaldo(riwayatBaru) < 0L) {
                                return@DialogTransaksi "Saldo tidak mencukupi untuk perubahan ini."
                            }
                            simpanSemua(riwayatBaru, targets)
                            tampilDialogTransaksi = false
                            beriTahu(if (edit == null) "Transaksi disimpan." else "Transaksi diperbarui.")
                            null
                        },
                        onHapus = transaksiEdit?.let { edit ->
                            {
                                val riwayatLama = riwayat
                                val riwayatBaru = riwayat.filterNot { it.id == edit.id }
                                if (hitungSaldo(riwayatBaru) < 0L) {
                                    beriTahu("Tidak bisa menghapus karena saldo akan menjadi negatif.")
                                } else {
                                    simpanSemua(riwayatBaru, targets)
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        val hasil = snackbar.showSnackbar(
                                            message = "Transaksi dihapus & saldo dihitung ulang.",
                                            actionLabel = "Batalkan",
                                            duration = SnackbarDuration.Long
                                        )
                                        if (hasil == SnackbarResult.ActionPerformed) {
                                            simpanSemua(riwayatLama, targets)
                                        }
                                    }
                                }
                                tampilDialogTransaksi = false
                            }
                        },
                        onTutup = { tampilDialogTransaksi = false }
                    )
                }

                if (tampilDialogTarget) {
                    DialogTarget(
                        targetEdit = targetEdit,
                        onSimpan = { nama, nominal ->
                            val edit = targetEdit
                            val targetsBaru = if (edit == null) {
                                targets + TargetTabungan(nama = nama, nominal = nominal)
                            } else {
                                targets.map {
                                    if (it.id == edit.id) it.copy(nama = nama, nominal = nominal) else it
                                }
                            }
                            simpanSemua(riwayat, targetsBaru)
                            tampilDialogTarget = false
                            beriTahu(if (edit == null) "Target ditambahkan." else "Target diperbarui.")
                        },
                        onHapus = targetEdit?.let { edit ->
                            {
                                val targetsBaru = targets.filterNot { it.id == edit.id }
                                val riwayatBaru = riwayat.map {
                                    if (it.targetId == edit.id) it.copy(targetId = null) else it
                                }
                                if (filterTarget == edit.id) filterTarget = null
                                simpanSemua(riwayatBaru, targetsBaru)
                                tampilDialogTarget = false
                                beriTahu("Target dihapus.")
                            }
                        },
                        onTutup = { tampilDialogTarget = false }
                    )
                }

                if (tampilDialogBackup) {
                    val stempel = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    DialogBackup(
                        jumlahTransaksi = riwayat.size,
                        jumlahTarget = targets.size,
                        onEksporCsv = {
                            tampilDialogBackup = false
                            eksporCsvLauncher.launch("TabungKu_$stempel.csv")
                        },
                        onEksporJson = {
                            tampilDialogBackup = false
                            eksporJsonLauncher.launch("TabungKu_Backup_$stempel.json")
                        },
                        onImporJson = {
                            imporJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onTutup = { tampilDialogBackup = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun KartuTransaksi(
    item: Transaksi,
    namaTarget: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val masuk = item.judul == "Tambah"
    Row(
        modifier
            .fillMaxWidth()
            .kaca()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    if (masuk) "Nabung" else "Ambil",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                TagKecil(item.kategori.ifBlank { "Umum" }, Color(0x33FFFFFF), Color.White)
                if (!namaTarget.isNullOrBlank()) {
                    TagKecil(namaTarget, Color(0x33FBBF24), Emas)
                }
            }
            if (item.catatan.isNotBlank()) {
                Text(
                    item.catatan,
                    color = Color(0xE6FFFFFF),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(formatTanggal(item.waktu), color = Pudar, fontSize = 11.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            (if (masuk) "+ " else "− ") + rupiah(item.jumlah),
            color = if (masuk) HijauMuda else MerahMuda,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun KartuTarget(
    target: TargetTabungan,
    terkumpul: Long,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onNabung: () -> Unit
) {
    val progres = (terkumpul.toFloat() / target.nominal.coerceAtLeast(1L)).coerceIn(0f, 1f)
    Column(
        modifier
            .fillMaxWidth()
            .kaca()
            .clickable(onClick = onEdit)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(target.nama, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    "${rupiah(terkumpul)} / ${rupiah(target.nominal)}",
                    color = Pudar,
                    fontSize = 12.sp
                )
            }
            TextButton(onClick = onNabung) {
                Text("+ Nabung", color = Emas, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Bilah(progres)
        Text(
            if (terkumpul >= target.nominal) "Target tercapai 🎉"
            else "${(progres * 100).toInt()}% • Kurang ${rupiah((target.nominal - terkumpul).coerceAtLeast(0L))}",
            color = if (terkumpul >= target.nominal) HijauMuda else Pudar,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun TagKecil(teks: String, latar: Color, warnaTeks: Color) {
    Text(
        teks,
        color = warnaTeks,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(latar)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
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

// Menu bawah melayang dengan indikator kaca geser bergaya iOS (tap & drag)
@Composable
private fun MenuKacaBawah(
    halaman: String,
    onPilih: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val indeksAktif = remember(halaman) {
        DaftarMenu.indexOf(halaman).coerceAtLeast(0)
    }
    val posisiPill = remember { Animatable(indeksAktif.toFloat()) }
    var sedangGeser by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val halamanTerbaru by rememberUpdatedState(halaman)
    val indeksTerbaru by rememberUpdatedState(indeksAktif)

    val skalaTekan by animateFloatAsState(
        targetValue = if (sedangGeser) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "skala_pill"
    )

    LaunchedEffect(indeksAktif, sedangGeser) {
        if (!sedangGeser) {
            posisiPill.animateTo(
                targetValue = indeksAktif.toFloat(),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f)
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(CircleShape)
            .background(MenuKacaDasarBrush)
            .background(MenuKacaOverlayBrush)
            .border(1.dp, MenuKacaBorderBrush, CircleShape)
            .padding(6.dp)
    ) {
        val lebarTab = maxWidth / DaftarMenu.size
        val lebarTabPx = with(density) { lebarTab.toPx() }.coerceAtLeast(1f)
        val batasMax = (DaftarMenu.size - 1).toFloat()

        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(lebarTabPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { sedangGeser = true },
                        onDragEnd = {
                            sedangGeser = false
                            val targetIndeks = posisiPill.value.roundToInt().coerceIn(0, DaftarMenu.lastIndex)
                            val targetNama = DaftarMenu[targetIndeks]
                            if (targetNama != halamanTerbaru) {
                                onPilih(targetNama)
                            } else {
                                scope.launch {
                                    posisiPill.animateTo(
                                        targetIndeks.toFloat(),
                                        spring(dampingRatio = 0.72f, stiffness = 360f)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            sedangGeser = false
                            scope.launch {
                                posisiPill.animateTo(
                                    indeksTerbaru.toFloat(),
                                    spring(dampingRatio = 0.72f, stiffness = 360f)
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val baru = (posisiPill.value + dragAmount / lebarTabPx)
                                .coerceIn(-0.10f, batasMax + 0.10f)
                            scope.launch { posisiPill.snapTo(baru) }
                        }
                    )
                }
        ) {
            // Indikator pill kaca yang meluncur halus antar tab (GPU-only graphicsLayer)
            Box(
                Modifier
                    .width(lebarTab)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val pos = posisiPill.value
                        val jarakDariTarget = abs(pos - indeksAktif.toFloat()).coerceIn(0f, 1f)
                        val efekRegang = if (sedangGeser) 0f else jarakDariTarget * 0.08f
                        translationX = pos * lebarTabPx
                        scaleX = skalaTekan + efekRegang
                        scaleY = if (sedangGeser) 1.08f else 1f - (jarakDariTarget * 0.03f)
                    }
                    .clip(CircleShape)
                    .background(PillKacaFillBrush)
                    .border(1.dp, PillKacaBorderBrush, CircleShape)
            ) {
                // Kilau cahaya halus di tepi atas kaca (efek pantulan iOS)
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 1.dp, start = 14.dp, end = 14.dp)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(PillKacaKilauBrush)
                )
            }

            // Label tab Beranda, Target, Riwayat
            Row(Modifier.fillMaxSize()) {
                DaftarMenu.forEachIndexed { index, nama ->
                    val interaksi = remember { MutableInteractionSource() }
                    val kedekatan by remember(index) {
                        derivedStateOf { (1f - abs(posisiPill.value - index)).coerceIn(0f, 1f) }
                    }
                    val warnaTeks = lerp(WarnaTeksMenuMati, WarnaTeksMenuAktif, kedekatan)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interaksi,
                                indication = null
                            ) {
                                onPilih(nama)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = nama,
                            color = warnaTeks,
                            fontWeight = if (kedekatan > 0.5f) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            modifier = Modifier.graphicsLayer {
                                val s = 0.96f + 0.06f * kedekatan
                                scaleX = s
                                scaleY = s
                            }
                        )
                    }
                }
            }
        }
    }
}
