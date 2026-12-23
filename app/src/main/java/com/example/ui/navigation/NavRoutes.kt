package com.example.ui.navigation

import android.content.Intent
import kotlinx.serialization.Serializable

sealed interface DairyRoute {
    // 1. Onboarding & Security (6)
    @Serializable data object WelcomeRoute : DairyRoute
    @Serializable data object AuthRoute : DairyRoute
    @Serializable data object ProfileSetupRoute : DairyRoute
    @Serializable data object QuickSetupRoute : DairyRoute
    @Serializable data object SpotlightRoute : DairyRoute
    @Serializable data object PinLockGateRoute : DairyRoute

    // 2. Dashboard, Feed, Conflicts & Search (7)
    @Serializable data object DashboardRoute : DairyRoute
    @Serializable data object GlobalSearchRoute : DairyRoute
    @Serializable data object AllActivitiesRoute : DairyRoute
    @Serializable data object FarmCalendarRoute : DairyRoute
    @Serializable data object BreedingCalendarRoute : DairyRoute
    @Serializable data object ConflictCourtroomRoute : DairyRoute
    @Serializable data object DismissedAlertsRoute : DairyRoute

    // 3. Herd Management (8)
    @Serializable data class HerdDirectoryRoute(val initialGroupId: String? = null) : DairyRoute
    @Serializable data object ArchivedHerdRoute : DairyRoute
    @Serializable data class AnimalProfileRoute(val animalId: String) : DairyRoute
    @Serializable data class AddEditAnimalRoute(val animalId: String? = null) : DairyRoute
    @Serializable data class LineageTreeRoute(val animalId: String) : DairyRoute
    @Serializable data class StatusChangeRoute(val animalId: String) : DairyRoute
    @Serializable data class RetagAnimalRoute(val animalId: String) : DairyRoute
    @Serializable data object CustomGroupsRoute : DairyRoute

    // 4. Breeding & Maternity (8)
    @Serializable data object BreedingHubRoute : DairyRoute
    @Serializable data class HeatEntryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data class AiEntryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data class PdTestEntryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data class CalvingEntryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data class BreedingHistoryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data object CloseUpWatchlistRoute : DairyRoute
    @Serializable data class PregnancyLossRoute(val animalId: String? = null) : DairyRoute

    // 5. Health, Vaccination, EVP & Biosecurity (9)
    @Serializable data object HealthHubRoute : DairyRoute
    @Serializable data class VaccinationEntryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data object BatchVaccinationCampRoute : DairyRoute
    @Serializable data class DewormingEntryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data class DehorningEntryRoute(val animalId: String? = null) : DairyRoute
    @Serializable data class HealthEpisodeRoute(val animalId: String? = null, val episodeId: String? = null) : DairyRoute
    @Serializable data object MedicineInventoryRoute : DairyRoute
    @Serializable data object QuarantineZoneRoute : DairyRoute
    @Serializable data object EvpKnowledgeBaseRoute : DairyRoute

    // 6. Milk Production & Co-op Ingestion (5)
    @Serializable data object MilkHubRoute : DairyRoute
    @Serializable data class BiMonthlyMilkEntryRoute(val editId: String? = null) : DairyRoute
    @Serializable data class IndividualMilkCopilotRoute(val animalId: String? = null) : DairyRoute
    @Serializable data object MilkSlipCameraOcrRoute : DairyRoute
    @Serializable data object CoopPdfImportReviewRoute : DairyRoute

    // 7. Financial & Feed & Insurance (12)
    @Serializable data object FinanceDashboardRoute : DairyRoute
    @Serializable data object AllTransactionsRoute : DairyRoute
    @Serializable data class AddEditTransactionRoute(val trackName: String = "EXPENSE", val txnId: String? = null) : DairyRoute
    @Serializable data class CategorySelectRoute(val trackName: String = "EXPENSE") : DairyRoute
    @Serializable data object ManageCategoriesRoute : DairyRoute
    @Serializable data class SelectCategoryIconRoute(val categoryId: String) : DairyRoute
    @Serializable data object FeedStockRoute : DairyRoute
    @Serializable data object DebtsUdharRoute : DairyRoute
    @Serializable data object InsuranceHubRoute : DairyRoute
    @Serializable data class AddEditPolicyRoute(val policyId: String? = null, val animalId: String? = null) : DairyRoute
    @Serializable data class InsuranceClaimsRoute(val policyId: String? = null) : DairyRoute
    @Serializable data object AnimalRoiMatrixRoute : DairyRoute

    // 8. Reports & AI Co-pilot (5)
    @Serializable data object ReportsHubRoute : DairyRoute
    @Serializable data class ReportViewerRoute(val reportId: Int) : DairyRoute
    @Serializable data object AiChatRoute : DairyRoute
    @Serializable data object AiHistorySavedRoute : DairyRoute
    @Serializable data object OfflineHealthTreeRoute : DairyRoute

    // 9. Settings & System Utilities (11)
    @Serializable data object SettingsHomeRoute : DairyRoute
    @Serializable data object FarmProfileEditRoute : DairyRoute
    @Serializable data object AlertPreferencesRoute : DairyRoute
    @Serializable data object QuickActionsCustomizeRoute : DairyRoute
    @Serializable data object BackupAndDriveRoute : DairyRoute
    @Serializable data object TrustedDevicesRoute : DairyRoute
    @Serializable data object AppLockSettingsRoute : DairyRoute
    @Serializable data object TrashRestoreRoute : DairyRoute
    @Serializable data object DataHealthRapidFixRoute : DairyRoute
    @Serializable data object ViewWhatAiSeesRoute : DairyRoute
    @Serializable data object UserGuideRoute : DairyRoute
    @Serializable data object DebugSandboxRoute : DairyRoute
}

fun parseDeepLinkRoute(intent: Intent?): DairyRoute? {
    val data = intent?.data ?: return null
    if (data.scheme != "dairysathi") return null
    return when (data.host?.lowercase()) {
        "milk" -> DairyRoute.MilkHubRoute
        "heat" -> DairyRoute.HeatEntryRoute()
        "health" -> DairyRoute.HealthEpisodeRoute()
        "expense" -> DairyRoute.AddEditTransactionRoute("EXPENSE")
        "ai" -> DairyRoute.AiChatRoute
        "herd" -> DairyRoute.HerdDirectoryRoute()
        "alerts" -> DairyRoute.DashboardRoute
        else -> null
    }
}
