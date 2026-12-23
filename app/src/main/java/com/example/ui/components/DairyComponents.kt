package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.AlertPriority
import com.example.data.local.AnimalStatus
import com.example.data.local.Gender
import com.example.data.local.Species
import com.example.data.local.entities.AnimalEntity
import com.example.domain.finance.FinanceCalculators
import com.example.domain.search.PhoneticTransliterator
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.DairyHaptics
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.MonoDigitsStyle
import com.example.ui.theme.cardBorderStroke
import kotlin.math.roundToInt

enum class AnimalFormPreset(val title: String) {
    ALL("All Active Animals"),
    BREEDING_ELIGIBLE("Female Breeding Eligible"),
    PREGNANT_ONLY("Pregnant Animals Only"),
    HEAT_CHECK("Milking & Heifer (Open/Heat)"),
    CALVES_ONLY("Calves Only"),
    COW_DEHORNING("Cow Calves (Disbudding)"),
    MILKING_ONLY("Currently Milking"),
    DRY_PHASE("Dry & Close-Up"),
    VACCINATION_CAMP("Herd Vaccination Eligible"),
    INSURANCE_ACTIVE("Insurable Active Stock"),
    QUARANTINE_LIST("Quarantine / Sick Bay"),
    DAM_ELIGIBLE("Adult Female Dams")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimalSelectSheet(
    preset: AnimalFormPreset,
    animals: List<AnimalEntity>,
    onSelect: (AnimalEntity) -> Unit,
    onQuickAddClick: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(animals, preset, query) {
        val q = query.trim()
        val byPreset = animals.filter { a ->
            when (preset) {
                AnimalFormPreset.ALL -> true
                AnimalFormPreset.BREEDING_ELIGIBLE -> a.gender == Gender.FEMALE && a.status != AnimalStatus.CALF
                AnimalFormPreset.PREGNANT_ONLY -> a.isPregnantConfirmed || a.status in setOf(AnimalStatus.PREGNANT, AnimalStatus.DRY)
                AnimalFormPreset.HEAT_CHECK -> a.gender == Gender.FEMALE && !a.isPregnantConfirmed && a.status != AnimalStatus.CALF
                AnimalFormPreset.CALVES_ONLY -> a.status == AnimalStatus.CALF
                AnimalFormPreset.COW_DEHORNING -> a.species == Species.COW && a.status == AnimalStatus.CALF
                AnimalFormPreset.MILKING_ONLY -> a.status == AnimalStatus.MILKING
                AnimalFormPreset.DRY_PHASE -> a.status == AnimalStatus.DRY || a.expectedCalvingDateMs != null
                AnimalFormPreset.VACCINATION_CAMP -> true
                AnimalFormPreset.INSURANCE_ACTIVE -> true
                AnimalFormPreset.QUARANTINE_LIST -> a.quarantineFlag || a.activeMilkSafeDate != null
                AnimalFormPreset.DAM_ELIGIBLE -> a.gender == Gender.FEMALE && a.lactationNumber >= 1
            }
        }
        if (q.isEmpty()) byPreset
        else {
            val roman = PhoneticTransliterator.toRomanPhonetic(q)
            byPreset.filter { a ->
                a.name.contains(q, true) || a.earTag.contains(q, true) ||
                    a.phoneticTokens.contains(roman, true)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = DairyDimens.ScreenPadding, vertical = 8.dp)
        ) {
            Text(preset.title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("animal_picker_search_input"),
                    placeholder = { Text("Search name, tag, breed...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search animal") },
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onOpenQrScanner,
                    modifier = Modifier.testTag("animal_picker_qr_btn")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Ear Tag QR/Barcode")
                }
            }
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Surface(
                    color = LocalDairyColors.current.urgentSurface,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (query.isBlank()) "No animals match '${preset.title}' right now."
                        else "No match for '$query' in this biological filter. Check gender, species, or status.",
                        modifier = Modifier.padding(14.dp),
                        color = LocalDairyColors.current.urgentOnSurface
                    )
                }
                Spacer(Modifier.height(8.dp))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.animalId }) { animal ->
                        Card(
                            onClick = { onSelect(animal) },
                            border = cardBorderStroke(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("animal_picker_row_${animal.earTag}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        animal.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${animal.earTag} • ${animal.species.name} • ${animal.status.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LocalDairyColors.current.mutedInk
                                    )
                                }
                                Text(
                                    "Score ${animal.healthScore}",
                                    style = MonoDigitsStyle.copy(fontWeight = FontWeight.Bold),
                                    color = if (animal.healthScore < 70) LocalDairyColors.current.criticalRed else LocalDairyColors.current.healthyGreen
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onQuickAddClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DairyDimens.PrimaryTouchHeight)
                    .testTag("animal_picker_quick_add_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("+ Quick Add New Animal")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * 80dp High-Consequence Destructive Confirmation Bar requiring 85% horizontal drag + haptic detent.
 */
@Composable
fun SlideToConfirmBar(
    label: String,
    accentColor: Color = LocalDairyColors.current.criticalRed,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var dragPx by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .testTag("slide_to_confirm_bar")
    ) {
        val maxDragPx = with(density) { (maxWidth - 76.dp).toPx().coerceAtLeast(1f) }
        Text(
            text = if (triggered) "Confirmed" else "Swipe → $label",
            color = accentColor,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.align(Alignment.Center)
        )
        Surface(
            color = accentColor,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .offset { IntOffset(dragPx.roundToInt(), 0) }
                .padding(6.dp)
                .size(68.dp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragPx / maxDragPx >= 0.85f && !triggered) {
                                triggered = true
                                DairyHaptics.hardBlock(context)
                                onConfirmed()
                            } else {
                                dragPx = 0f
                            }
                        },
                        onHorizontalDrag = { _, delta ->
                            dragPx = (dragPx + delta).coerceIn(0f, maxDragPx)
                        }
                    )
                }
                .clickable {
                    if (!triggered) {
                        dragPx = maxDragPx * 0.4f
                    }
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ChevronRight, contentDescription = label, tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }
    }
}

