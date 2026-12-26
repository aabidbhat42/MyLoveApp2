package com.example.myloveapp.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class CyclePinGuardTest {
    private var clock = 1_000_000L
    private val guard = CyclePinGuard(now = { clock }, iterations = 1_000, newSalt = { ByteArray(16) { 7 } })

    @Test
    fun wrongAttemptsLockAndDoNotUnlockEarly() {
        val record = guard.createRecord("1234")
        var failures = 0
        var lockedUntil = 0L
        repeat(4) {
            val status = guard.verify("0000", record, failures, lockedUntil)
            assertFalse(status.unlocked)
            assertEquals("PIN did not match.", status.message)
            failures = status.failures
            lockedUntil = status.lockedUntilEpochMillis
        }
        val locked = guard.verify("0000", record, failures, lockedUntil)
        assertFalse(locked.unlocked)
        assertTrue(locked.message!!.startsWith("Too many attempts"))
        clock = locked.lockedUntilEpochMillis - 1
        val stillLocked = guard.verify("1234", record, locked.failures, locked.lockedUntilEpochMillis)
        assertFalse(stillLocked.unlocked)
        clock = locked.lockedUntilEpochMillis
        val unlocked = guard.verify("1234", record, locked.failures, locked.lockedUntilEpochMillis)
        assertTrue(unlocked.unlocked)
        assertNull(unlocked.message)
        assertEquals(0, unlocked.failures)
    }

    @Test
    fun legacyFastHashIsAcceptedOnceAndReplaced() {
        val legacy = MessageDigest.getInstance("SHA-256").digest("1234".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val status = guard.verify("1234", legacy, 0, 0L)
        assertTrue(status.unlocked)
        assertTrue(status.record!!.startsWith("pbkdf2$"))
        assertFalse(guard.verify("9999", status.record, 0, 0L).unlocked)
    }

    @Test
    fun storedRecordDoesNotContainThePin() {
        val record = guard.createRecord("123456")
        assertTrue(record.startsWith("pbkdf2$"))
        assertFalse(record.split('$').drop(1).any { it == "123456" })
    }
}
