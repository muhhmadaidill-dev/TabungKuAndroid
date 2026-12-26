package id.tabungku.app

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

data class Transaksi(
    val id: String = UUID.randomUUID().toString(),
    val judul: String, // "Tambah" atau "Ambil"
    val jumlah: Long,
    val waktu: Long = System.currentTimeMillis(),
    val catatan: String = "",
    val kategori: String = "Umum",
    val targetId: String? = null,
    val isTransfer: Boolean = false,
    val lampiranPath: String? = null,
    val dompetId: String = "tunai"
)

data class TargetTabungan(
    val id: String = UUID.randomUUID().toString(),
    val nama: String,
    val nominal: Long,
    val dibuat: Long = System.currentTimeMillis(),
    val emoji: String = "🎯",
    val deadline: Long? = null
)

data class KategoriItem(
    val nama: String,
    val emoji: String
)

data class DompetItem(
    val id: String,
    val nama: String,
    val emoji: String = "💳",
    val bawaan: Boolean = false
)

data class TemplateTransaksi(
    val id: String = UUID.randomUUID().toString(),
    val nama: String,
    val judul: String, // "Tambah" atau "Ambil"
    val jumlah: Long,
    val kategori: String = "Umum",
    val targetId: String? = null,
    val dompetId: String = "tunai",
    val catatan: String = "",
    val emoji: String = "⚡"
)

data class AturanAlokasiItem(
    val targetId: String,
    val persen: Int
)

data class AturanAlokasi(
    val id: String = UUID.randomUUID().toString(),
    val nama: String,
    val kategoriPemicu: String = "Gaji", // "Semua" atau nama kategori
    val pembagian: List<AturanAlokasiItem> = emptyList(),
    val aktif: Boolean = true
)

data class TantanganNabung(
    val id: String = UUID.randomUUID().toString(),
    val nama: String,
    val jenis: String = "30_HARI", // "30_HARI", "52_MINGGU", "GRID_BEBAS"
    val nominalPerItem: Long = 20_000L,
    val totalItem: Int = 30,
    val itemSelesai: Set<Int> = emptySet(),
    val dibuat: Long = System.currentTimeMillis(),
    val targetId: String? = null
) {
    fun nominalUntukItem(indeks: Int): Long = when (jenis) {
        "52_MINGGU" -> nominalPerItem * (indeks.coerceAtLeast(1))
        else -> nominalPerItem
    }

    val totalTarget: Long get() = (1..totalItem).sumOf { nominalUntukItem(it) }
    val totalTerkumpul: Long get() = itemSelesai.filter { it in 1..totalItem }.sumOf { nominalUntukItem(it) }
}

data class HasilSimulasiTarget(
    val sisa: Long,
    val hariTersisa: Int,
    val perHari: Long,
    val perMinggu: Long,
    val perBulan: Long
)

data class TransaksiBerulang(
    val id: String = UUID.randomUUID().toString(),
    val judul: String, // "Tambah" atau "Ambil"
    val jumlah: Long,
    val kategori: String = "Umum",
    val targetId: String? = null,
    val catatan: String = "",
    val frekuensi: String = "Bulanan", // "Harian", "Mingguan", "Bulanan"
    val hariEksekusi: Int = 1, // 1..7 untuk Mingguan (Calendar.SUNDAY..SATURDAY), 1..28 untuk Bulanan
    val terakhirJalan: Long = 0L,
    val aktif: Boolean = true,
    val dompetId: String = "tunai"
)

data class Pencapaian(
    val id: String,
    val emoji: String,
    val judul: String,
    val deskripsi: String,
    val terbuka: Boolean
)

data class PengaturanApp(
    val tema: String = "Emerald",
    val sembunyikanSaldo: Boolean = false,
    val hapticAktif: Boolean = true,
    val pengingatAktif: Boolean = false,
    val pengingatJam: Int = 20,
    val pengingatMenit: Int = 0,
    val pengingatNominal: Long = 20_000L,
    val pengingatHari: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val pengingatHanyaJikaBelumNabung: Boolean = false,
    val kunciPinAktif: Boolean = false,
    val pinHash: String = "",
    val biometrikAktif: Boolean = false,
    val namaPanggilan: String = "",
    val budgetBulanan: Long = 0L,
    val intensitasKaca: Float = 0.22f,
    val skalaTeks: Float = 1.0f,
    val kategoriKustomMasuk: List<KategoriItem> = emptyList(),
    val kategoriKustomKeluar: List<KategoriItem> = emptyList(),
    val transaksiBerulang: List<TransaksiBerulang> = emptyList(),
    val dompetKustom: List<DompetItem> = emptyList(),
    val templateTransaksi: List<TemplateTransaksi> = emptyList(),
    val aturanAlokasi: List<AturanAlokasi> = emptyList(),
    val tantanganList: List<TantanganNabung> = emptyList(),
    val autoBackupAktif: Boolean = false,
    val autoBackupUri: String = "",
    val autoBackupTerakhir: Long = 0L
)

val KATEGORI_MASUK = listOf("Gaji", "Bonus", "Hadiah", "Usaha", "Umum")
val KATEGORI_KELUAR = listOf("Jajan", "Belanja", "Tagihan", "Darurat", "Umum")
val EMOJI_TARGET = listOf("🎯", "📱", "✈️", "🛡️", "💻", "🏍️", "🏠", "🎓", "💍", "🎮", "🛒", "💰")
val EMOJI_KATEGORI = listOf("💼", "🎁", "🎉", "📈", "🍜", "🛍️", "🧾", "🚨", "☕", "🚗", "💊", "📚", "🎵", "🏋️", "🐶", "💸")
val EMOJI_DOMPET = listOf("💵", "🏦", "💳", "💚", "💙", "💜", "🧡", "🪙", "💎", "🏛️")
val NOMINAL_CEPAT = listOf(10_000L, 20_000L, 50_000L, 100_000L, 500_000L)

val DOMPET_DEFAULT = listOf(
    DompetItem("tunai", "Tunai", "💵", bawaan = true),
    DompetItem("bca", "BCA", "🏦", bawaan = true),
    DompetItem("gopay", "GoPay", "💚", bawaan = true),
    DompetItem("dana", "DANA", "💙", bawaan = true),
    DompetItem("ovo", "OVO", "💜", bawaan = true)
)

fun daftarDompet(pengaturan: PengaturanApp? = null): List<DompetItem> =
    (DOMPET_DEFAULT + (pengaturan?.dompetKustom ?: emptyList())).distinctBy { it.id }

fun dompetUntuk(dompetId: String?, pengaturan: PengaturanApp? = null): DompetItem {
    val semua = daftarDompet(pengaturan)
    return semua.firstOrNull { it.id == dompetId } ?: semua.first()
}

fun kategoriUntuk(jenis: String, pengaturan: PengaturanApp? = null): List<String> {
    val bawaan = if (jenis == "Tambah") KATEGORI_MASUK else KATEGORI_KELUAR
    val kustom = when {
        pengaturan == null -> emptyList()
        jenis == "Tambah" -> pengaturan.kategoriKustomMasuk.map { it.nama }
        else -> pengaturan.kategoriKustomKeluar.map { it.nama }
    }
    return (bawaan + kustom).distinct()
}

fun emojiUntukKategori(kategori: String, pengaturan: PengaturanApp? = null): String {
    if (pengaturan != null) {
        val kustom = (pengaturan.kategoriKustomMasuk + pengaturan.kategoriKustomKeluar)
            .firstOrNull { it.nama.equals(kategori, ignoreCase = true) }
        if (kustom != null) return kustom.emoji
    }
    return when (kategori.lowercase(Locale.getDefault())) {
        "gaji" -> "💼"
        "bonus" -> "🎁"
        "hadiah" -> "🎉"
        "usaha" -> "📈"
        "jajan" -> "🍜"
        "belanja" -> "🛍️"
        "tagihan" -> "🧾"
        "darurat" -> "🚨"
        "transfer" -> "⇄"
        else -> "💸"
    }
}

fun rupiah(angka: Long): String =
    NumberFormat.getCurrencyInstance(Locale("in", "ID"))
        .apply { maximumFractionDigits = 0 }
        .format(angka)

fun tampilNominal(angka: Long, sembunyi: Boolean): String =
    if (sembunyi) "Rp••••••" else rupiah(angka)

fun formatTanggal(waktu: Long): String {
    if (waktu <= 0L) return "Tanpa tanggal"
    return SimpleDateFormat("d MMM yyyy, HH:mm", Locale("in", "ID")).format(Date(waktu))
}

fun formatTanggalPendek(waktu: Long): String {
    if (waktu <= 0L) return "-"
    return SimpleDateFormat("d MMM yyyy", Locale("in", "ID")).format(Date(waktu))
}

fun formatJam(jam: Int, menit: Int): String =
    String.format(Locale.US, "%02d:%02d", jam.coerceIn(0, 23), menit.coerceIn(0, 59))

fun namaHariSingkat(hariCalendar: Int): String = when (hariCalendar) {
    Calendar.SUNDAY -> "M"
    Calendar.MONDAY -> "S"
    Calendar.TUESDAY -> "S"
    Calendar.WEDNESDAY -> "R"
    Calendar.THURSDAY -> "K"
    Calendar.FRIDAY -> "J"
    Calendar.SATURDAY -> "S"
    else -> "?"
}

fun labelHariPenuh(hariCalendar: Int): String = when (hariCalendar) {
    Calendar.SUNDAY -> "Minggu"
    Calendar.MONDAY -> "Senin"
    Calendar.TUESDAY -> "Selasa"
    Calendar.WEDNESDAY -> "Rabu"
    Calendar.THURSDAY -> "Kamis"
    Calendar.FRIDAY -> "Jumat"
    Calendar.SATURDAY -> "Sabtu"
    else -> "-"
}

// Hitung total saldo tabungan (mengabaikan transaksi transfer antar target)
fun hitungSaldo(riwayat: List<Transaksi>): Long =
    riwayat.sumOf {
        if (it.isTransfer) 0L
        else if (it.judul == "Tambah") it.jumlah else -it.jumlah
    }

// Hitung saldo terkumpul per target (ikut menghitung transfer antar target)
fun terkumpulUntukTarget(riwayat: List<Transaksi>, targetId: String): Long =
    riwayat.filter { it.targetId == targetId }
        .sumOf { if (it.judul == "Tambah") it.jumlah else -it.jumlah }
        .coerceAtLeast(0L)

// Hitung saldo masing-masing dompet / sumber dana
fun saldoPerDompet(
    riwayat: List<Transaksi>,
    pengaturan: PengaturanApp? = null
): Map<String, Long> {
    val hasil = LinkedHashMap<String, Long>()
    daftarDompet(pengaturan).forEach { hasil[it.id] = 0L }
    for (t in riwayat) {
        if (t.isTransfer) continue
        val key = t.dompetId.ifBlank { "tunai" }
        val delta = if (t.judul == "Tambah") t.jumlah else -t.jumlah
        hasil[key] = (hasil[key] ?: 0L) + delta
    }
    return hasil
}

