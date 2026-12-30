package ma.assas.core.security

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** A parent PIN as stored on disk: never the digits themselves. */
@Serializable
data class PinRecord(val salt: String, val hash: String, val iterations: Int)

object Pin {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 6
    private const val ITERATIONS = 60_000
    private const val KEY_BITS = 256

    fun isValidFormat(pin: String): Boolean =
        pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    fun create(pin: String, random: SecureRandom = SecureRandom()): PinRecord {
        require(isValidFormat(pin)) { "PIN must be $MIN_LENGTH to $MAX_LENGTH digits" }
        val salt = ByteArray(16).also(random::nextBytes)
        return PinRecord(
            salt = Base64.getEncoder().encodeToString(salt),
            hash = Base64.getEncoder().encodeToString(derive(pin, salt, ITERATIONS)),
            iterations = ITERATIONS,
        )
    }

    fun matches(pin: String, record: PinRecord): Boolean {
        if (!isValidFormat(pin)) return false
        val salt = Base64.getDecoder().decode(record.salt)
        val expected = Base64.getDecoder().decode(record.hash)
        return MessageDigest.isEqual(derive(pin, salt, record.iterations), expected)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Slows down guessing: after [FREE_TRIES] wrong PINs in a row the pad locks,
 * and each further miss doubles the wait, up to [MAX_LOCK_MS].
 */
object PinLockout {
    const val FREE_TRIES = 5
    const val BASE_LOCK_MS = 30_000L
    const val MAX_LOCK_MS = 15 * 60_000L

    fun lockDurationMs(failures: Int): Long {
        if (failures < FREE_TRIES) return 0
        val doublings = (failures - FREE_TRIES).coerceAtMost(10)
        return (BASE_LOCK_MS shl doublings).coerceAtMost(MAX_LOCK_MS)
    }
}
