package com.example.myloveapp.services

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
        CipherEncryptingOutputStream(encrypted, encryptor).use { output ->
            output.write(original)
        }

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
    fun backupHeaderCarriesLegacyAndCurrentFormatVersions() {
        val salt = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (it + 16).toByte() }
        fun headerVersion(version: Int): Int {
            val header = BackupEncryption.createHeader(
                salt,
                nonce,
                BackupEncryption.DEFAULT_ITERATIONS,
                BackupEncryption.preferredKdfAlgorithm(),
                version = version
            )
            return java.nio.ByteBuffer.wrap(header).getInt(BackupEncryption.MAGIC.size)
        }

        assertEquals(1, headerVersion(1))
        assertEquals(2, headerVersion(2))
        val defaultHeader = BackupEncryption.createHeader(
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            BackupEncryption.preferredKdfAlgorithm()
        )
        assertEquals(
            2,
            java.nio.ByteBuffer.wrap(defaultHeader).getInt(BackupEncryption.MAGIC.size)
        )
    }

    @Test
    fun versionOneHeaderRemainsUsableForExistingEncryptedBackups() {
        val passphrase = "correct-horse-battery-staple"
        val salt = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (it + 16).toByte() }
        val kdf = BackupEncryption.preferredKdfAlgorithm()
        val header = BackupEncryption.createHeader(
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            kdf,
            version = 1
        )
        val original = "legacy backup bytes".toByteArray()
        val encrypted = ByteArrayOutputStream()
        CipherEncryptingOutputStream(
            encrypted,
            BackupEncryption.createCipher(
                passphrase,
                salt,
                nonce,
                BackupEncryption.DEFAULT_ITERATIONS,
                kdf,
                Cipher.ENCRYPT_MODE,
                header
            )
        ).use { it.write(original) }

        val decryptor = BackupEncryption.createCipher(
            passphrase,
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            kdf,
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
    @Test
    fun limitedOutputStreamAllowsWritesUpToItsLimit() {
        val destination = ByteArrayOutputStream()
        val limited = LimitedOutputStream(destination, 5)
        limited.write(byteArrayOf(1, 2, 3))
        limited.write(4)
        limited.write(5)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), destination.toByteArray())
    }

    @Test
    fun limitedOutputStreamRejectsWriteThatWouldExceedItsLimit() {
        val destination = ByteArrayOutputStream()
        val limited = LimitedOutputStream(destination, 4)
        limited.write(byteArrayOf(1, 2, 3))
        val rejected = runCatching { limited.write(byteArrayOf(4, 5)) }.isFailure
        assertTrue(rejected)
        assertArrayEquals(byteArrayOf(1, 2, 3), destination.toByteArray())
    }

    @Test
    fun wrongPassphraseFailsAuthenticatedDecryption() {
        val salt = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (it + 16).toByte() }
        val kdf = BackupEncryption.preferredKdfAlgorithm()
        val header = BackupEncryption.createHeader(
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            kdf
        )
        val encrypted = ByteArrayOutputStream()
        val encryptor = BackupEncryption.createCipher(
            "correct-horse-battery-staple",
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            kdf,
            Cipher.ENCRYPT_MODE,
            header
        )
        CipherEncryptingOutputStream(encrypted, encryptor).use {
            it.write("private backup data".toByteArray())
        }

        val wrongPasswordCipher = BackupEncryption.createCipher(
            "different-password-phrase",
            salt,
            nonce,
            BackupEncryption.DEFAULT_ITERATIONS,
            kdf,
            Cipher.DECRYPT_MODE,
            header
        )
        wrongPasswordCipher.update(encrypted.toByteArray())

        assertTrue(runCatching { wrongPasswordCipher.doFinal() }.isFailure)
    }


    @Test
    fun backupPhotoDimensionsAcceptNormalImageSizes() {
        assertTrue(isValidBackupPhotoDimensions(4032, 3024))
        assertTrue(isValidBackupPhotoDimensions(1, 1))
    }

    @Test
    fun backupPhotoDimensionsRejectInvalidOrExtremeSizes() {
        org.junit.Assert.assertFalse(isValidBackupPhotoDimensions(0, 100))
        org.junit.Assert.assertFalse(isValidBackupPhotoDimensions(100, -1))
        org.junit.Assert.assertFalse(isValidBackupPhotoDimensions(30_001, 100))
    }

    @Test
    fun backupPhotoNameAcceptsSafeSinglePathSegments() {
        assertTrue(isSafeBackupPhotoName("photo_2026-12-23.jpg"))
        assertTrue(isSafeBackupPhotoName("memory-01.webp"))
    }

    @Test
    fun backupPhotoNameRejectsPathTraversalAndNestedPaths() {
        listOf(
            "../outside.jpg",
            "..",
            ".",
            "photos/nested.jpg",
            "folder\\outside.jpg",
            "/absolute.jpg",
            " spaced.jpg"
        ).forEach { name ->
            org.junit.Assert.assertFalse(
                "Expected unsafe photo name to be rejected: $name",
                isSafeBackupPhotoName(name)
            )
        }
    }
}

