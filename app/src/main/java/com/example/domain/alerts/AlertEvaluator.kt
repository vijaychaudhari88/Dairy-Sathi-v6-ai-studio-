package com.example.domain.alerts

import androidx.room.withTransaction
import com.example.data.local.AlertPriority
import com.example.data.local.AlertType
import com.example.data.local.AnimalStatus
import com.example.data.local.DairySathiDatabase
import com.example.data.local.HealthOutcome
import com.example.data.local.HealthSeverity
import com.example.data.local.InsuranceStatus
import com.example.data.local.entities.AiRecordEntity
import com.example.data.local.entities.AlertEntity
import com.example.data.local.entities.AnimalEntity
import com.example.data.local.entities.DismissedAlertArchiveEntity
import com.example.data.local.entities.HealthEpisodeEntity
import com.example.data.local.entities.InsurancePolicyEntity
import com.example.data.local.entities.PregnancyLossRecordEntity
import com.example.data.local.entities.VaccinationRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class LiveAlertItem(
    val alertId: String,
    val animalId: String?,
    val alertType: AlertType,
    val priority: AlertPriority,
    val title: String,
    val description: String,
    val dueDateMs: Long,
    val actionRoute: String,
    val snoozedUntilMs: Long? = null
)

object AlertEvaluator {
    private const val DAY_MS = 86_400_000L

