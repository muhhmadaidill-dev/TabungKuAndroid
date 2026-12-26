package id.tabungku.app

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
    val perluUpgrade: Boolean = false
)

/**
 * Hash PIN baru menggunakan PBKDF2-HMAC-SHA256 dengan salt acak.
 * Format tersimpan: pbkdf2_sha256$iterasi$salt_hex$hash_hex.
 */
fun hashPin(pin: String): String {
    val salt = ByteArray(PIN_SALT_BYTES).also { SecureRandom().nextBytes(it) }
    val hasil = turunkanKunciPin(pin.toByteArray(Charsets.UTF_8), salt, PIN_HASH_ITERATIONS)
    return listOf(PIN_HASH_PREFIX, PIN_HASH_ITERATIONS.toString(), salt.toHexPin(), hasil.toHexPin()).joinToString(separator = "$")
}

/**
 * Memverifikasi format PBKDF2 baru dan hash SHA-256 lama.
 * Hash lama tetap diterima sekali agar pengguna tidak kehilangan akses;
 * pemanggil harus menyimpan hash baru ketika perluUpgrade bernilai true.
 */
fun verifikasiPin(pin: String, hashTersimpan: String): HasilVerifikasiPin {
    if (hashTersimpan.startsWith("$PIN_HASH_PREFIX\$")) {
        val bagian = hashTersimpan.split('
