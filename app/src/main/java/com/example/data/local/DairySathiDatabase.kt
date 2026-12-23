package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.CoreAndSearchDao
import com.example.data.local.dao.HealthMilkFinanceDao
import com.example.data.local.dao.HerdBreedingDao
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AiHealthAuditLogEntity
import com.example.data.local.entities.AiRecordEntity
import com.example.data.local.entities.AlertEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.AnimalFtsEntity
import com.example.data.local.entities.AppMetadataEntity
import com.example.data.local.entities.CalvingRecordEntity
import com.example.data.local.entities.CustomGroupEntity
import com.example.data.local.entities.DailyFeedLogEntity
import com.example.data.local.entities.DataIntegrityLogEntity
import com.example.data.local.entities.DebtRecordEntity
import com.example.data.local.entities.DeferredAiRequestEntity
import com.example.data.local.entities.DehorningRecordEntity
import com.example.data.local.entities.DeletionMetadataEntity
import com.example.data.local.entities.DewormingRecordEntity
import com.example.data.local.entities.DismissedAlertArchiveEntity
import com.example.data.local.entities.EvpProtocolEntity
import com.example.data.local.entities.EvpProtocolFtsEntity
import com.example.data.local.entities.FarmerEntity
import com.example.data.local.entities.FeedStockEntity
import com.example.data.local.entities.FinancialCategoryEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.FormDraftEntity
import com.example.data.local.entities.HealthEpisodeEntity
import com.example.data.local.entities.HeatRecordEntity
import com.example.data.local.entities.IncompleteRecordEntity
import com.example.data.local.entities.InsuranceClaimEntity
import com.example.data.local.entities.InsurancePolicyEntity
import com.example.data.local.entities.MedicineInventoryEntity
import com.example.data.local.entities.MilkCoopLedgerEntity
import com.example.data.local.entities.MilkImportBatchEntity
import com.example.data.local.entities.PregnancyLossRecordEntity
import com.example.data.local.entities.PregnancyTestEntity
import com.example.data.local.entities.ProductionRecordEntity
import com.example.data.local.entities.QueryCacheEntity
import com.example.data.local.entities.SecurityAuditLogEntity
import com.example.data.local.entities.SyncConflictEntity
import com.example.data.local.entities.SyncQueueEntity
import com.example.data.local.entities.TransitionMonitoringLogEntity
import com.example.data.local.entities.TreatmentRecordEntity
import com.example.data.local.entities.TrustedDeviceEntity
import com.example.data.local.entities.UserPreferencesEntity
import com.example.data.local.entities.VaccinationRecordEntity

@Database(
    entities = [
        FarmerEntity::class,
        UserPreferencesEntity::class,
        TrustedDeviceEntity::class,
        AppMetadataEntity::class,
        AnimalEntity::class,
        CustomGroupEntity::class,
        HeatRecordEntity::class,
        AiRecordEntity::class,
        PregnancyTestEntity::class,
        CalvingRecordEntity::class,
        TransitionMonitoringLogEntity::class,
        PregnancyLossRecordEntity::class,
        VaccinationRecordEntity::class,
        DewormingRecordEntity::class,
        DehorningRecordEntity::class,
        HealthEpisodeEntity::class,
        TreatmentRecordEntity::class,
        MedicineInventoryEntity::class,
        ProductionRecordEntity::class,
        MilkCoopLedgerEntity::class,
        MilkImportBatchEntity::class,
        FeedStockEntity::class,
        DailyFeedLogEntity::class,
        FinancialCategoryEntity::class,
        FinancialTransactionEntity::class,
        DebtRecordEntity::class,
        InsurancePolicyEntity::class,
        InsuranceClaimEntity::class,
        AlertEntity::class,
        DismissedAlertArchiveEntity::class,
        ActivityEntity::class,
        SecurityAuditLogEntity::class,
        SyncQueueEntity::class,
        SyncConflictEntity::class,
        DeletionMetadataEntity::class,
        FormDraftEntity::class,
        IncompleteRecordEntity::class,
        DataIntegrityLogEntity::class,
        QueryCacheEntity::class,
        DeferredAiRequestEntity::class,
        EvpProtocolEntity::class,
        AiHealthAuditLogEntity::class,
        AnimalFtsEntity::class,
        EvpProtocolFtsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(DairyTypeConverters::class)
abstract class DairySathiDatabase : RoomDatabase() {
    abstract fun coreDao(): CoreAndSearchDao
    abstract fun herdBreedingDao(): HerdBreedingDao
    abstract fun healthMilkFinanceDao(): HealthMilkFinanceDao

    companion object {
        @Volatile
        private var INSTANCE: DairySathiDatabase? = null

        fun getInstance(context: Context): DairySathiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DairySathiDatabase::class.java,
                    "dairy_sathi_v43.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
