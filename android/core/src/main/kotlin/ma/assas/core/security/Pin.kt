package ma.assas.core.security

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** A parent's secret as stored on disk: never the digits themselves. */
@Serializable
data class PinRecord(val salt: String, val hash: String, val iterations: Int) {

    fun matches(digits: String): Boolean {
        val expected = Base64.getDecoder().decode(hash)
        return MessageDigest.isEqual(derive(digits, Base64.getDecoder().decode(salt), iterations), expected)
    }

    companion object {
        private const val ITERATIONS = 60_000
        private const val KEY_BITS = 256

        fun of(digits: String, random: SecureRandom = SecureRandom()): PinRecord {
            val salt = ByteArray(16).also(random::nextBytes)
            return PinRecord(
                salt = Base64.getEncoder().encodeToString(salt),
                hash = Base64.getEncoder().encodeToString(derive(digits, salt, ITERATIONS)),
                iterations = ITERATIONS,
            )
        }

        private fun derive(digits: String, salt: ByteArray, iterations: Int): ByteArray {
            val spec = PBEKeySpec(digits.toCharArray(), salt, iterations, KEY_BITS)
            return try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }
    }
}

/** The code a parent chooses and types every time. */
object Pin {
    val LENGTHS = 4..6

    fun isValidFormat(pin: String): Boolean = pin.length in LENGTHS && pin.all { it in '0'..'9' }

    fun create(pin: String, random: SecureRandom = SecureRandom()): PinRecord {
        require(isValidFormat(pin)) { "PIN must be ${LENGTHS.first} to ${LENGTHS.last} digits" }
        return PinRecord.of(pin, random)
    }

    fun matches(pin: String, record: PinRecord): Boolean = isValidFormat(pin) && record.matches(pin)
}

/**
 * Digits the app makes up and shows once, for the day the code is forgotten. There is no account to reset
 * it from, and the guard also stands before the settings and the uninstaller: without this, a parent who
 * forgets is locked out of the phone's settings with the child.
 */
object RescueCode {
    const val LENGTH = 8

    fun create(random: SecureRandom = SecureRandom()): String =
        buildString { repeat(LENGTH) { append(random.nextInt(10)) } }

    fun matches(typed: String, record: PinRecord): Boolean = typed.length == LENGTH && record.matches(typed)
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
