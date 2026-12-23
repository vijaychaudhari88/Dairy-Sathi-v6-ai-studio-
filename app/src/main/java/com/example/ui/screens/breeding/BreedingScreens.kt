package com.example.ui.screens.breeding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CloseUpAnomalyType
import com.example.data.local.Gender
import com.example.data.local.PregnancyLossType
import com.example.data.local.entities.AnimalEntity
import com.example.domain.breeding.BreedingCalculators
import com.example.domain.breeding.CalfSpec
import com.example.domain.validation.FirewallSeverity
import com.example.domain.validation.ValidationFirewall
import com.example.ui.components.AnimalFormPreset
import com.example.ui.components.AnimalSelectSheet
import com.example.ui.components.BarcodeScannerModal
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import com.example.workers.DairyWorkScheduler
import kotlinx.coroutines.launch

@Composable
fun BreedingHubScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val heats by vm.heatRecords.collectAsState()
    val ais by vm.aiRecords.collectAsState()
    val losses by vm.pregnancyLosses.collectAsState()

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Breeding & Maternity Control Center", style = MaterialTheme.typography.headlineMedium) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNavigate(DairyRoute.HeatEntryRoute()) }, modifier = Modifier.weight(1f).height(58.dp)) { Text("Log Heat") }
                Button(onClick = { onNavigate(DairyRoute.AiEntryRoute()) }, modifier = Modifier.weight(1f).height(58.dp)) { Text("Log AI") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNavigate(DairyRoute.PdTestEntryRoute()) }, modifier = Modifier.weight(1f).height(58.dp)) { Text("PD Check") }
                Button(onClick = { onNavigate(DairyRoute.CalvingEntryRoute()) }, modifier = Modifier.weight(1f).height(58.dp)) { Text("Log Calving") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.CloseUpWatchlistRoute) }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Close-Up (-21d)") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.PregnancyLossRoute()) }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Pregnancy Loss (${losses.size})") }
            }
        }
        item { Text("Recent AI & Heat Summary: ${heats.size} heats • ${ais.size} inseminations", style = MaterialTheme.typography.titleMedium) }
        items(ais.take(15), key = { it.aiId }) { ai ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Bull: ${ai.bullNameOrSire} • PD: ${ai.pdResult}", style = MaterialTheme.typography.titleMedium)
                    Text("AI: ${DairyFormatters.formatDateTime(ai.aiTimestamp)} • Expected Calving: ${DairyFormatters.formatDate(ai.expectedCalvingDate)}")
                }
            }
        }
    }
}

@Composable
fun HeatEntryScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var intensity by remember { mutableStateOf(1.0) }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val now = remember { System.currentTimeMillis() }
    val window = remember(now) { BreedingCalculators.computeOptimalAiWindow(now) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Heat Detection (AM/PM Barn Clamp)", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("heat_select_animal_btn")) {
            Text(selected?.let { "${it.name} (${it.earTag})" } ?: "Select Cow / Buffalo")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1.5 to "Strong", 1.0 to "Normal", 0.7 to "Weak", 0.5 to "Silent").forEach { (w, lbl) ->
                FilterChip(selected = intensity == w, onClick = { intensity = w }, label = { Text(lbl) })
            }
        }
        Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Optimal AI Window (Clamped 7 AM – 7 PM)", style = MaterialTheme.typography.titleMedium)
                Text("${DairyFormatters.formatDateTime(window.first)} → ${DairyFormatters.formatDateTime(window.second)}")
            }
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Signs (Bellowing, Mucus, Mounting)") }, modifier = Modifier.fillMaxWidth())
        if (!errorMsg.isNullOrBlank()) Text(errorMsg!!, color = LocalDairyColors.current.criticalRed)
        Button(
            onClick = {
                val ani = selected ?: run { errorMsg = "Select animal first"; return@Button }
                val block = ValidationFirewall.validateBullInseminationEligibility(ani)
                if (block?.severity == FirewallSeverity.HARD_BLOCK) {
                    errorMsg = block.message; return@Button
                }
                scope.launch {
                    vm.container.breedingRepository.logHeat(vm.activeFarmerId.value, ani, now, intensity, listOf("HEAT"), notes)
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_heat_btn")
        ) { Text("Save Heat Record") }
    }

    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.HEAT_CHECK, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false; showQr = true }, onDismiss = { showPicker = false })
    }
    if (showQr) {
        BarcodeScannerModal(onTagDetected = { tag -> selected = animals.firstOrNull { it.earTag.contains(tag, true) }; showQr = false }, onDismiss = { showQr = false })
    }
}

