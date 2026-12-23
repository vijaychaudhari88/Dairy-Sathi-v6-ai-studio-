package com.example

import com.example.data.local.AlertPriority
import com.example.data.local.AlertType
import com.example.data.local.AnimalStatus
import com.example.data.local.Gender
import com.example.data.local.HealthOutcome
import com.example.data.local.HealthSeverity
import com.example.data.local.MilkShift
import com.example.data.local.Species
import com.example.data.local.entities.AiRecordEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.HealthEpisodeEntity
import com.example.data.local.entities.HeatRecordEntity
import com.example.data.local.entities.InsurancePolicyEntity
import com.example.data.local.entities.PregnancyLossRecordEntity
import com.example.data.local.entities.VaccinationRecordEntity
import com.example.domain.ai.AiMathGuardParser
import com.example.domain.ai.EmergencyAndMedicalFirewall
import com.example.domain.ai.FinancialPiiSanitizer
import com.example.domain.alerts.AlertEvaluator
import com.example.domain.breeding.BreedingCalculators
import com.example.domain.finance.FinanceCalculators
import com.example.domain.health.HealthScoreCalculator
import com.example.domain.milk.MilkCalculations
import com.example.domain.milk.OfflineCoopSmsParser
import com.example.domain.search.PhoneticTransliterator
import com.example.domain.validation.FirewallSeverity
import com.example.domain.validation.ValidationFirewall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DairyDomainUnitTest {

    private val dayMs = 86_400_000L

    @Test
    fun `validation firewall enforces male AI block, buffalo dehorning block, 28-150d cow window, brucellosis & IFSC`() {
        val bull = AnimalEntity(farmerId = "f1", earTag = "360001", name = "Nandi", species = Species.COW, gender = Gender.MALE, status = AnimalStatus.BULL)
        val bullBlock = ValidationFirewall.validateBullInseminationEligibility(bull)
        assertNotNull(bullBlock)
        assertEquals(FirewallSeverity.HARD_BLOCK, bullBlock?.severity)

        val bufCalf = AnimalEntity(farmerId = "f1", earTag = "360002", name = "Kali", species = Species.BUFFALO, status = AnimalStatus.CALF)
        assertEquals(FirewallSeverity.HARD_BLOCK, ValidationFirewall.validateDehorning(bufCalf, System.currentTimeMillis(), "LOCAL_ANESTHESIA").severity)

        val now = System.currentTimeMillis()
        val tooYoungCow = AnimalEntity(farmerId = "f1", earTag = "360003", name = "Gauri", species = Species.COW, status = AnimalStatus.CALF, dobEpochMs = now - 15L * dayMs)
        assertEquals(FirewallSeverity.HARD_BLOCK, ValidationFirewall.validateDehorning(tooYoungCow, now, "LOCAL_ANESTHESIA").severity)

        val optimalCow = tooYoungCow.copy(dobEpochMs = now - 45L * dayMs)
        assertEquals(FirewallSeverity.INFO, ValidationFirewall.validateDehorning(optimalCow, now, "MELOXICAM").severity)

        val pregnantHeifer = AnimalEntity(farmerId = "f1", earTag = "360004", name = "Lakshmi", species = Species.COW, gender = Gender.FEMALE, status = AnimalStatus.PREGNANT, isPregnantConfirmed = true)
        assertEquals(FirewallSeverity.HARD_BLOCK, ValidationFirewall.validateBrucellosisVaccineEligibility(pregnantHeifer)?.severity)

        assertTrue(ValidationFirewall.validateIfsc("SBIN0001234"))
        assertFalse(ValidationFirewall.validateIfsc("INVALID123"))
    }

    @Test
    fun `breeding calculators enforce daylight clamp, 15-35d cycle predictor & pedigree inbreeding guard`() {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(2026, Calendar.MAY, 10, 22, 0, 0)
        }
        val (startMs, endMs) = BreedingCalculators.computeOptimalAiWindow(cal.timeInMillis)
        val startCal = Calendar.getInstance().apply { timeInMillis = startMs }
        assertTrue(startCal.get(Calendar.HOUR_OF_DAY) in 7..19)
        assertTrue(endMs > startMs)

        val now = System.currentTimeMillis()
        val heats = listOf(
            HeatRecordEntity(farmerId = "f1", animalId = "a1", heatDetectedAt = now, intensityWeight = 1.5, optimalAiStartMs = now, optimalAiEndMs = now + 3600_000),
            HeatRecordEntity(farmerId = "f1", animalId = "a1", heatDetectedAt = now - 22L * dayMs, intensityWeight = 1.0, optimalAiStartMs = now, optimalAiEndMs = now + 3600_000)
        )
        val predicted = BreedingCalculators.predictNextHeatDateMs(heats)!!
        val deltaDays = ((predicted - now) / dayMs).toInt()
        assertTrue("Predicted cycle $deltaDays must stay in 15..35d", deltaDays in 15..35)

        val sire = AnimalEntity(animalId = "sire_1", farmerId = "f1", earTag = "9901", name = "Gir King", species = Species.COW, gender = Gender.MALE, status = AnimalStatus.BULL)
        val daughter = AnimalEntity(animalId = "cow_1", farmerId = "f1", earTag = "1001", name = "Ganga", sireId = "sire_1")
        assertNotNull(BreedingCalculators.checkPedigreeInbreedingRisk(daughter, listOf(sire, daughter), "Gir King"))
        assertNull(BreedingCalculators.checkPedigreeInbreedingRisk(daughter, listOf(sire, daughter), "NDDB-GIR-404"))
    }

    @Test
    fun `health safety enforces MAX milk withdrawal lock, base-100 score & EVP red cord`() {
        val now = 1_750_000_000_000L
        val existingSafe = now + 7L * dayMs
        val shorterAttempt = HealthScoreCalculator.computeSafeMilkDateMax(existingSafe, now, withdrawalDays = 3)
        assertEquals(existingSafe, shorterAttempt)

        val longerAttempt = HealthScoreCalculator.computeSafeMilkDateMax(existingSafe, now, withdrawalDays = 10)
        assertEquals(now + 10L * dayMs, longerAttempt)

        val cow = AnimalEntity(animalId = "c1", farmerId = "f1", earTag = "111", name = "Radha", repeatBreederFlag = true)
        val ep = HealthEpisodeEntity(farmerId = "f1", animalId = "c1", conditionName = "Mastitis", severity = HealthSeverity.SEVERE, outcome = HealthOutcome.ONGOING, isChronicMastitis = true, startedAt = now)
        val vax = VaccinationRecordEntity(farmerId = "f1", animalId = "c1", vaccineCode = "FMD", vaccineName = "FMD", administeredAt = now - 200L * dayMs, nextDueDateMs = now - 5L * dayMs)
        val breakdown = HealthScoreCalculator.calculate(cow, listOf(ep), listOf(vax), nowMs = now)
        // 100 - 15 (open clinical) - 5 (overdue vax) - 10 (recent severe) - 10 (repeat) - 15 (chronic mastitis) = 45
        assertEquals(45, breakdown.score)

        assertTrue(HealthScoreCalculator.isEvpBlockedByRedCord("Uterine prolapse emergency"))
        assertFalse(HealthScoreCalculator.isEvpBlockedByRedCord("Mild summer appetite drop"))
    }

    @Test
    fun `milk calculations & 3-format offline SMS parser handle AMCS, Gujarati Mandali & Compact formats`() {
        assertEquals(18.5, MilkCalculations.computeTotalMilk(sold = 14.0, calf = 2.5, home = 1.5, waste = 0.5), 0.001)
        assertTrue(MilkCalculations.woodsCurveYield(dimDays = 55, peakYieldL = 20.0) > 12.0)

        val amcs = OfflineCoopSmsParser.parse("Dt: 14/05/2026 M Qty: 18.5 L Fat: 4.5 SNF: 8.6 Rate: Rs.48.0 Amt: Rs.888.0")
        assertNotNull(amcs)
        assertEquals("FORMAT_A_AMCS", amcs?.formatDetected)
        assertEquals(MilkShift.MORNING, amcs?.shift)
        assertFalse(amcs!!.mathMismatchAlert)

        val guj = OfflineCoopSmsParser.parse("તા. 14/05/2026 સાંજ દૂધ: 12.0 ફેટ: 6.2 કુલ: 780")
        assertNotNull(guj)
        assertEquals(MilkShift.EVENING, guj?.shift)
        assertEquals(12.0, guj?.liters ?: 0.0, 0.001)

        val compactMismatch = OfflineCoopSmsParser.parse("Dt: 14/05/2026 E Qty: 10.0 L Fat: 4.2 Rate: 50.0 Amt: 420.0")
        assertTrue(compactMismatch!!.mathMismatchAlert)
    }

    @Test
    fun `finance calculators, hashtag splitter, PII sanitizer, MathGuard & AlertEvaluator prioritize cleanly`() {
        assertEquals(1600.0, FinanceCalculators.evaluateExpression("1250+350×2÷2-")!!, 0.001)

        val items = FinanceCalculators.parseHashtagItems("#કપાસિયા નો ખર્ચ 1800, #પાપડી 950")
        assertEquals(2, items.size)
        assertEquals(1800.0, items[0].extractedAmount!!, 0.001)
        assertEquals(950.0, items[1].extractedAmount!!, 0.001)

        val rawPii = "Call 9876543210 IFSC SBIN0001234 UPI ramesh@okaxis Aadhaar 1234 5678 9012 mail ramesh@farm.in"
        val clean = FinancialPiiSanitizer.sanitize(rawPii)
        assertFalse(clean.contains("9876543210"))
        assertFalse(clean.contains("SBIN0001234"))
        assertFalse(clean.contains("ramesh@okaxis"))

        val guarded = AiMathGuardParser.guardProfitSummary("This month Net Profit: ₹99000", actualIncome = 50000.0, actualExpense = 22000.0)
        assertEquals(1, guarded.correctionsCount)
        assertTrue(guarded.sanitizedText.contains("28000"))

        assertTrue(EmergencyAndMedicalFirewall.isRedCordEmergency("Cow has uterine prolapse"))

        val now = 1_750_000_000_000L
        val cowWithdraw = AnimalEntity(animalId = "a1", farmerId = "f1", earTag = "101", name = "Ganga", activeMilkSafeDate = now + 2L * dayMs)
        val polExpiring = InsurancePolicyEntity(farmerId = "f1", animalId = "a1", earTagSnapshot = "101", policyNumber = "POL1", providerName = "NIA", sumInsured = 50000, premiumAmount = 1500.0, startDate = now - 340L * dayMs, endDate = now + 10L * dayMs)
        val alerts = AlertEvaluator.evaluateLiveAlerts(
            animals = listOf(cowWithdraw),
            aiRecords = emptyList<AiRecordEntity>(),
            episodes = emptyList(),
            vaccinations = emptyList(),
            policies = listOf(polExpiring),
            losses = emptyList<PregnancyLossRecordEntity>(),
            nowMs = now
        )
        assertTrue(alerts.size >= 2)
        assertEquals(AlertPriority.RED, alerts.first().priority)
        assertEquals(AlertType.MILK_WITHDRAWAL_ACTIVE, alerts.first().alertType)
        assertTrue(PhoneticTransliterator.toRomanPhonetic("ગંગા").contains("g"))
    }
}
