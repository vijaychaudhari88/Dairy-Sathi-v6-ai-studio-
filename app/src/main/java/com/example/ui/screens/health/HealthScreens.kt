package com.example.ui.screens.health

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
import androidx.compose.material3.Card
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.HealthSeverity
import com.example.data.local.entities.MedicineInventoryEntity
import com.example.data.local.seed.BundledAssetsLoader
import com.example.domain.health.HealthScoreCalculator
import com.example.domain.validation.FirewallSeverity
import com.example.domain.validation.ValidationFirewall
import com.example.ui.components.AnimalFormPreset
import com.example.ui.components.AnimalSelectSheet
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun HealthHubScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val episodes by vm.healthEpisodes.collectAsState()
    val vax by vm.vaccinations.collectAsState()
    val meds by vm.medicines.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Health, Vaccination & Biosecurity", style = MaterialTheme.typography.headlineMedium) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNavigate(DairyRoute.HealthEpisodeRoute()) }, modifier = Modifier.weight(1f).height(56.dp)) { Text("Sick Bay") }
                Button(onClick = { onNavigate(DairyRoute.BatchVaccinationCampRoute) }, modifier = Modifier.weight(1f).height(56.dp)) { Text("Vax Camp (50)") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.DewormingEntryRoute()) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Deworming") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.DehorningEntryRoute()) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Dehorning (Cow)") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.MedicineInventoryRoute) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Med Stock (${meds.size})") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.QuarantineZoneRoute) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Quarantine") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.EvpKnowledgeBaseRoute) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("ICAR EVP") }
            }
        }
        item { Text("${episodes.size} Clinical Cases • ${vax.size} Vaccinations", style = MaterialTheme.typography.titleMedium) }
        items(episodes.take(15), key = { it.episodeId }) { ep ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${ep.conditionName} (${ep.severity})", style = MaterialTheme.typography.titleMedium)
                    Text("Outcome: ${ep.outcome} • Cost: ${DairyFormatters.formatInr(ep.totalEpisodeCost)}")
                }
            }
        }
    }
}

