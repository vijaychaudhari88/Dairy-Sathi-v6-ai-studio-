# Chapter 3: Data Architecture, Unified Schema v4.3, Offline Sync & 4-Layer Backups

**Document ID:** `DS-SPEC-03`  
**Target Stack:** Room SQLite (`WAL` + `FTS5`), Kotlinx Serialization, DataStore Preferences, Android `WorkManager`, Firebase Firestore (`ai-studio-android-dairyfar-5c42eac5-ad23-4e3e-bf6d-9adb9a3882c0`), Android Photo Picker + Google Drive API (`drive.file`) / SAF  
**Source Corpus Processed:**
- `docs/handoffs/11.4.6 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.4.6 COMPLETE STANDALONE.md` (§2–§4, §9)
- `docs/specs/App Specification Document Update.md` (`v4.2.0` Categories, Item-First Transactions)
- `docs/specs/Dairy Sathi Transition Tracker Spec.md` (`v3.3.0` / `V11.6–V11.7` Transition Logs)
- `docs/specs/Dairy Sathi Insurance Module Spec.md` (`v3.3.0` Insurance Policies & Claims)
- `docs/specs/Managing Pregnancy Prolapse Scenarios.md` (`v3.4.0` Pregnancy Loss Records & Animal/AI extensions)
- `docs/specs/Dairy Sathi Financial Architecture Analysis.md` (Category frequency counters & proposals)
- `docs/notes/1. Dairy Sathi NotebookLM 1.md` & `docs/notes/3. Gemini-Temporary Chat.md` (8-Point Integrity Audit & 4-Layer Backup)
- `docs/notes/Dairy Sathi NotebookLM TSD.md` (`health_episodes`, `treatment_records`, `custom_groups_list`)
- `docs/specs/Dairy Sathi App_ Firebase & Gemini Optimization.md`
- `docs/plans/Dairy Sathi Native Android Translation Technical Implementation Plan.md` (Phases 5–11)

---

## 1. Local-First Data Authority Architecture (Room <-> Firestore)

Dairy Sathi operates on a strict **Thick-Client / Local-Authority Model** built for zero-latency execution inside rural barns with intermittent 2G/3G or multi-day offline blackouts:

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         JETPACK COMPOSE UI                              │
│              (Collects Room Flows via StateFlow / 0ms reads)            │
└────────────────────────────────┬────────────────────────────────────────┘
                                 │
┌────────────────────────────────▼────────────────────────────────────────┐
│                       REPOSITORY & DOMAIN LAYER                         │
│   6-Cat Validation Firewall + QueryCache (50MB LRU) + SyncQueueDao    │
└───┬───────────────────────────────────────────┬─────────────────────────┘
    │ Instant Write (<15ms, ACID Transaction)   │ Background WorkManager
    ▼                                           ▼
