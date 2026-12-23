package com.example.data.local.entities

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.Base62IdGenerator
import com.example.data.local.ClaimStatus
import com.example.data.local.InsuranceStatus
import com.example.data.local.MilkEntryMode
import com.example.data.local.MilkShift
import com.example.data.local.PaymentStatus
import com.example.data.local.SyncMetadata
import com.example.data.local.TransactionTrack
import com.example.data.local.WasteReason

// #19 ProductionRecords (Tier 1 Bi-Monthly & Tier 2 Individual Daily, Compound Index #22)
@Entity(
    tableName = "production_records",
    indices = [
        Index(value = ["farmerId", "entryMode", "periodStartDate"]),
        Index(value = ["farmerId", "animalId", "periodStartDate"])
    ]
)
data class ProductionRecordEntity(
    @PrimaryKey val productionId: String = Base62IdGenerator.newId("prd"),
    val farmerId: String,
    val entryMode: MilkEntryMode = MilkEntryMode.BI_MONTHLY,
    val animalId: String? = null, // null for Herd Bi-Monthly
    val shift: MilkShift = MilkShift.FULL_DAY,
    val periodStartDate: Long,
    val periodEndDate: Long,
    val totalLiters: Double,
    val soldLiters: Double,
    val calfLiters: Double = 0.0,
    val homeLiters: Double = 0.0,
    val wasteLiters: Double = 0.0,
    val wasteReason: WasteReason = WasteReason.NONE,
    val pricePerLiter: Double? = null,
    val totalRevenue: Double? = null,
    val fatPercent: Double? = null,
    val snfPercent: Double? = null,
    val isEstimate: Boolean = false,
    val entrySource: String = "MANUAL", // MANUAL, CAMERA_OCR, SMS, COOP_PDF, COPILOT
    val rawSmsPayload: String? = null,
    val linkedTransactionId: String? = null,
    val importBatchId: String? = null,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #20 MilkCoopLedger (Split-Can Co-op Statement Rows)
@Entity(
    tableName = "milk_coop_ledger",
    indices = [Index(value = ["farmerId", "importBatchId", "pourDateKey", "shift"])]
)
data class MilkCoopLedgerEntity(
    @PrimaryKey val ledgerRowId: String = Base62IdGenerator.newId("mcl"),
    val farmerId: String,
    val importBatchId: String,
    val pourDateKey: String, // YYYY-MM-DD
    val shift: MilkShift,
    val speciesLabel: String, // COW / BUFFALO
    val canIndex: Int = 1,
    val liters: Double,
    val fatPercent: Double,
    val snfPercent: Double,
    val ratePerLiter: Double,
    val amount: Double,
    val rowMathDelta: Double = 0.0,
    val requiresAttention: Boolean = false,
    val attentionReason: String? = null,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #21 MilkImportBatches (SHA-256 Deduplication)
@Entity(
    tableName = "milk_import_batches",
    indices = [Index(value = ["farmerId", "sha256Hash"], unique = true)]
)
data class MilkImportBatchEntity(
    @PrimaryKey val importBatchId: String = Base62IdGenerator.newId("mib"),
    val farmerId: String,
    val fileName: String,
    val sha256Hash: String,
    val coopName: String = "",
    val rowCount: Int,
    val totalLiters: Double,
    val totalAmount: Double,
    val importedAt: Long = System.currentTimeMillis(),
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #22 FeedStock
@Entity(
    tableName = "feed_stock",
    indices = [Index(value = ["farmerId", "category"])]
)
data class FeedStockEntity(
    @PrimaryKey val stockId: String = Base62IdGenerator.newId("fds"),
    val farmerId: String,
    val name: String,
    val category: String, // CONCENTRATE, GREEN_FODDER, DRY_FODDER, SILAGE, MINERALS, ANIONIC_SALT
    val quantityKg: Double,
    val lowStockThresholdKg: Double = 50.0,
    val unitPricePerKg: Double = 0.0,
    val isTransitionSalt: Boolean = false,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #23 DailyFeedLog
@Entity(
    tableName = "daily_feed_log",
    indices = [Index(value = ["farmerId", "loggedDate", "stockId"])]
)
data class DailyFeedLogEntity(
    @PrimaryKey val feedLogId: String = Base62IdGenerator.newId("fdl"),
    val farmerId: String,
    val stockId: String,
    val animalId: String? = null,
    val loggedDate: Long,
    val quantityKg: Double,
    val estimatedCost: Double = 0.0,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #24 FinancialCategories (Hybrid 2-Depth Tree)
@Entity(
    tableName = "financial_categories",
    indices = [Index(value = ["farmerId", "track", "parentId", "depth"])]
)
data class FinancialCategoryEntity(
    @PrimaryKey val categoryId: String,
    val farmerId: String,
    val track: TransactionTrack,
    val parentId: String? = null, // null = Level-1 Master Folder
    val depth: Int = 1, // 1 or 2
    val nameEn: String,
    val nameGu: String = "",
    val nameHi: String = "",
    val iconName: String = "Receipt",
    val isVirtualLeaf: Boolean = false,
    val isSystemDefault: Boolean = true,
    val usageCount: Int = 0,
    val bimonthlyCount: Int = 0,
    val lastUsedAt: Long = 0L,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #25 FinancialTransactions (24h Duplicate Index #23)
@Entity(
    tableName = "financial_transactions",
    indices = [
        Index(value = ["farmerId", "track", "transactionDate"]),
        Index(value = ["farmerId", "masterCategoryId", "amount", "transactionDate"]),
        Index(value = ["farmerId", "sourceRecordId"])
    ]
)
data class FinancialTransactionEntity(
    @PrimaryKey val transactionId: String = Base62IdGenerator.newId("txn"),
    val farmerId: String,
    val track: TransactionTrack,
    val paymentStatus: PaymentStatus = PaymentStatus.COMPLETED,
    val masterCategoryId: String,
    val leafCategoryId: String? = null,
    val amount: Double,
    val transactionDate: Long,
    val animalId: String? = null,
    val vendorOrParty: String? = null,
    val itemsJson: String = "[]",
    val isTransitionCost: Boolean = false,
    val transitionPhaseIndicator: String? = null, // PRE_CALVING, POST_CALVING
    val isAutoGenerated: Boolean = false,
    val sourceRecordId: String? = null,
    val sourceCollection: String? = null,
    val receiptPhotoPath: String? = null,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #26 Debts (Udhar & KCC Loans)
@Entity(
    tableName = "debts",
    indices = [Index(value = ["farmerId", "direction", "status", "dueDate"])]
)
data class DebtRecordEntity(
    @PrimaryKey val debtId: String = Base62IdGenerator.newId("dbt"),
    val farmerId: String,
    val direction: String, // PAYABLE, RECEIVABLE, KCC_LOAN
    val partyName: String,
    val partyPhone: String? = null,
    val principalAmount: Double,
    val remainingAmount: Double,
    val dueDate: Long,
    val status: String = "OPEN", // OPEN, PARTIAL, SETTLED
    val linkedTransactionId: String? = null,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #27 InsurancePolicies (INS v3.3.0 Indexes #13, #14)
@Entity(
    tableName = "insurance_policies",
    indices = [
        Index(value = ["farmerId", "animalId", "status"]),
        Index(value = ["farmerId", "endDate"])
    ]
)
data class InsurancePolicyEntity(
    @PrimaryKey val policyId: String = Base62IdGenerator.newId("pol"),
    val farmerId: String,
    val animalId: String,
    val earTagSnapshot: String,
    val policyNumber: String,
    val providerName: String,
    val isGovernmentScheme: Boolean = true,
    val coverageTypesJson: String = "[\"DEATH\",\"PERMANENT_DISABILITY\"]",
    val sumInsured: Long,
    val premiumAmount: Double,
    val startDate: Long,
    val endDate: Long,
    val status: InsuranceStatus = InsuranceStatus.ACTIVE,
    val policyPhotoPath: String? = null,
    val notes: String = "",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #28 InsuranceClaims (INS v3.3.0 Indexes #15, #16, #17)
@Entity(
    tableName = "insurance_claims",
    indices = [
        Index(value = ["farmerId", "policyId", "status"]),
        Index(value = ["farmerId", "animalId", "incidentDate"])
    ]
)
data class InsuranceClaimEntity(
    @PrimaryKey val claimId: String = Base62IdGenerator.newId("clm"),
    val farmerId: String,
    val policyId: String,
    val animalId: String,
    val claimType: String = "DEATH",
    val incidentDate: Long,
    val status: ClaimStatus = ClaimStatus.DRAFT,
    val claimAmountRequested: Long,
    val approvedAmount: Long? = null,
    val paidAmount: Long? = null,
    val ifscCode: String? = null,
    val bankAccountMasked: String? = null,
    val incidentNarrative: String = "",
    val evidencePhotoPathsJson: String = "[]",
    val vetCertificatePath: String? = null,
    val statusAuditJson: String = "[]",
    val linkedSettlementTxnId: String? = null,
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)
