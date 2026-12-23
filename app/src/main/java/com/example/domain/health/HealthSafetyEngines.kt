package com.example.domain.health

import androidx.room.withTransaction
import com.example.data.local.ActivityType
import com.example.data.local.AnimalStatus
import com.example.data.local.Base62IdGenerator
import com.example.data.local.DairySathiDatabase
import com.example.data.local.HealthOutcome
import com.example.data.local.HealthSeverity
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.DehorningRecordEntity
import com.example.data.local.entities.DewormingRecordEntity
import com.example.data.local.entities.EvpProtocolEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.HealthEpisodeEntity
import com.example.data.local.entities.MedicineInventoryEntity
import com.example.data.local.entities.TreatmentRecordEntity
import com.example.data.local.entities.VaccinationRecordEntity
import com.example.data.local.seed.VaccineProtocolDto
import com.example.data.repository.SyncEngine
import com.example.domain.validation.ValidationFirewall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class HealthScoreBreakdown(
    val score: Int,
    val openClinicalDeduction: Int,
    val overdueVaccineDeduction: Int,
    val severeHistoryDeduction: Int,
    val repeatBreederDeduction: Int,
    val chronicMastitisDeduction: Int
)

object HealthScoreCalculator {
    private const val DAY_MS = 86_400_000L

    fun calculate(
        animal: AnimalEntity,
        episodes: List<HealthEpisodeEntity>,
        vaccinations: List<VaccinationRecordEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): HealthScoreBreakdown {
        val openEpisodes = episodes.filter { it.animalId == animal.animalId && it.outcome == HealthOutcome.ONGOING }
        val openClinical = minOf(30, openEpisodes.size * 15)
        val overdueVax = minOf(15, vaccinations.count {
            it.animalId == animal.animalId && it.nextDueDateMs != null && it.nextDueDateMs < nowMs
        } * 5)
        val recentSevere = minOf(20, episodes.count {
            it.animalId == animal.animalId &&
                (it.severity == HealthSeverity.SEVERE || it.severity == HealthSeverity.CRITICAL) &&
                (nowMs - it.startedAt) <= 90L * DAY_MS
        } * 10)
        val repeatPenalty = if (animal.repeatBreederFlag) 10 else 0
        val mastitisPenalty = if (episodes.any { it.animalId == animal.animalId && it.isChronicMastitis }) 15 else 0

        val total = (100 - openClinical - overdueVax - recentSevere - repeatPenalty - mastitisPenalty).coerceIn(0, 100)
        return HealthScoreBreakdown(
            score = total,
            openClinicalDeduction = openClinical,
            overdueVaccineDeduction = overdueVax,
            severeHistoryDeduction = recentSevere,
            repeatBreederDeduction = repeatPenalty,
            chronicMastitisDeduction = mastitisPenalty
        )
    }

    /**
     * MAX() Milk Withdrawal Lock: Only extends withdrawal date; never shrinks an existing longer drug hold.
     */
    fun computeSafeMilkDateMax(
        currentSafeDateMs: Long?,
        treatedAtMs: Long,
        withdrawalDays: Int
    ): Long? {
        if (withdrawalDays <= 0) return currentSafeDateMs
        val candidate = treatedAtMs + withdrawalDays * DAY_MS
        return max(currentSafeDateMs ?: 0L, candidate)
    }

    /**
     * Calf 7-Dose Intensive Deworming Schedule (Day 14, 42, 70, 98, 126, 154, 182) vs 90-day adult cycle.
     */
    fun nextDewormingDueMs(animal: AnimalEntity, administeredAtMs: Long, previousDosesCount: Int): Long {
        return if (animal.status == AnimalStatus.CALF && previousDosesCount < 6) {
            administeredAtMs + 28L * DAY_MS
        } else {
            administeredAtMs + 90L * DAY_MS
        }
    }

    /**
     * EVP Ethno-Veterinary Exclusion Gatekeeper: Severe sepsis, prolapse, snakebite, fractures require Vet immediately.
     */
    fun isEvpBlockedByRedCord(conditionText: String): Boolean {
        val q = conditionText.lowercase()
        val redTokens = listOf("prolapse", "snake", "hemorrhag", "bleed", "choking", "bloat severe", "fracture", "convulsion", "downer", "sepsis", "rabies")
        return redTokens.any { it in q }
    }
}

