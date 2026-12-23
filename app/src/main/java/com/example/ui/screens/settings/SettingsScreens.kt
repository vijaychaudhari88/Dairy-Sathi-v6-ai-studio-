package com.example.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.MilkEntryMode
import com.example.ui.components.SlideToConfirmBar
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun SettingsHomeScreen(vm: DairySathiViewModel, onNavigate: (DairyRoute) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by vm.userPrefs.collectAsState()
    val farmer by vm.farmerProfile.collectAsState()
    val devUnlocked by vm.devUnlocked.collectAsState()
    var tapCount by remember { mutableIntStateOf(0) }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (farmer?.googleLinked == true) "Cloud Connected: ${farmer?.googleEmail}" else "Offline Room Storage (Local Only)", style = MaterialTheme.typography.titleMedium)
                    if (farmer?.googleLinked == true) {
                        OutlinedButton(onClick = { vm.signOutGoogle(context) }, modifier = Modifier.fillMaxWidth()) { Text("Sign Out Google (Stay Local)") }
                    } else {
                        Button(onClick = { vm.signInWithGoogle(context) }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("settings_google_signin_btn")) {
                            Text("Sign In with Google & Cloud Sync Anytime")
                        }
                    }
                }
            }
        }

        item {
            Text("Language & Display Mode", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("en" to "English", "gu" to "ગુજરાતી", "hi" to "हिन्दी").forEach { (code, lbl) ->
                    FilterChip(selected = prefs.languageCode == code, onClick = { vm.updatePreferences { it.copy(languageCode = code) } }, label = { Text(lbl) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemeMode.entries.forEach { m ->
                    FilterChip(selected = prefs.themeMode == m, onClick = { vm.updatePreferences { it.copy(themeMode = m) } }, label = { Text(m.name.take(8)) })
                }
            }
        }

        item {
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show AI Co-pilot Bottom Tab")
                        Switch(checked = prefs.enableAiBottomTab, onCheckedChange = { v -> vm.updatePreferences { it.copy(enableAiBottomTab = v) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Privacy Mask ₹ Amounts (₹ ****)")
                        Switch(checked = prefs.privacyMaskAmounts, onCheckedChange = { v -> vm.updatePreferences { it.copy(privacyMaskAmounts = v) } })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable Individual Per-Cow Milk")
                        Switch(checked = prefs.enableIndividualMilkMode, onCheckedChange = { v -> vm.updatePreferences { it.copy(enableIndividualMilkMode = v, defaultMilkMode = if (v) MilkEntryMode.INDIVIDUAL_DAILY else MilkEntryMode.BI_MONTHLY) } })
                    }
                }
            }
        }

        val destinations = listOf(
            "Edit Farm Profile" to DairyRoute.FarmProfileEditRoute,
            "Alert & DND Preferences" to DairyRoute.AlertPreferencesRoute,
            "Customize 12 Quick Actions" to DairyRoute.QuickActionsCustomizeRoute,
            "Encrypted ZIP Backup & Restore" to DairyRoute.BackupAndDriveRoute,
            "Trusted Devices (90-Day Registry)" to DairyRoute.TrustedDevicesRoute,
            "App Lock (4-Digit PIN & Biometrics)" to DairyRoute.AppLockSettingsRoute,
            "30-Day Recoverable Trash" to DairyRoute.TrashRestoreRoute,
            "Dismissed Alerts Archive" to DairyRoute.DismissedAlertsRoute,
            "Data Health & 8-Point Audit" to DairyRoute.DataHealthRapidFixRoute,
            "View Exactly What AI Sees (PII Check)" to DairyRoute.ViewWhatAiSeesRoute,
            "Dairy Sathi Farmer User Guide" to DairyRoute.UserGuideRoute
        )
        items(destinations) { (title, route) ->
            Card(onClick = { onNavigate(route) }, border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(14.dp))
            }
        }

        if (BuildConfig.DEBUG && devUnlocked) {
            item {
                Button(onClick = { onNavigate(DairyRoute.DebugSandboxRoute) }, modifier = Modifier.fillMaxWidth().height(54.dp).testTag("open_debug_sandbox_btn")) {
                    Text("Open Debug 13-Table Sample Farm Generator")
                }
            }
        }

        item {
            Text(
                "Dairy Sathi v${BuildConfig.VERSION_NAME} (Schema 4.3.0) • Tap 7x for Dev Tools",
                modifier = Modifier.padding(8.dp).clickable {
                    tapCount++
                    if (tapCount >= 7) {
                        scope.launch { vm.container.prefs.unlockDeveloperOptions() }
                    }
                },
                color = LocalDairyColors.current.mutedInk
            )
        }
    }
}

