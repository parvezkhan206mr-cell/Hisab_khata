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
    fun `salted sha256 pin hashing verifies correctly and rejects wrong pins`() {
        val salt1 = SecurityLockManager.generateSaltBase64()
        val salt2 = SecurityLockManager.generateSaltBase64()
        assertNotEquals(salt1, salt2)

        val hash1 = SecurityLockManager.hashPin("4829", salt1)
        val hash2 = SecurityLockManager.hashPin("4829", salt2)
        assertNotEquals(hash1, hash2)
        assertNotEquals("4829", hash1)

        assertTrue(SecurityLockManager.verifyPin("4829", hash1, salt1))
        assertFalse(SecurityLockManager.verifyPin("4828", hash1, salt1))
        assertFalse(SecurityLockManager.verifyPin("4829", hash1, salt2))
        assertFalse(SecurityLockManager.verifyPin("4829", "", salt1))
    }
}
