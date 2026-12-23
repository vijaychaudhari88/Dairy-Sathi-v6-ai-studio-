# Volume 02 — Phases 06 to 10: Room Schema v4.3, Credential Auth, Offline Sync & 4-Layer Backups

**Phase Coverage:** Phases `06` – `10` (`25` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/03_data_architecture_schema_and_sync.md`, `01_executive_prd §4–5`, `04 §4`, `10 §2–3,§5` (`CF-02`, `CF-03`, `CF-05`, `CF-06`, `CF-13`, `CF-15`, `CF-17`, `CF-18`)  
**Target Outcome:** Complete local-first persistence layer on Room SQLite (`42` `@Entity` tables + `2` `@Fts5` virtual tables + exact `24` compound indexes), Base62 Auto-ID generator, 50 MB QueryCache, 30-day recursive soft deletes, optional Google Sign-In via Credential Manager + PBKDF2 5-scope PIN/Biometrics, Priority FIFO Firestore sync + verbatim `firestore.rules` + Conflict Courtroom, and 4-layer backups (`MediaStore` Downloads, `dairy_sathi_backup_pre_v4.3.0.json`, 500 MB LRU Vault, Google Drive BYOS).

---

## Phase 06 — Unified Room Schema v4.3 (`42` Entities + `2` FTS5 + `24` Indexes)

- **Phase Dependency Gate:** Phase 03 & Phase 04 completed.
- **Resolved Conflicts:** `CF-17` (Rely on Android FBE + Keystore instead of `6–8 MB` SQLCipher binaries), `CF-HD05` (`CustomGroupEntity` + synced `customGroupsJson`), `CF-M06` (`MilkCoopLedgerEntity` #20 + `MilkImportBatchEntity` #21 included cleanly).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the full Unified Android Schema v4.3 inside `DairySathiDatabase` with WAL journaling enabled, Base62 offline Push-ID generation, all **42 `@Entity` classes**, **2 `@Fts5` virtual tables**, all **24 exact compound `@Index` definitions**, and cross-script Latin/Gujarati/Hindi phonetic indexing + Levenshtein `<= 1` typo fallback.
- **Exit Gate:** `DairySathiDatabase` compiles with KSP cleanly; Room schema export (`schemaVersion = 1`, exportSchema JSON) verifies zero duplicate column/index warnings; all 24 compound indexes exist in `PRAGMA index_list`; `< 50ms` `@Fts5` prefix + typo search passes on `1,000+` test animal records.

### Engineering & Data Contracts
- **Base62 Offline Auto-ID (`Base62IdGenerator`):** `20` chars = `8` chars monotonic ms timestamp + `12` chars `SecureRandom` 72-bit entropy (`[0-9A-Za-z]{20}`).
- **Embedded `@Embedded val syncMeta: SyncMetadata`:** `createdAt`, `updatedAt`, `userRecordedAt`, `userTimezoneId`, `serverNormalizedAt`, `timestampConfidence` (`VERIFIED_NTP`/`ESTIMATED_OFFSET`/`CLOCK_DRIFT_WARNING`), `firebaseSynced`, `syncStatus` (`SYNCED`/`PENDING`/`CONFLICT`/`BLOCKED_DAY_7`/`EXCLUDED`), `deviceLastModified`, `isDeleted`, `deletedAt?`, `schemaVersion = "4.3.0"`. Plus top-level `isMockData: Boolean = false` and `farmerId: String`.
- **Complete 42-Entity Partition & Key Entity Columns (`Ch 03 §2`):**
  - *Identity (1–4):* `FarmerEntity` (`farmerId PK`, `fullName`, `farmName`, `village`, `taluka`, `district`, `state`, `coopName`, `coopMemberId`, `preferredLanguage`, `financialAiConsent`, `vetPhone`, `techPhone`), `UserPreferencesEntity`, `TrustedDeviceEntity`, `AppMetadataEntity` (`lastIntegrityAuditAt`, `lastAutoArchiveAt`, `lastBackupAt`).
  - *Herd (5–6):* `AnimalEntity` (`animalId PK`, `farmerId`, `name`, `tagNumber?`, `previousTagsJson`, `rfidHex?`, `species`, `gender`, `breed`, `dateOfBirth`, `dobSource`, `dobConfidence`, `ageGroup`, `lactationNumber`, `totalCalvings`, `productionStage`, `isPregnantConfirmed`, `expectedCalvingDate?`, `lastCalvingDate?`, `lastHeatDate?`, `nextExpectedHeatDate?`, `consecutiveAiFailures`, `lifetimePregnancyLossCount`, `repeatBreederFlag`, `transitionDietStartedAt?`, `quarantineFlag`, `activeMilkSafeDate?`, `withdrawalSource?`, `groupAssignment?`, `status`, `purchaseGraceUntil?`, `motherId?`, `sireId?`, `photosJson`, `primaryPhotoIndex`), `CustomGroupEntity`.
  - *Breeding/Close-Up/PLM (7–12):* `HeatRecordEntity`, `AiRecordEntity` (`aiId PK`, `animalId FK`, `aiDate`, `semenType`, `bullId`, `batchNumber`, `technicianName`, `pdTestResult`, `pdResultMethod`, `outcome`, `isSplitInsemination`, `splitPartnerAiId?`, `isExternal`, `isGrandfathered`), `PregnancyTestEntity`, `CalvingRecordEntity` (`calvingId PK`, `damAnimalId`, `calvingDate`, `outcome`, `calfDetailsJson`, `colostrumFed`, `calvingEase`, `placentaExpelled`), `TransitionLogEntity`, `PregnancyLossEntity` (`lossId PK`, `farmId`, `animalId`, `linkedAiId?`, `lossDate`, `lossType`, `gestationalAgeDays`, `isTwinPregnancy`, `survivingTwinConfirmed`, `prolapseType`, `brucellosisScreenStatus`, `retainedPlacentaResolvedDate?`, `therapeuticallyInduced`, `statusHistoryJson`).
  - *Health & Biosecurity (13–18):* `VaccinationEntity`, `DewormingEntity`, `DehorningEntity`, `HealthEpisodeEntity` (`episodeId PK`, `animalId`, `conditionName`, `onsetDate`, `severity`, `primaryTreatmentType`, `outcome`, `totalEpisodeCost`, `activeWithdrawalUntil`), `TreatmentRecordEntity` (`treatmentId PK`, `episodeId`, `treatmentDate`, `medicationName`, `inventoryItemId?`, `dosageQuantity`, `milkWithdrawalDays`, `milkWithdrawalUntil`, `isCloseUpAnomaly`, `prolapseType`, `visitOrMedicineCost`), `MedicineInventoryEntity`.
  - *Milk, Feed, Finance, Debts & Insurance (19–28):* `ProductionRecordEntity` (`productionId PK`, `farmerId`, `animalId?`, `recordTrack`, `pourDate`, `periodStart`, `periodEnd`, `shiftType`, `soldLiters`, `calfConsumptionLiters`, `homeConsumptionLiters`, `wasteSpoilageLiters`, `wasteReason?`, `totalProducedLiters`, `pricePerLiter?`, `fatPercentage?`, `snfPercentage?`, `isSystemHydrated`, `rawSmsPayload?`, `batchId?`), `MilkCoopLedgerEntity` (`ledgerId PK`, `farmerId`, `batchId`, `pourDate`, `shiftType`, `speciesCode`, `canIndex`, `liters`, `fat`, `snf`, `rate`, `amount`, `statusFlag`), `MilkImportBatchEntity` (`batchId PK`, `farmerId`, `fileName`, `fileSha256`, `totalLiters`, `totalAmount`, `importedAt`), `FeedStockEntity`, `DailyFeedLogEntity`, `FinancialCategoryEntity` (`categoryId PK`, `farmerId`, `parentId?`, `nodeLevel`, `type`, `nameEn`, `nameGu`, `nameHi`, `phoneticTokens`, `usageCountCycle`, `usageCountTotal`, `isVirtualLeaf`, `isSystemDefault`), `TransactionEntity` (`txId PK`, `farmerId`, `type`, `categoryId`, `amount`, `transactionDate`, `paymentStatus`, `paymentMethod?`, `animalId?`, `counterpartyName?`, `itemsJson`, `receiptPhotosJson`, `isAutoGenerated`, `linkedRecordId?`, `linkedRecordType?`, `linkedProductionId?`, `isTransitionCost`), `DebtRecordEntity` (`debtId PK`, `farmerId`, `direction`, `counterpartyName`, `counterpartyPhone?`, `principalAmount`, `paidAmount`, `interestRateAnnual?`, `originationDate`, `dueDate?`, `status`), `InsurancePolicyEntity` (`policyId PK`, `farmId`, `animalId`, `earTagSnapshot`, `schemeType`, `insurerName`, `coveragesJson`, `sumInsuredAmount`, `policyStartDate`, `policyEndDate`, `premiumFrequency`, `premiumAmount`, `nextPremiumDueDate?`, `status`), `InsuranceClaimEntity` (`claimId PK`, `farmId`, `policyId`, `animalId`, `claimNumber`, `incidentDate`, `claimReason`, `linkedDeceasedRecordId?`, `claimAmountRequested`, `claimAmountApproved?`, `claimAmountReceived?`, `settlementDate?`, `bankIfsc`, `bankAccountMasked`, `adjusterName?`, `adjusterContact?`, `followUpDate?`, `postMortemPhotoRef?`, `status`, `statusHistoryJson`).
  - *Alerts, Audit, Sync, Drafts, Cache & AI (29–42):* `AlertEntity` (`alertId PK`, `farmerId`, `animalId?`, `linkedAiId?`, `alertType`, `dueDate`, `basePriority`, `dismissible`, `dismissed`, `phase1Dismissed`, `snoozed`, `snoozeUntil?`, `costEstimate`), `DismissedAlertArchiveEntity`, `ActivityEntity`, `SecurityAuditLogEntity`, `SyncQueueEntity`, `SyncConflictEntity`, `DeletionMetadataEntity`, `FormDraftEntity`, `IncompleteRecordEntity`, `DataIntegrityLogEntity`, `QueryCacheEntity`, `DeferredAiRequestEntity`, `EvpProtocolEntity`, `AiHealthAuditLogEntity`.
- **Exact 24 Compound `@Index` Matrix (`Ch 03 §3.1`):**
  - *Base (`1–12`):* (1) `animals[farmerId, status, species]`, (2) `animals[farmerId, tagNumber] (Unique partial WHERE tagNumber IS NOT NULL)`, (3) `animals[farmerId, nextExpectedHeatDate]`, (4) `heat_records[animalId, heatDate]`, (5) `ai_records[animalId, aiDate, pdTestResult]`, (6) `vaccinations[farmerId, vaccinationDate, nextDueDate]`, (7) `health_episodes[animalId, outcome, onsetDate DESC]`, (8) `production_records[farmerId, pourDate, shiftType]`, (9) `financial_transactions[farmerId, transactionDate, type]`, (10) `alerts[farmerId, dismissed, dueDate]`, (11) `query_cache[farmerId, queryKey]`, (12) `sync_queue[status, priority, enqueuedAt]`.
  - *Insurance (`13–17`):* (13) `insurance_policies[farmId, animalId, status]`, (14) `insurance_policies[farmId, status, policyEndDate]`, (15) `insurance_policies[farmId, status, nextPremiumDueDate]`, (16) `insurance_claims[farmId, policyId, status]`, (17) `insurance_claims[farmId, status, updatedAt DESC]`.
  - *PLM (`18–21`):* (18) `pregnancy_losses[farmId, animalId, lossDate DESC]`, (19) `pregnancy_losses[farmId, lossDate, lossType]`, (20) `pregnancy_losses[farmId, animalId, retainedPlacentaResolvedDate]`, (21) `pregnancy_losses[farmId, brucellosisScreenStatus]`.
  - *Milk PDF, Finance & Close-Up (`22–24`):* (22) `milk_coop_ledger[farmerId, pourDate, shiftType, canIndex]`, (23) `financial_transactions[farmerId, categoryId, amount, transactionDate]`, (24) `transition_logs[animalId, logDate DESC]`.
- **Virtual FTS5 Tables (`2`) + In-Memory Typo Guard:**
  - `animals_fts` (syncing `animalId`, `farmerId`, `tagNumber`, `previousTagsJson`, `name`, `breed`, `groupAssignment`, `phoneticTokens`) and `evp_protocols_fts` (English + Gujarati + Hindi + ingredient tokens).
  - If `@Fts5` prefix search yields `0` hits on Herd queries, run fast in-memory **`Levenshtein <= 1`** sweep across cached active herd names/tags (`"Ganag"` -> `"Ganga"`).
  - **Important Room `2.7.0` Technical Guard:** If Room KSP flags `@Fts5` vs `@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)` on minSdk 24 targets, inspect KSP compilation carefully; use SQLite FTS4/FTS5 backed by Room `contentEntity` or manual DAO transaction triggers per `Ch 03 §3.2` without breaking API 24 compatibility.

### 5 Micro-Steps
1. **Step 6.1 — Implement `Base62IdGenerator`, `SyncMetadata`, Enums & Room `TypeConverters`:**
   - Write `@TypeConverter` functions for `LocalDate`, `Instant`, `BigDecimal` (stored as scaled integer strings / micro-units to avoid IEEE-754 drift), and `List<String>` / structured JSON payloads via `kotlinx.serialization`.
2. **Step 6.2 — Define Core, Herd & Breeding/PLM Entities (`#1`–`#12`) + Indexes `1–5, 18–21, 24`:**
   - Author `@Entity` definitions matching exact field sets from `Ch 03 §2.1–2.3`, declaring partial unique `[farmerId, tagNumber]` (`WHERE tagNumber IS NOT NULL`) and compound indexes `1–5`, `18–21`, and `24`.
