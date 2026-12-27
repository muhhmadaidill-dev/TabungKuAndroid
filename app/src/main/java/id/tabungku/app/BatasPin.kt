package id.tabungku.app

private const val BEBAS_SALAH = 5
private const val JEDA_MAKS_MS = 15 * 60_000L

/** Jeda setelah [gagal] kali salah berturut-turut: 30 detik lalu berlipat, paling lama 15 menit. */
fun jedaPinMs(gagal: Int): Long =
    if (gagal < BEBAS_SALAH) 0L
    else (30_000L shl (gagal - BEBAS_SALAH).coerceAtMost(5)).coerceAtMost(JEDA_MAKS_MS)
