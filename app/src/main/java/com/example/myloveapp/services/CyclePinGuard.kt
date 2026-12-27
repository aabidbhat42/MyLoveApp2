package com.example.myloveapp.services

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PinStatus(
    val unlocked: Boolean,
    val record: String?,
    val failures: Int,
    val lockedUntilEpochMillis: Long,
    val message: String?
)

/**
 * PIN check for the cycle screens only. A short PIN cannot encrypt the database,
 * so this stores a salted slow hash plus a lockout. It does not protect the rows.
 */
class CyclePinGuard(
    private val now: () -> Long = { System.currentTimeMillis() },
    private val iterations: Int = 120_000,
    private val newSalt: () -> ByteArray = {
        ByteArray(16).also { SecureRandom().nextBytes(it) }
    }
) {
    fun createRecord(pin: String): String {
        require(pin.length in 4..6 && pin.all { it.isDigit() })
        val salt = newSalt()
        val hash = pbkdf2(pin, salt, iterations)
        return "pbkdf2$$iterations$${salt.toHex()}$${hash.toHex()}"
    }

    fun verify(
        pin: String,
        record: String?,
        failures: Int,
        lockedUntilEpochMillis: Long
    ): PinStatus {
        val current = now()
        if (record.isNullOrBlank()) {
            return PinStatus(false, null, failures, lockedUntilEpochMillis, "No PIN is set.")
        }
        if (lockedUntilEpochMillis > current) {
            val seconds = ((lockedUntilEpochMillis - current) / 1000).coerceAtLeast(1)
            return PinStatus(
                unlocked = false,
                record = record,
                failures = failures,
                lockedUntilEpochMillis = lockedUntilEpochMillis,
                message = "Too many attempts. Try again in $seconds seconds."
            )
        }
        val matched = matches(pin, record)
        if (!matched) {
            val nextFailures = failures + 1
            val lockMs = lockoutMillis(nextFailures)
            val lockedUntil = if (lockMs == 0L) 0L else current + lockMs
            val message = if (lockMs == 0L) {
                "PIN did not match."
            } else {
                "Too many attempts. Try again in ${lockMs / 1000} seconds."
            }
            return PinStatus(false, record, nextFailures, lockedUntil, message)
        }
        val upgraded = if (record.startsWith("pbkdf2$")) record else createRecord(pin)
        return PinStatus(true, upgraded, 0, 0L, null)
    }

    private fun matches(pin: String, record: String): Boolean {
        if (record.startsWith("pbkdf2$")) {
            val parts = record.split('$')
            if (parts.size != 4) return false
            val rounds = parts[1].toIntOrNull() ?: return false
            if (rounds !in 1..2_000_000) return false
            val salt = parts[2].fromHex() ?: return false
            val expected = parts[3].fromHex() ?: return false
            val actual = pbkdf2(pin, salt, rounds)
            return MessageDigest.isEqual(expected, actual)
        }
        val legacy = sha256(pin)
        return MessageDigest.isEqual(legacy.toByteArray(), record.toByteArray())
    }

    private fun lockoutMillis(failures: Int): Long = when {
        failures < 5 -> 0L
        failures < 8 -> 30_000L
        failures < 12 -> 5 * 60_000L
        else -> 15 * 60_000L
    }

    private fun pbkdf2(pin: String, salt: ByteArray, rounds: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, rounds, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun sha256(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray())
        return digest.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray? {
        if (length % 2 != 0 || any { it !in '0'..'9' && it !in 'a'..'f' }) return null
        return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