3. **Step 6.3 — Define Health, Milk PDF, Feed, Finance, Debts & Insurance Entities (`#13`–`#28`) + Indexes `6–9, 13–17, 22–23`:**
   - Author `@Entity` classes `#13`–`#28` matching `Ch 03 §2.4–2.5` with exact compound indexes `6–9`, `13–17`, and `22–23`.
4. **Step 6.4 — Define Alerts, Audit, Sync, Drafts, Cache & AI Entities (`#29`–`#42`) + Indexes `10–12`:**
   - Implement `#29`–`#42` with `QueryCache` expiry & lookup indexes and PLM/Security/AI audit tables.
5. **Step 6.5 — Configure `@Fts` Virtual Tables, Phonetic Transliterator (`Levenshtein <= 1` Fallback) & `DairySathiDatabase`:**
   - Implement `IndicPhoneticTokenizer` stripping diacritics/hyphens and emitting cross-script variants (`"ગંગા"` / `"गंगा"` -> `"ganga"`, `"gj101"`, `"gj 101"`, `"101"`, `"kapas"`), plus `Levenshtein <= 1` zero-hit typo fallback.
   - Register all `42` entities + `2` FTS tables in `@Database(version = 1, exportSchema = true)` with `JournalMode.WRITE_AHEAD_LOGGING` and DAO interfaces.

