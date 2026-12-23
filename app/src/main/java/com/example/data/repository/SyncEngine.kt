package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.room.withTransaction
import com.example.data.local.ClockDriftCalibrator
import com.example.data.local.DairySathiDatabase
import com.example.data.local.DataStorePrefs
import com.example.data.local.SyncStatus
import com.example.data.local.entities.FarmerEntity
import com.example.data.local.entities.SecurityAuditLogEntity
import com.example.data.local.entities.SyncConflictEntity
import com.example.data.local.entities.SyncQueueEntity
import com.example.data.local.entities.TrustedDeviceEntity
import com.example.data.local.entities.UserPreferencesEntity
import com.example.firebase.AuthSessionManager
import com.example.firebase.FirestoreSyncGateway
import com.example.firebase.RemoteSyncRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.min

data class SyncSummary(
    val uploadedCount: Int = 0,
    val pulledCount: Int = 0,
    val conflictsDetected: Int = 0,
    val skippedOfflineOrSignedOut: Boolean = false,
    val errorMessage: String? = null
)

class SyncEngine(
    private val context: Context,
    private val db: DairySathiDatabase,
    private val prefs: DataStorePrefs,
    private val authSessionManager: AuthSessionManager,
    private val gateway: FirestoreSyncGateway,
    val clockCalibrator: ClockDriftCalibrator
) {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Atomically migrates offline data authored under `local_default_farmer`
     * to the newly signed-in Google UID (`uid`), while strictly excluding any mock data.
     */
    suspend fun promoteLocalFarmerToGoogleUid(uid: String, email: String?): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val localId = DataStorePrefs.LOCAL_DEFAULT_FARMER_ID
                val currentActive = prefs.getActiveFarmerId()
                val existingLocal = db.coreDao().getFarmer(localId)
                val existingTarget = db.coreDao().getFarmer(uid)

                db.withTransaction {
                    val mergedFarmer = (existingTarget ?: existingLocal ?: FarmerEntity(farmerId = uid)).copy(
                        farmerId = uid,
                        googleEmail = email ?: existingTarget?.googleEmail,
                        googleLinked = true
                    )
                    db.coreDao().upsertFarmer(mergedFarmer)

                    val localPrefs = db.coreDao().getPreferences(localId)
                    val targetPrefs = db.coreDao().getPreferences(uid)
                    if (targetPrefs == null) {
                        db.coreDao().upsertPreferences((localPrefs ?: UserPreferencesEntity(farmerId = uid)).copy(farmerId = uid))
                    }

                    // Purge mock rows before migrating real rows so zero mock data ever touches UID/Firestore
                    purgeAllMockData(localId)

                    val sqlTablesWithFarmerId = listOf(
                        "animals", "custom_groups", "heat_records", "ai_records", "pregnancy_tests",
                        "calving_records", "transition_monitoring_logs", "pregnancy_loss_records",
                        "vaccination_records", "deworming_records", "dehorning_records",
                        "health_episodes", "treatment_records", "medicine_inventory",
                        "production_records", "milk_coop_ledger", "milk_import_batches",
                        "feed_stock", "daily_feed_log", "financial_categories",
                        "financial_transactions", "debts", "insurance_policies", "insurance_claims",
                        "alerts", "dismissed_alerts_archive", "activities", "sync_queue",
                        "sync_conflicts", "deletion_metadata", "form_drafts", "incomplete_records",
                        "data_integrity_log", "deferred_ai_requests", "ai_health_audit_logs",
                        "security_audit_logs", "trusted_devices"
                    )
                    if (currentActive == localId && localId != uid) {
                        val writableDb = db.openHelper.writableDatabase
                        sqlTablesWithFarmerId.forEach { table ->
                            writableDb.execSQL(
                                "UPDATE OR IGNORE $table SET farmerId = ? WHERE farmerId = ?",
                                arrayOf(uid, localId)
                            )
                        }
                    }

                    db.coreDao().upsertTrustedDevice(
                        TrustedDeviceEntity(
                            farmerId = uid,
                            deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
                            platformModel = "Android ${Build.VERSION.RELEASE}",
                            isCurrentDevice = true
                        )
                    )
                    db.coreDao().insertSecurityAudit(
                        SecurityAuditLogEntity(
                            farmerId = uid,
                            eventType = "GOOGLE_ACCOUNT_LINKED",
                            details = "Linked Google account (${email ?: "hidden"}) and promoted local farm data."
                        )
                    )
                }

                prefs.setActiveFarmerId(uid)
                val farmer = db.coreDao().getFarmer(uid)
                if (farmer != null) {
                    gateway.upsertFarmerProfile(
                        ownerName = farmer.ownerName,
                        farmName = farmer.farmName,
                        coopName = farmer.coopName,
                        district = farmer.district,
                        taluka = farmer.taluka,
                        preferredLanguage = db.coreDao().getPreferences(uid)?.languageCode ?: "en",
                        customGroups = emptyList()
                    )
                }
            }
        }

    suspend fun enqueueChange(
        farmerId: String,
        collectionName: String,
        docId: String,
        priority: Int,
        payloadFields: Map<String, String>,
        operation: String = "UPSERT",
        isMockData: Boolean = false
    ) {
        if (isMockData) return // Constitutional Rule: Mock data is NEVER synced
        db.coreDao().enqueueSync(
            SyncQueueEntity(
                queueId = "${collectionName}_$docId",
                farmerId = farmerId,
                collectionName = collectionName,
                docId = docId,
                operation = operation,
                priority = priority.coerceIn(1, 4),
                payloadJson = json.encodeToString(payloadFields)
            )
        )
    }

    /**
     * Drains 4-tier priority FIFO `SyncQueue` to Firestore (`WriteBatch` <= 500 ops),
     * calibrates device clock drift, and checks for multi-device conflicts.
     */
    suspend fun runFullSync(farmerId: String): SyncSummary = withContext(Dispatchers.IO) {
        val signedInUid = gateway.currentSignedInUid()
        if (signedInUid.isNullOrBlank() || signedInUid != farmerId) {
            return@withContext SyncSummary(skippedOfflineOrSignedOut = true)
        }

        val now = System.currentTimeMillis()
        autoEscalateAndResolveConflicts(farmerId, now)
        db.coreDao().purgeMockSyncItems(farmerId)

        var uploaded = 0
        val pending = db.coreDao().peekSyncBatch(farmerId, now, limit = 500)
        val grouped = pending.groupBy { it.collectionName }
        val ackedIds = mutableListOf<String>()

        for ((collection, items) in grouped) {
            val upserts = items.filter { it.operation != "DELETE" }
            val deletes = items.filter { it.operation == "DELETE" }

            if (upserts.isNotEmpty()) {
                val remoteRecords = upserts.map { item ->
                    val fieldsMap = runCatching {
                        json.decodeFromString<Map<String, String>>(item.payloadJson)
                    }.getOrDefault(emptyMap())
                    RemoteSyncRecord(
                        docId = item.docId,
                        farmerId = farmerId,
                        recordType = collection,
                        entityStatus = fieldsMap["status"],
                        animalId = fieldsMap["animalId"],
                        userRecordedAtMs = item.enqueuedAt,
                        serverNormalizedAtMs = clockCalibrator.normalize(item.enqueuedAt),
                        deviceLastModified = Build.MODEL ?: "android",
                        deletedFlag = false,
                        schemaVersion = FirestoreSyncGateway.SCHEMA_VERSION,
                        fields = fieldsMap,
                        updatedAtMs = now
                    )
                }
                val res = gateway.commitRecordBatch(collection, remoteRecords)
                if (res.isSuccess) {
                    val serverSample = res.getOrNull() ?: now
                    clockCalibrator.recordServerSample(serverSample)
                    ackedIds += upserts.map { it.queueId }
                    uploaded += upserts.size
                } else {
                    val err = res.exceptionOrNull()?.message ?: "Batch sync failed"
                    Log.w(TAG, "Batch upload failed for $collection: $err")
                    upserts.forEach { q ->
                        val nextAttempts = q.attempts + 1
                        val backoffMs = min(3_600_000L, 15_000L * (1L shl min(6, nextAttempts)))
                        db.coreDao().updateSyncItem(
                            q.copy(attempts = nextAttempts, nextRetryAt = now + backoffMs, lastError = err)
                        )
                    }
                }
            }

            deletes.forEach { q ->
                val res = gateway.deleteRecord(collection, q.docId)
                if (res.isSuccess) {
                    ackedIds += q.queueId
                    uploaded++
                }
            }
        }

        if (ackedIds.isNotEmpty()) {
            db.coreDao().deleteSyncItems(ackedIds)
        }

        // Delta pull check for Conflict Courtroom visibility across Trusted Devices
        var conflicts = 0
        var lastPull = 0L
        runCatching { lastPull = prefs.lastSyncMsFlow.first() }
        val deltaCollections = listOf("animals", "health_episodes", "production_records", "financial_transactions")
        var pulled = 0
        for (col in deltaCollections) {
            val res = gateway.fetchCollectionDeltas(col, lastPull)
            val rows = res.getOrNull().orEmpty()
            pulled += rows.size
            rows.forEach { remote ->
                if (remote.deviceLastModified != (Build.MODEL ?: "android") && remote.userRecordedAtMs > lastPull) {
                    val pendingLocal = db.coreDao().peekSyncBatch(farmerId, Long.MAX_VALUE, 500)
                        .firstOrNull { it.collectionName == col && it.docId == remote.docId }
                    if (pendingLocal != null) {
                        db.coreDao().upsertConflict(
                            SyncConflictEntity(
                                farmerId = farmerId,
                                collectionName = col,
                                docId = remote.docId,
                                animalId = remote.animalId,
                                fieldName = "recordSnapshot",
                                localValueJson = pendingLocal.payloadJson,
                                remoteValueJson = json.encodeToString(remote.fields.mapValues { it.value.toString() }),
                                localDeviceName = Build.MODEL ?: "This Phone",
                                remoteDeviceName = remote.deviceLastModified
                            )
                        )
                        conflicts++
                    }
                }
            }
        }

        prefs.recordSyncSuccess(now)
        SyncSummary(uploadedCount = uploaded, pulledCount = pulled, conflictsDetected = conflicts)
    }

    suspend fun resolveConflict(conflict: SyncConflictEntity, keepMine: Boolean) = withContext(Dispatchers.IO) {
        val status = if (keepMine) "RESOLVED_MINE" else "RESOLVED_THEIRS"
        db.coreDao().upsertConflict(
            conflict.copy(resolutionStatus = status, resolvedAt = System.currentTimeMillis())
        )
        if (keepMine) {
            enqueueChange(
                farmerId = conflict.farmerId,
                collectionName = conflict.collectionName,
                docId = conflict.docId,
                priority = 1,
                payloadFields = runCatching {
                    json.decodeFromString<Map<String, String>>(conflict.localValueJson)
                }.getOrDefault(emptyMap())
            )
        }
    }

    private suspend fun autoEscalateAndResolveConflicts(farmerId: String, nowMs: Long) {
        db.coreDao().getAllConflicts(farmerId).forEach { c ->
            when {
                c.resolutionStatus == "PENDING" && nowMs >= c.day7LockAt -> {
                    db.coreDao().upsertConflict(c.copy(resolutionStatus = "LOCKED_DAY_7"))
                }
                c.resolutionStatus in setOf("PENDING", "LOCKED_DAY_7") && nowMs >= c.day30AutoResolveAt -> {
                    db.coreDao().upsertConflict(
                        c.copy(resolutionStatus = "AUTO_RESOLVED_DAY_30", resolvedAt = nowMs)
                    )
                }
            }
        }
    }

    private suspend fun purgeAllMockData(farmerId: String) {
        db.herdBreedingDao().deleteMockAnimals(farmerId)
        db.herdBreedingDao().deleteMockHeats(farmerId)
        db.herdBreedingDao().deleteMockAis(farmerId)
        db.herdBreedingDao().deleteMockPds(farmerId)
        db.herdBreedingDao().deleteMockCalvings(farmerId)
        db.herdBreedingDao().deleteMockTransitionLogs(farmerId)
        db.herdBreedingDao().deleteMockLosses(farmerId)
        db.healthMilkFinanceDao().deleteMockVax(farmerId)
        db.healthMilkFinanceDao().deleteMockDeworming(farmerId)
        db.healthMilkFinanceDao().deleteMockEpisodes(farmerId)
        db.healthMilkFinanceDao().deleteMockTreatments(farmerId)
        db.healthMilkFinanceDao().deleteMockProduction(farmerId)
        db.healthMilkFinanceDao().deleteMockTransactions(farmerId)
        db.healthMilkFinanceDao().deleteMockDebts(farmerId)
        db.healthMilkFinanceDao().deleteMockPolicies(farmerId)
        db.healthMilkFinanceDao().deleteMockClaims(farmerId)
        db.healthMilkFinanceDao().deleteMockAlerts(farmerId)
        db.healthMilkFinanceDao().deleteMockActivities(farmerId)
        db.coreDao().purgeMockSyncItems(farmerId)
    }

    companion object {
        private const val TAG = "SyncEngine"
    }
}
