package com.example.domain.finance

import androidx.room.withTransaction
import com.example.data.local.ActivityType
import com.example.data.local.AnimalStatus
import com.example.data.local.ClaimStatus
import com.example.data.local.DairySathiDatabase
import com.example.data.local.InsuranceStatus
import com.example.data.local.PaymentStatus
import com.example.data.local.Species
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.DebtRecordEntity
import com.example.data.local.entities.FeedStockEntity
import com.example.data.local.entities.FinancialCategoryEntity
import com.example.data.local.entities.FinancialTransactionEntity
import com.example.data.local.entities.InsuranceClaimEntity
import com.example.data.local.entities.InsurancePolicyEntity
import com.example.data.repository.SyncEngine
import com.example.domain.search.PhoneticTransliterator
import com.example.domain.validation.ValidationFirewall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs

@Serializable
data class ParsedNoteItem(
    val hashtag: String,
    val itemText: String,
    val extractedAmount: Double? = null
)

data class FinanceKpis(
    val totalIncome: Double,
    val totalExpense: Double,
    val netProfit: Double,
    val openPayables: Double,
    val openReceivables: Double,
    val totalMilkLiters: Double,
    val costPerLiter: Double,
    val breakEvenLitersPerDay: Double
)

data class AnimalRoiSummary(
    val animal: AnimalEntity,
    val aluWeight: Double,
    val directExpense: Double,
    val proratedOverhead: Double,
    val attributedRevenue: Double,
    val netContribution: Double
)

object FinanceCalculators {
    private val fillerTokens = setOf(
        "નો", "ના", "ની", "નું", "ખર્ચ", "ભર્યા", "લીધા", "આપ્યા", "રૂપિયા", "અને",
        "का", "की", "के", "खर्च", "दिए", "लिए", "रुपये", "और", "for", "rs", "inr"
    )

    /**
     * Evaluates safe + - * / expressions entered on the 64dp calculator keypad and strips trailing operators.
     */
    fun sanitizeTrailingOperators(expr: String): String {
        var clean = expr.trim().replace("×", "*").replace("÷", "/").replace(" ", "")
        while (clean.isNotEmpty() && clean.last() in charArrayOf('+', '-', '*', '/', '.')) {
            clean = clean.dropLast(1)
        }
        return clean
    }

    fun evaluateExpression(rawExpr: String): Double? {
        val clean = sanitizeTrailingOperators(rawExpr)
        if (clean.isEmpty()) return null
        return runCatching { parseAddSub(clean, intArrayOf(0)) }.getOrNull()?.takeIf { it.isFinite() }
    }

    private fun parseAddSub(s: String, idx: IntArray): Double {
        var v = parseMulDiv(s, idx)
        while (idx[0] < s.length) {
            val op = s[idx[0]]
            if (op != '+' && op != '-') break
            idx[0]++
            val rhs = parseMulDiv(s, idx)
            v = if (op == '+') v + rhs else v - rhs
        }
        return v
    }

    private fun parseMulDiv(s: String, idx: IntArray): Double {
        var v = parseNumber(s, idx)
        while (idx[0] < s.length) {
            val op = s[idx[0]]
            if (op != '*' && op != '/') break
            idx[0]++
            val rhs = parseNumber(s, idx)
            v = if (op == '*') v * rhs else if (abs(rhs) > 1e-9) v / rhs else 0.0
        }
        return v
    }

    private fun parseNumber(s: String, idx: IntArray): Double {
        val start = idx[0]
        if (idx[0] < s.length && (s[idx[0]] == '+' || s[idx[0]] == '-')) idx[0]++
        while (idx[0] < s.length && (s[idx[0]].isDigit() || s[idx[0]] == '.')) idx[0]++
        return s.substring(start, idx[0]).toDoubleOrNull() ?: 0.0
    }

    /**
     * #Hashtag Item-First Splitter stripping Gujarati/Hindi ASR filler words.
     */
    fun parseHashtagItems(rawNotes: String): List<ParsedNoteItem> {
        if (rawNotes.isBlank()) return emptyList()
        val segments = rawNotes.split(Regex("(?=#)|[,\n]+")).map { it.trim() }.filter { it.isNotBlank() }
        return segments.mapNotNull { seg ->
            val tagMatch = Regex("""#([A-Za-z0-9_\u0A80-\u0AFF\u0900-\u097F]+)""").find(seg)
            val tag = tagMatch?.groupValues?.getOrNull(1) ?: "item"
            val withoutTag = seg.removePrefix(tagMatch?.value ?: "").trim()
            val cleanedTokens = withoutTag.split(Regex("\\s+")).filter { tok ->
                tok.isNotBlank() && tok.lowercase() !in fillerTokens
            }
            val amount = Regex("""([0-9]+(?:\.[0-9]+)?)""").find(cleanedTokens.lastOrNull().orEmpty())?.groupValues?.get(1)?.toDoubleOrNull()
            val itemLabel = cleanedTokens.joinToString(" ").ifBlank { tag }
            ParsedNoteItem(hashtag = tag, itemText = itemLabel, extractedAmount = amount)
        }
    }

