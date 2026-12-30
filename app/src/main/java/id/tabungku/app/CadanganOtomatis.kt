package id.tabungku.app

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

internal const val KEY_CADANGAN_TERAKHIR = "pref_autobackup_terakhir"

private val pekerja = Executors.newSingleThreadScheduledExecutor()
private var antrean: ScheduledFuture<*>? = null

/** Menjalankan cadangan otomatis di latar; perubahan beruntun digabung jadi satu penulisan. */
@Synchronized
fun jadwalkanCadangan(context: Context, jedaDetik: Long = 5) {
    val app = context.applicationContext
    antrean?.cancel(false)
    antrean = pekerja.schedule({ runCatching { tulisCadanganOtomatis(app) } }, jedaDetik, TimeUnit.SECONDS)
}

private fun tulisCadanganOtomatis(context: Context) {
    val prefs = context.getSharedPreferences("tabungku", Context.MODE_PRIVATE)
    val pengaturan = muatPengaturan(prefs)
    if (!pengaturan.autoBackupAktif || pengaturan.autoBackupUri.isBlank()) return
    val (riwayat, targets) = muatDataDariDb(context, prefs)
    val keuangan = muatKeuangan(prefs)
    // Jangan timpa cadangan lama dengan data kosong (misalnya setelah reset)
    if (riwayat.isEmpty() && targets.isEmpty() && keuangan.isEmpty()) return

    // Susun dulu di cache agar file tujuan tidak setengah jadi bila penyusunan gagal
    val sementara = File(context.cacheDir, "cadangan.tmp")
    sementara.outputStream().use {
        tulisArsip(it, eksporJson(riwayat, targets, pengaturan, keuangan), context.filesDir)
    }
    context.contentResolver.openOutputStream(Uri.parse(pengaturan.autoBackupUri), "wt")?.use { keluaran ->
        sementara.inputStream().use { it.copyTo(keluaran) }
    } ?: return
    sementara.delete()
    prefs.edit().putLong(KEY_CADANGAN_TERAKHIR, System.currentTimeMillis()).apply()
}
