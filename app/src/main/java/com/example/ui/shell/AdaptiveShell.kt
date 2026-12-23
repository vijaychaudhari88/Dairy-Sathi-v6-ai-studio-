package com.example.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.validation.PendingBatchUndo
import com.example.ui.navigation.DairyRoute
import com.example.ui.theme.DairyDimens
import com.example.ui.theme.DairyHaptics
import com.example.ui.theme.LocalDairyColors
import com.example.ui.theme.cardBorderStroke
import kotlinx.coroutines.launch

data class QuickActionTile(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val route: DairyRoute
)

data class DrawerAccordionSection(
    val title: String,
    val icon: ImageVector,
    val items: List<Pair<String, DairyRoute>>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DairyAdaptiveShell(
    screenTitle: String,
    breadcrumbs: List<Pair<String, DairyRoute?>>,
    currentRoute: DairyRoute,
    isTopLevelTab: Boolean,
    enableAiBottomTab: Boolean,
    pendingSyncCount: Int,
    googleLinked: Boolean,
    pendingUndo: PendingBatchUndo?,
    onUndoBatch: () -> Unit,
    onNavigate: (DairyRoute) -> Unit,
    onBack: () -> Unit,
    onSyncClick: () -> Unit,
    onQuickFabAction: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showQuickActionsGrid by remember { mutableStateOf(false) }
    var expandedSectionIndex by remember { mutableStateOf<Int?>(0) }

    val drawerSections = remember {
        listOf(
            DrawerAccordionSection(
                "Herd & Groups", Icons.Default.Pets,
                listOf(
                    "Herd Directory" to DairyRoute.HerdDirectoryRoute(),
                    "Add New Animal" to DairyRoute.AddEditAnimalRoute(),
                    "Custom Groups & Pens" to DairyRoute.CustomGroupsRoute,
                    "Archived Herd (Sold/Deceased)" to DairyRoute.ArchivedHerdRoute
                )
            ),
            DrawerAccordionSection(
                "Breeding & Maternity", Icons.Default.Favorite,
                listOf(
                    "Breeding Hub" to DairyRoute.BreedingHubRoute,
                    "Heat Detection" to DairyRoute.HeatEntryRoute(),
                    "AI / Insemination" to DairyRoute.AiEntryRoute(),
                    "PD Pregnancy Check" to DairyRoute.PdTestEntryRoute(),
                    "Calving & Calf Chain" to DairyRoute.CalvingEntryRoute(),
                    "Close-Up V11.10 Watchlist" to DairyRoute.CloseUpWatchlistRoute,
                    "Pregnancy Loss & Biosecurity" to DairyRoute.PregnancyLossRoute()
                )
            ),
            DrawerAccordionSection(
                "Health, Vax & EVP", Icons.Default.HealthAndSafety,
                listOf(
                    "Health Hub" to DairyRoute.HealthHubRoute,
                    "Sick Bay & Treatment" to DairyRoute.HealthEpisodeRoute(),
                    "Batch Vaccination Camp" to DairyRoute.BatchVaccinationCampRoute,
                    "Deworming & Calf Schedule" to DairyRoute.DewormingEntryRoute(),
                    "Dehorning Welfare (Cow)" to DairyRoute.DehorningEntryRoute(),
                    "Medicine Inventory" to DairyRoute.MedicineInventoryRoute,
                    "Quarantine & Isolation" to DairyRoute.QuarantineZoneRoute,
                    "ICAR EVP Herbal Remedies" to DairyRoute.EvpKnowledgeBaseRoute
                )
            ),
            DrawerAccordionSection(
                "Milk & Co-op Slips", Icons.Default.LocalDrink,
                listOf(
                    "Milk Production Hub" to DairyRoute.MilkHubRoute,
                    "Bi-Monthly Herd Entry" to DairyRoute.BiMonthlyMilkEntryRoute(),
                    "Individual Cow Copilot" to DairyRoute.IndividualMilkCopilotRoute(),
                    "Camera Slip OCR" to DairyRoute.MilkSlipCameraOcrRoute,
                    "Co-op PDF Import" to DairyRoute.CoopPdfImportReviewRoute
                )
            ),
            DrawerAccordionSection(
                "Finance, Stock & Udhar", Icons.Default.AccountBalanceWallet,
                listOf(
                    "Finance Dashboard" to DairyRoute.FinanceDashboardRoute,
                    "All Transactions" to DairyRoute.AllTransactionsRoute,
                    "Add Expense / Income" to DairyRoute.AddEditTransactionRoute("EXPENSE"),
                    "Categories Tree" to DairyRoute.ManageCategoriesRoute,
                    "Feed Stock & Anionic" to DairyRoute.FeedStockRoute,
                    "Udhar & KCC Loans" to DairyRoute.DebtsUdharRoute,
                    "Animal ROI & ALU Matrix" to DairyRoute.AnimalRoiMatrixRoute
                )
            ),
            DrawerAccordionSection(
                "Insurance & Claims", Icons.Default.Shield,
                listOf(
                    "Policies & Coverage" to DairyRoute.InsuranceHubRoute,
                    "Add Policy" to DairyRoute.AddEditPolicyRoute(),
                    "Claims Pipeline" to DairyRoute.InsuranceClaimsRoute()
                )
            ),
            DrawerAccordionSection(
                "Reports & Gemini AI", Icons.Default.Assessment,
                listOf(
                    "20 PDF Reports Center" to DairyRoute.ReportsHubRoute,
                    "Gemini AI Vet & Profit Co-pilot" to DairyRoute.AiChatRoute,
                    "Saved AI Consultations" to DairyRoute.AiHistorySavedRoute,
                    "Offline Vet Decision Tree" to DairyRoute.OfflineHealthTreeRoute
                )
            ),
            DrawerAccordionSection(
                "Settings & Sync Safety", Icons.Default.Settings,
                listOf(
                    "All Settings (18 Sections)" to DairyRoute.SettingsHomeRoute,
                    "Conflict Courtroom" to DairyRoute.ConflictCourtroomRoute,
                    "30-Day Trash & Restore" to DairyRoute.TrashRestoreRoute,
                    "Data Health & 8-Pt Audit" to DairyRoute.DataHealthRapidFixRoute,
                    "Encrypted ZIP & Backup" to DairyRoute.BackupAndDriveRoute
                )
            )
        )
    }

    val quick12Tiles = remember {
        listOf(
            QuickActionTile("qa_milk", "Log Milk", Icons.Default.LocalDrink, DairyRoute.BiMonthlyMilkEntryRoute()),
            QuickActionTile("qa_exp", "Add Expense", Icons.Default.ReceiptLong, DairyRoute.AddEditTransactionRoute("EXPENSE")),
            QuickActionTile("qa_inc", "Add Income", Icons.Default.AccountBalanceWallet, DairyRoute.AddEditTransactionRoute("INCOME")),
            QuickActionTile("qa_heat", "Heat", Icons.Default.Favorite, DairyRoute.HeatEntryRoute()),
            QuickActionTile("qa_ai", "AI Service", Icons.Default.Science, DairyRoute.AiEntryRoute()),
            QuickActionTile("qa_pd", "PD Check", Icons.Default.ChildCare, DairyRoute.PdTestEntryRoute()),
            QuickActionTile("qa_calv", "Calving", Icons.Default.Pets, DairyRoute.CalvingEntryRoute()),
            QuickActionTile("qa_sick", "Treat Sick", Icons.Default.LocalHospital, DairyRoute.HealthEpisodeRoute()),
            QuickActionTile("qa_vax", "Vax Camp", Icons.Default.Vaccines, DairyRoute.BatchVaccinationCampRoute),
            QuickActionTile("qa_ocr", "Scan Slip", Icons.Default.Inventory, DairyRoute.MilkSlipCameraOcrRoute),
            QuickActionTile("qa_add", "Add Animal", Icons.Default.Add, DairyRoute.AddEditAnimalRoute()),
            QuickActionTile("qa_ai_chat", "Ask Gemini", Icons.Default.AutoAwesome, DairyRoute.AiChatRoute)
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(310.dp)) {
                Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Dairy Sathi", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text("તમારા ડેરીનો સાથી • Offline-First", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxHeight(), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(drawerSections.size) { index ->
                        val sec = drawerSections[index]
                        val expanded = expandedSectionIndex == index
                        NavigationDrawerItem(
                            label = { Text(sec.title, fontWeight = FontWeight.Bold) },
                            icon = { Icon(sec.icon, contentDescription = null) },
                            badge = {
                                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                            },
                            selected = false,
                            onClick = { expandedSectionIndex = if (expanded) null else index },
                            modifier = Modifier.padding(horizontal = 8.dp).testTag("drawer_section_$index")
                        )
                        AnimatedVisibility(visible = expanded) {
                            Column(modifier = Modifier.padding(start = 24.dp, end = 8.dp)) {
                                sec.items.forEach { (label, route) ->
                                    NavigationDrawerItem(
                                        label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
                                        selected = currentRoute == route,
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            onNavigate(route)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 840.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpandedScreen) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(12.dp))
                        BottomTabItems(enableAiBottomTab).forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { onNavigate(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Scaffold(
                    contentWindowInsets = WindowInsets.statusBars,
                    topBar = {
                        Column {
                            TopAppBar(
                                modifier = Modifier.height(DairyDimens.TopBarHeight),
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                navigationIcon = {
                                    if (isTopLevelTab) {
                                        IconButton(
                                            onClick = { scope.launch { drawerState.open() } },
                                            modifier = Modifier.testTag("top_bar_menu_btn")
                                        ) {
                                            Icon(Icons.Default.Menu, contentDescription = "Open Drawer")
                                        }
                                    } else {
                                        IconButton(
                                            onClick = onBack,
                                            modifier = Modifier.testTag("top_bar_back_btn")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                        }
                                    }
                                },
                                title = {
                                    Text(screenTitle, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                                },
                                actions = {
                                    IconButton(
                                        onClick = { onNavigate(DairyRoute.GlobalSearchRoute) },
                                        modifier = Modifier.testTag("top_bar_search_btn")
                                    ) {
                                        Icon(Icons.Default.Search, contentDescription = "Global Search")
                                    }
                                    IconButton(
                                        onClick = onSyncClick,
                                        modifier = Modifier.testTag("top_bar_sync_btn")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (pendingSyncCount > 0) {
                                                    Badge { Text(pendingSyncCount.coerceAtMost(99).toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    !googleLinked -> Icons.Default.CloudOff
                                                    pendingSyncCount > 0 -> Icons.Default.CloudUpload
                                                    else -> Icons.Default.CloudDone
                                                },
                                                contentDescription = "Cloud Sync Status",
                                                tint = if (!googleLinked) LocalDairyColors.current.mutedInk else LocalDairyColors.current.healthyGreen
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { showQuickActionsGrid = true },
                                        modifier = Modifier.testTag("top_bar_quick_grid_btn")
                                    ) {
                                        Icon(Icons.Default.WbSunny, contentDescription = "Quick Actions 3x4")
                                    }
                                }
                            )
                            if (breadcrumbs.size > 1) {
                                Surface(
                                    color = LocalDairyColors.current.cardElevated,
                                    modifier = Modifier.fillMaxWidth().height(DairyDimens.BreadcrumbHeight)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        breadcrumbs.forEachIndexed { idx, (label, route) ->
                                            if (idx > 0) {
                                                Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                            TextButton(
                                                onClick = { if (route != null) onNavigate(route) },
                                                enabled = route != null && idx < breadcrumbs.lastIndex
                                            ) {
                                                Text(label, style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }
                            if (pendingUndo != null) {
                                Surface(
                                    color = LocalDairyColors.current.urgentSurface,
                                    border = BorderStroke(1.dp, LocalDairyColors.current.urgentOrange),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${pendingUndo.label} (${pendingUndo.remainingSeconds}s)", color = LocalDairyColors.current.urgentOnSurface)
                                        TextButton(onClick = onUndoBatch, modifier = Modifier.testTag("batch_undo_btn")) {
                                            Text("UNDO", fontWeight = FontWeight.Bold, color = LocalDairyColors.current.criticalRed)
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = LocalDairyColors.current.mutedBorderColor)
                        }
                    },
                    bottomBar = {
                        if (!isExpandedScreen) {
                            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                                BottomTabItems(enableAiBottomTab).forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentRoute == tab.route,
                                        onClick = { onNavigate(tab.route) },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1) },
                                        modifier = Modifier.testTag("bottom_tab_${tab.label.lowercase()}")
                                    )
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        Box(
                            modifier = Modifier.pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = {
                                        DairyHaptics.doublePulse(context)
                                        showQuickActionsGrid = true
                                    },
                                    onTap = {
                                        DairyHaptics.tick(context)
                                        onQuickFabAction()
                                    }
                                )
                            }
                        ) {
                            FloatingActionButton(
                                onClick = {
                                    DairyHaptics.tick(context)
                                    onQuickFabAction()
                                },
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = Color.White,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(DairyDimens.FabSize)
                                    .testTag("context_fab")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Quick Add (Hold 1s for 12 Quick Actions)", modifier = Modifier.size(30.dp))
                            }
                        }
                    },
                    content = content
                )
            }
        }
    }

    if (showQuickActionsGrid) {
        ModalBottomSheet(onDismissRequest = { showQuickActionsGrid = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("12 Instant Farm Quick Actions", style = MaterialTheme.typography.titleLarge)
                Text("Long-press the orange + button anytime to open this grid", style = MaterialTheme.typography.bodyMedium, color = LocalDairyColors.current.mutedInk)
                Spacer(Modifier.height(12.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().height(340.dp)
                ) {
                    items(quick12Tiles, key = { it.id }) { tile ->
                        Card(
                            onClick = {
                                showQuickActionsGrid = false
                                onNavigate(tile.route)
                            },
                            border = cardBorderStroke(),
                            modifier = Modifier.height(82.dp).testTag(tile.id)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(tile.icon, contentDescription = tile.label, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(4.dp))
                                Text(tile.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private data class BottomTabDef(val label: String, val icon: ImageVector, val route: DairyRoute)

private fun BottomTabItems(enableAiTab: Boolean): List<BottomTabDef> = buildList {
    add(BottomTabDef("Home", Icons.Default.Home, DairyRoute.DashboardRoute))
    add(BottomTabDef("Herd", Icons.Default.Pets, DairyRoute.HerdDirectoryRoute()))
    add(BottomTabDef("Milk", Icons.Default.LocalDrink, DairyRoute.MilkHubRoute))
    add(BottomTabDef("Finance", Icons.Default.AccountBalanceWallet, DairyRoute.FinanceDashboardRoute))
    if (enableAiTab) add(BottomTabDef("Vet AI", Icons.Default.AutoAwesome, DairyRoute.AiChatRoute))
}
