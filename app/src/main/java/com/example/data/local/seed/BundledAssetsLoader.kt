package com.example.data.local.seed

import android.content.Context
import com.example.data.local.entities.EvpProtocolEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class VaccineProtocolDto(
    val code: String,
    val nameEn: String,
    val nameGu: String,
    val nameHi: String,
    val intervalDays: Int,
    val calfMinAgeDays: Int,
    val calfMaxAgeDays: Int = Int.MAX_VALUE,
    val boosterDays: Int = 0,
    val pregnantSafe: Boolean = true,
    val femaleCalfOnly: Boolean = false,
    val species: String = "BOTH",
    val mandatoryScoreWeight: Int = 5
)

@Serializable
data class OfflineHealthConditionDto(
    val id: String,
    val title: String,
    val severity: String,
    val emergencyRedCord: Boolean,
    val triageSteps: List<String>
)

@Serializable
data class AiNameBankDto(
    val cowFemale: List<String> = emptyList(),
    val buffaloFemale: List<String> = emptyList(),
    val maleAndBull: List<String> = emptyList(),
    val calf: List<String> = emptyList()
)

@Serializable
private data class EvpJsonItem(
    val id: String,
    val conditionKey: String,
    val titleEn: String,
    val titleGu: String,
    val titleHi: String,
    val keywords: String,
    val ingredients: String,
    val preparation: String,
    val adultDose: String,
    val calfDose: String,
    val icarValidated: Boolean,
    val milkWithdrawalDays: Int,
    val contraindications: String
)

object BundledAssetsLoader {
    private val json = Json { ignoreUnknownKeys = true }

    fun loadEvpProtocols(context: Context): List<EvpProtocolEntity> {
        val raw = readAsset(context, "evp_protocols.json") ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<EvpJsonItem>>(raw).map {
                EvpProtocolEntity(
                    evpId = it.id,
                    conditionKey = it.conditionKey,
                    titleEn = it.titleEn,
                    titleGu = it.titleGu,
                    titleHi = it.titleHi,
                    keywords = it.keywords,
                    ingredients = it.ingredients,
                    preparation = it.preparation,
                    adultDose = it.adultDose,
                    calfDose = it.calfDose,
                    icarValidated = it.icarValidated,
                    milkWithdrawalDays = it.milkWithdrawalDays,
                    contraindications = it.contraindications
                )
            }
        }.getOrDefault(emptyList())
    }

    fun loadVaccineProtocols(context: Context): List<VaccineProtocolDto> {
        val raw = readAsset(context, "vaccination_protocols.json") ?: return emptyList()
        return runCatching { json.decodeFromString<List<VaccineProtocolDto>>(raw) }.getOrDefault(emptyList())
    }

    fun loadOfflineHealthTree(context: Context): List<OfflineHealthConditionDto> {
        val raw = readAsset(context, "offline_health_tree.json") ?: return emptyList()
        return runCatching { json.decodeFromString<List<OfflineHealthConditionDto>>(raw) }.getOrDefault(emptyList())
    }

    fun loadNameBank(context: Context): AiNameBankDto {
        val raw = readAsset(context, "ai_name_bank.json") ?: return AiNameBankDto()
        return runCatching { json.decodeFromString<AiNameBankDto>(raw) }.getOrDefault(AiNameBankDto())
    }

    private fun readAsset(context: Context, fileName: String): String? = runCatching {
        context.assets.open(fileName).bufferedReader().use { it.readText() }
    }.getOrNull()
}
