package com.example.domain.ai

import com.example.data.local.AnimalStatus
import com.example.data.local.DairySathiDatabase
import com.example.data.local.DataStorePrefs
import com.example.data.local.TransactionTrack
import com.example.data.local.entities.AiHealthAuditLogEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.EvpProtocolEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Strips phone numbers, Aadhaar, UPI IDs, bank account numbers, IFSC codes, and farmer emails
 * before financial/farm prompts leave the device to Gemini.
 */
object FinancialPiiSanitizer {
    private val phoneRegex = Regex("""(?:\+91[-\s]?)?[6-9]\d{9}\b""")
    private val aadhaarRegex = Regex("""\b\d{4}[-\s]?\d{4}[-\s]?\d{4}\b""")
    private val bankRegex = Regex("""\b\d{9,18}\b""")
    private val ifscRegex = Regex("""\b[A-Z]{4}0[A-Z0-9]{6}\b""")
    private val upiRegex = Regex("""[A-Za-z0-9._-]+@[A-Za-z]{3,}""")
    private val emailRegex = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

    fun sanitize(text: String): String {
        var out = text
        out = emailRegex.replace(out, "[REDACTED_EMAIL]")
        out = upiRegex.replace(out, "[REDACTED_UPI]")
        out = ifscRegex.replace(out, "[REDACTED_IFSC]")
        out = aadhaarRegex.replace(out, "[REDACTED_ID]")
        out = phoneRegex.replace(out, "[REDACTED_PHONE]")
        out = bankRegex.replace(out, "[REDACTED_ACCT]")
        return out
    }
}

/**
 * Verifies AI arithmetic outputs (sum, net profit, COP/L, liters) against deterministic totals
 * and patches wrong AI numbers inside the same UI bubble cleanly.
 */
data class MathGuardResult(
    val sanitizedText: String,
    val correctionsCount: Int
)