### Verification Matrix
- **Unit & In-Memory Room Test (`SchemaV43DatabaseTest`):** Instantiate `Room.inMemoryDatabaseBuilder`, assert all 42 tables + 2 FTS tables + **all 24 indexes** exist via `PRAGMA index_list`, benchmark FTS prefix match + `"Ganag"` Levenshtein fallback across 1,000 synthetic rows at `< 50ms`, and verify `Base62IdGenerator` generates 10,000 strictly sorted unique 20-char IDs.

---

## Phase 07 — QueryCache, 30-Day Recursive Soft Delete, 18-Type Activity & Drafts

- **Phase Dependency Gate:** Phase 06 completed.
- **Resolved Conflicts:** `CF-HD04` (30-day recursive soft-delete replacing irreversible immediate delete).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the reactive caching layer (`50 MB` LRU), 30-day cascading tombstone/restore infrastructure (`DeletionMetadataEntity` with orphan-proof pre-purge guard), immutable 18-type audit logger (`ActivityEntity`) + `SecurityAuditLogDao` + `DataIntegrityLogDao`, `1000ms` auto-saving form drafts (`30s` flush / `7d` TTL), non-punitive `IncompleteRecordDao`, and forward Room migration harness.
- **Exit Gate:** Soft-deleting a parent animal hides all children atomically and restores all children intact on undo; `QueryCache` evicts oldest entries cleanly above `50 MB`; all 18 activity enums persist and query by `farmerId + occurredAt DESC`; `0` values are never misclassified as missing in `incomplete_records`.

