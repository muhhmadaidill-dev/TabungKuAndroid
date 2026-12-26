package id.tabungku.app

import java.util.UUID

/**
 * Model domain untuk fitur lanjutan v4.2.
 * Seluruh nominal disimpan sebagai Long (rupiah), tanggal sebagai epoch millis.
 */
enum class JenisAgenda { PEMASUKAN, PENGELUARAN, TAGIHAN, PENGINGAT }

data class AgendaKeuangan(
    val id: String = UUID.randomUUID().toString(),
    val judul: String,
    val jenis: JenisAgenda,
    val nominal: Long = 0L,
    val waktu: Long,
    val catatan: String = "",
    val selesai: Boolean = false
) {
    init {
        require(judul.isNotBlank()) { "Judul agenda tidak boleh kosong." }
        require(nominal >= 0L) { "Nominal tidak boleh negatif." }
    }
}

enum class JenisUtang { UTANG, PIUTANG }
enum class StatusPembayaran { BELUM_DIBAYAR, SEBAGIAN, LUNAS }

data class CatatanUtang(
    val id: String = UUID.randomUUID().toString(),
    val namaPihak: String,
    val jenis: JenisUtang,
    val nominalAwal: Long,
    val sudahDibayar: Long = 0L,
    val jatuhTempo: Long? = null,
    val catatan: String = ""
) {
    init {
        require(namaPihak.isNotBlank()) { "Nama pihak tidak boleh kosong." }
        require(nominalAwal > 0L) { "Nominal harus lebih dari nol." }
        require(sudahDibayar in 0L..nominalAwal) { "Pembayaran di luar rentang nominal." }
    }

    val sisa: Long get() = nominalAwal - sudahDibayar
    val status: StatusPembayaran get() = when {
        sisa == 0L -> StatusPembayaran.LUNAS
        sudahDibayar > 0L -> StatusPembayaran.SEBAGIAN
        else -> StatusPembayaran.BELUM_DIBAYAR
    }
}

enum class KartuBeranda {
    SALDO, RINGKASAN, ANGGARAN, TARGET, TRANSAKSI_TERBARU, ANALISIS
}

data class KonfigurasiDashboard(
    val urutanKartu: List<KartuBeranda> = KartuBeranda.entries.toList(),
    val kartuTersembunyi: Set<KartuBeranda> = emptySet()
) {
    /** Menghapus duplikat dan kartu tersembunyi dari urutan tampilan. */
    val kartuAktif: List<KartuBeranda>
        get() = urutanKartu.distinct().filterNot { it in kartuTersembunyi }
}

enum class TingkatInsight { INFO, PERHATIAN, POSITIF }

data class InsightKeuangan(
    val judul: String,
    val pesan: String,
    val tingkat: TingkatInsight
)

/**
 * Analisis lokal deterministik. Tidak mengirim data transaksi ke server.
 * Dipanggil dengan transaksi pada periode yang sama agar perbandingan adil.
 */
fun buatInsightKeuangan(
    transaksi: List<Transaksi>,
    budgetBulanan: Long,
    sekarang: Long = System.currentTimeMillis()
): List<InsightKeuangan> {
    val kalender = java.util.Calendar.getInstance().apply { timeInMillis = sekarang }
    val awalBulan = (kalender.clone() as java.util.Calendar).apply {
        set(java.util.Calendar.DAY_OF_MONTH, 1)
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val bulanIni = transaksi.filter { it.waktu in awalBulan..sekarang && !it.isTransfer }
    val masuk = bulanIni.filter { it.judul == "Tambah" }.sumOf { it.jumlah }
    val keluar = bulanIni.filter { it.judul == "Ambil" }.sumOf { it.jumlah }
    val hasil = mutableListOf<InsightKeuangan>()

    if (keluar > 0L && masuk > 0L && keluar > masuk) {
        hasil += InsightKeuangan(
            "Pengeluaran melebihi pemasukan",
            "Pengeluaran bulan ini lebih besar daripada pemasukan. Periksa kembali transaksi dan kebutuhan yang bisa ditunda.",
            TingkatInsight.PERHATIAN
        )
    }
    if (budgetBulanan > 0L) {
        val persen = (keluar.toDouble() / budgetBulanan.toDouble() * 100.0).toInt()
        when {
            persen >= 100 -> hasil += InsightKeuangan(
                "Anggaran terlampaui",
                "Pengeluaran sudah mencapai atau melewati anggaran bulanan.",
                TingkatInsight.PERHATIAN
            )
            persen >= 80 -> hasil += InsightKeuangan(
                "Anggaran hampir habis",
                "Sekitar $persen% anggaran bulanan telah digunakan.",
                TingkatInsight.PERHATIAN
            )
        }
    }
    if (masuk > keluar && masuk > 0L) {
        hasil += InsightKeuangan(
            "Arus kas positif",
            "Pemasukan bulan ini masih lebih besar daripada pengeluaran.",
            TingkatInsight.POSITIF
        )
    }
    if (hasil.isEmpty()) {
        hasil += InsightKeuangan(
            "Catatan keuangan",
            "Terus catat pemasukan dan pengeluaran agar analisis berikutnya lebih akurat.",
            TingkatInsight.INFO
        )
    }
    return hasil
}
