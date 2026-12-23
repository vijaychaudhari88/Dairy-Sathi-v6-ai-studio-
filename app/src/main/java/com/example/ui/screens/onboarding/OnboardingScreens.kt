package com.example.ui.screens.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.local.MilkEntryMode
import com.example.data.local.Species
import com.example.data.local.entities.FarmerEntity
import com.example.security.PinVerifyResult
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun WelcomeOnboardingScreen(
    vm: DairySathiViewModel,
    onContinueToAuth: () -> Unit
) {
    var selectedLang by remember { mutableStateOf("en") }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.img_hero_welcome),
                contentDescription = "Indian Dairy Barn Morning Sunrise",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(MaterialTheme.shapes.large)
            )
            Text("Dairy Sathi • તમારા ડેરીનો સાથી", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Offline-first dairy herd, breeding, mastitis & withdrawal guard, milk co-op slip reader, profit tracker & ICAR veterinary co-pilot.",
                style = MaterialTheme.typography.bodyLarge,
                color = LocalDairyColors.current.mutedInk
            )

            Text("Choose Language / ભાષા / भाषा", style = MaterialTheme.typography.titleMedium)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("en" to "English", "gu" to "ગુજરાતી", "hi" to "हिन्दी").forEach { (code, label) ->
                    FilterChip(
                        selected = selectedLang == code,
                        onClick = {
                            selectedLang = code
                            vm.updatePreferences { it.copy(languageCode = code) }
                        },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("lang_chip_$code")
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = onContinueToAuth,
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("welcome_start_btn")
            ) {
                Text("Get Started")
            }
        }
    }
}

@Composable
fun AuthOnboardingScreen(
    vm: DairySathiViewModel,
    onContinueToProfile: () -> Unit
) {
    val context = LocalContext.current
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Cloud Backup & Multi-Device Sync", style = MaterialTheme.typography.headlineMedium)
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Start Offline Anytime", style = MaterialTheme.typography.titleMedium)
                    Text("All records are saved locally in encrypted-ready Room SQLite with 0 internet needed. Link Google Sign-In now or anytime later from Settings to enable cloud sync.")
                }
            }
            if (!errorMsg.isNullOrBlank()) {
                Text(errorMsg!!, color = LocalDairyColors.current.criticalRed)
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    busy = true
                    errorMsg = null
                    vm.signInWithGoogle(context) { res ->
                        busy = false
                        if (res.isSuccess) onContinueToProfile()
                        else errorMsg = res.exceptionOrNull()?.message ?: "Sign-in cancelled. You can continue offline."
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("auth_google_signin_btn")
            ) {
                Text(if (busy) "Connecting Google..." else "Sign In with Google for Cloud Sync")
            }
            OutlinedButton(
                onClick = onContinueToProfile,
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("auth_skip_offline_btn")
            ) {
                Text("Start Offline in Room (Link Anytime)")
            }
        }
    }
}