### Engineering & Data Contracts
- **`QueryCacheManager` (`50 MB` Cap + Tiered TTL Matrix `Ch 03 §4.3`):**
  - Partitions & TTLs: `ALERTS_ACTIVE` / `ACTIVITIES_RECENT` (`2m`), `DASHBOARD_STATS` / `SEARCH_CACHE` (`5m`), `ANIMAL_LIST` (`10m`), `PRODUCTION_CURVE` (`30m`), `FINANCE_REPORT` (`1h`), `HEALTH_SCORE` (`24h`), `AI_PATTERNS` (`14d` Breeding / `72h` Health / `7d` Finance in Ch 09).
  - Tag-based invalidation: DAO write hooks emit invalidation keys (`"animal_write"` -> clears `DASHBOARD_STATS`, `ANIMAL_LIST`, `BREEDING_SUMMARY`).
- **`ActivityEntity` & `ActivityType` Enum (`1..18` Exact Spec Match `Ch 03 §2.6`):**
  - Fields: `activityId PK`, `farmerId`, `animalId?`, `activityType` (`1..18`), `title`, `subtitle`, `entryMethod` (`MANUAL`, `QUICK`, `OCR`, `SMS`, `PDF`, `AI_VOICE`, `AUTO`), `isAutoGenerated`, `linkedRecordId?`, `linkedRecordType?`, `occurredAt`.
  - Enums: `ANIMAL_ADDED`, `HEAT_RECORDED`, `AI_INSEMINATION_ADDED`, `PD_TEST_UPDATED`, `CALVING_RECORDED`, `VACCINATION_GIVEN`, `DEWORMING_GIVEN`, `DEHORNING_PERFORMED`, `HEALTH_RECORD_ADDED`, `ANIMAL_STATUS_CHANGED`, `MILK_RECORDED`, `FINANCIAL_TRANSACTION`, `ALERT_INTERACTION`, `INSURANCE_POLICY_ADDED`, `INSURANCE_CLAIM_FILED`, `INSURANCE_CLAIM_UPDATED`, `PREGNANCY_LOSS_RECORDED`, `LAB_RESULTS_UPDATED`.
- **`DeletionMetadataEntity` Cascade:** Stores `rootTable`, `rootId`, `childRefsJson` (`List<EntityRef>`), `deletedAt`, `purgeEligibleAt = deletedAt + 30d`, `preDeleteBackupPath`. Hard purge verifies every child ref is older than 30d and not restored (`orphan-proof check`).
- **Non-Punitive `IncompleteRecordDao` (`Ch 03 §5.3`):** Tracks Quick-Entry omitted optional fields (`fieldKey` nullable/missing); **`0` or `0.0` numeric entries are strictly preserved as valid data and NEVER flagged as missing** (`"Not recorded"` label).

### 5 Micro-Steps
1. **Step 7.1 — Build `QueryCacheDao` & `50 MB` Byte-Budget LRU Evictor:**
   - Track approximate payload UTF-8 byte lengths in `query_cache`; evict `LRU` rows whenever total bytes exceed `52_428_800L`.
2. **Step 7.2 — Implement Recursive Soft-Delete, Orphan-Proof Purge Guard & `[Restore with Records]`:**
   - Write `@Transaction` `softDeleteAnimalCascade(animalId)` that snapshots pre-delete backup, flips `isDeleted = true` & `deletedAt` across Animal + Heat/AI/PD/Calving/Vax/Deworm/Dehorn/Health/Treatment/Production/Alerts/Insurance, and stores child manifest in `deletion_metadata`.
   - Write matching `restoreWithChildren(deletionId)` clearing `isDeleted` atomically and enforcing orphan-proof verification prior to `> 30d` purge.
