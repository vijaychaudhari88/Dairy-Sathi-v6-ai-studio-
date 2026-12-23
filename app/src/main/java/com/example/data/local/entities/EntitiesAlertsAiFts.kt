package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.local.ActivityType
import com.example.data.local.AlertPriority
import com.example.data.local.AlertType
import com.example.data.local.Base62IdGenerator
import com.example.data.local.SyncMetadata

// #29 Alerts (Zero-Write Live Anchor, Compound Indexes #1, #2)
@Entity(
    tableName = "alerts",
    indices = [
        Index(value = ["farmerId", "isResolved", "dueDate"]),
        Index(value = ["farmerId", "animalId", "alertType"])
    ]
)
data class AlertEntity(
    @PrimaryKey val alertId: String = Base62IdGenerator.newId("alt"),
    val farmerId: String,
    val animalId: String? = null,
    val alertType: AlertType,
    val basePriority: AlertPriority,
    val title: String,
    val description: String,
    val dueDate: Long,
    val snoozeUntil: Long? = null,
    val isResolved: Boolean = false,
    val resolvedAt: Long? = null,
    val isDismissed: Boolean = false,
    val dismissedReason: String? = null,
    val actionRoute: String = "",
    val metadataJson: String = "{}",
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #30 DismissedAlertsArchive (1-Year Retention)
@Entity(
    tableName = "dismissed_alerts_archive",
    indices = [Index(value = ["farmerId", "expiresAt"])]
)
data class DismissedAlertArchiveEntity(
    @PrimaryKey val archiveId: String = Base62IdGenerator.newId("dal"),
    val farmerId: String,
    val originalAlertId: String,
    val animalId: String? = null,
    val alertType: AlertType,
    val title: String,
    val reason: String,
    val notes: String = "",
    val originalAlertJson: String,
    val dismissedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 365L * 86_400_000L,
    val isMockData: Boolean = false
)

// #31 Activities (Exhaustive 18 ActivityType Ledger, Index #3)
@Entity(
    tableName = "activities",
    indices = [
        Index(value = ["farmerId", "occurredAt"]),
        Index(value = ["farmerId", "animalId", "occurredAt"])
    ]
)
data class ActivityEntity(
    @PrimaryKey val activityId: String = Base62IdGenerator.newId("act"),
    val farmerId: String,
    val animalId: String? = null,
    val activityType: ActivityType,
    val title: String,
    val subtitle: String = "",
    val entrySource: String = "MANUAL", // MANUAL, VOICE, AI, AUTO_GENERATED
    val relatedRecordId: String? = null,
    val occurredAt: Long = System.currentTimeMillis(),
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// #39 QueryCache (50 MB LRU Cache, Compound Indexes #11, #12)
@Entity(
    tableName = "query_cache",
    indices = [
        Index(value = ["tag", "expiresAt"]),
        Index(value = ["expiresAt", "lastAccessedAt"])
    ]
)
data class QueryCacheEntity(
    @PrimaryKey val cacheKey: String,
    val tag: String,
    val payloadJson: String,
    val byteSize: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val lastAccessedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long
)

// #40 DeferredAiRequests (Overnight 2-4 AM Batch Queue)
@Entity(
    tableName = "deferred_ai_requests",
    indices = [Index(value = ["farmerId", "status", "priority", "createdAt"])]
)
data class DeferredAiRequestEntity(
    @PrimaryKey val requestId: String = Base62IdGenerator.newId("dai"),
    val farmerId: String,
    val promptType: String,
    val promptPayload: String,
    val targetCacheKey: String,
    val priority: Int = 3,
    val status: String = "QUEUED", // QUEUED, COMPLETED, FAILED
    val resultSummary: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
)

// #41 EvpProtocolsCache (Bundled ICAR/NDDB EVP Handbook)
@Entity(tableName = "evp_protocols_cache")
data class EvpProtocolEntity(
    @PrimaryKey val evpId: String,
    val conditionKey: String,
    val titleEn: String,
    val titleGu: String,
    val titleHi: String,
    val keywords: String,
    val ingredients: String,
    val preparation: String,
    val adultDose: String,
    val calfDose: String,
    val icarValidated: Boolean = true,
    val milkWithdrawalDays: Int = 0,
    val contraindications: String
)

// #42 AiHealthAuditLogs (2-Year Immutable Clinical Safety Log)
@Entity(
    tableName = "ai_health_audit_logs",
    indices = [Index(value = ["farmerId", "queriedAt"])]
)
data class AiHealthAuditLogEntity(
    @PrimaryKey val auditId: String = Base62IdGenerator.newId("aia"),
    val farmerId: String,
    val animalId: String? = null,
    val queryPrompt: String,
    val sanitizedResponse: String,
    val modelUsed: String,
    val emergencyRedCordTriggered: Boolean = false,
    val mathCorrectionsApplied: Int = 0,
    val disclaimerVersion: String = "v1.0",
    val queriedAt: Long = System.currentTimeMillis(),
    val isMockData: Boolean = false,
    @Embedded val sync: SyncMetadata = SyncMetadata()
)

// FTS Virtual Table #1: Animals Cross-Script Phonetic Search
@Fts4(contentEntity = AnimalEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "animals_fts")
data class AnimalFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int = 0,
    val name: String,
    val earTag: String,
    val previousTagsJson: String,
    val breed: String,
    val phoneticTokens: String,
    val notes: String
)

// FTS Virtual Table #2: EVP Veterinary Protocols Search
@Fts4(contentEntity = EvpProtocolEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "evp_protocols_fts")
data class EvpProtocolFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int = 0,
    val titleEn: String,
    val titleGu: String,
    val titleHi: String,
    val keywords: String,
    val ingredients: String,
    val conditionKey: String
)
