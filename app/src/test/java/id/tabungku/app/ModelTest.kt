package id.tabungku.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class ModelTest {

    @Test
    fun hitungSaldo_ignoresTransfers() {
        val list = listOf(
            Transaksi(id = "1", judul = "Tambah", jumlah = 100_000L),
            Transaksi(id = "2", judul = "Ambil", jumlah = 25_000L),
            Transaksi(id = "3", judul = "Ambil", jumlah = 50_000L, isTransfer = true, targetId = "a"),
            Transaksi(id = "4", judul = "Tambah", jumlah = 50_000L, isTransfer = true, targetId = "b")
        )
        assertEquals(75_000L, hitungSaldo(list))
    }

    @Test
    fun terkumpulUntukTarget_includesTransfers() {
        val list = listOf(
            Transaksi(id = "1", judul = "Tambah", jumlah = 100_000L, targetId = "hp"),
            Transaksi(id = "2", judul = "Ambil", jumlah = 30_000L, targetId = "hp", isTransfer = true),
            Transaksi(id = "3", judul = "Tambah", jumlah = 30_000L, targetId = "liburan", isTransfer = true)
        )
        assertEquals(70_000L, terkumpulUntukTarget(list, "hp"))
        assertEquals(30_000L, terkumpulUntukTarget(list, "liburan"))
    }

    @Test
    fun saldoPerDompet_tracksEachWallet() {
        val list = listOf(
            Transaksi(id = "1", judul = "Tambah", jumlah = 500_000L, dompetId = "bca"),
            Transaksi(id = "2", judul = "Ambil", jumlah = 50_000L, dompetId = "bca"),
            Transaksi(id = "3", judul = "Tambah", jumlah = 100_000L, dompetId = "gopay")
        )
        val map = saldoPerDompet(list)
        assertEquals(450_000L, map["bca"])
        assertEquals(100_000L, map["gopay"])
        assertEquals(0L, map["tunai"])
    }

    @Test
    fun hitungSimulasiTarget_calculatesRates() {
        val hasil = hitungSimulasiTarget(nominalTarget = 6_000_000L, terkumpul = 0L, durasiHari = 30)
        assertEquals(6_000_000L, hasil.sisa)
        assertEquals(200_000L, hasil.perHari)
        assertTrue(hasil.perMinggu > hasil.perHari)
        assertEquals(6_000_000L, hasil.perBulan)
    }

    @Test
    fun eksporImporJsonLengkap_roundTripPreservesDataAndSettings() {
        val targets = listOf(TargetTabungan(id = "t1", nama = "Laptop", nominal = 10_000_000L, emoji = "💻"))
        val riwayat = listOf(
            Transaksi(id = "r1", judul = "Tambah", jumlah = 250_000L, kategori = "Gaji", targetId = "t1", dompetId = "bca")
        )
        val pengaturan = PengaturanApp(
            tema = "Midnight",
            namaPanggilan = "Aidil",
            budgetBulanan = 500_000L,
            dompetKustom = listOf(DompetItem("mandiri", "Mandiri", "🏛️")),
            templateTransaksi = listOf(TemplateTransaksi(id = "tpl1", nama = "Pagi", judul = "Tambah", jumlah = 20_000L)),
            tantanganList = listOf(TantanganNabung(id = "c1", nama = "30 Hari", jenis = "30_HARI", nominalPerItem = 10_000L, totalItem = 30, itemSelesai = setOf(1, 2)))
        )

        val json = eksporJson(riwayat, targets, pengaturan)
        val restored = imporJsonLengkap(json)

        assertEquals(1, restored.riwayat.size)
        assertEquals("bca", restored.riwayat.first().dompetId)
        assertEquals(1, restored.targets.size)
        assertNotNull(restored.pengaturan)
        assertEquals("Midnight", restored.pengaturan!!.tema)
        assertEquals("Aidil", restored.pengaturan!!.namaPanggilan)
        assertEquals(1, restored.pengaturan!!.dompetKustom.size)
        assertEquals(1, restored.pengaturan!!.templateTransaksi.size)
        assertEquals(setOf(1, 2), restored.pengaturan!!.tantanganList.first().itemSelesai)
    }

    @Test
    fun gabungData_deduplicatesById() {
        val lamaR = listOf(Transaksi(id = "a", judul = "Tambah", jumlah = 10_000L, waktu = 100L))
        val baruR = listOf(
            Transaksi(id = "a", judul = "Tambah", jumlah = 10_000L, waktu = 100L),
            Transaksi(id = "b", judul = "Tambah", jumlah = 20_000L, waktu = 200L)
        )
        val (gabungR, _) = gabungData(lamaR, emptyList(), baruR, emptyList())
        assertEquals(2, gabungR.size)
        assertEquals("b", gabungR.first().id)
    }

    @Test
    fun eksporImporCsv_roundTrip() {
        val targets = listOf(TargetTabungan(id = "t1", nama = "Liburan", nominal = 2_000_000L))
        val riwayat = listOf(
            Transaksi(id = "r1", judul = "Tambah", jumlah = 150_000L, kategori = "Bonus", targetId = "t1", dompetId = "gopay", catatan = "THR, cair")
        )
        val csv = eksporCsv(riwayat, targets)
        val imported = imporCsv(csv, targets)
        assertEquals(1, imported.size)
        assertEquals(150_000L, imported.first().jumlah)
        assertEquals("gopay", imported.first().dompetId)
        assertEquals("t1", imported.first().targetId)
        assertEquals("THR, cair", imported.first().catatan)
    }

    @Test
    fun tantanganNabung_52Minggu_totalBenar() {
        val c = TantanganNabung(id = "c", nama = "52 Minggu", jenis = "52_MINGGU", nominalPerItem = 10_000L, totalItem = 4, itemSelesai = setOf(1, 3))
        assertEquals(100_000L, c.totalTarget) // 10k + 20k + 30k + 40k
        assertEquals(40_000L, c.totalTerkumpul) // 10k + 30k
    }
    @Test
    fun hashPin_usesSaltedPbkdf2AndVerifiesCorrectly() {
        val first = hashPin("1234")
        val second = hashPin("1234")

        assertTrue(first.startsWith("pbkdf2_sha256$"))
        assertTrue(first != second)
        assertTrue(verifikasiPin("1234", first).valid)
        assertTrue(!verifikasiPin("9999", first).valid)
    }

    @Test
    fun verifikasiPin_acceptsLegacyHashAndRequestsUpgrade() {
        val legacy = MessageDigest.getInstance("SHA-256")
            .digest("tabungku:1234".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        val result = verifikasiPin("1234", legacy)
        assertTrue(result.valid)
        assertTrue(result.perluUpgrade)
        assertTrue(!verifikasiPin("9999", legacy).valid)
    }

    @Test
    fun verifikasiPin_rejectsMalformedPbkdf2Hash() {
        assertTrue(!verifikasiPin("1234", "pbkdf2_sha256$999999999$00$00").valid)
        assertTrue(!verifikasiPin("1234", "pbkdf2_sha256\\$120000\\$not-hex\\$00").valid)
    }

}
