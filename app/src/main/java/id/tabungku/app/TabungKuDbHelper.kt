package id.tabungku.app

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

private const val DB_NAME = "tabungku.db"
private const val DB_VERSION = 1

private const val TABLE_TRANSAKSI = "transaksi"
private const val TABLE_TARGET = "target_tabungan"
private const val KEY_DB_MIGRATED = "db_migrated_v1"

internal data class Perubahan<T>(
    val baru: List<T>,
    val diubah: List<T>,
    val dihapus: List<String>
)

/** Bandingkan isi database dengan data terbaru agar hanya baris yang berubah yang ditulis. */
internal fun <T> hitungPerubahan(lama: List<T>, sekarang: List<T>, id: (T) -> String): Perubahan<T> {
    val lamaPerId = lama.associateBy(id)
    val sekarangPerId = sekarang.associateBy(id)
    return Perubahan(
        baru = sekarangPerId.filterKeys { it !in lamaPerId }.values.toList(),
        diubah = sekarangPerId.filter { (kunci, isi) -> kunci in lamaPerId && lamaPerId[kunci] != isi }.values.toList(),
        dihapus = lamaPerId.keys.filter { it !in sekarangPerId }
    )
}

/**
 * Penyimpanan lokal berbasis SQLite (indexed) dengan migrasi otomatis
 * dari SharedPreferences versi sebelumnya.
 */