// Kalkulator simulasi target tabungan
fun hitungSimulasiTarget(
    nominalTarget: Long,
    terkumpul: Long,
    durasiHari: Int
): HasilSimulasiTarget {
    val sisa = (nominalTarget - terkumpul).coerceAtLeast(0L)
    val hari = durasiHari.coerceAtLeast(1)
    if (sisa == 0L) {
        return HasilSimulasiTarget(0L, hari, 0L, 0L, 0L)
    }
    val perHari = ceil(sisa.toDouble() / hari).toLong()
    val perMinggu = ceil(sisa.toDouble() / (hari / 7.0).coerceAtLeast(1.0)).toLong()
    val perBulan = ceil(sisa.toDouble() / (hari / 30.0).coerceAtLeast(1.0)).toLong()
    return HasilSimulasiTarget(
        sisa = sisa,
        hariTersisa = hari,
        perHari = perHari,
        perMinggu = perMinggu,
        perBulan = perBulan
    )
}

// Hitung pengeluaran ("Ambil") bulan ini untuk Budget Bulanan
fun pengeluaranBulanIni(riwayat: List<Transaksi>): Long {
    val awalBulan = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        set(Calendar.DAY_OF_MONTH, 1)
    }.timeInMillis
    return riwayat.sumOf {
        if (!it.isTransfer && it.judul == "Ambil" && it.waktu >= awalBulan) it.jumlah else 0L
    }
}

fun sudahNabungHariIni(riwayat: List<Transaksi>): Boolean {
    val cal = Calendar.getInstance()
    val hariIni = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    return riwayat.any { t ->
        if (t.isTransfer || t.judul != "Tambah" || t.waktu <= 0L) return@any false
        cal.timeInMillis = t.waktu
        (cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)) == hariIni
    }
}

// Hitung jumlah hari berturut-turut berhasil nabung ("Tambah")
fun hitungStreak(riwayat: List<Transaksi>): Int {
    val hariNabung = HashSet<Long>()
    val cal = Calendar.getInstance()
    for (t in riwayat) {
        if (t.isTransfer || t.judul != "Tambah" || t.waktu <= 0L) continue
        cal.timeInMillis = t.waktu
        val kunci = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        hariNabung.add(kunci)
    }
    if (hariNabung.isEmpty()) return 0

    cal.timeInMillis = System.currentTimeMillis()
    var kunciHariIni = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    if (kunciHariIni !in hariNabung) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
        kunciHariIni = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        if (kunciHariIni !in hariNabung) return 0
    }

    var streak = 0
    while (true) {
        val kunci = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        if (kunci in hariNabung) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        } else {
            break
        }
    }
    return streak
}

// Hitung daftar badge / pencapaian
fun hitungPencapaian(
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    saldo: Long,
    streak: Int
): List<Pencapaian> {
    val jumlahNabung = riwayat.count { !it.isTransfer && it.judul == "Tambah" }
    val terkumpulMap = HashMap<String, Long>()
    for (t in riwayat) {
        val tid = t.targetId ?: continue
        val delta = if (t.judul == "Tambah") t.jumlah else -t.jumlah
        terkumpulMap[tid] = (terkumpulMap[tid] ?: 0L) + delta
    }
    val adaTargetTercapai = targets.any { (terkumpulMap[it.id] ?: 0L) >= it.nominal }

    return listOf(
        Pencapaian(
            id = "pertama",
            emoji = "🌱",
            judul = "Langkah Pertama",
            deskripsi = "Berhasil menabung untuk pertama kali",
            terbuka = jumlahNabung >= 1
        ),
        Pencapaian(
            id = "sepuluh",
            emoji = "⚡",
            judul = "Rajin Nabung",
            deskripsi = "Catat 10 transaksi nabung",
            terbuka = jumlahNabung >= 10
        ),
        Pencapaian(
            id = "streak7",
            emoji = "🔥",
            judul = "Streak 7 Hari",
            deskripsi = "Nabung 7 hari berturut-turut",
            terbuka = streak >= 7
        ),
        Pencapaian(
            id = "streak30",
            emoji = "🏆",
            judul = "Streak 30 Hari",
            deskripsi = "Konsisten nabung 30 hari beruntun",
            terbuka = streak >= 30
        ),
        Pencapaian(
            id = "sejuta",
            emoji = "💰",
            judul = "1 Juta Pertama",
            deskripsi = "Total saldo mencapai Rp1.000.000",
            terbuka = saldo >= 1_000_000L
        ),
        Pencapaian(
            id = "lima_juta",
            emoji = "💎",
            judul = "Sultan Hemat",
            deskripsi = "Total saldo mencapai Rp5.000.000",
            terbuka = saldo >= 5_000_000L
        ),
        Pencapaian(
            id = "target_ok",
            emoji = "🎯",
            judul = "Target Tercapai",
            deskripsi = "Selesaikan minimal 1 target tabungan",
            terbuka = adaTargetTercapai
        )
    )
}

// Jalankan transaksi berulang yang jatuh tempo hari ini
fun prosesTransaksiBerulang(
    riwayat: List<Transaksi>,
    pengaturan: PengaturanApp
): Pair<List<Transaksi>, PengaturanApp> {
    if (pengaturan.transaksiBerulang.isEmpty()) return riwayat to pengaturan
    val sekarang = System.currentTimeMillis()
    val calSekarang = Calendar.getInstance().apply { timeInMillis = sekarang }
    val calTerakhir = Calendar.getInstance()
    val baruDitambah = mutableListOf<Transaksi>()

    val jadwalBaru = pengaturan.transaksiBerulang.map { rule ->
        if (!rule.aktif || rule.jumlah <= 0L) return@map rule

        val sudahJalanPeriodeIni = if (rule.terakhirJalan <= 0L) {
            false
        } else {
            calTerakhir.timeInMillis = rule.terakhirJalan
            when (rule.frekuensi) {
                "Harian" -> calSekarang.get(Calendar.YEAR) == calTerakhir.get(Calendar.YEAR) &&
                    calSekarang.get(Calendar.DAY_OF_YEAR) == calTerakhir.get(Calendar.DAY_OF_YEAR)
                "Mingguan" -> calSekarang.get(Calendar.YEAR) == calTerakhir.get(Calendar.YEAR) &&
                    calSekarang.get(Calendar.WEEK_OF_YEAR) == calTerakhir.get(Calendar.WEEK_OF_YEAR)
                else -> calSekarang.get(Calendar.YEAR) == calTerakhir.get(Calendar.YEAR) &&
                    calSekarang.get(Calendar.MONTH) == calTerakhir.get(Calendar.MONTH)
            }
        }

        val waktunya = when (rule.frekuensi) {
            "Harian" -> true
            "Mingguan" -> calSekarang.get(Calendar.DAY_OF_WEEK) == rule.hariEksekusi.coerceIn(1, 7)
            else -> calSekarang.get(Calendar.DAY_OF_MONTH) >= rule.hariEksekusi.coerceIn(1, 28)
        }

        if (!sudahJalanPeriodeIni && waktunya) {
            baruDitambah.add(
                Transaksi(
                    judul = rule.judul,
                    jumlah = rule.jumlah,
                    waktu = sekarang,
                    catatan = rule.catatan.ifBlank { "Otomatis (${rule.frekuensi})" },
                    kategori = rule.kategori.ifBlank { "Umum" },
                    targetId = rule.targetId,
                    dompetId = rule.dompetId.ifBlank { "tunai" }
                )
            )
            rule.copy(terakhirJalan = sekarang)
        } else {
            rule
        }
    }

    return if (baruDitambah.isEmpty()) {
        riwayat to pengaturan
    } else {
        (baruDitambah + riwayat) to pengaturan.copy(transaksiBerulang = jadwalBaru)
    }
}

