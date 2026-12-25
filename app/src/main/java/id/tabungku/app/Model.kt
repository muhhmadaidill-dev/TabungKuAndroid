package id.tabungku.app

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.ceil

data class Transaksi(
    val id: String = UUID.randomUUID().toString(),
    val judul: String,
    val jumlah: Long,
    val waktu: Long = System.currentTimeMillis(),
    val catatan: String = "",
    val kategori: String = "Umum",
    val targetId: String? = null
)

data class TargetTabungan(
    val id: String = UUID.randomUUID().toString(),
    val nama: String,
    val nominal: Long,
    val dibuat: Long = System.currentTimeMillis(),
    val emoji: String = "🎯",
    val deadline: Long? = null
)

data class PengaturanApp(
    val tema: String = "Emerald",
    val sembunyikanSaldo: Boolean = false,
    val hapticAktif: Boolean = true,
    val pengingatAktif: Boolean = false,
    val pengingatJam: Int = 20,
    val pengingatMenit: Int = 0,
    val pengingatNominal: Long = 20_000L,
    val kunciPinAktif: Boolean = false,
    val pinHash: String = "",
    val biometrikAktif: Boolean = false
)

val KATEGORI_MASUK = listOf("Gaji", "Bonus", "Hadiah", "Usaha", "Umum")
val KATEGORI_KELUAR = listOf("Jajan", "Belanja", "Tagihan", "Darurat", "Umum")
val EMOJI_TARGET = listOf("🎯", "📱", "✈️", "🛡️", "💻", "🏍️", "🏠", "🎓", "💍", "🎮", "🛒", "💰")
val NOMINAL_CEPAT = listOf(10_000L, 20_000L, 50_000L, 100_000L, 500_000L)

fun kategoriUntuk(jenis: String): List<String> =
    if (jenis == "Tambah") KATEGORI_MASUK else KATEGORI_KELUAR