3. **Step 7.3 — Build 18-Type `ActivityLogger`, `SecurityAuditLogDao` & `DataIntegrityLogDao`:**
   - Implement `ActivityDao` supporting date bucket headers (`Today`, `Yesterday`, `This Week`, `Earlier`), `activityType` filters, and `entryMethod` / `isAutoGenerated` flags.
   - Implement `SecurityAuditLogDao` (retention tracking for PIN/Re-Auth/Restore events) and `DataIntegrityLogDao` (recording Phase 48 8-Point Audit findings & MB purged).
4. **Step 7.4 — Implement `FormDraftManager` (`1000ms` Debounce / `30s` Flush) & `IncompleteRecordDao`:**
   - Key drafts `${formPreset}:${animalId}`; execute both `1000ms` debounced save and `30s` periodic background flush; auto-prune stale drafts `> 7 days` old.
   - Track Quick-Entry optional field omissions in `incomplete_records` without misclassifying `0` values as missing.
5. **Step 7.5 — Build Pre-Migration Safety Backup & Room `Migration` Verification Harness:**
   - Implement pre-migration snapshot writer (`filesDir/backups/dairy_sathi_backup_pre_v4.3.0.json`) prior to schema upgrades.

### Verification Matrix
- **Room Cascade Test:** Insert 1 Animal + 2 Heats + 1 AI + 1 HealthEpisode + 1 Alert -> call `softDeleteAnimalCascade` -> assert 0 active queries return them -> call `restoreWithChildren` -> assert 100% restoration. Verify `0` values bypass `IncompleteRecordDao` missing flags, and `QueryCacheManager` trims oldest rows strictly below `50 MB`.

---

## Phase 08 — Credential Manager Google Sign-In, Biometrics & SUMD Security

- **Phase Dependency Gate:** Phase 06 & Phase 07 completed.
- **Resolved Conflicts:** `CF-02` (Google Sign-In via Jetpack `CredentialManager` exclusively — zero `signInAnonymously()`, zero Phone OTP; Destructive Re-Auth uses fresh Google Sign-In + typed confirmation + pre-wipe SAF backup), `CF-05` (`AppContainer` manual constructor DI keyed per `farmerUid`), User Clarification Decision #2 (Start offline in Room seamlessly, sign in anytime).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement non-blocking Google Sign-In (`CredentialManager` + Firebase Auth), clean guest-to-cloud atomic `farmerId` migration when an offline farmer signs in later, **PBKDF2-HMAC-SHA256** 4-digit PIN + `BiometricPrompt` across **all 5 gated security scopes** + `5/10/15`-fail brute-force lockout, `CF-02` Destructive Re-Auth Protocol, `FLAG_SECURE`, and Multi-Device Trusted Device (`SUMD`) management.
- **Exit Gate:** Farmers use Room completely unblocked without signing in; tapping `"Sign In with Google"` later merges all local Room rows atomically into their `uid` without data loss; multi-account switching resets all cached state cleanly; Factory Reset / Account Deletion strictly requires fresh Google Sign-In + typed `"DELETE ALL DATA"` + pre-wipe SAF export.

### Engineering & Security Contracts
- **`AuthRepository` (`CredentialManager` Pattern):**
  - Explicit Sign-In: `GetSignInWithGoogleOption.Builder(serverClientId)` -> `CredentialManager.getCredential()` -> `GoogleIdTokenCredential.createFrom(...)` -> `FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))`.
  - Silent Returning Sign-In: `GetGoogleIdOption.Builder().setFilterByAuthorizedAccounts(true).setAutoSelectEnabled(true)`.
  - **Account Isolation (`Ch 10 §2.1`):** `AppContainer` binds ViewModel factories to `key = activeFarmerUid` (`"LOCAL_OFFLINE_FARMER"` before login -> Google `uid` after login). Sign-out clears `LruCache`, PIN unlocks, and `AiChat` memory.
- **Offline-to-Cloud Atomic Claim Migration (`OfflineAccountMerger`):**
  - Inside a single Room `@Transaction`, rewrites `farmerId = uid` across all **42** tables where `farmerId == "LOCAL_OFFLINE_FARMER"` (preserving `tagNumber` uniqueness and `isMockData = false`) and enqueues non-mock rows to `SyncQueueDao`.
- **`AppLock` (PBKDF2 + 5 Scopes + Brute-Force Lockout `Ch 10 §2.3`):**
  - 4-digit PIN salted and hashed via **`PBKDF2-HMAC-SHA256`** (`SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")`, `10,000+` iterations, random 16-byte salt) inside `EncryptedSharedPreferences`.
  - Configurable auto-lock timeout (`Immediate`, `1m`, `5m`, `15m`).
  - **5 Protected Security Scopes:** (1) `App Launch`, (2) `Finance Access`, (3) `Claim Bank Account Reveal`, (4) `Deleting Records` (Permanent Delete / Retagging), (5) `Factory Reset / Account Deletion`.
  - Failed attempts trigger `SecurityAuditLogEntity(PIN_FAILED)` + lockout escalation: **`5` fails -> `30s` cooldown; `10` fails -> `5m` cooldown; `15+` fails -> require Google Re-Auth (`CredentialManager`) or Biometric unlock**.
