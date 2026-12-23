package com.example.ui.screens.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AlertPriority
import com.example.data.local.AnimalStatus
import com.example.data.local.TransactionTrack
import com.example.domain.alerts.LiveAlertItem
import com.example.domain.search.SearchScope
import com.example.ui.components.PriorityPill
import com.example.ui.components.ResilientWidgetContainer
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyFormatters
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.MonoDigitsStyle
import com.example.ui.theme.cardBorderStroke
import com.example.ui.viewmodel.DairySathiViewModel
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    vm: DairySathiViewModel,
    onNavigate: (DairyRoute) -> Unit
) {
    val scope = rememberCoroutineScope()
    val farmer by vm.farmerProfile.collectAsState()
    val animals by vm.activeAnimals.collectAsState()
    val alerts by vm.liveAlerts.collectAsState()
    val prods by vm.productions.collectAsState()
    val txns by vm.transactions.collectAsState()
    val conflicts by vm.syncConflicts.collectAsState()
    val dairy = LocalDairyColors.current

    var dismissTarget by remember { mutableStateOf<LiveAlertItem?>(null) }

    val milkingCount = animals.count { it.status == AnimalStatus.MILKING }
    val pregnantCount = animals.count { it.isPregnantConfirmed }
    val closeUpCount = animals.count {
        val ecd = it.expectedCalvingDateMs ?: return@count false
        ((ecd - System.currentTimeMillis()) / 86_400_000L) in 0..21
    }
    val quarantineCount = animals.count { it.quarantineFlag }
    val latestMilk = prods.firstOrNull()?.totalLiters ?: 0.0
    val netProfit = txns.filter { it.track == TransactionTrack.INCOME }.sumOf { it.amount } -
        txns.filter { it.track == TransactionTrack.EXPENSE }.sumOf { it.amount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(farmer?.farmName ?: "My Dairy Farm", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${animals.size} Active Herd • $milkingCount Milking • $pregnantCount Pregnant",
                        style = MaterialTheme.typography.bodyMedium,
                        color = dairy.mutedInk
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Latest Milk", style = MaterialTheme.typography.labelLarge)
                            Text(DairyFormatters.formatLiters(latestMilk), style = MonoDigitsStyle.copy(fontWeight = FontWeight.Bold))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Net Cashflow", style = MaterialTheme.typography.labelLarge)
                            Text(
                                DairyFormatters.formatInr(netProfit),
                                style = MonoDigitsStyle.copy(fontWeight = FontWeight.Bold),
                                color = if (netProfit >= 0) dairy.healthyGreen else dairy.criticalRed
                            )
                        }
                    }
                }
            }
        }

        if (conflicts.isNotEmpty()) {
            item {
                Card(
                    onClick = { onNavigate(DairyRoute.ConflictCourtroomRoute) },
                    colors = CardDefaults.cardColors(containerColor = dairy.criticalSurface),
                    border = cardBorderStroke(dairy.criticalRed),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_conflict_banner")
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = dairy.criticalRed)
                        Spacer(Modifier.width(10.dp))
                        Text("${conflicts.size} Multi-Device Sync Conflict(s) require review", color = dairy.criticalOnSurface)
                    }
                }
            }
        }

        if (quarantineCount > 0 || closeUpCount > 0) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (closeUpCount > 0) {
                        AssistChip(
                            onClick = { onNavigate(DairyRoute.CloseUpWatchlistRoute) },
                            label = { Text("$closeUpCount Close-Up (-21d)") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        )
                    }
                    if (quarantineCount > 0) {
                        AssistChip(
                            onClick = { onNavigate(DairyRoute.QuarantineZoneRoute) },
                            label = { Text("$quarantineCount Quarantine") },
                            modifier = Modifier.weight(1f).height(48.dp)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Top Priority Alerts (${alerts.size})", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { onNavigate(DairyRoute.FarmCalendarRoute) }) {
                    Text("7-Day Calendar")
                }
            }
        }

        if (alerts.isEmpty()) {
            item {
                ResilientWidgetContainer("Alerts") {
                    Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_alerts_caught_up),
                                contentDescription = "All Farm Alerts Caught Up",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(130.dp).clip(MaterialTheme.shapes.medium)
                            )
                            Text("All Barn Priorities Caught Up!", style = MaterialTheme.typography.titleMedium)
                            Text("Zero overdue calvings, withdrawals, or biosecurity locks.", color = dairy.mutedInk)
                        }
                    }
                }
            }
        } else {
            items(alerts.take(6), key = { it.alertId }) { item ->
                Card(
                    border = cardBorderStroke(
                        if (item.priority == AlertPriority.RED) dairy.criticalRed else null
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("alert_card_${item.alertType.name}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PriorityPill(item.priority)
                            Row {
                                IconButton(
                                    onClick = {
                                        scope.launch { vm.container.alertActionsRepository.snoozeAlert(vm.activeFarmerId.value, item, hours = 4) }
                                    },
                                    modifier = Modifier.testTag("snooze_alert_btn")
                                ) {
                                    Icon(Icons.Default.NotificationsOff, contentDescription = "Snooze 4h")
                                }
                                IconButton(
                                    onClick = { dismissTarget = item },
                                    modifier = Modifier.testTag("dismiss_alert_btn")
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss Alert")
                                }
                            }
                        }
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Text(item.description, style = MaterialTheme.typography.bodyMedium, color = dairy.mutedInk)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                when {
                                    item.actionRoute.startsWith("calving/") -> onNavigate(DairyRoute.CalvingEntryRoute(item.animalId))
                                    item.actionRoute.startsWith("heat_entry/") -> onNavigate(DairyRoute.HeatEntryRoute(item.animalId))
                                    item.actionRoute.startsWith("pd_test/") -> onNavigate(DairyRoute.PdTestEntryRoute(item.animalId))
                                    item.actionRoute.startsWith("health_entry/") -> onNavigate(DairyRoute.HealthEpisodeRoute(item.animalId))
                                    item.actionRoute == "quarantine" -> onNavigate(DairyRoute.QuarantineZoneRoute)
                                    item.actionRoute == "close_up" -> onNavigate(DairyRoute.CloseUpWatchlistRoute)
                                    item.actionRoute == "insurance" -> onNavigate(DairyRoute.InsuranceHubRoute)
                                    else -> onNavigate(DairyRoute.BreedingHubRoute)
                                }
                            }) { Text("Take Action →") }
                        }
                    }
                }
            }
        }

        // Quick Module Shortcuts Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onNavigate(DairyRoute.ReportsHubRoute) },
                    modifier = Modifier.weight(1f).height(52.dp).testTag("dash_reports_btn")
                ) { Text("20 PDF Reports") }
                OutlinedButton(
                    onClick = { onNavigate(DairyRoute.AllActivitiesRoute) },
                    modifier = Modifier.weight(1f).height(52.dp).testTag("dash_activities_btn")
                ) { Text("Activity Ledger") }
            }
        }
    }

    dismissTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { dismissTarget = null },
            title = { Text("Dismiss Alert") },
            text = { Text("Select why you are archiving '${target.title}' (recoverable for 1 year):") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        vm.container.alertActionsRepository.dismissAlertWithReason(vm.activeFarmerId.value, target, "ALREADY_HANDLED")
                        dismissTarget = null
                    }
                }) { Text("Already Handled") }
            },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        vm.container.alertActionsRepository.dismissAlertWithReason(vm.activeFarmerId.value, target, "VET_ADVISED")
                        dismissTarget = null
                    }
                }) { Text("Vet Advised") }
            }
        )
    }
}

