package com.example.myloveapp.services

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.example.myloveapp.data.database.CycleDatabase
import com.example.myloveapp.data.models.*
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class LocalBackupSummary(
    val cycles: Int,
    val moods: Int,
    val symptoms: Int,
    val sleepEntries: Int,
    val photos: Int,
    val specialDates: Int,
    val missingPhotoFiles: Int = 0
)

/**
 * Backup photo names are deliberately restricted to a single safe path
 * segment. This prevents traversal and nested paths during ZIP extraction.
 */
internal fun isSafeBackupPhotoName(fileName: String): Boolean =
    fileName.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")) &&
        fileName != "." && fileName != ".."

/** Rejects corrupt/non-image files and extreme dimensions without decoding pixels. */
internal fun isValidBackupPhotoDimensions(width: Int, height: Int): Boolean =
    width in 1..30_000 && height in 1..30_000

private fun isValidBackupPhotoFile(file: File): Boolean {
    if (!file.isFile || file.length() !in 1..(100L * 1024L * 1024L)) return false
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    return isValidBackupPhotoDimensions(bounds.outWidth, bounds.outHeight)
}

/**
 * Exports the app's local records and private memory photos to a password-
 * protected AES-256-GCM archive. Restore validates and stages the complete
 * archive before replacing the current database and photo directory.
 */