// Hitung teks saran nabung harian/mingguan berdasarkan tenggat target
fun hitungKebutuhanDeadline(target: TargetTabungan, terkumpul: Long, sembunyi: Boolean = false): String? {
    val deadline = target.deadline ?: return null
    if (terkumpul >= target.nominal) return null
    val sisa = (target.nominal - terkumpul).coerceAtLeast(0L)
    val sekarang = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val targetHari = Calendar.getInstance().apply {
        timeInMillis = deadline
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val sisaHari = ((targetHari - sekarang) / 86_400_000L).toInt()
    if (sisaHari < 0) {
        return "Melewati tenggat ${formatTanggalPendek(deadline)}"
    }
    if (sisaHari == 0) {
        return "Tenggat hari ini • Kurang ${tampilNominal(sisa, sembunyi)}"
    }
    val perHari = ceil(sisa.toDouble() / sisaHari).toLong()
    val perMinggu = ceil(sisa.toDouble() / (sisaHari / 7.0).coerceAtLeast(1.0)).toLong()
    return if (sisaHari >= 14) {
        "$sisaHari hari lagi • ${tampilNominal(perMinggu, sembunyi)}/minggu (${tampilNominal(perHari, sembunyi)}/hari)"
    } else {
        "$sisaHari hari lagi • Perlu ${tampilNominal(perHari, sembunyi)}/hari"
    }
}

private const val PIN_HASH_PREFIX = "pbkdf2_sha256"
private const val PIN_HASH_ITERATIONS = 120_000
private const val PIN_HASH_BYTES = 32
private const val PIN_SALT_BYTES = 16

data class HasilVerifikasiPin(
    val valid: Boolean,
    val perluUpgrade: Boolean = false
)

/**
 * Hash PIN baru menggunakan PBKDF2-HMAC-SHA256 dengan salt acak.
 * Format tersimpan: pbkdf2_sha256$iterasi$salt_hex$hash_hex.
 */
fun hashPin(pin: String): String {
    val salt = ByteArray(PIN_SALT_BYTES).also { SecureRandom().nextBytes(it) }
    val hasil = turunkanKunciPin(pin.toByteArray(Charsets.UTF_8), salt, PIN_HASH_ITERATIONS)
    return "${PIN_HASH_PREFIX}\${PIN_HASH_ITERATIONS}\${salt.toHexPin()}\${hasil.toHexPin()}"
}

/**
 * Memverifikasi format PBKDF2 baru dan hash SHA-256 lama.
 * Hash lama tetap diterima sekali agar pengguna tidak kehilangan akses;
 * pemanggil harus menyimpan hash baru ketika perluUpgrade bernilai true.
 */
fun verifikasiPin(pin: String, hashTersimpan: String): HasilVerifikasiPin {
    if (hashTersimpan.startsWith("$PIN_HASH_PREFIX\$")) {
        val bagian = hashTersimpan.split('

// Salin gambar struk yang dipilih user ke folder internal app agar tetap aman & terbaca
fun simpanGambarStruk(context: Context, uri: Uri): String? = runCatching {
    val dir = File(context.filesDir, "struk").apply { mkdirs() }
    val targetFile = File(dir, "struk_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        targetFile.outputStream().use { output ->
            input.copyTo(output)
        }
    } ?: return null
    targetFile.absolutePath
}.getOrNull()

private const val KEY_RIWAYAT_LEGACY = "riwayat"
private const val KEY_TARGET_LEGACY = "target"
private const val KEY_SALDO_LEGACY = "saldo"
private const val KEY_RIWAYAT_JSON = "riwayat_json"
private const val KEY_TARGETS_JSON = "targets_json"

private const val KEY_TEMA = "pref_tema"
private const val KEY_SEMBUNYI = "pref_sembunyi_saldo"
private const val KEY_HAPTIC = "pref_haptic"
private const val KEY_PENGINGAT_AKTIF = "pref_pengingat_aktif"
private const val KEY_PENGINGAT_JAM = "pref_pengingat_jam"
private const val KEY_PENGINGAT_MENIT = "pref_pengingat_menit"
private const val KEY_PENGINGAT_NOMINAL = "pref_pengingat_nominal"
private const val KEY_PENGINGAT_HARI = "pref_pengingat_hari"
private const val KEY_PENGINGAT_SMART = "pref_pengingat_smart"
private const val KEY_PIN_AKTIF = "pref_pin_aktif"
private const val KEY_PIN_HASH = "pref_pin_hash"
private const val KEY_BIOMETRIK_AKTIF = "pref_biometrik_aktif"
private const val KEY_NAMA_PANGGILAN = "pref_nama_panggilan"
private const val KEY_BUDGET_BULANAN = "pref_budget_bulanan"
private const val KEY_INTENSITAS_KACA = "pref_intensitas_kaca"
private const val KEY_SKALA_TEKS = "pref_skala_teks"
private const val KEY_KATEGORI_MASUK = "pref_kat_masuk_json"
private const val KEY_KATEGORI_KELUAR = "pref_kat_keluar_json"
private const val KEY_BERULANG_JSON = "pref_berulang_json"
private const val KEY_DOMPET_KUSTOM_JSON = "pref_dompet_kustom_json"
private const val KEY_TEMPLATE_JSON = "pref_template_json"
private const val KEY_ALOKASI_JSON = "pref_alokasi_json"
private const val KEY_TANTANGAN_JSON = "pref_tantangan_json"
private const val KEY_AUTOBACKUP_AKTIF = "pref_autobackup_aktif"
private const val KEY_AUTOBACKUP_URI = "pref_autobackup_uri"
private const val KEY_AUTOBACKUP_TERAKHIR = "pref_autobackup_terakhir"

fun muatPengaturan(prefs: SharedPreferences): PengaturanApp {
    val hariRaw = prefs.getString(KEY_PENGINGAT_HARI, "1,2,3,4,5,6,7").orEmpty()
    val hariSet = hariRaw.split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..7 }
        .toSet()
        .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }

    val katMasuk = runCatching {
        parseKategoriJson(JSONArray(prefs.getString(KEY_KATEGORI_MASUK, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val katKeluar = runCatching {
        parseKategoriJson(JSONArray(prefs.getString(KEY_KATEGORI_KELUAR, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val berulang = runCatching {
        parseBerulangJson(JSONArray(prefs.getString(KEY_BERULANG_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val dompetKustom = runCatching {
        parseDompetJson(JSONArray(prefs.getString(KEY_DOMPET_KUSTOM_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val templates = runCatching {
        parseTemplateJson(JSONArray(prefs.getString(KEY_TEMPLATE_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val alokasi = runCatching {
        parseAlokasiJson(JSONArray(prefs.getString(KEY_ALOKASI_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val tantangan = runCatching {
        parseTantanganJson(JSONArray(prefs.getString(KEY_TANTANGAN_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    return PengaturanApp(
        tema = prefs.getString(KEY_TEMA, "Emerald").orEmpty().ifBlank { "Emerald" },
        sembunyikanSaldo = prefs.getBoolean(KEY_SEMBUNYI, false),
        hapticAktif = prefs.getBoolean(KEY_HAPTIC, true),
        pengingatAktif = prefs.getBoolean(KEY_PENGINGAT_AKTIF, false),
        pengingatJam = prefs.getInt(KEY_PENGINGAT_JAM, 20).coerceIn(0, 23),
        pengingatMenit = prefs.getInt(KEY_PENGINGAT_MENIT, 0).coerceIn(0, 59),
        pengingatNominal = prefs.getLong(KEY_PENGINGAT_NOMINAL, 20_000L).coerceAtLeast(1_000L),
        pengingatHari = hariSet,
        pengingatHanyaJikaBelumNabung = prefs.getBoolean(KEY_PENGINGAT_SMART, false),
        kunciPinAktif = prefs.getBoolean(KEY_PIN_AKTIF, false),
        pinHash = prefs.getString(KEY_PIN_HASH, "").orEmpty(),
        biometrikAktif = prefs.getBoolean(KEY_BIOMETRIK_AKTIF, false),
        namaPanggilan = prefs.getString(KEY_NAMA_PANGGILAN, "").orEmpty(),
        budgetBulanan = prefs.getLong(KEY_BUDGET_BULANAN, 0L).coerceAtLeast(0L),
        intensitasKaca = prefs.getFloat(KEY_INTENSITAS_KACA, 0.22f).coerceIn(0.10f, 0.42f),
        skalaTeks = prefs.getFloat(KEY_SKALA_TEKS, 1.0f).coerceIn(0.9f, 1.15f),
        kategoriKustomMasuk = katMasuk,
        kategoriKustomKeluar = katKeluar,
        transaksiBerulang = berulang,
        dompetKustom = dompetKustom,
        templateTransaksi = templates,
        aturanAlokasi = alokasi,
        tantanganList = tantangan,
        autoBackupAktif = prefs.getBoolean(KEY_AUTOBACKUP_AKTIF, false),
        autoBackupUri = prefs.getString(KEY_AUTOBACKUP_URI, "").orEmpty(),
        autoBackupTerakhir = prefs.getLong(KEY_AUTOBACKUP_TERAKHIR, 0L)
    )
}

fun simpanPengaturan(prefs: SharedPreferences, p: PengaturanApp) {
    prefs.edit()
        .putString(KEY_TEMA, p.tema)
        .putBoolean(KEY_SEMBUNYI, p.sembunyikanSaldo)
        .putBoolean(KEY_HAPTIC, p.hapticAktif)
        .putBoolean(KEY_PENGINGAT_AKTIF, p.pengingatAktif)
        .putInt(KEY_PENGINGAT_JAM, p.pengingatJam)
        .putInt(KEY_PENGINGAT_MENIT, p.pengingatMenit)
        .putLong(KEY_PENGINGAT_NOMINAL, p.pengingatNominal)
        .putString(KEY_PENGINGAT_HARI, p.pengingatHari.sorted().joinToString(","))
        .putBoolean(KEY_PENGINGAT_SMART, p.pengingatHanyaJikaBelumNabung)
        .putBoolean(KEY_PIN_AKTIF, p.kunciPinAktif)
        .putString(KEY_PIN_HASH, p.pinHash)
        .putBoolean(KEY_BIOMETRIK_AKTIF, p.biometrikAktif)
        .putString(KEY_NAMA_PANGGILAN, p.namaPanggilan.trim().take(24))
        .putLong(KEY_BUDGET_BULANAN, p.budgetBulanan.coerceAtLeast(0L))
        .putFloat(KEY_INTENSITAS_KACA, p.intensitasKaca.coerceIn(0.10f, 0.42f))
        .putFloat(KEY_SKALA_TEKS, p.skalaTeks.coerceIn(0.9f, 1.15f))
        .putString(KEY_KATEGORI_MASUK, kategoriKeJsonArray(p.kategoriKustomMasuk).toString())
        .putString(KEY_KATEGORI_KELUAR, kategoriKeJsonArray(p.kategoriKustomKeluar).toString())
        .putString(KEY_BERULANG_JSON, berulangKeJsonArray(p.transaksiBerulang).toString())
        .putString(KEY_DOMPET_KUSTOM_JSON, dompetKeJsonArray(p.dompetKustom).toString())
        .putString(KEY_TEMPLATE_JSON, templateKeJsonArray(p.templateTransaksi).toString())
        .putString(KEY_ALOKASI_JSON, alokasiKeJsonArray(p.aturanAlokasi).toString())
        .putString(KEY_TANTANGAN_JSON, tantanganKeJsonArray(p.tantanganList).toString())
        .putBoolean(KEY_AUTOBACKUP_AKTIF, p.autoBackupAktif)
        .putString(KEY_AUTOBACKUP_URI, p.autoBackupUri)
        .putLong(KEY_AUTOBACKUP_TERAKHIR, p.autoBackupTerakhir)
        .apply()
}

private fun kategoriKeJsonArray(list: List<KategoriItem>): JSONArray =
    JSONArray().apply {
        list.forEach {
            put(JSONObject().put("nama", it.nama).put("emoji", it.emoji))
        }
    }

private fun parseKategoriJson(arr: JSONArray): List<KategoriItem> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            if (nama.isNotBlank()) {
                add(KategoriItem(nama = nama, emoji = o.optString("emoji", "💸").ifBlank { "💸" }))
            }
        }
    }

private fun dompetKeJsonArray(list: List<DompetItem>): JSONArray =
    JSONArray().apply {
        list.forEach { d ->
            put(
                JSONObject()
                    .put("id", d.id)
                    .put("nama", d.nama)
                    .put("emoji", d.emoji)
            )
        }
    }

private fun parseDompetJson(arr: JSONArray): List<DompetItem> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            if (nama.isNotBlank()) {
                add(
                    DompetItem(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        nama = nama,
                        emoji = o.optString("emoji", "💳").ifBlank { "💳" },
                        bawaan = false
                    )
                )
            }
        }
    }

private fun templateKeJsonArray(list: List<TemplateTransaksi>): JSONArray =
    JSONArray().apply {
        list.forEach { t ->
            put(
                JSONObject()
                    .put("id", t.id)
                    .put("nama", t.nama)
                    .put("judul", t.judul)
                    .put("jumlah", t.jumlah)
                    .put("kategori", t.kategori)
                    .put("targetId", t.targetId ?: JSONObject.NULL)
                    .put("dompetId", t.dompetId)
                    .put("catatan", t.catatan)
                    .put("emoji", t.emoji)
            )
        }
    }

private fun parseTemplateJson(arr: JSONArray): List<TemplateTransaksi> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            val jumlah = o.optLong("jumlah", -1L)
            if (nama.isBlank() || jumlah <= 0L) continue
            add(
                TemplateTransaksi(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nama = nama,
                    judul = if (o.optString("judul") == "Ambil") "Ambil" else "Tambah",
                    jumlah = jumlah,
                    kategori = o.optString("kategori", "Umum").ifBlank { "Umum" },
                    targetId = if (o.isNull("targetId")) null else o.optString("targetId").ifBlank { null },
                    dompetId = o.optString("dompetId", "tunai").ifBlank { "tunai" },
                    catatan = o.optString("catatan", ""),
                    emoji = o.optString("emoji", "⚡").ifBlank { "⚡" }
                )
            )
        }
    }

private fun alokasiKeJsonArray(list: List<AturanAlokasi>): JSONArray =
    JSONArray().apply {
        list.forEach { a ->
            val items = JSONArray().apply {
                a.pembagian.forEach { itItem ->
                    put(JSONObject().put("targetId", itItem.targetId).put("persen", itItem.persen))
                }
            }
            put(
                JSONObject()
                    .put("id", a.id)
                    .put("nama", a.nama)
                    .put("kategoriPemicu", a.kategoriPemicu)
                    .put("pembagian", items)
                    .put("aktif", a.aktif)
            )
        }
    }

private fun parseAlokasiJson(arr: JSONArray): List<AturanAlokasi> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            if (nama.isBlank()) continue
            val pembArr = o.optJSONArray("pembagian") ?: JSONArray()
            val pembagian = buildList {
                for (j in 0 until pembArr.length()) {
                    val po = pembArr.optJSONObject(j) ?: continue
                    val tid = po.optString("targetId").trim()
                    if (tid.isNotBlank()) {
                        val p = po.optInt("persen", 0).coerceIn(1, 100)
                        add(AturanAlokasiItem(targetId = tid, persen = p))
                    }
                }
            }
            if (pembagian.isNotEmpty()) {
                add(
                    AturanAlokasi(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        nama = nama,
                        kategoriPemicu = o.optString("kategoriPemicu", "Gaji").ifBlank { "Gaji" },
                        pembagian = pembagian,
                        aktif = o.optBoolean("aktif", true)
                    )
                )
            }
        }
    }

private fun tantanganKeJsonArray(list: List<TantanganNabung>): JSONArray =
    JSONArray().apply {
        list.forEach { c ->
            val selesaiArr = JSONArray().apply { c.itemSelesai.sorted().forEach { put(it) } }
            put(
                JSONObject()
                    .put("id", c.id)
                    .put("nama", c.nama)
                    .put("jenis", c.jenis)
                    .put("nominalPerItem", c.nominalPerItem)
                    .put("totalItem", c.totalItem)
                    .put("itemSelesai", selesaiArr)
                    .put("dibuat", c.dibuat)
                    .put("targetId", c.targetId ?: JSONObject.NULL)
            )
        }
    }

private fun parseTantanganJson(arr: JSONArray): List<TantanganNabung> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            val nominal = o.optLong("nominalPerItem", -1L)
            val totalItem = o.optInt("totalItem", 0)
            if (nama.isBlank() || nominal <= 0L || totalItem <= 0) continue
            val selesaiArr = o.optJSONArray("itemSelesai") ?: JSONArray()
            val selesaiSet = buildSet {
                for (j in 0 until selesaiArr.length()) {
                    val idx = selesaiArr.optInt(j, -1)
                    if (idx in 1..totalItem) add(idx)
                }
            }
            add(
                TantanganNabung(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nama = nama,
                    jenis = o.optString("jenis", "30_HARI").ifBlank { "30_HARI" },
                    nominalPerItem = nominal,
                    totalItem = totalItem.coerceIn(1, 365),
                    itemSelesai = selesaiSet,
                    dibuat = o.optLong("dibuat", System.currentTimeMillis()),
                    targetId = if (o.isNull("targetId")) null else o.optString("targetId").ifBlank { null }
                )
            )
        }
    }

private fun berulangKeJsonArray(list: List<TransaksiBerulang>): JSONArray =
    JSONArray().apply {
        list.forEach { b ->
            put(
                JSONObject()
                    .put("id", b.id)
                    .put("judul", b.judul)
                    .put("jumlah", b.jumlah)
                    .put("kategori", b.kategori)
                    .put("targetId", b.targetId ?: JSONObject.NULL)
                    .put("catatan", b.catatan)
                    .put("frekuensi", b.frekuensi)
                    .put("hariEksekusi", b.hariEksekusi)
                    .put("terakhirJalan", b.terakhirJalan)
                    .put("aktif", b.aktif)
                    .put("dompetId", b.dompetId)
            )
        }
    }

private fun parseBerulangJson(arr: JSONArray): List<TransaksiBerulang> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val jumlah = o.optLong("jumlah", -1L)
            if (jumlah <= 0L) continue
            add(
                TransaksiBerulang(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    judul = if (o.optString("judul") == "Ambil") "Ambil" else "Tambah",
                    jumlah = jumlah,
                    kategori = o.optString("kategori", "Umum").ifBlank { "Umum" },
                    targetId = if (o.isNull("targetId")) null else o.optString("targetId").ifBlank { null },
                    catatan = o.optString("catatan", ""),
                    frekuensi = o.optString("frekuensi", "Bulanan").ifBlank { "Bulanan" },
                    hariEksekusi = o.optInt("hariEksekusi", 1).coerceIn(1, 28),
                    terakhirJalan = o.optLong("terakhirJalan", 0L),
                    aktif = o.optBoolean("aktif", true),
                    dompetId = o.optString("dompetId", "tunai").ifBlank { "tunai" }
                )
            )
        }
    }

private fun pengaturanKeJson(p: PengaturanApp): JSONObject =
    JSONObject()
        .put("tema", p.tema)
        .put("sembunyikanSaldo", p.sembunyikanSaldo)
        .put("hapticAktif", p.hapticAktif)
        .put("pengingatAktif", p.pengingatAktif)
        .put("pengingatJam", p.pengingatJam)
        .put("pengingatMenit", p.pengingatMenit)
        .put("pengingatNominal", p.pengingatNominal)
        .put("pengingatHari", JSONArray(p.pengingatHari.sorted()))
        .put("pengingatHanyaJikaBelumNabung", p.pengingatHanyaJikaBelumNabung)
        .put("namaPanggilan", p.namaPanggilan)
        .put("budgetBulanan", p.budgetBulanan)
        .put("intensitasKaca", p.intensitasKaca.toDouble())
        .put("skalaTeks", p.skalaTeks.toDouble())
        .put("kategoriKustomMasuk", kategoriKeJsonArray(p.kategoriKustomMasuk))
        .put("kategoriKustomKeluar", kategoriKeJsonArray(p.kategoriKustomKeluar))
        .put("transaksiBerulang", berulangKeJsonArray(p.transaksiBerulang))
        .put("dompetKustom", dompetKeJsonArray(p.dompetKustom))
        .put("templateTransaksi", templateKeJsonArray(p.templateTransaksi))
        .put("aturanAlokasi", alokasiKeJsonArray(p.aturanAlokasi))
        .put("tantanganList", tantanganKeJsonArray(p.tantanganList))

private fun parsePengaturanJson(o: JSONObject, dasar: PengaturanApp = PengaturanApp()): PengaturanApp {
    val hariArr = o.optJSONArray("pengingatHari")
    val hariSet = if (hariArr != null && hariArr.length() > 0) {
        buildSet {
            for (i in 0 until hariArr.length()) {
                val h = hariArr.optInt(i, -1)
                if (h in 1..7) add(h)
            }
        }.ifEmpty { dasar.pengingatHari }
    } else dasar.pengingatHari

    return dasar.copy(
        tema = o.optString("tema", dasar.tema).ifBlank { dasar.tema },
        sembunyikanSaldo = o.optBoolean("sembunyikanSaldo", dasar.sembunyikanSaldo),
        hapticAktif = o.optBoolean("hapticAktif", dasar.hapticAktif),
        pengingatAktif = o.optBoolean("pengingatAktif", dasar.pengingatAktif),
        pengingatJam = o.optInt("pengingatJam", dasar.pengingatJam).coerceIn(0, 23),
        pengingatMenit = o.optInt("pengingatMenit", dasar.pengingatMenit).coerceIn(0, 59),
        pengingatNominal = o.optLong("pengingatNominal", dasar.pengingatNominal).coerceAtLeast(1_000L),
        pengingatHari = hariSet,
        pengingatHanyaJikaBelumNabung = o.optBoolean("pengingatHanyaJikaBelumNabung", dasar.pengingatHanyaJikaBelumNabung),
        namaPanggilan = o.optString("namaPanggilan", dasar.namaPanggilan),
        budgetBulanan = o.optLong("budgetBulanan", dasar.budgetBulanan).coerceAtLeast(0L),
        intensitasKaca = o.optDouble("intensitasKaca", dasar.intensitasKaca.toDouble()).toFloat().coerceIn(0.10f, 0.42f),
        skalaTeks = o.optDouble("skalaTeks", dasar.skalaTeks.toDouble()).toFloat().coerceIn(0.9f, 1.15f),
        kategoriKustomMasuk = o.optJSONArray("kategoriKustomMasuk")?.let { parseKategoriJson(it) } ?: dasar.kategoriKustomMasuk,
        kategoriKustomKeluar = o.optJSONArray("kategoriKustomKeluar")?.let { parseKategoriJson(it) } ?: dasar.kategoriKustomKeluar,
        transaksiBerulang = o.optJSONArray("transaksiBerulang")?.let { parseBerulangJson(it) } ?: dasar.transaksiBerulang,
        dompetKustom = o.optJSONArray("dompetKustom")?.let { parseDompetJson(it) } ?: dasar.dompetKustom,
        templateTransaksi = o.optJSONArray("templateTransaksi")?.let { parseTemplateJson(it) } ?: dasar.templateTransaksi,
        aturanAlokasi = o.optJSONArray("aturanAlokasi")?.let { parseAlokasiJson(it) } ?: dasar.aturanAlokasi,
        tantanganList = o.optJSONArray("tantanganList")?.let { parseTantanganJson(it) } ?: dasar.tantanganList
    )
}

fun muatData(prefs: SharedPreferences): Pair<List<Transaksi>, List<TargetTabungan>> {
    val riwayatJson = prefs.getString(KEY_RIWAYAT_JSON, null)
    val riwayat = if (!riwayatJson.isNullOrBlank()) {
        runCatching { parseRiwayatJson(JSONArray(riwayatJson)) }.getOrDefault(emptyList())
    } else {
        prefs.getString(KEY_RIWAYAT_LEGACY, "").orEmpty()
            .lines()
            .mapNotNull { baris ->
                val bagian = baris.split("|")
                val jumlah = bagian.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
                val judul = if (bagian[0] == "Ambil") "Ambil" else "Tambah"
                val waktu = bagian.getOrNull(2)?.toLongOrNull() ?: 0L
                Transaksi(judul = judul, jumlah = jumlah, waktu = waktu)
            }
    }

    val targetsJson = prefs.getString(KEY_TARGETS_JSON, null)
    val targets = if (!targetsJson.isNullOrBlank()) {
        runCatching { parseTargetsJson(JSONArray(targetsJson)) }.getOrDefault(emptyList())
    } else {
        val legacyTarget = prefs.getLong(KEY_TARGET_LEGACY, 0L)
        if (legacyTarget > 0L) {
            listOf(TargetTabungan(nama = "Target Utama", nominal = legacyTarget))
        } else {
            emptyList()
        }
    }

    return riwayat to targets
}

fun simpanData(
    prefs: SharedPreferences,
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>
) {
    val saldo = hitungSaldo(riwayat)
    val totalTarget = targets.sumOf { it.nominal }
    prefs.edit()
        .putString(KEY_RIWAYAT_JSON, riwayatKeJsonArray(riwayat).toString())
        .putString(KEY_TARGETS_JSON, targetsKeJsonArray(targets).toString())
        .putLong(KEY_SALDO_LEGACY, saldo)
        .putLong(KEY_TARGET_LEGACY, totalTarget)
        .apply()
}

fun hapusSemuaData(prefs: SharedPreferences) {
    prefs.edit()
        .remove(KEY_RIWAYAT_JSON)
        .remove(KEY_TARGETS_JSON)
        .remove(KEY_RIWAYAT_LEGACY)
        .putLong(KEY_SALDO_LEGACY, 0L)
        .putLong(KEY_TARGET_LEGACY, 0L)
        .apply()
}

internal fun riwayatKeJsonArray(riwayat: List<Transaksi>): JSONArray =
    JSONArray().apply {
        riwayat.forEach { t ->
            put(
                JSONObject()
                    .put("id", t.id)
                    .put("judul", t.judul)
                    .put("jumlah", t.jumlah)
                    .put("waktu", t.waktu)
                    .put("catatan", t.catatan)
                    .put("kategori", t.kategori)
                    .put("targetId", t.targetId ?: JSONObject.NULL)
                    .put("isTransfer", t.isTransfer)
                    .put("lampiranPath", t.lampiranPath ?: JSONObject.NULL)
                    .put("dompetId", t.dompetId)
            )
        }
    }

internal fun parseRiwayatJson(arr: JSONArray): List<Transaksi> =
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val jumlah = obj.optLong("jumlah", -1L)
            if (jumlah <= 0L) continue
            val judul = if (obj.optString("judul") == "Ambil") "Ambil" else "Tambah"
            val targetIdRaw = if (obj.isNull("targetId")) null else obj.optString("targetId").ifBlank { null }
            val lampiranRaw = if (obj.isNull("lampiranPath")) null else obj.optString("lampiranPath").ifBlank { null }
            add(
                Transaksi(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    judul = judul,
                    jumlah = jumlah,
                    waktu = obj.optLong("waktu", 0L),
                    catatan = obj.optString("catatan", ""),
                    kategori = obj.optString("kategori", "Umum").ifBlank { "Umum" },
                    targetId = targetIdRaw,
                    isTransfer = obj.optBoolean("isTransfer", false),
                    lampiranPath = lampiranRaw,
                    dompetId = obj.optString("dompetId", "tunai").ifBlank { "tunai" }
                )
            )
        }
    }

internal fun targetsKeJsonArray(targets: List<TargetTabungan>): JSONArray =
    JSONArray().apply {
        targets.forEach { t ->
            put(
                JSONObject()
                    .put("id", t.id)
                    .put("nama", t.nama)
                    .put("nominal", t.nominal)
                    .put("dibuat", t.dibuat)
                    .put("emoji", t.emoji)
                    .put("deadline", t.deadline ?: JSONObject.NULL)
            )
        }
    }

internal fun parseTargetsJson(arr: JSONArray): List<TargetTabungan> =
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val nama = obj.optString("nama").trim()
            val nominal = obj.optLong("nominal", -1L)
            if (nama.isBlank() || nominal <= 0L) continue
            val deadlineRaw = if (obj.isNull("deadline")) null else obj.optLong("deadline", 0L).takeIf { it > 0L }
            add(
                TargetTabungan(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nama = nama,
                    nominal = nominal,
                    dibuat = obj.optLong("dibuat", System.currentTimeMillis()),
                    emoji = obj.optString("emoji", "🎯").ifBlank { "🎯" },
                    deadline = deadlineRaw
                )
            )
        }
    }

data class DataBackupLengkap(
    val riwayat: List<Transaksi>,
    val targets: List<TargetTabungan>,
    val pengaturan: PengaturanApp? = null,
    val keuangan: List<CatatanUang> = emptyList()
)

fun eksporJson(
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp? = null,
    keuangan: List<CatatanUang> = emptyList()
): String {
    val root = JSONObject()
        .put("aplikasi", "TabungKu")
        .put("versi", 5)
        .put("dieksportPada", System.currentTimeMillis())
        .put("targets", targetsKeJsonArray(targets))
        .put("riwayat", riwayatKeJsonArray(riwayat))
        .put("keuangan", keuanganKeJson(keuangan))
    if (pengaturan != null) {
        root.put("pengaturan", pengaturanKeJson(pengaturan))
    }
    return root.toString(2)
}

fun imporJson(teks: String): Pair<List<Transaksi>, List<TargetTabungan>> {
    val hasil = imporJsonLengkap(teks)
    return hasil.riwayat to hasil.targets
}

fun imporJsonLengkap(
    teks: String,
    pengaturanSaatIni: PengaturanApp = PengaturanApp()
): DataBackupLengkap {
    val root = JSONObject(teks)
    val riwayatArr = root.optJSONArray("riwayat")
        ?: throw IllegalArgumentException("Format file tidak valid: daftar riwayat tidak ditemukan.")
    val targetsArr = root.optJSONArray("targets") ?: JSONArray()
    val pengaturanObj = root.optJSONObject("pengaturan")
    val pengaturanHasil = pengaturanObj?.let { parsePengaturanJson(it, pengaturanSaatIni) }
    return DataBackupLengkap(
        riwayat = parseRiwayatJson(riwayatArr),
        targets = parseTargetsJson(targetsArr),
        pengaturan = pengaturanHasil,
        keuangan = parseKeuanganJson(root.optJSONArray("keuangan") ?: JSONArray())
    )
}

// Gabungkan data backup dengan data lokal tanpa duplikasi ID
fun gabungData(
    riwayatLama: List<Transaksi>,
    targetsLama: List<TargetTabungan>,
    riwayatBaru: List<Transaksi>,
    targetsBaru: List<TargetTabungan>
): Pair<List<Transaksi>, List<TargetTabungan>> {
    val targetIds = targetsLama.map { it.id }.toHashSet()
    val targetsGabung = targetsLama + targetsBaru.filter { it.id !in targetIds }

    val riwayatIds = riwayatLama.map { it.id }.toHashSet()
    val riwayatGabung = (riwayatBaru.filter { it.id !in riwayatIds } + riwayatLama)
        .sortedByDescending { it.waktu }

    return riwayatGabung to targetsGabung
}

private fun escapeCsv(nilai: String): String {
    val perluKutip = nilai.contains(',') || nilai.contains('"') || nilai.contains('\n') || nilai.contains('\r')
    val aman = nilai.replace("\"", "\"\"")
    return if (perluKutip) "\"$aman\"" else aman
}

private fun parseBarisCsv(baris: String): List<String> {
    val hasil = mutableListOf<String>()
    val sb = StringBuilder()
    var dalamKutip = false
    var i = 0
    while (i < baris.length) {
        val c = baris[i]
        when {
            c == '"' && dalamKutip && i + 1 < baris.length && baris[i + 1] == '"' -> {
                sb.append('"')
                i++
            }
            c == '"' -> dalamKutip = !dalamKutip
            c == ',' && !dalamKutip -> {
                hasil.add(sb.toString())
                sb.setLength(0)
            }
            else -> sb.append(c)
        }
        i++
    }
    hasil.add(sb.toString())
    return hasil
}

fun eksporCsv(
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp? = null
): String {
    val namaTarget = targets.associate { it.id to it.nama }
    val fmtTanggal = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val sb = StringBuilder()
    sb.appendLine("Tanggal,Jenis,Nominal,Kategori,Target,Dompet,Transfer,Catatan")
    riwayat.forEach { t ->
        val tanggal = if (t.waktu > 0L) fmtTanggal.format(Date(t.waktu)) else ""
        val jenis = if (t.judul == "Tambah") "Nabung" else "Ambil"
        val target = t.targetId?.let { namaTarget[it].orEmpty() }.orEmpty()
        val dompet = dompetUntuk(t.dompetId, pengaturan).nama
        sb.appendLine(
            listOf(
                escapeCsv(tanggal),
                escapeCsv(jenis),
                t.jumlah.toString(),
                escapeCsv(t.kategori),
                escapeCsv(target),
                escapeCsv(dompet),
                if (t.isTransfer) "Ya" else "Tidak",
                escapeCsv(t.catatan)
            ).joinToString(",")
        )
    }
    return sb.toString()
}

// Impor transaksi dari CSV (mendukung format lama 7 kolom maupun v4 8 kolom)
fun imporCsv(
    teks: String,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp? = null
): List<Transaksi> {
    val lines = teks.lines().map { it.trimEnd('\r') }.filter { it.isNotBlank() }
    if (lines.size <= 1) return emptyList()

    val header = parseBarisCsv(lines.first()).map { it.trim().lowercase(Locale.US) }
    val idxDompet = header.indexOf("dompet")
    val idxTransfer = header.indexOf("transfer")
    val idxCatatan = header.indexOf("catatan")

    val mapTarget = targets.associateBy { it.nama.lowercase(Locale.getDefault()) }
    val mapDompet = daftarDompet(pengaturan).associateBy { it.nama.lowercase(Locale.getDefault()) }
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    return lines.drop(1).mapNotNull { baris ->
        val kolom = parseBarisCsv(baris)
        if (kolom.size < 3) return@mapNotNull null
        val tglRaw = kolom.getOrNull(0)?.trim().orEmpty()
        val waktu = runCatching {
            if (tglRaw.isBlank()) System.currentTimeMillis()
            else fmt.parse(tglRaw)?.time ?: System.currentTimeMillis()
        }.getOrDefault(System.currentTimeMillis())

        val jenisRaw = kolom.getOrNull(1)?.trim().orEmpty().lowercase(Locale.getDefault())
        val judul = if (jenisRaw == "ambil" || jenisRaw == "keluar") "Ambil" else "Tambah"
        val jumlah = kolom.getOrNull(2)?.trim()?.filter { it.isDigit() }?.toLongOrNull() ?: return@mapNotNull null
        if (jumlah <= 0L) return@mapNotNull null

        val kategori = kolom.getOrNull(3)?.trim().orEmpty().ifBlank { "Umum" }
        val targetNama = kolom.getOrNull(4)?.trim().orEmpty().lowercase(Locale.getDefault())
        val targetId = mapTarget[targetNama]?.id

        val dompetNama = if (idxDompet >= 0) kolom.getOrNull(idxDompet)?.trim().orEmpty().lowercase(Locale.getDefault()) else ""
        val dompetId = mapDompet[dompetNama]?.id ?: "tunai"

        val transferRaw = if (idxTransfer >= 0) kolom.getOrNull(idxTransfer)?.trim().orEmpty().lowercase(Locale.getDefault()) else ""
        val isTransfer = transferRaw == "ya" || transferRaw == "true" || transferRaw == "1"

        val catatan = if (idxCatatan >= 0) kolom.getOrNull(idxCatatan)?.trim().orEmpty() else ""

        Transaksi(
            judul = judul,
            jumlah = jumlah,
            waktu = waktu,
            catatan = catatan,
            kategori = kategori,
            targetId = targetId,
            isTransfer = isTransfer,
            dompetId = dompetId
        )
    }
}
)
        if (bagian.size != 4) return HasilVerifikasiPin(false)
        val iterasi = bagian[1].toIntOrNull()?.takeIf { it in 10_000..500_000 }
            ?: return HasilVerifikasiPin(false)
        val salt = bagian[2].fromHexPin() ?: return HasilVerifikasiPin(false)
        val hashAsli = bagian[3].fromHexPin() ?: return HasilVerifikasiPin(false)
        if (salt.size !in 16..32 || hashAsli.size != PIN_HASH_BYTES) return HasilVerifikasiPin(false)
        val kandidat = turunkanKunciPin(pin.toByteArray(Charsets.UTF_8), salt, iterasi)
        return HasilVerifikasiPin(MessageDigest.isEqual(kandidat, hashAsli))
    }

    val kandidatLama = hashPinLegacy(pin).toByteArray(Charsets.US_ASCII)
    val hashLama = hashTersimpan.toByteArray(Charsets.US_ASCII)
    val cocok = hashLama.size == kandidatLama.size && MessageDigest.isEqual(kandidatLama, hashLama)
    return HasilVerifikasiPin(valid = cocok, perluUpgrade = cocok)
}

/** Hash SHA-256 lama, hanya dipakai untuk kompatibilitas saat migrasi PIN. */
private fun hashPinLegacy(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(("tabungku:$pin").toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

private fun turunkanKunciPin(password: ByteArray, salt: ByteArray, iterasi: Int): ByteArray {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(password, "HmacSHA256"))
    val blok = ByteArray(salt.size + 4)
    salt.copyInto(blok)
    blok[blok.lastIndex - 3] = 0
    blok[blok.lastIndex - 2] = 0
    blok[blok.lastIndex - 1] = 0
    blok[blok.lastIndex] = 1

    var u = mac.doFinal(blok)
    val hasil = u.copyOf()
    for (i in 2..iterasi) {
        u = mac.doFinal(u)
        for (j in hasil.indices) hasil[j] = (hasil[j].toInt() xor u[j].toInt()).toByte()
    }
    password.fill(0)
    u.fill(0)
    blok.fill(0)
    return hasil
}

private fun ByteArray.toHexPin(): String =
    joinToString("") { "%02x".format(it) }

private fun String.fromHexPin(): ByteArray? {
    if (length % 2 != 0 || any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
    return runCatching {
        ByteArray(length / 2) { index ->
            substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }.getOrNull()
}

// Salin gambar struk yang dipilih user ke folder internal app agar tetap aman & terbaca
fun simpanGambarStruk(context: Context, uri: Uri): String? = runCatching {
    val dir = File(context.filesDir, "struk").apply { mkdirs() }
    val targetFile = File(dir, "struk_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        targetFile.outputStream().use { output ->
            input.copyTo(output)
        }
    } ?: return null
    targetFile.absolutePath
}.getOrNull()

private const val KEY_RIWAYAT_LEGACY = "riwayat"
private const val KEY_TARGET_LEGACY = "target"
private const val KEY_SALDO_LEGACY = "saldo"
private const val KEY_RIWAYAT_JSON = "riwayat_json"
private const val KEY_TARGETS_JSON = "targets_json"

private const val KEY_TEMA = "pref_tema"
private const val KEY_SEMBUNYI = "pref_sembunyi_saldo"
private const val KEY_HAPTIC = "pref_haptic"
private const val KEY_PENGINGAT_AKTIF = "pref_pengingat_aktif"
private const val KEY_PENGINGAT_JAM = "pref_pengingat_jam"
private const val KEY_PENGINGAT_MENIT = "pref_pengingat_menit"
private const val KEY_PENGINGAT_NOMINAL = "pref_pengingat_nominal"
private const val KEY_PENGINGAT_HARI = "pref_pengingat_hari"
private const val KEY_PENGINGAT_SMART = "pref_pengingat_smart"
private const val KEY_PIN_AKTIF = "pref_pin_aktif"
private const val KEY_PIN_HASH = "pref_pin_hash"
private const val KEY_BIOMETRIK_AKTIF = "pref_biometrik_aktif"
private const val KEY_NAMA_PANGGILAN = "pref_nama_panggilan"
private const val KEY_BUDGET_BULANAN = "pref_budget_bulanan"
private const val KEY_INTENSITAS_KACA = "pref_intensitas_kaca"
private const val KEY_SKALA_TEKS = "pref_skala_teks"
private const val KEY_KATEGORI_MASUK = "pref_kat_masuk_json"
private const val KEY_KATEGORI_KELUAR = "pref_kat_keluar_json"
private const val KEY_BERULANG_JSON = "pref_berulang_json"
private const val KEY_DOMPET_KUSTOM_JSON = "pref_dompet_kustom_json"
private const val KEY_TEMPLATE_JSON = "pref_template_json"
private const val KEY_ALOKASI_JSON = "pref_alokasi_json"
private const val KEY_TANTANGAN_JSON = "pref_tantangan_json"
private const val KEY_AUTOBACKUP_AKTIF = "pref_autobackup_aktif"
private const val KEY_AUTOBACKUP_URI = "pref_autobackup_uri"
private const val KEY_AUTOBACKUP_TERAKHIR = "pref_autobackup_terakhir"

fun muatPengaturan(prefs: SharedPreferences): PengaturanApp {
    val hariRaw = prefs.getString(KEY_PENGINGAT_HARI, "1,2,3,4,5,6,7").orEmpty()
    val hariSet = hariRaw.split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..7 }
        .toSet()
        .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }

    val katMasuk = runCatching {
        parseKategoriJson(JSONArray(prefs.getString(KEY_KATEGORI_MASUK, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val katKeluar = runCatching {
        parseKategoriJson(JSONArray(prefs.getString(KEY_KATEGORI_KELUAR, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val berulang = runCatching {
        parseBerulangJson(JSONArray(prefs.getString(KEY_BERULANG_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val dompetKustom = runCatching {
        parseDompetJson(JSONArray(prefs.getString(KEY_DOMPET_KUSTOM_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val templates = runCatching {
        parseTemplateJson(JSONArray(prefs.getString(KEY_TEMPLATE_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val alokasi = runCatching {
        parseAlokasiJson(JSONArray(prefs.getString(KEY_ALOKASI_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    val tantangan = runCatching {
        parseTantanganJson(JSONArray(prefs.getString(KEY_TANTANGAN_JSON, "[]") ?: "[]"))
    }.getOrDefault(emptyList())

    return PengaturanApp(
        tema = prefs.getString(KEY_TEMA, "Emerald").orEmpty().ifBlank { "Emerald" },
        sembunyikanSaldo = prefs.getBoolean(KEY_SEMBUNYI, false),
        hapticAktif = prefs.getBoolean(KEY_HAPTIC, true),
        pengingatAktif = prefs.getBoolean(KEY_PENGINGAT_AKTIF, false),
        pengingatJam = prefs.getInt(KEY_PENGINGAT_JAM, 20).coerceIn(0, 23),
        pengingatMenit = prefs.getInt(KEY_PENGINGAT_MENIT, 0).coerceIn(0, 59),
        pengingatNominal = prefs.getLong(KEY_PENGINGAT_NOMINAL, 20_000L).coerceAtLeast(1_000L),
        pengingatHari = hariSet,
        pengingatHanyaJikaBelumNabung = prefs.getBoolean(KEY_PENGINGAT_SMART, false),
        kunciPinAktif = prefs.getBoolean(KEY_PIN_AKTIF, false),
        pinHash = prefs.getString(KEY_PIN_HASH, "").orEmpty(),
        biometrikAktif = prefs.getBoolean(KEY_BIOMETRIK_AKTIF, false),
        namaPanggilan = prefs.getString(KEY_NAMA_PANGGILAN, "").orEmpty(),
        budgetBulanan = prefs.getLong(KEY_BUDGET_BULANAN, 0L).coerceAtLeast(0L),
        intensitasKaca = prefs.getFloat(KEY_INTENSITAS_KACA, 0.22f).coerceIn(0.10f, 0.42f),
        skalaTeks = prefs.getFloat(KEY_SKALA_TEKS, 1.0f).coerceIn(0.9f, 1.15f),
        kategoriKustomMasuk = katMasuk,
        kategoriKustomKeluar = katKeluar,
        transaksiBerulang = berulang,
        dompetKustom = dompetKustom,
        templateTransaksi = templates,
        aturanAlokasi = alokasi,
        tantanganList = tantangan,
        autoBackupAktif = prefs.getBoolean(KEY_AUTOBACKUP_AKTIF, false),
        autoBackupUri = prefs.getString(KEY_AUTOBACKUP_URI, "").orEmpty(),
        autoBackupTerakhir = prefs.getLong(KEY_AUTOBACKUP_TERAKHIR, 0L)
    )
}

fun simpanPengaturan(prefs: SharedPreferences, p: PengaturanApp) {
    prefs.edit()
        .putString(KEY_TEMA, p.tema)
        .putBoolean(KEY_SEMBUNYI, p.sembunyikanSaldo)
        .putBoolean(KEY_HAPTIC, p.hapticAktif)
        .putBoolean(KEY_PENGINGAT_AKTIF, p.pengingatAktif)
        .putInt(KEY_PENGINGAT_JAM, p.pengingatJam)
        .putInt(KEY_PENGINGAT_MENIT, p.pengingatMenit)
        .putLong(KEY_PENGINGAT_NOMINAL, p.pengingatNominal)
        .putString(KEY_PENGINGAT_HARI, p.pengingatHari.sorted().joinToString(","))
        .putBoolean(KEY_PENGINGAT_SMART, p.pengingatHanyaJikaBelumNabung)
        .putBoolean(KEY_PIN_AKTIF, p.kunciPinAktif)
        .putString(KEY_PIN_HASH, p.pinHash)
        .putBoolean(KEY_BIOMETRIK_AKTIF, p.biometrikAktif)
        .putString(KEY_NAMA_PANGGILAN, p.namaPanggilan.trim().take(24))
        .putLong(KEY_BUDGET_BULANAN, p.budgetBulanan.coerceAtLeast(0L))
        .putFloat(KEY_INTENSITAS_KACA, p.intensitasKaca.coerceIn(0.10f, 0.42f))
        .putFloat(KEY_SKALA_TEKS, p.skalaTeks.coerceIn(0.9f, 1.15f))
        .putString(KEY_KATEGORI_MASUK, kategoriKeJsonArray(p.kategoriKustomMasuk).toString())
        .putString(KEY_KATEGORI_KELUAR, kategoriKeJsonArray(p.kategoriKustomKeluar).toString())
        .putString(KEY_BERULANG_JSON, berulangKeJsonArray(p.transaksiBerulang).toString())
        .putString(KEY_DOMPET_KUSTOM_JSON, dompetKeJsonArray(p.dompetKustom).toString())
        .putString(KEY_TEMPLATE_JSON, templateKeJsonArray(p.templateTransaksi).toString())
        .putString(KEY_ALOKASI_JSON, alokasiKeJsonArray(p.aturanAlokasi).toString())
        .putString(KEY_TANTANGAN_JSON, tantanganKeJsonArray(p.tantanganList).toString())
        .putBoolean(KEY_AUTOBACKUP_AKTIF, p.autoBackupAktif)
        .putString(KEY_AUTOBACKUP_URI, p.autoBackupUri)
        .putLong(KEY_AUTOBACKUP_TERAKHIR, p.autoBackupTerakhir)
        .apply()
}

private fun kategoriKeJsonArray(list: List<KategoriItem>): JSONArray =
    JSONArray().apply {
        list.forEach {
            put(JSONObject().put("nama", it.nama).put("emoji", it.emoji))
        }
    }

private fun parseKategoriJson(arr: JSONArray): List<KategoriItem> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            if (nama.isNotBlank()) {
                add(KategoriItem(nama = nama, emoji = o.optString("emoji", "💸").ifBlank { "💸" }))
            }
        }
    }

private fun dompetKeJsonArray(list: List<DompetItem>): JSONArray =
    JSONArray().apply {
        list.forEach { d ->
            put(
                JSONObject()
                    .put("id", d.id)
                    .put("nama", d.nama)
                    .put("emoji", d.emoji)
            )
        }
    }

private fun parseDompetJson(arr: JSONArray): List<DompetItem> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            if (nama.isNotBlank()) {
                add(
                    DompetItem(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        nama = nama,
                        emoji = o.optString("emoji", "💳").ifBlank { "💳" },
                        bawaan = false
                    )
                )
            }
        }
    }

private fun templateKeJsonArray(list: List<TemplateTransaksi>): JSONArray =
    JSONArray().apply {
        list.forEach { t ->
            put(
                JSONObject()
                    .put("id", t.id)
                    .put("nama", t.nama)
                    .put("judul", t.judul)
                    .put("jumlah", t.jumlah)
                    .put("kategori", t.kategori)
                    .put("targetId", t.targetId ?: JSONObject.NULL)
                    .put("dompetId", t.dompetId)
                    .put("catatan", t.catatan)
                    .put("emoji", t.emoji)
            )
        }
    }

private fun parseTemplateJson(arr: JSONArray): List<TemplateTransaksi> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            val jumlah = o.optLong("jumlah", -1L)
            if (nama.isBlank() || jumlah <= 0L) continue
            add(
                TemplateTransaksi(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nama = nama,
                    judul = if (o.optString("judul") == "Ambil") "Ambil" else "Tambah",
                    jumlah = jumlah,
                    kategori = o.optString("kategori", "Umum").ifBlank { "Umum" },
                    targetId = if (o.isNull("targetId")) null else o.optString("targetId").ifBlank { null },
                    dompetId = o.optString("dompetId", "tunai").ifBlank { "tunai" },
                    catatan = o.optString("catatan", ""),
                    emoji = o.optString("emoji", "⚡").ifBlank { "⚡" }
                )
            )
        }
    }

private fun alokasiKeJsonArray(list: List<AturanAlokasi>): JSONArray =
    JSONArray().apply {
        list.forEach { a ->
            val items = JSONArray().apply {
                a.pembagian.forEach { itItem ->
                    put(JSONObject().put("targetId", itItem.targetId).put("persen", itItem.persen))
                }
            }
            put(
                JSONObject()
                    .put("id", a.id)
                    .put("nama", a.nama)
                    .put("kategoriPemicu", a.kategoriPemicu)
                    .put("pembagian", items)
                    .put("aktif", a.aktif)
            )
        }
    }

private fun parseAlokasiJson(arr: JSONArray): List<AturanAlokasi> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            if (nama.isBlank()) continue
            val pembArr = o.optJSONArray("pembagian") ?: JSONArray()
            val pembagian = buildList {
                for (j in 0 until pembArr.length()) {
                    val po = pembArr.optJSONObject(j) ?: continue
                    val tid = po.optString("targetId").trim()
                    if (tid.isNotBlank()) {
                        val p = po.optInt("persen", 0).coerceIn(1, 100)
                        add(AturanAlokasiItem(targetId = tid, persen = p))
                    }
                }
            }
            if (pembagian.isNotEmpty()) {
                add(
                    AturanAlokasi(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        nama = nama,
                        kategoriPemicu = o.optString("kategoriPemicu", "Gaji").ifBlank { "Gaji" },
                        pembagian = pembagian,
                        aktif = o.optBoolean("aktif", true)
                    )
                )
            }
        }
    }

private fun tantanganKeJsonArray(list: List<TantanganNabung>): JSONArray =
    JSONArray().apply {
        list.forEach { c ->
            val selesaiArr = JSONArray().apply { c.itemSelesai.sorted().forEach { put(it) } }
            put(
                JSONObject()
                    .put("id", c.id)
                    .put("nama", c.nama)
                    .put("jenis", c.jenis)
                    .put("nominalPerItem", c.nominalPerItem)
                    .put("totalItem", c.totalItem)
                    .put("itemSelesai", selesaiArr)
                    .put("dibuat", c.dibuat)
                    .put("targetId", c.targetId ?: JSONObject.NULL)
            )
        }
    }

private fun parseTantanganJson(arr: JSONArray): List<TantanganNabung> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val nama = o.optString("nama").trim()
            val nominal = o.optLong("nominalPerItem", -1L)
            val totalItem = o.optInt("totalItem", 0)
            if (nama.isBlank() || nominal <= 0L || totalItem <= 0) continue
            val selesaiArr = o.optJSONArray("itemSelesai") ?: JSONArray()
            val selesaiSet = buildSet {
                for (j in 0 until selesaiArr.length()) {
                    val idx = selesaiArr.optInt(j, -1)
                    if (idx in 1..totalItem) add(idx)
                }
            }
            add(
                TantanganNabung(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nama = nama,
                    jenis = o.optString("jenis", "30_HARI").ifBlank { "30_HARI" },
                    nominalPerItem = nominal,
                    totalItem = totalItem.coerceIn(1, 365),
                    itemSelesai = selesaiSet,
                    dibuat = o.optLong("dibuat", System.currentTimeMillis()),
                    targetId = if (o.isNull("targetId")) null else o.optString("targetId").ifBlank { null }
                )
            )
        }
    }

private fun berulangKeJsonArray(list: List<TransaksiBerulang>): JSONArray =
    JSONArray().apply {
        list.forEach { b ->
            put(
                JSONObject()
                    .put("id", b.id)
                    .put("judul", b.judul)
                    .put("jumlah", b.jumlah)
                    .put("kategori", b.kategori)
                    .put("targetId", b.targetId ?: JSONObject.NULL)
                    .put("catatan", b.catatan)
                    .put("frekuensi", b.frekuensi)
                    .put("hariEksekusi", b.hariEksekusi)
                    .put("terakhirJalan", b.terakhirJalan)
                    .put("aktif", b.aktif)
                    .put("dompetId", b.dompetId)
            )
        }
    }

private fun parseBerulangJson(arr: JSONArray): List<TransaksiBerulang> =
    buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val jumlah = o.optLong("jumlah", -1L)
            if (jumlah <= 0L) continue
            add(
                TransaksiBerulang(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    judul = if (o.optString("judul") == "Ambil") "Ambil" else "Tambah",
                    jumlah = jumlah,
                    kategori = o.optString("kategori", "Umum").ifBlank { "Umum" },
                    targetId = if (o.isNull("targetId")) null else o.optString("targetId").ifBlank { null },
                    catatan = o.optString("catatan", ""),
                    frekuensi = o.optString("frekuensi", "Bulanan").ifBlank { "Bulanan" },
                    hariEksekusi = o.optInt("hariEksekusi", 1).coerceIn(1, 28),
                    terakhirJalan = o.optLong("terakhirJalan", 0L),
                    aktif = o.optBoolean("aktif", true),
                    dompetId = o.optString("dompetId", "tunai").ifBlank { "tunai" }
                )
            )
        }
    }

private fun pengaturanKeJson(p: PengaturanApp): JSONObject =
    JSONObject()
        .put("tema", p.tema)
        .put("sembunyikanSaldo", p.sembunyikanSaldo)
        .put("hapticAktif", p.hapticAktif)
        .put("pengingatAktif", p.pengingatAktif)
        .put("pengingatJam", p.pengingatJam)
        .put("pengingatMenit", p.pengingatMenit)
        .put("pengingatNominal", p.pengingatNominal)
        .put("pengingatHari", JSONArray(p.pengingatHari.sorted()))
        .put("pengingatHanyaJikaBelumNabung", p.pengingatHanyaJikaBelumNabung)
        .put("namaPanggilan", p.namaPanggilan)
        .put("budgetBulanan", p.budgetBulanan)
        .put("intensitasKaca", p.intensitasKaca.toDouble())
        .put("skalaTeks", p.skalaTeks.toDouble())
        .put("kategoriKustomMasuk", kategoriKeJsonArray(p.kategoriKustomMasuk))
        .put("kategoriKustomKeluar", kategoriKeJsonArray(p.kategoriKustomKeluar))
        .put("transaksiBerulang", berulangKeJsonArray(p.transaksiBerulang))
        .put("dompetKustom", dompetKeJsonArray(p.dompetKustom))
        .put("templateTransaksi", templateKeJsonArray(p.templateTransaksi))
        .put("aturanAlokasi", alokasiKeJsonArray(p.aturanAlokasi))
        .put("tantanganList", tantanganKeJsonArray(p.tantanganList))

private fun parsePengaturanJson(o: JSONObject, dasar: PengaturanApp = PengaturanApp()): PengaturanApp {
    val hariArr = o.optJSONArray("pengingatHari")
    val hariSet = if (hariArr != null && hariArr.length() > 0) {
        buildSet {
            for (i in 0 until hariArr.length()) {
                val h = hariArr.optInt(i, -1)
                if (h in 1..7) add(h)
            }
        }.ifEmpty { dasar.pengingatHari }
    } else dasar.pengingatHari

    return dasar.copy(
        tema = o.optString("tema", dasar.tema).ifBlank { dasar.tema },
        sembunyikanSaldo = o.optBoolean("sembunyikanSaldo", dasar.sembunyikanSaldo),
        hapticAktif = o.optBoolean("hapticAktif", dasar.hapticAktif),
        pengingatAktif = o.optBoolean("pengingatAktif", dasar.pengingatAktif),
        pengingatJam = o.optInt("pengingatJam", dasar.pengingatJam).coerceIn(0, 23),
        pengingatMenit = o.optInt("pengingatMenit", dasar.pengingatMenit).coerceIn(0, 59),
        pengingatNominal = o.optLong("pengingatNominal", dasar.pengingatNominal).coerceAtLeast(1_000L),
        pengingatHari = hariSet,
        pengingatHanyaJikaBelumNabung = o.optBoolean("pengingatHanyaJikaBelumNabung", dasar.pengingatHanyaJikaBelumNabung),
        namaPanggilan = o.optString("namaPanggilan", dasar.namaPanggilan),
        budgetBulanan = o.optLong("budgetBulanan", dasar.budgetBulanan).coerceAtLeast(0L),
        intensitasKaca = o.optDouble("intensitasKaca", dasar.intensitasKaca.toDouble()).toFloat().coerceIn(0.10f, 0.42f),
        skalaTeks = o.optDouble("skalaTeks", dasar.skalaTeks.toDouble()).toFloat().coerceIn(0.9f, 1.15f),
        kategoriKustomMasuk = o.optJSONArray("kategoriKustomMasuk")?.let { parseKategoriJson(it) } ?: dasar.kategoriKustomMasuk,
        kategoriKustomKeluar = o.optJSONArray("kategoriKustomKeluar")?.let { parseKategoriJson(it) } ?: dasar.kategoriKustomKeluar,
        transaksiBerulang = o.optJSONArray("transaksiBerulang")?.let { parseBerulangJson(it) } ?: dasar.transaksiBerulang,
        dompetKustom = o.optJSONArray("dompetKustom")?.let { parseDompetJson(it) } ?: dasar.dompetKustom,
        templateTransaksi = o.optJSONArray("templateTransaksi")?.let { parseTemplateJson(it) } ?: dasar.templateTransaksi,
        aturanAlokasi = o.optJSONArray("aturanAlokasi")?.let { parseAlokasiJson(it) } ?: dasar.aturanAlokasi,
        tantanganList = o.optJSONArray("tantanganList")?.let { parseTantanganJson(it) } ?: dasar.tantanganList
    )
}

fun muatData(prefs: SharedPreferences): Pair<List<Transaksi>, List<TargetTabungan>> {
    val riwayatJson = prefs.getString(KEY_RIWAYAT_JSON, null)
    val riwayat = if (!riwayatJson.isNullOrBlank()) {
        runCatching { parseRiwayatJson(JSONArray(riwayatJson)) }.getOrDefault(emptyList())
    } else {
        prefs.getString(KEY_RIWAYAT_LEGACY, "").orEmpty()
            .lines()
            .mapNotNull { baris ->
                val bagian = baris.split("|")
                val jumlah = bagian.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
                val judul = if (bagian[0] == "Ambil") "Ambil" else "Tambah"
                val waktu = bagian.getOrNull(2)?.toLongOrNull() ?: 0L
                Transaksi(judul = judul, jumlah = jumlah, waktu = waktu)
            }
    }

    val targetsJson = prefs.getString(KEY_TARGETS_JSON, null)
    val targets = if (!targetsJson.isNullOrBlank()) {
        runCatching { parseTargetsJson(JSONArray(targetsJson)) }.getOrDefault(emptyList())
    } else {
        val legacyTarget = prefs.getLong(KEY_TARGET_LEGACY, 0L)
        if (legacyTarget > 0L) {
            listOf(TargetTabungan(nama = "Target Utama", nominal = legacyTarget))
        } else {
            emptyList()
        }
    }

    return riwayat to targets
}

fun simpanData(
    prefs: SharedPreferences,
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>
) {
    val saldo = hitungSaldo(riwayat)
    val totalTarget = targets.sumOf { it.nominal }
    prefs.edit()
        .putString(KEY_RIWAYAT_JSON, riwayatKeJsonArray(riwayat).toString())
        .putString(KEY_TARGETS_JSON, targetsKeJsonArray(targets).toString())
        .putLong(KEY_SALDO_LEGACY, saldo)
        .putLong(KEY_TARGET_LEGACY, totalTarget)
        .apply()
}

fun hapusSemuaData(prefs: SharedPreferences) {
    prefs.edit()
        .remove(KEY_RIWAYAT_JSON)
        .remove(KEY_TARGETS_JSON)
        .remove(KEY_RIWAYAT_LEGACY)
        .putLong(KEY_SALDO_LEGACY, 0L)
        .putLong(KEY_TARGET_LEGACY, 0L)
        .apply()
}

internal fun riwayatKeJsonArray(riwayat: List<Transaksi>): JSONArray =
    JSONArray().apply {
        riwayat.forEach { t ->
            put(
                JSONObject()
                    .put("id", t.id)
                    .put("judul", t.judul)
                    .put("jumlah", t.jumlah)
                    .put("waktu", t.waktu)
                    .put("catatan", t.catatan)
                    .put("kategori", t.kategori)
                    .put("targetId", t.targetId ?: JSONObject.NULL)
                    .put("isTransfer", t.isTransfer)
                    .put("lampiranPath", t.lampiranPath ?: JSONObject.NULL)
                    .put("dompetId", t.dompetId)
            )
        }
    }

internal fun parseRiwayatJson(arr: JSONArray): List<Transaksi> =
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val jumlah = obj.optLong("jumlah", -1L)
            if (jumlah <= 0L) continue
            val judul = if (obj.optString("judul") == "Ambil") "Ambil" else "Tambah"
            val targetIdRaw = if (obj.isNull("targetId")) null else obj.optString("targetId").ifBlank { null }
            val lampiranRaw = if (obj.isNull("lampiranPath")) null else obj.optString("lampiranPath").ifBlank { null }
            add(
                Transaksi(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    judul = judul,
                    jumlah = jumlah,
                    waktu = obj.optLong("waktu", 0L),
                    catatan = obj.optString("catatan", ""),
                    kategori = obj.optString("kategori", "Umum").ifBlank { "Umum" },
                    targetId = targetIdRaw,
                    isTransfer = obj.optBoolean("isTransfer", false),
                    lampiranPath = lampiranRaw,
                    dompetId = obj.optString("dompetId", "tunai").ifBlank { "tunai" }
                )
            )
        }
    }

internal fun targetsKeJsonArray(targets: List<TargetTabungan>): JSONArray =
    JSONArray().apply {
        targets.forEach { t ->
            put(
                JSONObject()
                    .put("id", t.id)
                    .put("nama", t.nama)
                    .put("nominal", t.nominal)
                    .put("dibuat", t.dibuat)
                    .put("emoji", t.emoji)
                    .put("deadline", t.deadline ?: JSONObject.NULL)
            )
        }
    }

internal fun parseTargetsJson(arr: JSONArray): List<TargetTabungan> =
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val nama = obj.optString("nama").trim()
            val nominal = obj.optLong("nominal", -1L)
            if (nama.isBlank() || nominal <= 0L) continue
            val deadlineRaw = if (obj.isNull("deadline")) null else obj.optLong("deadline", 0L).takeIf { it > 0L }
            add(
                TargetTabungan(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nama = nama,
                    nominal = nominal,
                    dibuat = obj.optLong("dibuat", System.currentTimeMillis()),
                    emoji = obj.optString("emoji", "🎯").ifBlank { "🎯" },
                    deadline = deadlineRaw
                )
            )
        }
    }

data class DataBackupLengkap(
    val riwayat: List<Transaksi>,
    val targets: List<TargetTabungan>,
    val pengaturan: PengaturanApp? = null,
    val keuangan: List<CatatanUang> = emptyList()
)

fun eksporJson(
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp? = null,
    keuangan: List<CatatanUang> = emptyList()
): String {
    val root = JSONObject()
        .put("aplikasi", "TabungKu")
        .put("versi", 5)
        .put("dieksportPada", System.currentTimeMillis())
        .put("targets", targetsKeJsonArray(targets))
        .put("riwayat", riwayatKeJsonArray(riwayat))
        .put("keuangan", keuanganKeJson(keuangan))
    if (pengaturan != null) {
        root.put("pengaturan", pengaturanKeJson(pengaturan))
    }
    return root.toString(2)
}

fun imporJson(teks: String): Pair<List<Transaksi>, List<TargetTabungan>> {
    val hasil = imporJsonLengkap(teks)
    return hasil.riwayat to hasil.targets
}

fun imporJsonLengkap(
    teks: String,
    pengaturanSaatIni: PengaturanApp = PengaturanApp()
): DataBackupLengkap {
    val root = JSONObject(teks)
    val riwayatArr = root.optJSONArray("riwayat")
        ?: throw IllegalArgumentException("Format file tidak valid: daftar riwayat tidak ditemukan.")
    val targetsArr = root.optJSONArray("targets") ?: JSONArray()
    val pengaturanObj = root.optJSONObject("pengaturan")
    val pengaturanHasil = pengaturanObj?.let { parsePengaturanJson(it, pengaturanSaatIni) }
    return DataBackupLengkap(
        riwayat = parseRiwayatJson(riwayatArr),
        targets = parseTargetsJson(targetsArr),
        pengaturan = pengaturanHasil,
        keuangan = parseKeuanganJson(root.optJSONArray("keuangan") ?: JSONArray())
    )
}

// Gabungkan data backup dengan data lokal tanpa duplikasi ID
fun gabungData(
    riwayatLama: List<Transaksi>,
    targetsLama: List<TargetTabungan>,
    riwayatBaru: List<Transaksi>,
    targetsBaru: List<TargetTabungan>
): Pair<List<Transaksi>, List<TargetTabungan>> {
    val targetIds = targetsLama.map { it.id }.toHashSet()
    val targetsGabung = targetsLama + targetsBaru.filter { it.id !in targetIds }

    val riwayatIds = riwayatLama.map { it.id }.toHashSet()
    val riwayatGabung = (riwayatBaru.filter { it.id !in riwayatIds } + riwayatLama)
        .sortedByDescending { it.waktu }

    return riwayatGabung to targetsGabung
}

private fun escapeCsv(nilai: String): String {
    val perluKutip = nilai.contains(',') || nilai.contains('"') || nilai.contains('\n') || nilai.contains('\r')
    val aman = nilai.replace("\"", "\"\"")
    return if (perluKutip) "\"$aman\"" else aman
}

private fun parseBarisCsv(baris: String): List<String> {
    val hasil = mutableListOf<String>()
    val sb = StringBuilder()
    var dalamKutip = false
    var i = 0
    while (i < baris.length) {
        val c = baris[i]
        when {
            c == '"' && dalamKutip && i + 1 < baris.length && baris[i + 1] == '"' -> {
                sb.append('"')
                i++
            }
            c == '"' -> dalamKutip = !dalamKutip
            c == ',' && !dalamKutip -> {
                hasil.add(sb.toString())
                sb.setLength(0)
            }
            else -> sb.append(c)
        }
        i++
    }
    hasil.add(sb.toString())
    return hasil
}

fun eksporCsv(
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp? = null
): String {
    val namaTarget = targets.associate { it.id to it.nama }
    val fmtTanggal = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val sb = StringBuilder()
    sb.appendLine("Tanggal,Jenis,Nominal,Kategori,Target,Dompet,Transfer,Catatan")
    riwayat.forEach { t ->
        val tanggal = if (t.waktu > 0L) fmtTanggal.format(Date(t.waktu)) else ""
        val jenis = if (t.judul == "Tambah") "Nabung" else "Ambil"
        val target = t.targetId?.let { namaTarget[it].orEmpty() }.orEmpty()
        val dompet = dompetUntuk(t.dompetId, pengaturan).nama
        sb.appendLine(
            listOf(
                escapeCsv(tanggal),
                escapeCsv(jenis),
                t.jumlah.toString(),
                escapeCsv(t.kategori),
                escapeCsv(target),
                escapeCsv(dompet),
                if (t.isTransfer) "Ya" else "Tidak",
                escapeCsv(t.catatan)
            ).joinToString(",")
        )
    }
    return sb.toString()
}

// Impor transaksi dari CSV (mendukung format lama 7 kolom maupun v4 8 kolom)
fun imporCsv(
    teks: String,
    targets: List<TargetTabungan>,
    pengaturan: PengaturanApp? = null
): List<Transaksi> {
    val lines = teks.lines().map { it.trimEnd('\r') }.filter { it.isNotBlank() }
    if (lines.size <= 1) return emptyList()

    val header = parseBarisCsv(lines.first()).map { it.trim().lowercase(Locale.US) }
    val idxDompet = header.indexOf("dompet")
    val idxTransfer = header.indexOf("transfer")
    val idxCatatan = header.indexOf("catatan")

    val mapTarget = targets.associateBy { it.nama.lowercase(Locale.getDefault()) }
    val mapDompet = daftarDompet(pengaturan).associateBy { it.nama.lowercase(Locale.getDefault()) }
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    return lines.drop(1).mapNotNull { baris ->
        val kolom = parseBarisCsv(baris)
        if (kolom.size < 3) return@mapNotNull null
        val tglRaw = kolom.getOrNull(0)?.trim().orEmpty()
        val waktu = runCatching {
            if (tglRaw.isBlank()) System.currentTimeMillis()
            else fmt.parse(tglRaw)?.time ?: System.currentTimeMillis()
        }.getOrDefault(System.currentTimeMillis())

        val jenisRaw = kolom.getOrNull(1)?.trim().orEmpty().lowercase(Locale.getDefault())
        val judul = if (jenisRaw == "ambil" || jenisRaw == "keluar") "Ambil" else "Tambah"
        val jumlah = kolom.getOrNull(2)?.trim()?.filter { it.isDigit() }?.toLongOrNull() ?: return@mapNotNull null
        if (jumlah <= 0L) return@mapNotNull null

        val kategori = kolom.getOrNull(3)?.trim().orEmpty().ifBlank { "Umum" }
        val targetNama = kolom.getOrNull(4)?.trim().orEmpty().lowercase(Locale.getDefault())
        val targetId = mapTarget[targetNama]?.id

        val dompetNama = if (idxDompet >= 0) kolom.getOrNull(idxDompet)?.trim().orEmpty().lowercase(Locale.getDefault()) else ""
        val dompetId = mapDompet[dompetNama]?.id ?: "tunai"

        val transferRaw = if (idxTransfer >= 0) kolom.getOrNull(idxTransfer)?.trim().orEmpty().lowercase(Locale.getDefault()) else ""
        val isTransfer = transferRaw == "ya" || transferRaw == "true" || transferRaw == "1"

        val catatan = if (idxCatatan >= 0) kolom.getOrNull(idxCatatan)?.trim().orEmpty() else ""

        Transaksi(
            judul = judul,
            jumlah = jumlah,
            waktu = waktu,
            catatan = catatan,
            kategori = kategori,
            targetId = targetId,
            isTransfer = isTransfer,
            dompetId = dompetId
        )
    }
}
