package id.tabungku.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ArsipTargetTest {
    private val aktif = TargetTabungan(id = "a", nama = "HP", nominal = 1000L)
    private val arsip = TargetTabungan(id = "b", nama = "Sepatu", nominal = 500L, diarsipkan = 123L)

    @Test
    fun statusArsipIkutTersimpanDiJson() {
        val hasil = parseTargetsJson(targetsKeJsonArray(listOf(aktif, arsip)))
        assertEquals(listOf(null, 123L), hasil.map { it.diarsipkan })
    }

    @Test
    fun danaTargetArsipTidakDihitungUntukTargetAktif() {
        val riwayat = listOf(
            Transaksi(judul = "Tambah", jumlah = 500L, targetId = "b"),
            Transaksi(judul = "Tambah", jumlah = 200L, targetId = "a")
        )
        assertEquals(200L, saldoTargetAktif(riwayat, listOf(aktif, arsip)))
    }
}