@Composable
fun ProfileSetupScreen(
    vm: DairySathiViewModel,
    onContinueToQuickSetup: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var ownerName by remember { mutableStateOf("") }
    var farmName by remember { mutableStateOf("My Dairy Farm") }
    var coopName by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var primarySpecies by remember { mutableStateOf(Species.COW) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Farm Profile Setup", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Farmer / Owner Name") }, modifier = Modifier.fillMaxWidth().testTag("profile_owner_input"))
            OutlinedTextField(value = farmName, onValueChange = { farmName = it }, label = { Text("Dairy Farm / Tabela Name") }, modifier = Modifier.fillMaxWidth().testTag("profile_farm_input"))
            OutlinedTextField(value = coopName, onValueChange = { coopName = it }, label = { Text("Milk Co-op / Mandali (e.g. Amul / Banas)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = district, onValueChange = { district = it }, label = { Text("District / Taluka") }, modifier = Modifier.fillMaxWidth())

            Text("Primary Herd Type", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Species.entries.forEach { sp ->
                    FilterChip(
                        selected = primarySpecies == sp,
                        onClick = { primarySpecies = sp },
                        label = { Text(if (sp == Species.COW) "Cow (ગાય)" else "Buffalo (ભેંસ)") },
                        modifier = Modifier.weight(1f).height(48.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    scope.launch {
                        val id = vm.activeFarmerId.value
                        val existing = vm.container.db.coreDao().getFarmer(id) ?: FarmerEntity(farmerId = id)
                        vm.container.db.coreDao().upsertFarmer(
                            existing.copy(
                                ownerName = ownerName.trim().ifEmpty { "Farmer" },
                                farmName = farmName.trim().ifEmpty { "My Dairy Farm" },
                                coopName = coopName.trim().ifEmpty { null },
                                district = district.trim().ifEmpty { null },
                                primarySpecies = primarySpecies
                            )
                        )
                        onContinueToQuickSetup()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("profile_save_btn")
            ) { Text("Save & Continue") }
        }
    }
}

@Composable
fun QuickSetupScreen(
    vm: DairySathiViewModel,
    onFinishSetup: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var milkMode by remember { mutableStateOf(MilkEntryMode.BI_MONTHLY) }
    var themeMode by remember { mutableStateOf(ThemeMode.AUTO_TIME) }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Workflow Preferences", style = MaterialTheme.typography.headlineMedium)
            Text("1. Preferred Milk Recording Track", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = milkMode == MilkEntryMode.BI_MONTHLY,
                    onClick = { milkMode = MilkEntryMode.BI_MONTHLY },
                    label = { Text("Herd Bi-Monthly") },
                    modifier = Modifier.weight(1f).height(48.dp)
                )
                FilterChip(
                    selected = milkMode == MilkEntryMode.INDIVIDUAL_DAILY,
                    onClick = { milkMode = MilkEntryMode.INDIVIDUAL_DAILY },
                    label = { Text("Per-Cow Daily") },
                    modifier = Modifier.weight(1f).height(48.dp)
                )
            }

            Text("2. Barn Lighting & Display Mode", style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemeMode.AUTO_TIME to "Auto Schedule (Red Night 4-6 AM / Sunlight Day)",
                    ThemeMode.SUNLIGHT to "High-Contrast Sunlight Always",
                    ThemeMode.INDOOR to "Standard Indoor Dynamic M3"
                ).forEach { (mode, desc) ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { themeMode = mode },
                        label = { Text(desc) },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    scope.launch {
                        vm.updatePreferences {
                            it.copy(
                                defaultMilkMode = milkMode,
                                enableIndividualMilkMode = milkMode == MilkEntryMode.INDIVIDUAL_DAILY,
                                themeMode = themeMode
                            )
                        }
                        vm.container.prefs.setOnboardingDone(true)
                        onFinishSetup()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("quick_setup_finish_btn")
            ) { Text("Enter Dairy Dashboard") }
        }
    }
}

@Composable
fun SpotlightTutorialScreen(
    vm: DairySathiViewModel,
    onDone: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }
    val steps = listOf(
        "1. Live Red Alerts" to "Your Dashboard automatically monitors calvings, milk withdrawals, dry-offs, and epidemic abortion counts.",
        "2. 1-Second Quick Actions" to "Long-press the Orange + button anytime to open all 12 instant daily farm tools.",
        "3. Biological Safety Firewall" to "Male bulls cannot be inseminated, Brucellosis is blocked on pregnant heifers, and antibiotic milk locks never shrink early.",
        "4. Bilingual Phonetic Search" to "Search ear tags or cow names in English, ગુજરાતી, or हिन्दी interchangeably."
    )

    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(border = cardBorderStroke(MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Spotlight Tour (${step + 1}/${steps.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(steps[step].first, style = MaterialTheme.typography.headlineMedium)
                    Text(steps[step].second, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (step < steps.lastIndex) step++
                    else {
                        scope.launch {
                            vm.container.prefs.setSpotlightDone(true)
                            onDone()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("spotlight_next_btn")
            ) {
                Text(if (step < steps.lastIndex) "Next Tip" else "Start Farming")
            }
        }
    }
}

@Composable
fun PinLockGateScreen(
    vm: DairySathiViewModel,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pinInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Dairy Sathi Locked", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text("Enter your 4-digit PIN or use fingerprint to unlock.")
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = pinInput,
                onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) pinInput = it },
                label = { Text("4-Digit PIN") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pin_gate_input")
            )
            if (!feedback.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(feedback!!, color = LocalDairyColors.current.criticalRed)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    scope.launch {
                        val (res, waitSec) = vm.container.appLockManager.verifyPin(pinInput)
                        when (res) {
                            PinVerifyResult.SUCCESS, PinVerifyResult.NO_PIN_SET -> {
                                vm.unlockPinSession()
                                onUnlocked()
                            }
                            PinVerifyResult.WRONG_PIN -> feedback = "Incorrect PIN. Try again."
                            PinVerifyResult.LOCKED_OUT_COOLDOWN -> feedback = "Locked for ${waitSec}s after multiple attempts."
                            PinVerifyResult.REQUIRES_GOOGLE_REAUTH -> feedback = "15+ failed attempts. Verify with Google Sign-In below."
                        }
                    }
                },
                enabled = pinInput.length == 4,
                modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("pin_gate_unlock_btn")
            ) { Text("Unlock") }

            val act = context as? FragmentActivity
            if (act != null && vm.container.appLockManager.isBiometricAvailable(act)) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        vm.container.appLockManager.launchBiometricPrompt(
                            act,
                            onSuccess = { vm.unlockPinSession(); onUnlocked() },
                            onError = { feedback = it }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Use Biometric Fingerprint / Face") }
            }
        }
    }
}
