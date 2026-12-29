package id.tabungku.app

import android.content.Context
import android.net.Uri
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

internal const val KEY_CADANGAN_TERAKHIR = "pref_autobackup_terakhir"

private val pekerjaCadangan = Executors.newSingleThreadScheduledExecutor()
private var antreanCadangan: ScheduledFuture<*>? = null

/** Gabungkan perubahan beruntun menjadi satu penulisan cadangan di thread latar. */
@Synchronized
fun jadwalkanCadangan(context: Context, jedaDetik: Long = 5) {
    val app = context.applicationContext
    antreanCadangan?.cancel(false)
    antreanCadangan = pekerjaCadangan.schedule(
        { runCatching { tulisCadanganOtomatis(app) } },
        jedaDetik,
        TimeUnit.SECONDS
    )
}

private fun tulisCadanganOtomatis(context: Context) {
    val prefs = context.getSharedPreferences("tabungku", Context.MODE_PRIVATE)
    val pengaturan = muatPengaturan(prefs)
    if (!pengaturan.autoBackupAktif || pengaturan.autoBackupUri.isBlank()) return

    val (riwayat, targets) = muatDataDariDb(context, prefs)
    val keuangan = muatKeuangan(prefs)
    if (riwayat.isEmpty() && targets.isEmpty() && keuangan.isEmpty()) return

    val isi = eksporJson(riwayat, targets, pengaturan, keuangan).toByteArray(Charsets.UTF_8)
    context.contentResolver.openOutputStream(Uri.parse(pengaturan.autoBackupUri), "wt")?.use { output ->
        output.write(isi)
        output.flush()
    } ?: return

    prefs.edit().putLong(KEY_CADANGAN_TERAKHIR, System.currentTimeMillis()).apply()
}
