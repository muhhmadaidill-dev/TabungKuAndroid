package id.tabungku.app

import androidx.compose.foundation.lazy.LazyListScope
import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.SharedPreferences
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Warna dasar tetap
private val Pudar = Color(0xB3FFFFFF)
private val HijauMuda = Color(0xFF6EE7B7)
private val MerahMuda = Color(0xFFFCA5A5)
private val KacaBorderColor = Color(0x17FFFFFF)
private val KacaBentukDefault = RoundedCornerShape(20.dp)

// Cache brush khusus menu kaca bawah bergaya iOS Liquid Glass
private val DaftarMenu = listOf("Beranda", "Target", "Riwayat", "Profil")
private val MenuKacaOverlayBrush = Brush.linearGradient(
    listOf(Color(0x36FFFFFF), Color(0x0DFFFFFF), Color(0x24FFFFFF))
)
private val MenuKacaBorderBrush = Brush.linearGradient(
    listOf(Color(0x8CFFFFFF), Color(0x26FFFFFF), Color(0x4DFFFFFF))
)
private val PillKacaKilauBrush = Brush.horizontalGradient(
    listOf(Color.Transparent, Color(0xAAFFFFFF), Color.Transparent)
)
private val WarnaTeksMenuMati = Color(0xB8FFFFFF)
private val WarnaTeksMenuAktif = Color(0xFFFEF3C7)

// Efek kaca: putih transparan dengan intensitas dinamis + garis tepi tipis
private fun Modifier.kaca(brush: Brush, bentuk: Shape = KacaBentukDefault) = this
    .clip(bentuk)
    .background(brush)
    .border(1.dp, KacaBorderColor, bentuk)

// Kartu mengecil halus saat digeser keluar layar tanpa memicu offscreen alpha layer
// Hindari membaca layoutInfo dan menghitung transform tiap frame scroll.
private fun Modifier.efekScroll(daftar: LazyListState, kunci: Any): Modifier = this

