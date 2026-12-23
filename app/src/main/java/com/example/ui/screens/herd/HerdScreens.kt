package com.example.ui.screens.herd

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.paging.compose.collectAsLazyPagingItems
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ActivityType
import com.example.data.local.AnimalStatus
import com.example.data.local.Species
import com.example.data.local.entities.ActivityEntity
import com.example.data.local.entities.CustomGroupEntity
import com.example.data.local.seed.BundledAssetsLoader
import com.example.domain.breeding.BreedingCalculators
import com.example.domain.health.HealthScoreCalculator
import com.example.domain.search.PhoneticTransliterator
import com.example.ui.components.BarcodeScannerModal
import com.example.ui.components.SlideToConfirmBar
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.MonoDigitsStyle
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun HerdDirectoryScreen(
    vm: DairySathiViewModel,
    initialGroupId: String?,
    onNavigate: (DairyRoute) -> Unit
) {
    val activeAnimals by vm.activeAnimals.collectAsState()
    val groups by vm.customGroups.collectAsState()
    val paged = vm.pagedAnimals.collectAsLazyPagingItems()
    var filterQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<AnimalStatus?>(null) }
    var selectedGroupId by remember { mutableStateOf(initialGroupId) }

    val filtered = remember(activeAnimals, filterQuery, selectedStatus, selectedGroupId) {
        val q = filterQuery.trim()
        activeAnimals.filter { a ->
            val okStatus = selectedStatus == null || a.status == selectedStatus
            val okGroup = selectedGroupId == null || a.customGroupId == selectedGroupId
            val okQ = q.isEmpty() || a.name.contains(q, true) || a.earTag.contains(q, true) ||
                a.phoneticTokens.contains(PhoneticTransliterator.toRomanPhonetic(q), true)
            okStatus && okGroup && okQ
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                label = { Text("Search herd by name, tag, breed...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth().testTag("herd_search_input"),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = selectedStatus == null && selectedGroupId == null, onClick = { selectedStatus = null; selectedGroupId = null }, label = { Text("All (${activeAnimals.size})") })
                listOf(AnimalStatus.MILKING, AnimalStatus.PREGNANT, AnimalStatus.DRY, AnimalStatus.HEIFER, AnimalStatus.CALF).forEach { st ->
                    FilterChip(
                        selected = selectedStatus == st,
                        onClick = { selectedStatus = if (selectedStatus == st) null else st },
                        label = { Text("${st.name} (${activeAnimals.count { it.status == st }})") }
                    )
                }
                groups.forEach { g ->
                    FilterChip(
                        selected = selectedGroupId == g.groupId,
                        onClick = { selectedGroupId = if (selectedGroupId == g.groupId) null else g.groupId },
                        label = { Text(g.name) }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AssistChip(onClick = { onNavigate(DairyRoute.CustomGroupsRoute) }, label = { Text("Manage Groups (${groups.size})") })
                AssistChip(onClick = { onNavigate(DairyRoute.ArchivedHerdRoute) }, label = { Text("Sold / Deceased") })
            }
        }

        if (activeAnimals.isEmpty() && paged.itemCount == 0) {
            item {
                Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(
                            painter = painterResource(R.drawable.img_empty_herd),
                            contentDescription = "Empty Dairy Barn",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(150.dp).clip(MaterialTheme.shapes.medium)
                        )
                        Text("Your Herd Directory Is Ready", style = MaterialTheme.typography.titleLarge)
                        Text("Register your first cow, buffalo, or calf offline in 15 seconds.")
                        Button(
                            onClick = { onNavigate(DairyRoute.AddEditAnimalRoute()) },
                            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("empty_herd_add_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Add First Animal")
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.animalId }) { ani ->
                Card(
                    onClick = { onNavigate(DairyRoute.AnimalProfileRoute(ani.animalId)) },
                    border = cardBorderStroke(),
                    modifier = Modifier.fillMaxWidth().testTag("herd_card_${ani.earTag}")
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!ani.primaryPhotoPath.isNullOrBlank()) {
                            AsyncImage(
                                model = ani.primaryPhotoPath,
                                contentDescription = ani.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.small)
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ani.name, style = MaterialTheme.typography.titleMedium)
                            Text("${ani.earTag} • ${ani.species} ${ani.breed}", style = MaterialTheme.typography.bodyMedium)
                            Text("Status: ${ani.status.name} • Lactation #${ani.lactationNumber}", style = MaterialTheme.typography.labelLarge, color = LocalDairyColors.current.mutedInk)
                        }
                        Text(
                            "${ani.healthScore}",
                            style = MonoDigitsStyle.copy(fontWeight = FontWeight.Bold),
                            color = if (ani.healthScore < 70) LocalDairyColors.current.criticalRed else LocalDairyColors.current.healthyGreen
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddEditAnimalScreen(
    vm: DairySathiViewModel,
    animalId: String?,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val animals by vm.activeAnimals.collectAsState()
    val existing = remember(animalId, animals) { animals.firstOrNull { it.animalId == animalId } }
    val nameBank = remember { BundledAssetsLoader.loadNameBank(context) }

    var earTag by remember(existing) { mutableStateOf(existing?.earTag ?: "") }
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var species by remember(existing) { mutableStateOf(existing?.species ?: Species.COW) }
    var breed by remember(existing) { mutableStateOf(existing?.breed ?: "Gir") }
    var status by remember(existing) { mutableStateOf(existing?.status ?: AnimalStatus.MILKING) }
    var lactation by remember(existing) { mutableStateOf((existing?.lactationNumber ?: 1).toString()) }
    var weightKg by remember(existing) { mutableStateOf(existing?.weightKg?.toString() ?: "450") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pickedPhotoUri = uri
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (existing == null) "Register New Animal" else "Edit ${existing.name}", style = MaterialTheme.typography.headlineMedium)

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = earTag,
                onValueChange = { earTag = it },
                label = { Text("12-Digit NDDB Ear Tag / ID") },
                modifier = Modifier.weight(1f).testTag("add_animal_tag_input"),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { showScanner = true }, modifier = Modifier.testTag("add_animal_scan_tag_btn")) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Tag Barcode")
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Animal Name") },
            modifier = Modifier.fillMaxWidth().testTag("add_animal_name_input"),
            singleLine = true
        )

        val suggestions = if (species == Species.BUFFALO) nameBank.buffaloFemale else nameBank.cowFemale
        if (suggestions.isNotEmpty() && name.isBlank()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.take(8).forEach { s ->
                    AssistChip(onClick = { name = s }, label = { Text(s) })
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Species.entries.forEach { sp ->
                FilterChip(
                    selected = species == sp,
                    onClick = { species = sp; breed = if (sp == Species.BUFFALO) "Murrah" else "Gir" },
                    label = { Text(sp.name) },
                    modifier = Modifier.weight(1f).height(48.dp)
                )
            }
        }

        OutlinedTextField(value = breed, onValueChange = { breed = it }, label = { Text("Breed (Gir / HF / Murrah / Mehsana)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(AnimalStatus.MILKING, AnimalStatus.PREGNANT, AnimalStatus.DRY, AnimalStatus.HEIFER, AnimalStatus.CALF, AnimalStatus.BULL).forEach { st ->
                FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.name) })
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = lactation, onValueChange = { lactation = it }, label = { Text("Lactation #") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = weightKg, onValueChange = { weightKg = it }, label = { Text("Weight (kg)") }, modifier = Modifier.weight(1f), singleLine = true)
        }

        OutlinedButton(
            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("add_animal_photo_btn")
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (pickedPhotoUri != null) "Photo Attached (WebP compressed on save)" else "Attach Animal Photo (Photo Picker)")
        }

        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())

        if (!errorMsg.isNullOrBlank()) {
            Text(errorMsg!!, color = LocalDairyColors.current.criticalRed)
        }

        Button(
            onClick = {
                vm.saveAnimal(
                    existing = existing,
                    earTag = earTag,
                    name = name,
                    species = species,
                    breed = breed,
                    status = status,
                    lactation = lactation.toIntOrNull() ?: 1,
                    dobMs = existing?.dobEpochMs ?: (System.currentTimeMillis() - (if (status == AnimalStatus.CALF) 60L else 1200L) * 86_400_000L),
                    weightKg = weightKg.toDoubleOrNull(),
                    photoUri = pickedPhotoUri,
                    notes = notes
                ) { res ->
                    if (res.isSuccess) onSaved()
                    else errorMsg = res.exceptionOrNull()?.message ?: "Save failed"
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("save_animal_btn")
        ) { Text(if (existing == null) "Save Animal" else "Update Animal") }
    }

    if (showScanner) {
        BarcodeScannerModal(
            onTagDetected = { earTag = it; showScanner = false },
            onDismiss = { showScanner = false }
        )
    }
}

@Composable
fun AnimalProfileScreen(
    vm: DairySathiViewModel,
    animalId: String,
    onNavigate: (DairyRoute) -> Unit
) {
    val animals by vm.activeAnimals.collectAsState()
    val episodes by vm.healthEpisodes.collectAsState()
    val vax by vm.vaccinations.collectAsState()
    val animal = animals.firstOrNull { it.animalId == animalId }

    if (animal == null) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp)) { Text("Animal record not found.") }
        return
    }

    val scoreBreakdown = remember(animal, episodes, vax) {
        HealthScoreCalculator.calculate(animal, episodes, vax)
    }
    val wheel = remember(animal) { BreedingCalculators.buildWheelStage(animal) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${animal.name} (${animal.earTag})", style = MaterialTheme.typography.headlineMedium)
                    Text("${animal.species} • ${animal.breed} • Status: ${animal.status}")
                    Text("Health Score: ${scoreBreakdown.score}/100 (Clinical -${scoreBreakdown.openClinicalDeduction}, Vax -${scoreBreakdown.overdueVaccineDeduction}, Repeat -${scoreBreakdown.repeatBreederDeduction})", fontWeight = FontWeight.Bold)
                    if (animal.activeMilkSafeDate != null && animal.activeMilkSafeDate > System.currentTimeMillis()) {
                        Surface(color = LocalDairyColors.current.criticalSurface, shape = MaterialTheme.shapes.small) {
                            Text("MILK WITHDRAWAL LOCK until ${DairyFormatters.formatDate(animal.activeMilkSafeDate)}", color = LocalDairyColors.current.criticalOnSurface, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
        item {
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Breeding Wheel", style = MaterialTheme.typography.titleMedium)
                    Text("Stage: ${wheel.stageName} (${wheel.daysSinceAnchor}d)")
                    Text("Expected Calving: ${DairyFormatters.formatDate(wheel.expectedCalvingDateMs)} • Dry Off: ${DairyFormatters.formatDate(wheel.expectedDryOffDateMs)}")
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNavigate(DairyRoute.HeatEntryRoute(animal.animalId)) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Log Heat") }
                Button(onClick = { onNavigate(DairyRoute.AiEntryRoute(animal.animalId)) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Log AI") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.HealthEpisodeRoute(animal.animalId)) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Treat Sick") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.IndividualMilkCopilotRoute(animal.animalId)) }, modifier = Modifier.weight(1f).height(50.dp)) { Text("Milk Yield") }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onNavigate(DairyRoute.LineageTreeRoute(animal.animalId)) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Lineage Tree") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.RetagAnimalRoute(animal.animalId)) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Re-Tag") }
                OutlinedButton(onClick = { onNavigate(DairyRoute.StatusChangeRoute(animal.animalId)) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Sell/Trash") }
            }
        }
    }
}

