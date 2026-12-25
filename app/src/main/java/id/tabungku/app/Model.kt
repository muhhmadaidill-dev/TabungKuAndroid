package id.tabungku.app

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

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
    val dibuat: Long = System.currentTimeMillis()
)

val KATEGORI_MASUK = listOf("Gaji", "Bonus", "Hadiah", "Usaha", "Umum")
val KATEGORI_KELUAR = listOf("Jajan", "Belanja", "Tagihan", "Darurat", "Umum")

fun kategoriUntuk(jenis: String): List<String> =
    if (jenis == "Tambah") KATEGORI_MASUK else KATEGORI_KELUAR

fun rupiah(angka: Long): String =
    NumberFormat.getCurrencyInstance(Locale("in", "ID"))
        .apply { maximumFractionDigits = 0 }
        .format(angka)

fun formatTanggal(waktu: Long): String {
    if (waktu <= 0L) return "Tanpa tanggal"
    return SimpleDateFormat("d MMM yyyy, HH:mm", Locale("in", "ID")).format(Date(waktu))
}

fun hitungSaldo(riwayat: List<Transaksi>): Long =
    riwayat.sumOf { if (it.judul == "Tambah") it.jumlah else -it.jumlah }

fun terkumpulUntukTarget(riwayat: List<Transaksi>, targetId: String): Long =
    riwayat.filter { it.targetId == targetId }
        .sumOf { if (it.judul == "Tambah") it.jumlah else -it.jumlah }
        .coerceAtLeast(0L)

private const val KEY_RIWAYAT_LEGACY = "riwayat"
private const val KEY_TARGET_LEGACY = "target"
private const val KEY_SALDO_LEGACY = "saldo"
private const val KEY_RIWAYAT_JSON = "riwayat_json"
private const val KEY_TARGETS_JSON = "targets_json"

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
            add(
                TargetTabungan(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    nama = nama,
                    nominal = nominal,
                    dibuat = obj.optLong("dibuat", System.currentTimeMillis())
                )
            )
        }
    }

fun eksporJson(riwayat: List<Transaksi>, targets: List<TargetTabungan>): String {
    val root = JSONObject()
        .put("aplikasi", "TabungKu")
        .put("versi", 2)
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
