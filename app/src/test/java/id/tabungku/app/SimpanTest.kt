package id.tabungku.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpanTest {

    private val a = Transaksi(id = "a", judul = "Tambah", jumlah = 1_000L, waktu = 1L)
    private val b = Transaksi(id = "b", judul = "Ambil", jumlah = 500L, waktu = 2L)

    @Test
    fun dataSama_tidakAdaYangDitulis() {
        val hasil = hitungPerubahan(listOf(a, b), listOf(b, a)) { it.id }
        assertTrue(hasil.baru.isEmpty() && hasil.diubah.isEmpty() && hasil.dihapus.isEmpty())
    }

    @Test
    fun hanyaBarisYangBerubahDicatat() {
        val aBaru = a.copy(jumlah = 2_000L)
        val c = Transaksi(id = "c", judul = "Tambah", jumlah = 300L, waktu = 3L)
        val hasil = hitungPerubahan(listOf(a, b), listOf(aBaru, c)) { it.id }
        assertEquals(listOf(c), hasil.baru)
        assertEquals(listOf(aBaru), hasil.diubah)
        assertEquals(listOf("b"), hasil.dihapus)
    }
}