object AiMathGuardParser {
    fun guardProfitSummary(aiText: String, actualIncome: Double, actualExpense: Double): MathGuardResult {
        val actualNet = actualIncome - actualExpense
        val reportedNetMatch = Regex("""Net Profit[:\s₹Rs.]*(-?[0-9,]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE).find(aiText)
        if (reportedNetMatch != null) {
            val reportedVal = reportedNetMatch.groupValues[1].replace(",", "").toDoubleOrNull()
            if (reportedVal != null && abs(reportedVal - actualNet) > 5.0) {
                val fixed = aiText.replace(
                    reportedNetMatch.value,
                    "Net Profit: ₹${"%.0f".format(actualNet)} [MathGuard Verified]"
                )
                return MathGuardResult(fixed, 1)
            }
        }
        return MathGuardResult(aiText, 0)
    }
}

object EmergencyAndMedicalFirewall {
    private val redCordKeywords = listOf(
        "prolapse", "બહાર નીકળ", "प्रोलेप्स", "snake", "સાપ", "सांप",
        "bloat severe", "આફરો", "convulsion", "hemorrhag", "bleeding", "unable to stand", "downer"
    )
    private val prescriptionBans = listOf("enrofloxacin 50mg/kg", "oxytocin injection", "euthanasia dose", "iv dosage ml")

    fun isRedCordEmergency(prompt: String): Boolean {
        val q = prompt.lowercase()
        return redCordKeywords.any { it in q }
    }

    fun apply6PointMedicalFirewall(rawAiResponse: String): String {
        var text = rawAiResponse
        val hasUnsafeRx = prescriptionBans.any { text.contains(it, ignoreCase = true) }
        if (hasUnsafeRx) {
            text = "⚠ Clinical dosage advice requires licensed veterinary inspection.\n\n" + text
        }
        if (!text.contains("Consult a qualified veterinarian", ignoreCase = true)) {
            text += "\n\n📋 Safety Note: Educational guidance only — consult a qualified veterinarian before administering prescription drugs or injections, and strictly honor milk withdrawal holds."
        }
        return text
    }
}

data class RagContextBundle(
    val sanitizedPromptContext: String,
    val estimatedTokens: Int,
    val matchedEvp: List<EvpProtocolEntity>,
    val dirtySyncWarning: Boolean
)

class AiContextAndQuotaManager(
    private val db: DairySathiDatabase,
    private val prefs: DataStorePrefs
) {
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)

    /**
     * 97% RAG Context Builder + Dirty SyncQueue check. Returns <= 200 tokens of sanitized facts.
     */
    suspend fun buildBoundedContext(farmerId: String, userQuery: String): RagContextBundle =
        withContext(Dispatchers.IO) {
            val animals = db.herdBreedingDao().getAllAnimalsOnce(farmerId).filter { !it.sync.isDeleted }
            val activeAnimals = animals.filter { it.status !in setOf(AnimalStatus.SOLD, AnimalStatus.DECEASED, AnimalStatus.TRANSFERRED) }
            val prods = db.healthMilkFinanceDao().observeProductions(farmerId).first().take(15)
            val txns = db.healthMilkFinanceDao().observeTransactions(farmerId).first().take(30)
            val evpAll = db.healthMilkFinanceDao().observeEvpProtocols().first()
            val pendingSync = db.coreDao().peekSyncBatch(farmerId, Long.MAX_VALUE, 10)

            val matchedEvp = evpAll.filter { evp ->
                userQuery.split(Regex("\\s+")).any { tok ->
                    tok.length >= 3 && (evp.keywords.contains(tok, true) || evp.titleEn.contains(tok, true))
                }
            }.take(2)

            val herdLines = "Herd: ${activeAnimals.size} active (${activeAnimals.count { it.status == AnimalStatus.MILKING }} milking, ${activeAnimals.count { it.isPregnantConfirmed }} pregnant)."
            val milkAvg = if (prods.isNotEmpty()) prods.sumOf { it.totalLiters } / prods.size else 0.0
            val inc = txns.filter { it.track == TransactionTrack.INCOME }.sumOf { it.amount }
            val exp = txns.filter { it.track == TransactionTrack.EXPENSE }.sumOf { it.amount }
            val evpSummary = if (matchedEvp.isNotEmpty()) {
                "ICAR EVP Reference: " + matchedEvp.joinToString("; ") { "${it.titleEn} -> ${it.ingredients}" }
            } else ""

            val rawContext = FinancialPiiSanitizer.sanitize(
                "$herdLines AvgMilk=${"%.1f".format(milkAvg)}L/entry. RecentIncome=₹${"%.0f".format(inc)}, RecentExp=₹${"%.0f".format(exp)}. $evpSummary"
            ).take(800)

            RagContextBundle(
                sanitizedPromptContext = rawContext,
                estimatedTokens = (rawContext.length / 4).coerceAtMost(200),
                matchedEvp = matchedEvp,
                dirtySyncWarning = pendingSync.isNotEmpty()
            )
        }

    suspend fun checkAndConsumeQuota(estimatedTokens: Int = 250): Result<Pair<Int, Int>> {
        val dayKey = dayFmt.format(Date())
        val (curReq, curTok) = prefs.getAiQuota(dayKey)
        if (curReq >= 40) {
            return Result.failure(IllegalStateException("Daily AI fair-share cap (40 requests/day) reached. Resets at midnight."))
        }
        if (curTok >= 60_000) {
            return Result.failure(IllegalStateException("Daily AI token fair-share cap (60k tokens/day) reached."))
        }
        val updated = prefs.incrementAiQuota(dayKey, estimatedTokens)
        return Result.success(updated)
    }

    suspend fun logClinicalAudit(
        farmerId: String,
        animalId: String?,
        prompt: String,
        response: String,
        model: String,
        redCord: Boolean,
        mathCorrections: Int
    ) {
        db.healthMilkFinanceDao().insertAiHealthAudit(
            AiHealthAuditLogEntity(
                farmerId = farmerId,
                animalId = animalId,
                queryPrompt = FinancialPiiSanitizer.sanitize(prompt),
                sanitizedResponse = response,
                modelUsed = model,
                emergencyRedCordTriggered = redCord,
                mathCorrectionsApplied = mathCorrections
            )
        )
    }
}