@Composable
fun ArchivedHerdScreen(vm: DairySathiViewModel) {
    val archived by vm.archivedAnimals.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Archived Animals (Sold / Deceased / Transferred)", style = MaterialTheme.typography.titleLarge) }
        if (archived.isEmpty()) item { Text("No sold, deceased, or transferred animals.") }
        items(archived, key = { it.animalId }) { ani ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("${ani.name} (${ani.earTag})", style = MaterialTheme.typography.titleMedium)
                    Text("${ani.status} • Changed: ${DairyFormatters.formatDate(ani.statusChangedDateMs)} • ${ani.statusChangeReason.orEmpty()}")
                }
            }
        }
    }
}

@Composable
fun LineageTreeScreen(vm: DairySathiViewModel, animalId: String) {
    val animals by vm.activeAnimals.collectAsState()
    val ani = animals.firstOrNull { it.animalId == animalId }
    val dam = ani?.damId?.let { dId -> animals.firstOrNull { it.animalId == dId } }
    val calves = animals.filter { it.damId == animalId }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pedigree & Lineage Tree", style = MaterialTheme.typography.headlineMedium)
        Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Subject: ${ani?.name ?: "Unknown"} (${ani?.earTag.orEmpty()})", style = MaterialTheme.typography.titleMedium)
                Text("Dam (Mother): ${dam?.let { "${it.name} (${it.earTag})" } ?: "Foundation Stock / Not Linked"}")
                Text("Sire Bull ID: ${ani?.sireId ?: "Registered AI Sire"}")
            }
        }
        Text("Registered Offspring (${calves.size})", style = MaterialTheme.typography.titleMedium)
        calves.forEach { c ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) { Text("${c.name} (${c.earTag}) • ${c.gender} • ${c.status}") }
            }
        }
    }
}

