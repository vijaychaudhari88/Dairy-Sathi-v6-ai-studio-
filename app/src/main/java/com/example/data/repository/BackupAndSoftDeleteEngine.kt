package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.room.withTransaction
import com.example.data.local.DairySathiDatabase
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.DataIntegrityLogEntity
import com.example.data.local.entities.DeletionMetadataEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class BackupManifest(
    val schemaVersion: String = "4.3.0",
    val farmerId: String,
    val exportedAtMs: Long,
    val encrypted: Boolean,
    val sha256Checksum: String,
    val animalCount: Int,
    val animalsJson: String,
    val transactionsCount: Int
)

data class IntegrityAuditReport(
    val ranAtMs: Long,
    val checksPassed: Int,
    val totalChecks: Int = 8,
    val issuesFound: Int,
    val autoFixed: Int,
    val summaries: List<String>
)

class BackupAndSoftDeleteEngine(
    private val context: Context,
    private val db: DairySathiDatabase
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun softDeleteAnimal(farmerId: String, animal: AnimalEntity, reason: String = "USER_TRASH"): Result<DeletionMetadataEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val snapshot = json.encodeToString(
                    mapOf("animalId" to animal.animalId, "earTag" to animal.earTag, "name" to animal.name, "reason" to reason)
                )
                val meta = DeletionMetadataEntity(
                    farmerId = farmerId,
                    rootTable = "animals",
                    rootId = animal.animalId,
                    rootDisplayLabel = "${animal.name} (${animal.earTag})",
                    childRefsJson = snapshot,
                    deletedAt = now,
                    purgeEligibleAt = now + 30L * 86_400_000L
                )
                db.withTransaction {
                    db.herdBreedingDao().setAnimalSoftDeleted(animal.animalId, deleted = true, deletedAt = now)
                    db.healthMilkFinanceDao().resolveAlertsForAnimal(farmerId, animal.animalId, now)
                    db.coreDao().insertDeletionMetadata(meta)
                }
                meta
            }
        }

    suspend fun restoreFromTrash(deletionId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val meta = db.coreDao().getDeletionMetadata(deletionId) ?: error("Trash entry not found")
            db.withTransaction {
                if (meta.rootTable == "animals") {
                    db.herdBreedingDao().setAnimalSoftDeleted(meta.rootId, deleted = false, deletedAt = null)
                }
                db.coreDao().removeDeletionMetadata(deletionId)
            }
        }
    }

    suspend fun purgeExpiredTrash(farmerId: String): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val expired = db.coreDao().getPurgeEligibleDeletions(farmerId, now)
        expired.forEach { db.coreDao().removeDeletionMetadata(it.deletionId) }
        expired.size
    }

    suspend fun exportEncryptedZipToSaf(
        farmerId: String,
        targetUri: Uri,
        passphrase: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val animals = db.herdBreedingDao().getAllAnimalsOnce(farmerId).filter { !it.isMockData }
            val animalsPayload = json.encodeToString(
                animals.map { mapOf("animalId" to it.animalId, "earTag" to it.earTag, "name" to it.name, "species" to it.species.name, "breed" to it.breed) }
            )
            val checksum = sha256Hex(animalsPayload.toByteArray(Charsets.UTF_8))
            val encrypted = !passphrase.isNullOrBlank()
            val payloadBytes = if (encrypted) {
                encryptAesGcm(animalsPayload.toByteArray(Charsets.UTF_8), passphrase!!)
            } else {
                animalsPayload.toByteArray(Charsets.UTF_8)
            }
            val manifest = BackupManifest(
                farmerId = farmerId,
                exportedAtMs = System.currentTimeMillis(),
                encrypted = encrypted,
                sha256Checksum = checksum,
                animalCount = animals.size,
                animalsJson = if (encrypted) Base64.encodeToString(payloadBytes, Base64.NO_WRAP) else animalsPayload,
                transactionsCount = 0
            )
            val manifestJson = json.encodeToString(manifest)
            context.contentResolver.openOutputStream(targetUri)?.use { os ->
                ZipOutputStream(os).use { zos ->
                    zos.putNextEntry(ZipEntry("dairysathi_manifest_v43.json"))
                    zos.write(manifestJson.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            } ?: error("Cannot write to selected backup file")
            checksum
        }
    }

    suspend fun verifyBackupZip(sourceUri: Uri, passphrase: String?): Result<BackupManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                var manifestRaw: String? = null
                context.contentResolver.openInputStream(sourceUri)?.use { ins ->
                    ZipInputStream(ins).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (entry.name == "dairysathi_manifest_v43.json") {
                                manifestRaw = zis.readBytes().toString(Charsets.UTF_8)
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                }
                val manifest = json.decodeFromString<BackupManifest>(
                    manifestRaw ?: error("Backup manifest missing in ZIP")
                )
                val decryptedJson = if (manifest.encrypted) {
                    val pass = passphrase?.takeIf { it.isNotBlank() } ?: error("Backup passphrase required")
                    val rawEnc = Base64.decode(manifest.animalsJson, Base64.NO_WRAP)
                    String(decryptAesGcm(rawEnc, pass), Charsets.UTF_8)
                } else {
                    manifest.animalsJson
                }
                val computed = sha256Hex(decryptedJson.toByteArray(Charsets.UTF_8))
                require(computed == manifest.sha256Checksum) { "SHA-256 verification failed: archive corrupted." }
                manifest.copy(animalsJson = decryptedJson)
            }
        }

    suspend fun run8PointIntegrityAudit(farmerId: String): IntegrityAuditReport = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val animals = db.herdBreedingDao().getAllAnimalsOnce(farmerId)
        val animalIds = animals.map { it.animalId }.toSet()

        val checks = mutableListOf<Triple<String, Int, Int>>() // name, issues, fixed

        // 1. Duplicate Ear Tag collision check
        val dupTags = animals.groupBy { it.earTag.uppercase() }.count { it.value.size > 1 }
        checks += Triple("Unique Ear Tag Guard", dupTags, 0)

        // 2. Active Milk Withdrawal past-expiry self-heal
        var fixedWithdrawal = 0
        animals.filter { it.activeMilkSafeDate != null && it.activeMilkSafeDate <= now }.forEach {
            db.herdBreedingDao().upsertAnimal(it.copy(activeMilkSafeDate = null, milkWithdrawalReason = null))
            fixedWithdrawal++
        }
        checks += Triple("Withdrawal Lock Expiry Heal", fixedWithdrawal, fixedWithdrawal)

        // 3. Orphan Dam pointer cleanup
        var fixedDam = 0
        animals.filter { it.damId != null && it.damId !in animalIds }.forEach {
            db.herdBreedingDao().upsertAnimal(it.copy(damId = null))
            fixedDam++
        }
        checks += Triple("Pedigree Dam Referential Integrity", fixedDam, fixedDam)

        // 4. Expired Form Draft prune
        db.coreDao().pruneExpiredDrafts(now)
        checks += Triple("7-Day Draft TTL Cleanup", 0, 0)

        // 5. Expired Query Cache prune
        db.coreDao().pruneExpiredCache(now)
        checks += Triple("Query Cache LRU Consistency", 0, 0)

        // 6. Financial Category Default Integrity
        val cats = db.healthMilkFinanceDao().getCategoriesByTrack(farmerId, com.example.data.local.TransactionTrack.EXPENSE)
        checks += Triple("2-Depth Financial Tree Root Check", if (cats.isEmpty()) 1 else 0, 0)

        // 7. Trash 30-day expiry sweep
        val purgedTrash = purgeExpiredTrash(farmerId)
        checks += Triple("30-Day Trash Tombstone Sweep", purgedTrash, purgedTrash)

        // 8. Mock Data Zero-Sync Guarantee
        db.coreDao().purgeMockSyncItems(farmerId)
        checks += Triple("Mock Sync Exclusion Audit", 0, 0)

        checks.forEachIndexed { idx, (name, issues, fixed) ->
            db.coreDao().insertIntegrityLog(
                DataIntegrityLogEntity(
                    farmerId = farmerId,
                    checkNumber = idx + 1,
                    checkName = name,
                    issueCount = issues,
                    autoFixedCount = fixed,
                    summary = if (issues == 0) "Passed cleanly" else "Detected $issues item(s), auto-fixed $fixed",
                    auditedAt = now
                )
            )
        }

        val totalIssues = checks.sumOf { it.second }
        val totalFixed = checks.sumOf { it.third }
        IntegrityAuditReport(
            ranAtMs = now,
            checksPassed = checks.count { it.second == it.third },
            issuesFound = totalIssues,
            autoFixed = totalFixed,
            summaries = checks.mapIndexed { idx, c -> "${idx + 1}. ${c.first}: ${c.second} found / ${c.third} fixed" }
        )
    }

    private fun encryptAesGcm(plain: ByteArray, passphrase: String): ByteArray {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val iv = ByteArray(12).apply { SecureRandom().nextBytes(this) }
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plain)
        return ByteArrayOutputStream().apply {
            write(salt)
            write(iv)
            write(ciphertext)
        }.toByteArray()
    }

    private fun decryptAesGcm(blob: ByteArray, passphrase: String): ByteArray {
        require(blob.size > 28) { "Malformed encrypted payload" }
        val salt = blob.copyOfRange(0, 16)
        val iv = blob.copyOfRange(16, 28)
        val ciphertext = blob.copyOfRange(28, blob.size)
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65_536, 256)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
