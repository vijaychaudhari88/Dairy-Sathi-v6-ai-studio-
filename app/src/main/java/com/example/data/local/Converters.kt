package com.example.data.local

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class Species { COW, BUFFALO }
enum class Gender { FEMALE, MALE }

enum class AnimalStatus {
    CALF,
    HEIFER,
    MILKING,
    PREGNANT,
    DRY,
    RECENTLY_CALVED,
    DRY_AND_OPEN,
    BULL,
    SOLD,
    DECEASED,
    TRANSFERRED
}

enum class MilkEntryMode { BI_MONTHLY, INDIVIDUAL_DAILY }
enum class MilkShift { MORNING, NOON, EVENING, FULL_DAY }

enum class WasteReason {
    NONE,
    SPILL,
    MASTITIS,
    WITHDRAWAL,
    QUALITY,
    STORAGE,
    COLOSTRUM_NO_CALF,
    OTHER
}

enum class AlertPriority(val weight: Int) {
    RED(4),
    ORANGE(3),
    YELLOW(2),
    GREEN(1)
}

enum class AlertType {
    CALVING_DUE,
    HEAT_EXPECTED,
    OPTIMAL_AI_WINDOW,
    PD_DUE,
    DRY_OFF_PHASE_1,
    DRY_OFF_PHASE_2,
    VACCINATION_DUE,
    DEWORMING_DUE,
    DEHORNING_DUE,
    MILK_WITHDRAWAL_ACTIVE,
    HEALTH_FOLLOW_UP,
    REPEAT_BREEDER,
    CULL_AGE_APPROACHING,
    SEVERE_HEALTH_24H,
    INSURANCE_EXPIRING,
    INSURANCE_CLAIM_ACTION,
    RETAINED_PLACENTA_18H,
    PREGNANCY_LOSS_FOLLOWUP,
    HERD_EPIDEMIC_WARNING,
    BARREN_FEED_DRAIN,
    LOW_MILK_YIELD_ANOMALY,
    TRANSITION_FEED_PROCUREMENT,
    CLOSE_UP_RATION_START,
    BRUCELLOSIS_QUARANTINE_ACTIVE
}

enum class ActivityType {
    ANIMAL_ADDED,
    ANIMAL_EDITED,
    ANIMAL_SOLD,
    ANIMAL_DECEASED,
    ANIMAL_TRANSFERRED,
    ANIMAL_RESTORED,
    TAG_CHANGED,
    HEAT_LOGGED,
    AI_SERVICED,
    PD_TESTED,
    CALVING_LOGGED,
    PREGNANCY_LOSS_LOGGED,
    VACCINATION_GIVEN,
    DEWORMING_GIVEN,
    DEHORNING_GIVEN,
    HEALTH_TREATMENT_LOGGED,
    MILK_RECORDED,
    FINANCE_OR_INSURANCE_LOGGED
}

enum class TransactionTrack { EXPENSE, INCOME, DEBT_LOAN }
enum class PaymentStatus { COMPLETED, PENDING }
enum class ClaimStatus { DRAFT, FILED, UNDER_REVIEW, APPROVED, PARTIAL, REJECTED, PAID }
enum class InsuranceStatus { ACTIVE, EXPIRING_SOON, EXPIRED, CLAIM_FILED, CANCELLED }

enum class PregnancyLossType {
    EARLY_EMBRYONIC_DEATH,
    FIRST_TRIMESTER_ABORTION,
    MID_GESTATION_ABORTION,
    LATE_TERM_ABORTION,
    STILLBIRTH,
    UTERINE_PROLAPSE,
    MUMMIFICATION,
    TORSION_OR_DYSTOCIA_LOSS
}

enum class CloseUpAnomalyType {
    OFF_FEED,
    SEVERE_UDDER_EDEMA,
    FOUL_DISCHARGE,
    DOWNER_COW,
    CUSTOM_BCS_ANOMALY
}

enum class HealthSeverity { MILD, MODERATE, SEVERE, CRITICAL }
enum class HealthOutcome { ONGOING, RECOVERING, RESOLVED, DIED }

class DairyTypeConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter fun fromStringList(list: List<String>?): String = json.encodeToString(list ?: emptyList())
    @TypeConverter fun toStringList(raw: String?): List<String> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())

    @TypeConverter fun fromSpecies(v: Species) = v.name
    @TypeConverter fun toSpecies(v: String) = enumValues<Species>().firstOrNull { it.name == v } ?: Species.COW

    @TypeConverter fun fromGender(v: Gender) = v.name
    @TypeConverter fun toGender(v: String) = enumValues<Gender>().firstOrNull { it.name == v } ?: Gender.FEMALE

    @TypeConverter fun fromAnimalStatus(v: AnimalStatus) = v.name
    @TypeConverter fun toAnimalStatus(v: String) = enumValues<AnimalStatus>().firstOrNull { it.name == v } ?: AnimalStatus.MILKING

    @TypeConverter fun fromSyncStatus(v: SyncStatus) = v.name
    @TypeConverter fun toSyncStatus(v: String) = enumValues<SyncStatus>().firstOrNull { it.name == v } ?: SyncStatus.PENDING_UPLOAD

    @TypeConverter fun fromTimestampConf(v: TimestampConfidence) = v.name
    @TypeConverter fun toTimestampConf(v: String) = enumValues<TimestampConfidence>().firstOrNull { it.name == v } ?: TimestampConfidence.DEVICE_UNVERIFIED

    @TypeConverter fun fromMilkEntryMode(v: MilkEntryMode) = v.name
    @TypeConverter fun toMilkEntryMode(v: String) = enumValues<MilkEntryMode>().firstOrNull { it.name == v } ?: MilkEntryMode.BI_MONTHLY

    @TypeConverter fun fromMilkShift(v: MilkShift) = v.name
    @TypeConverter fun toMilkShift(v: String) = enumValues<MilkShift>().firstOrNull { it.name == v } ?: MilkShift.FULL_DAY

    @TypeConverter fun fromWasteReason(v: WasteReason) = v.name
    @TypeConverter fun toWasteReason(v: String) = enumValues<WasteReason>().firstOrNull { it.name == v } ?: WasteReason.NONE

    @TypeConverter fun fromAlertPriority(v: AlertPriority) = v.name
    @TypeConverter fun toAlertPriority(v: String) = enumValues<AlertPriority>().firstOrNull { it.name == v } ?: AlertPriority.YELLOW

    @TypeConverter fun fromAlertType(v: AlertType) = v.name
    @TypeConverter fun toAlertType(v: String) = enumValues<AlertType>().firstOrNull { it.name == v } ?: AlertType.HEALTH_FOLLOW_UP

    @TypeConverter fun fromActivityType(v: ActivityType) = v.name
    @TypeConverter fun toActivityType(v: String) = enumValues<ActivityType>().firstOrNull { it.name == v } ?: ActivityType.ANIMAL_ADDED

    @TypeConverter fun fromTransactionTrack(v: TransactionTrack) = v.name
    @TypeConverter fun toTransactionTrack(v: String) = enumValues<TransactionTrack>().firstOrNull { it.name == v } ?: TransactionTrack.EXPENSE

    @TypeConverter fun fromPaymentStatus(v: PaymentStatus) = v.name
    @TypeConverter fun toPaymentStatus(v: String) = enumValues<PaymentStatus>().firstOrNull { it.name == v } ?: PaymentStatus.COMPLETED

    @TypeConverter fun fromClaimStatus(v: ClaimStatus) = v.name
    @TypeConverter fun toClaimStatus(v: String) = enumValues<ClaimStatus>().firstOrNull { it.name == v } ?: ClaimStatus.DRAFT

    @TypeConverter fun fromInsuranceStatus(v: InsuranceStatus) = v.name
    @TypeConverter fun toInsuranceStatus(v: String) = enumValues<InsuranceStatus>().firstOrNull { it.name == v } ?: InsuranceStatus.ACTIVE

    @TypeConverter fun fromLossType(v: PregnancyLossType) = v.name
    @TypeConverter fun toLossType(v: String) = enumValues<PregnancyLossType>().firstOrNull { it.name == v } ?: PregnancyLossType.EARLY_EMBRYONIC_DEATH

    @TypeConverter fun fromCloseUpAnomaly(v: CloseUpAnomalyType) = v.name
    @TypeConverter fun toCloseUpAnomaly(v: String) = enumValues<CloseUpAnomalyType>().firstOrNull { it.name == v } ?: CloseUpAnomalyType.OFF_FEED

    @TypeConverter fun fromSeverity(v: HealthSeverity) = v.name
    @TypeConverter fun toSeverity(v: String) = enumValues<HealthSeverity>().firstOrNull { it.name == v } ?: HealthSeverity.MILD

    @TypeConverter fun fromOutcome(v: HealthOutcome) = v.name
    @TypeConverter fun toOutcome(v: String) = enumValues<HealthOutcome>().firstOrNull { it.name == v } ?: HealthOutcome.ONGOING
}
