package com.example.myloveapp.services

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream

class BackupEncryptionTest {
    @Test
    fun aesGcmRoundTripPreservesBackupBytes() {
        val passphrase = "correct-horse-battery-staple"
        val salt = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (it + 16).toByte() }
        val header = BackupEncryption.createHeader(
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm()
        )
        val original = "MyLoveApp private backup payload".toByteArray()

        val encrypted = ByteArrayOutputStream()
        val encryptor = BackupEncryption.createCipher(
            passphrase,
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm(),
            Cipher.ENCRYPT_MODE,
            header
        )
        CipherOutputStream(encrypted, encryptor).use { it.write(original) }

        val decryptor = BackupEncryption.createCipher(
            passphrase,
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm(),
            Cipher.DECRYPT_MODE,
            header
        )
        val restored = CipherInputStream(
            ByteArrayInputStream(encrypted.toByteArray()),
            decryptor
        ).use { it.readBytes() }

        assertArrayEquals(original, restored)
    }

    @Test
    fun authenticatedHeaderCannotBeChanged() {
        val passphrase = "correct-horse-battery-staple"
        val salt = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (it + 16).toByte() }
        val header = BackupEncryption.createHeader(
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm()
        )
        val encrypted = ByteArrayOutputStream()
        val encryptor = BackupEncryption.createCipher(
            passphrase,
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm(),
            Cipher.ENCRYPT_MODE,
            header
        )
        CipherOutputStream(encrypted, encryptor).use { it.write(byteArrayOf(1, 2, 3)) }

        val alteredHeader = header.clone().apply { this[0] = (this[0].toInt() xor 1).toByte() }
        val decryptor = BackupEncryption.createCipher(
            passphrase,
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm(),
            Cipher.DECRYPT_MODE,
            alteredHeader
        )

        val failedAuthentication = runCatching {
            CipherInputStream(
                ByteArrayInputStream(encrypted.toByteArray()),
                decryptor
            ).use { it.readBytes() }
        }.isFailure

        assertTrue(failedAuthentication)
    }
}