/**
 * High-speed 64dp Dairy Financial Arithmetic Calculator Keypad + Item-First #Hashtag Workspace.
 */
@Composable
fun FinanceCalcKeypad(
    expression: String,
    onExpressionChange: (String) -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    val previewValue = remember(expression) { FinanceCalculators.evaluateExpression(expression) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("finance_calc_keypad"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Card(
            border = cardBorderStroke(accentColor),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = expression.ifBlank { "0" },
                    style = MonoDigitsStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (previewValue != null) {
                    Text(
                        text = "= ${DairyFormatters.formatInr(previewValue)}",
                        style = MonoDigitsStyle.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                }
            }
        }

        val rows = listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "-"),
            listOf(".", "0", "⌫", "+")
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in setOf("÷", "×", "-", "+", "⌫")
                    FilledTonalButton(
                        onClick = {
                            DairyHaptics.tick(context)
                            when (key) {
                                "⌫" -> onExpressionChange(expression.dropLast(1))
                                else -> onExpressionChange(expression + key)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .testTag("calc_key_$key"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = key,
                            style = MonoDigitsStyle.copy(
                                fontSize = MaterialTheme.typography.titleLarge.fontSize,
                                fontWeight = if (isOp) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isOp) accentColor else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onExpressionChange("") },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("calc_key_clear")
            ) { Text("Clear") }
            Button(
                onClick = {
                    val res = FinanceCalculators.evaluateExpression(expression)
                    if (res != null) onExpressionChange(DairyFormatters.formatIndianInteger(res.toLong().toString()).replace(",", ""))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("calc_key_equals")
            ) { Text("= Total") }
        }
    }
}

@Composable
fun PriorityPill(priority: AlertPriority, text: String? = null) {
    val dairy = LocalDairyColors.current
    val (bg, fg, label) = when (priority) {
        AlertPriority.RED -> Triple(dairy.criticalSurface, dairy.criticalOnSurface, text ?: "CRITICAL")
        AlertPriority.ORANGE -> Triple(dairy.urgentSurface, dairy.urgentOnSurface, text ?: "URGENT")
        AlertPriority.YELLOW -> Triple(dairy.upcomingAmberSurface, dairy.upcomingAmberText, text ?: "UPCOMING")
        AlertPriority.GREEN -> Triple(dairy.healthySurface, dairy.healthyOnSurface, text ?: "GOOD")
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ResilientWidgetContainer(
    title: String,
    isError: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    if (isError) {
        Card(border = cardBorderStroke(LocalDairyColors.current.criticalRed), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = LocalDairyColors.current.criticalRed)
                    Spacer(Modifier.width(8.dp))
                    Text("$title unavailable", style = MaterialTheme.typography.titleMedium)
                }
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(errorMessage, style = MaterialTheme.typography.bodyMedium)
                }
                if (onRetry != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onRetry) { Text("Retry") }
                }
            }
        }
    } else {
        content()
    }
}