class TabungKuDbHelper private constructor(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        @Volatile
        private var instance: TabungKuDbHelper? = null

        /** Satu koneksi untuk seluruh proses (aplikasi, widget, dan pengingat). */
        fun dapatkan(context: Context): TabungKuDbHelper =
            instance ?: synchronized(this) {
                instance ?: TabungKuDbHelper(context.applicationContext).also { instance = it }
            }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRANSAKSI (
                id TEXT PRIMARY KEY,
                judul TEXT NOT NULL,
                jumlah INTEGER NOT NULL,
                waktu INTEGER NOT NULL,
                catatan TEXT NOT NULL,
                kategori TEXT NOT NULL,
                target_id TEXT,
                is_transfer INTEGER NOT NULL DEFAULT 0,
                lampiran_path TEXT,
                dompet_id TEXT NOT NULL DEFAULT 'tunai'
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_transaksi_waktu ON $TABLE_TRANSAKSI (waktu DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_transaksi_target ON $TABLE_TRANSAKSI (target_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_transaksi_dompet ON $TABLE_TRANSAKSI (dompet_id)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TARGET (
                id TEXT PRIMARY KEY,
                nama TEXT NOT NULL,
                nominal INTEGER NOT NULL,
                dibuat INTEGER NOT NULL,
                emoji TEXT NOT NULL,
                deadline INTEGER
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Siapkan migrasi skema masa depan di sini
    }

    fun muatSemua(): Pair<List<Transaksi>, List<TargetTabungan>> {
        val db = readableDatabase
        val targets = buildList {
            db.rawQuery(
                "SELECT id, nama, nominal, dibuat, emoji, deadline FROM $TABLE_TARGET ORDER BY dibuat ASC",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    add(
                        TargetTabungan(
                            id = c.getString(0),
                            nama = c.getString(1),
                            nominal = c.getLong(2),
                            dibuat = c.getLong(3),
                            emoji = c.getString(4).ifBlank { "🎯" },
                            deadline = if (c.isNull(5)) null else c.getLong(5).takeIf { it > 0L }
                        )
                    )
                }
            }
        }

        val riwayat = buildList {
            db.rawQuery(
                """
                SELECT id, judul, jumlah, waktu, catatan, kategori, target_id, is_transfer, lampiran_path, dompet_id
                FROM $TABLE_TRANSAKSI
                ORDER BY waktu DESC
                """.trimIndent(),
                null
            ).use { c ->
                while (c.moveToNext()) {
                    add(
                        Transaksi(
                            id = c.getString(0),
                            judul = if (c.getString(1) == "Ambil") "Ambil" else "Tambah",
                            jumlah = c.getLong(2),
                            waktu = c.getLong(3),
                            catatan = c.getString(4).orEmpty(),
                            kategori = c.getString(5).orEmpty().ifBlank { "Umum" },
                            targetId = if (c.isNull(6)) null else c.getString(6).ifBlank { null },
                            isTransfer = c.getInt(7) == 1,
                            lampiranPath = if (c.isNull(8)) null else c.getString(8).ifBlank { null },
                            dompetId = c.getString(9).orEmpty().ifBlank { "tunai" }
                        )
                    )
                }
            }
        }
        return riwayat to targets
    }

    fun simpanSemua(riwayat: List<Transaksi>, targets: List<TargetTabungan>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val (riwayatLama, targetsLama) = muatSemua()

            val ubahTarget = hitungPerubahan(targetsLama, targets) { it.id }
            ubahTarget.dihapus.forEach { db.delete(TABLE_TARGET, "id = ?", arrayOf(it)) }
            ubahTarget.baru.forEach { t ->
                check(db.insert(TABLE_TARGET, null, nilaiTarget(t)) != -1L) {
                    "Gagal menyimpan target tabungan ke database."
                }
            }
            ubahTarget.diubah.forEach { t ->
                check(db.update(TABLE_TARGET, nilaiTarget(t), "id = ?", arrayOf(t.id)) == 1) {
                    "Gagal memperbarui target tabungan di database."
                }
            }

            val ubahRiwayat = hitungPerubahan(riwayatLama, riwayat) { it.id }
            ubahRiwayat.dihapus.forEach { db.delete(TABLE_TRANSAKSI, "id = ?", arrayOf(it)) }
            ubahRiwayat.baru.forEach { t ->
                check(db.insert(TABLE_TRANSAKSI, null, nilaiTransaksi(t)) != -1L) {
                    "Gagal menyimpan transaksi ke database."
                }
            }
            ubahRiwayat.diubah.forEach { t ->
                check(db.update(TABLE_TRANSAKSI, nilaiTransaksi(t), "id = ?", arrayOf(t.id)) == 1) {
                    "Gagal memperbarui transaksi di database."
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun nilaiTarget(t: TargetTabungan) = ContentValues().apply {
        put("id", t.id)
        put("nama", t.nama)
        put("nominal", t.nominal)
        put("dibuat", t.dibuat)
        put("emoji", t.emoji)
        if (t.deadline != null) put("deadline", t.deadline) else putNull("deadline")
    }

    private fun nilaiTransaksi(t: Transaksi) = ContentValues().apply {
        put("id", t.id)
        put("judul", t.judul)
        put("jumlah", t.jumlah)
        put("waktu", t.waktu)
        put("catatan", t.catatan)
        put("kategori", t.kategori)
        if (t.targetId != null) put("target_id", t.targetId) else putNull("target_id")
        put("is_transfer", if (t.isTransfer) 1 else 0)
        if (t.lampiranPath != null) put("lampiran_path", t.lampiranPath) else putNull("lampiran_path")
        put("dompet_id", t.dompetId.ifBlank { "tunai" })
    }

    fun hapusSemua() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_TRANSAKSI, null, null)
            db.delete(TABLE_TARGET, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

fun muatDataDariDb(
    context: Context,
    prefs: SharedPreferences
): Pair<List<Transaksi>, List<TargetTabungan>> {
    val db = TabungKuDbHelper.dapatkan(context)
    return if (!prefs.getBoolean(KEY_DB_MIGRATED, false)) {
        val lama = muatData(prefs)
        if (lama.first.isNotEmpty() || lama.second.isNotEmpty()) {
            db.simpanSemua(lama.first, lama.second)
        }
        prefs.edit().putBoolean(KEY_DB_MIGRATED, true).apply()
        lama
    } else {
        db.muatSemua()
    }
}

fun simpanDataKeDb(
    context: Context,
    prefs: SharedPreferences,
    riwayat: List<Transaksi>,
    targets: List<TargetTabungan>
) {
    val db = TabungKuDbHelper.dapatkan(context)
    db.simpanSemua(riwayat, targets)
    // Database jadi satu-satunya sumber data; salinan lama di SharedPreferences dibuang
    val editor = prefs.edit().putBoolean(KEY_DB_MIGRATED, true)
    hapusSalinanLama(editor)
    editor.apply()
}

fun hapusSemuaDataDb(context: Context, prefs: SharedPreferences) {
    val db = TabungKuDbHelper.dapatkan(context)
    db.hapusSemua()
    hapusSemuaData(prefs)
}