@Composable
fun BackupAndDriveScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    val exportZip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                val res = vm.container.backupEngine.exportEncryptedZipToSaf(vm.activeFarmerId.value, uri, passphrase.ifBlank { null })
                status = if (res.isSuccess) "Backup exported! SHA-256: ${res.getOrNull()?.take(16)}..." else res.exceptionOrNull()?.message
            }
        }
    }
    val verifyZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = vm.container.backupEngine.verifyBackupZip(uri, passphrase.ifBlank { null })
                status = if (res.isSuccess) "Verified archive cleanly: ${res.getOrThrow().animalCount} animals" else res.exceptionOrNull()?.message
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("AES-256 Encrypted ZIP Backup & Verification", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = passphrase, onValueChange = { passphrase = it }, label = { Text("Optional AES-256 Encryption Passphrase") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        Button(onClick = { exportZip.launch("DairySathi_Backup_${System.currentTimeMillis()}.zip") }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("backup_export_btn")) { Text("Export Encrypted ZIP Backup") }
        OutlinedButton(onClick = { verifyZip.launch(arrayOf("application/zip")) }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Verify / Inspect Backup ZIP") }
        if (!status.isNullOrBlank()) Text(status!!)
    }
}

@Composable
fun TrustedDevicesScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val devices by vm.trustedDevices.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("90-Day Trusted Devices", style = MaterialTheme.typography.titleLarge) }
        if (devices.isEmpty()) item { Text("Sign in with Google to register trusted multi-device sessions.") }
        items(devices, key = { it.deviceId }) { d ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(d.deviceName, style = MaterialTheme.typography.titleMedium)
                        Text("${d.platformModel} • Expires: ${DairyFormatters.formatDate(d.expiresAt)}")
                    }
                    if (!d.isCurrentDevice) {
                        OutlinedButton(onClick = { scope.launch { vm.container.db.coreDao().revokeTrustedDevice(d.deviceId) } }) { Text("Revoke") }
                    }
                }
            }
        }
    }
}

@Composable
fun AppLockSettingsScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val prefs by vm.userPrefs.collectAsState()
    var newPin by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("App Lock (PBKDF2 PIN & Biometric)", style = MaterialTheme.typography.titleLarge)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Enable App Lock Gate")
            Switch(checked = prefs.pinLockEnabled, onCheckedChange = { v -> vm.updatePreferences { it.copy(pinLockEnabled = v) } })
        }
        OutlinedTextField(value = newPin, onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) newPin = it }, label = { Text("Set 4-Digit PIN") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            scope.launch {
                val res = vm.container.appLockManager.setPin(newPin)
                if (res.isSuccess) {
                    vm.updatePreferences { it.copy(pinLockEnabled = true) }
                    status = "4-digit PIN saved securely!"
                    newPin = ""
                } else status = res.exceptionOrNull()?.message
            }
        }, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Save PIN") }
        if (!status.isNullOrBlank()) Text(status!!)
    }
}

