package com.example.domain.breeding

import androidx.room.withTransaction
import com.example.data.local.ActivityType
import com.example.data.local.AnimalStatus
import com.example.data.local.Base62IdGenerator
import com.example.data.local.CloseUpAnomalyType
import com.example.data.local.DairySathiDatabase
import com.example.data.local.Gender
import com.example.data.local.PregnancyLossType
import com.example.data.local.Species
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AiRecordEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.CalvingRecordEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.HeatRecordEntity
import com.example.data.local.entities.PregnancyLossRecordEntity
import com.example.data.local.entities.PregnancyTestEntity
import com.example.data.local.entities.TransitionMonitoringLogEntity
import com.example.data.repository.SyncEngine
import com.example.domain.search.PhoneticTransliterator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

data class BreedingWheelStage(
    val stageName: String,
    val daysSinceAnchor: Int,
    val expectedCalvingDateMs: Long?,
    val expectedDryOffDateMs: Long?,
    val expectedPdDateMs: Long?
)

data class CalfSpec(
    val earTag: String,
    val name: String,
    val gender: Gender,
    val weightKg: Double?
)

object BreedingCalculators {
    const val DAY_MS = 86_400_000L
    const val HOUR_MS = 3_600_000L

    fun gestationDays(species: Species): Int = if (species == Species.BUFFALO) 310 else 283

    fun dryLeadDays(species: Species): Int = if (species == Species.BUFFALO) 90 else 75

    /**
     * AM/PM Breeding Window Rule + Practical Barn Clamp (7:00 AM - 7:00 PM).
     */
    fun computeOptimalAiWindow(heatDetectedAtMs: Long): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = heatDetectedAtMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val rawStart = heatDetectedAtMs + 8 * HOUR_MS
        val rawEnd = heatDetectedAtMs + 18 * HOUR_MS
        val clampedStart = clampToBarnDaylight(if (hour < 12) rawStart else heatDetectedAtMs + 10 * HOUR_MS)
        val clampedEnd = maxOf(clampedStart + 4 * HOUR_MS, clampToBarnDaylight(rawEnd))
        return clampedStart to clampedEnd
    }

    private fun clampToBarnDaylight(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val hr = cal.get(Calendar.HOUR_OF_DAY)
        when {
            hr < 7 -> {
                cal.set(Calendar.HOUR_OF_DAY, 7)
                cal.set(Calendar.MINUTE, 0)
            }
            hr >= 19 -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 7)
                cal.set(Calendar.MINUTE, 0)
            }
        }
        return cal.timeInMillis
    }

    /**
     * Weighted Cycle Length Predictor using recent heats, clamped strictly to 15..35 days.
     */
    fun predictNextHeatDateMs(heatsNewestFirst: List<HeatRecordEntity>): Long? {
        if (heatsNewestFirst.isEmpty()) return null
        val sorted = heatsNewestFirst.sortedByDescending { it.heatDetectedAt }
        if (sorted.size == 1) return sorted.first().heatDetectedAt + 21L * DAY_MS

        var weightedSum = 0.0
        var weightTotal = 0.0
        for (i in 0 until minOf(sorted.size - 1, 5)) {
            val diffDays = ((sorted[i].heatDetectedAt - sorted[i + 1].heatDetectedAt) / DAY_MS).toInt()
            if (diffDays in 15..35) {
                val w = (sorted[i].intensityWeight + 0.5) / (i + 1)
                weightedSum += diffDays * w
                weightTotal += w
            }
        }
        val cycleDays = if (weightTotal > 0.0) (weightedSum / weightTotal).roundToInt().coerceIn(15, 35) else 21
        return sorted.first().heatDetectedAt + cycleDays * DAY_MS
    }

    fun checkPedigreeInbreedingRisk(animal: AnimalEntity, allAnimals: List<AnimalEntity>, proposedBullName: String): String? {
        val bull = proposedBullName.trim()
        if (bull.isBlank()) return null
        if (animal.sireId != null) {
            val sire = allAnimals.firstOrNull { it.animalId == animal.sireId }
            if (sire != null && (sire.name.equals(bull, ignoreCase = true) || sire.earTag.equals(bull, ignoreCase = true))) {
                return "INBREEDING GUARD: '$bull' matches sire '${sire.name}'. Avoid parent-offspring mating."
            }
        }
        val maternalSire = animal.damId?.let { damId -> allAnimals.firstOrNull { it.animalId == damId }?.sireId }
            ?.let { gsId -> allAnimals.firstOrNull { it.animalId == gsId } }
        if (maternalSire != null && maternalSire.name.equals(bull, ignoreCase = true)) {
            return "INBREEDING GUARD: '$bull' matches maternal grandsire. Choose an unrelated bull."
        }
        return null
    }

    fun buildWheelStage(animal: AnimalEntity, nowMs: Long = System.currentTimeMillis()): BreedingWheelStage {
        val ecd = animal.expectedCalvingDateMs
        val dry = ecd?.let { it - dryLeadDays(animal.species) * DAY_MS }
        val anchor = animal.lastCalvingDateMs ?: animal.lastAiDateMs ?: animal.lastHeatDateMs ?: nowMs
        val days = ((nowMs - anchor) / DAY_MS).toInt().coerceAtLeast(0)
        return BreedingWheelStage(
            stageName = animal.status.name.replace('_', ' '),
            daysSinceAnchor = days,
            expectedCalvingDateMs = ecd,
            expectedDryOffDateMs = dry,
            expectedPdDateMs = animal.lastAiDateMs?.let { it + 45L * DAY_MS }
        )
    }
}

