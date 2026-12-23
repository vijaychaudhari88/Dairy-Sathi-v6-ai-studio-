package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.BuildConfig
import com.example.data.local.AnimalStatus
import com.example.data.local.DataStorePrefs
import com.example.data.local.Species
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AiRecordEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.CustomGroupEntity
import com.example.data.local.entities.DataIntegrityLogEntity
import com.example.data.local.entities.DebtRecordEntity
import com.example.data.local.entities.DeletionMetadataEntity
import com.example.data.local.entities.DismissedAlertArchiveEntity
import com.example.data.local.entities.EvpProtocolEntity
import com.example.data.local.entities.FarmerEntity
import com.example.data.local.entities.FeedStockEntity
import com.example.data.local.entities.FinancialCategoryEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.HealthEpisodeEntity
import com.example.data.local.entities.HeatRecordEntity
import com.example.data.local.entities.InsuranceClaimEntity
import com.example.data.local.entities.InsurancePolicyEntity
import com.example.data.local.entities.MedicineInventoryEntity
import com.example.data.local.entities.MilkCoopLedgerEntity
import com.example.data.local.entities.PregnancyLossRecordEntity
import com.example.data.local.entities.PregnancyTestEntity
import com.example.data.local.entities.ProductionRecordEntity
import com.example.data.local.entities.SyncConflictEntity
import com.example.data.local.entities.TransitionMonitoringLogEntity
import com.example.data.local.entities.TrustedDeviceEntity
import com.example.data.local.entities.UserPreferencesEntity
import com.example.data.local.entities.VaccinationRecordEntity
import com.example.data.repository.AiStreamState
import com.example.data.repository.SyncSummary
import com.example.di.AppContainer
import com.example.domain.alerts.AlertEvaluator
import com.example.domain.alerts.LiveAlertItem
import com.example.domain.search.GlobalSearchResult
import com.example.domain.search.PhoneticTransliterator
import com.example.domain.search.SearchScope
import com.example.domain.validation.BatchRollbackManager
import com.example.ui.theme.DairyFormatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class DairySathiViewModel(val container: AppContainer) : ViewModel() {

    val activeFarmerId: StateFlow<String> = container.prefs.activeFarmerIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, DataStorePrefs.LOCAL_DEFAULT_FARMER_ID)

    val onboardingDone: StateFlow<Boolean?> = container.prefs.onboardingDoneFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val spotlightDone: StateFlow<Boolean?> = container.prefs.spotlightDoneFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val devUnlocked: StateFlow<Boolean> = container.prefs.devUnlockedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BuildConfig.DEBUG)

    val farmerProfile: StateFlow<FarmerEntity?> = activeFarmerId
        .flatMapLatest { container.db.coreDao().observeFarmer(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val userPrefs: StateFlow<UserPreferencesEntity> = activeFarmerId
        .flatMapLatest { container.db.coreDao().observePreferences(it) }
        .combine(activeFarmerId) { p, id -> p ?: UserPreferencesEntity(farmerId = id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferencesEntity())

    val activeAnimals: StateFlow<List<AnimalEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observeActiveAnimals(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val archivedAnimals: StateFlow<List<AnimalEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observeArchivedAnimals(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pagedAnimals: Flow<PagingData<AnimalEntity>> = activeFarmerId.flatMapLatest { id ->
        Pager(PagingConfig(pageSize = 25, enablePlaceholders = false)) {
            container.db.herdBreedingDao().pagingActiveAnimals(id)
        }.flow
    }.cachedIn(viewModelScope)

    val customGroups: StateFlow<List<CustomGroupEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observeCustomGroups(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val heatRecords: StateFlow<List<HeatRecordEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observeHeatRecords(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val aiRecords: StateFlow<List<AiRecordEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observeAiRecords(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pregnancyTests: StateFlow<List<PregnancyTestEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observePregnancyTests(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val transitionLogs: StateFlow<List<TransitionMonitoringLogEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observeTransitionLogs(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pregnancyLosses: StateFlow<List<PregnancyLossRecordEntity>> = activeFarmerId
        .flatMapLatest { container.db.herdBreedingDao().observePregnancyLosses(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val vaccinations: StateFlow<List<VaccinationRecordEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeVaccinations(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val healthEpisodes: StateFlow<List<HealthEpisodeEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeHealthEpisodes(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val medicines: StateFlow<List<MedicineInventoryEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeMedicines(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val evpProtocols: StateFlow<List<EvpProtocolEntity>> = container.db.healthMilkFinanceDao()
        .observeEvpProtocols()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val productions: StateFlow<List<ProductionRecordEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeProductions(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val coopLedger: StateFlow<List<MilkCoopLedgerEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeCoopLedger(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val financialCategories: StateFlow<List<FinancialCategoryEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeFinancialCategories(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val transactions: StateFlow<List<FinancialTransactionEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeTransactions(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val debts: StateFlow<List<DebtRecordEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeDebts(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val feedStock: StateFlow<List<FeedStockEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeFeedStock(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val policies: StateFlow<List<InsurancePolicyEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observePolicies(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val claims: StateFlow<List<InsuranceClaimEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeClaims(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activities: StateFlow<List<ActivityEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeActivities(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pendingSyncCount: StateFlow<Int> = activeFarmerId
        .flatMapLatest { container.db.coreDao().observePendingSyncCount(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val syncConflicts: StateFlow<List<SyncConflictEntity>> = activeFarmerId
        .flatMapLatest { container.db.coreDao().observeActiveConflicts(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trashItems: StateFlow<List<DeletionMetadataEntity>> = activeFarmerId
        .flatMapLatest { container.db.coreDao().observeTrash(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dismissedAlerts: StateFlow<List<DismissedAlertArchiveEntity>> = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeDismissedAlerts(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val integrityLogs: StateFlow<List<DataIntegrityLogEntity>> = activeFarmerId
        .flatMapLatest { container.db.coreDao().observeIntegrityLogs(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trustedDevices: StateFlow<List<TrustedDeviceEntity>> = activeFarmerId
        .flatMapLatest { container.db.coreDao().observeTrustedDevices(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val persistedAlerts = activeFarmerId
        .flatMapLatest { container.db.healthMilkFinanceDao().observeActiveAlerts(it) }

    val liveAlerts: StateFlow<List<LiveAlertItem>> = combine(
        activeAnimals,
        aiRecords,
        healthEpisodes,
        vaccinations,
        combine(policies, pregnancyLosses, persistedAlerts) { p, l, pa -> Triple(p, l, pa) }
    ) { animals, ais, eps, vax, extra ->
        AlertEvaluator.evaluateLiveAlerts(
            animals = animals,
            aiRecords = ais,
            episodes = eps,
            vaccinations = vax,
            policies = extra.first,
            losses = extra.second,
            persistedAlerts = extra.third
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val batchRollbackManager = BatchRollbackManager(viewModelScope)

    private val _searchResults = MutableStateFlow(GlobalSearchResult())
    val searchResults: StateFlow<GlobalSearchResult> = _searchResults.asStateFlow()

    private val _aiState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val aiState: StateFlow<AiStreamState> = _aiState.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _pinLocked = MutableStateFlow(false)
    val pinLocked: StateFlow<Boolean> = _pinLocked.asStateFlow()

    init {
        viewModelScope.launch {
            container.ensureLocalSeedInitialized()
            val prefs = container.db.coreDao().getPreferences(activeFarmerId.value)
            if (prefs?.pinLockEnabled == true && container.appLockManager.hasPinConfigured()) {
                _pinLocked.value = true
            }
        }
    }

    fun unlockPinSession() {
        _pinLocked.value = false
        viewModelScope.launch { container.prefs.updateLastActiveMs() }
    }

    fun triggerSearch(query: String, scope: SearchScope = SearchScope.ALL, recordHistory: Boolean = false) {
        viewModelScope.launch {
            _searchResults.value = container.searchEngine.search(activeFarmerId.value, query, scope, recordHistory)
        }
    }

    fun askGeminiAdvisor(prompt: String, animalId: String? = null) {
        viewModelScope.launch {
            val id = activeFarmerId.value
            val lang = userPrefs.value.languageCode
            val txns = transactions.value
            val inc = txns.filter { it.track == com.example.data.local.TransactionTrack.INCOME }.sumOf { it.amount }
            val exp = txns.filter { it.track == com.example.data.local.TransactionTrack.EXPENSE }.sumOf { it.amount }
            container.geminiAiRepository.streamDairyAdvisor(id, prompt, lang, animalId, inc, exp)
                .collect { _aiState.value = it }
        }
    }

    fun signInWithGoogle(context: Context, onResult: (Result<String>) -> Unit = {}) {
        viewModelScope.launch {
            val authRes = container.authSessionManager.signInInteractive(context)
            if (authRes.isSuccess) {
                val user = authRes.getOrThrow()
                container.syncEngine.promoteLocalFarmerToGoogleUid(user.uid, user.email)
                val summary = container.syncEngine.runFullSync(user.uid)
                _syncMessage.value = "Synced ${summary.uploadedCount} items with Google Cloud."
                onResult(Result.success(user.uid))
            } else {
                onResult(Result.failure(authRes.exceptionOrNull() ?: Exception("Google Sign-In cancelled")))
            }
        }
    }

    fun signOutGoogle(context: Context) {
        viewModelScope.launch {
            container.authSessionManager.signOut(context) {
                container.prefs.setActiveFarmerId(DataStorePrefs.LOCAL_DEFAULT_FARMER_ID)
            }
            _syncMessage.value = "Signed out; switched to offline local storage."
        }
    }

    fun triggerManualSync(onDone: (SyncSummary) -> Unit = {}) {
        viewModelScope.launch {
            val summary = container.syncEngine.runFullSync(activeFarmerId.value)
            _syncMessage.value = when {
                summary.skippedOfflineOrSignedOut -> "Local mode active — sign in with Google anytime to cloud-sync."
                summary.errorMessage != null -> summary.errorMessage
                else -> "Sync complete: ${summary.uploadedCount} uploaded, ${summary.conflictsDetected} conflicts."
            }
            onDone(summary)
        }
    }

    fun saveAnimal(
        existing: AnimalEntity?,
        earTag: String,
        name: String,
        species: Species,
        breed: String,
        status: AnimalStatus,
        lactation: Int,
        dobMs: Long?,
        weightKg: Double?,
        photoUri: Uri?,
        notes: String,
        onDone: (Result<AnimalEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val fId = activeFarmerId.value
            val cleanTag = DairyFormatters.maskNddbTag(earTag)
            if (cleanTag.isBlank() || name.isBlank()) {
                onDone(Result.failure(IllegalArgumentException("Ear Tag and Animal Name are required.")))
                return@launch
            }
            val duplicate = container.db.herdBreedingDao().findAnimalByAnyTag(fId, cleanTag)
            if (duplicate != null && duplicate.animalId != existing?.animalId) {
                onDone(Result.failure(IllegalStateException("Ear Tag $cleanTag already belongs to ${duplicate.name}.")))
                return@launch
            }
            val storedPhoto = photoUri?.let { container.mediaStorageManager.compressAndSavePhoto(it, "ani").getOrNull() }
            val animal = (existing ?: AnimalEntity(farmerId = fId, earTag = cleanTag, name = name)).copy(
                earTag = cleanTag,
                name = name.trim(),
                phoneticTokens = PhoneticTransliterator.buildAnimalPhoneticTokens(name, cleanTag, breed),
                species = species,
                breed = breed.trim(),
                status = status,
                lactationNumber = lactation,
                dobEpochMs = dobMs,
                weightKg = weightKg,
                primaryPhotoPath = storedPhoto?.fullPath ?: existing?.primaryPhotoPath,
                microThumbBase64 = storedPhoto?.microThumbBase64 ?: existing?.microThumbBase64,
                notes = notes.trim()
            )
            container.db.herdBreedingDao().upsertAnimal(animal)
            container.syncEngine.enqueueChange(
                farmerId = fId,
                collectionName = "animals",
                docId = animal.animalId,
                priority = 2,
                payloadFields = mapOf("earTag" to animal.earTag, "name" to animal.name, "status" to animal.status.name),
                isMockData = animal.isMockData
            )
            onDone(Result.success(animal))
        }
    }

    fun updatePreferences(transform: (UserPreferencesEntity) -> UserPreferencesEntity) {
        viewModelScope.launch {
            val current = userPrefs.value
            val updated = transform(current)
            container.db.coreDao().upsertPreferences(updated)
            DairyFormatters.setAppLocale(updated.languageCode)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DairySathiViewModel(container) as T
            }
        }
    }
}