class HealthRepository(
    private val db: DairySathiDatabase,
    private val syncEngine: SyncEngine
) {
    /**
     * Supports Batch Vaccination Camp up to 50 animals in a single atomic transaction,
     * automatically checking pregnant/male calves against Brucellosis hard blocks.
     */
    suspend fun administerVaccinationCamp(
        farmerId: String,
        selectedAnimals: List<AnimalEntity>,
        protocol: VaccineProtocolDto,
        administeredAtMs: Long,
        batchNumber: String?,
        administeredBy: String,
        totalCampCost: Double,
        linkedInventory: MedicineInventoryEntity? = null
    ): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        val eligible = mutableListOf<AnimalEntity>()
        val skipped = mutableListOf<String>()

        selectedAnimals.take(50).forEach { animal ->
            if (protocol.code.equals("BRUCELLOSIS", ignoreCase = true)) {
                val block = ValidationFirewall.validateBrucellosisVaccineEligibility(animal)
                if (block != null && block.severity == com.example.domain.validation.FirewallSeverity.HARD_BLOCK) {
                    skipped += "${animal.name} (${animal.earTag}): ${block.message}"
                    return@forEach
                }
            }
            eligible += animal
        }
        if (eligible.isEmpty()) return@withContext 0 to skipped

        val campId = Base62IdGenerator.newId("camp")
        val perCowCost = totalCampCost / eligible.size
        val nextDue = if (protocol.intervalDays > 0) administeredAtMs + protocol.intervalDays * 86_400_000L else null
        val isMockBatch = eligible.any { it.isMockData }

        val records = eligible.map { animal ->
            VaccinationRecordEntity(
                farmerId = farmerId,
                animalId = animal.animalId,
                vaccineCode = protocol.code,
                vaccineName = protocol.nameEn,
                administeredAt = administeredAtMs,
                nextDueDateMs = nextDue,
                batchNumber = batchNumber,
                batchCampId = campId,
                administeredBy = administeredBy,
                cost = perCowCost,
                linkedInventoryId = linkedInventory?.inventoryId,
                isMockData = animal.isMockData
            )
        }

        db.withTransaction {
            db.healthMilkFinanceDao().upsertVaccinations(records)
            if (linkedInventory != null) {
                val usedMl = eligible.size * 2.0
                val newOpen = (linkedInventory.openVialRemainingMl - usedMl).coerceAtLeast(0.0)
                val newStock = (linkedInventory.remainingStockMl - usedMl).coerceAtLeast(0.0)
                db.healthMilkFinanceDao().upsertMedicine(
                    linkedInventory.copy(openVialRemainingMl = newOpen, remainingStockMl = newStock)
                )
            }
            if (totalCampCost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_health",
                        leafCategoryId = "exp_health_leaf_2",
                        amount = totalCampCost,
                        transactionDate = administeredAtMs,
                        animalId = if (eligible.size == 1) eligible.first().animalId else null,
                        vendorOrParty = administeredBy.ifBlank { null },
                        isAutoGenerated = true,
                        sourceRecordId = campId,
                        sourceCollection = "vaccination_records",
                        notes = "${protocol.nameEn} camp (${eligible.size} head)",
                        isMockData = isMockBatch
                    )
                )
            }
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = if (eligible.size == 1) eligible.first().animalId else null,
                    activityType = ActivityType.VACCINATION_GIVEN,
                    title = "${protocol.nameEn} given (${eligible.size} head)",
                    subtitle = "Next due: ${com.example.ui.theme.DairyFormatters.formatDate(nextDue)}",
                    relatedRecordId = campId,
                    isMockData = isMockBatch
                )
            )
        }
        records.forEach { r ->
            syncEngine.enqueueChange(farmerId, "vaccination_records", r.vaccinationId, 3, mapOf("animalId" to r.animalId, "vaccineCode" to r.vaccineCode), isMockData = r.isMockData)
        }
        eligible.size to skipped
    }

    suspend fun logDehorning(
        farmerId: String,
        animal: AnimalEntity,
        performedAtMs: Long,
        method: String,
        painControlType: String,
        painConfirmTyped: String?,
        cost: Double,
        notes: String = ""
    ): Result<DehorningRecordEntity> = withContext(Dispatchers.IO) {
        val check = ValidationFirewall.validateDehorning(animal, performedAtMs, painControlType)
        if (check.severity == com.example.domain.validation.FirewallSeverity.HARD_BLOCK) {
            return@withContext Result.failure(IllegalArgumentException(check.message))
        }
        val ageDays = animal.dobEpochMs?.let { ((performedAtMs - it) / 86_400_000L).toInt() } ?: 60
        val record = DehorningRecordEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            performedAt = performedAtMs,
            ageDaysAtProcedure = ageDays,
            method = method,
            painControlType = painControlType,
            painConfirmTyped = painConfirmTyped,
            cost = cost,
            notes = notes,
            isMockData = animal.isMockData
        )
        db.withTransaction {
            db.healthMilkFinanceDao().upsertDehornings(listOf(record))
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    activityType = ActivityType.DEHORNING_GIVEN,
                    title = "Disbudding/Dehorning: ${animal.name}",
                    subtitle = "$method • Pain control: $painControlType",
                    relatedRecordId = record.dehorningId,
                    isMockData = animal.isMockData
                )
            )
        }
        Result.success(record)
    }

    suspend fun logDeworming(
        farmerId: String,
        animal: AnimalEntity,
        saltName: String,
        administeredAtMs: Long,
        milkWithdrawalDays: Int,
        doseNumber: Int?,
        cost: Double,
        notes: String = ""
    ): DewormingRecordEntity = withContext(Dispatchers.IO) {
        val nextDue = HealthScoreCalculator.nextDewormingDueMs(animal, administeredAtMs, (doseNumber ?: 1) - 1)
        val safeUntil = HealthScoreCalculator.computeSafeMilkDateMax(animal.activeMilkSafeDate, administeredAtMs, milkWithdrawalDays)
        val record = DewormingRecordEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            saltName = saltName,
            administeredAt = administeredAtMs,
            calfDoseNumber = doseNumber,
            nextDueDateMs = nextDue,
            milkWithdrawalDays = milkWithdrawalDays,
            milkWithdrawalUntil = if (milkWithdrawalDays > 0) administeredAtMs + milkWithdrawalDays * 86_400_000L else null,
            cost = cost,
            notes = notes,
            isMockData = animal.isMockData
        )
        db.withTransaction {
            db.healthMilkFinanceDao().upsertDewormings(listOf(record))
            if (safeUntil != null && safeUntil != animal.activeMilkSafeDate) {
                db.herdBreedingDao().upsertAnimal(
                    animal.copy(activeMilkSafeDate = safeUntil, milkWithdrawalReason = "Deworming ($saltName)")
                )
            }
            if (cost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_health",
                        leafCategoryId = "exp_health_leaf_3",
                        amount = cost,
                        transactionDate = administeredAtMs,
                        animalId = animal.animalId,
                        isAutoGenerated = true,
                        sourceRecordId = record.dewormingId,
                        sourceCollection = "deworming_records",
                        notes = "Deworming ($saltName): ${animal.earTag}",
                        isMockData = animal.isMockData
                    )
                )
            }
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    activityType = ActivityType.DEWORMING_GIVEN,
                    title = "Deworming ($saltName): ${animal.name}",
                    subtitle = "Next due: ${com.example.ui.theme.DairyFormatters.formatDate(nextDue)}",
                    relatedRecordId = record.dewormingId,
                    isMockData = animal.isMockData
                )
            )
        }
        record
    }

    /**
     * Records a Clinical Episode + Treatment with Open-Vial Inventory deduction,
     * MAX() Milk Withdrawal Lock, Notifiable Quarantine lock, and Transition auto-tagging.
     */
    suspend fun logEpisodeWithTreatment(
        farmerId: String,
        animal: AnimalEntity,
        conditionName: String,
        severity: HealthSeverity,
        isNotifiable: Boolean,
        medicineName: String,
        dosageMl: Double,
        milkWithdrawalDays: Int,
        vetName: String,
        cost: Double,
        linkedInventory: MedicineInventoryEntity? = null,
        existingEpisode: HealthEpisodeEntity? = null,
        evpProtocol: EvpProtocolEntity? = null,
        notes: String = ""
    ): Pair<HealthEpisodeEntity, TreatmentRecordEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val isTransitionWindow = animal.expectedCalvingDateMs?.let { abs(it - now) <= 21L * 86_400_000L } == true ||
            animal.lastCalvingDateMs?.let { (now - it) in 0L..(21L * 86_400_000L) } == true

        val episode = (existingEpisode ?: HealthEpisodeEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            conditionName = conditionName,
            conditionCode = conditionName.uppercase().take(24),
            severity = severity,
            isChronicMastitis = conditionName.contains("mastitis", ignoreCase = true) && severity != HealthSeverity.MILD,
            isNotifiableDisease = isNotifiable,
            startedAt = now,
            evpProtocolId = evpProtocol?.evpId,
            notes = notes,
            isMockData = animal.isMockData
        )).let {
            it.copy(totalEpisodeCost = it.totalEpisodeCost + cost, severity = severity)
        }

        val withdrawalEnd = if (milkWithdrawalDays > 0) now + milkWithdrawalDays * 86_400_000L else null
        val treatment = TreatmentRecordEntity(
            farmerId = farmerId,
            episodeId = episode.episodeId,
            animalId = animal.animalId,
            treatedAt = now,
            medicineName = medicineName,
            linkedInventoryId = linkedInventory?.inventoryId,
            dosageMlOrUnits = dosageMl,
            milkWithdrawalDays = milkWithdrawalDays,
            milkWithdrawalUntil = withdrawalEnd,
            vetName = vetName,
            cost = cost,
            isCloseUpAnomaly = isTransitionWindow,
            notes = notes,
            isMockData = animal.isMockData
        )

        val nextSafeDate = HealthScoreCalculator.computeSafeMilkDateMax(animal.activeMilkSafeDate, now, milkWithdrawalDays)
        val healthPenalty = if (severity == HealthSeverity.CRITICAL || severity == HealthSeverity.SEVERE) 25 else 10
        val updatedAnimal = animal.copy(
            activeMilkSafeDate = nextSafeDate,
            milkWithdrawalReason = if (milkWithdrawalDays > 0) "$medicineName (${milkWithdrawalDays}d)" else animal.milkWithdrawalReason,
            quarantineFlag = animal.quarantineFlag || isNotifiable,
            quarantineReason = if (isNotifiable) "Notifiable: $conditionName" else animal.quarantineReason,
            healthScore = (animal.healthScore - healthPenalty).coerceIn(10, 100)
        )

        db.withTransaction {
            db.healthMilkFinanceDao().upsertHealthEpisode(episode)
            db.healthMilkFinanceDao().upsertTreatment(treatment)
            db.herdBreedingDao().upsertAnimal(updatedAnimal)

            if (linkedInventory != null && dosageMl > 0.0) {
                var openMl = linkedInventory.openVialRemainingMl
                if (openMl < dosageMl && linkedInventory.remainingStockMl > 0.0) {
                    openMl += linkedInventory.packVolumeMl
                }
                val newOpen = (openMl - dosageMl).coerceAtLeast(0.0)
                val newTotal = (linkedInventory.remainingStockMl - dosageMl).coerceAtLeast(0.0)
                db.healthMilkFinanceDao().upsertMedicine(
                    linkedInventory.copy(openVialRemainingMl = newOpen, remainingStockMl = newTotal)
                )
            }

            if (cost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_health",
                        leafCategoryId = "exp_health_leaf_1",
                        amount = cost,
                        transactionDate = now,
                        animalId = animal.animalId,
                        vendorOrParty = vetName.ifBlank { null },
                        isTransitionCost = isTransitionWindow,
                        transitionPhaseIndicator = if (isTransitionWindow) "POST_CALVING" else null,
                        isAutoGenerated = true,
                        sourceRecordId = treatment.treatmentId,
                        sourceCollection = "treatment_records",
                        notes = "$conditionName — $medicineName (${animal.earTag})",
                        isMockData = animal.isMockData
                    )
                )
            }

            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    activityType = ActivityType.HEALTH_TREATMENT_LOGGED,
                    title = "Treatment: ${animal.name} ($conditionName)",
                    subtitle = "$medicineName • Withdrawal: ${milkWithdrawalDays}d",
                    relatedRecordId = treatment.treatmentId,
                    isMockData = animal.isMockData
                )
            )
        }
        syncEngine.enqueueChange(farmerId, "health_episodes", episode.episodeId, 1, mapOf("animalId" to animal.animalId, "condition" to conditionName), isMockData = animal.isMockData)
        episode to treatment
    }
}