- **`CF-02` Destructive Re-Auth Protocol:** Factory Reset & Account Deletion require: (a) Fresh `CredentialManager` Google Sign-In (`<= 5m` old token), (b) typed confirmation phrase (`"DELETE ALL DATA"` or ear tag), AND (c) automatic pre-wipe JSON safety backup export via SAF before deleting Room/Firestore rows.

### 5 Micro-Steps
1. **Step 8.1 — Build `AppContainer` Constructor DI & Per-`uid` Scope Holder:**
   - Replace static global singletons with `AppContainer(applicationContext)` holding `StateFlow<String>` `activeFarmerId` (`LOCAL_OFFLINE_FARMER` vs authenticated Google `uid`).
2. **Step 8.2 — Implement `CredentialManager` Google Sign-In, Silent Login & `CF-02` Fresh Re-Auth:**
   - Wire `AuthUiState` (`GuestOffline`, `SignedIn(uid, email, photo)`, `Authenticating`, `Error`) cleanly into Onboarding (Phase 05), Settings -> Account Sync banner, and `CF-02` destructive re-auth prompts.
3. **Step 8.3 — Build `@Transaction` Offline-to-Cloud `farmerId` Merger:**
   - Execute atomic `farmerId` re-keying across all Room DAOs on first Google Sign-In and enqueue local entities into `SyncQueueDao` (or fetch/merge cloud farm via Preview Dialog if cloud farm already exists).
4. **Step 8.4 — Implement PBKDF2 PIN (`60.dp` Keypad), `BiometricPrompt`, 5 Scopes, `5/10/15` Lockout & `FLAG_SECURE`:**
   - Apply `window.setFlags(FLAG_SECURE, FLAG_SECURE)` dynamically based on `UserPreferences.flagSecureEnabled` and render `60.dp` PIN pad overlay enforcing all 5 security scopes cleanly.
5. **Step 8.5 — Build `TrustedDeviceManager` (SUMD 90-Day Sessions & Remote Revoke):**
   - Register device fingerprint (`deviceId`, model, OS, `sessionExpiresAt = +90d`) on login; detect incoming Firestore `deviceLastModified` deltas `< 5 mins` and show non-blocking `"Edited on [Device] X mins ago"` banner + Settings Trusted Devices remote revoke UI.

### Verification Matrix
- **Unit & Room Transaction Test (`OfflineMergeAndLockoutTest`):** Seed offline rows under `LOCAL_OFFLINE_FARMER` -> run `OfflineAccountMerger("uid_123")` -> verify 0 rows remain under local sentinel and all non-mock rows enqueue to `sync_queue`; verify PBKDF2 PIN verification, all 5 scope gates, and `5/10/15` fail cooldowns + `SecurityAuditLogEntity` writes.

---

## Phase 09 — Offline SyncQueue, `firestore.rules`, Adaptive `WorkManager` & Conflict Courtroom

- **Phase Dependency Gate:** Phase 06 & Phase 08 completed.
- **Resolved Conflicts:** `CF-03` (Mandatory named Firestore DB `ai-studio-android-dairyfar-...`), `CF-15` (Zero Cloud Functions; client `WriteBatch`), `CF-18` (Device-Aware LWW + Conflict Courtroom over experimental CRDT/BLE mesh).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the 4-Tier FIFO `SyncQueue` engine, battery/network-aware `SyncWorker`, `500`-operation atomic Firestore `WriteBatch` synchronization against `/farmers/{farmerId}/{collection}/{docId}`, zero-trust **`firestore.rules` + `/public_reference/` read-only catalog sync**, and the side-by-side **Conflict Courtroom** UI (`ConflictCourtroomRoute`).
- **Exit Gate:** Offline mutations queue offline in priority tiers `1..4`, batch up to 500 ops on WiFi/4G/2G, pause below 20%/10% battery, satisfy zero-trust `firestore.rules`, sync shared `/public_reference/` catalogs (breeds, vaccines, EVP, cultural names), detect critical collisions (`Status`, `PD`, `Amount`), and resolve via `[Merge Both]` / `[Keep Mine]` / `[Keep Theirs]` with Day 0/7/30 SLAs.

### Engineering & Sync Contracts
- **Named Firestore Acquisition (`CF-03`):**
  ```kotlin
  val firestoreDb = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
  ```
  *(Strictly zero parameterless `Firebase.firestore` / `FirebaseFirestore.getInstance()` calls).*
- **Verbatim Zero-Trust `firestore.rules` Contract (`Ch 10 §2.2`):**
  ```javascript
  rules_version = '2';
  service cloud.firestore {
    match /databases/{database}/documents {
      function isSignedIn() { return request.auth != null; }
      function isOwner(farmerId) { return isSignedIn() && request.auth.uid == farmerId; }

      match /farmers/{farmerId} {
        allow read, write: if isOwner(farmerId);
        match /{subcollection}/{docId} {
          allow read, write: if isOwner(farmerId);
        }
      }
      match /public_reference/{docId} {
        allow read: if isSignedIn();
        allow write: if false;
      }
      match /{document=**} {
        allow read, write: if false;
      }
    }
  }
  ```
  - Cold archives live under `/farmers/{farmerId}/archived_{collection}/{docId}`.
  - Shared read-only catalogs under `/public_reference/` sync `vaccination_protocols`, `evp_protocols`, `breeds`, and `cultural_names_100` deltas (`15–30d` cycle) cleanly over Room seed defaults.