@Composable
fun BatchVaccinationCampScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val protocols = remember { BundledAssetsLoader.loadVaccineProtocols(context) }
    val animals by vm.activeAnimals.collectAsState()
    var selectedCode by remember { mutableStateOf(protocols.firstOrNull()?.code ?: "FMD") }
    var checkedIds by remember(animals, preselectAnimalId) {
        mutableStateOf(
            if (preselectAnimalId != null) setOf(preselectAnimalId)
            else animals.take(10).map { it.animalId }.toSet()
        )
    }
    var cost by remember { mutableStateOf("500") }
    var statusText by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("10-Vaccine Scheduler & Batch Camp (Up to 50)", style = MaterialTheme.typography.titleLarge)
        protocols.forEach { p ->
            FilterChip(
                selected = selectedCode == p.code,
                onClick = { selectedCode = p.code },
                label = { Text("${p.code}: ${p.nameEn}") }
            )
        }
        OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Total Camp / Dose Cost (₹)") }, modifier = Modifier.fillMaxWidth())
        Text("Selected Herd (${checkedIds.size} animals)", style = MaterialTheme.typography.titleMedium)
        animals.take(50).forEach { a ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(
                    checked = a.animalId in checkedIds,
                    onCheckedChange = { c -> checkedIds = if (c) checkedIds + a.animalId else checkedIds - a.animalId }
                )
                Text("${a.name} (${a.earTag}) • ${a.status}")
            }
        }
        if (!statusText.isNullOrBlank()) Text(statusText!!, color = LocalDairyColors.current.urgentOrange)
        Button(
            onClick = {
                val proto = protocols.firstOrNull { it.code == selectedCode } ?: return@Button
                val batch = animals.filter { it.animalId in checkedIds }
                scope.launch {
                    val (doneCount, skipped) = vm.container.healthRepository.administerVaccinationCamp(
                        farmerId = vm.activeFarmerId.value,
                        selectedAnimals = batch,
                        protocol = proto,
                        administeredAtMs = System.currentTimeMillis(),
                        batchNumber = "CAMP",
                        administeredBy = "Vet / Self",
                        totalCampCost = cost.toDoubleOrNull() ?: 0.0
                    )
                    if (skipped.isNotEmpty() && doneCount == 0) {
                        statusText = skipped.joinToString("\n")
                    } else {
                        onSaved()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_vax_camp_btn")
        ) { Text("Record Vaccination (${checkedIds.size} head)") }
    }
}

@Composable
fun DewormingEntryScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var salt by remember { mutableStateOf("Fenbendazole") }
    var withdrawalDays by remember { mutableStateOf("0") }
    var cost by remember { mutableStateOf("180") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Deworming & Calf 7-Dose Schedule", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(selected?.let { "${it.name} (${it.earTag})" } ?: "Select Animal")
        }
        listOf("Fenbendazole" to 0, "Albendazole" to 4, "Ivermectin" to 28, "Levamisole" to 3).forEach { (s, wd) ->
            FilterChip(selected = salt == s, onClick = { salt = s; withdrawalDays = wd.toString() }, label = { Text("$s (Withdraw ${wd}d)") })
        }
        if (salt == "Albendazole" && selected?.isPregnantConfirmed == true) {
            Surface(color = LocalDairyColors.current.criticalSurface, shape = MaterialTheme.shapes.small) {
                Text("PREGNANCY WARNING: Albendazole carries teratogenic risk in early pregnancy (<45d) — prefer Fenbendazole.", color = LocalDairyColors.current.criticalOnSurface, modifier = Modifier.padding(10.dp))
            }
        }
        OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Cost (₹)") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                val ani = selected ?: return@Button
                scope.launch {
                    vm.container.healthRepository.logDeworming(vm.activeFarmerId.value, ani, salt, System.currentTimeMillis(), withdrawalDays.toIntOrNull() ?: 0, 1, cost.toDoubleOrNull() ?: 0.0)
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight)
        ) { Text("Save Deworming") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.ALL, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun DehorningEntryScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var painControl by remember { mutableStateOf("LOCAL_ANESTHESIA") }
    var typedConfirm by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val verdict = remember(selected, painControl) {
        selected?.let { ValidationFirewall.validateDehorning(it, System.currentTimeMillis(), painControl) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Cow-Only 28–150d Disbudding / Dehorning", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(selected?.let { "${it.name} (${it.species})" } ?: "Select Cow Calf (Buffaloes Exempt)")
        }
        if (verdict != null) {
            Surface(color = LocalDairyColors.current.urgentSurface, shape = MaterialTheme.shapes.small) {
                Text(verdict.message, color = LocalDairyColors.current.urgentOnSurface, modifier = Modifier.padding(12.dp))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("LOCAL_ANESTHESIA", "MELOXICAM", "NONE").forEach { pc ->
                FilterChip(selected = painControl == pc, onClick = { painControl = pc }, label = { Text(pc) })
            }
        }
        if (verdict?.requiresTypedConfirm == true) {
            OutlinedTextField(value = typedConfirm, onValueChange = { typedConfirm = it }, label = { Text("Type 'I CONFIRM' to acknowledge no pain control") }, modifier = Modifier.fillMaxWidth())
        }
        if (!errorMsg.isNullOrBlank()) Text(errorMsg!!, color = LocalDairyColors.current.criticalRed)
        Button(
            onClick = {
                val ani = selected ?: return@Button
                if (verdict?.requiresTypedConfirm == true && typedConfirm.trim() != "I CONFIRM") {
                    errorMsg = "Please type 'I CONFIRM' or select Meloxicam/Anesthesia."
                    return@Button
                }
                scope.launch {
                    val res = vm.container.healthRepository.logDehorning(vm.activeFarmerId.value, ani, System.currentTimeMillis(), "HOT_IRON", painControl, typedConfirm, 0.0)
                    if (res.isSuccess) onSaved() else errorMsg = res.exceptionOrNull()?.message
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight)
        ) { Text("Record Disbudding") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.COW_DEHORNING, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun HealthEpisodeScreen(vm: DairySathiViewModel, preselectAnimalId: String?, onNavigate: (DairyRoute) -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    val meds by vm.medicines.collectAsState()
    var selected by remember(preselectAnimalId, animals) { mutableStateOf(animals.firstOrNull { it.animalId == preselectAnimalId }) }
    var showPicker by remember { mutableStateOf(false) }
    var condition by remember { mutableStateOf("Mastitis") }
    var severity by remember { mutableStateOf(HealthSeverity.MODERATE) }
    var medName by remember { mutableStateOf("Ceftriaxone") }
    var withdrawalDays by remember { mutableStateOf("5") }
    var cost by remember { mutableStateOf("650") }
    var notifiable by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Sick Bay & Clinical Treatment (MAX() Lock)", style = MaterialTheme.typography.headlineMedium)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(selected?.let { "${it.name} (${it.earTag})" } ?: "Select Animal")
        }
        OutlinedTextField(value = condition, onValueChange = { condition = it }, label = { Text("Condition (Mastitis / Fever / Ketosis / FMD)") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HealthSeverity.entries.forEach { s ->
                FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s.name) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = notifiable, onCheckedChange = { notifiable = it })
            Text("Notifiable Disease (Auto-Quarantines Animal)")
        }
        OutlinedTextField(value = medName, onValueChange = { medName = it }, label = { Text("Medicine / Antibiotic") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = withdrawalDays, onValueChange = { withdrawalDays = it }, label = { Text("Milk Withdraw (d)") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Cost (₹)") }, modifier = Modifier.weight(1f))
        }
        Button(
            onClick = {
                val ani = selected ?: return@Button
                scope.launch {
                    vm.container.healthRepository.logEpisodeWithTreatment(
                        farmerId = vm.activeFarmerId.value,
                        animal = ani,
                        conditionName = condition,
                        severity = severity,
                        isNotifiable = notifiable,
                        medicineName = medName,
                        dosageMl = 10.0,
                        milkWithdrawalDays = withdrawalDays.toIntOrNull() ?: 0,
                        vetName = "Vet",
                        cost = cost.toDoubleOrNull() ?: 0.0,
                        linkedInventory = meds.firstOrNull { it.commercialName.contains(medName, true) }
                    )
                    onSaved()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_health_treatment_btn")
        ) { Text("Save Treatment & Lock Milk") }
    }
    if (showPicker) {
        AnimalSelectSheet(AnimalFormPreset.ALL, animals, onSelect = { selected = it; showPicker = false }, onQuickAddClick = { showPicker = false; onNavigate(DairyRoute.AddEditAnimalRoute()) }, onOpenQrScanner = { showPicker = false }, onDismiss = { showPicker = false })
    }
}

@Composable
fun MedicineInventoryScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val meds by vm.medicines.collectAsState()
    var name by remember { mutableStateOf("") }
    var salt by remember { mutableStateOf("") }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Medicine & Open-Vial Stock", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Commercial Medicine Name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = salt, onValueChange = { salt = it }, label = { Text("Generic Salt") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Button(onClick = {
                if (name.isNotBlank()) {
                    scope.launch {
                        vm.container.db.healthMilkFinanceDao().upsertMedicine(
                            MedicineInventoryEntity(farmerId = vm.activeFarmerId.value, commercialName = name, genericSalt = salt, expiryDateMs = System.currentTimeMillis() + 365L * 86_400_000L)
                        )
                        name = ""; salt = ""
                    }
                }
            }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Add 100 ml Bottle") }
        }
        items(meds, key = { it.inventoryId }) { m ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${m.commercialName} (${m.genericSalt})", style = MaterialTheme.typography.titleMedium)
                    Text("Total: ${m.remainingStockMl} ml • Open Vial: ${m.openVialRemainingMl} ml • Exp: ${DairyFormatters.formatDate(m.expiryDateMs)}")
                }
            }
        }
    }
}

@Composable
fun QuarantineZoneScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    val quarantined = remember(animals) { animals.filter { it.quarantineFlag } }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Biosecurity Quarantine Zone (${quarantined.size})", style = MaterialTheme.typography.titleLarge) }
        if (quarantined.isEmpty()) item { Text("Zero animals in quarantine.") }
        items(quarantined, key = { it.animalId }) { ani ->
            Card(border = cardBorderStroke(LocalDairyColors.current.criticalRed), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${ani.name} (${ani.earTag})", style = MaterialTheme.typography.titleMedium)
                    Text(ani.quarantineReason ?: "Isolated observation")
                    Button(onClick = {
                        scope.launch {
                            vm.container.db.herdBreedingDao().upsertAnimal(ani.copy(quarantineFlag = false, quarantineReason = null))
                        }
                    }) { Text("Confirm 3-Gate Vet Clearance & Release") }
                }
            }
        }
    }
}

