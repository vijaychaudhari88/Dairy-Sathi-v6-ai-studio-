package com.example.debug

import androidx.room.withTransaction
import com.example.data.local.ActivityType
import com.example.data.local.AnimalStatus
import com.example.data.local.Base62IdGenerator
import com.example.data.local.ClaimStatus
import com.example.data.local.DairySathiDatabase
import com.example.data.local.Gender
import com.example.data.local.HealthOutcome
import com.example.data.local.HealthSeverity
import com.example.data.local.MilkEntryMode
import com.example.data.local.MilkShift
import com.example.data.local.PregnancyLossType
import com.example.data.local.Species
import com.example.data.local.SyncMetadata
import com.example.data.local.SyncStatus
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AiRecordEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.CustomGroupEntity
import com.example.data.local.entities.DebtRecordEntity
import com.example.data.local.entities.FeedStockEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.HealthEpisodeEntity
import com.example.data.local.entities.HeatRecordEntity
import com.example.data.local.entities.InsuranceClaimEntity
import com.example.data.local.entities.InsurancePolicyEntity
import com.example.data.local.entities.MedicineInventoryEntity
import com.example.data.local.entities.PregnancyLossRecordEntity
import com.example.data.local.entities.ProductionRecordEntity
import com.example.data.local.entities.VaccinationRecordEntity
import com.example.di.MockSeederBridge
import com.example.domain.search.PhoneticTransliterator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Random

/**
 * Debug-Only 13-Table Realistic Sample Dairy Farm Generator.
 * Hard-stamped with isMockData = true, firebaseSynced = false, syncStatus = EXCLUDED
 * so zero mock records are ever pushed to Firestore.
 */
class DebugMockFarmSeeder(private val db: DairySathiDatabase) : MockSeederBridge {

    private val excludedSync = SyncMetadata(
        firebaseSynced = false,
        syncStatus = SyncStatus.EXCLUDED
    )

    override suspend fun seedSampleFarm(farmerId: String, herdSize: Int): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetSize = herdSize.coerceIn(25, 300)
                val now = System.currentTimeMillis()
                val day = 86_400_000L
                val rng = Random(42L)

                val cowNames = listOf(
                    "Ganga", "Kamdhenu", "Lakshmi", "Radha", "Nandini", "Saraswati", "Gauri",
                    "Kaveri", "Jamuna", "Surabhi", "Kapila", "Meera", "Shyama", "Tulsi",
                    "રત્ના (Ratna)", "રૂપા (Rupa)", "સીતા (Sita)", "કાળી (Kali)", "ભૂરી (Bhuri)", "ગોમતી (Gomti)"
                )
                val cowBreeds = listOf("Gir", "HF Cross", "Kankrej", "Sahiwal", "Jersey Cross")
                val bufBreeds = listOf("Murrah", "Mehsana", "Jaffarabadi", "Banni", "Surti")

                val animals = mutableListOf<AnimalEntity>()
                val groups = listOf(
                    CustomGroupEntity(groupId = "grp_high_yield", farmerId = farmerId, name = "High Yield Shed A", tier = 3, swatchColorHex = "#15803D", isMockData = true, sync = excludedSync),
                    CustomGroupEntity(groupId = "grp_closeup", farmerId = farmerId, name = "Maternity & Close-Up", tier = 2, swatchColorHex = "#EA580C", isMockData = true, sync = excludedSync),
                    CustomGroupEntity(groupId = "grp_sickbay", farmerId = farmerId, name = "Sick Bay & Quarantine", tier = 1, swatchColorHex = "#DC2626", isMockData = true, sync = excludedSync)
                )

