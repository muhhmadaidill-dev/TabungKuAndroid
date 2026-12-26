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

    @Test
    fun ringkasan_hanyaBulanYangDipilih() {
        val kini = 1_800_000_000_000L
        val data = listOf(
            CatatanUang(id = "a", masuk = false, jumlah = 10_000L, kategori = "Makan", waktu = kini),
            CatatanUang(id = "b", masuk = true, jumlah = 50_000L, kategori = "Gaji", waktu = kini),
            CatatanUang(id = "c", masuk = false, jumlah = 7_000L, kategori = "Makan", waktu = awalBulan(0, kini) - 1)
        )
        assertEquals(10_000L, ringkasBulan(data, 0, kini).keluar)
        assertEquals(50_000L, ringkasBulan(data, 0, kini).masuk)
        assertEquals(7_000L, ringkasBulan(data, -1, kini).keluar)
        assertEquals(10_000L, keluarTujuhHari(data, kini).last())
    }

    @Test
    fun csv_tidakJadiRumus() {
        val csv = keuanganKeCsv(listOf(CatatanUang(masuk = false, jumlah = 1L, kategori = "Makan", catatan = "=1+1")))
        assertEquals(true, csv.contains("\"'=1+1\""))
    }
}