class EncryptedLocalBackupService(
    context: Context,
    private val database: CycleDatabase,
    private val photoStorageService: PhotoStorageService
) {
    private val appContext = context.applicationContext
    private val gson = Gson()

    companion object {
        private const val TAG = "EncryptedLocalBackup"
        private const val FORMAT_VERSION = 2
        private const val MIN_PASSPHRASE_LENGTH = 12
        private const val MAX_KDF_ITERATIONS = 1_000_000
        private const val JSON_ENTRY = "backup.json"
        private const val MAX_BACKUP_BYTES = 600L * 1024L * 1024L
        private const val MAX_JSON_BYTES = 32L * 1024L * 1024L
        private const val MAX_PHOTO_BYTES = 100L * 1024L * 1024L
        private const val MAX_TOTAL_PHOTO_BYTES = 512L * 1024L * 1024L
        private const val MAX_PHOTOS = 1000
        private const val MAX_RECORDS_PER_TABLE = 100_000
    }

    private data class BackupPayload(
        val formatVersion: Int = FORMAT_VERSION,
        val exportedAtMillis: Long,
        val cycles: List<Cycle>,
        val moods: List<Mood>,
        val symptoms: List<Symptom>,
        val sleepEntries: List<SleepEntry>,
        val photos: List<PhotoMemory>,
        val specialDates: List<SpecialDate>
    )

    private data class ExtractedArchive(
        val payload: BackupPayload,
        val photoDirectory: File,
        val photoFileNames: Set<String>
    )

    private data class LocalDataSnapshot(
        val cycles: List<Cycle>,
        val moods: List<Mood>,
        val symptoms: List<Symptom>,
        val sleepEntries: List<SleepEntry>,
        val photos: List<PhotoMemory>,
        val specialDates: List<SpecialDate>
    )

    private data class RestoreJournal(val version: Int = 1)

    private val pendingRestoreDirectory: File
        get() = File(appContext.filesDir, "restore_pending")
    private val completedRestoreMarker: File
        get() = File(appContext.filesDir, "restore_committed")

    suspend fun exportToUri(uri: Uri, passphrase: String): LocalBackupSummary =
        withContext(Dispatchers.IO) {
            validatePassphrase(passphrase)

            // Read every table from one Room transaction so the archive is
            // a consistent snapshot even if the user edits records during export.
            val snapshot = database.withTransaction {
                LocalDataSnapshot(
                    cycles = database.cycleDao().getAllCyclesList(),
                    moods = database.moodDao().getAllMoodsForTraining(),
                    symptoms = database.symptomDao().getAllSymptomsForBackup(),
                    sleepEntries = database.sleepDao().getAllSleepEntriesList(),
                    photos = database.photoDao().getAllPhotosList(),
                    specialDates = database.specialDateDao().getAllDatesList()
                )
            }
            val cycles = snapshot.cycles
            val moods = snapshot.moods
            val symptoms = snapshot.symptoms
            val sleepEntries = snapshot.sleepEntries
            val allPhotos = snapshot.photos
            val specialDates = snapshot.specialDates

            val availablePhotos = allPhotos.filter { photo ->
                isSafeBackupPhotoName(photo.fileName) &&
                    photoStorageService.getPhotoPath(photo.fileName)?.let { path ->
                        isValidBackupPhotoFile(File(path))
                    } == true
            }
            val missingPhotos = allPhotos.size - availablePhotos.size
            require(availablePhotos.size <= MAX_PHOTOS) {
                "This backup contains too many photos for the supported archive format."
            }

            var totalPhotoBytes = 0L
            availablePhotos.forEach { photo ->
                val photoFile = File(photoStorageService.getPhotoPath(photo.fileName)!!)
                val length = photoFile.length()
                require(length in 1..MAX_PHOTO_BYTES) {
                    "A memory photo exceeds the 100 MB per-photo backup limit."
                }
                totalPhotoBytes += length
                require(totalPhotoBytes <= MAX_TOTAL_PHOTO_BYTES) {
                    "Memory photos exceed the 512 MB backup limit."
                }
            }

            val recordCounts = listOf(
                cycles.size, moods.size, symptoms.size,
                sleepEntries.size, availablePhotos.size, specialDates.size
            )
            require(recordCounts.all { it <= MAX_RECORDS_PER_TABLE }) {
                "Your local data exceeds the supported backup record limit."
            }

            val payload = BackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                cycles = cycles,
                moods = moods,
                symptoms = symptoms,
                sleepEntries = sleepEntries,
                photos = availablePhotos,
                specialDates = specialDates
            )

            val salt = ByteArray(16).also(SecureRandom()::nextBytes)
            val nonce = ByteArray(12).also(SecureRandom()::nextBytes)
            val kdfAlgorithm = BackupEncryption.preferredKdfAlgorithm()
            val header = BackupEncryption.createHeader(
                salt = salt,
                nonce = nonce,
                iterations = BackupEncryption.DEFAULT_ITERATIONS,
                kdfAlgorithm = kdfAlgorithm
            )
            val cipher = BackupEncryption.createCipher(
                passphrase = passphrase,
                salt = salt,
                nonce = nonce,
                iterations = BackupEncryption.DEFAULT_ITERATIONS,
                kdfAlgorithm = kdfAlgorithm,
                mode = Cipher.ENCRYPT_MODE,
                authenticatedHeader = header
            )

            val output = appContext.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("The selected destination could not be opened.")
            BufferedOutputStream(output).use { rawOutput ->
                rawOutput.write(header)
                rawOutput.flush()

                ZipOutputStream(CipherEncryptingOutputStream(rawOutput, cipher)).use { zip ->
                    zip.putNextEntry(ZipEntry(JSON_ENTRY))
                    val writer = OutputStreamWriter(
                        LimitedOutputStream(zip, MAX_JSON_BYTES),
                        StandardCharsets.UTF_8
                    )
                    gson.toJson(payload, writer)
                    writer.flush()
                    zip.closeEntry()

                    var streamedPhotoBytes = 0L
                    availablePhotos.forEach { photo ->
                        val photoPath = photoStorageService.getPhotoPath(photo.fileName)
                            ?: throw IllegalStateException("A memory photo disappeared during backup.")
                        zip.putNextEntry(ZipEntry("photos/${photo.fileName}"))
                        val copiedBytes = FileInputStream(photoPath).use {
                            copyWithLimit(it, zip, MAX_PHOTO_BYTES)
                        }
                        require(copiedBytes > 0L) {
                            "A memory photo became empty during backup."
                        }
                        streamedPhotoBytes += copiedBytes
                        require(streamedPhotoBytes <= MAX_TOTAL_PHOTO_BYTES) {
                            "Memory photos exceed the 512 MB backup limit."
                        }
                        zip.closeEntry()
                    }
                    zip.finish()
                }
            }

            LocalBackupSummary(
                cycles = cycles.size,
                moods = moods.size,
                symptoms = symptoms.size,
                sleepEntries = sleepEntries.size,
                photos = availablePhotos.size,
                specialDates = specialDates.size,
                missingPhotoFiles = missingPhotos
            )
        }

    suspend fun restoreFromUri(uri: Uri, passphrase: String): LocalBackupSummary =
        withContext(Dispatchers.IO) {
            validatePassphrase(passphrase)

            val temporaryZip = File(appContext.cacheDir, "mylove_restore_${UUID.randomUUID()}.zip")
            val stagingPhotos = File(
                appContext.filesDir,
                "memories_restore_${UUID.randomUUID()}"
            )

            try {
                val headerVersion = decryptToTemporaryFile(uri, passphrase, temporaryZip)
                if (!stagingPhotos.mkdirs()) {
                    throw IllegalStateException("Could not create a private restore staging folder.")
                }

                val extracted = extractAndValidateArchive(temporaryZip, stagingPhotos, headerVersion)
                val pendingRestore = persistPendingRestore(extracted)
                applyPendingRestore(pendingRestore)

                val payload = extracted.payload
                LocalBackupSummary(
                    cycles = payload.cycles.size,
                    moods = payload.moods.size,
                    symptoms = payload.symptoms.size,
                    sleepEntries = payload.sleepEntries.size,
                    photos = payload.photos.size,
                    specialDates = payload.specialDates.size
                )
            } finally {
                temporaryZip.delete()
                // On success the staged photo directory is moved into place.
                // On failure this removes only the uncommitted staged files.
                stagingPhotos.deleteRecursively()
            }
        }

    /**
     * A restore journal is written only after the complete archive has been
     * authenticated, extracted and validated. It lets startup replay the
     * database/photo replacement if Android kills the process mid-restore.
     */
    suspend fun recoverPendingRestore() = withContext(Dispatchers.IO) {
        val pending = pendingRestoreDirectory
        if (completedRestoreMarker.isFile) {
            // The database transaction and completion marker were committed.
            // Cleanup may have been interrupted, but the new data is complete.
            val pendingClean = !pending.exists() || pending.deleteRecursively()
            val installDirectory = File(appContext.filesDir, "memories_restore_install")
            val installClean = !installDirectory.exists() || installDirectory.deleteRecursively()
            if (pendingClean && installClean) completedRestoreMarker.delete()
            cleanupAbandonedRestoreStaging()
            return@withContext
        }
        if (!pending.exists()) {
            cleanupAbandonedRestoreStaging()
            return@withContext
        }

        val journalFile = File(pending, "journal.json")
        if (!journalFile.isFile) {
            // The app can only reach this state if it was interrupted while
            // preparing the journal. Live data has not been touched yet.
            pending.deleteRecursively()
            cleanupAbandonedRestoreStaging()
            return@withContext
        }
        applyPendingRestore(pending)
        cleanupAbandonedRestoreStaging()
    }

    private fun cleanupAbandonedRestoreStaging() {
        File(appContext.filesDir, "restore_committed.tmp").delete()
        appContext.filesDir.listFiles()
            ?.filter { it.name.startsWith("memories_restore_") }
            ?.forEach { it.deleteRecursively() }
        appContext.cacheDir.listFiles()
            ?.filter { it.name.startsWith("mylove_restore_") && it.name.endsWith(".zip") }
            ?.forEach { it.delete() }
    }

    private fun persistPendingRestore(archive: ExtractedArchive): File {
        val pending = pendingRestoreDirectory
        require(!pending.exists()) {
            "A previous restore needs recovery. Restart the app before starting another restore."
        }
        require(pending.mkdirs()) { "Could not create the private restore journal." }

        try {
            val stagedPhotos = File(pending, "photos")
            archive.photoDirectory.copyRecursively(stagedPhotos, overwrite = false)
            require(stagedPhotos.isDirectory) {
                "Could not preserve the validated photos for restore recovery."
            }

            writeDurably(
                File(pending, "payload.json"),
                gson.toJson(archive.payload).toByteArray(StandardCharsets.UTF_8)
            )
            // Write the manifest last: its presence means the journal is ready
            // and may safely be replayed after a process or device restart.
            val journalTemporary = File(pending, "journal.tmp")
            writeDurably(
                journalTemporary,
                gson.toJson(RestoreJournal()).toByteArray(StandardCharsets.UTF_8)
            )
            require(journalTemporary.renameTo(File(pending, "journal.json"))) {
                "Could not commit the private restore journal."
            }
            return pending
        } catch (error: Exception) {
            pending.deleteRecursively()
            throw error
        }
    }

    private fun writeDurably(file: File, bytes: ByteArray) {
        FileOutputStream(file).use { output ->
            output.write(bytes)
            output.fd.sync()
        }
    }

    private suspend fun applyPendingRestore(pending: File) {
        val journalFile = File(pending, "journal.json")
        require(journalFile.isFile && journalFile.length() in 1..4096) {
            "The pending restore journal is missing or damaged."
        }
        val journal = gson.fromJson(
            journalFile.readText(StandardCharsets.UTF_8),
            RestoreJournal::class.java
        ) ?: throw IllegalStateException("The pending restore journal is invalid.")
        require(journal.version == 1) { "This pending restore journal version is unsupported." }

        val payloadFile = File(pending, "payload.json")
        require(payloadFile.isFile && payloadFile.length() in 1..MAX_JSON_BYTES) {
            "The pending restore data is missing or exceeds its safety limit."
        }
        val payload = gson.fromJson(
            payloadFile.readText(StandardCharsets.UTF_8),
            BackupPayload::class.java
        ) ?: throw IllegalStateException("The pending restore data is invalid.")

        val stagedPhotos = File(pending, "photos")
        require(stagedPhotos.isDirectory) { "The pending restore photo data is missing." }
        val photoFiles = stagedPhotos.listFiles()?.filter { it.isFile } ?: emptyList()
        require(photoFiles.size <= MAX_PHOTOS) { "The pending restore contains too many photos." }
        val photoNames = photoFiles.map { it.name }.toSet()
        require(photoFiles.all {
            isSafeBackupPhotoName(it.name) && isValidBackupPhotoFile(it)
        }) { "The pending restore contains an invalid photo." }
        validatePayload(payload, photoNames, payload.formatVersion)

        replaceLocalData(
            ExtractedArchive(payload, stagedPhotos, photoNames),
            pending
        )
    }

    private fun decryptToTemporaryFile(uri: Uri, passphrase: String, destination: File): Int {
        val source = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("The selected backup file could not be opened.")

        BufferedInputStream(source).use { bufferedInput ->
            val input = DataInputStream(bufferedInput)
            val magic = ByteArray(BackupEncryption.MAGIC.size)
            input.readFully(magic)
            require(magic.contentEquals(BackupEncryption.MAGIC)) {
                "This is not a MyLoveApp encrypted backup."
            }

            val version = input.readInt()
            require(version in 1..FORMAT_VERSION) {
                "This backup version is not supported by this app version."
            }
            val iterations = input.readInt()
            require(iterations in BackupEncryption.MIN_ITERATIONS..MAX_KDF_ITERATIONS) {
                "The backup has invalid encryption parameters."
            }
            val kdfAlgorithm = input.readInt()
            require(kdfAlgorithm in BackupEncryption.KDF_SHA1..BackupEncryption.KDF_SHA256) {
                "The backup uses an unsupported key-derivation algorithm."
            }
            val salt = ByteArray(16)
            input.readFully(salt)
            val nonce = ByteArray(12)
            input.readFully(nonce)
            val header = BackupEncryption.createHeader(
                salt,
                nonce,
                iterations,
                kdfAlgorithm,
                version = version
            )
            val cipher = BackupEncryption.createCipher(
                passphrase = passphrase,
                salt = salt,
                nonce = nonce,
                iterations = iterations,
                kdfAlgorithm = kdfAlgorithm,
                mode = Cipher.DECRYPT_MODE,
                authenticatedHeader = header
            )

            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(32 * 1024)
                var encryptedBytes = 0L
                var plaintextBytes = 0L

                fun writePlaintextChunk(chunk: ByteArray?) {
                    if (chunk == null || chunk.isEmpty()) return
                    plaintextBytes += chunk.size
                    require(plaintextBytes <= MAX_BACKUP_BYTES) {
                        "The decrypted backup exceeds the supported size limit."
                    }
                    output.write(chunk)
                    chunk.fill(0)
                }

                while (true) {
                    val count = bufferedInput.read(buffer)
                    if (count == -1) break
                    encryptedBytes += count
                    require(encryptedBytes <= MAX_BACKUP_BYTES + 16L) {
                        "The encrypted backup exceeds the supported size limit."
                    }
                    writePlaintextChunk(cipher.update(buffer, 0, count))
                }

                // GCM authentication is checked here. Do not parse the ZIP
                // until doFinal succeeds and verifies the authentication tag.
                val finalPlaintext = try {
                    cipher.doFinal()
                } catch (_: AEADBadTagException) {
                    throw IllegalArgumentException(
                        "The backup password is incorrect or the backup file is damaged."
                    )
                }
                writePlaintextChunk(finalPlaintext)
            }
            return version
        }
    }

    private fun extractAndValidateArchive(
        zipFile: File,
        stagingPhotos: File,
        expectedFormatVersion: Int
    ): ExtractedArchive {
        var jsonBytes: ByteArray? = null
        val extractedPhotoNames = linkedSetOf<String>()
        var totalPhotoBytes = 0L
        var entryCount = 0

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount++
                require(entryCount <= MAX_PHOTOS + 1) { "The backup contains too many files." }
                require(!entry.isDirectory) { "Directory entries are not supported in this backup." }

                when {
                    entry.name == JSON_ENTRY -> {
                        require(jsonBytes == null) { "The backup contains duplicate metadata." }
                        val bytes = ByteArrayOutputStream()
                        copyWithLimit(zip, bytes, MAX_JSON_BYTES)
                        jsonBytes = bytes.toByteArray()
                    }

                    entry.name.startsWith("photos/") -> {
                        val fileName = entry.name.removePrefix("photos/")
                        require(isSafeBackupPhotoName(fileName)) {
                            "The backup contains an invalid photo filename."
                        }
                        require(extractedPhotoNames.add(fileName)) {
                            "The backup contains duplicate photo files."
                        }

                        val destination = File(stagingPhotos, fileName)
                        val count = FileOutputStream(destination).use { output ->
                            copyWithLimit(zip, output, MAX_PHOTO_BYTES)
                        }
                        require(count > 0L) { "The backup contains an empty photo file." }
                        require(isValidBackupPhotoFile(destination)) {
                            "The backup contains a corrupt or unsupported photo image."
                        }
                        totalPhotoBytes += count
                        require(totalPhotoBytes <= MAX_TOTAL_PHOTO_BYTES) {
                            "The backup exceeds the supported photo storage limit."
                        }
                    }

                    else -> throw IllegalArgumentException("The backup contains an unsupported file entry.")
                }
                zip.closeEntry()
            }
        }

        val metadata = jsonBytes
            ?: throw IllegalArgumentException("The backup metadata is missing.")
        val payload = gson.fromJson(
            String(metadata, StandardCharsets.UTF_8),
            BackupPayload::class.java
        ) ?: throw IllegalArgumentException("The backup metadata is invalid.")

        validatePayload(payload, extractedPhotoNames, expectedFormatVersion)
        return ExtractedArchive(payload, stagingPhotos, extractedPhotoNames)
    }

    private fun validatePayload(
        payload: BackupPayload,
        extractedPhotoNames: Set<String>,
        expectedFormatVersion: Int
    ) {
        require(payload.formatVersion in 1..FORMAT_VERSION &&
            payload.formatVersion == expectedFormatVersion
        ) {
            "This backup data version is not supported."
        }

        val recordSizes = listOf(
            payload.cycles.size,
            payload.moods.size,
            payload.symptoms.size,
            payload.sleepEntries.size,
            payload.photos.size,
            payload.specialDates.size
        )
        require(recordSizes.all { it <= MAX_RECORDS_PER_TABLE }) {
            "The backup contains too many records."
        }

        val cycleIds = payload.cycles.map { it.id }
        require(cycleIds.all { it > 0L } && cycleIds.distinct().size == cycleIds.size) {
            "The backup contains invalid or duplicate cycle IDs."
        }
        val cycleIdSet = cycleIds.toSet()
        require(
            payload.moods.all { it.id > 0L && it.cycleId in cycleIdSet } &&
                payload.moods.map { it.id }.distinct().size == payload.moods.size
        ) {
            "The backup contains invalid mood records or missing cycle references."
        }
        require(
            payload.symptoms.all { it.id > 0L && it.cycleId in cycleIdSet } &&
                payload.symptoms.map { it.id }.distinct().size == payload.symptoms.size
        ) {
            "The backup contains invalid symptom records or missing cycle references."
        }
        require(
            payload.sleepEntries.all { it.id > 0L } &&
                payload.sleepEntries.map { it.id }.distinct().size == payload.sleepEntries.size
        ) {
            "The backup contains invalid sleep records."
        }
        require(
            payload.photos.all { it.id > 0L } &&
                payload.photos.map { it.id }.distinct().size == payload.photos.size
        ) {
            "The backup contains invalid photo records."
        }

        // Accessing enum names also detects missing/unknown enum values produced
        // by malformed or incompatible JSON before any live data is changed.
        payload.moods.forEach { require(it.moodType.name.isNotBlank()) }
        payload.symptoms.forEach { require(it.symptomType.name.isNotBlank()) }

        val legacyIds = payload.cycles.mapNotNull { it.legacyMenstrualId }
        require(legacyIds.distinct().size == legacyIds.size) {
            "The backup contains duplicate imported period identifiers."
        }

        require(payload.photos.size <= MAX_PHOTOS)
        val photoNames = payload.photos.map { it.fileName }
        require(photoNames.all(::isSafeBackupPhotoName) && photoNames.distinct().size == photoNames.size) {
            "The backup contains invalid photo metadata."
        }
        require(photoNames.toSet() == extractedPhotoNames) {
            "The backup's photo metadata does not match its photo files."
        }

        require(payload.specialDates.all {
            it.id > 0L && runCatching { java.time.LocalDate.of(2000, it.month, it.day) }.isSuccess
        }) {
            "The backup contains an invalid special date."
        }
        require(payload.specialDates.map { it.id }.distinct().size == payload.specialDates.size) {
            "The backup contains duplicate special-date identifiers."
        }
    }

    private suspend fun replaceLocalData(
        archive: ExtractedArchive,
        pendingRestore: File
    ) {
        val livePhotos = File(appContext.filesDir, "memories")
        val stagedPhotos = archive.photoDirectory
        val previousPhotos = File(pendingRestore, "previous_photos")
        val installPhotos = File(appContext.filesDir, "memories_restore_install")

        require(stagedPhotos.isDirectory) {
            "The staged restore photos are missing; the original data has not been intentionally cleared."
        }

        // Keep the journal's validated photo copy intact. A separate install
        // copy allows the operation to be replayed even after a process death.
        installPhotos.deleteRecursively()
        stagedPhotos.copyRecursively(installPhotos, overwrite = false)

        if (previousPhotos.exists()) {
            // A prior attempt already moved the original photo directory.
            // Any live directory is the partially installed restore and can
            // be replaced from the still-intact journal copy.
            if (livePhotos.exists() && !livePhotos.deleteRecursively()) {
                installPhotos.deleteRecursively()
                throw IllegalStateException("Could not replace the interrupted photo restore.")
            }
        } else if (livePhotos.exists()) {
            if (!livePhotos.renameTo(previousPhotos)) {
                installPhotos.deleteRecursively()
                throw IllegalStateException("Could not safely stage the existing photo collection.")
            }
        }

        if (!installPhotos.renameTo(livePhotos)) {
            if (previousPhotos.exists() && !livePhotos.exists()) {
                previousPhotos.renameTo(livePhotos)
            }
            installPhotos.deleteRecursively()
            throw IllegalStateException("Could not install the restored photo collection.")
        }
        photoStorageService.clearBitmapCache()

        try {
            database.withTransaction {
                // Remove children before their cycle parents because the
                // mood and symptom tables enforce foreign-key relationships.
                database.moodDao().deleteAllMoods()
                database.symptomDao().deleteAllSymptoms()
                database.cycleDao().deleteAllCycles()
                database.sleepDao().deleteAllSleepEntries()
                database.photoDao().deleteAllPhotos()
                database.specialDateDao().deleteAll()

                val payload = archive.payload
                val data = if (payload.formatVersion == 1) {
                    val sourceZone = java.time.ZoneId.systemDefault()
                    payload.copy(
                        formatVersion = FORMAT_VERSION,
                        cycles = payload.cycles.map { cycle ->
                            cycle.copy(
                                startDate = legacyLocalTimestampToUtcDateMillis(cycle.startDate, sourceZone),
                                endDate = cycle.endDate?.let {
                                    legacyLocalTimestampToUtcDateMillis(it, sourceZone)
                                }
                            )
                        },
                        moods = payload.moods.map { mood ->
                            mood.copy(date = legacyLocalTimestampToUtcDateMillis(mood.date, sourceZone))
                        },
                        symptoms = payload.symptoms.map { symptom ->
                            symptom.copy(date = legacyLocalTimestampToUtcDateMillis(symptom.date, sourceZone))
                        }
                    )
                } else {
                    payload
                }
                if (data.cycles.isNotEmpty()) database.cycleDao().insertAllCycles(data.cycles)
                if (data.moods.isNotEmpty()) database.moodDao().insertAllMoods(data.moods)
                if (data.symptoms.isNotEmpty()) database.symptomDao().insertAllSymptoms(data.symptoms)
                if (data.sleepEntries.isNotEmpty()) database.sleepDao().insertAllSleepEntries(data.sleepEntries)
                if (data.photos.isNotEmpty()) database.photoDao().insertAllPhotos(data.photos)
                if (data.specialDates.isNotEmpty()) database.specialDateDao().insertAll(data.specialDates)
            }
        } catch (error: Exception) {
            livePhotos.deleteRecursively()
            if (previousPhotos.exists() && !previousPhotos.renameTo(livePhotos)) {
                Log.e(TAG, "Could not roll back the previous photo directory after restore failure.")
            }
            photoStorageService.clearBitmapCache()
            // Keep the durable journal. Startup will retry the validated
            // replacement rather than exposing a half-restored data set.
            throw error
        }

        // commit() is intentional: the legacy importer must not run after a
        // restart between successful database replacement and journal cleanup.
        val migrationSaved = appContext.getSharedPreferences(
            "legacy_migration_state",
            Context.MODE_PRIVATE
        ).edit()
            .putBoolean("menstrual_db_import_v1_completed", true)
            .commit()
        check(migrationSaved) { "Could not persist the restore completion marker." }

        // This marker is outside the journal directory and is committed only
        // after the database transaction. If cleanup is interrupted, startup
        // can distinguish a completed restore from one that needs replay.
        val markerTemporary = File(appContext.filesDir, "restore_committed.tmp")
        writeDurably(markerTemporary, byteArrayOf(1))
        check(markerTemporary.renameTo(completedRestoreMarker)) {
            "Could not persist the restore completion marker."
        }

        val pendingClean = !pendingRestore.exists() || pendingRestore.deleteRecursively()
        val installDirectory = File(appContext.filesDir, "memories_restore_install")
        val installClean = !installDirectory.exists() || installDirectory.deleteRecursively()
        if (pendingClean && installClean) completedRestoreMarker.delete()
        photoStorageService.clearBitmapCache()
    }

    private fun validatePassphrase(passphrase: String) {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) {
            "Use a backup password with at least 12 characters."
        }
    }

    private fun copyWithLimit(input: InputStream, output: OutputStream, limit: Long): Long {
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            total += count
            require(total <= limit) { "The backup exceeds the supported file size limit." }
            output.write(buffer, 0, count)
        }
        return total
    }
}

