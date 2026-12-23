package com.example.ui.navigation

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.screens.breeding.AiEntryScreen
import com.example.ui.screens.breeding.BreedingHistoryScreen
import com.example.ui.screens.breeding.BreedingHubScreen
import com.example.ui.screens.breeding.CalvingEntryScreen
import com.example.ui.screens.breeding.CloseUpWatchlistScreen
import com.example.ui.screens.breeding.HeatEntryScreen
import com.example.ui.screens.breeding.PdTestEntryScreen
import com.example.ui.screens.breeding.PregnancyLossScreen
import com.example.ui.screens.dashboard.AllActivitiesScreen
import com.example.ui.screens.dashboard.ConflictCourtroomScreen
import com.example.ui.screens.dashboard.DashboardScreen
import com.example.ui.screens.dashboard.DismissedAlertsScreen
import com.example.ui.screens.dashboard.FarmCalendarScreen
import com.example.ui.screens.dashboard.GlobalSearchScreen
import com.example.ui.screens.finance.AddEditPolicyScreen
import com.example.ui.screens.finance.AddEditTransactionScreen
import com.example.ui.screens.finance.AllTransactionsScreen
import com.example.ui.screens.finance.AnimalRoiMatrixScreen
import com.example.ui.screens.finance.DebtsUdharScreen
import com.example.ui.screens.finance.FeedStockScreen
import com.example.ui.screens.finance.FinanceDashboardScreen
import com.example.ui.screens.finance.InsuranceClaimsScreen
import com.example.ui.screens.finance.InsuranceHubScreen
import com.example.ui.screens.finance.ManageCategoriesScreen
import com.example.ui.screens.health.BatchVaccinationCampScreen
import com.example.ui.screens.health.DehorningEntryScreen
import com.example.ui.screens.health.DewormingEntryScreen
import com.example.ui.screens.health.EvpKnowledgeBaseScreen
import com.example.ui.screens.health.HealthEpisodeScreen
import com.example.ui.screens.health.HealthHubScreen
import com.example.ui.screens.health.MedicineInventoryScreen
import com.example.ui.screens.health.QuarantineZoneScreen
import com.example.ui.screens.herd.AddEditAnimalScreen
import com.example.ui.screens.herd.AnimalProfileScreen
import com.example.ui.screens.herd.ArchivedHerdScreen
import com.example.ui.screens.herd.CustomGroupsScreen
import com.example.ui.screens.herd.HerdDirectoryScreen
import com.example.ui.screens.herd.LineageTreeScreen
import com.example.ui.screens.herd.RetagAnimalScreen
import com.example.ui.screens.herd.StatusChangeScreen
import com.example.ui.screens.milk.BiMonthlyMilkEntryScreen
import com.example.ui.screens.milk.CoopPdfImportReviewScreen
import com.example.ui.screens.milk.IndividualMilkCopilotScreen
import com.example.ui.screens.milk.MilkHubScreen
import com.example.ui.screens.milk.MilkSlipCameraOcrScreen
import com.example.ui.screens.onboarding.AuthOnboardingScreen
import com.example.ui.screens.onboarding.PinLockGateScreen
import com.example.ui.screens.onboarding.ProfileSetupScreen
import com.example.ui.screens.onboarding.QuickSetupScreen
import com.example.ui.screens.onboarding.SpotlightTutorialScreen
import com.example.ui.screens.onboarding.WelcomeOnboardingScreen
import com.example.ui.screens.reports_ai.AiChatScreen
import com.example.ui.screens.reports_ai.AiHistorySavedScreen
import com.example.ui.screens.reports_ai.OfflineHealthTreeScreen
import com.example.ui.screens.reports_ai.ReportViewerScreen
import com.example.ui.screens.reports_ai.ReportsHubScreen
import com.example.ui.screens.settings.AppLockSettingsScreen
import com.example.ui.screens.settings.BackupAndDriveScreen
import com.example.ui.screens.settings.DataHealthRapidFixScreen
import com.example.ui.screens.settings.DebugSandboxScreen
import com.example.ui.screens.settings.SettingsHomeScreen
import com.example.ui.screens.settings.SimpleInfoSettingsScreen
import com.example.ui.screens.settings.TrashRestoreScreen
import com.example.ui.screens.settings.TrustedDevicesScreen
import com.example.ui.screens.settings.ViewWhatAiSeesScreen
import com.example.ui.shell.DairyAdaptiveShell
import com.example.ui.viewmodel.DairySathiViewModel

