package com.example.data

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Cryptographic helper for optional app PIN lock.
 * Stores only a random 16-byte salt and SHA-256 digest — never a plaintext PIN.
 */
object SecurityLockManager {
    private const val SALT_BYTES = 16
    private const val MIN_PIN_LENGTH = 4
    private const val MAX_PIN_LENGTH = 6
    private const val HASH_ITERATIONS = 5000

    fun isValidPinFormat(pin: String): Boolean =
        pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

    fun generateSaltBase64(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        var current = digest.digest(pin.toByteArray(Charsets.UTF_8))
        repeat(HASH_ITERATIONS - 1) {
            digest.reset()
            digest.update(salt)
            current = digest.digest(current)
        }
        return Base64.encodeToString(current, Base64.NO_WRAP)
    }

    fun verifyPin(candidatePin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (storedHashBase64.isBlank() || storedSaltBase64.isBlank()) return false
        if (!isValidPinFormat(candidatePin)) return false
        val computed = hashPin(candidatePin, storedSaltBase64)
        return constantTimeEquals(computed, storedHashBase64)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        val ab = a.toByteArray(Charsets.UTF_8)
        val bb = b.toByteArray(Charsets.UTF_8)
        if (ab.size != bb.size) return false
        var diff = 0
        for (i in ab.indices) {
            diff = diff or (ab[i].toInt() xor bb[i].toInt())
        }
        return diff == 0
    }
}