private fun batasWaktuFilter(filter: String): Long {
    if (filter == "Semua") return 0L
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    when (filter) {
        "Minggu Ini" -> cal.add(Calendar.DAY_OF_YEAR, -6)
        "Bulan Ini" -> cal.set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.timeInMillis
}

/** Verifikasi di luar thread UI, sekaligus menghitung percobaan gagal. */
private suspend fun periksaPin(prefs: SharedPreferences, input: String, hash: String): HasilVerifikasiPin =
    withContext(Dispatchers.Default) {
        if (System.currentTimeMillis() < prefs.getLong("pin_kunci_sampai", 0L)) {
            return@withContext HasilVerifikasiPin(false)
        }
        val hasil = verifikasiPin(input, hash)
        val gagal = if (hasil.valid) 0 else prefs.getInt("pin_gagal", 0) + 1
        prefs.edit()
            .putInt("pin_gagal", gagal)
            .putLong("pin_kunci_sampai", System.currentTimeMillis() + jedaPinMs(gagal))
            .apply()
        hasil
    }

private fun pesanPinSalah(prefs: SharedPreferences, biasa: String): String {
    val sisa = prefs.getLong("pin_kunci_sampai", 0L) - System.currentTimeMillis()
    return if (sisa > 0L) "Terlalu banyak salah. Coba lagi dalam ${(sisa + 999) / 1000} detik." else biasa
}

class MainActivity : ComponentActivity() {
    private var pemantauData: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun onStop() {
        super.onStop()
        jadwalkanCadangan(this, jedaDetik = 0)
    }

    private var bukaNabungDariIntent by mutableStateOf(false)
    private var bukaAmbilDariIntent by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("buka_nabung", false)) {
            bukaNabungDariIntent = true
            intent.removeExtra("buka_nabung")
        }
        if (intent.getBooleanExtra("buka_ambil", false)) {
            bukaAmbilDariIntent = true
            intent.removeExtra("buka_ambil")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        if (intent?.getBooleanExtra("buka_nabung", false) == true) {
            bukaNabungDariIntent = true
            intent.removeExtra("buka_nabung")
        }
        if (intent?.getBooleanExtra("buka_ambil", false) == true) {
            bukaAmbilDariIntent = true
            intent.removeExtra("buka_ambil")
        }

        val prefs = getSharedPreferences("tabungku", MODE_PRIVATE)
        pemantauData = SharedPreferences.OnSharedPreferenceChangeListener { _, kunci ->
            if (kunci != KEY_CADANGAN_TERAKHIR && kunci?.startsWith("pin_") != true) {
                jadwalkanCadangan(this)
            }
        }.also { prefs.registerOnSharedPreferenceChangeListener(it) }
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val perangkatPunyaKunciLayar = keyguard.isDeviceSecure

        setContent {
            var riwayat by remember { mutableStateOf(emptyList<Transaksi>()) }
            var targets by remember { mutableStateOf(emptyList<TargetTabungan>()) }
            var pengaturan by remember { mutableStateOf(PengaturanApp()) }
            var terkunci by remember { mutableStateOf(false) }
            var keuangan by remember { mutableStateOf(emptyList<CatatanUang>()) }
            var dataSiap by remember { mutableStateOf(false) }
            var gagalMuatData by remember { mutableStateOf<String?>(null) }

            // Baca SQLite, migrasi data lama, dan proses transaksi berulang di thread IO.
            // UI menampilkan layar pemuatan sampai data siap agar aksi tidak berjalan pada data kosong.
            LaunchedEffect(Unit) {
                val hasil = runCatching {
                    withContext(Dispatchers.IO) {
                        val (riwayatDimuat, targetsAwal) = muatDataDariDb(this@MainActivity, prefs)
                        val pengaturanDimuat = muatPengaturan(prefs)
                        val (riwayatAwal, pengaturanAwal) = prosesTransaksiBerulang(riwayatDimuat, pengaturanDimuat)
                        if (riwayatAwal !== riwayatDimuat) {
                            simpanDataKeDb(this@MainActivity, prefs, riwayatAwal, targetsAwal)
                            simpanPengaturan(prefs, pengaturanAwal)
                        }
                        Triple(riwayatAwal, targetsAwal, pengaturanAwal) to muatKeuangan(prefs)
                    }
                }

                hasil.onSuccess { (data, keuanganAwal) ->
                    riwayat = data.first
                    targets = data.second
                    pengaturan = data.third
                    terkunci = data.third.kunciPinAktif && data.third.pinHash.isNotBlank()
                    keuangan = keuanganAwal
                    if (data.third.pengingatAktif) {
                        jadwalkanPengingat(this@MainActivity, data.third)
                    }
                    dataSiap = true
                }.onFailure { error ->
                    gagalMuatData = error.message ?: "Terjadi kesalahan saat membaca data."
                }
            }
            var tampilKeuangan by rememberSaveable { mutableStateOf(false) }
            var tampilKonfeti by remember { mutableStateOf(false) }

            val tema = remember(pengaturan.tema) { temaUntuk(pengaturan.tema) }
            val aksen = tema.aksen
            val kacaBrush = remember(pengaturan.intensitasKaca) {
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = pengaturan.intensitasKaca),
                        Color.White.copy(alpha = (pengaturan.intensitasKaca * 0.36f).coerceAtLeast(0.05f))
                    )
                )
            }
            val menuDasarBrush = remember(tema.nama) {
                Brush.verticalGradient(listOf(tema.latar[0].copy(alpha = 0.62f), tema.latar[1].copy(alpha = 0.46f)))
            }
            val pillFillBrush = remember(tema.nama) {
                Brush.verticalGradient(listOf(Color(0x5CFFFFFF), Color(0x26FFFFFF), aksen.copy(alpha = 0.25f)))
            }
            val pillBorderBrush = remember(tema.nama) {
                Brush.linearGradient(listOf(Color(0xEBFFFFFF), Color(0x40FFFFFF), aksen.copy(alpha = 0.60f)))
            }

            val baseDensity = LocalDensity.current
            val customDensity = remember(baseDensity, pengaturan.skalaTeks) {
                Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * pengaturan.skalaTeks
                )
            }

            val haptic = LocalHapticFeedback.current
            fun getarHalus(kuat: Boolean = false) {
                if (!pengaturan.hapticAktif) return
                haptic.performHapticFeedback(
                    if (kuat) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                )
            }

            val saldo = remember(riwayat) { hitungSaldo(riwayat) }
            val streak = remember(riwayat) { hitungStreak(riwayat) }
            val totalTarget = remember(targets) { targets.sumOf { it.nominal } }
            val mapTarget = remember(targets) { targets.associateBy { it.id } }
            val daftarPencapaian = remember(riwayat, targets, saldo, streak) {
                hitungPencapaian(riwayat, targets, saldo, streak)
            }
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
            var bukaKelola by remember { mutableStateOf(false) }
            var filterLengkap by remember { mutableStateOf(false) }

            // State dialog
            var tampilDialogTransaksi by remember { mutableStateOf(false) }
            var jenisDialog by remember { mutableStateOf("Tambah") }
            var transaksiEdit by remember { mutableStateOf<Transaksi?>(null) }
            var targetDefaultId by remember { mutableStateOf<String?>(null) }

            var tampilDialogTarget by remember { mutableStateOf(false) }
            var targetEdit by remember { mutableStateOf<TargetTabungan?>(null) }
            var tampilDialogTransfer by remember { mutableStateOf(false) }
            var tampilDialogBackup by remember { mutableStateOf(false) }
            var tampilDialogNominalPengingat by remember { mutableStateOf(false) }
            var tampilDialogBudget by remember { mutableStateOf(false) }
            var tampilDialogKategori by remember { mutableStateOf(false) }
            var tampilDialogBerulang by remember { mutableStateOf(false) }
            var tampilDialogPencapaian by remember { mutableStateOf(false) }
            var tampilDialogNama by remember { mutableStateOf(false) }
            var modeDialogPin by remember { mutableStateOf<String?>(null) }
            var tampilKonfirmasiReset by remember { mutableStateOf(false) }
            var tampilDialogDompet by remember { mutableStateOf(false) }
            var tampilDialogTemplate by remember { mutableStateOf(false) }
            var tampilDialogAlokasi by remember { mutableStateOf(false) }
            var tampilDialogTantangan by remember { mutableStateOf(false) }
            var tampilDialogSimulasi by remember { mutableStateOf(false) }
            var pendingBackup by remember { mutableStateOf<DataBackupLengkap?>(null) }
            var pdfTahunFilter by remember { mutableStateOf<Int?>(null) }
            var pdfBulanFilter by remember { mutableStateOf<Int?>(null) }

            // State filter & pencarian Riwayat
            var kataKunci by remember { mutableStateOf("") }
            var filterJenis by remember { mutableStateOf("Semua") }
            var filterWaktu by remember { mutableStateOf("Semua") }
            var filterKategori by remember { mutableStateOf("Semua") }
            var filterTarget by remember { mutableStateOf<String?>(null) }

            val snackbar = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            // Serialisasi penulisan agar simpan cepat berurutan tidak saling menimpa.
            val simpanMutex = remember { Mutex() }

            fun beriTahu(pesan: String) {
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(pesan)
                }
            }

            fun cekKonfetiTarget(riwayatLama: List<Transaksi>, riwayatBaru: List<Transaksi>, targetsDaftar: List<TargetTabungan>) {
                val adaYangBaruTercapai = targetsDaftar.any { t ->
                    val sebelum = terkumpulUntukTarget(riwayatLama, t.id)
                    val sesudah = terkumpulUntukTarget(riwayatBaru, t.id)
                    sebelum < t.nominal && sesudah >= t.nominal
                }
                if (adaYangBaruTercapai) {
                    getarHalus(kuat = true)
                    tampilKonfeti = true
                    beriTahu("Selamat! Target tabungan tercapai 🎉")
                }
            }

            fun simpanSemua(riwayatBaru: List<Transaksi>, targetsBaru: List<TargetTabungan>) {
                val lama = riwayat
                riwayat = riwayatBaru
                targets = targetsBaru
                // SQLite + serialisasi JSON berjalan di thread IO, bukan thread UI.
                scope.launch {
                    simpanMutex.withLock {
                        withContext(Dispatchers.IO) {
                            simpanDataKeDb(this@MainActivity, prefs, riwayatBaru, targetsBaru)
                        }
                        withContext(Dispatchers.IO) { perbaruiSemuaWidget(this@MainActivity) }
                    }
                    cekKonfetiTarget(lama, riwayatBaru, targetsBaru)
                }
            }

            fun ubahPengaturan(baru: PengaturanApp) {
                pengaturan = baru
                simpanPengaturan(prefs, baru)
                jadwalkanPengingat(this@MainActivity, baru)
                scope.launch(Dispatchers.IO) { perbaruiSemuaWidget(this@MainActivity) }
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

            fun hapusTransaksiDenganUndo(item: Transaksi) {
                val riwayatLama = riwayat
                val riwayatBaru = riwayat.filterNot { it.id == item.id }
                if (hitungSaldo(riwayatBaru) < 0L) {
                    beriTahu("Tidak bisa menghapus karena saldo akan menjadi negatif.")
                    return
                }
                getarHalus(kuat = true)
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

            LaunchedEffect(bukaNabungDariIntent, terkunci) {
                if (bukaNabungDariIntent && !terkunci) {
                    bukaTambahTransaksi("Tambah")
                    bukaNabungDariIntent = false
                }
            }
            LaunchedEffect(bukaAmbilDariIntent, terkunci) {
                if (bukaAmbilDariIntent && !terkunci) {
                    bukaTambahTransaksi("Ambil")
                    bukaAmbilDariIntent = false
                }
            }

            val izinNotifLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { diizinkan ->
                if (diizinkan) {
                    ubahPengaturan(pengaturan.copy(pengingatAktif = true))
                    beriTahu("Pengingat aktif (${formatJam(pengaturan.pengingatJam, pengaturan.pengingatMenit)}).")
                } else {
                    ubahPengaturan(pengaturan.copy(pengingatAktif = false))
                    beriTahu("Izin notifikasi ditolak.")
                }
            }

            val kunciLayarLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    terkunci = false
                }
            }

            fun bukaKunciPerangkat() {
                @Suppress("DEPRECATION")
                val intent = keyguard.createConfirmDeviceCredentialIntent(
                    "Buka TabungKu",
                    "Gunakan sidik jari atau kunci layar perangkat"
                )
                if (intent != null) {
                    kunciLayarLauncher.launch(intent)
                }
            }

            val eksporCsvLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/csv")
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(eksporCsv(riwayat, targets, pengaturan).toByteArray(Charsets.UTF_8))
                            } ?: error("Gagal membuka file.")
                        }
                    }.onSuccess { beriTahu("Berhasil mengekspor data ke CSV.") }
                        .onFailure { beriTahu("Gagal mengekspor CSV: ${it.message}") }
                }
            }

            val imporCsvLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            val isi = contentResolver.openInputStream(uri)?.use { input ->
                                input.bufferedReader(Charsets.UTF_8).readText()
                            } ?: error("Gagal membaca file CSV.")
                            imporCsv(isi, targets, pengaturan)
                        }
                    }.onSuccess { baru ->
                        if (baru.isEmpty()) {
                            beriTahu("Tidak ada transaksi valid ditemukan di file CSV.")
                        } else {
                            val (gabung, _) = gabungData(riwayat, targets, baru, emptyList())
                            simpanSemua(gabung, targets)
                            tampilDialogBackup = false
                            beriTahu("Berhasil mengimpor ${baru.size} transaksi dari CSV.")
                        }
                    }.onFailure {
                        beriTahu("Gagal mengimpor CSV: ${it.message}")
                    }
                }
            }

            val eksporJsonLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/zip")
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(uri, "wt")?.use { out ->
                                tulisArsip(out, eksporJson(riwayat, targets, pengaturan, keuangan), filesDir)
                            } ?: error("Gagal membuka file.")
                        }
                    }.onSuccess { beriTahu("Cadangan lengkap (termasuk foto) disimpan.") }
                        .onFailure { beriTahu("Gagal menyimpan backup: ${it.message}") }
                }
            }

            val autoBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/zip")
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                runCatching {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }.onSuccess {
                    ubahPengaturan(pengaturan.copy(autoBackupAktif = true, autoBackupUri = uri.toString()))
                    beriTahu("Auto-backup aktif. Cadangan diperbarui setiap data berubah.")
                }.onFailure {
                    beriTahu("Gagal mengatur auto-backup: ${it.message}")
                }
            }

            val eksporPdfLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/pdf")
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(uri)?.use { out ->
                                eksporLaporanPdf(out, riwayat, targets, pengaturan, pdfTahunFilter, pdfBulanFilter)
                            } ?: error("Gagal membuka file.")
                        }
                    }.onSuccess { beriTahu("Laporan PDF berhasil disimpan.") }
                        .onFailure { beriTahu("Gagal membuat PDF: ${it.message}") }
                }
            }

            val eksporPngLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("image/png")
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(uri)?.use { out ->
                                eksporKartuRingkasanPng(out, riwayat, targets, pengaturan, tema)
                            } ?: error("Gagal membuka file.")
                        }
                    }.onSuccess { beriTahu("Kartu ringkasan PNG berhasil disimpan.") }
                        .onFailure { beriTahu("Gagal membuat gambar: ${it.message}") }
                }
            }

            val imporJsonLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            val isi = contentResolver.openInputStream(uri)?.use { bacaArsip(it, filesDir) }
                                ?: error("Gagal membaca file.")
                            val data = imporJsonLengkap(isi, pengaturan)
                            data.copy(riwayat = sesuaikanLampiran(data.riwayat, filesDir))
                        }
                    }.onSuccess { backup ->
                        tampilDialogBackup = false
                        pendingBackup = backup
                    }.onFailure {
                        beriTahu("Gagal memulihkan backup: ${it.message}")
                    }
                }
            }

            val daftarKategoriFilter = remember(riwayat, pengaturan) {
                listOf("Semua") + (
                    riwayat.map { it.kategori.ifBlank { "Umum" } } +
                        kategoriUntuk("Tambah", pengaturan) +
                        kategoriUntuk("Ambil", pengaturan)
                    ).distinct()
            }

            val riwayatTerfilter = remember(riwayat, kataKunci, filterJenis, filterWaktu, filterKategori, filterTarget, mapTarget) {
                val query = kataKunci.trim().lowercase(Locale.getDefault())
                val batasWaktu = batasWaktuFilter(filterWaktu)
                riwayat.filter { item ->
                    val cocokJenis = when (filterJenis) {
                        "Nabung" -> !item.isTransfer && item.judul == "Tambah"
                        "Ambil" -> !item.isTransfer && item.judul == "Ambil"
                        "Transfer" -> item.isTransfer
                        else -> true
                    }
                    val cocokWaktu = batasWaktu == 0L || item.waktu >= batasWaktu
                    val cocokKategori = filterKategori == "Semua" ||
                        item.kategori.equals(filterKategori, ignoreCase = true)
                    val cocokTarget = filterTarget == null || item.targetId == filterTarget
                    val targetTeks = item.targetId?.let { mapTarget[it]?.nama.orEmpty() }.orEmpty()
                    val cocokCari = query.isEmpty() ||
                        item.catatan.lowercase(Locale.getDefault()).contains(query) ||
                        item.kategori.lowercase(Locale.getDefault()).contains(query) ||
                        targetTeks.lowercase(Locale.getDefault()).contains(query) ||
                        item.jumlah.toString().contains(query)
                    cocokJenis && cocokWaktu && cocokKategori && cocokTarget && cocokCari
                }
            }

            CompositionLocalProvider(LocalDensity provides customDensity) {
                MaterialTheme(colorScheme = darkColorScheme(primary = aksen)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(tema.latarBrush)
                    ) {
                        Box(
                            Modifier.offset(140.dp, 56.dp).size(300.dp)
                                .background(tema.gelembungAtasBrush)
                        )
                        Box(
                            Modifier.offset((-100).dp, 320.dp).size(360.dp)
                                .background(tema.gelembungBawahBrush)
                        )

                        val daftarBeranda = rememberLazyListState()
                        val daftarTarget = rememberLazyListState()
                        val daftarRiwayat = rememberLazyListState()
                        val daftarSetelan = rememberLazyListState()

                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
                            val layar = halaman
                            val daftar = when (layar) {
                                "Target" -> daftarTarget
                                "Riwayat" -> daftarRiwayat
                                "Profil" -> daftarSetelan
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
                                    if (layar == "Beranda") item(key = "judul") {
                                        val sapaan = if (pengaturan.namaPanggilan.isNotBlank()) {
                                            "Halo, ${pengaturan.namaPanggilan}"
                                        } else {
                                            "Halo"
                                        }
                                        Column {
                                            Text(sapaan, color = Pudar, fontSize = 14.sp)
                                            Text("TabungKu", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                                            Text("by Muhammad Aidil", color = aksen, fontSize = 12.sp)
                                        }
                                    }

                                    val fiturTab: LazyListScope.() -> Unit = {
                                        halamanSetelan(
                                            bagian = layar,
                                            pengaturan = pengaturan,
                                            tema = tema,
                                            perangkatPunyaKunciLayar = perangkatPunyaKunciLayar,
                                            jumlahTransaksi = riwayat.size,
                                            jumlahTarget = targets.size,
                                            jumlahPencapaianTerbuka = daftarPencapaian.count { it.terbuka },
                                            totalPencapaian = daftarPencapaian.size,
                                            kacaModifier = Modifier.fillMaxWidth().kaca(kacaBrush),
                                            onUbahNamaPanggilan = { tampilDialogNama = true },
                                            onUbahTema = { namaTema ->
                                                getarHalus()
                                                ubahPengaturan(pengaturan.copy(tema = namaTema))
                                            },
                                            onUbahIntensitasKaca = { v ->
                                                ubahPengaturan(pengaturan.copy(intensitasKaca = v))
                                            },
                                            onUbahSkalaTeks = { v ->
                                                ubahPengaturan(pengaturan.copy(skalaTeks = v))
                                            },
                                            onUbahSembunyiSaldo = { aktif ->
                                                getarHalus()
                                                ubahPengaturan(pengaturan.copy(sembunyikanSaldo = aktif))
                                            },
                                            onUbahHaptic = { aktif ->
                                                ubahPengaturan(pengaturan.copy(hapticAktif = aktif))
                                            },
                                            onTogglePengingat = { aktif ->
                                                if (!aktif) {
                                                    ubahPengaturan(pengaturan.copy(pengingatAktif = false))
                                                    beriTahu("Pengingat dimatikan.")
                                                } else if (
                                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                    ContextCompat.checkSelfPermission(
                                                        this@MainActivity,
                                                        Manifest.permission.POST_NOTIFICATIONS
                                                    ) != PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    izinNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                } else {
                                                    ubahPengaturan(pengaturan.copy(pengingatAktif = true))
                                                    beriTahu("Pengingat aktif pukul ${formatJam(pengaturan.pengingatJam, pengaturan.pengingatMenit)}.")
                                                }
                                            },
                                            onToggleHariPengingat = { hari ->
                                                val sekarang = pengaturan.pengingatHari
                                                val baru = if (hari in sekarang) {
                                                    if (sekarang.size > 1) sekarang - hari else sekarang
                                                } else {
                                                    sekarang + hari
                                                }
                                                ubahPengaturan(pengaturan.copy(pengingatHari = baru))
                                            },
                                            onTogglePengingatSmart = { aktif ->
                                                ubahPengaturan(pengaturan.copy(pengingatHanyaJikaBelumNabung = aktif))
                                            },
                                            onPilihJamPengingat = {
                                                TimePickerDialog(
                                                    this@MainActivity,
                                                    { _, jam, menit ->
                                                        ubahPengaturan(
                                                            pengaturan.copy(
                                                                pengingatJam = jam,
                                                                pengingatMenit = menit
                                                            )
                                                        )
                                                        beriTahu("Jam pengingat diatur ke ${formatJam(jam, menit)}.")
                                                    },
                                                    pengaturan.pengingatJam,
                                                    pengaturan.pengingatMenit,
                                                    true
                                                ).show()
                                            },
                                            onPilihNominalPengingat = { tampilDialogNominalPengingat = true },
                                            onBukaBudget = { tampilDialogBudget = true },
                                            onBukaKategoriKustom = { tampilDialogKategori = true },
                                            onBukaBerulang = { tampilDialogBerulang = true },
                                            onBukaDompet = { tampilDialogDompet = true },
                                            onBukaTemplate = { tampilDialogTemplate = true },
                                            onBukaAlokasi = { tampilDialogAlokasi = true },
                                            onBukaTantangan = { tampilDialogTantangan = true },
                                            onBukaSimulasi = { tampilDialogSimulasi = true },
                                            onBukaTransfer = { tampilDialogTransfer = true },
                                            onBukaPencapaian = { tampilDialogPencapaian = true },
                                            onTogglePin = { aktif -> modeDialogPin = if (aktif) "buat" else "matikan" },
                                            onUbahPin = { modeDialogPin = "ubah" },
                                            onToggleBiometrik = { aktif ->
                                                ubahPengaturan(pengaturan.copy(biometrikAktif = aktif))
                                            },
                                            onBukaBackup = { tampilDialogBackup = true },
                                            onMintaResetData = { tampilKonfirmasiReset = true }
                                        )
                                    }

                                    when (layar) {
                                        "Beranda" -> {
                                            item(key = "saldo") {
                                                val progres = if (totalTarget > 0) (saldo.toFloat() / totalTarget).coerceIn(0f, 1f) else 0f
                                                val progresHalus by animateFloatAsState(
                                                    progres, spring(stiffness = Spring.StiffnessLow), label = "progres"
                                                )
                                                val badgeTerbuka = daftarPencapaian.count { it.terbuka }
                                                Column(Modifier.efekScroll(daftar, "saldo").fillMaxWidth().kaca(kacaBrush).padding(22.dp)) {
                                                    Row(
                                                        Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("Total Tabungan", color = Pudar)
                                                        IconButton(
                                                            onClick = {
                                                                getarHalus()
                                                                ubahPengaturan(pengaturan.copy(sembunyikanSaldo = !pengaturan.sembunyikanSaldo))
                                                            },
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = if (pengaturan.sembunyikanSaldo) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                                contentDescription = "Sembunyikan/tampilkan saldo",
                                                                tint = Pudar,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                    }
                                                    AnimatedContent(
                                                        targetState = tampilNominal(saldo, pengaturan.sembunyikanSaldo),
                                                        modifier = Modifier.fillMaxWidth(),
                                                        transitionSpec = {
                                                            (fadeIn() + slideInVertically { it / 3 }) togetherWith
                                                                (fadeOut() + slideOutVertically { -it / 3 })
                                                        },
                                                        label = "saldo"
                                                    ) { teks ->
                                                        val ukuranNominal = when {
                                                            teks.length >= 20 -> 20.sp
                                                            teks.length >= 16 -> 24.sp
                                                            teks.length >= 13 -> 28.sp
                                                            else -> 34.sp
                                                        }
                                                        Text(
                                                            teks,
                                                            modifier = Modifier.fillMaxWidth(),
                                                            color = Color.White,
                                                            fontSize = ukuranNominal,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }

                                                    Spacer(Modifier.height(8.dp))
                                                    Row(
                                                        Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        if (streak > 0) {
                                                            Text(
                                                                "🔥 $streak hari beruntun",
                                                                color = aksen,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                modifier = Modifier
                                                                    .clip(CircleShape)
                                                                    .background(Color(0x26FFFFFF))
                                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                        Text(
                                                            "🏅 $badgeTerbuka/${daftarPencapaian.size} badge",
                                                            color = Color.White,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(Color(0x26FFFFFF))
                                                                .clickable { tampilDialogPencapaian = true }
                                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                                        )
                                                    }

                                                    Spacer(Modifier.height(14.dp))
                                                    Bilah(progresHalus.coerceIn(0f, 1f), aksen)
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        if (totalTarget > 0) {
                                                            val label = if (targets.size > 1) "${targets.size} target" else targets.first().nama
                                                            "${(progres * 100).toInt()}% dari ${tampilNominal(totalTarget, pengaturan.sembunyikanSaldo)} ($label)"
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
                                                    Tombol("＋", "Nabung", aksen, kacaBrush) {
                                                        getarHalus()
                                                        bukaTambahTransaksi("Tambah")
                                                    }
                                                    Tombol("−", "Ambil", aksen, kacaBrush) {
                                                        getarHalus()
                                                        bukaTambahTransaksi("Ambil")
                                                    }
                                                    Tombol("◎", "Target", aksen, kacaBrush) {
                                                        getarHalus()
                                                        bukaTambahTarget()
                                                    }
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
                                                            color = aksen,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.clickable { halaman = "Target" }
                                                        )
                                                    }
                                                }
                                                items(targets.take(2), key = { "bt_${it.id}" }, contentType = { "target" }) { t ->
                                                    val terkumpul = terkumpulPerTarget[t.id] ?: 0L
                                                    KartuTarget(
                                                        target = t,
                                                        terkumpul = terkumpul,
                                                        sembunyikanSaldo = pengaturan.sembunyikanSaldo,
                                                        aksen = aksen,
                                                        kacaBrush = kacaBrush,
                                                        modifier = Modifier,
                                                        onEdit = { bukaEditTarget(t) },
                                                        onNabung = { bukaTambahTransaksi("Tambah", t.id) }
                                                    )
                                                }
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
                                                            color = aksen,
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
                                                items(riwayat.take(3), key = { "br_${it.id}" }, contentType = { "transaksi" }) { item ->
                                                    KartuTransaksi(
                                                        item = item,
                                                        target = item.targetId?.let { mapTarget[it] },
                                                        pengaturan = pengaturan,
                                                        aksen = aksen,
                                                        kacaBrush = kacaBrush,
                                                        modifier = Modifier,
                                                        onClick = { bukaEditTransaksi(item) }
                                                    )
                                                }
                                            }

                                            item(key = "keuangan") {
                                                Column(
                                                    Modifier.fillMaxWidth().kaca(kacaBrush)
                                                        .clickable { getarHalus(); tampilKeuangan = true }
                                                        .padding(20.dp)
                                                ) {
                                                    Text("💰 Catatan Keuangan", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                                    val bulan = remember(keuangan) { ringkasBulan(keuangan, 0) }
                                                    Text("Pemasukan, pengeluaran, dan scan struk", color = Pudar, fontSize = 13.sp)
                                                    Spacer(Modifier.height(8.dp))
                                                    Text("Masuk ${tampilNominal(bulan.masuk, pengaturan.sembunyikanSaldo)}", color = HijauMuda, fontSize = 13.sp)
                                                    Text("Keluar ${tampilNominal(bulan.keluar, pengaturan.sembunyikanSaldo)}", color = MerahMuda, fontSize = 13.sp)
                                                }
                                            }

                                            item(key = "insight") {
                                                Insight(
                                                    riwayat = riwayat,
                                                    saldo = saldo,
                                                    target = totalTarget,
                                                    pengaturan = pengaturan,
                                                    format = { tampilNominal(it, pengaturan.sembunyikanSaldo) },
                                                    accent = aksen,
                                                    modifier = Modifier.efekScroll(daftar, "insight").fillMaxWidth().kaca(kacaBrush).padding(22.dp)
                                                )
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
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Button(
                                                            onClick = { bukaTambahTarget() },
                                                            colors = ButtonDefaults.buttonColors(containerColor = aksen, contentColor = tema.latar[0]),
                                                            shape = CircleShape,
                                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                                        ) {
                                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("Baru", fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }

                                            item(key = "target_ringkasan") {
                                                val progres = if (totalTarget > 0) (saldo.toFloat() / totalTarget).coerceIn(0f, 1f) else 0f
                                                Column(Modifier.fillMaxWidth().kaca(kacaBrush).padding(20.dp)) {
                                                    Text("Total Semua Target", color = Pudar, fontSize = 13.sp)
                                                    Text(tampilNominal(totalTarget, pengaturan.sembunyikanSaldo), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                                    Spacer(Modifier.height(10.dp))
                                                    Bilah(progres, aksen)
                                                    Spacer(Modifier.height(8.dp))
                                                    Text(
                                                        "Saldo total: ${tampilNominal(saldo, pengaturan.sembunyikanSaldo)} (${(progres * 100).toInt()}%)",
                                                        color = Pudar,
                                                        fontSize = 13.sp
                                                    )
                                                }
                                            }

                                            fiturTab()

                                            if (targets.isEmpty()) {
                                                item(key = "target_kosong") {
                                                    Column(
                                                        Modifier.fillMaxWidth().kaca(kacaBrush).padding(22.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Text("Belum ada target tabungan.", color = Color.White, fontWeight = FontWeight.SemiBold)
                                                        Spacer(Modifier.height(6.dp))
                                                        Text(
                                                            "Tambahkan target seperti 📱 HP Baru, ✈️ Liburan, atau 🛡️ Dana Darurat.",
                                                            color = Pudar,
                                                            fontSize = 13.sp
                                                        )
                                                    }
                                                }
                                            } else {
                                                items(targets, key = { "tg_${it.id}" }, contentType = { "target" }) { t ->
                                                    val terkumpul = terkumpulPerTarget[t.id] ?: 0L
                                                    KartuTarget(
                                                        target = t,
                                                        terkumpul = terkumpul,
                                                        sembunyikanSaldo = pengaturan.sembunyikanSaldo,
                                                        aksen = aksen,
                                                        kacaBrush = kacaBrush,
                                                        modifier = Modifier,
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
                                                        onClick = { bukaKelola = !bukaKelola },
                                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                            containerColor = Color(0x33FFFFFF),
                                                            contentColor = aksen
                                                        )
                                                    ) {
                                                        Icon(Icons.Rounded.Tune, contentDescription = "Kelola transaksi")
                                                    }
                                                }
                                            }

                                            if (bukaKelola) fiturTab()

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
                                                    shape = CircleShape,
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        unfocusedContainerColor = Color(0x14FFFFFF),
                                                        focusedContainerColor = Color(0x1FFFFFFF),
                                                        focusedBorderColor = aksen,
                                                        unfocusedBorderColor = Color.Transparent,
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
                                                        listOf("Semua", "Nabung", "Ambil", "Transfer").forEach { opsi ->
                                                            ChipPil(
                                                                aksen = aksen,
                                                                selected = filterJenis == opsi,
                                                                onClick = { filterJenis = opsi },
                                                                label = opsi
                                                            )
                                                        }
                                                            ChipPil(aksen = aksen, selected = filterLengkap, onClick = { filterLengkap = !filterLengkap }, label = "Filter")
                                                    }
                                                    if (filterLengkap) {
                                                    Row(
                                                        Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        listOf("Semua", "Hari Ini", "Minggu Ini", "Bulan Ini").forEach { waktu ->
                                                            ChipPil(
                                                                aksen = aksen,
                                                                selected = filterWaktu == waktu,
                                                                onClick = { filterWaktu = waktu },
                                                                label = waktu
                                                            )
                                                        }
                                                    }
                                                    Row(
                                                        Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        daftarKategoriFilter.forEach { kat ->
                                                            val label = if (kat == "Semua") kat else "${emojiUntukKategori(kat, pengaturan)} $kat"
                                                            ChipPil(
                                                                aksen = aksen,
                                                                selected = filterKategori == kat,
                                                                onClick = { filterKategori = kat },
                                                                label = label
                                                            )
                                                        }
                                                    }
                                                    if (targets.isNotEmpty()) {
                                                        Row(
                                                            Modifier.horizontalScroll(rememberScrollState()),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            ChipPil(
                                                                aksen = aksen,
                                                                selected = filterTarget == null,
                                                                onClick = { filterTarget = null },
                                                                label = "Semua Target"
                                                            )
                                                            targets.forEach { t ->
                                                                ChipPil(
                                                                    aksen = aksen,
                                                                    selected = filterTarget == t.id,
                                                                    onClick = { filterTarget = t.id },
                                                                    label = "${t.emoji} ${t.nama}"
                                                                )
                                                            }
                                                        }
                                                    }
                                                    }
                                                    val totalFilter = hitungSaldo(riwayatTerfilter)
                                                    Text(
                                                        "${riwayatTerfilter.size} transaksi • Bersih: ${tampilNominal(totalFilter, pengaturan.sembunyikanSaldo)}",
                                                        color = Pudar,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }

                                            if (riwayatTerfilter.isEmpty()) {
                                                item(key = "riwayat_kosong") {
                                                    Column(
                                                        Modifier.fillMaxWidth().kaca(kacaBrush).padding(28.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Text("🧾", fontSize = 34.sp)
                                                        Text(
                                                            if (riwayat.isEmpty()) "Belum ada transaksi" else "Tidak ada transaksi yang cocok",
                                                            color = Color.White,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        if (riwayat.isEmpty()) {
                                                            Button(
                                                                onClick = { bukaTambahTransaksi("Tambah") },
                                                                colors = ButtonDefaults.buttonColors(containerColor = aksen, contentColor = tema.latar[0])
                                                            ) { Text("Mulai nabung", fontWeight = FontWeight.Bold) }
                                                        }
                                                    }
                                                }
                                            } else {
                                                items(riwayatTerfilter, key = { "rw_${it.id}" }, contentType = { "transaksi" }) { item ->
                                                    KartuTransaksiSwipe(
                                                        item = item,
                                                        target = item.targetId?.let { mapTarget[it] },
                                                        pengaturan = pengaturan,
                                                        aksen = aksen,
                                                        kacaBrush = kacaBrush,
                                                        modifier = Modifier,
                                                        onClick = { bukaEditTransaksi(item) },
                                                        onEdit = { bukaEditTransaksi(item) },
                                                        onHapus = { hapusTransaksiDenganUndo(item) }
                                                    )
                                                }
                                            }
                                        }

                                    }

                                        if (layar == "Profil") fiturTab()
                                    }
                                JudulKaca(
                                    tampil = judulKecil,
                                    saldo = tampilNominal(saldo, pengaturan.sembunyikanSaldo),
                                    warnaLatar = tema.latar[1].copy(alpha = 0.88f),
                                    aksen = aksen,
                                    kacaBrush = kacaBrush
                                )
                            }

                            MenuKacaBawah(
                                halaman = halaman,
                                dasarBrush = menuDasarBrush,
                                pillFillBrush = pillFillBrush,
                                pillBorderBrush = pillBorderBrush,
                                onPilih = { dipilih ->
                                    if (dipilih != halaman) {
                                        getarHalus()
                                        halaman = dipilih
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                            )
                        }

                        SnackbarHost(
                            hostState = snackbar,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .safeDrawingPadding()
                                .padding(bottom = 76.dp, start = 20.dp, end = 20.dp)
                        )

                        KonfetiOverlay(
                            tampil = tampilKonfeti,
                            onSelesai = { tampilKonfeti = false }
                        )
                    }

                    if (tampilDialogTransaksi) {
                        DialogTransaksi(
                            jenisAwal = jenisDialog,
                            transaksiEdit = transaksiEdit,
                            targetDefaultId = targetDefaultId,
                            targets = targets,
                            saldoSaatIni = saldo,
                            pengaturan = pengaturan,
                            tema = tema,
                            onSimpan = { jenis, nominal, kategori, catatan, targetId, lampiranPath, dompetId ->
                                val edit = transaksiEdit
                                val riwayatBaru = if (edit == null) {
                                    listOf(
                                        Transaksi(
                                            judul = jenis,
                                            jumlah = nominal,
                                            kategori = kategori,
                                            catatan = catatan,
                                            targetId = targetId,
                                            lampiranPath = lampiranPath,
                                            dompetId = dompetId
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
                                                targetId = targetId,
                                                lampiranPath = lampiranPath,
                                                dompetId = dompetId
                                            )
                                        } else it
                                    }
                                }

                                if (hitungSaldo(riwayatBaru) < 0L) {
                                    return@DialogTransaksi "Saldo tidak mencukupi untuk perubahan ini."
                                }
                                getarHalus(kuat = true)
                                simpanSemua(riwayatBaru, targets)
                                tampilDialogTransaksi = false
                                beriTahu(if (edit == null) "Transaksi disimpan." else "Transaksi diperbarui.")
                                null
                            },
                            onSimpanSplit = { _, kategori, catatan, alokasi, lampiranPath, dompetId ->
                                val waktu = System.currentTimeMillis()
                                val baru = alokasi.map { (tid, bagian) ->
                                    Transaksi(
                                        judul = "Tambah",
                                        jumlah = bagian,
                                        waktu = waktu,
                                        kategori = kategori,
                                        catatan = if (catatan.isNotBlank()) "$catatan (Split)" else "Split Target",
                                        targetId = tid,
                                        lampiranPath = lampiranPath,
                                        dompetId = dompetId
                                    )
                                }
                                getarHalus(kuat = true)
                                simpanSemua(baru + riwayat, targets)
                                tampilDialogTransaksi = false
                                beriTahu("Tabungan dibagi ke ${alokasi.size} target.")
                                null
                            },
                            onHapus = transaksiEdit?.let { edit ->
                                {
                                    tampilDialogTransaksi = false
                                    hapusTransaksiDenganUndo(edit)
                                }
                            },
                            onTutup = { tampilDialogTransaksi = false }
                        )
                    }

                    if (tampilDialogTarget) {
                        DialogTarget(
                            targetEdit = targetEdit,
                            tema = tema,
                            onSimpan = { nama, nominal, emoji, deadline ->
                                val edit = targetEdit
                                val targetsBaru = if (edit == null) {
                                    targets + TargetTabungan(
                                        nama = nama,
                                        nominal = nominal,
                                        emoji = emoji,
                                        deadline = deadline
                                    )
                                } else {
                                    targets.map {
                                        if (it.id == edit.id) {
                                            it.copy(
                                                nama = nama,
                                                nominal = nominal,
                                                emoji = emoji,
                                                deadline = deadline
                                            )
                                        } else it
                                    }
                                }
                                getarHalus()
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

                    if (tampilDialogTransfer) {
                        DialogTransferTarget(
                            targets = targets,
                            terkumpulMap = terkumpulPerTarget,
                            tema = tema,
                            onTransfer = { asalId, tujuanId, nominal, catatan ->
                                val saldoAsal = terkumpulPerTarget[asalId] ?: 0L
                                if (nominal > saldoAsal) {
                                    "Saldo target asal hanya ${rupiah(saldoAsal)}."
                                } else {
                                    val waktu = System.currentTimeMillis()
                                    val namaAsal = mapTarget[asalId]?.nama.orEmpty()
                                    val namaTujuan = mapTarget[tujuanId]?.nama.orEmpty()
                                    val ket = catatan.ifBlank { "Transfer $namaAsal → $namaTujuan" }
                                    val keluar = Transaksi(
                                        judul = "Ambil",
                                        jumlah = nominal,
                                        waktu = waktu,
                                        catatan = ket,
                                        kategori = "Transfer",
                                        targetId = asalId,
                                        isTransfer = true
                                    )
                                    val masuk = Transaksi(
                                        judul = "Tambah",
                                        jumlah = nominal,
                                        waktu = waktu,
                                        catatan = ket,
                                        kategori = "Transfer",
                                        targetId = tujuanId,
                                        isTransfer = true
                                    )
                                    getarHalus(kuat = true)
                                    simpanSemua(listOf(masuk, keluar) + riwayat, targets)
                                    tampilDialogTransfer = false
                                    beriTahu("Berhasil transfer ${rupiah(nominal)} ke $namaTujuan.")
                                    null
                                }
                            },
                            onTutup = { tampilDialogTransfer = false }
                        )
                    }

                    if (tampilDialogBackup) {
                        val stempel = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        DialogBackup(
                            jumlahTransaksi = riwayat.size,
                            jumlahTarget = targets.size,
                            autoBackupAktif = pengaturan.autoBackupAktif,
                            autoBackupTerakhir = prefs.getLong(KEY_CADANGAN_TERAKHIR, 0L),
                            onEksporCsv = {
                                tampilDialogBackup = false
                                eksporCsvLauncher.launch("TabungKu_$stempel.csv")
                            },
                            onImporCsv = {
                                imporCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                            },
                            onEksporJson = {
                                tampilDialogBackup = false
                                eksporJsonLauncher.launch("TabungKu_Backup_$stempel.zip")
                            },
                            onEksporPdf = { tahun, bulan ->
                                pdfTahunFilter = tahun
                                pdfBulanFilter = bulan
                                tampilDialogBackup = false
                                eksporPdfLauncher.launch("TabungKu_Laporan_$stempel.pdf")
                            },
                            onEksporKartuPng = {
                                tampilDialogBackup = false
                                eksporPngLauncher.launch("TabungKu_Ringkasan_$stempel.png")
                            },
                            onImporJson = {
                                imporJsonLauncher.launch(arrayOf("application/zip", "application/json", "*/*"))
                            },
                            onAturAutoBackup = {
                                tampilDialogBackup = false
                                autoBackupLauncher.launch("TabungKu_AutoBackup.zip")
                            },
                            onTutup = { tampilDialogBackup = false }
                        )
                    }

                    pendingBackup?.let { backup ->
                        AlertDialog(
                            onDismissRequest = { pendingBackup = null },
                            title = { Text("Pulihkan Backup JSON") },
                            text = {
                                Text(
                                    "Ditemukan ${backup.riwayat.size} transaksi & ${backup.targets.size} target" +
                                        (if (backup.pengaturan != null) " beserta setelan lengkap." else ".") +
                                        "\n\nPilih mode pemulihan:"
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val (gabungR, gabungT) = gabungData(riwayat, targets, backup.riwayat, backup.targets)
                                    simpanSemua(gabungR, gabungT)
                                    keuangan = (keuangan + backup.keuangan).distinctBy { it.id }.sortedByDescending { it.waktu }
                                    simpanKeuangan(prefs, keuangan)
                                    pendingBackup = null
                                    beriTahu("Data digabung: ${gabungR.size} transaksi, ${gabungT.size} target.")
                                }) { Text("Gabung (Merge)", fontWeight = FontWeight.Bold) }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    simpanSemua(backup.riwayat, backup.targets)
                                    keuangan = backup.keuangan
                                    simpanKeuangan(prefs, keuangan)
                                    backup.pengaturan?.let { ubahPengaturan(it) }
                                    pendingBackup = null
                                    beriTahu("Backup dipulihkan (timpa): ${backup.riwayat.size} transaksi, ${backup.targets.size} target.")
                                }) { Text("Timpa Semua", color = Color(0xFFFCA5A5)) }
                            }
                        )
                    }

                    if (tampilDialogDompet) {
                        DialogDompet(
                            riwayat = riwayat,
                            pengaturan = pengaturan,
                            tema = tema,
                            onSimpanDompetKustom = { listBaru ->
                                ubahPengaturan(pengaturan.copy(dompetKustom = listBaru))
                                beriTahu("Daftar dompet diperbarui.")
                            },
                            onTutup = { tampilDialogDompet = false }
                        )
                    }

                    if (tampilDialogTemplate) {
                        DialogTemplate(
                            targets = targets,
                            pengaturan = pengaturan,
                            tema = tema,
                            onSimpan = { listBaru ->
                                ubahPengaturan(pengaturan.copy(templateTransaksi = listBaru))
                                beriTahu("Template transaksi disimpan.")
                            },
                            onTutup = { tampilDialogTemplate = false }
                        )
                    }

                    if (tampilDialogAlokasi) {
                        DialogAlokasiOtomatis(
                            targets = targets,
                            pengaturan = pengaturan,
                            tema = tema,
                            onSimpan = { listBaru ->
                                ubahPengaturan(pengaturan.copy(aturanAlokasi = listBaru))
                                beriTahu("Aturan alokasi otomatis disimpan.")
                            },
                            onTutup = { tampilDialogAlokasi = false }
                        )
                    }

                    if (tampilDialogTantangan) {
                        DialogTantangan(
                            targets = targets,
                            pengaturan = pengaturan,
                            tema = tema,
                            onToggleItem = { tid, idx, selesaiBaru ->
                                val listBaru = pengaturan.tantanganList.map { c ->
                                    if (c.id != tid) c
                                    else {
                                        val setBaru = if (selesaiBaru) c.itemSelesai + idx else c.itemSelesai - idx
                                        if (selesaiBaru) {
                                            val nom = c.nominalUntukItem(idx)
                                            val tx = Transaksi(
                                                judul = "Tambah",
                                                jumlah = nom,
                                                kategori = "Umum",
                                                catatan = "${c.nama} (#$idx)",
                                                targetId = c.targetId
                                            )
                                            simpanSemua(listOf(tx) + riwayat, targets)
                                            beriTahu("Kotak #$idx selesai (+${rupiah(nom)})!")
                                        }
                                        c.copy(itemSelesai = setBaru)
                                    }
                                }
                                ubahPengaturan(pengaturan.copy(tantanganList = listBaru))
                            },
                            onSimpanDaftar = { listBaru ->
                                ubahPengaturan(pengaturan.copy(tantanganList = listBaru))
                            },
                            onTutup = { tampilDialogTantangan = false }
                        )
                    }

                    if (tampilDialogSimulasi) {
                        DialogSimulasiTarget(
                            targets = targets,
                            terkumpulMap = terkumpulPerTarget,
                            tema = tema,
                            onTutup = { tampilDialogSimulasi = false }
                        )
                    }

                    if (tampilDialogNominalPengingat) {
                        DialogNominalPengingat(
                            nominalAwal = pengaturan.pengingatNominal,
                            onSimpan = { nominalBaru ->
                                ubahPengaturan(pengaturan.copy(pengingatNominal = nominalBaru))
                                tampilDialogNominalPengingat = false
                                beriTahu("Target pengingat harian diubah ke ${rupiah(nominalBaru)}.")
                            },
                            onTutup = { tampilDialogNominalPengingat = false }
                        )
                    }

                    if (tampilDialogBudget) {
                        DialogBudget(
                            budgetAwal = pengaturan.budgetBulanan,
                            onSimpan = { budgetBaru ->
                                ubahPengaturan(pengaturan.copy(budgetBulanan = budgetBaru))
                                tampilDialogBudget = false
                                beriTahu(if (budgetBaru > 0L) "Anggaran bulanan diatur ke ${rupiah(budgetBaru)}." else "Anggaran bulanan dimatikan.")
                            },
                            onTutup = { tampilDialogBudget = false }
                        )
                    }

                    if (tampilDialogKategori) {
                        DialogKategoriKustom(
                            pengaturan = pengaturan,
                            onSimpan = { masuk, keluar ->
                                ubahPengaturan(
                                    pengaturan.copy(
                                        kategoriKustomMasuk = masuk,
                                        kategoriKustomKeluar = keluar
                                    )
                                )
                                tampilDialogKategori = false
                                beriTahu("Kategori kustom disimpan.")
                            },
                            onTutup = { tampilDialogKategori = false }
                        )
                    }

                    if (tampilDialogBerulang) {
                        DialogTransaksiBerulang(
                            pengaturan = pengaturan,
                            targets = targets,
                            onSimpan = { jadwal ->
                                ubahPengaturan(pengaturan.copy(transaksiBerulang = jadwal))
                                tampilDialogBerulang = false
                                beriTahu("Jadwal transaksi berulang disimpan.")
                            },
                            onTutup = { tampilDialogBerulang = false }
                        )
                    }

                    if (tampilDialogPencapaian) {
                        DialogPencapaian(
                            daftar = daftarPencapaian,
                            tema = tema,
                            onTutup = { tampilDialogPencapaian = false }
                        )
                    }

                    if (tampilDialogNama) {
                        var namaInput by remember { mutableStateOf(pengaturan.namaPanggilan) }
                        AlertDialog(
                            onDismissRequest = { tampilDialogNama = false },
                            title = { Text("Nama Panggilan") },
                            text = {
                                OutlinedTextField(
                                    value = namaInput,
                                    onValueChange = { namaInput = it.take(24) },
                                    label = { Text("Misal: Aidil") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    ubahPengaturan(pengaturan.copy(namaPanggilan = namaInput.trim()))
                                    tampilDialogNama = false
                                }) { Text("Simpan", fontWeight = FontWeight.Bold) }
                            },
                            dismissButton = {
                                TextButton(onClick = { tampilDialogNama = false }) { Text("Batal") }
                            }
                        )
                    }

                    modeDialogPin?.let { mode ->
                        DialogPin(
                            judul = when (mode) {
                                "matikan" -> "Matikan Kunci PIN"
                                "ubah" -> "PIN Baru"
                                else -> "Atur PIN 4 Digit"
                            },
                            deskripsi = when (mode) {
                                "matikan" -> "Masukkan PIN saat ini untuk menonaktifkan kunci aplikasi."
                                else -> "Pilih 4 angka untuk melindungi aplikasi TabungKu."
                            },
                            onSelesai = { input ->
                                if (mode == "matikan") {
                                    if (!periksaPin(prefs, input, pengaturan.pinHash).valid) {
                                        pesanPinSalah(prefs, "PIN salah. Coba lagi.")
                                    } else {
                                        ubahPengaturan(
                                            pengaturan.copy(
                                                kunciPinAktif = false,
                                                pinHash = "",
                                                biometrikAktif = false
                                            )
                                        )
                                        modeDialogPin = null
                                        beriTahu("Kunci PIN dimatikan.")
                                        null
                                    }
                                } else {
                                    ubahPengaturan(
                                        pengaturan.copy(
                                            kunciPinAktif = true,
                                            pinHash = withContext(Dispatchers.Default) { hashPin(input) }
                                        )
                                    )
                                    modeDialogPin = null
                                    beriTahu("PIN berhasil disimpan.")
                                    null
                                }
                            },
                            onTutup = { modeDialogPin = null }
                        )
                    }

                    if (tampilKonfirmasiReset) {
                        AlertDialog(
                            onDismissRequest = { tampilKonfirmasiReset = false },
                            title = { Text("Reset Semua Data?") },
                            text = { Text("Semua riwayat transaksi dan target tabungan akan dihapus permanen. Sebaiknya cadangkan data JSON terlebih dahulu.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    tampilKonfirmasiReset = false
                                    hapusSemuaDataDb(this@MainActivity, prefs)
                                    keuangan = emptyList()
                                    hapusSemuaFotoStruk(this@MainActivity)
                                    simpanKeuangan(prefs, keuangan)
                                    riwayat = emptyList()
                                    targets = emptyList()
                                    filterTarget = null
                                    perbaruiSemuaWidget(this@MainActivity)
                                    beriTahu("Semua data berhasil direset.")
                                }) {
                                    Text("Hapus Semua", color = MerahMuda, fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { tampilKonfirmasiReset = false }) { Text("Batal") }
                            }
                        )
                    }

                    if (tampilKeuangan && !terkunci) {
                        LayarKeuangan(
                            daftar = keuangan,
                            onUbah = { keuangan = it; simpanKeuangan(prefs, it) },
                            budget = pengaturan.budgetBulanan,
                            onUbahBudget = { ubahPengaturan(pengaturan.copy(budgetBulanan = it)) },
                            saldoTabungan = saldo,
                            onNabung = { tampilKeuangan = false; bukaTambahTransaksi("Tambah") },
                            sembunyikan = pengaturan.sembunyikanSaldo,
                            latar = tema.latarBrush,
                            aksen = aksen,
                            onTutup = { tampilKeuangan = false }
                        )
                    }

                    if (terkunci) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(tema.latarBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            DialogPin(
                                judul = "TabungKu Terkunci",
                                deskripsi = "Masukkan 4 digit PIN untuk melanjutkan.",
                                onSelesai = { input ->
                                    val verifikasi = periksaPin(prefs, input, pengaturan.pinHash)
                                    if (verifikasi.valid) {
                                        if (verifikasi.perluUpgrade) {
                                            ubahPengaturan(pengaturan.copy(pinHash = withContext(Dispatchers.Default) { hashPin(input) }))
                                        }
                                        getarHalus()
                                        terkunci = false
                                        null
                                    } else {
                                        pesanPinSalah(prefs, "PIN tidak cocok. Coba lagi.")
                                    }
                                },
                                tombolBiometrik = if (pengaturan.biometrikAktif && perangkatPunyaKunciLayar) {
                                    {
                                        TextButton(onClick = { bukaKunciPerangkat() }) {
                                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Gunakan Kunci Layar / Sidik Jari")
                                        }
                                    }
                                } else null
                            )
                        }
                    }

                    if (!dataSiap) {
                        Box(
                            Modifier.fillMaxSize().background(tema.latarBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (gagalMuatData == null) {
                                    CircularProgressIndicator(color = aksen)
                                    Spacer(Modifier.height(14.dp))
                                    Text("Memuat TabungKu...", color = Color.White)
                                } else {
                                    Text("Data gagal dimuat", color = Color.White, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "Tutup dan buka kembali aplikasi. Data tidak diubah.",
                                        color = Pudar,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KartuTransaksiSwipe(
    item: Transaksi,
    target: TargetTabungan?,
    pengaturan: PengaturanApp,
    aksen: Color,
    kacaBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onHapus: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { nilai ->
            when (nilai) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onHapus()
                    false
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onEdit()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        backgroundContent = {
            val arah = dismissState.dismissDirection
            val warnaLatar = when (arah) {
                SwipeToDismissBoxValue.EndToStart -> Color(0x55EF4444)
                SwipeToDismissBoxValue.StartToEnd -> aksen.copy(alpha = 0.28f)
                else -> Color.Transparent
            }
            val align = if (arah == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(KacaBentukDefault)
                    .background(warnaLatar)
                    .padding(horizontal = 22.dp),
                contentAlignment = align
            ) {
                when (arah) {
                    SwipeToDismissBoxValue.EndToStart -> Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = MerahMuda)
                    SwipeToDismissBoxValue.StartToEnd -> Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = Color.White)
                    else -> Unit
                }
            }
        }
    ) {
        KartuTransaksi(
            item = item,
            target = target,
            pengaturan = pengaturan,
            aksen = aksen,
            kacaBrush = kacaBrush,
            onClick = onClick
        )
    }
}

@Composable
private fun KartuTransaksi(
    item: Transaksi,
    target: TargetTabungan?,
    pengaturan: PengaturanApp,
    aksen: Color,
    kacaBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val masuk = item.judul == "Tambah"
    val kategoriLabel = item.kategori.ifBlank { "Umum" }
    Row(
        modifier
            .fillMaxWidth()
            .kaca(kacaBrush)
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
                    when {
                        item.isTransfer -> "Transfer"
                        masuk -> "Nabung"
                        else -> "Ambil"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                TagKecil("${emojiUntukKategori(kategoriLabel, pengaturan)} $kategoriLabel", Color(0x33FFFFFF), Color.White)
                if (target != null) {
                    TagKecil("${target.emoji} ${target.nama}", aksen.copy(alpha = 0.22f), aksen)
                }
                if (!item.lampiranPath.isNullOrBlank()) {
                    Text("📎", fontSize = 11.sp)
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
            (if (masuk) "+ " else "− ") + tampilNominal(item.jumlah, pengaturan.sembunyikanSaldo),
            color = when {
                item.isTransfer -> aksen
                masuk -> HijauMuda
                else -> MerahMuda
            },
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun KartuTarget(
    target: TargetTabungan,
    terkumpul: Long,
    sembunyikanSaldo: Boolean,
    aksen: Color,
    kacaBrush: Brush,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onNabung: () -> Unit
) {
    val progres = (terkumpul.toFloat() / target.nominal.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val infoDeadline = remember(target, terkumpul, sembunyikanSaldo) {
        hitungKebutuhanDeadline(target, terkumpul, sembunyikanSaldo)
    }
    Column(
        modifier
            .fillMaxWidth()
            .kaca(kacaBrush)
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
                Text(
                    "${target.emoji} ${target.nama}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    "${tampilNominal(terkumpul, sembunyikanSaldo)} / ${tampilNominal(target.nominal, sembunyikanSaldo)}",
                    color = Pudar,
                    fontSize = 12.sp
                )
            }
            TextButton(onClick = onNabung) {
                Text("+ Nabung", color = aksen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Bilah(progres, aksen)
        Text(
            if (terkumpul >= target.nominal) "Target tercapai 🎉"
            else "${(progres * 100).toInt()}% • Kurang ${tampilNominal((target.nominal - terkumpul).coerceAtLeast(0L), sembunyikanSaldo)}",
            color = if (terkumpul >= target.nominal) HijauMuda else Pudar,
            fontSize = 12.sp
        )
        if (!infoDeadline.isNullOrBlank()) {
            Text(
                "⏳ $infoDeadline",
                color = aksen.copy(alpha = 0.92f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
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
internal fun Bilah(progres: Float, aksen: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0x33FFFFFF))) {
        Box(Modifier.fillMaxWidth(progres).fillMaxHeight().background(aksen))
    }
}

@Composable
private fun Tombol(ikon: String, nama: String, aksen: Color, kacaBrush: Brush, klik: () -> Unit) {
    val sentuh = remember { MutableInteractionSource() }
    val ditekan by sentuh.collectIsPressedAsState()
    val skala by animateFloatAsState(
        if (ditekan) 0.85f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skala"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(width = 96.dp, height = 60.dp).scale(skala).kaca(kacaBrush, RoundedCornerShape(20.dp))
                .clickable(interactionSource = sentuh, indication = null, onClick = klik),
            contentAlignment = Alignment.Center
        ) {
            Text(ikon, color = aksen, fontSize = 28.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(nama, color = Color.White, fontSize = 13.sp)
    }
}

@Composable
private fun JudulKaca(tampil: Boolean, saldo: String, warnaLatar: Color, aksen: Color, kacaBrush: Brush) {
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
                .background(warnaLatar)
                .kaca(kacaBrush, CircleShape)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text("TabungKu", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(saldo, color = aksen, fontWeight = FontWeight.Bold)
        }
    }
}

// Menu bawah melayang dengan indikator kaca geser bergaya iOS (tap & drag)
@Composable
private fun MenuKacaBawah(
    halaman: String,
    dasarBrush: Brush,
    pillFillBrush: Brush,
    pillBorderBrush: Brush,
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
            .background(dasarBrush)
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
                .height(56.dp)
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
                    .background(pillFillBrush)
                    .border(1.dp, pillBorderBrush, CircleShape)
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 1.dp, start = 12.dp, end = 12.dp)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(PillKacaKilauBrush)
                )
            }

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
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                when (nama) {
                                    "Beranda" -> Icons.Rounded.Home
                                    "Target" -> Icons.Rounded.Flag
                                    "Riwayat" -> Icons.Rounded.History
                                    else -> Icons.Rounded.Person
                                },
                                contentDescription = null,
                                tint = warnaTeks,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                nama,
                                color = warnaTeks,
                                fontWeight = if (kedekatan > 0.5f) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

// Chip filter berbentuk pil, terisi warna aksen saat dipilih
@Composable
private fun ChipPil(aksen: Color, selected: Boolean, onClick: () -> Unit, label: String) {
    Text(
        label,
        color = if (selected) Color(0xFF0B1220) else Color.White,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) aksen else Color(0x17FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}
