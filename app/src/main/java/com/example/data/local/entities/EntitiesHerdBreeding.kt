package com.example.data.local.entities

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.AnimalStatus
import com.example.data.local.Base62IdGenerator
import com.example.data.local.CloseUpAnomalyType
import com.example.data.local.Gender
import com.example.data.local.PregnancyLossType
import com.example.data.local.Species
import com.example.data.local.SyncMetadata

// #5 Animals (Compound Indexes #6, #7, #8)
@Entity(
    tableName = "animals",
    indices = [
        Index(value = ["farmerId", "status", "species"]),
        Index(value = ["farmerId", "earTag"], unique = true),
        Index(value = ["farmerId", "customGroupId", "status"]),
        Index(value = ["farmerId", "quarantineFlag", "status"])
    ]
)
data class AnimalEntity(
    @PrimaryKey val animalId: String = Base62IdGenerator.newId("ani"),
    val farmerId: String,
    val earTag: String,
    val previousTagsJson: String = "[]",
    val name: String,
    val phoneticTokens: String = "",
    val species: Species = Species.COW,
    val breed: String = "Gir",
    val gender: Gender = Gender.FEMALE,
    val status: AnimalStatus = AnimalStatus.MILKING,
    val dobEpochMs: Long? = null,
    val dobConfidenceDots: Int = 3,
    val acquiredDateMs: Long = System.currentTimeMillis(),
    val isPurchased: Boolean = false,
    val purchasePrice: Double? = null,
    val isGrandfathered: Boolean = false,
    val damId: String? = null,
    val sireId: String? = null,
    val lactationNumber: Int = 1,
    val isPregnantConfirmed: Boolean = false,
    val expectedCalvingDateMs: Long? = null,
    val expectedDryOffDateMs: Long? = null,
    val lastHeatDateMs: Long? = null,
    val nextExpectedHeatDateMs: Long? = null,
    val lastAiDateMs: Long? = null,
    val lastCalvingDateMs: Long? = null,
    val dryOffDateMs: Long? = null,
    val transitionDietStartedAt: Long? = null,
    val consecutiveAiFailures: Int = 0,
    val repeatBreederFlag: Boolean = false,
    val weightKg: Double? = null,
    val customGroupId: String? = null,
    val quarantineFlag: Boolean = false,
    val quarantineReason: String? = null,
    val activeMilkSafeDate: Long? = null,
    val milkWithdrawalReason: String? = null,
    val healthScore: Int = 100,
    val primaryPhotoPath: String? = null,
    val microThumbBase64: String? = null,
    val statusChangedDateMs: Long? = null,
    val statusChangeReason: String? = null,
    val salePrice: Double? = null,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #6 CustomGroups (3-Tier Smart, Operational, User Groups)
@Entity(
    tableName = "custom_groups",
    indices = [Index(value = ["farmerId", "tier"])]
)
data class CustomGroupEntity(
    @PrimaryKey val groupId: String = Base62IdGenerator.newId("grp"),
    val farmerId: String,
    val name: String,
    val tier: Int = 3, // 1=SystemSmart, 2=OperationalPreset, 3=UserCustom
    val swatchColorHex: String = "#1D4ED8",
    val isSystemSmart: Boolean = false,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #7 HeatRecords (Compound Index #9)
@Entity(
    tableName = "heat_records",
    indices = [Index(value = ["farmerId", "animalId", "heatDetectedAt"])]
)
data class HeatRecordEntity(
    @PrimaryKey val heatId: String = Base62IdGenerator.newId("ht"),
    val farmerId: String,
    val animalId: String,
    val heatDetectedAt: Long,
    val intensityWeight: Double = 1.0, // 1.5 Strong, 1.0 Normal, 0.7 Weak, 0.5 Silent
    val symptomsJson: String = "[]",
    val optimalAiStartMs: Long,
    val optimalAiEndMs: Long,
    val cycleIntervalDays: Int? = null,
    val notes: String = "",
    val isAutoLinkedFromAi: Boolean = false,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #8 AiRecords (36h Split & Auto-Fail Engine)
@Entity(
    tableName = "ai_records",
    indices = [
        Index(value = ["farmerId", "animalId", "aiTimestamp"]),
        Index(value = ["farmerId", "pdResult", "expectedPdDate"])
    ]
)
data class AiRecordEntity(
    @PrimaryKey val aiId: String = Base62IdGenerator.newId("ai"),
    val farmerId: String,
    val animalId: String,
    val linkedHeatId: String? = null,
    val aiTimestamp: Long,
    val semenStrawId: String? = null,
    val bullNameOrSire: String = "",
    val technicianName: String? = null,
    val technicianPhone: String? = null,
    val aiCost: Double = 0.0,
    val isNaturalService: Boolean = false,
    val isSplitInsemination: Boolean = false,
    val splitSecondAiTimestamp: Long? = null,
    val pdResult: String = "PENDING", // PENDING, POSITIVE, NEGATIVE, DOUBTFUL, AUTO_FAILED
    val pdResultMethod: String? = null,
    val autoFailedByAiId: String? = null,
    val expectedPdDate: Long,
    val expectedCalvingDate: Long,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #9 PregnancyTests
@Entity(
    tableName = "pregnancy_tests",
    indices = [Index(value = ["farmerId", "animalId", "testDate"])]
)
data class PregnancyTestEntity(
    @PrimaryKey val testId: String = Base62IdGenerator.newId("pd"),
    val farmerId: String,
    val animalId: String,
    val linkedAiId: String? = null,
    val testDate: Long,
    val result: String, // POSITIVE, NEGATIVE, DOUBTFUL
    val method: String = "PALPATION",
    val testedBy: String = "",
    val cost: Double = 0.0,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #10 CalvingRecords
@Entity(
    tableName = "calving_records",
    indices = [Index(value = ["farmerId", "damAnimalId", "calvingDate"])]
)
data class CalvingRecordEntity(
    @PrimaryKey val calvingId: String = Base62IdGenerator.newId("clv"),
    val farmerId: String,
    val damAnimalId: String,
    val calvingDate: Long,
    val ease: String = "NORMAL", // NORMAL, ASSISTED, DYSTOCIA
    val isTwins: Boolean = false,
    val primaryCalfId: String? = null,
    val secondaryCalfId: String? = null,
    val colostrumConfirmed: Boolean = true,
    val lactationAtCalving: Int = 1,
    val vetCost: Double = 0.0,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #11 TransitionMonitoringLogs (V11.10 Close-Up Exception Engine, Index #24)
@Entity(
    tableName = "transition_monitoring_logs",
    indices = [Index(value = ["farmerId", "animalId", "loggedAt"])]
)
data class TransitionMonitoringLogEntity(
    @PrimaryKey val logId: String = Base62IdGenerator.newId("trn"),
    val farmerId: String,
    val animalId: String,
    val loggedAt: Long = System.currentTimeMillis(),
    val daysBeforeCalving: Int = 21,
    val eventKind: String = "RATION_STARTED", // FEED_PROCURED, RATION_STARTED, ANOMALY_REPORTED, BUNK_BCS_OPT_IN
    val anomalyType: CloseUpAnomalyType? = null,
    val bcsScore: Double? = null,
    val emptyBunkFlag: Boolean = false,
    val ketosisRiskLevel: String = "LOW",
    val dystociaRiskLevel: String = "LOW",
    val linkedTreatmentId: String? = null,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #12 PregnancyLossRecords (PLM v3.4.0 Append-Only, Index #21 30d Epidemic Scan)
@Entity(
    tableName = "pregnancy_loss_records",
    indices = [
        Index(value = ["farmerId", "lossDate"]),
        Index(value = ["farmerId", "animalId", "lossDate"])
    ]
)
data class PregnancyLossRecordEntity(
    @PrimaryKey val lossId: String = Base62IdGenerator.newId("plm"),
    val farmerId: String,
    val animalId: String,
    val lossDate: Long,
    val lossType: PregnancyLossType,
    val gestationDaysAtLoss: Int = 0,
    val survivingTwinCalfId: String? = null,
    val uterineProlapseEmergency: Boolean = false,
    val placentaRetainedFlag: Boolean = false,
    val retainedPlacentaTimerScheduledAt: Long? = null,
    val biohazardDisposalConfirmed: Boolean = false,
    val brucellosisLabResult: String = "NOT_TESTED", // NOT_TESTED, PENDING, NEGATIVE, POSITIVE
    val vetName: String? = null,
    val treatmentCost: Double = 0.0,
    val statusHistoryJson: String = "[]",
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)