- **4-Tier Priority Order (`(priority ASC, enqueuedAt ASC)`):**
  - `1`: `CRITICAL_HEALTH` (Quarantine, Retained Placenta, Severe Health, Pregnancy Loss).
  - `2`: `HIGH_BREEDING` (Heat, AI, PD, Calving, Close-Up anomalies, Alert dismissals).
  - `3`: `MEDIUM_OPERATIONAL` (Milk, Finance, Vaccines, Insurance).
  - `4`: `LOW_PREFS` (UserPrefs, Layout, Cache markers).
- **Adaptive Backoff & Battery Rules (`Ch 03 §4.1`):** Exponential retry `5s -> 15s -> 45s -> 1h -> 7h` (max 5 attempts before flagging manual review). `< 20%` battery pauses background periodic sync; `< 10%` pauses all auto syncs except explicit manual `[Force Sync Now]`.
- **Conflict Courtroom (`ConflictCourtroomRoute`, `testTag = "sync_conflict_merge_btn"`):**
  - Non-critical text/notes auto-merge (`"[Phone 14:45] ... [Tablet 15:10] ..."`).
  - Critical field collision (`Animal Status`, `PD Result`, `Amount`, `Outcome`) quarantines row into `sync_conflicts`: Day `0` banner -> Day `7` Red lock blocking edits -> Day `30` LWW auto-resolve (`auto_resolved_abandoned = true`).

### 5 Micro-Steps
1. **Step 9.1 — Wire Named `FirebaseFirestore` Provider, `firestore.rules` & `/public_reference/` Catalog Sync:**
   - Implement `FirestoreClientProvider` reading `R.string.firestore_database_id` exclusively; filter out any row with `isMockData = true` at the serialization boundary (`CF-12`); implement read-only `/public_reference/` catalog delta listener (`vaccination`, `evp`, `breeds`, `cultural_names`).
2. **Step 9.2 — Implement 4-Tier FIFO `SyncQueueDao` & Shared `cascadeId` Transactional Enqueuing:**
   - Ensure multi-table cascades (e.g., Calving + Dam Update + Newborn Calf + Activity) share one `cascadeId` so `SyncWorker` commits them together inside one `500`-op Firestore `WriteBatch`.
3. **Step 9.3 — Build `SyncWorker` (`WorkManager`) with Network/Battery Guards & Server Clock Calibration:**
   - Inspect `ConnectivityManager` (WiFi/4G `5m` vs metered 2G `10m` foreground; `30m–2h` background) & `BatteryManager`. Read Firestore server timestamp during sync to feed `ClockOffsetNormalizer`.
4. **Step 9.4 — Implement Delta Pull, Device-Aware LWW Auto-Merge & Critical Conflict Detector:**
   - Compare incoming remote delta timestamps (`serverNormalizedAt`) vs local pending `sync_queue` entries; auto-merge non-critical metadata/notes and emit `SyncConflictEntity` on critical field clashes.
5. **Step 9.5 — Build `ConflictCourtroomRoute` Split-Screen UI & Day 0/7/30 SLA Enforcer:**
   - Render side-by-side `"Your Changes (This Phone)"` vs `"Other Device"` diff cards (Yellow differing / Red clash), per-field radio selectors, `[Merge Both]` / `[Keep Mine]` / `[Keep Theirs]` / `[Review Later]`, and enforce Day-7 record edit lock inside `ValidationFirewall`.

### Verification Matrix
- **Unit & Conflict Test (`SyncAndConflictCourtroomTest`):** Verify Tier 1 dequeues before Tier 4; verify `isMockData = true` rows are stripped by `SyncQueue`; verify `/public_reference/` read-only path parsing; simulate concurrent Phone `SOLD` vs Tablet `DECEASED` edit -> verify `SyncConflictEntity` created + Day 7 edit lock applied + `[Keep Mine]` clears lock and enqueues winning write.

---

## Phase 10 — 4-Layer Backup Engine, 500 MB Media LRU & Google Drive BYOS Vault

- **Phase Dependency Gate:** Phase 06, Phase 08 & Phase 09 completed.
- **Resolved Conflicts:** `CF-06` & `CF-AI05` (Dual-tier compression: `<=80 KB` CLAHE OCR vs `~300 KB` `1600px` WebP + `1.5 KB` `48x48` micro-thumb in 500 MB LRU + optional `drive.file` BYOS; zero storage permissions), `CF-13` (SAF, `MediaStore Downloads` for user-visible PDFs, and `filesDir/backups/`, never `/storage/emulated/0/`).

### High-Level Milestone & Completion Gate
- **Milestone:** Complete Layer 2 (Local 2 AM Auto-Backup + `AppMetadataEntity` timestamps), Layer 3 (SAF Encrypted JSON/ZIP Export, `MediaStore Downloads` PDF helper, Pre-Migration `dairy_sathi_backup_pre_v4.3.0.json`, & Checksum Restore), 500 MB Media LRU Manager with Play Photo Picker & CameraX overlay, and Layer 4 (Google Drive `drive.file` backup/BYOS photo vault under `"/My Drive/Dairy Sathi Farm Data/Media/"`).
- **Exit Gate:** Farmers back up and restore full farm data cleanly via SAF with preview & Replace/Merge modes; exported reports save cleanly into `MediaStore (Downloads)` with zero storage permissions; animal/claim photos compress cleanly to `~300 KB` WebP (`1.5 KB` Firestore micro-thumb) under 500 MB LRU eviction.