fun emojiUntukKategori(kategori: String): String = when (kategori.lowercase(Locale.getDefault())) {
    "gaji" -> "💼"
    "bonus" -> "🎁"
    "hadiah" -> "🎉"
    "usaha" -> "📈"
    "jajan" -> "🍜"
    "belanja" -> "🛍️"
    "tagihan" -> "🧾"
    "darurat" -> "🚨"
    else -> "💸"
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

fun hitungSaldo(riwayat: List<Transaksi>): Long =
    riwayat.sumOf { if (it.judul == "Tambah") it.jumlah else -it.jumlah }

fun terkumpulUntukTarget(riwayat: List<Transaksi>, targetId: String): Long =
    riwayat.filter { it.targetId == targetId }
        .sumOf { if (it.judul == "Tambah") it.jumlah else -it.jumlah }
        .coerceAtLeast(0L)

// Hitung jumlah hari berturut-turut berhasil nabung ("Tambah")
fun hitungStreak(riwayat: List<Transaksi>): Int {
    val hariNabung = HashSet<Long>()
    val cal = Calendar.getInstance()
    for (t in riwayat) {
        if (t.judul != "Tambah" || t.waktu <= 0L) continue
        cal.timeInMillis = t.waktu
        val kunci = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
        hariNabung.add(kunci)
    }
    if (hariNabung.isEmpty()) return 0

    cal.timeInMillis = System.currentTimeMillis()
    var kunciHariIni = cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    // Jika hari ini belum nabung, tetap cek mulai kemarin agar streak tidak langsung 0 di pagi hari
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

fun hashPin(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(("tabungku:$pin").toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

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
private const val KEY_PIN_AKTIF = "pref_pin_aktif"
private const val KEY_PIN_HASH = "pref_pin_hash"
private const val KEY_BIOMETRIK_AKTIF = "pref_biometrik_aktif"

fun muatPengaturan(prefs: SharedPreferences): PengaturanApp = PengaturanApp(
    tema = prefs.getString(KEY_TEMA, "Emerald").orEmpty().ifBlank { "Emerald" },
    sembunyikanSaldo = prefs.getBoolean(KEY_SEMBUNYI, false),
    hapticAktif = prefs.getBoolean(KEY_HAPTIC, true),
    pengingatAktif = prefs.getBoolean(KEY_PENGINGAT_AKTIF, false),
    pengingatJam = prefs.getInt(KEY_PENGINGAT_JAM, 20).coerceIn(0, 23),
    pengingatMenit = prefs.getInt(KEY_PENGINGAT_MENIT, 0).coerceIn(0, 59),
    pengingatNominal = prefs.getLong(KEY_PENGINGAT_NOMINAL, 20_000L).coerceAtLeast(1_000L),
    kunciPinAktif = prefs.getBoolean(KEY_PIN_AKTIF, false),
    pinHash = prefs.getString(KEY_PIN_HASH, "").orEmpty(),
    biometrikAktif = prefs.getBoolean(KEY_BIOMETRIK_AKTIF, false)
)

fun simpanPengaturan(prefs: SharedPreferences, p: PengaturanApp) {
    prefs.edit()
        .putString(KEY_TEMA, p.tema)
        .putBoolean(KEY_SEMBUNYI, p.sembunyikanSaldo)
        .putBoolean(KEY_HAPTIC, p.hapticAktif)
        .putBoolean(KEY_PENGINGAT_AKTIF, p.pengingatAktif)
        .putInt(KEY_PENGINGAT_JAM, p.pengingatJam)
        .putInt(KEY_PENGINGAT_MENIT, p.pengingatMenit)
        .putLong(KEY_PENGINGAT_NOMINAL, p.pengingatNominal)
        .putBoolean(KEY_PIN_AKTIF, p.kunciPinAktif)
        .putString(KEY_PIN_HASH, p.pinHash)
        .putBoolean(KEY_BIOMETRIK_AKTIF, p.biometrikAktif)
        .apply()
}

fun muatData(prefs: SharedPreferences): Pair<List<Transaksi>, List<TargetTabungan>> {
    val riwayatJson = prefs.getString(KEY_RIWAYAT_JSON, null)
    val riwayat = if (!riwayatJson.isNullOrBlank()) {
        runCatching { parseRiwayatJson(JSONArray(riwayatJson)) }.getOrDefault(emptyList())
    } else {
        // Migrasi dari format lama "judul|jumlah|waktu"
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
        // Migrasi dari satu target lama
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

private fun riwayatKeJsonArray(riwayat: List<Transaksi>): JSONArray =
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
            )
        }
    }

private fun parseRiwayatJson(arr: JSONArray): List<Transaksi> =
    buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val jumlah = obj.optLong("jumlah", -1L)
            if (jumlah <= 0L) continue
            val judul = if (obj.optString("judul") == "Ambil") "Ambil" else "Tambah"
            val targetIdRaw = if (obj.isNull("targetId")) null else obj.optString("targetId").ifBlank { null }
            add(
                Transaksi(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    judul = judul,
                    jumlah = jumlah,
                    waktu = obj.optLong("waktu", 0L),
                    catatan = obj.optString("catatan", ""),
                    kategori = obj.optString("kategori", "Umum").ifBlank { "Umum" },
                    targetId = targetIdRaw
                )
            )
        }
    }

private fun targetsKeJsonArray(targets: List<TargetTabungan>): JSONArray =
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

private fun parseTargetsJson(arr: JSONArray): List<TargetTabungan> =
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

fun eksporJson(riwayat: List<Transaksi>, targets: List<TargetTabungan>): String {
    val root = JSONObject()
        .put("aplikasi", "TabungKu")
        .put("versi", 3)
        .put("dieksportPada", System.currentTimeMillis())
        .put("targets", targetsKeJsonArray(targets))
        .put("riwayat", riwayatKeJsonArray(riwayat))
    return root.toString(2)
}

fun imporJson(teks: String): Pair<List<Transaksi>, List<TargetTabungan>> {
    val root = JSONObject(teks)
    val riwayatArr = root.optJSONArray("riwayat")
        ?: throw IllegalArgumentException("Format file tidak valid: daftar riwayat tidak ditemukan.")
    val targetsArr = root.optJSONArray("targets") ?: JSONArray()
    return parseRiwayatJson(riwayatArr) to parseTargetsJson(targetsArr)
}

private fun escapeCsv(nilai: String): String {
    val perluKutip = nilai.contains(',') || nilai.contains('"') || nilai.contains('\n') || nilai.contains('\r')
    val aman = nilai.replace("\"", "\"\"")
    return if (perluKutip) "\"$aman\"" else aman
}

fun eksporCsv(riwayat: List<Transaksi>, targets: List<TargetTabungan>): String {
    val namaTarget = targets.associate { it.id to it.nama }
    val fmtTanggal = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    val sb = StringBuilder()
    sb.appendLine("Tanggal,Jenis,Nominal,Kategori,Target,Catatan")
    riwayat.forEach { t ->
        val tanggal = if (t.waktu > 0L) fmtTanggal.format(Date(t.waktu)) else ""
        val jenis = if (t.judul == "Tambah") "Nabung" else "Ambil"
        val target = t.targetId?.let { namaTarget[it].orEmpty() }.orEmpty()
        sb.appendLine(
            listOf(
                escapeCsv(tanggal),
                escapeCsv(jenis),
                t.jumlah.toString(),
                escapeCsv(t.kategori),
                escapeCsv(target),
                escapeCsv(t.catatan)
            ).joinToString(",")
        )
    }
    return sb.toString()
}
