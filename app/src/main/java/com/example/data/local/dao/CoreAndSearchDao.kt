package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.AppMetadataEntity
import com.example.data.local.entities.DataIntegrityLogEntity
import com.example.data.local.entities.DeletionMetadataEntity
import com.example.data.local.entities.FarmerEntity
import com.example.data.local.entities.FormDraftEntity
import com.example.data.local.entities.IncompleteRecordEntity
import com.example.data.local.entities.QueryCacheEntity
import com.example.data.local.entities.SecurityAuditLogEntity
import com.example.data.local.entities.SyncConflictEntity
import com.example.data.local.entities.SyncQueueEntity
import com.example.data.local.entities.TrustedDeviceEntity
import com.example.data.local.entities.UserPreferencesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CoreAndSearchDao {
    @Query("SELECT * FROM farmers WHERE farmerId = :farmerId LIMIT 1")
    fun observeFarmer(farmerId: String): Flow<FarmerEntity?>

    @Query("SELECT * FROM farmers WHERE farmerId = :farmerId LIMIT 1")
    suspend fun getFarmer(farmerId: String): FarmerEntity?

    @Query("SELECT * FROM farmers LIMIT 1")
    suspend fun getAnyFarmer(): FarmerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFarmer(farmer: FarmerEntity)

    @Query("SELECT * FROM user_preferences WHERE farmerId = :farmerId LIMIT 1")
    fun observePreferences(farmerId: String): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE farmerId = :farmerId LIMIT 1")
    suspend fun getPreferences(farmerId: String): UserPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreferences(prefs: UserPreferencesEntity)

    @Query("SELECT * FROM trusted_devices WHERE farmerId = :farmerId AND revoked = 0 ORDER BY lastActiveAt DESC")
    fun observeTrustedDevices(farmerId: String): Flow<List<TrustedDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrustedDevice(device: TrustedDeviceEntity)

    @Query("UPDATE trusted_devices SET revoked = 1 WHERE deviceId = :deviceId")
    suspend fun revokeTrustedDevice(deviceId: String)

    @Query("SELECT * FROM app_metadata WHERE `key` = :key LIMIT 1")
    suspend fun getMetadata(key: String): AppMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(meta: AppMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSecurityAudit(log: SecurityAuditLogEntity)

    @Query("SELECT * FROM security_audit_logs WHERE farmerId = :farmerId ORDER BY occurredAt DESC LIMIT 200")
    fun observeSecurityAuditLogs(farmerId: String): Flow<List<SecurityAuditLogEntity>>

    // SyncQueue 4-tier priority FIFO
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSync(item: SyncQueueEntity)

    @Query("SELECT * FROM sync_queue WHERE farmerId = :farmerId AND nextRetryAt <= :nowMs ORDER BY priority ASC, enqueuedAt ASC LIMIT :limit")
    suspend fun peekSyncBatch(farmerId: String, nowMs: Long, limit: Int = 500): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE farmerId = :farmerId")
    fun observePendingSyncCount(farmerId: String): Flow<Int>

    @Query("DELETE FROM sync_queue WHERE queueId IN (:ids)")
    suspend fun deleteSyncItems(ids: List<String>)

    @Update
    suspend fun updateSyncItem(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE farmerId = :farmerId AND docId IN (SELECT animalId FROM animals WHERE isMockData = 1)")
    suspend fun purgeMockSyncItems(farmerId: String)

    // Sync Conflicts
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConflict(conflict: SyncConflictEntity)

    @Query("SELECT * FROM sync_conflicts WHERE farmerId = :farmerId AND resolutionStatus IN ('PENDING', 'LOCKED_DAY_7') ORDER BY detectedAt DESC")
    fun observeActiveConflicts(farmerId: String): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE farmerId = :farmerId ORDER BY detectedAt DESC")
    suspend fun getAllConflicts(farmerId: String): List<SyncConflictEntity>

    // Deletion Metadata (30-Day Trash)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletionMetadata(meta: DeletionMetadataEntity)

    @Query("SELECT * FROM deletion_metadata WHERE farmerId = :farmerId AND restoredAt IS NULL ORDER BY deletedAt DESC")
    fun observeTrash(farmerId: String): Flow<List<DeletionMetadataEntity>>

    @Query("SELECT * FROM deletion_metadata WHERE deletionId = :deletionId LIMIT 1")
    suspend fun getDeletionMetadata(deletionId: String): DeletionMetadataEntity?

    @Query("SELECT * FROM deletion_metadata WHERE farmerId = :farmerId AND restoredAt IS NULL AND purgeEligibleAt <= :nowMs")
    suspend fun getPurgeEligibleDeletions(farmerId: String, nowMs: Long): List<DeletionMetadataEntity>

    @Query("DELETE FROM deletion_metadata WHERE deletionId = :deletionId")
    suspend fun removeDeletionMetadata(deletionId: String)

    // Form Drafts (7-day TTL)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDraft(draft: FormDraftEntity)

    @Query("SELECT * FROM form_drafts WHERE draftId = :draftId LIMIT 1")
    suspend fun getDraft(draftId: String): FormDraftEntity?

    @Query("SELECT * FROM form_drafts WHERE farmerId = :farmerId AND formRouteKey = :routeKey ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestDraftForRoute(farmerId: String, routeKey: String): FormDraftEntity?

    @Query("DELETE FROM form_drafts WHERE draftId = :draftId")
    suspend fun deleteDraft(draftId: String)

    @Query("DELETE FROM form_drafts WHERE expiresAt <= :nowMs")
    suspend fun pruneExpiredDrafts(nowMs: Long)

    // Incomplete Records & Integrity Logs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIncompleteRecord(record: IncompleteRecordEntity)

    @Query("SELECT * FROM incomplete_records WHERE farmerId = :farmerId AND resolved = 0 ORDER BY createdAt DESC")
    fun observeIncompleteRecords(farmerId: String): Flow<List<IncompleteRecordEntity>>

    @Query("UPDATE incomplete_records SET resolved = 1 WHERE sourceId = :sourceId")
    suspend fun markIncompleteResolved(sourceId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntegrityLog(log: DataIntegrityLogEntity)

    @Query("SELECT * FROM data_integrity_log WHERE farmerId = :farmerId ORDER BY auditedAt DESC LIMIT 50")
    fun observeIntegrityLogs(farmerId: String): Flow<List<DataIntegrityLogEntity>>

    // Query Cache (50 MB LRU)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putCache(entry: QueryCacheEntity)

    @Query("SELECT * FROM query_cache WHERE cacheKey = :key AND expiresAt > :nowMs LIMIT 1")
    suspend fun getValidCache(key: String, nowMs: Long): QueryCacheEntity?

    @Query("UPDATE query_cache SET lastAccessedAt = :nowMs WHERE cacheKey = :key")
    suspend fun touchCache(key: String, nowMs: Long)

    @Query("DELETE FROM query_cache WHERE tag = :tag")
    suspend fun invalidateCacheTag(tag: String)

    @Query("DELETE FROM query_cache WHERE expiresAt <= :nowMs")
    suspend fun pruneExpiredCache(nowMs: Long)

    @Query("SELECT COALESCE(SUM(byteSize), 0) FROM query_cache")
    suspend fun totalCacheBytes(): Long

    @Query("DELETE FROM query_cache WHERE cacheKey IN (SELECT cacheKey FROM query_cache ORDER BY lastAccessedAt ASC LIMIT :count)")
    suspend fun evictOldestCacheEntries(count: Int)
}