### Engineering & Media Contracts
- **4-Layer Backup Manifest Schema (`DairySathiBackupBundle v4.3.0`):**
  - Header: `schemaVersion = "4.3.0"`, `exportedAtUtc`, `farmerId`, `recordCountsJson`, `sha256Checksum`, `isEncrypted`.
  - Layer 2 retention: `filesDir/backups/DairySathi_Backup_YYYYMMDD_HHMMSS.json` (`1–10` rotating files configurable); pre-migration filename fixed to `dairy_sathi_backup_pre_v4.3.0.json`; updates `app_metadata.lastBackupAt` & `lastAutoArchiveAt`.
  - Layer 3 encryption & PDFs: Optional AES-256-GCM password-protected `.zip` via Android `CreateDocument` (`application/zip` / `application/json`), plus zero-permission **`MediaStore.Downloads`** writer (`RELATIVE_PATH = Environment.DIRECTORY_DOWNLOADS + "/DairySathi"`) on API 29+ (`SAF CreateDocument` on API 24–28).
- **Dual-Tier Image Compression Pipeline (`MediaCompressionEngine`):**
  - *Tier A — Animal & Insurance Photos (`BYOS v3.5.0`):* Resize longest edge `<= 1600px`, encode WebP 88% targeting `~300 KB (±50 KB)`, plus `48×48` WebP micro-thumbnail (`<= 1.5 KB`) Base64-stored inside Firestore/Room for instant grid previews offline.
  - *Tier B — Cooperative Receipt OCR (Wired in Phase 33):* `1024px` 8-bit grayscale + CLAHE targeting `<= 80 KB` (`250 KB` max).
- **500 MB Media LRU Manager & Drive BYOS Path:**
  - Tracks `filesDir/media/` byte usage (`524_288_000L` default cap); evicts oldest unpinned local originals cleanly while keeping Firestore `1.5 KB` micro-thumbs and Drive `drive.file` IDs intact.
  - Drive folders: `"/My Drive/Dairy Sathi Backups/"` and **`"/My Drive/Dairy Sathi Farm Data/Media/"`**.

### 5 Micro-Steps
1. **Step 10.1 — Implement Layer 2 App-Private `02:00 AM` Auto-Backup, Pre-Migration File & Retention Rotator:**
   - Serialize all non-deleted Room tables into timestamped JSON snapshots under `context.filesDir/backups/` + `dairy_sathi_backup_pre_v4.3.0.json`, updating `app_metadata.lastBackupAt` / `lastAutoArchiveAt` and pruning beyond `UserPreferences.backupRetentionCount` (`1–10`).
2. **Step 10.2 — Implement Layer 3 SAF Export (AES-256 ZIP), `MediaStore Downloads` & Verified Restore Wizard:**
   - Wire `ActivityResultContracts.CreateDocument` & `OpenDocument` (`application/json`, `application/zip`) plus zero-permission `MediaStore.Downloads` PDF export (`CF-13`).
   - Build Restore Safety Preview modal (`"45 Animals, 1,240 Records, Date: ..."`), checksum validation, and **`[Replace All Data]`** (forward-migrating older exports) vs **`[Merge with Existing]`** (deduping via PK + `serverNormalizedAt`).
3. **Step 10.3 — Build 500 MB Media LRU Manager & Dual-Resolution WebP Compressor:**
   - Implement `Dispatchers.IO` Bitmap decoder (using `BitmapFactory.Options.inSampleSize`), EXIF orientation fix, `<= 1600px` WebP 88% compressor (`~300 KB`), and `48x48` micro-thumbnail generator (`<= 1.5 KB`), plus LRU evictor above `500 MB`.
4. **Step 10.4 — Integrate Play Photo Picker (`PickVisualMedia`) & CameraX Viewfinder Guide:**
   - Wire zero-permission `ActivityResultContracts.PickVisualMedia(ImageOnly)` for gallery picking and contextual `CAMERA` permission launcher for CameraX cattle framing overlay (respecting denied state gracefully).
5. **Step 10.5 — Implement Layer 4 Google Drive (`drive.file`) Offsite Backup & `"/My Drive/Dairy Sathi Farm Data/Media/"` BYOS:**
   - Integrate scoped Drive folders (`"/My Drive/Dairy Sathi Backups/"` and `"/My Drive/Dairy Sathi Farm Data/Media/"`) with WiFi-Only toggle, syncing backup snapshots and evicting/re-hydrating BYOS photos via `receiptDriveFileId` / `photoDriveFileId`.

### Verification Matrix
- **Round-Trip Backup & Media Test:** Export 10-animal + nested records farm -> clear in-memory DB -> run Restore (`Merge` and `Replace`) -> verify exact row count parity and checksum validation rejects tampered JSON; verify image compression produces `48x48` micro-thumb `<= 2 KB` and full photo `~300 KB`.