@Composable
fun EvpKnowledgeBaseScreen(vm: DairySathiViewModel) {
    val evps by vm.evpProtocols.collectAsState()
    var filter by remember { mutableStateOf("") }
    val blocked = remember(filter) { HealthScoreCalculator.isEvpBlockedByRedCord(filter) }
    val filtered = remember(evps, filter) {
        if (filter.isBlank()) evps
        else evps.filter { it.titleEn.contains(filter, true) || it.keywords.contains(filter, true) || it.titleGu.contains(filter, true) }
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("ICAR / NDDB Ethno-Veterinary Handbook", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(value = filter, onValueChange = { filter = it }, label = { Text("Filter condition (Mastitis, Fever, Bloat, FMD...)") }, modifier = Modifier.fillMaxWidth())
            if (blocked) {
                Spacer(Modifier.height(6.dp))
                Surface(color = LocalDairyColors.current.criticalSurface, shape = MaterialTheme.shapes.small) {
                    Text("RED-CORD EXCLUSION: Herbal EVP is blocked for prolapse, snakebite, severe hemorrhage, or fractures — Call a Veterinarian immediately.", color = LocalDairyColors.current.criticalOnSurface, modifier = Modifier.padding(12.dp))
                }
            }
        }
        items(filtered, key = { it.evpId }) { evp ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${evp.titleEn} • ${evp.titleGu}", style = MaterialTheme.typography.titleMedium)
                    Text("Ingredients: ${evp.ingredients}")
                    Text("Prep & Adult Dose: ${evp.preparation} | ${evp.adultDose}")
                    Text("Withdrawal: ${evp.milkWithdrawalDays}d • Caution: ${evp.contraindications}", color = LocalDairyColors.current.mutedInk)
                }
            }
        }
    }
}
