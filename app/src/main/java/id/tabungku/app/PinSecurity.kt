package id.tabungku.app

import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val PIN_HASH_PREFIX = "pbkdf2_sha256"
private const val PIN_HASH_ITERATIONS = 120_000
private const val PIN_HASH_BYTES = 32
private const val PIN_SALT_BYTES = 16

data class HasilVerifikasiPin(
    val valid: Boolean,
    val perluUpgrade: Boolean = false,
    val jedaTersisaMs: Long = 0L
)

/**
 * Hash PIN baru dengan PBKDF2-HMAC-SHA256 dan salt acak.
 * Format: pbkdf2_sha256$iterasi$salt_hex$hash_hex.
 */
fun hashPin(pin: String): String {
    val salt = ByteArray(PIN_SALT_BYTES).also { SecureRandom().nextBytes(it) }
    val derived = turunkanKunciPin(pin.toByteArray(Charsets.UTF_8), salt, PIN_HASH_ITERATIONS)
    return listOf(
        PIN_HASH_PREFIX,
        PIN_HASH_ITERATIONS.toString(),
        salt.toHexPin(),
        derived.toHexPin()
    ).joinToString(separator = "$")
}

/**
 * Memverifikasi hash baru dan hash SHA-256 lama.
 * Hash lama tetap diterima agar pengguna tidak kehilangan akses, lalu
 * pemanggil menyimpan hash PBKDF2 baru saat perluUpgrade bernilai true.
 */
fun verifikasiPin(pin: String, hashTersimpan: String): HasilVerifikasiPin {
    if (hashTersimpan.startsWith("$PIN_HASH_PREFIX\$")) {
        val bagian = hashTersimpan.split(36.toChar())
        if (bagian.size != 4) return HasilVerifikasiPin(false)

        val iterasi = bagian[1].toIntOrNull()?.takeIf { it in 10_000..500_000 }
            ?: return HasilVerifikasiPin(false)
        val salt = bagian[2].fromHexPin() ?: return HasilVerifikasiPin(false)
        val hashAsli = bagian[3].fromHexPin() ?: return HasilVerifikasiPin(false)
        if (salt.size !in 16..32 || hashAsli.size != PIN_HASH_BYTES) {
            return HasilVerifikasiPin(false)
        }

        val kandidat = turunkanKunciPin(pin.toByteArray(Charsets.UTF_8), salt, iterasi)
        return HasilVerifikasiPin(MessageDigest.isEqual(kandidat, hashAsli))
    }

    val kandidatLama = hashPinLegacy(pin).toByteArray(Charsets.US_ASCII)
    val hashLama = hashTersimpan.toByteArray(Charsets.US_ASCII)
    val cocok = hashLama.size == kandidatLama.size &&
        MessageDigest.isEqual(kandidatLama, hashLama)
    return HasilVerifikasiPin(valid = cocok, perluUpgrade = cocok)
}

private const val PIN_GAGAL_KEY = "pin_gagal"
private const val PIN_KUNCI_SAMPAI_KEY = "pin_kunci_sampai"
private const val PIN_BEBAS_SALAH = 5
private const val PIN_JEDA_MAKS_MS = 15 * 60_000L

/** Jeda bertambah setelah lima PIN salah dan dibatasi maksimal 15 menit. */
fun jedaPinMs(gagal: Int): Long =
    if (gagal < PIN_BEBAS_SALAH) 0L
    else (30_000L shl (gagal - PIN_BEBAS_SALAH).coerceAtMost(5)).coerceAtMost(PIN_JEDA_MAKS_MS)

/** Memeriksa batas percobaan yang tersimpan agar tutup/buka aplikasi tidak meresetnya. */
fun verifikasiPinDenganBatas(
    pin: String,
    hashTersimpan: String,
    prefs: SharedPreferences,
    sekarang: Long = System.currentTimeMillis()
): HasilVerifikasiPin {
    val sisaJeda = prefs.getLong(PIN_KUNCI_SAMPAI_KEY, 0L) - sekarang
    if (sisaJeda > 0L) return HasilVerifikasiPin(valid = false, jedaTersisaMs = sisaJeda)

    val hasil = verifikasiPin(pin, hashTersimpan)
    if (hasil.valid) {
        prefs.edit()
            .putInt(PIN_GAGAL_KEY, 0)
            .putLong(PIN_KUNCI_SAMPAI_KEY, 0L)
            .apply()
        return hasil
    }

    val gagal = prefs.getInt(PIN_GAGAL_KEY, 0) + 1
    val jeda = jedaPinMs(gagal)
    prefs.edit()
        .putInt(PIN_GAGAL_KEY, gagal)
        .putLong(PIN_KUNCI_SAMPAI_KEY, sekarang + jeda)
        .apply()
    return HasilVerifikasiPin(valid = false, jedaTersisaMs = jeda)
}

fun pesanPinSalah(hasil: HasilVerifikasiPin, pesanBiasa: String): String =
    if (hasil.jedaTersisaMs > 0L) {
        "Terlalu banyak PIN salah. Coba lagi dalam ${(hasil.jedaTersisaMs + 999L) / 1_000L} detik."
    } else {
        pesanBiasa
    }

private fun hashPinLegacy(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(("tabungku:$pin").toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

/**
 * PBKDF2 RFC 8018, satu blok keluaran 256-bit (cukup untuk hash PIN).
 * Implementasi HMAC langsung menjaga kompatibilitas dengan minSdk 24.
 */
private fun turunkanKunciPin(password: ByteArray, salt: ByteArray, iterasi: Int): ByteArray {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(password, "HmacSHA256"))

    val blok = ByteArray(salt.size + 4)
    salt.copyInto(blok)
    blok[blok.lastIndex - 3] = 0
    blok[blok.lastIndex - 2] = 0
    blok[blok.lastIndex - 1] = 0
    blok[blok.lastIndex] = 1

    var u = mac.doFinal(blok)
    val hasil = u.copyOf()
    for (i in 2..iterasi) {
        val sebelumnya = u
        u = mac.doFinal(sebelumnya)
        sebelumnya.fill(0)
        for (j in hasil.indices) {
            hasil[j] = (hasil[j].toInt() xor u[j].toInt()).toByte()
        }
    }

    password.fill(0)
    u.fill(0)
    blok.fill(0)
    return hasil
}

private fun ByteArray.toHexPin(): String =
    joinToString("") { "%02x".format(it) }

private fun String.fromHexPin(): ByteArray? {
    if (length % 2 != 0 || any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
        return null
    }
    return runCatching {
        ByteArray(length / 2) { index ->
            substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }.getOrNull()
}
