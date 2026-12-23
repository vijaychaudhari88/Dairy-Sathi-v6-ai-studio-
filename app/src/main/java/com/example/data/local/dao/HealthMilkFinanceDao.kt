package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AiHealthAuditLogEntity
import com.example.data.local.entities.AlertEntity
import com.example.data.local.entities.DailyFeedLogEntity
import com.example.data.local.entities.DebtRecordEntity
import com.example.data.local.entities.DeferredAiRequestEntity
import com.example.data.local.entities.DehorningRecordEntity
import com.example.data.local.entities.DewormingRecordEntity
import com.example.data.local.entities.DismissedAlertArchiveEntity
import com.example.data.local.entities.EvpProtocolEntity
import com.example.data.local.entities.FeedStockEntity
import com.example.data.local.entities.FinancialCategoryEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.HealthEpisodeEntity
import com.example.data.local.entities.InsuranceClaimEntity
import com.example.data.local.entities.InsurancePolicyEntity
import com.example.data.local.entities.MedicineInventoryEntity
import com.example.data.local.entities.MilkCoopLedgerEntity
import com.example.data.local.entities.MilkImportBatchEntity
import com.example.data.local.entities.ProductionRecordEntity
import com.example.data.local.entities.TreatmentRecordEntity
import com.example.data.local.entities.VaccinationRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthMilkFinanceDao {
    // Vaccinations, Deworming, Dehorning
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaccinations(items: List<VaccinationRecordEntity>)

    @Query("SELECT * FROM vaccination_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY administeredAt DESC")
    fun observeVaccinations(farmerId: String): Flow<List<VaccinationRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDewormings(items: List<DewormingRecordEntity>)

    @Query("SELECT * FROM deworming_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY administeredAt DESC")
    fun observeDewormings(farmerId: String): Flow<List<DewormingRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDehornings(items: List<DehorningRecordEntity>)

    @Query("SELECT * FROM dehorning_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY performedAt DESC")
    fun observeDehornings(farmerId: String): Flow<List<DehorningRecordEntity>>

    // Health Episodes & Treatments & Medicine Inventory & EVP
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHealthEpisode(episode: HealthEpisodeEntity)

    @Query("SELECT * FROM health_episodes WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY startedAt DESC")
    fun observeHealthEpisodes(farmerId: String): Flow<List<HealthEpisodeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTreatment(treatment: TreatmentRecordEntity)

    @Query("SELECT * FROM treatment_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY treatedAt DESC")
    fun observeTreatments(farmerId: String): Flow<List<TreatmentRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMedicine(med: MedicineInventoryEntity)

    @Query("SELECT * FROM medicine_inventory WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY commercialName ASC")
    fun observeMedicines(farmerId: String): Flow<List<MedicineInventoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvpProtocols(protocols: List<EvpProtocolEntity>)

    @Query("SELECT * FROM evp_protocols_cache ORDER BY titleEn ASC")
    fun observeEvpProtocols(): Flow<List<EvpProtocolEntity>>

    @Query("SELECT evp.* FROM evp_protocols_cache evp JOIN evp_protocols_fts ON evp.rowid = evp_protocols_fts.rowid WHERE evp_protocols_fts MATCH :ftsQuery LIMIT 40")
    suspend fun searchEvpFts(ftsQuery: String): List<EvpProtocolEntity>

    // Milk Production & Co-op Ledger
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduction(record: ProductionRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductions(records: List<ProductionRecordEntity>)

    @Query("SELECT * FROM production_records WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY periodStartDate DESC")
    fun observeProductions(farmerId: String): Flow<List<ProductionRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoopLedgerRows(rows: List<MilkCoopLedgerEntity>)

    @Query("SELECT * FROM milk_coop_ledger WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY pourDateKey DESC")
    fun observeCoopLedger(farmerId: String): Flow<List<MilkCoopLedgerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportBatch(batch: MilkImportBatchEntity)

    @Query("SELECT * FROM milk_import_batches WHERE farmerId = :farmerId AND sha256Hash = :hash LIMIT 1")
    suspend fun findImportBatchByHash(farmerId: String, hash: String): MilkImportBatchEntity?

    // Feed, Financial Categories, Transactions, Debts
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFeedStock(stock: FeedStockEntity)

    @Query("SELECT * FROM feed_stock WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY name ASC")
    fun observeFeedStock(farmerId: String): Flow<List<FeedStockEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyFeedLog(log: DailyFeedLogEntity)

    @Query("SELECT * FROM daily_feed_log WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY loggedDate DESC")
    fun observeDailyFeedLogs(farmerId: String): Flow<List<DailyFeedLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinancialCategories(categories: List<FinancialCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinancialCategory(category: FinancialCategoryEntity)

    @Query("SELECT * FROM financial_categories WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY depth ASC, usageCount DESC, nameEn ASC")
    fun observeFinancialCategories(farmerId: String): Flow<List<FinancialCategoryEntity>>

    @Query("SELECT * FROM financial_categories WHERE farmerId = :farmerId AND track = :track AND isDeleted = 0")
    suspend fun getCategoriesByTrack(farmerId: String, track: TransactionTrack): List<FinancialCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(txn: FinancialTransactionEntity)

    @Query("SELECT * FROM financial_transactions WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY transactionDate DESC")
    fun observeTransactions(farmerId: String): Flow<List<FinancialTransactionEntity>>

    @Query("SELECT * FROM financial_transactions WHERE farmerId = :farmerId AND sourceRecordId = :sourceId AND isDeleted = 0")
    suspend fun findTransactionsBySource(farmerId: String, sourceId: String): List<FinancialTransactionEntity>

    @Query("UPDATE financial_transactions SET masterCategoryId = :targetMasterId, leafCategoryId = :targetLeafId WHERE farmerId = :farmerId AND (masterCategoryId = :oldCatId OR leafCategoryId = :oldCatId)")
    suspend fun reassignTransactionCategory(farmerId: String, oldCatId: String, targetMasterId: String, targetLeafId: String?)

    @Query("DELETE FROM financial_categories WHERE categoryId = :categoryId AND isSystemDefault = 0")
    suspend fun deleteCustomCategory(categoryId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebt(debt: DebtRecordEntity)

    @Query("SELECT * FROM debts WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY dueDate ASC")
    fun observeDebts(farmerId: String): Flow<List<DebtRecordEntity>>

    // Insurance Policies & Claims
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPolicy(policy: InsurancePolicyEntity)

    @Query("SELECT * FROM insurance_policies WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY endDate ASC")
    fun observePolicies(farmerId: String): Flow<List<InsurancePolicyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClaim(claim: InsuranceClaimEntity)

    @Query("SELECT * FROM insurance_claims WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY incidentDate DESC")
    fun observeClaims(farmerId: String): Flow<List<InsuranceClaimEntity>>

    // Alerts, Dismissed Alerts, Activities, Deferred AI, AI Health Audit
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlert(alert: AlertEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlerts(alerts: List<AlertEntity>)

    @Query("SELECT * FROM alerts WHERE farmerId = :farmerId AND isDeleted = 0 AND isResolved = 0 AND isDismissed = 0 ORDER BY dueDate ASC")
    fun observeActiveAlerts(farmerId: String): Flow<List<AlertEntity>>

    @Query("UPDATE alerts SET isResolved = 1, resolvedAt = :resolvedAt WHERE farmerId = :farmerId AND animalId = :animalId AND isResolved = 0")
    suspend fun resolveAlertsForAnimal(farmerId: String, animalId: String, resolvedAt: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDismissedAlertArchive(archive: DismissedAlertArchiveEntity)

    @Query("SELECT * FROM dismissed_alerts_archive WHERE farmerId = :farmerId ORDER BY dismissedAt DESC")
    fun observeDismissedAlerts(farmerId: String): Flow<List<DismissedAlertArchiveEntity>>

    @Query("DELETE FROM dismissed_alerts_archive WHERE archiveId = :archiveId")
    suspend fun deleteDismissedArchive(archiveId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: ActivityEntity)

    @Query("SELECT * FROM activities WHERE farmerId = :farmerId AND isDeleted = 0 ORDER BY occurredAt DESC LIMIT 500")
    fun observeActivities(farmerId: String): Flow<List<ActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeferredAi(req: DeferredAiRequestEntity)

    @Query("SELECT * FROM deferred_ai_requests WHERE farmerId = :farmerId AND status = 'QUEUED' ORDER BY priority ASC, createdAt ASC LIMIT 20")
    suspend fun getQueuedAiRequests(farmerId: String): List<DeferredAiRequestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiHealthAudit(audit: AiHealthAuditLogEntity)

    @Query("SELECT * FROM ai_health_audit_logs WHERE farmerId = :farmerId ORDER BY queriedAt DESC LIMIT 200")
    fun observeAiHealthAudits(farmerId: String): Flow<List<AiHealthAuditLogEntity>>

    // Debug-Only Mock Cleanups
    @Query("DELETE FROM vaccination_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockVax(farmerId: String)
    @Query("DELETE FROM deworming_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockDeworming(farmerId: String)
    @Query("DELETE FROM health_episodes WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockEpisodes(farmerId: String)
    @Query("DELETE FROM treatment_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockTreatments(farmerId: String)
    @Query("DELETE FROM production_records WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockProduction(farmerId: String)
    @Query("DELETE FROM financial_transactions WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockTransactions(farmerId: String)
    @Query("DELETE FROM debts WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockDebts(farmerId: String)
    @Query("DELETE FROM insurance_policies WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockPolicies(farmerId: String)
    @Query("DELETE FROM insurance_claims WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockClaims(farmerId: String)
    @Query("DELETE FROM alerts WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockAlerts(farmerId: String)
    @Query("DELETE FROM activities WHERE farmerId = :farmerId AND isMockData = 1")
    suspend fun deleteMockActivities(farmerId: String)
}