@Composable
fun StatusChangeScreen(vm: DairySathiViewModel, animalId: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    val ani = animals.firstOrNull { it.animalId == animalId } ?: return
    var nextStatus by remember { mutableStateOf(AnimalStatus.SOLD) }
    var salePrice by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Exit / Ownership Transfer / Trash: ${ani.name}", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(AnimalStatus.SOLD, AnimalStatus.DECEASED, AnimalStatus.TRANSFERRED).forEach { st ->
                FilterChip(selected = nextStatus == st, onClick = { nextStatus = st }, label = { Text(st.name) })
            }
        }
        if (nextStatus == AnimalStatus.SOLD) {
            OutlinedTextField(value = salePrice, onValueChange = { salePrice = it }, label = { Text("Sale Amount (₹)") }, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason / Buyer Name") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                scope.launch {
                    val now = System.currentTimeMillis()
                    vm.container.db.herdBreedingDao().upsertAnimal(
                        ani.copy(status = nextStatus, statusChangedDateMs = now, statusChangeReason = reason, salePrice = salePrice.toDoubleOrNull())
                    )
                    vm.container.db.healthMilkFinanceDao().insertActivity(
                        ActivityEntity(farmerId = vm.activeFarmerId.value, animalId = ani.animalId, activityType = ActivityType.ANIMAL_SOLD, title = "${ani.name} marked ${nextStatus.name}")
                    )
                    onDone()
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("confirm_status_change_btn")
        ) { Text("Confirm ${nextStatus.name}") }

        OutlinedButton(
            onClick = {
                val otp = (100000 + (System.currentTimeMillis() % 899999)).toString()
                otpCode = otp
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Dairy Sathi .dsanimal Ownership Packet\nTag: ${ani.earTag} (${ani.name})\nTransfer OTP: $otp")
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share .dsanimal Transfer"))
            },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(otpCode?.let { "Transfer OTP Shared: $it" } ?: "Share .dsanimal Transfer Packet + OTP")
        }

        Spacer(Modifier.height(12.dp))
        Text("Or move permanently to 30-Day Recoverable Trash:", style = MaterialTheme.typography.titleMedium)
        SlideToConfirmBar(
            label = "Move ${ani.name} to 30-Day Trash",
            onConfirmed = {
                scope.launch {
                    vm.container.backupEngine.softDeleteAnimal(vm.activeFarmerId.value, ani, reason.ifBlank { "USER_TRASH" })
                    onDone()
                }
            }
        )
    }
}

