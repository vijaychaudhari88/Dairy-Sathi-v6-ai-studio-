package com.example.data.local.entities

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.Base62IdGenerator
import com.example.data.local.MilkEntryMode
import com.example.data.local.Species
import com.example.data.local.SyncMetadata
import com.example.ui.theme.ThemeMode

// #1 Farmers (Owner & Farm Profile)
@Entity(tableName = "farmers")
data class FarmerEntity(
    @PrimaryKey val farmerId: String = "local_default_farmer",
    val ownerName: String = "",
    val farmName: String = "My Dairy Farm",
    val coopName: String? = null,
    val district: String? = null,
    val taluka: String? = null,
    val state: String = "Gujarat",
    val primarySpecies: Species = Species.COW,
    val initialHerdSize: Int = 0,
    val customGroupsJson: String = "[]",
    val googleEmail: String? = null,
    val googleLinked: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #2 UserPreferences
@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val farmerId: String = "local_default_farmer",
    val languageCode: String = "en",
    val themeMode: ThemeMode = ThemeMode.AUTO_TIME,
    val allowIndoorDynamicColor: Boolean = false,
    val enableAiBottomTab: Boolean = false,
    val milkEntryDefaultMethod: String = "MANUAL",
    val defaultMilkMode: MilkEntryMode = MilkEntryMode.BI_MONTHLY,
    val enableIndividualMilkMode: Boolean = false,
    val showCloseUpDailyBunkOptIn: Boolean = false,
    val pinLockEnabled: Boolean = false,
    val pinLockScopesJson: String = "[\"APP_LAUNCH\",\"FINANCE\",\"BANK_REVEAL\",\"DELETE\",\"RESET\"]",
    val pinAutoLockTimeoutMs: Long = 60_000L,
    val biometricEnabled: Boolean = false,
    val privacyMaskAmounts: Boolean = false,
    val financialAiConsent: Boolean = false,
    val healthAiConsent: Boolean = false,
    val quickActionsOrderJson: String = "[]",
    val driveBackupEnabled: Boolean = false,
    val driveWifiOnly: Boolean = true,
    val aiThreadRetentionDays: Int = 60,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #3 TrustedDevices (SUMD 90-day session registry)
@Entity(
    tableName = "trusted_devices",
    indices = [Index(value = ["farmerId", "revoked"])]
)
data class TrustedDeviceEntity(
    @PrimaryKey val deviceId: String = Base62IdGenerator.newId("dev"),
    val farmerId: String,
    val deviceName: String,
    val platformModel: String,
    val lastActiveAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 90L * 86_400_000L,
    val revoked: Boolean = false,
    val isCurrentDevice: Boolean = true,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #4 AppMetadata
@Entity(tableName = "app_metadata")
data class AppMetadataEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long = System.currentTimeMillis()
)

// #32 SecurityAuditLogs
@Entity(
    tableName = "security_audit_logs",
    indices = [Index(value = ["farmerId", "eventType", "occurredAt"])]
)
data class SecurityAuditLogEntity(
    @PrimaryKey val logId: String = Base62IdGenerator.newId("sec"),
    val farmerId: String,
    val eventType: String,
    val details: String,
    val deviceId: String = "local_device",
    val occurredAt: Long = System.currentTimeMillis()
)

// #33 SyncQueue (4-Tier Priority FIFO)
@Entity(
    tableName = "sync_queue",
    indices = [Index(value = ["priority", "enqueuedAt"])]
)
data class SyncQueueEntity(
    @PrimaryKey val queueId: String = Base62IdGenerator.newId("sq"),
    val farmerId: String,
    val collectionName: String,
    val docId: String,
    val operation: String, // UPSERT, DELETE
    val priority: Int, // 1=CriticalHealth/PLM, 2=Breeding/CloseUp, 3=Milk/Finance/Vax/Ins, 4=Prefs
    val payloadJson: String,
    val attempts: Int = 0,
    val nextRetryAt: Long = 0L,
    val lastError: String? = null,
    val enqueuedAt: Long = System.currentTimeMillis()
)

// #34 SyncConflicts (Multi-Device Conflict Courtroom)
@Entity(
    tableName = "sync_conflicts",
    indices = [Index(value = ["farmerId", "resolutionStatus", "detectedAt"])]
)
data class SyncConflictEntity(
    @PrimaryKey val conflictId: String = Base62IdGenerator.newId("cnf"),
    val farmerId: String,
    val collectionName: String,
    val docId: String,
    val animalId: String? = null,
    val fieldName: String,
    val localValueJson: String,
    val remoteValueJson: String,
    val localDeviceName: String,
    val remoteDeviceName: String,
    val detectedAt: Long = System.currentTimeMillis(),
    val day7LockAt: Long = System.currentTimeMillis() + 7L * 86_400_000L,
    val day30AutoResolveAt: Long = System.currentTimeMillis() + 30L * 86_400_000L,
    val resolutionStatus: String = "PENDING", // PENDING, LOCKED_DAY_7, RESOLVED_MINE, RESOLVED_THEIRS, MERGED, AUTO_RESOLVED_DAY_30
    val resolvedAt: Long? = null
)

// #35 DeletionMetadata (30-Day Recursive Soft Delete)
@Entity(
    tableName = "deletion_metadata",
    indices = [Index(value = ["farmerId", "purgeEligibleAt"])]
)
data class DeletionMetadataEntity(
    @PrimaryKey val deletionId: String = Base62IdGenerator.newId("del"),
    val farmerId: String,
    val rootTable: String,
    val rootId: String,
    val rootDisplayLabel: String,
    val childRefsJson: String = "[]",
    val preDeleteSnapshotPath: String? = null,
    val deletedAt: Long = System.currentTimeMillis(),
    val purgeEligibleAt: Long = System.currentTimeMillis() + 30L * 86_400_000L,
    val restoredAt: Long? = null
)

// #36 FormDrafts (7-Day Auto-Save TTL)
@Entity(
    tableName = "form_drafts",
    indices = [Index(value = ["farmerId", "formRouteKey", "updatedAt"])]
)
data class FormDraftEntity(
    @PrimaryKey val draftId: String,
    val farmerId: String,
    val formRouteKey: String,
    val animalId: String? = null,
    val draftPayloadJson: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 7L * 86_400_000L
)

// #37 IncompleteRecords
@Entity(
    tableName = "incomplete_records",
    indices = [Index(value = ["farmerId", "resolved"])]
)
data class IncompleteRecordEntity(
    @PrimaryKey val recordId: String = Base62IdGenerator.newId("inc"),
    val farmerId: String,
    val sourceTable: String,
    val sourceId: String,
    val animalId: String? = null,
    val missingFieldsLabel: String,
    val severity: String = "LOW",
    val resolved: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

// #38 DataIntegrityLog
@Entity(
    tableName = "data_integrity_log",
    indices = [Index(value = ["farmerId", "auditedAt"])]
)
data class DataIntegrityLogEntity(
    @PrimaryKey val auditId: String = Base62IdGenerator.newId("aud"),
    val farmerId: String,
    val checkNumber: Int,
    val checkName: String,
    val issueCount: Int,
    val autoFixedCount: Int,
    val summary: String,
    val auditedAt: Long = System.currentTimeMillis()
)
