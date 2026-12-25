package com.example

import com.example.data.SecurityLockManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PinSecurityTest {

    @Test
    fun `pin format validation enforces 4 to 6 digits`() {
        assertTrue(SecurityLockManager.isValidPinFormat("1234"))
        assertTrue(SecurityLockManager.isValidPinFormat("123456"))
        assertFalse(SecurityLockManager.isValidPinFormat("123"))
        assertFalse(SecurityLockManager.isValidPinFormat("1234567"))
        assertFalse(SecurityLockManager.isValidPinFormat("12ab"))
        assertFalse(SecurityLockManager.isValidPinFormat(""))
    }

    @Test
    fun `versioned PBKDF2 PIN hashing verifies correctly and rejects wrong pins`() {
        val salt1 = SecurityLockManager.generateSaltBase64()
        val salt2 = SecurityLockManager.generateSaltBase64()
        assertNotEquals(salt1, salt2)

        val hash1 = SecurityLockManager.hashPin("4829", salt1)
        val hash2 = SecurityLockManager.hashPin("4829", salt2)
        assertNotEquals(hash1, hash2)
        assertTrue(hash1.startsWith("v2:sha256:"))
        assertNotEquals("4829", hash1)

        assertTrue(SecurityLockManager.verifyPin("4829", hash1, salt1))
        assertFalse(SecurityLockManager.verifyPin("4828", hash1, salt1))
        assertFalse(SecurityLockManager.verifyPin("4829", hash1, salt2))
        assertFalse(SecurityLockManager.verifyPin("4829", "", salt1))
    }
    @Test
    fun `legacy PIN remains verifiable before migration`() {
        val salt = "AAECAwQFBgcICQoLDA0ODw=="
        val hash = "WPV5VmlqXpwAkSgQVK0rwPs8PVassSfUDfGlpNj1Fbk="
        assertTrue(SecurityLockManager.verifyPin("4829", hash, salt))
        assertFalse(SecurityLockManager.verifyPin("4828", hash, salt))
        assertFalse(SecurityLockManager.verifyPin("4829", "enc:v1:invalid", salt))
    }

    @Test
    fun `PIN rate limit increases and is capped`() {
        org.junit.Assert.assertEquals(0L, SecurityLockManager.retryDelayMillis(4))
        org.junit.Assert.assertEquals(30_000L, SecurityLockManager.retryDelayMillis(5))
        org.junit.Assert.assertEquals(60_000L, SecurityLockManager.retryDelayMillis(6))
        org.junit.Assert.assertEquals(3_600_000L, SecurityLockManager.retryDelayMillis(100))
    }
}