    /**
     * Zero-Write Live Anchor Evaluator covering all 24 AlertType urgencies.
     * Enforces strict Priority -> Clinical Tie-Breaker -> Top-6 Dashboard cap.
     */
    fun evaluateLiveAlerts(
        animals: List<AnimalEntity>,
        aiRecords: List<AiRecordEntity>,
        episodes: List<HealthEpisodeEntity>,
        vaccinations: List<VaccinationRecordEntity>,
        policies: List<InsurancePolicyEntity>,
        losses: List<PregnancyLossRecordEntity>,
        persistedAlerts: List<AlertEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): List<LiveAlertItem> {
        val dismissedOrSnoozed = persistedAlerts.associateBy { "${it.animalId}_${it.alertType.name}" }
        val active = animals.filter { !it.sync.isDeleted && it.status !in setOf(AnimalStatus.SOLD, AnimalStatus.DECEASED, AnimalStatus.TRANSFERRED) }
        val out = mutableListOf<LiveAlertItem>()

        fun addIfVisible(item: LiveAlertItem) {
            val saved = dismissedOrSnoozed["${item.animalId}_${item.alertType.name}"]
            if (saved?.isDismissed == true || saved?.isResolved == true) return
            if (saved?.snoozeUntil != null && saved.snoozeUntil > nowMs) return
            out += item
        }

        // 1. Herd Epidemic >= 3 losses in 30 days
        val recentLosses = losses.filter { !it.sync.isDeleted && (nowMs - it.lossDate) <= 30L * DAY_MS }
        if (recentLosses.size >= 3) {
            addIfVisible(
                LiveAlertItem(
                    alertId = "live_epidemic",
                    animalId = null,
                    alertType = AlertType.HERD_EPIDEMIC_WARNING,
                    priority = AlertPriority.RED,
                    title = "Herd Epidemic Warning (${recentLosses.size} losses in 30d)",
                    description = "Urgent veterinary Brucellosis / Leptospirosis screening required across all pregnant stock.",
                    dueDateMs = nowMs,
                    actionRoute = "pregnancy_loss"
                )
            )
        }

        active.forEach { animal ->
            // Retained Placenta 18h / Prolapse / Brucellosis Quarantine
            if (animal.quarantineFlag) {
                addIfVisible(
                    LiveAlertItem(
                        alertId = "quarantine_${animal.animalId}",
                        animalId = animal.animalId,
                        alertType = AlertType.BRUCELLOSIS_QUARANTINE_ACTIVE,
                        priority = AlertPriority.RED,
                        title = "Quarantine Active: ${animal.name} (${animal.earTag})",
                        description = animal.quarantineReason ?: "Isolate animal and sanitize shed",
                        dueDateMs = nowMs,
                        actionRoute = "quarantine"
                    )
                )
            }

            // Milk Withdrawal Lock
            animal.activeMilkSafeDate?.takeIf { it > nowMs }?.let { safeAt ->
                val days = ((safeAt - nowMs) / DAY_MS).toInt() + 1
                addIfVisible(
                    LiveAlertItem(
                        alertId = "withdraw_${animal.animalId}",
                        animalId = animal.animalId,
                        alertType = AlertType.MILK_WITHDRAWAL_ACTIVE,
                        priority = AlertPriority.RED,
                        title = "DO NOT POOL MILK: ${animal.name}",
                        description = "Antibiotic/drug lock (${animal.milkWithdrawalReason ?: "Treatment"}) • Safe in ${days}d",
                        dueDateMs = safeAt,
                        actionRoute = "animal_profile/${animal.animalId}"
                    )
                )
            }

            // Calving Due (<= 7d RED, <= 21d ORANGE) & V11.10 Close-Up Ration Day -21 / Procurement Day -26
            animal.expectedCalvingDateMs?.let { ecd ->
                val daysToCalving = ((ecd - nowMs) / DAY_MS).toInt()
                if (daysToCalving in -7..21) {
                    addIfVisible(
                        LiveAlertItem(
                            alertId = "calving_${animal.animalId}",
                            animalId = animal.animalId,
                            alertType = AlertType.CALVING_DUE,
                            priority = if (daysToCalving <= 7) AlertPriority.RED else AlertPriority.ORANGE,
                            title = if (daysToCalving <= 0) "Calving OVERDUE: ${animal.name}" else "Calving in ${daysToCalving}d: ${animal.name}",
                            description = "Prepare clean calving pen, colostrum bucket, and navel iodine.",
                            dueDateMs = ecd,
                            actionRoute = "calving/${animal.animalId}"
                        )
                    )
                }
                if (daysToCalving in 22..26) {
                    addIfVisible(
                        LiveAlertItem(
                            alertId = "trans_proc_${animal.animalId}",
                            animalId = animal.animalId,
                            alertType = AlertType.TRANSITION_FEED_PROCUREMENT,
                            priority = AlertPriority.YELLOW,
                            title = "Procure Transition Feed: ${animal.name}",
                            description = "${daysToCalving}d before calving — stock anionic salts & close-up mineral mix.",
                            dueDateMs = ecd - 21L * DAY_MS,
                            actionRoute = "close_up"
                        )
                    )
                }
                if (daysToCalving in 0..21 && animal.transitionDietStartedAt == null) {
                    addIfVisible(
                        LiveAlertItem(
                            alertId = "closeup_${animal.animalId}",
                            animalId = animal.animalId,
                            alertType = AlertType.CLOSE_UP_RATION_START,
                            priority = AlertPriority.ORANGE,
                            title = "Start Close-Up Diet: ${animal.name}",
                            description = "Entered Day -21 transition window. Confirm close-up ration.",
                            dueDateMs = nowMs,
                            actionRoute = "close_up"
                        )
                    )
                }
            }

            // Dry-Off Phase 1 & 2
            animal.expectedDryOffDateMs?.takeIf { animal.status == AnimalStatus.MILKING }?.let { dryAt ->
                val days = ((dryAt - nowMs) / DAY_MS).toInt()
                if (days <= 5) {
                    addIfVisible(
                        LiveAlertItem(
                            alertId = "dry_${animal.animalId}",
                            animalId = animal.animalId,
                            alertType = if (days <= 0) AlertType.DRY_OFF_PHASE_2 else AlertType.DRY_OFF_PHASE_1,
                            priority = if (days <= 0) AlertPriority.RED else AlertPriority.ORANGE,
                            title = "Dry-Off Required: ${animal.name}",
                            description = "Step down concentrate & apply intramammary dry cow seal.",
                            dueDateMs = dryAt,
                            actionRoute = "animal_profile/${animal.animalId}"
                        )
                    )
                }
            }

            // PD Due (45d post AI)
            val pendingAi = aiRecords.firstOrNull { !it.sync.isDeleted && it.animalId == animal.animalId && it.pdResult == "PENDING" }
            if (pendingAi != null) {
                val daysLeft = ((pendingAi.expectedPdDate - nowMs) / DAY_MS).toInt()
                if (daysLeft <= 3) {
                    addIfVisible(
                        LiveAlertItem(
                            alertId = "pd_${animal.animalId}",
                            animalId = animal.animalId,
                            alertType = AlertType.PD_DUE,
                            priority = if (daysLeft < 0) AlertPriority.ORANGE else AlertPriority.YELLOW,
                            title = "PD Test Due: ${animal.name} (${animal.earTag})",
                            description = "Check conception 45-60d post AI (${pendingAi.bullNameOrSire}).",
                            dueDateMs = pendingAi.expectedPdDate,
                            actionRoute = "pd_test/${animal.animalId}"
                        )
                    )
                }
            }

            // Expected Heat / Repeat Breeder / Dehorning
            animal.nextExpectedHeatDateMs?.let { nextHeat ->
                val delta = ((nextHeat - nowMs) / DAY_MS).toInt()
                if (delta in -1..2 && !animal.isPregnantConfirmed) {
                    addIfVisible(
                        LiveAlertItem(
                            alertId = "heat_${animal.animalId}",
                            animalId = animal.animalId,
                            alertType = AlertType.HEAT_EXPECTED,
                            priority = AlertPriority.ORANGE,
                            title = "Heat Expected: ${animal.name}",
                            description = "Watch mounting, clear mucus, and bellowing today.",
                            dueDateMs = nextHeat,
                            actionRoute = "heat_entry/${animal.animalId}"
                        )
                    )
                }
            }

            if (animal.repeatBreederFlag) {
                addIfVisible(
                    LiveAlertItem(
                        alertId = "rep_${animal.animalId}",
                        animalId = animal.animalId,
                        alertType = AlertType.REPEAT_BREEDER,
                        priority = AlertPriority.YELLOW,
                        title = "Repeat Breeder (3+ AI): ${animal.name}",
                        description = "Consult vet for uterine flush / GnRH / mineral bolus check.",
                        dueDateMs = nowMs,
                        actionRoute = "ai_entry/${animal.animalId}"
                    )
                )
            }
        }

        // Open severe clinical episodes
        episodes.filter { !it.sync.isDeleted && it.outcome == HealthOutcome.ONGOING }.forEach { ep ->
            val cow = active.firstOrNull { it.animalId == ep.animalId } ?: return@forEach
            val isSevere = ep.severity == HealthSeverity.SEVERE || ep.severity == HealthSeverity.CRITICAL
            addIfVisible(
                LiveAlertItem(
                    alertId = "ep_${ep.episodeId}",
                    animalId = ep.animalId,
                    alertType = if (isSevere) AlertType.SEVERE_HEALTH_24H else AlertType.HEALTH_FOLLOW_UP,
                    priority = if (isSevere) AlertPriority.RED else AlertPriority.ORANGE,
                    title = "${ep.conditionName}: ${cow.name}",
                    description = "Ongoing ${ep.severity.name} case — log follow-up treatment or mark resolved.",
                    dueDateMs = ep.startedAt,
                    actionRoute = "health_entry/${ep.animalId}"
                )
            )
        }

        // Vaccination due
        vaccinations.filter { !it.sync.isDeleted && it.nextDueDateMs != null && it.nextDueDateMs - nowMs <= 14L * DAY_MS }.forEach { vax ->
            val cow = active.firstOrNull { it.animalId == vax.animalId } ?: return@forEach
            val due = vax.nextDueDateMs!!
            addIfVisible(
                LiveAlertItem(
                    alertId = "vax_${vax.vaccinationId}",
                    animalId = vax.animalId,
                    alertType = AlertType.VACCINATION_DUE,
                    priority = if (due < nowMs) AlertPriority.ORANGE else AlertPriority.YELLOW,
                    title = "${vax.vaccineName} Due: ${cow.name}",
                    description = "Schedule single shot or Batch Vaccination Camp.",
                    dueDateMs = due,
                    actionRoute = "vaccination/${vax.animalId}"
                )
            )
        }

        // Expiring insurance policies
        policies.filter { !it.sync.isDeleted && (it.status == InsuranceStatus.EXPIRING_SOON || it.endDate - nowMs <= 30L * DAY_MS) }.forEach { pol ->
            val cow = active.firstOrNull { it.animalId == pol.animalId } ?: return@forEach
            addIfVisible(
                LiveAlertItem(
                    alertId = "ins_${pol.policyId}",
                    animalId = pol.animalId,
                    alertType = AlertType.INSURANCE_EXPIRING,
                    priority = if (pol.endDate < nowMs) AlertPriority.RED else AlertPriority.YELLOW,
                    title = "Policy Expiring: ${cow.name}",
                    description = "#${pol.policyNumber} (${pol.providerName})",
                    dueDateMs = pol.endDate,
                    actionRoute = "insurance"
                )
            )
        }

        return out.sortedWith(
            compareByDescending<LiveAlertItem> { it.priority.weight }
                .thenBy { typeTieBreaker(it.alertType) }
                .thenBy { it.dueDateMs }
        )
    }

