package com.example.data

import android.os.Build
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Versioned PIN derivation; legacy verifiers are accepted only for migration. */
object SecurityLockManager {
    fun isValidPinFormat(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it in '0'..'9' }

    fun generateSaltBase64(): String =
        Base64.encodeToString(ByteArray(16).also { SecureRandom().nextBytes(it) }, Base64.NO_WRAP)

    fun hashPin(pin: String, saltBase64: String): String {
        val algorithm = if (Build.VERSION.SDK_INT >= 26) "sha256" else "sha1"
        return "v2:$algorithm:" + derive(pin, saltBase64, algorithm)
    }

    private fun derive(pin: String, salt: String, algorithm: String): String {
        val (name, iterations) = when (algorithm) {
            "sha256" -> "PBKDF2WithHmacSHA256" to 600_000
            "sha1" -> "PBKDF2WithHmacSHA1" to 1_300_000
            else -> error("Unknown PIN verifier")
        }
        val spec = PBEKeySpec(pin.toCharArray(), Base64.decode(salt, Base64.NO_WRAP), iterations, 256)
        return try {
            Base64.encodeToString(SecretKeyFactory.getInstance(name).generateSecret(spec).encoded, Base64.NO_WRAP)
        } finally {
            spec.clearPassword()
        }
    }

    private fun legacyHash(pin: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        var current = digest.digest(pin.toByteArray(Charsets.UTF_8))
        repeat(4999) {
            digest.update(salt)
            current = digest.digest(current)
        }
        return Base64.encodeToString(current, Base64.NO_WRAP)
    }

    fun verifyPin(candidatePin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (!isValidPinFormat(candidatePin) || storedHashBase64.isBlank() || storedSaltBase64.isBlank()) return false
        return try {
            val parts = storedHashBase64.split(":")
            val computed = if (parts.size == 1) legacyHash(candidatePin, storedSaltBase64)
                else if (parts.size == 3 && parts[0] == "v2") "v2:${parts[1]}:" + derive(candidatePin, storedSaltBase64, parts[1])
                else return false
            MessageDigest.isEqual(computed.toByteArray(Charsets.UTF_8), storedHashBase64.toByteArray(Charsets.UTF_8))
        } catch (_: Exception) { false }
    }

    /** No delay for the first four failures, then exponentially increasing delays capped at one hour. */
    fun retryDelayMillis(failures: Int): Long =
        if (failures < 5) 0 else (30_000L shl (failures - 5).coerceIn(0, 7)).coerceAtMost(3_600_000L)
}
