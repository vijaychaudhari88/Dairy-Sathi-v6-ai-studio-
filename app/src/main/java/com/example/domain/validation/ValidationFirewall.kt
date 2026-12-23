package com.example.domain.validation

import com.example.data.local.AnimalStatus
import com.example.data.local.Gender
import com.example.data.local.Species
import com.example.data.local.entities.AnimalEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class FirewallSeverity { INFO, WARNING, HARD_BLOCK }

data class FirewallVerdict(
    val code: String,
    val severity: FirewallSeverity,
    val message: String,
    val requiresTypedConfirm: Boolean = false
)

object ValidationFirewall {
    private const val DAY_MS = 86_400_000L

    fun validateAnimalAgeMonths(species: Species, ageMonths: Int): List<FirewallVerdict> {
        val out = mutableListOf<FirewallVerdict>()
        if (ageMonths < 0) {
            out += FirewallVerdict("VAL-A01", FirewallSeverity.HARD_BLOCK, "Birth date cannot be in the future.")
        }
        val maxYears = if (species == Species.BUFFALO) 25 else 22
        if (ageMonths > maxYears * 12) {
            out += FirewallVerdict("VAL-A02", FirewallSeverity.WARNING, "Age exceeds typical $maxYears-year lifespan. Please verify.")
        }
        return out
    }

    fun validateBullInseminationEligibility(animal: AnimalEntity): FirewallVerdict? {
        if (animal.gender == Gender.MALE) {
            return FirewallVerdict("VAL-B01", FirewallSeverity.HARD_BLOCK, "Biological Guard: Male animals cannot be logged for Heat, AI, PD, or Calving.")
        }
        if (animal.status == AnimalStatus.CALF) {
            return FirewallVerdict("VAL-B02", FirewallSeverity.WARNING, "Animal is classified as CALF; confirm heifer maturity before breeding.")
        }
        return null
    }

    fun validateFirstCalvingAge(animal: AnimalEntity, calvingDateMs: Long): FirewallVerdict? {
        val dob = animal.dobEpochMs ?: return null
        val ageDays = ((calvingDateMs - dob) / DAY_MS).toInt()
        val minDays = if (animal.species == Species.BUFFALO) 730 else 540
        if (ageDays < minDays) {
            return FirewallVerdict(
                "VAL-B03",
                FirewallSeverity.HARD_BLOCK,
                "Biological Guard: First calving before ${minDays / 30} months (${ageDays}d) is biologically blocked."
            )
        }
        return null
    }

    fun validateNotPostDisposal(animal: AnimalEntity, eventTimestampMs: Long): FirewallVerdict? {
        val disposed = animal.status in setOf(AnimalStatus.SOLD, AnimalStatus.DECEASED, AnimalStatus.TRANSFERRED)
        val changed = animal.statusChangedDateMs ?: return null
        if (disposed && eventTimestampMs > changed) {
            return FirewallVerdict(
                "VAL-T01",
                FirewallSeverity.HARD_BLOCK,
                "Animal marked ${animal.status.name} on ${com.example.ui.theme.DairyFormatters.formatDate(changed)}. Cannot log new events after disposal."
            )
        }
        return null
    }