                for (i in 0 until targetSize) {
                    val isBuffalo = i % 3 == 1
                    val species = if (isBuffalo) Species.BUFFALO else Species.COW
                    val breed = if (isBuffalo) bufBreeds[i % bufBreeds.size] else cowBreeds[i % cowBreeds.size]
                    val status = when {
                        i % 10 == 0 -> AnimalStatus.CALF
                        i % 10 == 1 -> AnimalStatus.HEIFER
                        i % 10 == 2 -> AnimalStatus.PREGNANT
                        i % 10 == 3 -> AnimalStatus.DRY
                        i % 15 == 14 -> AnimalStatus.DRY_AND_OPEN
                        else -> AnimalStatus.MILKING
                    }
                    val gender = if (i % 18 == 17 && status == AnimalStatus.CALF) Gender.MALE else Gender.FEMALE
                    val tagNum = 360000100000L + i + 1
                    val name = "${cowNames[i % cowNames.size]} #${i + 1}"

                    // Stress Scenarios across first 8 animals:
                    val isClosingUp = i == 2 || i == 12
                    val isWithdrawalLocked = i == 4
                    val isRepeatBreeder = i == 5
                    val isQuarantined = i == 6

                    animals += AnimalEntity(
                        animalId = Base62IdGenerator.newId("mock_ani"),
                        farmerId = farmerId,
                        earTag = tagNum.toString(),
                        name = name,
                        phoneticTokens = PhoneticTransliterator.buildAnimalPhoneticTokens(name, tagNum.toString(), breed),
                        species = species,
                        breed = breed,
                        gender = gender,
                        status = status,
                        dobEpochMs = now - ((if (status == AnimalStatus.CALF) 45L + i * 3 else 1100L + (i % 9) * 180L) * day),
                        lactationNumber = if (status in setOf(AnimalStatus.CALF, AnimalStatus.HEIFER)) 0 else 1 + (i % 4),
                        isPregnantConfirmed = status in setOf(AnimalStatus.PREGNANT, AnimalStatus.DRY) || isClosingUp,
                        expectedCalvingDateMs = when {
                            isClosingUp -> now + 10L * day
                            status == AnimalStatus.PREGNANT -> now + (35L + (i % 120)) * day
                            status == AnimalStatus.DRY -> now + 24L * day
                            else -> null
                        },
                        expectedDryOffDateMs = if (status == AnimalStatus.PREGNANT) now + 4L * day else null,
                        lastHeatDateMs = now - (19L + (i % 6)) * day,
                        nextExpectedHeatDateMs = if (status == AnimalStatus.MILKING) now + ((i % 4) * day) else null,
                        consecutiveAiFailures = if (isRepeatBreeder) 3 else 0,
                        repeatBreederFlag = isRepeatBreeder,
                        weightKg = if (status == AnimalStatus.CALF) 58.0 else 440.0 + (i % 80),
                        customGroupId = if (isClosingUp) "grp_closeup" else if (isQuarantined) "grp_sickbay" else "grp_high_yield",
                        quarantineFlag = isQuarantined,
                        quarantineReason = if (isQuarantined) "Post-abortion Brucella observation" else null,
                        activeMilkSafeDate = if (isWithdrawalLocked) now + 4L * day else null,
                        milkWithdrawalReason = if (isWithdrawalLocked) "Ceftriaxone Mastitis Protocol" else null,
                        healthScore = when {
                            isQuarantined -> 48
                            isWithdrawalLocked -> 62
                            isRepeatBreeder -> 74
                            else -> 92 + rng.nextInt(9)
                        },
                        isMockData = true,
                        sync = excludedSync
                    )
                }

                val heats = animals.take(6).mapIndexed { idx, a ->
                    HeatRecordEntity(
                        farmerId = farmerId,
                        animalId = a.animalId,
                        heatDetectedAt = now - (21L - idx) * day,
                        optimalAiStartMs = now - (21L - idx) * day + 8 * 3_600_000L,
                        optimalAiEndMs = now - (21L - idx) * day + 18 * 3_600_000L,
                        cycleIntervalDays = 21,
                        isMockData = true,
                        sync = excludedSync
                    )
                }

                val ais = animals.take(5).mapIndexed { idx, a ->
                    AiRecordEntity(
                        farmerId = farmerId,
                        animalId = a.animalId,
                        aiTimestamp = now - 45L * day,
                        bullNameOrSire = "NDDB-GIR-${101 + idx}",
                        technicianName = "Rameshbhai Patel",
                        aiCost = 350.0,
                        pdResult = if (idx == 0) "PENDING" else "POSITIVE",
                        expectedPdDate = now + idx * day,
                        expectedCalvingDate = now + 238L * day,
                        isMockData = true,
                        sync = excludedSync
                    )
                }