/**
 * Limits metadata serialization without closing the ZIP stream underneath it.
 */
internal class LimitedOutputStream(
    private val destination: OutputStream,
    private val maximumBytes: Long
) : OutputStream() {
    private var bytesWritten = 0L

    override fun write(value: Int) {
        ensureCapacity(1)
        destination.write(value)
        bytesWritten += 1
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        if (offset < 0 || length < 0 || length > buffer.size - offset) {
            throw IndexOutOfBoundsException("Invalid buffer range.")
        }
        ensureCapacity(length.toLong())
        destination.write(buffer, offset, length)
        bytesWritten += length
    }

    override fun flush() = destination.flush()

    private fun ensureCapacity(incomingBytes: Long) {
        require(incomingBytes >= 0 && bytesWritten + incomingBytes <= maximumBytes) {
            "The local data is too large for the supported backup metadata limit."
        }
    }
}

/**
 * Encrypts ZIP output via Cipher.update/doFinal directly so GCM finalization
 * errors are surfaced instead of being hidden by a cipher stream wrapper.
 */
internal class CipherEncryptingOutputStream(
    private val destination: OutputStream,
    private val cipher: Cipher
) : OutputStream() {
    private var closed = false

    override fun write(value: Int) {
        val oneByte = byteArrayOf(value.toByte())
        write(oneByte, 0, 1)
    }

    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        check(!closed) { "Stream is closed." }
        if (offset < 0 || length < 0 || length > buffer.size - offset) {
            throw IndexOutOfBoundsException("Invalid buffer range.")
        }
        if (length == 0) return

        val encrypted = cipher.update(buffer, offset, length)
        if (encrypted != null && encrypted.isNotEmpty()) {
            destination.write(encrypted)
        }
    }

    override fun flush() {
        if (!closed) destination.flush()
    }

    override fun close() {
        if (closed) return
        closed = true
        var failure: Throwable? = null

        try {
            val finalBytes = cipher.doFinal()
            if (finalBytes != null && finalBytes.isNotEmpty()) {
                destination.write(finalBytes)
            }
            destination.flush()
        } catch (error: Throwable) {
            failure = error
        }

        try {
            destination.close()
        } catch (closeError: Throwable) {
            if (failure == null) {
                failure = closeError
            } else {
                failure.addSuppressed(closeError)
            }
        }

        failure?.let { throw it }
    }
}

