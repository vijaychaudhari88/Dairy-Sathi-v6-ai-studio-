package com.example.data.local.entities

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.Base62IdGenerator
import com.example.data.local.HealthOutcome
import com.example.data.local.HealthSeverity
import com.example.data.local.SyncMetadata

// #13 VaccinationRecords (Compound Index #4 & Batch Camp support)
@Entity(
    tableName = "vaccination_records",
    indices = [
        Index(value = ["farmerId", "animalId", "vaccineCode", "administeredAt"]),
        Index(value = ["farmerId", "batchCampId"])
    ]
)
data class VaccinationRecordEntity(
    @PrimaryKey val vaccinationId: String = Base62IdGenerator.newId("vax"),
    val farmerId: String,
    val animalId: String,
    val vaccineCode: String,
    val vaccineName: String,
    val administeredAt: Long,
    val nextDueDateMs: Long? = null,
    val batchNumber: String? = null,
    val batchCampId: String? = null,
    val route: String = "SC",
    val administeredBy: String = "",
    val cost: Double = 0.0,
    val adverseReaction: String? = null,
    val linkedInventoryId: String? = null,
    val doseMlUsed: Double = 2.0,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #14 DewormingRecords (7-Dose Calf Intensive Track + Anthelmintic Withdrawal)
@Entity(
    tableName = "deworming_records",
    indices = [Index(value = ["farmerId", "animalId", "administeredAt"])]
)
data class DewormingRecordEntity(
    @PrimaryKey val dewormingId: String = Base62IdGenerator.newId("dwm"),
    val farmerId: String,
    val animalId: String,
    val saltName: String, // Levamisole, Albendazole, Fenbendazole, Ivermectin
    val administeredAt: Long,
    val calfDoseNumber: Int? = null, // 1..7 for calves <= 6m
    val nextDueDateMs: Long,
    val milkWithdrawalDays: Int = 0,
    val milkWithdrawalUntil: Long? = null,
    val cost: Double = 0.0,
    val linkedInventoryId: String? = null,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #15 DehorningRecords (Cow-Only 28..150d Welfare & Pain Gate)
@Entity(
    tableName = "dehorning_records",
    indices = [Index(value = ["farmerId", "animalId"], unique = true)]
)
data class DehorningRecordEntity(
    @PrimaryKey val dehorningId: String = Base62IdGenerator.newId("dhn"),
    val farmerId: String,
    val animalId: String,
    val performedAt: Long,
    val ageDaysAtProcedure: Int,
    val method: String = "CAUSTIC_PASTE", // CAUSTIC_PASTE, HOT_IRON, SURGICAL
    val painControlType: String = "LOCAL_ANESTHESIA", // LOCAL_ANESTHESIA, MELOXICAM, BOTH, NONE
    val painConfirmTyped: String? = null,
    val cost: Double = 0.0,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #16 HealthEpisodes (Parent Clinical Case, Compound Index #10)
@Entity(
    tableName = "health_episodes",
    indices = [Index(value = ["farmerId", "animalId", "outcome", "startedAt"])]
)
data class HealthEpisodeEntity(
    @PrimaryKey val episodeId: String = Base62IdGenerator.newId("hep"),
    val farmerId: String,
    val animalId: String,
    val conditionName: String,
    val conditionCode: String = "GENERAL",
    val severity: HealthSeverity = HealthSeverity.MODERATE,
    val outcome: HealthOutcome = HealthOutcome.ONGOING,
    val isChronicMastitis: Boolean = false,
    val isNotifiableDisease: Boolean = false,
    val startedAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
    val totalEpisodeCost: Double = 0.0,
    val evpProtocolId: String? = null,
    val symptomsJson: String = "[]",
    val photoPathsJson: String = "[]",
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #17 TreatmentRecords (Mutable Child of HealthEpisode)
@Entity(
    tableName = "treatment_records",
    indices = [Index(value = ["farmerId", "episodeId", "treatedAt"]), Index(value = ["farmerId", "animalId", "treatedAt"])]
)
data class TreatmentRecordEntity(
    @PrimaryKey val treatmentId: String = Base62IdGenerator.newId("trt"),
    val farmerId: String,
    val episodeId: String,
    val animalId: String,
    val treatedAt: Long = System.currentTimeMillis(),
    val medicineName: String,
    val linkedInventoryId: String? = null,
    val dosageMlOrUnits: Double = 0.0,
    val milkWithdrawalDays: Int = 0,
    val milkWithdrawalUntil: Long? = null,
    val vetName: String = "",
    val temperatureF: Double? = null,
    val cost: Double = 0.0,
    val isCloseUpAnomaly: Boolean = false,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #18 MedicineInventory (Open-Vial Fractional Stock)
@Entity(
    tableName = "medicine_inventory",
    indices = [Index(value = ["farmerId", "expiryDateMs"])]
)
data class MedicineInventoryEntity(
    @PrimaryKey val inventoryId: String = Base62IdGenerator.newId("med"),
    val farmerId: String,
    val commercialName: String,
    val genericSalt: String,
    val category: String = "ANTIBIOTIC",
    val batchNumber: String = "",
    val expiryDateMs: Long,
    val packVolumeMl: Double = 100.0,
    val remainingStockMl: Double = 100.0,
    val openVialRemainingMl: Double = 0.0,
    val defaultWithdrawalDays: Int = 0,
    val unitCost: Double = 0.0,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)