┌─────────────────────────────────┐  ┌────────────────────────────────────┐
│    ROOM SQLITE (WAL + FTS5)     │  │ FIREBASE FIRESTORE (Cloud Mirror)  │
│  Single Source of Truth on      │  │ Named DB: ai-studio-android-...    │
│  Device (42 Tables, 24 Indexes) │  │ Authenticated via CredentialMgr    │
└─────────────────────────────────┘  └────────────────────────────────────┘
```

### 1.1 Platform Reconciliation Flags
- **Database Instance Rule (`CF-03`):** Every Firestore call MUST acquire `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))` (Database ID: `ai-studio-android-dairyfar-5c42eac5-ad23-4e3e-bf6d-9adb9a3882c0`). Parameterless `Firebase.firestore` / `FirebaseFirestore.getInstance()` is forbidden.
- **No Unprovisioned Auth (`CF-02`):** Firestore paths enforce `request.auth.uid == resource.data.farmer_id`. All cloud sync operations gate on **Google Sign-In via Jetpack `CredentialManager`**. Farmers choosing *"Continue Offline"* use Room SQLite unrestricted until they sign in, at which point an atomic first-login merge uploads pending `SyncQueue` mutations.
- **Play-Compliant Backup & Dual-Tier Media (`CF-06`, `CF-13`):** Raw `/storage/emulated/0/DairySathi/Backups/` access violates Scoped Storage & Play policy (`READ_EXTERNAL_STORAGE`/`MANAGE_EXTERNAL_STORAGE` prohibited). Native Android uses **App-Private Storage** (`context.filesDir/backups/`), **Storage Access Framework** (`CreateDocument` / `OpenDocument`), **MediaStore (`Downloads`)** for PDF reports, and **Google Drive (`drive.file` scope)**. Animal/claim photos store locally at **`~300 KB (±50 KB)` (`1600px` WebP 88%)** under a **500 MB LRU Media Manager** (~1,650 photos) + **`1.5 KB (48×48)` micro-thumbnails** synced via Firestore/BYOS (`CF-AI05`), while OCR cooperative slips target **`<= 80 KB` (`1024px` grayscale CLAHE)**.
- **CRDT / WebRTC Deferral (`CF-18`):** Experimental R&D specs in `Dairy Sathi App_ Firebase & Gemini Optimization.md` proposed WASM CRDTs (`Yjs`) and BLE/WebRTC mesh syncing. For Production Android V1, we standardize on **Room SQLite + Device-Aware Field-Level LWW + Conflict Courtroom**, deferring BLE Village Mesh to Phase 2 R&D.
- **SQLCipher vs. Hardware FBE & Baseline Profiles (`CF-17`):** Early translation outlines suggested `net.zetetic:android-database-sqlcipher` (~6–8 MB native `.so` libraries). To satisfy the **`<= 25 MB` Cloud-Hybrid APK budget (`CF-17`)**, Production V1 relies on Android's hardware-backed **File-Based Encryption (FBE)** + **Android Keystore `EncryptedSharedPreferences`** for PIN/secrets, paired with zero-bloat **`androidx.profileinstaller` Baseline Profiles** for `< 1.8s` cold starts.

### 1.2 Client-Side ID Generation & Common Sync Metadata
All primary keys are generated **client-side offline** using the **20-character Base62 Firebase Push-ID algorithm** (`8 chars timestamp + 12 chars CSPRNG randomness`, 72-bit entropy, lexicographically sortable, zero primary-key collisions across devices).

Every domain Room `@Entity` embeds the canonical `@Embedded val syncMeta: SyncMetadata`:
- `createdAt: Long` (epoch ms UTC)
- `updatedAt: Long` (epoch ms UTC)
- **`userRecordedAt: Long`** + `userTimezoneId: String` (immutable device wall-clock time at capture, used for UI display)
- **`serverNormalizedAt: Long`** (UTC calibrated using rolling sync clock offset, **mandatory for all chronological business rules and LWW resolution**)
- `timestampConfidence: TimestampConfidence` (`VERIFIED_NTP`, `ESTIMATED_OFFSET`, `CLOCK_DRIFT_WARNING`)
- `firebaseSynced: Boolean` (default `false`)
- `syncStatus: SyncStatus` (`SYNCED`, `PENDING`, `CONFLICT`, `BLOCKED_DAY_7`)
- `deviceLastModified: String` (hashed Android device identifier, e.g., `"Samsung-A14-a8f2"`)
- `isDeleted: Boolean` (soft-delete flag, default `false`)
- `deletedAt: Long?` (nullable, starts 30-day purge timer)
- `schemaVersion: String` (`"4.3.0"`)

### 1.3 Dual-Timestamp Clock Drift Calibration
- On every Firestore sync handshake, client compares `serverTime` (from Firestore `Timestamp.now()` or HTTP `Date` header) against `System.currentTimeMillis()`.
- Rolling average of the **last 5 `time_offset = (serverTime - deviceTime)`** values persists in `farmers.serverTimeOffsetMs`.
- Offline entries compute `serverNormalizedAt = now + serverTimeOffsetMs` (`confidence = ESTIMATED_OFFSET`).
- **Drift Alert (`> 1 hour` discrepancy):** Flags `clock_drift_detected = true` and prompts farmer: *"Your phone clock is off by X hours. Sync online or fix device time to keep breeding dates accurate."*

---

## 2. Unified Master Schema v4.3 (42 Room Entities + 2 `@Fts5` Virtual Tables)

Unified Schema v4.3 explicitly declares every operational, domain, feed/*Udhar*, audit, and AI entity as its own dedicated Room table (**42 `@Entity` tables + `2` `@Fts5` search tables**), reconciling `v3.2.0` (`11.4.6`), `v3.3.0` (`INS` + `Transition V11.10`), `v3.4.0` (`PLM` + `milk_coop_ledger` / `milk_import_batches`), `v4.2.0` (`2-Depth Categories` + `Item-First Finance`), `v4.2.1` (`36h` AI Auto-Fail), `dairy_sathi_web_master_list.md` (`feed_stock`, `daily_feed_log`, `debts`, `incomplete_records`, `health_episodes`, `medicine_inventory`), and Chapter 09 AI infrastructure (`deferred_ai_requests`, `evp_protocols_cache`, `ai_health_audit_logs`).

> **Universal Base Fields & Firestore Collection Mapping:** Unless noted as local-only cache/draft, every operational `@Entity` inherits `syncMeta: SyncMetadata` (`createdAt`, `updatedAt`, `userRecordedAt`, `userTimezoneId`, `serverNormalizedAt`, `timestampConfidence`, `firebaseSynced`, `syncStatus`, `deviceLastModified`, `isDeleted`, `deletedAt`, `schemaVersion`), `isMockData: Boolean = false` (debug isolation per `CF-12`), and tenant key `farmerId` (`farmId` aliases in Insurance/PLM map `1:1` to `farmerId`). In Firestore (`Ch 10 §2.2`), each active table `{collection}` mirrors to `/farmers/{farmerId}/{collection}/{docId}`, 2-year cold archives (`§5.3`) mirror to `/farmers/{farmerId}/archived_{collection}/{docId}`, and global reference catalogs sit under `/public_reference/{docId}`.

### 2.1 Core Identity & Configuration Entities (4)
1. **`farmers` (`FarmerEntity`)**:
   - `farmerId` (PK), `authUid`, `email`, `phoneNumber?`, `ownerName`, `farmName` (required/defaulted), `village`, `taluka`, `district`, `state` (default `"Gujarat"`), `country` (default `"India"`), `cooperativeMember` (Bool), `cooperativeName?`, `preferredLanguage` (`GU`/`HI`/`EN`), `activeTheme` (`SUNLIGHT`/`NIGHT_VISION`/`STANDARD`/`SYSTEM`), `customGroupsJson` (`custom_groups_list` synced across devices), `totalAnimals` (client-maintained), `schemaVersion`, `serverTimeOffsetMs`, `aiDisclaimerAccepted`, `financialAiConsent`, `lastLoginAt`, `inactivityLockDays` (90d).
2. **`user_preferences` (`UserPreferencesEntity` / mirrored in DataStore)**:
   - Notifications enabled, `dailyTipTime`, `weeklyDigestEnabled` & day, `defaultHomeConsumptionPerShift` (`homePerShiftLiters` alias), `defaultMilkPrice`, `milkEntryDefaultMethod` (`OCR`/`SMS`/`MANUAL`), `emergencyVetContact?`, `calfFeedingTableJson` (`0–15d: 4.5L`, `16–30d: 4.5L`, `31–60d: 3.5L`, `61–90d: 2.5L`), `fabSize` (`NORMAL`/`LARGE`), `fabPosition` (`RIGHT`/`LEFT`), `fabContextAwareness`, `healthAlertWarningDays` (default 7), `breedingAlertWarningDays` (default 5), `formEntryMode` (`QUICK`/`DETAILED`), `dryPeriodAlertMode` (`SMART`/`ALWAYS_ACTIVE`/`PASSIVE_ONLY`), `closeUpDetailedMode` (Bool, default `false` per `V11.10`), `showAiBottomTab` (Bool, default `false`), `roiAllocationMode` (`DIRECT_ONLY`/`PRO_RATA_ALU`), `aiServiceStartHour` (7) / `aiServiceEndHour` (19), `autoBackupFrequency`, `autoBackupTime` (`02:00`), `backupRetentionCount` (1–10), `syncFrequency` (`AGGRESSIVE`/`BALANCED`/`CONSERVATIVE`/`MANUAL`), `quickActionsOrderJson`, `pinHash?`, `biometricLockEnabled`, `privacyMaskAmounts`, `flagSecureEnabled`.
3. **`trusted_devices` (`TrustedDeviceEntity`)**:
   - `deviceId` (PK), `farmerId`, `deviceName`, `deviceModel`, `osVersion`, `lastActiveAt`, `sessionExpiresAt`, `isRevoked`, `revokedAt?`. Enables remote session revocation across family phones/tablets.
4. **`app_metadata` (`AppMetadataEntity`)**:
   - `metadataId` (PK), `farmerId`, `schemaVersion` (`"4.3.0"`), `appVersion`, `lastMigrationAt`, `lastCacheCleanupAt`, `lastIntegrityAuditAt`, `lastAutoArchiveAt`.

### 2.2 Herd & Animal Master Entities (2)
5. **`animals` (`AnimalEntity`)**:
   - `animalId` (PK), `farmerId` (FK), `tagNumber` (unique across farm; NDDB 12-digit numeric or legacy alphanumeric), `previousTagsJson` (immutable archive from Retag Lost Tag flow, indexed in FTS5), `rfidHex?` (LF 134.2 kHz / HID reader), `name?` (100-name offline cultural bank or AI name), `species` (`COW`/`BUFFALO`), `breed` (enum + `"Other"`), `gender` (`FEMALE`/`MALE`), `dateOfBirth` (LocalDate), `dobSource` (`ACTUAL`/`AGE_GROUP_ESTIMATE`/`LACTATION_ESTIMATE`), `ageGroup` (`CALF`/`WEANER`/`HEIFER`/`YOUNG_BULL`/`BULL`/`ADULT`), `dateOfEntry`, `howAcquired` (`BORN`/`PURCHASED`/`GIFT`/`TRANSFERRED`), `purchasePrice?`, `purchaseGraceUntil?` (**7-day grace window**), `isGrandfathered` (Bool), `currentWeightKg?`, `weightSource?` (`SCALE`/`GIRTH_TAPE_EST`), `weightLastRecorded?`, `colorMarkings?`, `motherId?` (FK nullable), `fatherId?` (FK nullable), `status` (`ACTIVE`/`SOLD`/`DECEASED`/`TRANSFERRED`), `statusChangeDate?`, `statusChangeReason?`, `productionStage` (`CALF`/`HEIFER`/`MILKING`/`DRY`/`RECENTLY_CALVED`/`BARREN`/`NOT_APPLICABLE`), `isMilking` (Bool), `recentlyCalvedUntil?` (`calvingDate + 7d`), `isPregnantConfirmed` (Bool), `isBarrenFlag` (Bool), `lastHeatDate?`, `nextExpectedHeatDate?`, **`consecutiveAiFailures`** (Int), **`repeatBreederFlag`** (Bool, `>= 3` losses or failed AIs), **`lifetimePregnancyLossCount`** (Int), **`lastPregnancyLossDate?`**, **`lastPregnancyLossPhase?`**, **`earliestRebreedDate?`**, **`quarantineFlag`** (Bool, drives persistent Card 1 badge), **`dryEndedEarly`** (Bool), **`dryEndedEarlyReason?`**, **`economicFlag?`** (`DRY_AND_OPEN`), **`lactationType?`** (`NORMAL`/`POST_LOSS`), **`transitionDietStartedAt?`** (Long?, unlocked by Day `-21` Slide-to-Confirm `V11.10` gate), **`activeMilkSafeDate?`** (computed max across active deworming/health withdrawal windows) & `withdrawalSource?`, `groupAssignment?`, `notes?` (`<= 500 chars`), `photoUrlsJson` (`max 5`), `primaryPhotoUrl?`, `manualLactationOverride?`, `lactationOverrideSource?`, `lactationOverrideConfidence?`, `lastHealthCheckDate?`, `lastVaccinationDate?`, `lastDewormingDate?`, `lastBreedingDate?`, `totalCalvings`, `lactationNumber`, `currentLactationStartDate?`, `summaryLastUpdatedAt`.
6. **`custom_groups` (`CustomGroupEntity`)**:
   - `groupId` (PK), `farmerId`, `groupName`, `tier` (`SYSTEM_SMART`/`PRESET`/`CUSTOM`), `badgeColorHex`, `sortOrder`, `isEditable`. Mirrors `farmers.customGroupsJson` + typed styling metadata (`CF-HD05`).

### 2.3 Breeding, Transition & Pregnancy Loss Entities (6)
7. **`heat_records` (`HeatRecordEntity`)**:
   - `heatId` (PK), `farmerId`, `animalId` (FK), `heatDate`, `heatTime?`, `intensity` (`STRONG`/`MODERATE`/`WEAK`/`SILENT`), `symptomsJson` (multi-select symptoms array), `entryMethod` (`MANUAL`/`VOICE`/`AUTO`), `isAutoGenerated` (Bool—created by AI backward-linking `-18h` if omitted), `generatedFromAiId?` (FK).
8. **`ai_records` (`AiRecordEntity`)**:
   - `aiId` (PK), `farmerId`, `animalId` (FK), `aiDate`, `aiTime?`, `heatId?` (FK), `bullType` (`REGISTERED_SEMEN`/`LOCAL_BULL`/`NATURAL_SERVICE`), `bullIdOrStrawCode`, `bullBreed`, `semenType` (`CONVENTIONAL`/`SEXED`), `semenQuality`, `aiTechnician`, `cost` (Decimal), `status` (`ACTIVE`/`CONFIRMED`/`FAILED`), `isSplitInsemination` (Bool—true if merged `< 36h` per `CF-B01`), `splitPartnerAiId?`, `pdTestScheduledDate` (`aiDate + 75d`), `pdTestDate?`, `pdTestResult` (`POSITIVE`/`NEGATIVE`/`PENDING`/`DOUBTFUL`), `pdResultMethod?` (`MANUAL`/`AUTO_FAILED_BY_SUBSEQUENT_EVENT`), `expectedCalvingDate?` (`+280d` Cow / `+310d` Buffalo), `heatRecordMissing`, `autoGeneratedHeatId?`, **`outcome`** (`PREGNANT`/`OPEN_NO_CONCEPTION`/`OPEN_UNKNOWN`/`PREGNANCY_LOST`/`RESULTED_IN_LIVE_CALVING`/`RESULTED_IN_STILLBIRTH`/`RESULTED_IN_PREMATURE_BIRTH`), `autoFailedByAiId?` (populated by **`v12.0.0.3 rev` Universal Auto-Fail** if subsequent Heat/AI logged `>= 36h` later), `notes?`.
9. **`pregnancy_tests` (`PregnancyTestEntity`)**:
   - `pdId` (PK), `farmerId`, `animalId`, `aiId` (FK), `testDate`, `daysPostAi`, `method` (`MANUAL_PALPATION`/`KIT`/`ULTRASOUND`), `result` (`PREGNANT`/`NOT_PREGNANT`/`INCONCLUSIVE_DOUBTFUL`), `veterinarian?`, `cost`, `expectedCalvingDate?`, `snoozeRetestDate?` (+14d if Doubtful), `notes?`.
10. **`calving_records` (`CalvingRecordEntity`)**:
    - `calvingId` (PK), `farmerId`, `motherId` (FK), `pdTestId?`, `aiId?`, `calvingDate`, `calvingTime?`, `calvingType` (`NORMAL`/`ASSISTED`/`C_SECTION`), `calvingEaseLevel` (1–5), `isTwinBirth` (Bool), `calvesJson` (`List<CalfDetail>`), `calfGender`, `calfName?`, `calfTagNumber?`, `calfWeightKg`, `calfHealth`, `complications?`, `colostrumFed` (Bool), `colostrumTime?`, `colostrumAmountL?`, `colostrumMethod` (`NATURAL`/`BOTTLE`/`TUBE`), `placentaExpelled` (Bool), `placentaRetained` (Bool), `motherHealthPostCalving`, `veterinarianInvolved` (Bool), `cost`, `photosJson`, `lactationNumber`, `calfAnimalId?` (FK), `notes?`.
11. **`transition_monitoring_logs` (`TransitionLogEntity` — `v3.3.0 / V11.6–V11.10`)**:
    - `logId` (PK), `farmerId`, `animalId` (FK), `phaseIndicator` (`CLOSE_UP` / `CALVING` / `FRESH`), `logDate`, `bcsScore?` (`1.0..5.0` step `0.25`), `bunkReadScore?` (`0..4` when optional detailed mode enabled), `appetiteStatus` (`EXCELLENT`/`NORMAL`/`REDUCED`/`OFF_FEED`), `ruminationStatus` (`NORMAL`/`REDUCED`/`NONE`), `temperatureC?` (`35.0..42.0`), `udderEdemaLevel?`, `abnormalDischarge` (Bool), `ketosisRiskScore` (computed on-device `0..100`), `notes?`. *(Unused in default `V11.10` Exception-Based mode except when Detailed Close-Up toggle is ON; exceptions write `treatment_records.isCloseUpAnomaly = true`).*
12. **`pregnancy_loss_records` (`PregnancyLossEntity` — `v3.4.0` Prolapse & Loss Spec)**:
    - `lossId` (PK), `farmId`, `animalId`, `aiRecordId?`, `lossType` (`EARLY_EMBRYONIC_DEATH`/`EARLY_ABORTION`/`MID_TERM_ABORTION`/`LATE_TERM_ABORTION`/`STILLBIRTH`/`PREMATURE_LIVE_BIRTH`/`THERAPEUTIC_TERMINATION`), `lossDate`, `lossTime?`, `gestationalAgeDays`, `gestationalAgeSource`, `lossStageLabel`, `detectionMethod`, `causeSuspected?`, `causeConfirmed?`, `causeNotes?`, `clinicalSignsJson`, `fetalMaterialCondition?`, `retainedPlacenta` (`NO`/`YES`/`UNKNOWN`/`NOT_APPLICABLE`), `retainedPlacentaResolvedDate?`, `placentaSafeDisposalConfirmed?`, `veterinaryInvolved`, `vetName?`, `vetContact?`, `vetVisitDate?`, `treatmentGiven?`, `brucellosisTestOrdered`, `brucellosisTestResult?`, `brucellosisTestDate?`, `labName?`, `labReferenceNumber?`, `labResultPending` (Bool), `quarantineApplied` (Bool), `quarantineStartDate?`, `quarantineEndDate?`, `governmentReportingRequired` (Bool), `governmentReportingDone` (Bool), `herdExposureAssessed` (Bool), `isTwinPregnancy` (Bool), `survivingTwinConfirmed?`, `deliveryAssistanceRequired?`, `deliveryPresentation?`, `linkedCalvingRecordId?`, `calfAnimalId?`, `therapeuticTerminationReason?`, `therapeuticTerminationMedication?`, `rebreedingClearedDate?`, `insurancePolicyId?`, `statusHistoryJson` (append-only audit array), `notes?`.

### 2.4 Health, Treatment & Biosecurity Entities (6)
13. **`vaccination_records` (`VaccinationEntity`)**:
    - `vaccinationId` (PK), `farmerId`, `animalId`, `vaccinationDate`, `vaccineName` (`FMD`/`HS`/`BQ`/`BRUCELLOSIS`/`LSD`/`PPR`/`RABIES`/`IBR`/`ANTHRAX`/`TB`/`MASTITIS`/`THEILERIOSIS`/`OTHER`), `batchCampId?` (links 50+ animal camp entries), `vaccineCompany?`, `vaccineBatch?`, `doseVolumeMl?`, `vaccinationSite?`, `inventoryItemId?`, `veterinarian?`, `cost`, `nextDueDate?`, `nextDueIntervalDays?`, `adverseReactions?`, `notes?`.
14. **`deworming_records` (`DewormingEntity`)**:
    - `dewormingId` (PK), `farmerId`, `animalId`, `dewormingDate`, `doseSequenceNumber?` (1..7 for calf schedule), `medicineName`, `medicineCompany?`, `doseAmountMl`, `administrationMethod`, `inventoryItemId?`, `cost?`, `nextDueDate`, `milkWithdrawalDays`, **`milkWithdrawalUntil?`**, `veterinarian?`, `notes?`.
15. **`dehorning_records` (`DehorningEntity`)**:
    - `dehorningId` (PK), `farmerId`, `animalId` (Cow calves only `< 150d`), `dehorningDate`, `calfAgeWeeks`, `dehorningMethod` (`HOT_IRON`/`CHEMICAL_PASTE`/`SURGICAL`/`LASER`), `complications?`, `healingTimeDays?`, `veterinarian?`, `cost?`, `painManagement` (mandatory field), `photosJson`, `performedBy`, `notes?`.
16. **`health_episodes` (`HealthEpisodeEntity` — Parent Case)**:
    - `episodeId` (PK), `farmerId`, `animalId`, `conditionName`, `onsetDate`, `endDate?`, `severity` (`MILD`/`MODERATE`/`SEVERE`/`CRITICAL`), `symptomsJson`, `bodyTempF?`, `bodyWeightKg?`, `primaryTreatmentType` (`EVP`/`VETERINARY`/`COMBINED`/`MONITORING`), `outcome` (`ONGOING`/`RECOVERING`/`RESOLVED`/`CHRONIC`/`DIED`/`EUTHANIZED`), `isQuarantined` (Bool), `isMastitisRecurrence` (Bool), `followUpRequired`, `followUpDate?`, `totalEpisodeCost`, `activeWithdrawalUntil?`, `photosJson`, `notes?`.
17. **`treatment_records` (`TreatmentRecordEntity` — Mutable Multi-Day Child Interventions)**:
    - `treatmentId` (PK), `episodeId` (FK), `farmerId`, `animalId`, `treatmentDate`, `medicationName`, `inventoryItemId?` (FK to `medicine_inventory`), `dosageQuantity`, `dosageUnit`, `route`, `milkWithdrawalDays`, **`milkWithdrawalUntil?`**, `prolapseType?` (`NONE`/`VAGINAL`/`CERVICAL`/`UTERINE`), `isCloseUpAnomaly` (Bool—from `V11.10`), `evpProtocolId?`, `veterinarian?`, `visitOrMedicineCost`, `notes?`.
18. **`medicine_inventory` (`MedicineInventoryEntity`)**:
    - `itemId` (PK), `farmerId`, `commercialName`, `genericSalt`, `category` (`ANTIBIOTIC`/`ANTI_INFLAMMATORY`/`VACCINE`/`DEWORMER`/`MINERAL`/`HORMONE`/`CALCIUM`/`ANTISEPTIC`), `batchNumber?`, `stockQuantity`, `initialStock`, `unit` (`ml`/`tablets`/`bolus`/`vials`/`gm`/`kg`), `unitCost`, `expiryDate?`, `lowStockThresholdPercent` (20%), `defaultWithdrawalDays`.

### 2.5 Milk Production, Feed Rations, Financials, Debts & Insurance Entities (10)
19. **`production_records` (`ProductionRecordEntity` — Normalized `v3.2.0+` + Tier 1/Tier 2 Unified)**:
    - `productionId` (PK), `farmerId`, `animalId?` (null = Tier 1 farm-level; non-null = Tier 2 individual), `recordingDate`, `periodType` (`SHIFT`/`DAILY`/`BI_MONTHLY`/`CUSTOM`), `shiftType?` (`MORNING`/`NOON`/`EVENING`), `periodStart`, `periodEnd`, **`soldLiters`**, **`calfConsumptionLiters`**, **`homeConsumptionLiters`**, **`wasteSpoilageLiters`**, **`wasteReason?`** (`SPILL`/`MASTITIS`/`QUALITY`/`STORAGE`/`WITHDRAWAL`/`COLOSTRUM_NO_CALF`/`OTHER`), `wasteNotes?`, `totalProducedLiters`, `fatPercentage?`, `snfPercentage?`, `precisionMode` (`EXACT`/`ESTIMATE`), `entryMethod` (`MANUAL`/`CAMERA_OCR`/`SMS_IMPORT`/`COOP_PDF`/`VOICE`), `coopMemberId?`, `coopCenterCode?`, `cumulativeShifts?`, `rawSmsPayload?`, `isSystemHydrated` (Bool—PDF reverse allocation), `dataSource?`, `notes?`.
20. **`milk_coop_ledger` (`MilkCoopLedgerEntity` — `v3.4.0` Spatial PDF Rows)**:
    - `ledgerId` (PK), `farmerId`, `importBatchId` (FK to `milk_import_batches`), `productionId` (FK to `production_records`), `societyName`, `memberCode`, `pourDate`, `shiftType` (`MORNING`/`EVENING`), `speciesType` (`COW`/`BUFFALO`), `weightKg`, `litersConverted`, `fatPercent`, `snfPercent`, `ratePerLiter`, `grossAmount`, `deductionAmount`, `netAmount`, `canIndex` (multi-pour split-can sequence), `reconciliationStatus`, `sourceHash` (SHA-256).
21. **`milk_import_batches` (`MilkImportBatchEntity` — PDF Import Audit)**:
    - `batchId` (PK), `farmerId`, `fileName`, `fileSha256`, `coopName`, `periodStart`, `periodEnd`, `totalRowsParsed`, `actionRequiredCount`, `readyCount`, `pdfTotalLiters`, `pdfTotalAmount`, `importedAt`.
22. **`feed_stock` (`FeedStockEntity` — Fodder & Ration Inventory)**:
    - `stockId` (PK), `farmerId`, `feedName` (e.g., `"Kapasiya Khol"`, `"Anionic Transition Salt"`, `"Dry Wheat Straw"`), `feedType` (`DRY_FODDER`/`GREEN_FODDER`/`CONCENTRATE`/`SILAGE`/`MINERAL_MIX`/`TRANSITION_SALT`), `currentQuantityKg`, `reorderThresholdKg`, `unitCostPerKg`, `isTransitionStock` (Bool), `lastRestockedAt`, `notes?`.
23. **`daily_feed_log` (`DailyFeedLogEntity` — Optional Herd/Group Ration Log)**:
    - `feedLogId` (PK), `farmerId`, `stockId?` (FK to `feed_stock`), `animalId?`, `groupAssignment?`, `logDate`, `quantityKg`, `computedCost`, `rationPhase` (`LACTATION`/`DRY`/`CLOSE_UP`/`CALF`), `notes?`.
24. **`financial_categories` (`FinancialCategoryEntity` — `v4.2.0` 2-Depth & Virtual Leaf)**:
    - `categoryId` (PK), `farmerId?` (null = system seed), `parentId?` (null = Level-1 Root; non-null = Level-2 Leaf), `nodeLevel` (`1` or `2`), `transactionType` (`INCOME`/`EXPENSE`/`DEBT_LOAN`), `labelEn`, `labelGu`, `labelHi`, `systemIconToken`, `iconPack` (`BASIC`/`DOWNLOADED`), `transliterationTokensJson`, `isSystemDefault` (Bool), `isHiddenFallback` (`General` fallback leaf), `isVirtualLeaf` (Bool), `isTransitionPeriod` (Bool), `usageCountCycle` (Int), `usageCountTotal` (Int), `lastUsedAt`, `isActive`.
25. **`financial_transactions` (`TransactionEntity` — `v4.2.0` Item-First & Production Linked)**:
    - `transactionId` (PK), `farmerId`, `transactionType` (`INCOME`/`EXPENSE`/`DEBT_LOAN`), `masterCategoryId` (FK), `subCategoryId` (FK), `amount` (Double/BigDecimal-scaled `> 0`), `transactionDate`, `rawNote`, `itemsJson` (`List<FinancialLineItem>`), `isSplit`, **`isTransitionCost`**, `transitionPhaseIndicator?`, `paymentMethod` (`UNSPECIFIED`/`CASH`/`BANK_TRANSFER`/`UPI`/`CHEQUE`/`CREDIT`), `paymentStatus` (`COMPLETED`/`PENDING`/`PARTIALLY_RECEIVED`/`PAID`), `animalId?`, `linkedRecordId?`, `linkedRecordType?`, `linkedProductionId?` (FK), `quantityLiters?`, `pricePerLiter?`, `salePeriodStart?`, `salePeriodEnd?`, `isAutoGenerated` (Bool), `sourceType`, `receiptLocalUri?` & `receiptDriveFileId?`, `smsTextImported?`, `vendorName?`, `vendorContact?`, `isAnonymizedForAi`, `notes?`.
26. **`debts` (`DebtRecordEntity` — *Udhar* Payables, Receivables & KCC Loans)**:
    - `debtId` (PK), `farmerId`, `direction` (`RECEIVABLE_UDHAR`/`PAYABLE_UDHAR`/`BANK_LOAN_KCC`), `counterpartyName`, `counterpartyPhone?`, `linkedTransactionId?`, `principalAmount`, `paidAmount`, `interestRateAnnual?`, `originationDate`, `dueDate?`, `status` (`OPEN`/`PARTIAL`/`SETTLED`/`OVERDUE`), `notes?`.
27. **`insurance_policies` (`InsurancePolicyEntity` — `INS v3.3.0`)**:
    - `policyId` (PK), `farmId`, `animalId` (FK mandatory), `policyNumber`, `insurerName`, `schemeType` (`GOVERNMENT`/`PRIVATE`), `schemeName?`, `coverageTypesJson`, `sumInsuredAmount`, `policyTermYears?`, `policyStartDate`, `policyEndDate`, `premiumPaymentType`, `premiumAmount?`, `premiumFrequency?`, `premiumPaidDate?`, `nextPremiumDueDate?`, **`earTagSnapshot`** (immutable), `agentName?`, `agentContact?`, `policyDocPhotoRef?`, `status` (`ACTIVE`/`EXPIRED`/`CANCELLED`/`CLAIM_FILED`/`CLAIM_SETTLED`), `notes?`.
28. **`insurance_claims` (`InsuranceClaimEntity` — `INS v3.3.0`)**:
    - `claimId` (PK), `farmId`, `policyId` (FK), `animalId` (FK), `claimNumber?`, `claimType` (`DEATH`/`INJURY`/`DISEASE`/`THEFT`), `incidentDate`, `incidentDescription`, `claimFiledDate?`, `claimAmountRequested`, `claimAmountApproved?`, `claimAmountReceived?`, `status` (`DRAFT`/`FILED`/`UNDER_REVIEW`/`APPROVED`/`PARTIALLY_APPROVED`/`REJECTED`/`PAID`), `rejectionReason?`, `vetCertPhotoRef?`, `deathCertPhotoRef?`, `postMortemPhotoRef?`, `incidentPhotoRefsJson` (`max 5`), `bankAccountNumber?`, `bankIfsc?`, `settlementDate?`, `adjusterName?`, `adjusterContact?`, `followUpDate?`, `linkedDeceasedRecordId?`, `statusHistoryJson`, `notes?`.

### 2.6 Alerts, Audit, AI Infrastructure, Caching, Drafts & Sync Entities (14 Entities + 2 `@Fts5`)
29. **`alerts` (`AlertEntity` — Computed Fields Purged)**:
    - `alertId` (PK), `farmerId`, `animalId?`, `alertType` (**Unified 24-Type Alert Registry #1–#24**), `priorityStatic`, `title`, `description`, `dueDate` (STATIC; countdowns computed on read), `actionType`, `dismissible`, `dismissed`, `dismissalDate?`, `dismissalReason?`, `phase1Dismissed`, `snoozed`, `snoozeUntil?`, `costEstimate?`.
30. **`dismissed_alerts_archive` (`DismissedAlertArchiveEntity`)**:
    - `archiveId` (PK), `farmerId`, `alertId`, `animalId?`, `alertType`, `dismissalDate`, `dismissalReason` (`<= 200 chars`), `dismissalNotes?`, `originalDueDate`, `retentionUntil` (`+1 year`).
31. **`activities` (`ActivityEntity` — 18 Activity Types)** & **32. `security_audit_logs` (`SecurityAuditLogEntity`)**:
    - `ActivityEntity`: `activityId` (PK), `farmerId`, `animalId?`, `activityType` (`1..18` exact `ActivityType` enum: `1. ANIMAL_ADDED`, `2. HEAT_RECORDED`, `3. AI_INSEMINATION_ADDED`, `4. PD_TEST_UPDATED`, `5. CALVING_RECORDED`, `6. VACCINATION_GIVEN`, `7. DEWORMING_GIVEN`, `8. DEHORNING_PERFORMED`, `9. HEALTH_RECORD_ADDED`, `10. ANIMAL_STATUS_CHANGED`, `11. MILK_RECORDED`, `12. FINANCIAL_TRANSACTION`, `13. ALERT_INTERACTION`, `14. INSURANCE_POLICY_ADDED`, `15. INSURANCE_CLAIM_FILED`, `16. INSURANCE_CLAIM_UPDATED`, `17. PREGNANCY_LOSS_RECORDED`, `18. LAB_RESULTS_UPDATED`), `description`, `detailsJson`, `sourceRecordId`, `sourceRecordType`, `sourceType`, `isAutoGenerated`, `linkedTransactionId?`, `cost?`, `occurredAt`, `recordedAt`, `entryMethod`, `deviceId`.
    - `SecurityAuditLogEntity` (#32): `auditEventId` (PK), `farmerId`, `eventType` (`NEW_DEVICE_LOGIN`/`DEVICE_REVOKED`/`EXPORT_TRIGGERED`/`RETAG_AUTH`/`DESTRUCTIVE_RESET`/`PIN_FAILED`), `deviceId`, `occurredAt`, `metadataJson`.
33. **`sync_queue` (`SyncQueueEntity`)** & **34. `sync_conflicts` (`SyncConflictEntity`)**:
    - `SyncQueueEntity` (#33): `queueId` (PK), `farmerId`, `entityTable`, `recordId`, `operation`, `priority` (`1..4`), `payloadJson`, `cascadeId?`, `retryCount` (0–5), `nextRetryAt`, `lastError?`, `enqueuedAt`.
    - `SyncConflictEntity` (#34): `conflictId` (PK), `entityTable`, `recordId`, `localJson`, `remoteJson`, `conflictingFieldsJson`, `localDeviceId`, `remoteDeviceId`, `detectedAt`, `status` (`PENDING_REVIEW`/`LOCKED_DAY_7`/`RESOLVED`/`AUTO_RESOLVED_DAY_30`).
35. **`deletion_metadata` (`DeletionMetadataEntity`)**: Tracks cascading tombstones across related animal/breeding/health records with server timestamps and 30-day permanent purge deadlines.
36. **`form_drafts` (`FormDraftEntity`)**: Keyed `${formPreset}:${animalId}` with `1000ms` debounce, `30s` background flush, and `7d` stale draft TTL (`02 §6.2`).
37. **`incomplete_records` (`IncompleteRecordEntity`)**: Tracks partial quick-capture entries (`entityTable`, `recordId`, `missingFieldKeysJson`, `quickFixRoute`, `isResolved`) surfaced in Home Worklist.
38. **`data_integrity_log` (`DataIntegrityLogEntity`)**: Records nightly 02:00 AM 8-point integrity self-healing audits and quarantine flags.
39. **`query_cache` (`QueryCacheEntity`)**: Precomputed dashboard & report JSON snapshots capped at `50 MB` LRU with tag invalidation.
40. **`deferred_ai_requests` (`DeferredAiRequestEntity`)**: Queues offline Gemini prompts for overnight `2–4 AM` WorkManager execution (`CF-AI01`).
41. **`evp_protocols_cache` (`EvpProtocolEntity`)**: Bundled offline ICAR Ethno-Veterinary Practice (EVP) herbs, ratios, and emergency red-flag rules.
42. **`ai_health_audit_logs` (`AiHealthAuditLogEntity`)**: 2-year immutable log of AI triage outputs, `AiMathGuardParser` checks, and shown clinical disclaimers.
- **Virtual FTS5 Tables (2):** `animals_fts` (indexes `tagNumber`, `previousTagsJson`, `name`, `breed`, `groupAssignment`, phonetic Gujarati/Devanagari/Latin tokens) & `evp_protocols_fts`.

---

## 3. Room Compound Indexes & FTS5 Cross-Script Phonetic Search

### 3.1 24 Compound Indexes (`@Index`)
Maintaining strict `< 50ms` single-record, `< 200ms` filtered list, and `< 500ms` complex aggregation targets:
1–12 (**Base v3.2.0**): `[farmer_id, occurred_at DESC]` (`activities`), `[farmer_id, animal_id, source_record_type]` (`activities`), `[farmer_id, alert_type, due_date]`, `[animal_id, outcome, onset_date DESC]` (`health_episodes`), `[farmer_id, transaction_type, transaction_date DESC]`, `[farmer_id, status, production_stage]`, `[farmer_id, species, breed, status]`, `[animal_id, heat_date]`, `[ai_date, pd_test_result]`, `[farmer_id, vaccination_date, next_due_date]`, `[farmer_id, query_key]` (`query_cache`), `[farmer_id, expires_at]` (`query_cache`).
13–17 (**Insurance v3.3.0**): `[farm_id, animal_id, status]` (`insurance_policies`), `[farm_id, status, policy_end_date]`, `[farm_id, next_premium_due_date, status]`, `[farm_id, policy_id]` (`insurance_claims`), `[farm_id, animal_id, status]` (`insurance_claims`).
18–21 (**Prolapse & Loss v3.4.0**): `[farm_id, animal_id, loss_date DESC]`, `[farm_id, loss_date, loss_type]` (30-day epidemic scan), `[farm_id, brucellosis_test_result, loss_date DESC]`, `[farm_id, retained_placenta, loss_date DESC]`.
22–24 (**Milk PDF, Finance & Close-Up Extensions**): `[farmer_id, pour_date, shift_type]` (`milk_coop_ledger`), `[master_category_id, amount, transaction_date]` (`financial_transactions` 24h duplicate check), `[animal_id, log_date DESC]` (`transition_monitoring_logs`).

### 3.2 Native FTS5 & Cross-Script Phonetic Transliteration (`< 50ms`)
- **Why FTS5 Replaces MiniSearch & Orama:** Native Android replaces JS `MiniSearch` / `@orama/orama` + `react-window` with **SQLite FTS5** (`@Fts5` virtual entity synced automatically by Room/DAO hooks) + Compose **`LazyColumn`**.
- **Phonetic Token Generator (`Kotlin` utility):** On animal/category save, strips diacritics/hyphens and generates Gujarati (`ગંગા`, `કપાસ`), Devanagari (`गंगा`), and IAST/colloquial Latin phonetic tokens (`"ganga"`, `"gj101"`, `"gj 101"`, `"101"`, `"kapas"`, `"makai"`).
- **Prefix + Edit-Distance Fallback:** Primary query executes `SELECT * FROM animals_fts WHERE animals_fts MATCH :query || '*'` (`< 20ms`). If zero hits, runs an in-memory Levenshtein (`<= 1` edit) pass across cached herd tags/names so typos (`"Ganag"`) still match `"Ganga"`.

---

## 4. Offline Synchronization Engine, Conflict Courtroom & Cache Rules

### 4.1 Priority FIFO `SyncQueue` & Adaptive `WorkManager`
Pending offline mutations enqueue into `sync_queue` ordered strictly by `(priority ASC, enqueuedAt ASC)`:
1. **Priority 1 (`CRITICAL_HEALTH`):** Quarantine flags, Retained Placenta, Severe Health Episodes, Pregnancy Loss.
2. **Priority 2 (`HIGH_BREEDING`):** Heat, AI Service, PD Tests, Calving, Transition Close-Up critical vitals.
3. **Priority 3 (`MEDIUM_OPERATIONAL`):** Milk Production, Financial Transactions, Vaccinations, Insurance Policies/Claims.
4. **Priority 4 (`LOW_PREFS`):** User Preferences, UI Layout Settings, Cache Cleanup markers.

**Adaptive WorkManager Scheduling & Battery Guards:**
- **Foreground Active:** Immediate triggered flush + 5-min periodic check (WiFi/4G) or 10-min (`< 2` bars / metered 2G).
- **Background Periodic:** `PeriodicWorkRequest` every 30 min (WiFi/4G) or 1–2 hours (poor signal / metered).
- **Battery Gate:** Below **20%** pauses background periodic sync; below **10%** pauses all non-manual syncs.
- **Retry Backoff:** 5 attempts over exponential intervals (**5s -> 15s -> 45s -> 1h -> 7h**). Exceeding 5 failures flags item for manual inspection without dropping local Room data.
- **Firestore Batch Atomicity:** Group up to **500 operations** per `WriteBatch` (e.g., creating `CalvingRecord` + incrementing `Mother.lactationNumber` + creating `Calf AnimalEntity` + writing `ActivityEntity` atomically).

### 4.2 Device-Aware LWW & "Conflict Courtroom" Protocol
When two offline devices (e.g., Farmer's Phone & Farm Tablet) edit the same `recordId` and sync concurrently:
- **Standard Fields (Auto-Merge LWW):** Non-critical text/metadata fields auto-resolve by comparing **`serverNormalizedAt`** (Latest wins). Notes and photo arrays merge non-destructively with device timestamps (`"[Phone 14:45] ... [Tablet 15:10] ..."`).
- **Critical Field Collisions (`SyncConflictEntity`):** Clashes on **Animal Status (`Active` vs `Sold`)**, **PD Result (`Positive` vs `Negative`)**, **Financial Amount**, or **Outcome** quarantine the record and launch the **Conflict Courtroom (`ConflictCourtroomScreen`)**:
  - **Split-Screen UI:** Left = *"Your Changes (Current Device)"* + timestamp; Right = *"Other Device (e.g., Tablet)"*. Yellow highlight = differing field; Red highlight = direct clash.
  - **4 Actions:** `[Merge Both]` (field-by-field radio selection + checkbox note merge), `[Keep Mine]`, `[Keep Theirs]`, or `[Review Later]` (moves to `Settings -> Data Health -> Sync Conflicts`).
  - **Escalation SLA:** **Day 0** dashboard banner -> **Day 7** Red alert + record edit lock to prevent cascading corruption -> **Day 30** auto-resolves via latest `serverNormalizedAt` and logs `auto_resolved_abandoned = true`.

### 4.3 `query_cache` TTL & Invalidation Matrix
Replaced PWA `localStorage` (5MB limit) with unlimited `query_cache` Room table capped at **50 MB LRU**:
- **Alert Counts / Recent Activities:** **2 min** TTL.
- **Dashboard Stats / Search Results:** **5 min** TTL.
- **Animal List:** **10 min** TTL.
- **Production Charts:** **30 min** TTL.
- **Financial Reports/Summaries:** **1 hour** TTL.
- **Instant Invalidation:** Every Room DAO mutation emits a table invalidation event clearing affected `queryType` keys (`animal_create` -> purges `dashboard_stats`, `animal_list`, `herd_summary`).

---

## 5. 4-Layer Backup System, Soft Delete & 2:00 AM Nightly Audit

### 5.1 4-Layer Backup & Restore Architecture

| Layer | Mechanism | Android Implementation | Frequency & Retention |
| :--- | :--- | :--- | :--- |
| **Layer 1: Firestore Cloud Sync** | Real-time delta replication + Firestore `asia-south1` AES-256 storage | `WorkManager` + Firestore Named DB `ai-studio-android-dairyfar-...` | Continuous / adaptive background sync |
| **Layer 2: Local Auto-Backup** | Encrypted JSON/SQLite snapshot | `WorkManager` daily at **02:00 AM** into `context.filesDir/backups/` (or user-picked SAF folder URI) | Configurable Daily / 3d / Weekly; rolling **1–10 files** (`DairySathi_Backup_YYYYMMDD_HHMMSS.json`) |
| **Layer 3: Manual Export / Pre-Delete Snapshot** | On-demand full export or automatic safety snapshot before destructive delete/migration | Android Storage Access Framework (`CreateDocument` `.zip`/`.json` to Downloads or SD card), optional **AES-256 password ZIP** | On-demand + pre-migration (`dairy_sathi_backup_pre_v4.3.0.json`) |
| **Layer 4: Google Drive Backup** | Offsite user-owned backup | Google Drive REST API (`https://www.googleapis.com/auth/drive.file` scope) in private `"Dairy Sathi Backups"` folder | Daily/Weekly (WiFi-Only toggle supported) |

