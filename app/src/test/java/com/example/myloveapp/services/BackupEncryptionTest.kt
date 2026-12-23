package com.example.myloveapp.services

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import javax.crypto.Cipher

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
        val encryptedUpdate = encryptor.update(original)
        if (encryptedUpdate != null) encrypted.write(encryptedUpdate)
        val encryptedFinal = encryptor.doFinal()
        if (encryptedFinal != null) encrypted.write(encryptedFinal)

        val decryptor = BackupEncryption.createCipher(
            passphrase,
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm(),
            Cipher.DECRYPT_MODE,
            header
        )
        val restored = ByteArrayOutputStream()
        val decryptedUpdate = decryptor.update(encrypted.toByteArray())
        if (decryptedUpdate != null) restored.write(decryptedUpdate)
        val decryptedFinal = decryptor.doFinal()
        if (decryptedFinal != null) restored.write(decryptedFinal)

        assertArrayEquals(original, restored.toByteArray())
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
        val encryptedUpdate = encryptor.update(byteArrayOf(1, 2, 3))
        if (encryptedUpdate != null) encrypted.write(encryptedUpdate)
        val encryptedFinal = encryptor.doFinal()
        if (encryptedFinal != null) encrypted.write(encryptedFinal)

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

        val ciphertext = encrypted.toByteArray()
        decryptor.update(ciphertext)
        val failedAuthentication = runCatching { decryptor.doFinal() }.isFailure

        assertTrue(failedAuthentication)
    }
}