/** Pure JVM cryptography helpers; the header is authenticated as AES-GCM AAD. */
internal object BackupEncryption {
    val MAGIC: ByteArray = "MLVEBKP1".toByteArray(StandardCharsets.US_ASCII)
    const val DEFAULT_ITERATIONS = 310_000
    const val MIN_ITERATIONS = 100_000
    const val KDF_SHA1 = 1
    const val KDF_SHA256 = 2
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    /**
     * SHA-256 PBKDF2 is preferred where the Android provider supports it.
     * Android 7.x lacks that factory, so the archive records a PBKDF2-SHA1
     * compatibility choice that can still be restored on newer devices.
     */
    fun preferredKdfAlgorithm(): Int =
        try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            KDF_SHA256
        } catch (_: java.security.NoSuchAlgorithmException) {
            KDF_SHA1
        }

    fun createHeader(
        salt: ByteArray,
        nonce: ByteArray,
        iterations: Int,
        kdfAlgorithm: Int,
        version: Int = 2
    ): ByteArray {
        require(version in 1..2)
        require(salt.size == 16)
        require(nonce.size == 12)
        require(kdfAlgorithm in KDF_SHA1..KDF_SHA256)
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { header ->
            header.write(MAGIC)
            header.writeInt(version)
            header.writeInt(iterations)
            header.writeInt(kdfAlgorithm)
            header.write(salt)
            header.write(nonce)
        }
        return bytes.toByteArray()
    }

    fun createCipher(
        passphrase: String,
        salt: ByteArray,
        nonce: ByteArray,
        iterations: Int,
        kdfAlgorithm: Int,
        mode: Int,
        authenticatedHeader: ByteArray
    ): Cipher {
        require(passphrase.length >= 12)
        require(iterations in MIN_ITERATIONS..1_000_000)
        val kdfName = when (kdfAlgorithm) {
            KDF_SHA1 -> "PBKDF2WithHmacSHA1"
            KDF_SHA256 -> "PBKDF2WithHmacSHA256"
            else -> throw IllegalArgumentException("Unsupported backup key-derivation algorithm.")
        }
        val passwordChars = passphrase.toCharArray()
        val spec = PBEKeySpec(passwordChars, salt, iterations, KEY_BITS)
        val keyBytes = try {
            SecretKeyFactory.getInstance(kdfName).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            passwordChars.fill(0.toChar())
        }

        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(
                    mode,
                    SecretKeySpec(keyBytes, "AES"),
                    GCMParameterSpec(GCM_TAG_BITS, nonce)
                )
                updateAAD(authenticatedHeader)
            }
        } finally {
            keyBytes.fill(0)
        }
    }
}