@Composable
fun DairyAppRoot(
    vm: DairySathiViewModel,
    deepLinkRoute: DairyRoute? = null
) {
    val onboardingDone by vm.onboardingDone.collectAsState()
    val pinLocked by vm.pinLocked.collectAsState()

    if (onboardingDone == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (pinLocked) {
        PinLockGateScreen(vm = vm, onUnlocked = { })
        return
    }

    val navController = rememberNavController()
    val context = LocalContext.current
    val prefs by vm.userPrefs.collectAsState()
    val farmer by vm.farmerProfile.collectAsState()
    val pendingSync by vm.pendingSyncCount.collectAsState()
    val pendingUndo by vm.batchRollbackManager.pendingUndo.collectAsState()
    val syncMsg by vm.syncMessage.collectAsState()

    LaunchedEffect(syncMsg) {
        if (!syncMsg.isNullOrBlank()) {
            Toast.makeText(context, syncMsg, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(deepLinkRoute, onboardingDone) {
        if (onboardingDone == true && deepLinkRoute != null) {
            navController.navigate(deepLinkRoute)
        }
    }

    val startDest: DairyRoute = remember(onboardingDone) {
        if (onboardingDone == true) DairyRoute.DashboardRoute else DairyRoute.WelcomeRoute
    }

    val backStack by navController.currentBackStackEntryAsState()
    val dest = backStack?.destination

    val isOnboardingScreen = dest?.hasRoute(DairyRoute.WelcomeRoute::class) == true ||
        dest?.hasRoute(DairyRoute.AuthRoute::class) == true ||
        dest?.hasRoute(DairyRoute.ProfileSetupRoute::class) == true ||
        dest?.hasRoute(DairyRoute.QuickSetupRoute::class) == true ||
        dest?.hasRoute(DairyRoute.SpotlightRoute::class) == true ||
        dest?.hasRoute(DairyRoute.PinLockGateRoute::class) == true

    val isTopTab = dest?.hasRoute(DairyRoute.DashboardRoute::class) == true ||
        dest?.hasRoute(DairyRoute.HerdDirectoryRoute::class) == true ||
        dest?.hasRoute(DairyRoute.MilkHubRoute::class) == true ||
        dest?.hasRoute(DairyRoute.FinanceDashboardRoute::class) == true ||
        dest?.hasRoute(DairyRoute.AiChatRoute::class) == true

    val (screenTitle, activeRouteObj, breadcrumbs) = when {
        dest?.hasRoute(DairyRoute.HerdDirectoryRoute::class) == true -> Triple("Herd Directory", DairyRoute.HerdDirectoryRoute(), listOf("Home" to DairyRoute.DashboardRoute, "Herd" to null))
        dest?.hasRoute(DairyRoute.MilkHubRoute::class) == true -> Triple("Milk Ledger", DairyRoute.MilkHubRoute, listOf("Home" to DairyRoute.DashboardRoute, "Milk" to null))
        dest?.hasRoute(DairyRoute.FinanceDashboardRoute::class) == true -> Triple("Farm Finance", DairyRoute.FinanceDashboardRoute, listOf("Home" to DairyRoute.DashboardRoute, "Finance" to null))
        dest?.hasRoute(DairyRoute.AiChatRoute::class) == true -> Triple("Dairy Sathi AI", DairyRoute.AiChatRoute, listOf("Home" to DairyRoute.DashboardRoute, "Vet AI" to null))
        dest?.hasRoute(DairyRoute.ReportsHubRoute::class) == true -> Triple("PDF Reports", DairyRoute.ReportsHubRoute, listOf("Home" to DairyRoute.DashboardRoute, "Reports" to null))
        dest?.hasRoute(DairyRoute.SettingsHomeRoute::class) == true -> Triple("Settings", DairyRoute.SettingsHomeRoute, listOf("Home" to DairyRoute.DashboardRoute, "Settings" to null))
        else -> Triple("Dairy Sathi", DairyRoute.DashboardRoute, listOf("Home" to DairyRoute.DashboardRoute))
    }

    val navigateTo: (DairyRoute) -> Unit = { route ->
        if (route in setOf(DairyRoute.DashboardRoute, DairyRoute.HerdDirectoryRoute(), DairyRoute.MilkHubRoute, DairyRoute.FinanceDashboardRoute, DairyRoute.AiChatRoute)) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    val navGraphContent: @Composable (Modifier) -> Unit = { mod ->
        NavHost(navController = navController, startDestination = startDest, modifier = mod) {
            // Onboarding
            composable<DairyRoute.WelcomeRoute> { WelcomeOnboardingScreen(vm) { navController.navigate(DairyRoute.AuthRoute) } }
            composable<DairyRoute.AuthRoute> { AuthOnboardingScreen(vm) { navController.navigate(DairyRoute.ProfileSetupRoute) } }
            composable<DairyRoute.ProfileSetupRoute> { ProfileSetupScreen(vm) { navController.navigate(DairyRoute.QuickSetupRoute) } }
            composable<DairyRoute.QuickSetupRoute> {
                QuickSetupScreen(vm) {
                    navController.navigate(DairyRoute.SpotlightRoute) { popUpTo(DairyRoute.WelcomeRoute) { inclusive = true } }
                }
            }
            composable<DairyRoute.SpotlightRoute> {
                SpotlightTutorialScreen(vm) {
                    navController.navigate(DairyRoute.DashboardRoute) { popUpTo(DairyRoute.SpotlightRoute) { inclusive = true } }
                }
            }
            composable<DairyRoute.PinLockGateRoute> { PinLockGateScreen(vm) { navController.popBackStack() } }

            // Dashboard & Search
            composable<DairyRoute.DashboardRoute> { DashboardScreen(vm, navigateTo) }
            composable<DairyRoute.GlobalSearchRoute> { GlobalSearchScreen(vm, navigateTo) }
            composable<DairyRoute.AllActivitiesRoute> { AllActivitiesScreen(vm) }
            composable<DairyRoute.FarmCalendarRoute> { FarmCalendarScreen(vm, breedingFocus = false) }
            composable<DairyRoute.BreedingCalendarRoute> { FarmCalendarScreen(vm, breedingFocus = true) }
            composable<DairyRoute.ConflictCourtroomRoute> { ConflictCourtroomScreen(vm) }
            composable<DairyRoute.DismissedAlertsRoute> { DismissedAlertsScreen(vm) }

            // Herd
            composable<DairyRoute.HerdDirectoryRoute> { entry ->
                val args = entry.toRoute<DairyRoute.HerdDirectoryRoute>()
                HerdDirectoryScreen(vm, args.initialGroupId, navigateTo)
            }
            composable<DairyRoute.ArchivedHerdRoute> { ArchivedHerdScreen(vm) }
            composable<DairyRoute.AnimalProfileRoute> { entry ->
                val args = entry.toRoute<DairyRoute.AnimalProfileRoute>()
                AnimalProfileScreen(vm, args.animalId, navigateTo)
            }
            composable<DairyRoute.AddEditAnimalRoute> { entry ->
                val args = entry.toRoute<DairyRoute.AddEditAnimalRoute>()
                AddEditAnimalScreen(vm, args.animalId) { navController.popBackStack() }
            }
            composable<DairyRoute.LineageTreeRoute> { entry -> LineageTreeScreen(vm, entry.toRoute<DairyRoute.LineageTreeRoute>().animalId) }
            composable<DairyRoute.StatusChangeRoute> { entry -> StatusChangeScreen(vm, entry.toRoute<DairyRoute.StatusChangeRoute>().animalId) { navController.popBackStack() } }
            composable<DairyRoute.RetagAnimalRoute> { entry -> RetagAnimalScreen(vm, entry.toRoute<DairyRoute.RetagAnimalRoute>().animalId) { navController.popBackStack() } }
            composable<DairyRoute.CustomGroupsRoute> { CustomGroupsScreen(vm) }

            // Breeding
            composable<DairyRoute.BreedingHubRoute> { BreedingHubScreen(vm, navigateTo) }
            composable<DairyRoute.HeatEntryRoute> { entry -> HeatEntryScreen(vm, entry.toRoute<DairyRoute.HeatEntryRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.AiEntryRoute> { entry -> AiEntryScreen(vm, entry.toRoute<DairyRoute.AiEntryRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.PdTestEntryRoute> { entry -> PdTestEntryScreen(vm, entry.toRoute<DairyRoute.PdTestEntryRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.CalvingEntryRoute> { entry -> CalvingEntryScreen(vm, entry.toRoute<DairyRoute.CalvingEntryRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.BreedingHistoryRoute> { entry -> BreedingHistoryScreen(vm, entry.toRoute<DairyRoute.BreedingHistoryRoute>().animalId) }
            composable<DairyRoute.CloseUpWatchlistRoute> { CloseUpWatchlistScreen(vm) }
            composable<DairyRoute.PregnancyLossRoute> { entry -> PregnancyLossScreen(vm, entry.toRoute<DairyRoute.PregnancyLossRoute>().animalId, navigateTo) { navController.popBackStack() } }

            // Health
            composable<DairyRoute.HealthHubRoute> { HealthHubScreen(vm, navigateTo) }
            composable<DairyRoute.VaccinationEntryRoute> { entry -> BatchVaccinationCampScreen(vm, entry.toRoute<DairyRoute.VaccinationEntryRoute>().animalId) { navController.popBackStack() } }
            composable<DairyRoute.BatchVaccinationCampRoute> { BatchVaccinationCampScreen(vm, null) { navController.popBackStack() } }
            composable<DairyRoute.DewormingEntryRoute> { entry -> DewormingEntryScreen(vm, entry.toRoute<DairyRoute.DewormingEntryRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.DehorningEntryRoute> { entry -> DehorningEntryScreen(vm, entry.toRoute<DairyRoute.DehorningEntryRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.HealthEpisodeRoute> { entry -> HealthEpisodeScreen(vm, entry.toRoute<DairyRoute.HealthEpisodeRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.MedicineInventoryRoute> { MedicineInventoryScreen(vm) }
            composable<DairyRoute.QuarantineZoneRoute> { QuarantineZoneScreen(vm) }
            composable<DairyRoute.EvpKnowledgeBaseRoute> { EvpKnowledgeBaseScreen(vm) }

            // Milk
            composable<DairyRoute.MilkHubRoute> { MilkHubScreen(vm, navigateTo) }
            composable<DairyRoute.BiMonthlyMilkEntryRoute> { BiMonthlyMilkEntryScreen(vm) { navController.popBackStack() } }
            composable<DairyRoute.IndividualMilkCopilotRoute> { entry -> IndividualMilkCopilotScreen(vm, entry.toRoute<DairyRoute.IndividualMilkCopilotRoute>().animalId, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.MilkSlipCameraOcrRoute> { MilkSlipCameraOcrScreen(vm) { navController.popBackStack() } }
            composable<DairyRoute.CoopPdfImportReviewRoute> { CoopPdfImportReviewScreen(vm) { navController.popBackStack() } }

            // Finance & Insurance
            composable<DairyRoute.FinanceDashboardRoute> { FinanceDashboardScreen(vm, navigateTo) }
            composable<DairyRoute.AllTransactionsRoute> { AllTransactionsScreen(vm) }
            composable<DairyRoute.AddEditTransactionRoute> { entry -> AddEditTransactionScreen(vm, entry.toRoute<DairyRoute.AddEditTransactionRoute>().trackName) { navController.popBackStack() } }
            composable<DairyRoute.CategorySelectRoute> { ManageCategoriesScreen(vm) }
            composable<DairyRoute.ManageCategoriesRoute> { ManageCategoriesScreen(vm) }
            composable<DairyRoute.SelectCategoryIconRoute> { ManageCategoriesScreen(vm) }
            composable<DairyRoute.FeedStockRoute> { FeedStockScreen(vm) }
            composable<DairyRoute.DebtsUdharRoute> { DebtsUdharScreen(vm) }
            composable<DairyRoute.InsuranceHubRoute> { InsuranceHubScreen(vm, navigateTo) }
            composable<DairyRoute.AddEditPolicyRoute> { AddEditPolicyScreen(vm, navigateTo) { navController.popBackStack() } }
            composable<DairyRoute.InsuranceClaimsRoute> { InsuranceClaimsScreen(vm) }
            composable<DairyRoute.AnimalRoiMatrixRoute> { AnimalRoiMatrixScreen(vm) }

            // Reports & AI
            composable<DairyRoute.ReportsHubRoute> { ReportsHubScreen(vm, navigateTo) }
            composable<DairyRoute.ReportViewerRoute> { entry -> ReportViewerScreen(vm, entry.toRoute<DairyRoute.ReportViewerRoute>().reportId) }
            composable<DairyRoute.AiChatRoute> { AiChatScreen(vm, navigateTo) }
            composable<DairyRoute.AiHistorySavedRoute> { AiHistorySavedScreen(vm) }
            composable<DairyRoute.OfflineHealthTreeRoute> { OfflineHealthTreeScreen() }

            // Settings & System
            composable<DairyRoute.SettingsHomeRoute> { SettingsHomeScreen(vm, navigateTo) }
            composable<DairyRoute.FarmProfileEditRoute> { ProfileSetupScreen(vm) { navController.popBackStack() } }
            composable<DairyRoute.AlertPreferencesRoute> { SimpleInfoSettingsScreen("Alert & Quiet Hours (21:00–06:00)", "RED Veterinary & Calving Emergencies always notify immediately. Orange and Yellow reminders silently queue overnight.") }
            composable<DairyRoute.QuickActionsCustomizeRoute> { SimpleInfoSettingsScreen("12 Quick Actions Grid", "Long-press the orange + button on any screen for 1 second to launch Log Milk, Add Expense/Income, Heat, AI, PD, Calving, Sick Bay, Vax Camp, Slip OCR, Add Animal, or Gemini Vet AI.") }
            composable<DairyRoute.BackupAndDriveRoute> { BackupAndDriveScreen(vm) }
            composable<DairyRoute.TrustedDevicesRoute> { TrustedDevicesScreen(vm) }
            composable<DairyRoute.AppLockSettingsRoute> { AppLockSettingsScreen(vm) }
            composable<DairyRoute.TrashRestoreRoute> { TrashRestoreScreen(vm) }
            composable<DairyRoute.DataHealthRapidFixRoute> { DataHealthRapidFixScreen(vm) }
            composable<DairyRoute.ViewWhatAiSeesRoute> { ViewWhatAiSeesScreen(vm) }
            composable<DairyRoute.UserGuideRoute> { SimpleInfoSettingsScreen("Dairy Sathi Complete Guide", "1. Works 100% offline in Room SQLite.\n2. Sign in with Google anytime to cloud-sync.\n3. Long-press + for all 12 tools.\n4. Supports Track A Sold-First Milk, AMCS SMS, Co-op PDF import, 20 offline PDF reports, and ICAR/NDDB EVP + Gemini AI.") }
            composable<DairyRoute.DebugSandboxRoute> { DebugSandboxScreen(vm) }
        }
    }

    if (isOnboardingScreen) {
        navGraphContent(Modifier.fillMaxSize())
    } else {
        DairyAdaptiveShell(
            screenTitle = screenTitle,
            breadcrumbs = breadcrumbs,
            currentRoute = activeRouteObj,
            isTopLevelTab = isTopTab,
            enableAiBottomTab = prefs.enableAiBottomTab,
            pendingSyncCount = pendingSync,
            googleLinked = farmer?.googleLinked == true,
            pendingUndo = pendingUndo,
            onUndoBatch = { vm.batchRollbackManager.triggerUndo() },
            onNavigate = navigateTo,
            onBack = { navController.popBackStack() },
            onSyncClick = { vm.triggerManualSync() },
            onQuickFabAction = {
                val quickTarget = when {
                    dest?.hasRoute(DairyRoute.HerdDirectoryRoute::class) == true -> DairyRoute.AddEditAnimalRoute()
                    dest?.hasRoute(DairyRoute.MilkHubRoute::class) == true -> DairyRoute.BiMonthlyMilkEntryRoute()
                    dest?.hasRoute(DairyRoute.FinanceDashboardRoute::class) == true -> DairyRoute.AddEditTransactionRoute("EXPENSE")
                    else -> DairyRoute.BiMonthlyMilkEntryRoute()
                }
                navigateTo(quickTarget)
            }
        ) { innerPadding ->
            navGraphContent(Modifier.fillMaxSize().padding(innerPadding))
        }
    }
}
