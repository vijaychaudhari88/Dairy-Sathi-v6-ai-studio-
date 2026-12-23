package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.ai.AiContextAndQuotaManager
import com.example.domain.ai.AiMathGuardParser
import com.example.domain.ai.EmergencyAndMedicalFirewall
import com.example.domain.ai.FinancialPiiSanitizer
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String, val redCordEmergency: Boolean = false) : AiStreamState
    data class Success(val text: String, val modelUsed: String, val redCordEmergency: Boolean = false) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

@Serializable
data class MilkSlipOcrResult(
    val dateStr: String = "",
    val shift: String = "MORNING",
    val liters: Double = 0.0,
    val fatPercent: Double = 0.0,
    val snfPercent: Double = 0.0,
    val ratePerLiter: Double = 0.0,
    val totalAmount: Double = 0.0
)

class GeminiAiRepository(
    private val contextManager: AiContextAndQuotaManager
) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun buildTextModel(modelName: String, level: ThinkingLevel, systemPrompt: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPrompt) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        buildTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = SYSTEM_INSTRUCTION
        )
    }

    private val fallbackChatModel by lazy {
        buildTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = SYSTEM_INSTRUCTION
        )
    }

    private val ocrSchema = Schema.obj(
        properties = mapOf(
            "dateStr" to Schema.string(description = "Date string printed on slip"),
            "shift" to Schema.enumeration(values = listOf("MORNING", "EVENING"), description = "Morning or Evening shift"),
            "liters" to Schema.double(description = "Milk volume in liters or kg"),
            "fatPercent" to Schema.double(description = "Milk FAT percentage"),
            "snfPercent" to Schema.double(description = "Milk SNF percentage"),
            "ratePerLiter" to Schema.double(description = "Price rate per liter"),
            "totalAmount" to Schema.double(description = "Total amount in rupees")
        ),
        optionalProperties = listOf("snfPercent", "ratePerLiter")
    )

    private fun buildOcrModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = ocrSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

    private val primaryOcrModel by lazy { buildOcrModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackOcrModel by lazy { buildOcrModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    fun streamDairyAdvisor(
        farmerId: String,
        userPrompt: String,
        languageCode: String = "en",
        animalId: String? = null,
        totalIncomeForMathGuard: Double = 0.0,
        totalExpenseForMathGuard: Double = 0.0
    ): Flow<AiStreamState> = flow {
        emit(AiStreamState.Loading)
        val redCord = EmergencyAndMedicalFirewall.isRedCordEmergency(userPrompt)
        val quotaCheck = contextManager.checkAndConsumeQuota(estimatedTokens = 300)
        if (quotaCheck.isFailure) {
            emit(AiStreamState.Error(quotaCheck.exceptionOrNull()?.message ?: "Daily AI quota reached."))
            return@flow
        }

        try {
            val rag = contextManager.buildBoundedContext(farmerId, userPrompt)
            val safePrompt = FinancialPiiSanitizer.sanitize(userPrompt)
            val langInstruction = when (languageCode) {
                "gu" -> "Respond in simple rural Gujarati (ગુજરાતી)."
                "hi" -> "Respond in simple Hindi (हिन्दी)."
                else -> "Respond in concise, practical Indian English."
            }
            val dirtyNote = if (rag.dirtySyncWarning) " (Note: local offline changes pending sync)." else ""
            val compositePrompt = "Farm Facts: ${rag.sanitizedPromptContext}$dirtyNote\n$langInstruction\nQuestion: $safePrompt"

            var usedModel = "gemini-4-hydrogen"
            val finalRaw = runWithFallback(
                primary = primaryChatModel,
                fallback = fallbackChatModel,
                onFallback = { usedModel = "gemini-3.5-flash-lite" }
            ) { model ->
                val acc = StringBuilder()
                model.generateContentStream(compositePrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        acc.append(delta)
                        emit(AiStreamState.Streaming(acc.toString(), redCord))
                    }
                }
                acc.toString()
            }

            if (finalRaw.isBlank()) {
                emit(AiStreamState.Error("Gemini returned an empty response. Please try again."))
                return@flow
            }

            val mathGuarded = AiMathGuardParser.guardProfitSummary(
                finalRaw,
                totalIncomeForMathGuard,
                totalExpenseForMathGuard
            )
            val clinicalSafe = EmergencyAndMedicalFirewall.apply6PointMedicalFirewall(mathGuarded.sanitizedText)

            contextManager.logClinicalAudit(
                farmerId = farmerId,
                animalId = animalId,
                prompt = safePrompt,
                response = clinicalSafe,
                model = usedModel,
                redCord = redCord,
                mathCorrections = mathGuarded.correctionsCount
            )
            emit(AiStreamState.Success(clinicalSafe, usedModel, redCord))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI Advisor timed out after fallback", e)
            emit(AiStreamState.Error("AI request timed out after 60s. Check internet connection and retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI Advisor failed", e)
            emit(AiStreamState.Error(e.localizedMessage ?: "AI consultation failed."))
        }
    }

    suspend fun extractMilkSlipFromBitmap(bitmap: Bitmap): Result<MilkSlipOcrResult> {
        val quotaCheck = contextManager.checkAndConsumeQuota(estimatedTokens = 350)
        if (quotaCheck.isFailure) return Result.failure(quotaCheck.exceptionOrNull()!!)

        return try {
            val prompt = content {
                image(bitmap)
                text("Extract milk collection slip fields accurately into the JSON schema.")
            }
            val rawJson = runWithFallback(primary = primaryOcrModel, fallback = fallbackOcrModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("OCR returned empty response."))
            }
            Result.success(json.decodeFromString<MilkSlipOcrResult>(rawJson))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Milk Slip OCR failed", e)
            Result.failure(e)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "high demand", "resource exhausted", "quota", "rate limit", "too many requests", "deadline exceeded").any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        onFallback: () -> Unit = {},
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(25_000L) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary gemini-4-hydrogen timed out (25s); failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary gemini-4-hydrogen hit transient failure; failing over", e)
        }
        onFallback()
        return withTimeout(35_000L) { block(fallback) }
    }

    companion object {
        private const val TAG = "GeminiAiRepository"
        private const val SYSTEM_INSTRUCTION =
            "You are Dairy Sathi Veterinary & Farm Economics Co-pilot for Indian dairy farmers (Gir, HF, Murrah, Mehsana buffalo). " +
                "Cite ICAR/NDDB practices, never invent numeric totals outside provided farm context, and advise consulting a qualified veterinarian for emergencies."
    }
}