@Composable
fun GlobalSearchScreen(
    vm: DairySathiViewModel,
    onNavigate: (DairyRoute) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(SearchScope.ALL) }
    val results by vm.searchResults.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                vm.triggerSearch(it, scope, recordHistory = false)
            },
            label = { Text("Search Ear Tag, Name (English/ગુજરાતી/हिन्दी), or EVP") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                TextButton(onClick = { vm.triggerSearch(query, scope, recordHistory = true) }) { Text("Save") }
            },
            modifier = Modifier.fillMaxWidth().testTag("global_search_input"),
            singleLine = true
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchScope.entries.forEach { s ->
                AssistChip(
                    onClick = { scope = s; vm.triggerSearch(query, s) },
                    label = { Text(s.name) }
                )
            }
        }

        if (query.isBlank() && results.recentSearches.isNotEmpty()) {
            Text("Recent Searches (30d)", style = MaterialTheme.typography.titleMedium)
            results.recentSearches.forEach { entry ->
                AssistChip(
                    onClick = { query = entry.query; vm.triggerSearch(entry.query, scope) },
                    label = { Text(entry.query) }
                )
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(results.animals, key = { it.animalId }) { ani ->
                Card(
                    onClick = { onNavigate(DairyRoute.AnimalProfileRoute(ani.animalId)) },
                    border = cardBorderStroke(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("${ani.name} (${ani.earTag})", style = MaterialTheme.typography.titleMedium)
                        Text("${ani.species} • ${ani.breed} • ${ani.status}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            items(results.evpProtocols, key = { it.evpId }) { evp ->
                Card(
                    onClick = { onNavigate(DairyRoute.EvpKnowledgeBaseRoute) },
                    border = cardBorderStroke(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("EVP: ${evp.titleEn}", style = MaterialTheme.typography.titleMedium)
                        Text(evp.ingredients, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun AllActivitiesScreen(vm: DairySathiViewModel) {
    val acts by vm.activities.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Farm Activity Ledger (${acts.size})", style = MaterialTheme.typography.titleLarge) }
        items(acts, key = { it.activityId }) { a ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(a.title, style = MaterialTheme.typography.titleMedium)
                    if (a.subtitle.isNotBlank()) Text(a.subtitle, style = MaterialTheme.typography.bodyMedium)
                    Text("${a.activityType.name} • ${DairyFormatters.formatDateTime(a.occurredAt)}", style = MaterialTheme.typography.labelLarge, color = LocalDairyColors.current.mutedInk)
                }
            }
        }
    }
}

@Composable
fun FarmCalendarScreen(vm: DairySathiViewModel, breedingFocus: Boolean = false) {
    val alerts by vm.liveAlerts.collectAsState()
    val items = remember(alerts, breedingFocus) {
        if (breedingFocus) alerts.filter { it.alertType.name.contains("HEAT") || it.alertType.name.contains("CALV") || it.alertType.name.contains("PD") || it.alertType.name.contains("DRY") }
        else alerts
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(if (breedingFocus) "Breeding Schedule" else "7-Day & Upcoming Barn Calendar", style = MaterialTheme.typography.titleLarge) }
        items(items, key = { it.alertId }) { a ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium)
                        Text(DairyFormatters.formatDate(a.dueDateMs), style = MaterialTheme.typography.bodyMedium)
                    }
                    PriorityPill(a.priority)
                }
            }
        }
    }
}

@Composable
fun ConflictCourtroomScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val conflicts by vm.syncConflicts.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Multi-Device Conflict Courtroom", style = MaterialTheme.typography.titleLarge)
            Text("Unresolved conflicts lock on Day 7 and auto-resolve to server winner on Day 30.")
        }
        if (conflicts.isEmpty()) {
            item { Text("No sync conflicts detected across trusted devices.") }
        }
        items(conflicts, key = { it.conflictId }) { c ->
            Card(border = cardBorderStroke(LocalDairyColors.current.urgentOrange), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${c.collectionName} (${c.docId}) — ${c.resolutionStatus}", style = MaterialTheme.typography.titleMedium)
                    Text("Local (${c.localDeviceName}): ${c.localValueJson.take(120)}")
                    Text("Remote (${c.remoteDeviceName}): ${c.remoteValueJson.take(120)}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { scope.launch { vm.container.syncEngine.resolveConflict(c, keepMine = true) } }, modifier = Modifier.weight(1f)) { Text("Keep Mine") }
                        OutlinedButton(onClick = { scope.launch { vm.container.syncEngine.resolveConflict(c, keepMine = false) } }, modifier = Modifier.weight(1f)) { Text("Keep Remote") }
                    }
                }
            }
        }
    }
}

@Composable
fun DismissedAlertsScreen(vm: DairySathiViewModel) {
    val scope = rememberCoroutineScope()
    val archive by vm.dismissedAlerts.collectAsState()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Dismissed Alerts Archive (1-Year Retention)", style = MaterialTheme.typography.titleLarge) }
        items(archive, key = { it.archiveId }) { d ->
            Card(border = cardBorderStroke(), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(d.title, style = MaterialTheme.typography.titleMedium)
                        Text("Reason: ${d.reason} • ${DairyFormatters.formatDate(d.dismissedAt)}")
                    }
                    IconButton(onClick = { scope.launch { vm.container.db.healthMilkFinanceDao().deleteDismissedArchive(d.archiveId) } }) {
                        Icon(Icons.Default.Restore, contentDescription = "Restore Alert")
                    }
                }
            }
        }
    }
}