                val episodes = listOf(
                    HealthEpisodeEntity(
                        farmerId = farmerId,
                        animalId = animals[4].animalId,
                        conditionName = "Clinical Mastitis",
                        severity = HealthSeverity.SEVERE,
                        outcome = HealthOutcome.ONGOING,
                        isChronicMastitis = true,
                        totalEpisodeCost = 1450.0,
                        isMockData = true,
                        sync = excludedSync
                    )
                )

                val vax = animals.take(8).map { a ->
                    VaccinationRecordEntity(
                        farmerId = farmerId,
                        animalId = a.animalId,
                        vaccineCode = "FMD",
                        vaccineName = "Foot & Mouth Disease (FMD)",
                        administeredAt = now - 170L * day,
                        nextDueDateMs = now + 10L * day,
                        administeredBy = "Govt Camp",
                        isMockData = true,
                        sync = excludedSync
                    )
                }

                val losses = listOf(
                    PregnancyLossRecordEntity(
                        farmerId = farmerId,
                        animalId = animals[6].animalId,
                        lossDate = now - 5L * day,
                        lossType = PregnancyLossType.MID_GESTATION_ABORTION,
                        gestationDaysAtLoss = 165,
                        placentaRetainedFlag = false,
                        biohazardDisposalConfirmed = true,
                        brucellosisLabResult = "PENDING",
                        treatmentCost = 1200.0,
                        isMockData = true,
                        sync = excludedSync
                    )
                )

                val prods = (0 until 6).map { cycle ->
                    val end = now - cycle * 15L * day
                    val sold = 285.0 + rng.nextInt(45)
                    ProductionRecordEntity(
                        farmerId = farmerId,
                        entryMode = MilkEntryMode.BI_MONTHLY,
                        shift = MilkShift.FULL_DAY,
                        periodStartDate = end - 14L * day,
                        periodEndDate = end,
                        totalLiters = sold + 42.0,
                        soldLiters = sold,
                        calfLiters = 26.0,
                        homeLiters = 12.0,
                        wasteLiters = 4.0,
                        pricePerLiter = 48.5,
                        totalRevenue = sold * 48.5,
                        fatPercent = 4.6,
                        snfPercent = 8.6,
                        entrySource = "MANUAL",
                        isMockData = true,
                        sync = excludedSync
                    )
                }

                val txns = listOf(
                    FinancialTransactionEntity(farmerId = farmerId, track = TransactionTrack.INCOME, masterCategoryId = "inc_milk", amount = 58200.0, transactionDate = now - 2L * day, vendorOrParty = "Amul Mandali", isMockData = true, sync = excludedSync),
                    FinancialTransactionEntity(farmerId = farmerId, track = TransactionTrack.EXPENSE, masterCategoryId = "exp_feed", amount = 18400.0, transactionDate = now - 4L * day, vendorOrParty = "Patel Agro Center", notes = "#kapasiya 11000 #papdi 7400", isMockData = true, sync = excludedSync),
                    FinancialTransactionEntity(farmerId = farmerId, track = TransactionTrack.EXPENSE, masterCategoryId = "exp_fodder", amount = 9500.0, transactionDate = now - 7L * day, vendorOrParty = "Kisan Green Fodder", isMockData = true, sync = excludedSync),
                    FinancialTransactionEntity(farmerId = farmerId, track = TransactionTrack.EXPENSE, masterCategoryId = "exp_health", amount = 2650.0, transactionDate = now - 5L * day, animalId = animals[4].animalId, vendorOrParty = "Dr. Solanki Vet", isMockData = true, sync = excludedSync)
                )