class BreedingRepository(
    private val db: DairySathiDatabase,
    private val syncEngine: SyncEngine
) {
    suspend fun logHeat(
        farmerId: String,
        animal: AnimalEntity,
        heatDetectedAtMs: Long,
        intensityWeight: Double,
        symptoms: List<String>,
        notes: String = ""
    ): HeatRecordEntity = withContext(Dispatchers.IO) {
        val prior = db.herdBreedingDao().observeHeatsForAnimal(farmerId, animal.animalId).first()
        val window = BreedingCalculators.computeOptimalAiWindow(heatDetectedAtMs)
        val cycleDays = prior.firstOrNull()?.let { ((heatDetectedAtMs - it.heatDetectedAt) / BreedingCalculators.DAY_MS).toInt() }
            ?.takeIf { it in 15..35 }

        val record = HeatRecordEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            heatDetectedAt = heatDetectedAtMs,
            intensityWeight = intensityWeight,
            symptomsJson = symptoms.joinToString(",", "[", "]") { "\"$it\"" },
            optimalAiStartMs = window.first,
            optimalAiEndMs = window.second,
            cycleIntervalDays = cycleDays,
            notes = notes,
            isMockData = animal.isMockData
        )
        val nextExpected = BreedingCalculators.predictNextHeatDateMs(listOf(record) + prior)
        val updatedAnimal = animal.copy(
            lastHeatDateMs = heatDetectedAtMs,
            nextExpectedHeatDateMs = nextExpected
        )

        db.withTransaction {
            db.herdBreedingDao().upsertHeatRecord(record)
            db.herdBreedingDao().upsertAnimal(updatedAnimal)
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    activityType = ActivityType.HEAT_LOGGED,
                    title = "Heat detected: ${animal.name} (${animal.earTag})",
                    subtitle = "Optimal AI starts ${com.example.ui.theme.DairyFormatters.formatDateTime(window.first)}",
                    relatedRecordId = record.heatId,
                    isMockData = animal.isMockData
                )
            )
        }
        syncEngine.enqueueChange(farmerId, "heat_records", record.heatId, 2, mapOf("animalId" to animal.animalId), isMockData = animal.isMockData)
        record
    }

    /**
     * Implements Split Insemination (<36h merges cleanly) & 15-Step AI Auto-Fail (>36h marks old PENDING AI AUTO_FAILED,
     * increments consecutive failures, flags Repeat Breeder at >=3).
     */
    suspend fun logAi(
        farmerId: String,
        animal: AnimalEntity,
        aiTimestampMs: Long,
        bullName: String,
        strawId: String?,
        technicianName: String?,
        aiCost: Double,
        isNaturalService: Boolean,
        notes: String = ""
    ): AiRecordEntity = withContext(Dispatchers.IO) {
        val gestMs = BreedingCalculators.gestationDays(animal.species) * BreedingCalculators.DAY_MS
        val existingPending = db.herdBreedingDao().getLatestPendingAi(farmerId, animal.animalId)
        val hoursSinceLast = existingPending?.let { abs(aiTimestampMs - it.aiTimestamp) / BreedingCalculators.HOUR_MS }

        var newFailures = animal.consecutiveAiFailures
        var resultAi: AiRecordEntity? = null

        db.withTransaction {
            val createdAi = if (existingPending != null && hoursSinceLast != null && hoursSinceLast <= 36L) {
                // Split insemination within 36 hours: double-AI cycle merge (does NOT increment failure count)
                existingPending.copy(
                    isSplitInsemination = true,
                    splitSecondAiTimestamp = aiTimestampMs,
                    aiCost = existingPending.aiCost + aiCost,
                    notes = listOf(existingPending.notes, "Split AI added: $notes").filter { it.isNotBlank() }.joinToString(" | ")
                )
            } else {
                if (existingPending != null) {
                    newFailures += 1
                    db.herdBreedingDao().upsertAiRecord(
                        existingPending.copy(pdResult = "AUTO_FAILED", autoFailedByAiId = "REPLACED")
                    )
                }
                AiRecordEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    aiTimestamp = aiTimestampMs,
                    semenStrawId = strawId,
                    bullNameOrSire = bullName,
                    technicianName = technicianName,
                    aiCost = aiCost,
                    isNaturalService = isNaturalService,
                    expectedPdDate = aiTimestampMs + 45L * BreedingCalculators.DAY_MS,
                    expectedCalvingDate = aiTimestampMs + gestMs,
                    notes = notes,
                    isMockData = animal.isMockData
                )
            }
            db.herdBreedingDao().upsertAiRecord(createdAi)
            resultAi = createdAi
            // Auto-heat companion if no recent heat logged in last 48h
            val updatedAnimal = animal.copy(
                lastAiDateMs = aiTimestampMs,
                consecutiveAiFailures = newFailures,
                repeatBreederFlag = newFailures >= 3,
                expectedCalvingDateMs = createdAi.expectedCalvingDate,
                expectedDryOffDateMs = createdAi.expectedCalvingDate - BreedingCalculators.dryLeadDays(animal.species) * BreedingCalculators.DAY_MS
            )
            db.herdBreedingDao().upsertAnimal(updatedAnimal)

            if (aiCost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_breeding",
                        leafCategoryId = "exp_breeding_leaf_1",
                        amount = aiCost,
                        transactionDate = aiTimestampMs,
                        animalId = animal.animalId,
                        vendorOrParty = technicianName,
                        isAutoGenerated = true,
                        sourceRecordId = createdAi.aiId,
                        sourceCollection = "ai_records",
                        notes = "AI / Breeding: $bullName (${animal.earTag})",
                        isMockData = animal.isMockData
                    )
                )
            }

            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    activityType = ActivityType.AI_SERVICED,
                    title = "AI logged: ${animal.name} ($bullName)",
                    subtitle = if (createdAi.isSplitInsemination) "Split insemination merged (<36h)" else "PD due in 45 days",
                    relatedRecordId = createdAi.aiId,
                    isMockData = animal.isMockData
                )
            )
        }
        val savedAi = requireNotNull(resultAi)
        syncEngine.enqueueChange(farmerId, "ai_records", savedAi.aiId, 2, mapOf("animalId" to animal.animalId), isMockData = animal.isMockData)
        savedAi
    }

    suspend fun recordPregnancyTest(
        farmerId: String,
        animal: AnimalEntity,
        testDateMs: Long,
        result: String, // POSITIVE, NEGATIVE, DOUBTFUL
        method: String,
        testedBy: String,
        cost: Double,
        notes: String = ""
    ): PregnancyTestEntity = withContext(Dispatchers.IO) {
        val pendingAi = db.herdBreedingDao().getLatestPendingAi(farmerId, animal.animalId)
        val pd = PregnancyTestEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            linkedAiId = pendingAi?.aiId,
            testDate = testDateMs,
            result = result,
            method = method,
            testedBy = testedBy,
            cost = cost,
            notes = notes,
            isMockData = animal.isMockData
        )
        db.withTransaction {
            db.herdBreedingDao().upsertPregnancyTest(pd)
            if (pendingAi != null) {
                db.herdBreedingDao().upsertAiRecord(pendingAi.copy(pdResult = result, pdResultMethod = method))
            }
            val newFailures = if (result == "POSITIVE") 0 else if (result == "NEGATIVE") animal.consecutiveAiFailures + 1 else animal.consecutiveAiFailures
            val nextStatus = when {
                result == "POSITIVE" && animal.status in setOf(AnimalStatus.HEIFER, AnimalStatus.DRY_AND_OPEN) -> AnimalStatus.PREGNANT
                result == "NEGATIVE" && animal.status == AnimalStatus.PREGNANT -> AnimalStatus.MILKING
                else -> animal.status
            }
            db.herdBreedingDao().upsertAnimal(
                animal.copy(
                    status = nextStatus,
                    isPregnantConfirmed = result == "POSITIVE",
                    consecutiveAiFailures = newFailures,
                    repeatBreederFlag = newFailures >= 3,
                    expectedCalvingDateMs = if (result == "NEGATIVE") null else (pendingAi?.expectedCalvingDate ?: animal.expectedCalvingDateMs)
                )
            )
            if (cost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_health",
                        amount = cost,
                        transactionDate = testDateMs,
                        animalId = animal.animalId,
                        isAutoGenerated = true,
                        sourceRecordId = pd.testId,
                        sourceCollection = "pregnancy_tests",
                        notes = "PD ($method - $result): ${animal.earTag}",
                        isMockData = animal.isMockData
                    )
                )
            }
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    activityType = ActivityType.PD_TESTED,
                    title = "PD $result: ${animal.name}",
                    subtitle = "$method by ${testedBy.ifBlank { "Vet" }}",
                    relatedRecordId = pd.testId,
                    isMockData = animal.isMockData
                )
            )
        }
        syncEngine.enqueueChange(farmerId, "pregnancy_tests", pd.testId, 2, mapOf("animalId" to animal.animalId, "result" to result), isMockData = animal.isMockData)
        pd
    }

    /**
     * Atomic Calving Chain: creates primary + twin CalfEntity, increments dam lactationNumber, resets failure counters,
     * updates status to MILKING/RECENTLY_CALVED, confirms colostrum, resolves alerts.
     */
    suspend fun logCalvingChain(
        farmerId: String,
        dam: AnimalEntity,
        calvingDateMs: Long,
        ease: String,
        calves: List<CalfSpec>,
        colostrumConfirmed: Boolean,
        vetCost: Double,
        notes: String = ""
    ): CalvingRecordEntity = withContext(Dispatchers.IO) {
        val createdCalves = calves.take(2).map { spec ->
            AnimalEntity(
                animalId = Base62IdGenerator.newId("ani"),
                farmerId = farmerId,
                earTag = spec.earTag.trim().uppercase(),
                name = spec.name.trim(),
                phoneticTokens = PhoneticTransliterator.buildAnimalPhoneticTokens(spec.name, spec.earTag, dam.breed),
                species = dam.species,
                breed = dam.breed,
                gender = spec.gender,
                status = AnimalStatus.CALF,
                dobEpochMs = calvingDateMs,
                dobConfidenceDots = 3,
                acquiredDateMs = calvingDateMs,
                damId = dam.animalId,
                lactationNumber = 0,
                weightKg = spec.weightKg,
                isMockData = dam.isMockData
            )
        }
        val calving = CalvingRecordEntity(
            farmerId = farmerId,
            damAnimalId = dam.animalId,
            calvingDate = calvingDateMs,
            ease = ease,
            isTwins = createdCalves.size >= 2,
            primaryCalfId = createdCalves.getOrNull(0)?.animalId,
            secondaryCalfId = createdCalves.getOrNull(1)?.animalId,
            colostrumConfirmed = colostrumConfirmed,
            lactationAtCalving = dam.lactationNumber + 1,
            vetCost = vetCost,
            notes = notes,
            isMockData = dam.isMockData
        )
        db.withTransaction {
            createdCalves.forEach { db.herdBreedingDao().upsertAnimal(it) }
            db.herdBreedingDao().upsertCalvingRecord(calving)
            db.herdBreedingDao().upsertAnimal(
                dam.copy(
                    status = AnimalStatus.MILKING,
                    lactationNumber = dam.lactationNumber + 1,
                    isPregnantConfirmed = false,
                    expectedCalvingDateMs = null,
                    expectedDryOffDateMs = null,
                    dryOffDateMs = null,
                    transitionDietStartedAt = null,
                    lastCalvingDateMs = calvingDateMs,
                    consecutiveAiFailures = 0,
                    repeatBreederFlag = false
                )
            )
            db.healthMilkFinanceDao().resolveAlertsForAnimal(farmerId, dam.animalId, calvingDateMs)
            if (vetCost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_health",
                        amount = vetCost,
                        transactionDate = calvingDateMs,
                        animalId = dam.animalId,
                        isAutoGenerated = true,
                        sourceRecordId = calving.calvingId,
                        sourceCollection = "calving_records",
                        notes = "Calving Vet Fee: ${dam.earTag}",
                        isMockData = dam.isMockData
                    )
                )
            }
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = dam.animalId,
                    activityType = ActivityType.CALVING_LOGGED,
                    title = "Calving: ${dam.name} (Lactation #${dam.lactationNumber + 1})",
                    subtitle = "${createdCalves.size} calf registered • Colostrum: ${if (colostrumConfirmed) "Yes" else "Pending"}",
                    relatedRecordId = calving.calvingId,
                    isMockData = dam.isMockData
                )
            )
        }
        syncEngine.enqueueChange(farmerId, "calving_records", calving.calvingId, 1, mapOf("damAnimalId" to dam.animalId), isMockData = dam.isMockData)
        calving
    }

    suspend fun logTransitionEvent(
        farmerId: String,
        animal: AnimalEntity,
        eventKind: String,
        anomalyType: CloseUpAnomalyType? = null,
        bcsScore: Double? = null,
        emptyBunk: Boolean = false,
        notes: String = ""
    ): TransitionMonitoringLogEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val daysBefore = animal.expectedCalvingDateMs?.let { ((it - now) / BreedingCalculators.DAY_MS).toInt() } ?: 21
        val ketosisRisk = when {
            anomalyType == CloseUpAnomalyType.OFF_FEED || emptyBunk -> "HIGH"
            (bcsScore ?: 3.2) >= 4.0 -> "HIGH"
            else -> "LOW"
        }
        val dystociaRisk = if ((bcsScore ?: 3.2) >= 4.0) "ELEVATED" else "LOW"
        val log = TransitionMonitoringLogEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            loggedAt = now,
            daysBeforeCalving = daysBefore,
            eventKind = eventKind,
            anomalyType = anomalyType,
            bcsScore = bcsScore,
            emptyBunkFlag = emptyBunk,
            ketosisRiskLevel = ketosisRisk,
            dystociaRiskLevel = dystociaRisk,
            notes = notes,
            isMockData = animal.isMockData
        )
        db.withTransaction {
            db.herdBreedingDao().upsertTransitionLog(log)
            if (eventKind == "RATION_STARTED") {
                db.herdBreedingDao().upsertAnimal(animal.copy(transitionDietStartedAt = now))
            }
        }
        log
    }

    /**
     * PLM v3.4.0 Append-Only Cascade: Pregnancy Loss + Retained Placenta 18h flag + Brucellosis lock + Epidemic counter.
     */
    suspend fun logPregnancyLossCascade(
        farmerId: String,
        animal: AnimalEntity,
        lossDateMs: Long,
        lossType: PregnancyLossType,
        gestationDays: Int,
        uterineProlapse: Boolean,
        placentaRetained: Boolean,
        biohazardConfirmed: Boolean,
        brucellosisLabResult: String,
        vetName: String?,
        treatmentCost: Double,
        notes: String = ""
    ): PregnancyLossRecordEntity = withContext(Dispatchers.IO) {
        val record = PregnancyLossRecordEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            lossDate = lossDateMs,
            lossType = lossType,
            gestationDaysAtLoss = gestationDays,
            uterineProlapseEmergency = uterineProlapse,
            placentaRetainedFlag = placentaRetained,
            retainedPlacentaTimerScheduledAt = if (placentaRetained) lossDateMs + 18L * BreedingCalculators.HOUR_MS else null,
            biohazardDisposalConfirmed = biohazardConfirmed,
            brucellosisLabResult = brucellosisLabResult,
            vetName = vetName,
            treatmentCost = treatmentCost,
            notes = notes,
            isMockData = animal.isMockData
        )
        val shouldQuarantine = brucellosisLabResult == "POSITIVE" ||
            (lossType in setOf(PregnancyLossType.MID_GESTATION_ABORTION, PregnancyLossType.LATE_TERM_ABORTION) && !biohazardConfirmed)
        val nextStatus = when {
            animal.status == AnimalStatus.DRY -> AnimalStatus.DRY_AND_OPEN
            else -> animal.status
        }
        db.withTransaction {
            db.herdBreedingDao().upsertPregnancyLoss(record)
            db.herdBreedingDao().upsertAnimal(
                animal.copy(
                    status = nextStatus,
                    isPregnantConfirmed = false,
                    expectedCalvingDateMs = null,
                    expectedDryOffDateMs = null,
                    quarantineFlag = animal.quarantineFlag || shouldQuarantine,
                    quarantineReason = if (shouldQuarantine) "PLM / Brucellosis Biosecurity Lock" else animal.quarantineReason
                )
            )
            if (treatmentCost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_health",
                        leafCategoryId = "exp_health_leaf_4",
                        amount = treatmentCost,
                        transactionDate = lossDateMs,
                        animalId = animal.animalId,
                        isTransitionCost = true,
                        transitionPhaseIndicator = "POST_CALVING",
                        isAutoGenerated = true,
                        sourceRecordId = record.lossId,
                        sourceCollection = "pregnancy_loss_records",
                        notes = "PLM Care (${lossType.name}): ${animal.earTag}",
                        isMockData = animal.isMockData
                    )
                )
            }
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animal.animalId,
                    activityType = ActivityType.PREGNANCY_LOSS_LOGGED,
                    title = "Pregnancy Loss (${lossType.name}): ${animal.name}",
                    subtitle = if (placentaRetained) "18h Retained Placenta timer armed" else "Biosecurity & recovery logged",
                    relatedRecordId = record.lossId,
                    isMockData = animal.isMockData
                )
            )
        }
        syncEngine.enqueueChange(farmerId, "pregnancy_loss_records", record.lossId, 1, mapOf("animalId" to animal.animalId, "lossType" to lossType.name), isMockData = animal.isMockData)
        record
    }
}