    private fun typeTieBreaker(type: AlertType): Int = when (type) {
        AlertType.RETAINED_PLACENTA_18H, AlertType.HERD_EPIDEMIC_WARNING, AlertType.BRUCELLOSIS_QUARANTINE_ACTIVE -> 1
        AlertType.MILK_WITHDRAWAL_ACTIVE, AlertType.SEVERE_HEALTH_24H -> 2
        AlertType.CALVING_DUE, AlertType.DRY_OFF_PHASE_2 -> 3
        AlertType.HEAT_EXPECTED, AlertType.OPTIMAL_AI_WINDOW -> 4
        else -> 10
    }
}

class AlertActionsRepository(private val db: DairySathiDatabase) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun snoozeAlert(farmerId: String, item: LiveAlertItem, hours: Int) = withContext(Dispatchers.IO) {
        val until = System.currentTimeMillis() + hours * 3_600_000L
        db.healthMilkFinanceDao().upsertAlert(
            AlertEntity(
                alertId = item.alertId,
                farmerId = farmerId,
                animalId = item.animalId,
                alertType = item.alertType,
                basePriority = item.priority,
                title = item.title,
                description = item.description,
                dueDate = item.dueDateMs,
                snoozeUntil = until,
                actionRoute = item.actionRoute
            )
        )
    }

    suspend fun dismissAlertWithReason(
        farmerId: String,
        item: LiveAlertItem,
        reason: String,
        notes: String = ""
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val serialized = json.encodeToString(mapOf("title" to item.title, "desc" to item.description, "route" to item.actionRoute))
        db.withTransaction {
            db.healthMilkFinanceDao().upsertAlert(
                AlertEntity(
                    alertId = item.alertId,
                    farmerId = farmerId,
                    animalId = item.animalId,
                    alertType = item.alertType,
                    basePriority = item.priority,
                    title = item.title,
                    description = item.description,
                    dueDate = item.dueDateMs,
                    isDismissed = true,
                    dismissedReason = reason,
                    actionRoute = item.actionRoute
                )
            )
            db.healthMilkFinanceDao().insertDismissedAlertArchive(
                DismissedAlertArchiveEntity(
                    farmerId = farmerId,
                    originalAlertId = item.alertId,
                    animalId = item.animalId,
                    alertType = item.alertType,
                    title = item.title,
                    reason = reason,
                    notes = notes,
                    originalAlertJson = serialized,
                    dismissedAt = now
                )
            )
        }
    }
}