@Composable
fun TrashRestoreScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val items by vm.trashItems.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("30-Day Recoverable Trash (${items.size})", style = MaterialTheme.typography.titleLarge) }
        if (items.isEmpty()) item { Text("Trash is empty.") }
        items(items, key = { it.deletionId }) { del ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(del.rootDisplayLabel, style = MaterialTheme.typography.titleMedium)
                    Text("Deleted: ${DairyFormatters.formatDate(del.deletedAt)} • Auto-purges: ${DairyFormatters.formatDate(del.purgeEligibleAt)}")
                    Button(onClick = { scope.launch { vm.container.backupEngine.restoreFromTrash(del.deletionId) } }) { Text("Restore to Active Herd") }
                }
            }
        }
    }
}

@Composable
fun DataHealthRapidFixScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val logs by vm.integrityLogs.collectAsState()
    var lastReport by remember { mutableStateOf<String?>(null) }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Data Health & 8-Point Integrity Audit", style = MaterialTheme.typography.titleLarge)
            Button(onClick = {
                scope.launch {
                    val rep = vm.container.backupEngine.run8PointIntegrityAudit(vm.activeFarmerId.value)
                    lastReport = "Passed ${rep.checksPassed}/${rep.totalChecks} checks (${rep.autoFixed} auto-fixed)"
                }
            }, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("run_8pt_audit_btn")) { Text("Run 8-Point Audit Now") }
            if (!lastReport.isNullOrBlank()) Text(lastReport!!, color = LocalDairyColors.current.healthyGreen)
        }
        items(logs.take(16), key = { it.auditId }) { l ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("#${l.checkNumber} ${l.checkName}", style = MaterialTheme.typography.titleMedium)
                    Text("${l.summary} • ${DairyFormatters.formatDateTime(l.auditedAt)}")
                }
            }
        }
    }
}

@Composable
fun ViewWhatAiSeesScreen(vm: DairySathiViewModel) {
    var payload by remember { mutableStateOf("Loading sanitized payload...") }
    LaunchedEffect(Unit) {
        val bundle = vm.container.aiContextManager.buildBoundedContext(vm.activeFarmerId.value, "farm summary")
        payload = bundle.sanitizedPromptContext + "\n\nEstimated Tokens: ${bundle.estimatedTokens} (<= 200 cap)"
    }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("AI Privacy Transparency Inspector", style = MaterialTheme.typography.titleLarge)
        Text("Zero bank numbers, phone numbers, Aadhaar, IFSC, or farmer emails leave your phone:")
        Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
            Text(payload, modifier = Modifier.padding(14.dp))
        }
    }
}

@Composable
fun SimpleInfoSettingsScreen(title: String, body: String) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
            Text(body, modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
fun DebugSandboxScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    var herdSize by remember { mutableIntStateOf(40) }
    var status by remember { mutableStateOf("Debug-Only Generator (Never syncs to Firestore)") }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Debug 13-Table Mock Farm Generator", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(25, 40, 100, 200, 300).forEach { sz ->
                FilterChip(selected = herdSize == sz, onClick = { herdSize = sz }, label = { Text("$sz head") })
            }
        }
        Button(onClick = {
            scope.launch {
                val res = vm.container.debugMockSeeder?.seedSampleFarm(vm.activeFarmerId.value, herdSize)
                status = if (res?.isSuccess == true) "Seeded ${res.getOrThrow()} sample animals + 13 tables (sync=EXCLUDED)!" else "Debug seeder unavailable."
            }
        }, modifier = Modifier.fillMaxWidth().height(DairyDimens.PrimaryTouchHeight).testTag("debug_seed_farm_btn")) {
            Text("Generate $herdSize-Head Sample Farm")
        }
        SlideToConfirmBar(
            label = "Wipe All Mock Sample Data",
            onConfirmed = {
                scope.launch {
                    vm.container.debugMockSeeder?.clearAllMockData(vm.activeFarmerId.value)
                    status = "Purged all mock rows cleanly."
                }
            }
        )
        Text(status)
    }
}