    fun aluWeight(animal: AnimalEntity): Double = when (animal.status) {
        AnimalStatus.MILKING, AnimalStatus.PREGNANT, AnimalStatus.DRY, AnimalStatus.DRY_AND_OPEN, AnimalStatus.RECENTLY_CALVED ->
            if (animal.species == Species.BUFFALO) 1.2 else 1.0
        AnimalStatus.BULL -> 1.1
        AnimalStatus.HEIFER -> 0.7
        AnimalStatus.CALF -> 0.3
        else -> 0.0
    }

    fun udharAgingBucket(debt: DebtRecordEntity, nowMs: Long = System.currentTimeMillis()): String {
        if (debt.status == "SETTLED") return "SETTLED"
        val overdueDays = ((nowMs - debt.dueDate) / 86_400_000L).toInt()
        return when {
            overdueDays <= 0 -> "CURRENT"
            overdueDays <= 7 -> "0-7 DAYS"
            overdueDays <= 30 -> "8-30 DAYS"
            else -> "30+ DAYS CRITICAL"
        }
    }

    fun computeKpis(
        txns: List<FinancialTransactionEntity>,
        debts: List<DebtRecordEntity>,
        totalMilkLiters: Double,
        periodDays: Int = 30
    ): FinanceKpis {
        val income = txns.filter { it.track == TransactionTrack.INCOME }.sumOf { it.amount }
        val expense = txns.filter { it.track == TransactionTrack.EXPENSE }.sumOf { it.amount }
        val net = income - expense
        val payables = debts.filter { it.direction != "RECEIVABLE" && it.status != "SETTLED" }.sumOf { it.remainingAmount }
        val receivables = debts.filter { it.direction == "RECEIVABLE" && it.status != "SETTLED" }.sumOf { it.remainingAmount }
        val cop = if (totalMilkLiters > 0.5) expense / totalMilkLiters else 0.0
        val avgMilkPrice = if (totalMilkLiters > 0.5 && income > 0.0) income / totalMilkLiters else 45.0
        val breakEvenLitersPerDay = if (avgMilkPrice > 1.0 && periodDays > 0) (expense / periodDays) / avgMilkPrice else 0.0
        return FinanceKpis(income, expense, net, payables, receivables, totalMilkLiters, cop, breakEvenLitersPerDay)
    }

    fun computeAnimalRoi(
        animals: List<AnimalEntity>,
        txns: List<FinancialTransactionEntity>,
        totalMilkRevenue: Double
    ): List<AnimalRoiSummary> {
        val active = animals.filter { !it.sync.isDeleted }
        val totalAlu = active.sumOf { aluWeight(it) }.coerceAtLeast(1.0)
        val herdOverhead = txns.filter { it.track == TransactionTrack.EXPENSE && it.animalId == null }.sumOf { it.amount }
        val milkingAluTotal = active.filter { it.status == AnimalStatus.MILKING }.sumOf { aluWeight(it) }.coerceAtLeast(1.0)

        return active.map { a ->
            val w = aluWeight(a)
            val direct = txns.filter { it.track == TransactionTrack.EXPENSE && it.animalId == a.animalId }.sumOf { it.amount }
            val prorated = herdOverhead * (w / totalAlu)
            val rev = txns.filter { it.track == TransactionTrack.INCOME && it.animalId == a.animalId }.sumOf { it.amount } +
                if (a.status == AnimalStatus.MILKING) totalMilkRevenue * (w / milkingAluTotal) else 0.0
            AnimalRoiSummary(a, w, direct, prorated, rev, rev - direct - prorated)
        }.sortedByDescending { it.netContribution }
    }
}

