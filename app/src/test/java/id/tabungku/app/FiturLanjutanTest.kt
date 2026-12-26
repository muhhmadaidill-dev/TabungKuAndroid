package id.tabungku.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FiturLanjutanTest {
    @Test
    fun statusUtangMengikutiPembayaran() {
        val belum = CatatanUtang(namaPihak = "A", jenis = JenisUtang.UTANG, nominalAwal = 100_000L)
        val sebagian = belum.copy(sudahDibayar = 40_000L)
        val lunas = belum.copy(sudahDibayar = 100_000L)

        assertEquals(StatusPembayaran.BELUM_DIBAYAR, belum.status)
        assertEquals(60_000L, sebagian.sisa)
        assertEquals(StatusPembayaran.SEBAGIAN, sebagian.status)
        assertEquals(StatusPembayaran.LUNAS, lunas.status)
    }

    @Test
    fun dashboardTidakMenampilkanKartuTersembunyiDanDuplikat() {
        val config = KonfigurasiDashboard(
            urutanKartu = listOf(KartuBeranda.SALDO, KartuBeranda.ANALISIS, KartuBeranda.SALDO),
            kartuTersembunyi = setOf(KartuBeranda.ANALISIS)
        )

        assertEquals(listOf(KartuBeranda.SALDO), config.kartuAktif)
    }

    @Test
    fun insightMengabaikanTransferDanMenghitungAnggaranBulanBerjalan() {
        val sekarang = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val transaksi = listOf(
            Transaksi(judul = "Tambah", jumlah = 500_000L, waktu = sekarang - 1_000L),
            Transaksi(judul = "Ambil", jumlah = 450_000L, waktu = sekarang - 500L),
            Transaksi(judul = "Ambil", jumlah = 900_000L, waktu = sekarang, isTransfer = true)
        )

        val insight = buatInsightKeuangan(transaksi, budgetBulanan = 500_000L, sekarang = sekarang)
        assertTrue(insight.any { it.judul == "Anggaran hampir habis" })
        assertTrue(insight.none { it.judul == "Pengeluaran melebihi pemasukan" })
    }
}
