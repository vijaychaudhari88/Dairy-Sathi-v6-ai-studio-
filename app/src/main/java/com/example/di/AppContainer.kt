package com.example.di

import android.content.Context
import android.os.StrictMode
import com.example.BuildConfig
import com.example.data.local.ClockDriftCalibrator
import com.example.data.local.DairySathiDatabase
import com.example.data.local.DataStorePrefs
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.FarmerEntity
import com.example.data.local.entities.UserPreferencesEntity
import com.example.data.local.seed.BundledAssetsLoader
import com.example.data.local.seed.FinancialCategorySeeder
import com.example.data.repository.BackupAndSoftDeleteEngine
import com.example.data.repository.GeminiAiRepository
import com.example.data.repository.MediaStorageManager
import com.example.data.repository.QueryCacheManager
import com.example.data.repository.SyncEngine
import com.example.domain.ai.AiContextAndQuotaManager
import com.example.domain.alerts.AlertActionsRepository
import com.example.domain.breeding.BreedingRepository
import com.example.domain.finance.FinanceInsuranceRepository
import com.example.domain.health.HealthRepository
import com.example.domain.milk.MilkRepository
import com.example.domain.milk.SpatialCoopPdfParser
import com.example.domain.reports.PdfReportsEngine
import com.example.domain.search.GlobalSearchEngine
import com.example.firebase.AuthSessionManager
import com.example.firebase.FirestoreSyncGateway
import com.example.security.AppLockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface MockSeederBridge {
    suspend fun seedSampleFarm(farmerId: String, herdSize: Int): Result<Int>
    suspend fun clearAllMockData(farmerId: String): Result<Unit>
}

class AppContainer private constructor(context: Context) {
    val appContext: Context = context.applicationContext
    val db: DairySathiDatabase = DairySathiDatabase.getInstance(appContext)
    val prefs: DataStorePrefs = DataStorePrefs(appContext)
    val authSessionManager: AuthSessionManager = AuthSessionManager()
    val firestoreGateway: FirestoreSyncGateway = FirestoreSyncGateway(appContext)
    val clockCalibrator: ClockDriftCalibrator = ClockDriftCalibrator()

    val syncEngine: SyncEngine = SyncEngine(
        context = appContext,
        db = db,
        prefs = prefs,
        authSessionManager = authSessionManager,
        gateway = firestoreGateway,
        clockCalibrator = clockCalibrator
    )

    val queryCacheManager: QueryCacheManager = QueryCacheManager(db)
    val mediaStorageManager: MediaStorageManager = MediaStorageManager(appContext)
    val searchEngine: GlobalSearchEngine = GlobalSearchEngine(db, prefs)
    val backupEngine: BackupAndSoftDeleteEngine = BackupAndSoftDeleteEngine(appContext, db)

    val breedingRepository: BreedingRepository = BreedingRepository(db, syncEngine)
    val healthRepository: HealthRepository = HealthRepository(db, syncEngine)
    val milkRepository: MilkRepository = MilkRepository(db, syncEngine)
    val spatialPdfParser: SpatialCoopPdfParser = SpatialCoopPdfParser(appContext, db)
    val financeInsuranceRepository: FinanceInsuranceRepository = FinanceInsuranceRepository(db, syncEngine)
    val alertActionsRepository: AlertActionsRepository = AlertActionsRepository(db)
    val reportsEngine: PdfReportsEngine = PdfReportsEngine(appContext, db)

    val aiContextManager: AiContextAndQuotaManager = AiContextAndQuotaManager(db, prefs)
    val geminiAiRepository: GeminiAiRepository = GeminiAiRepository(aiContextManager)
    val appLockManager: AppLockManager = AppLockManager(prefs)

    val debugMockSeeder: MockSeederBridge? by lazy {
        if (!BuildConfig.DEBUG) null
        else runCatching {
            val clazz = Class.forName("com.example.debug.DebugMockFarmSeeder")
            clazz.getConstructor(DairySathiDatabase::class.java).newInstance(db) as MockSeederBridge
        }.getOrNull()
    }

    suspend fun ensureLocalSeedInitialized() = withContext(Dispatchers.IO) {
        val farmerId = prefs.getActiveFarmerId()
        if (db.coreDao().getFarmer(farmerId) == null) {
            db.coreDao().upsertFarmer(FarmerEntity(farmerId = farmerId))
        }
        if (db.coreDao().getPreferences(farmerId) == null) {
            db.coreDao().upsertPreferences(UserPreferencesEntity(farmerId = farmerId))
        }
        if (db.healthMilkFinanceDao().getCategoriesByTrack(farmerId, TransactionTrack.EXPENSE).isEmpty()) {
            db.healthMilkFinanceDao().upsertFinancialCategories(
                FinancialCategorySeeder.buildDefaultCategories(farmerId)
            )
        }
        val evps = BundledAssetsLoader.loadEvpProtocols(appContext)
        if (evps.isNotEmpty()) {
            db.healthMilkFinanceDao().upsertEvpProtocols(evps)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppContainer? = null

        fun getInstance(context: Context): AppContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AppContainer(context).also { INSTANCE = it }
            }
        }

        fun enableDebugStrictModeIfNeeded() {
            if (BuildConfig.DEBUG) {
                StrictMode.setThreadPolicy(
                    StrictMode.ThreadPolicy.Builder()
                        .detectNetwork()
                        .penaltyLog()
                        .build()
                )
            }
        }
    }
}