**Restore Safety Protocol:** Validate schema/checksum & decrypt -> Show **Summary Preview** (`"45 Animals, 1,240 Records, Date: 21/12/2026"`) -> User selects **`[Replace All Data]`** (auto-runs forward schema migrations if older) OR **`[Merge with Existing]`** (deduplicates via PK + `serverNormalizedAt`) -> Final irreversible confirmation -> Reload Flow graphs.

### 5.2 Recursive Soft-Delete Protection (30-Day Retention)
- Deleting an animal or parent event sets `isDeleted = true`, `deletedAt = now`, and records child links inside `deletion_metadata`.
- **Recursive Restoration (`Settings -> Data Health -> Recently Deleted`):** Within 30 days, `[Restore with Records]` automatically resurrects the animal AND all linked breeding/health/milk child records.
- **Orphan-Proof Purge Guard:** Nightly purge permanently deletes items `> 30 days` **only if all child dependencies are already eligible/purged**, preventing orphaned child rows. Dismissed alerts move to `dismissed_alerts_archive` for **1 year** before purge.

### 5.3 Nightly 2:00 AM Auto-Archive & 8-Point Integrity Audit (`WorkManager`)
Scheduled once every 24h between **02:00 AM and 04:00 AM** (or next launch if missed):
1. **Auto-Archive (`> 2 Years`):** Scans records older than 730 days (`heat`, `ai`, `vaccination`, `deworming`, `health`, `production`, `financial`), compresses/copies into Firestore `archived_*` cold collections (500-doc batches) & local `archived_*` Room tables, keeping active operational queries `< 50ms`.
2. **8-Point Data Integrity Audit (`Log -> Notify -> Flag -> Fix`):**
   1. *Orphaned Records* (e.g., calving missing prior AI or dead FK)
   2. *Date Conflicts* (events before `birth_date` or `calving < ai_date`)
   3. *Status Inconsistencies* (animal marked `"Dry"` yet has today's milk records, or `"Pregnant"` + `"Open"`)
   4. *Missing Expected Records* (`AI > 85 days` without PD test; pregnancy `> 40 days` overdue)
   5. *Data Quality Issues* (duplicate tags, negative numbers, broken Dam/Sire links)
   6. *Incomplete Records* (`Quick Entry` items missing optional cost/weight—feeds Data Health widget)
   7. *Soft Delete Orphans* (deleted parent with active un-deleted children)
   8. *Animal Summary Staleness* (verifies `totalCalvings`, `lactationNumber`, `lastHealthCheckDate`, and `lifetimePregnancyLossCount` match underlying rows and auto-repairs mismatches).
   *(Note: Never auto-deletes user data; writes issues to `data_integrity_log`, displays Rapid Fix cards, and invalidates stale `query_cache`.)*