class FinanceInsuranceRepository(
    private val db: DairySathiDatabase,
    private val syncEngine: SyncEngine
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun saveTransaction(
        farmerId: String,
        track: TransactionTrack,
        masterCategoryId: String,
        leafCategoryId: String?,
        amount: Double,
        dateMs: Long,
        animalId: String? = null,
        vendorOrParty: String? = null,
        paymentStatus: PaymentStatus = PaymentStatus.COMPLETED,
        notes: String = "",
        isMockData: Boolean = false
    ): Result<FinancialTransactionEntity> = withContext(Dispatchers.IO) {
        val check = ValidationFirewall.validateFinancialAmount(amount)
        if (check?.severity == com.example.domain.validation.FirewallSeverity.HARD_BLOCK) {
            return@withContext Result.failure(IllegalArgumentException(check.message))
        }
        val items = FinanceCalculators.parseHashtagItems(notes)
        val txn = FinancialTransactionEntity(
            farmerId = farmerId,
            track = track,
            paymentStatus = paymentStatus,
            masterCategoryId = masterCategoryId,
            leafCategoryId = leafCategoryId,
            amount = amount,
            transactionDate = dateMs,
            animalId = animalId,
            vendorOrParty = vendorOrParty?.takeIf { it.isNotBlank() },
            itemsJson = json.encodeToString(items),
            notes = notes,
            isMockData = isMockData
        )
        db.withTransaction {
            db.healthMilkFinanceDao().upsertTransaction(txn)
            db.healthMilkFinanceDao().insertActivity(
                ActivityEntity(
                    farmerId = farmerId,
                    animalId = animalId,
                    activityType = ActivityType.FINANCE_OR_INSURANCE_LOGGED,
                    title = "${track.name}: ${com.example.ui.theme.DairyFormatters.formatInr(amount)}",
                    subtitle = vendorOrParty ?: notes.take(40),
                    relatedRecordId = txn.transactionId,
                    isMockData = isMockData
                )
            )
        }
        syncEngine.enqueueChange(farmerId, "financial_transactions", txn.transactionId, 3, mapOf("track" to track.name, "amount" to amount.toString()), isMockData = isMockData)
        Result.success(txn)
    }

    suspend fun createOrDedupeCategory(
        farmerId: String,
        track: TransactionTrack,
        parentMasterId: String?,
        nameEn: String,
        iconName: String = "Receipt"
    ): Result<FinancialCategoryEntity> = withContext(Dispatchers.IO) {
        val clean = nameEn.trim()
        if (clean.isBlank()) return@withContext Result.failure(IllegalArgumentException("Category name required."))
        val existing = db.healthMilkFinanceDao().getCategoriesByTrack(farmerId, track)
        val nearDup = existing.firstOrNull { PhoneticTransliterator.levenshtein(it.nameEn, clean) <= 2 }
        if (nearDup != null) {
            return@withContext Result.failure(IllegalStateException("Similar category '${nearDup.nameEn}' already exists."))
        }
        val cat = FinancialCategoryEntity(
            categoryId = "cust_${System.currentTimeMillis()}",
            farmerId = farmerId,
            track = track,
            parentId = parentMasterId,
            depth = if (parentMasterId == null) 1 else 2,
            nameEn = clean,
            nameGu = clean,
            nameHi = clean,
            iconName = iconName,
            isSystemDefault = false
        )
        db.healthMilkFinanceDao().upsertFinancialCategory(cat)
        Result.success(cat)
    }

    suspend fun mergeCustomCategory(
        farmerId: String,
        sourceCategoryId: String,
        targetMasterId: String,
        targetLeafId: String?
    ) = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.healthMilkFinanceDao().reassignTransactionCategory(farmerId, sourceCategoryId, targetMasterId, targetLeafId)
            db.healthMilkFinanceDao().deleteCustomCategory(sourceCategoryId)
        }
    }

    suspend fun saveFeedPurchaseAndStock(
        farmerId: String,
        name: String,
        category: String,
        quantityKg: Double,
        totalCost: Double,
        lowThresholdKg: Double = 50.0
    ): FeedStockEntity = withContext(Dispatchers.IO) {
        val stock = FeedStockEntity(
            farmerId = farmerId,
            name = name,
            category = category,
            quantityKg = quantityKg,
            lowStockThresholdKg = lowThresholdKg,
            unitPricePerKg = if (quantityKg > 0.0) totalCost / quantityKg else 0.0,
            isTransitionSalt = category == "ANIONIC_SALT"
        )
        db.withTransaction {
            db.healthMilkFinanceDao().upsertFeedStock(stock)
            if (totalCost > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = if (category in setOf("GREEN_FODDER", "DRY_FODDER", "SILAGE")) "exp_fodder" else "exp_feed",
                        amount = totalCost,
                        transactionDate = System.currentTimeMillis(),
                        isTransitionCost = stock.isTransitionSalt,
                        isAutoGenerated = true,
                        sourceRecordId = stock.stockId,
                        sourceCollection = "feed_stock",
                        notes = "Feed stock: $name (${quantityKg} kg)"
                    )
                )
            }
        }
        stock
    }

    suspend fun upsertPolicy(
        farmerId: String,
        animal: AnimalEntity,
        policyNumber: String,
        providerName: String,
        sumInsured: Long,
        premiumAmount: Double,
        startDateMs: Long,
        endDateMs: Long
    ): InsurancePolicyEntity = withContext(Dispatchers.IO) {
        val daysLeft = ((endDateMs - System.currentTimeMillis()) / 86_400_000L).toInt()
        val status = when {
            daysLeft < 0 -> InsuranceStatus.EXPIRED
            daysLeft <= 30 -> InsuranceStatus.EXPIRING_SOON
            else -> InsuranceStatus.ACTIVE
        }
        val policy = InsurancePolicyEntity(
            farmerId = farmerId,
            animalId = animal.animalId,
            earTagSnapshot = animal.earTag,
            policyNumber = policyNumber.trim(),
            providerName = providerName.trim(),
            sumInsured = sumInsured,
            premiumAmount = premiumAmount,
            startDate = startDateMs,
            endDate = endDateMs,
            status = status,
            isMockData = animal.isMockData
        )
        db.withTransaction {
            db.healthMilkFinanceDao().upsertPolicy(policy)
            if (premiumAmount > 0.0) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        farmerId = farmerId,
                        track = TransactionTrack.EXPENSE,
                        masterCategoryId = "exp_insurance",
                        leafCategoryId = "exp_insurance_leaf_1",
                        amount = premiumAmount,
                        transactionDate = startDateMs,
                        animalId = animal.animalId,
                        vendorOrParty = providerName,
                        isAutoGenerated = true,
                        sourceRecordId = policy.policyId,
                        sourceCollection = "insurance_policies",
                        notes = "Policy #$policyNumber (${animal.earTag})",
                        isMockData = animal.isMockData
                    )
                )
            }
        }
        syncEngine.enqueueChange(farmerId, "insurance_policies", policy.policyId, 3, mapOf("policyNumber" to policy.policyNumber), isMockData = animal.isMockData)
        policy
    }

    /**
     * INS v3.3.0 Forward-Only Insurance Claim FSM:
     * DRAFT -> FILED -> UNDER_REVIEW -> APPROVED / PARTIAL / REJECTED -> PAID (triggers auto-INCOME + Animal Status=DECEASED if DEATH).
     */
    suspend fun advanceClaimStatus(
        claim: InsuranceClaimEntity,
        nextStatus: ClaimStatus,
        payoutAmount: Long? = null,
        ifscCode: String? = null
    ): Result<InsuranceClaimEntity> = withContext(Dispatchers.IO) {
        val allowed = when (claim.status) {
            ClaimStatus.DRAFT -> setOf(ClaimStatus.FILED)
            ClaimStatus.FILED -> setOf(ClaimStatus.UNDER_REVIEW)
            ClaimStatus.UNDER_REVIEW -> setOf(ClaimStatus.APPROVED, ClaimStatus.PARTIAL, ClaimStatus.REJECTED)
            ClaimStatus.APPROVED, ClaimStatus.PARTIAL -> setOf(ClaimStatus.PAID)
            ClaimStatus.REJECTED, ClaimStatus.PAID -> emptySet()
        }
        if (nextStatus !in allowed) {
            return@withContext Result.failure(IllegalStateException("Illegal transition ${claim.status} -> $nextStatus (Claims FSM is forward-only)."))
        }
        if (!ifscCode.isNullOrBlank() && !ValidationFirewall.validateIfsc(ifscCode)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid IFSC code format (Expected: AAAA0BBBBBB)."))
        }

        val finalPaid = if (nextStatus == ClaimStatus.PAID) (payoutAmount ?: claim.approvedAmount ?: claim.claimAmountRequested) else claim.paidAmount
        val txnId = if (nextStatus == ClaimStatus.PAID && (finalPaid ?: 0L) > 0L) "txn_clm_${claim.claimId}" else claim.linkedSettlementTxnId
        val updated = claim.copy(
            status = nextStatus,
            approvedAmount = if (nextStatus in setOf(ClaimStatus.APPROVED, ClaimStatus.PARTIAL)) (payoutAmount ?: claim.claimAmountRequested) else claim.approvedAmount,
            paidAmount = finalPaid,
            ifscCode = ifscCode ?: claim.ifscCode,
            linkedSettlementTxnId = txnId
        )
        db.withTransaction {
            db.healthMilkFinanceDao().upsertClaim(updated)
            if (nextStatus == ClaimStatus.PAID && txnId != null && (finalPaid ?: 0L) > 0L) {
                db.healthMilkFinanceDao().upsertTransaction(
                    FinancialTransactionEntity(
                        transactionId = txnId,
                        farmerId = claim.farmerId,
                        track = TransactionTrack.INCOME,
                        masterCategoryId = "inc_insurance",
                        leafCategoryId = "inc_insurance_leaf_1",
                        amount = finalPaid!!.toDouble(),
                        transactionDate = System.currentTimeMillis(),
                        animalId = claim.animalId,
                        isAutoGenerated = true,
                        sourceRecordId = claim.claimId,
                        sourceCollection = "insurance_claims",
                        notes = "Insurance Claim Settlement #${claim.claimId}",
                        isMockData = claim.isMockData
                    )
                )
            }
        }
        Result.success(updated)
    }
}