@Composable
fun AiEntryScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var bullName by remember { mutableStateOf("") }
    var techName by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("350") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val inbreedingWarn = remember(selected, bullName, animals) {
        selected?.let { BreedingCalculators.checkPedigreeInbreedingRisk(it, animals, bullName) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("AI / Insemination (<36h Split Merge)", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("ai_select_animal_btn")) {
            Text(selected?.let { "${it.name} (${it.earTag}) • Fails: ${it.consecutiveAiFailures}" } ?: "Select Animal")
        }
        OutlinedTextField(value = bullName, onValueChange = { bullName = it }, label = { Text("Bull / Sire Name or Straw ID") }, modifier = Modifier.fillMaxWidth().testTag("ai_bull_input"))
        if (!inbreedingWarn.isNullOrBlank()) {
            Surface(color = LocalDairyColors.current.criticalSurface, shape = MaterialTheme.shapes.medium) {
                Text(inbreedingWarn, color = LocalDairyColors.current.criticalOnSurface, modifier = Modifier.padding(12.dp))
            }
        }
        OutlinedTextField(value = techName, onValueChange = { techName = it }, label = { Text("AI Technician Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("AI Cost (₹) — Auto-logs Expense") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
        if (!errorMsg.isNullOrBlank()) Text(errorMsg!!, color = LocalDairyColors.current.criticalRed)
        Button(
            onClick = {
                val ani = selected ?: run { errorMsg = "Select animal"; return@Button }
                val guard = ValidationFirewall.validateBullInseminationEligibility(ani)
                if (guard?.severity == FirewallSeverity.HARD_BLOCK) { errorMsg = guard.message; return@Button }
                scope.launch {
                    vm.container.breedingRepository.logAi(
                        farmerId = vm.activeFarmerId.value,
                        animal = ani,
                        aiTimestampMs = System.currentTimeMillis(),
                        bullName = bullName.ifBlank { "NDDB Sire" },
                        strawId = null,
                        technicianName = techName.ifBlank { null },
                        aiCost = cost.toDoubleOrNull() ?: 0.0,
                        isNaturalService = false,
                        notes = notes
                    )
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_ai_btn")
        ) { Text("Save AI Service") }
    }

    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.BREEDING_ELIGIBLE, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun PdTestEntryScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("POSITIVE") }
    var cost by remember { mutableStateOf("200") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pregnancy Diagnosis (PD) Check", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(selected?.let { "${it.name} (${it.earTag})" } ?: "Select Animal")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("POSITIVE", "NEGATIVE", "DOUBTFUL").forEach { r ->
                FilterChip(selected = result == r, onClick = { result = r }, label = { Text(r) })
            }
        }
        OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Vet / Ultrasound Fee (₹)") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                val ani = selected ?: return@Button
                scope.launch {
                    vm.container.breedingRepository.recordPregnancyTest(vm.activeFarmerId.value, ani, System.currentTimeMillis(), result, "PALPATION", "Vet", cost.toDoubleOrNull() ?: 0.0)
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_pd_btn")
        ) { Text("Confirm PD Result") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.BREEDING_ELIGIBLE, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun CalvingEntryScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var dam by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var calfTag by remember { mutableStateOf("CALF-${(System.currentTimeMillis() % 10000)}") }
    var calfName by remember { mutableStateOf("Nandini Calf") }
    var calfGender by remember { mutableStateOf(Gender.FEMALE) }
    var colostrumConfirmed by remember { mutableStateOf(true) }
    var ease by remember { mutableStateOf("NORMAL") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Atomic Calving & Auto-Calf Registration", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(dam?.let { "Dam: ${it.name} (${it.earTag})" } ?: "Select Calving Cow / Buffalo")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("NORMAL", "ASSISTED", "DYSTOCIA").forEach { e ->
                FilterChip(selected = ease == e, onClick = { ease = e }, label = { Text(e) })
            }
        }
        OutlinedTextField(value = calfTag, onValueChange = { calfTag = it }, label = { Text("Newborn Calf Ear Tag") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = calfName, onValueChange = { calfName = it }, label = { Text("Newborn Calf Name") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Gender.entries.forEach { g ->
                FilterChip(selected = calfGender == g, onClick = { calfGender = g }, label = { Text(if (g == Gender.FEMALE) "Female Heifer" else "Male Bull Calf") })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = colostrumConfirmed, onCheckedChange = { colostrumConfirmed = it })
            Text("First-milk Colostrum fed within 2 hours")
        }
        if (!errorMsg.isNullOrBlank()) Text(errorMsg!!, color = LocalDairyColors.current.criticalRed)
        Button(
            onClick = {
                val selectedDam = dam ?: run { errorMsg = "Select mother animal"; return@Button }
                val block = ValidationFirewall.validateFirstCalvingAge(selectedDam, System.currentTimeMillis())
                if (block?.severity == FirewallSeverity.HARD_BLOCK) { errorMsg = block.message; return@Button }
                scope.launch {
                    vm.container.breedingRepository.logCalvingChain(
                        farmerId = vm.activeFarmerId.value,
                        dam = selectedDam,
                        calvingDateMs = System.currentTimeMillis(),
                        ease = ease,
                        calves = listOf(CalfSpec(calfTag, calfName, calfGender, 32.0)),
                        colostrumConfirmed = colostrumConfirmed,
                        vetCost = 0.0
                    )
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_calving_btn")
        ) { Text("Complete Calving & Register Calf") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.DAM_ELIGIBLE, animals, onSelect = { dam = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun BreedingHistoryScreen(vm: DairySathiViewModel, animalId: String?) {
    val ais by vm.aiRecords.collectAsState()
    val filtered = remember(ais, animalId) { if (animalId == null) ais else ais.filter { it.animalId == animalId } }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Breeding Timeline (${filtered.size})", style = MaterialTheme.typography.titleLarge) }
        items(filtered, key = { it.aiId }) { ai ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${ai.bullNameOrSire} • Result: ${ai.pdResult}")
                    Text("Date: ${DairyFormatters.formatDate(ai.aiTimestamp)}")
                }
            }
        }
    }
}

@Composable
fun CloseUpWatchlistScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    val logs by vm.transitionLogs.collectAsState()
    val now = System.currentTimeMillis()
    val candidates = remember(animals) {
        animals.filter { a ->
            val ecd = a.expectedCalvingDateMs ?: return@filter false
            ((ecd - now) / 86_400_000L) in -3..26
        }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("V11.10 Close-Up Transition (-26d to Calving)", style = MaterialTheme.typography.titleLarge)
            Text("High-yield transition safety: anionic mineral diet, ketosis & bunk watch.")
        }
        if (candidates.isEmpty()) item { Text("No cows currently inside the Day -26..0 Close-Up window.") }
        items(candidates, key = { it.animalId }) { ani ->
            val daysLeft = ((ani.expectedCalvingDateMs!! - now) / 86_400_000L).toInt()
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${ani.name} (${ani.earTag}) • Calving in ${daysLeft}d", style = MaterialTheme.typography.titleMedium)
                    Text("Transition Ration Started: ${if (ani.transitionDietStartedAt != null) "YES" else "Pending"}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { scope.launch { vm.container.breedingRepository.logTransitionEvent(vm.activeFarmerId.value, ani, "RATION_STARTED") } }) {
                            Text("Confirm Close-Up Ration")
                        }
                        OutlinedButton(onClick = { scope.launch { vm.container.breedingRepository.logTransitionEvent(vm.activeFarmerId.value, ani, "ANOMALY_REPORTED", CloseUpAnomalyType.OFF_FEED, emptyBunk = true) } }) {
                            Text("Off-Feed Flag")
                        }
                    }
                }
            }
        }
        if (logs.isNotEmpty()) {
            item { Text("Recent Transition Checks (${logs.size})", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

@Composable
fun PregnancyLossScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var lossType by remember { mutableStateOf(PregnancyLossType.MID_GESTATION_ABORTION) }
    var prolapse by remember { mutableStateOf(false) }
    var rpRetained by remember { mutableStateOf(false) }
    var biohazardOk by remember { mutableStateOf(true) }
    var vetCost by remember { mutableStateOf("1200") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("PLM v3.4.0 Pregnancy Loss & Biosecurity", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(selected?.let { "${it.name} (${it.earTag})" } ?: "Select Animal")
        }
        PregnancyLossType.entries.take(5).forEach { lt ->
            FilterChip(selected = lossType == lt, onClick = {
                lossType = lt
                if (lt == PregnancyLossType.UTERINE_PROLAPSE) prolapse = true
            }, label = { Text(lt.name.replace('_', ' ')) })
        }
        if (prolapse || lossType == PregnancyLossType.UTERINE_PROLAPSE) {
            Card(colors = CardDefaults.cardColors(containerColor = LocalDairyColors.current.criticalRed), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("EMERGENCY: UTERINE PROLAPSE", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text("1. Wrap prolapsed mass in clean wet cloth\n2. Keep cow standing if safe & prevent sitting on manure\n3. Call Veterinarian immediately for epidural & replacement.", color = Color.White)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = rpRetained, onCheckedChange = { rpRetained = it })
            Text("Placenta Retained (Arms 18-Hour Critical Alert Timer)")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = biohazardOk, onCheckedChange = { biohazardOk = it })
            Text("Biohazard disposal & shed lime sanitization confirmed")
        }
        OutlinedTextField(value = vetCost, onValueChange = { vetCost = it }, label = { Text("Treatment Cost (₹)") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                val ani = selected ?: return@Button
                scope.launch {
                    vm.container.breedingRepository.logPregnancyLossCascade(
                        farmerId = vm.activeFarmerId.value,
                        animal = ani,
                        lossDateMs = System.currentTimeMillis(),
                        lossType = lossType,
                        gestationDays = 160,
                        uterineProlapse = prolapse,
                        placentaRetained = rpRetained,
                        biohazardConfirmed = biohazardOk,
                        brucellosisLabResult = "PENDING",
                        vetName = "Vet",
                        treatmentCost = vetCost.toDoubleOrNull() ?: 0.0
                    )
                    if (rpRetained) DairyWorkScheduler.scheduleRetainedPlacenta18hTimer(context, ani.animalId, ani.name)
                    onSaved()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = LocalDairyColors.current.criticalRed),
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_plm_btn")
        ) { Text("Record Pregnancy Loss Cascade") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.BREEDING_ELIGIBLE, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}
