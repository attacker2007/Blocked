package com.blocked.app.data.repository

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

data class PinHashResult(
    val hashBase64: String,
    val saltBase64: String,
)

/**
 * Pure JVM PBKDF2WithHmacSHA256 PIN hasher/verifier for opt-in parental-control mode.
 * Constant-time comparison prevents timing side-channels.
 */
@Singleton
class ParentalAuthManager @Inject constructor() {

    private val random = SecureRandom()

    fun hashPin(pin: String): PinHashResult {
        require(pin.length in 4..12 && pin.all { it.isDigit() }) {
            "PIN must be 4 to 12 digits"
        }
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val hash = deriveKey(pin, salt)
        return PinHashResult(
            hashBase64 = Base64.getEncoder().encodeToString(hash),
            saltBase64 = Base64.getEncoder().encodeToString(salt),
        )
    }

    fun verifyPin(pin: String, expectedHashBase64: String, saltBase64: String): Boolean {
        if (pin.isEmpty() || expectedHashBase64.isEmpty() || saltBase64.isEmpty()) return false
        return runCatching {
            val salt = Base64.getDecoder().decode(saltBase64)
            val expected = Base64.getDecoder().decode(expectedHashBase64)
            val actual = deriveKey(pin, salt)
            MessageDigest.isEqual(actual, expected)
        }.getOrDefault(false)
    }

    fun generateDeviceCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(8) { index ->
                if (index == 4) append('-')
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        private const val SALT_BYTES = 16
        private const val ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
    }
}
