package id.tabungku.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

class CadanganTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun fotoIkutDipulihkan() {
        val asal = tmp.newFolder("asal")
        File(asal, "struk").mkdirs()
        File(asal, "struk/a.jpg").writeBytes(byteArrayOf(1, 2, 3))
        val keluaran = ByteArrayOutputStream()
        tulisArsip(keluaran, "{\"riwayat\":[]}", asal)

        val tujuan = tmp.newFolder("tujuan")
        val json = bacaArsip(keluaran.toByteArray().inputStream(), tujuan)
        assertEquals("{\"riwayat\":[]}", json)
        assertArrayEquals(byteArrayOf(1, 2, 3), File(tujuan, "struk/a.jpg").readBytes())
    }

    @Test fun jsonLamaTetapTerbaca() {
        val json = bacaArsip("{}".byteInputStream(), tmp.newFolder("lama"))
        assertEquals("{}", json)
    }

    @Test fun jedaPinBertambah() {
        assertEquals(0L, jedaPinMs(4))
        assertEquals(30_000L, jedaPinMs(5))
        assertEquals(60_000L, jedaPinMs(6))
        assertEquals(15 * 60_000L, jedaPinMs(100))
    }
}