                val debts = listOf(
                    DebtRecordEntity(farmerId = farmerId, direction = "PAYABLE", partyName = "Patel Agro Store", principalAmount = 14000.0, remainingAmount = 8500.0, dueDate = now - 12L * day, status = "PARTIAL", isMockData = true, sync = excludedSync),
                    DebtRecordEntity(farmerId = farmerId, direction = "RECEIVABLE", partyName = "Sureshbhai Home Milk", principalAmount = 4200.0, remainingAmount = 4200.0, dueDate = now - 5L * day, status = "OPEN", isMockData = true, sync = excludedSync)
                )

                val feedStocks = listOf(
                    FeedStockEntity(farmerId = farmerId, name = "Kapasiya Khol", category = "CONCENTRATE", quantityKg = 320.0, lowStockThresholdKg = 100.0, unitPricePerKg = 38.0, isMockData = true, sync = excludedSync),
                    FeedStockEntity(farmerId = farmerId, name = "Close-Up Anionic Mix", category = "ANIONIC_SALT", quantityKg = 35.0, lowStockThresholdKg = 40.0, unitPricePerKg = 95.0, isTransitionSalt = true, isMockData = true, sync = excludedSync)
                )

                val meds = listOf(
                    MedicineInventoryEntity(farmerId = farmerId, commercialName = "Intacef Tazo 4.5g", genericSalt = "Ceftriaxone + Tazobactam", category = "ANTIBIOTIC", batchNumber = "B2409", expiryDateMs = now + 180L * day, packVolumeMl = 100.0, remainingStockMl = 80.0, openVialRemainingMl = 30.0, defaultWithdrawalDays = 5, unitCost = 320.0, isMockData = true, sync = excludedSync)
                )

                val policies = listOf(
                    InsurancePolicyEntity(farmerId = farmerId, animalId = animals[0].animalId, earTagSnapshot = animals[0].earTag, policyNumber = "NDLM-GJ-88412", providerName = "New India Assurance", sumInsured = 75_000L, premiumAmount = 2200.0, startDate = now - 340L * day, endDate = now + 22L * day, isMockData = true, sync = excludedSync)
                )

                val claims = listOf(
                    InsuranceClaimEntity(farmerId = farmerId, policyId = policies.first().policyId, animalId = animals[6].animalId, claimType = "DISABILITY", incidentDate = now - 4L * day, status = ClaimStatus.FILED, claimAmountRequested = 40_000L, incidentNarrative = "Sample filed insurance claim", isMockData = true, sync = excludedSync)
                )

                val activities = listOf(
                    ActivityEntity(farmerId = farmerId, animalId = animals[0].animalId, activityType = ActivityType.MILK_RECORDED, title = "Sample Herd Seeded ($targetSize head)", subtitle = "Debug Sandbox Only — Sync Excluded", isMockData = true, sync = excludedSync)
                )

                db.withTransaction {
                    groups.forEach { db.herdBreedingDao().upsertCustomGroup(it) }
                    db.herdBreedingDao().upsertAnimals(animals)
                    heats.forEach { db.herdBreedingDao().upsertHeatRecord(it) }
                    ais.forEach { db.herdBreedingDao().upsertAiRecord(it) }
                    episodes.forEach { db.healthMilkFinanceDao().upsertHealthEpisode(it) }
                    db.healthMilkFinanceDao().upsertVaccinations(vax)
                    losses.forEach { db.herdBreedingDao().upsertPregnancyLoss(it) }
                    db.healthMilkFinanceDao().upsertProductions(prods)
                    txns.forEach { db.healthMilkFinanceDao().upsertTransaction(it) }
                    debts.forEach { db.healthMilkFinanceDao().upsertDebt(it) }
                    feedStocks.forEach { db.healthMilkFinanceDao().upsertFeedStock(it) }
                    meds.forEach { db.healthMilkFinanceDao().upsertMedicine(it) }
                    policies.forEach { db.healthMilkFinanceDao().upsertPolicy(it) }
                    claims.forEach { db.healthMilkFinanceDao().upsertClaim(it) }
                    activities.forEach { db.healthMilkFinanceDao().insertActivity(it) }
                }
                animals.size
            }
        }

    override suspend fun clearAllMockData(farmerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            db.withTransaction {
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
        }
    }
}
