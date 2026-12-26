package id.tabungku.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StrukTest {
    @Test
    fun totalDipilih_bukanTunaiAtauKembalian() {
        val struk = listOf("TOKO MAJU", "Beras 65.000", "Subtotal 80.000", "TOTAL Rp 80.000", "TUNAI 100.000", "KEMBALI 20.000")
        assertEquals(80_000L, tebakTotalStruk(struk))
    }

    @Test
    fun totalDiBarisBerikutnya_denganSen() {
        assertEquals(125_500L, tebakTotalStruk(listOf("Grand Total", "125,500.00")))
    }

    @Test
    fun tanpaAngka_hasilKosong() {
        assertNull(tebakTotalStruk(listOf("Terima kasih")))
    }

    @Test
    fun keuangan_bolakBalikJson() {
        val data = listOf(CatatanUang(id = "1", masuk = false, jumlah = 5_000L, kategori = "Makan", waktu = 1L))
        assertEquals(data, parseKeuanganJson(keuanganKeJson(data)))
    }
}