@Composable
fun RetagAnimalScreen(vm: DairySathiViewModel, animalId: String, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val animals by vm.activeAnimals.collectAsState()
    val ani = animals.firstOrNull { it.animalId == animalId } ?: return
    var newTag by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Re-Tag Animal (Preserves Old Tag History)", style = MaterialTheme.typography.titleLarge)
        Text("Current Tag: ${ani.earTag}")
        OutlinedTextField(value = newTag, onValueChange = { newTag = it }, label = { Text("New 12-Digit NDDB Ear Tag") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                val masked = DairyFormatters.maskNddbTag(newTag)
                if (masked.isNotBlank()) {
                    scope.launch {
                        vm.container.db.herdBreedingDao().upsertAnimal(
                            ani.copy(earTag = masked, previousTagsJson = "${ani.previousTagsJson.dropLast(1)},\"${ani.earTag}\"]")
                        )
                        onDone()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight)
        ) { Text("Update Ear Tag") }
    }
}

@Composable
fun CustomGroupsScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val groups by vm.customGroups.collectAsState()
    var newGroupName by remember { mutableStateOf("") }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("3-Tier Herd Groups & Sheds", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newGroupName, onValueChange = { newGroupName = it }, label = { Text("New Shed / Group Name") }, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    if (newGroupName.isNotBlank()) {
                        scope.launch {
                            vm.container.db.herdBreedingDao().upsertCustomGroup(
                                CustomGroupEntity(farmerId = vm.activeFarmerId.value, name = newGroupName.trim(), tier = 3)
                            )
                            newGroupName = ""
                        }
                    }
                }, modifier = Modifier.height(54.dp)) { Text("Add") }
            }
        }
        items(groups, key = { it.groupId }) { g ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${g.name} (Tier ${g.tier})", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = {
                        scope.launch {
                            vm.container.db.herdBreedingDao().reassignAnimalsGroup(vm.activeFarmerId.value, g.groupId, null)
                            vm.container.db.herdBreedingDao().deleteCustomGroup(g.groupId)
                        }
                    }) { Text("Delete") }
                }
            }
        }
    }
}
