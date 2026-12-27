package id.tabungku.app

import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// Cadangan berbentuk ZIP: data.json + foto struk. File JSON lama tetap bisa dipulihkan.
internal val FOLDER_FOTO = listOf("struk", "struk_keuangan")
private const val NAMA_DATA = "data.json"
private val POLA_FOTO = Regex("(struk|struk_keuangan)/[A-Za-z0-9_-]+\\.jpg")

/** Foto ditulis satu per satu sehingga hemat memori. */
fun tulisArsip(keluaran: OutputStream, json: String, dirData: File) {
    ZipOutputStream(keluaran.buffered()).use { zip ->
        zip.putNextEntry(ZipEntry(NAMA_DATA))
        zip.write(json.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        for (folder in FOLDER_FOTO) {
            File(dirData, folder).listFiles()?.forEach { foto ->
                val nama = "$folder/${foto.name}"
                if (foto.isFile && POLA_FOTO.matches(nama)) {
                    zip.putNextEntry(ZipEntry(nama))
                    foto.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }
}

/** Mengembalikan isi JSON dan menyalin foto ke [dirData] tanpa menimpa foto yang sudah ada. */
fun bacaArsip(masukan: InputStream, dirData: File): String {
    val sumber = BufferedInputStream(masukan)
    sumber.mark(2)
    val zipKah = sumber.read() == 'P'.code && sumber.read() == 'K'.code
    sumber.reset()
    if (!zipKah) return sumber.readBytes().toString(Charsets.UTF_8)

    var json: String? = null
    ZipInputStream(sumber).use { zip ->
        while (true) {
            val entri = zip.nextEntry ?: break
            if (entri.name == NAMA_DATA) {
                json = zip.readBytes().toString(Charsets.UTF_8)
            } else if (POLA_FOTO.matches(entri.name)) {
                val tujuan = File(dirData, entri.name)
                if (!tujuan.exists()) {
                    tujuan.parentFile?.mkdirs()
                    tujuan.outputStream().use { zip.copyTo(it) }
                }
            }
        }
    }
    return requireNotNull(json) { "File cadangan tidak berisi data." }
}

/** Lokasi lampiran dari HP lama diarahkan ke folder aplikasi di HP ini. */
fun sesuaikanLampiran(riwayat: List<Transaksi>, dirData: File): List<Transaksi> = riwayat.map { t ->
    val lama = t.lampiranPath ?: return@map t
    val baru = File(dirData, "struk/${File(lama).name}")
    if (baru.exists()) t.copy(lampiranPath = baru.absolutePath) else t
}