    fun validateDehorning(animal: AnimalEntity, atDateMs: Long, painControlType: String): FirewallVerdict {
        if (animal.species == Species.BUFFALO) {
            return FirewallVerdict(
                "VAL-H01",
                FirewallSeverity.HARD_BLOCK,
                "Dehorning/Disbudding is Cow-Only. Buffaloes are biologically exempt."
            )
        }
        val dob = animal.dobEpochMs
            ?: return FirewallVerdict("VAL-H02", FirewallSeverity.WARNING, "DOB missing; confirm calf age is between 28 and 150 days.")
        val ageDays = ((atDateMs - dob) / DAY_MS).toInt()
        return when {
            ageDays < 28 -> FirewallVerdict(
                "VAL-H03",
                FirewallSeverity.HARD_BLOCK,
                "Calf is too young ($ageDays days). Minimum safe disbudding age is 28 days."
            )
            ageDays in 28..84 -> FirewallVerdict(
                "VAL-H04",
                FirewallSeverity.INFO,
                "Optimal Window ($ageDays days): Best welfare window (4-12 weeks). Use meloxicam or local anesthesia."
            )
            ageDays in 85..150 -> FirewallVerdict(
                "VAL-H05",
                FirewallSeverity.WARNING,
                "Caution Window ($ageDays days): Local anesthesia + pain relief strongly recommended."
            )
            else -> FirewallVerdict(
                "VAL-H06",
                FirewallSeverity.WARNING,
                "Mature Horns ($ageDays days > 150d): Vet-only anesthesia required. Confirm if already performed safely.",
                requiresTypedConfirm = painControlType == "NONE"
            )
        }
    }

    fun validateBrucellosisVaccineEligibility(animal: AnimalEntity): FirewallVerdict? {
        if (animal.isPregnantConfirmed) {
            return FirewallVerdict(
                "VAL-V01",
                FirewallSeverity.HARD_BLOCK,
                "Brucellosis S19/RB51 is strictly contraindicated in pregnant cattle (causes abortion)."
            )
        }
        if (animal.gender == Gender.MALE) {
            return FirewallVerdict(
                "VAL-V02",
                FirewallSeverity.HARD_BLOCK,
                "Brucellosis Strain 19 vaccination is indicated ONLY for 4-8 month female calves."
            )
        }
        val dob = animal.dobEpochMs ?: return null
        val ageDays = ((System.currentTimeMillis() - dob) / DAY_MS).toInt()
        if (ageDays < 120 || ageDays > 240) {
            return FirewallVerdict(
                "VAL-V03",
                FirewallSeverity.WARNING,
                "Standard Brucellosis window is 120-240 days (4-8 months). Current age: ${ageDays}d."
            )
        }
        return null
    }

    fun validateFinancialAmount(amount: Double, isDairySale: Boolean = false): FirewallVerdict? {
        if (amount <= 0.0) {
            return FirewallVerdict("VAL-F01", FirewallSeverity.HARD_BLOCK, "Amount must be greater than ₹0.")
        }
        if (amount > 10_000_000.0) {
            return FirewallVerdict("VAL-F02", FirewallSeverity.HARD_BLOCK, "Amount exceeds ₹1 Crore single-entry cap.")
        }
        if (isDairySale && amount < 10.0) {
            return FirewallVerdict("VAL-F03", FirewallSeverity.WARNING, "Unusually small amount (₹$amount) — please double check.")
        }
        return null
    }

    fun validateIfsc(ifsc: String): Boolean =
        Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(ifsc.trim().uppercase())
}

data class PendingBatchUndo(
    val batchId: String,
    val label: String,
    val remainingSeconds: Int
)

class BatchRollbackManager(private val scope: CoroutineScope) {
    private val _pendingUndo = MutableStateFlow<PendingBatchUndo?>(null)
    val pendingUndo: StateFlow<PendingBatchUndo?> = _pendingUndo.asStateFlow()

    private var countdownJob: Job? = null
    private var onUndoAction: (suspend () -> Unit)? = null

    fun scheduleUndoWindow(batchId: String, label: String, onUndo: suspend () -> Unit) {
        countdownJob?.cancel()
        onUndoAction = onUndo
        countdownJob = scope.launch {
            for (sec in 10 downTo 1) {
                _pendingUndo.value = PendingBatchUndo(batchId, label, sec)
                delay(1_000L)
            }
            _pendingUndo.value = null
            onUndoAction = null
        }
    }

    fun triggerUndo() {
        val action = onUndoAction ?: return
        countdownJob?.cancel()
        _pendingUndo.value = null
        onUndoAction = null
        scope.launch { action() }
    }

    fun dismiss() {
        countdownJob?.cancel()
        _pendingUndo.value = null
        onUndoAction = null
    }
}
