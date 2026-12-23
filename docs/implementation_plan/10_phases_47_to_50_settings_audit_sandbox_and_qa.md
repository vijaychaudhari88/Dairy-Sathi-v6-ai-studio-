# Volume 10 — Phases 47 to 50: 18 Unified Settings, 2 AM Nightly Audit, Debug Sandbox & Robolectric QA

**Phase Coverage:** Phases `47` – `50` (`20` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/10_validation_security_qa_and_build_roadmap.md §1–6`, `03 §5.2–5.3`, `01 §6`, `00 §3` (`CF-12`, `CF-14`, `CF-17`, `CF-F06`)  
**Target Outcome:** Complete **18-Category Unified Settings Hub** (`6` top-level groups matching every bound in `Ch 10 §4`), **Nightly `02:00–04:00 AM` Self-Healing 8-Point Audit & 2-Year Cold Archive Worker**, **`BuildConfig.DEBUG`-Isolated 13-Table Realistic Farm Data Generator & Clean Wipe**, Google Play Pre-Launch Policy + `<= 25 MB` APK / `< 1.8s` Baseline Profile verification, and **Comprehensive JVM Unit + Room Migration/FTS5 + Offline Chaos Playbook + Complete Canonical `testTag` Robolectric `@Config(sdk = [36])` Compose CUJ Test Playbook**.

---

## Phase 47 — Unified 18-Category Settings Hub (`6` Grouped Sections)

- **Phase Dependency Gate:** All domain modules (Phases 03–46) completed so every toggle binds to real live state.
- **Resolved Conflicts:** `CF-F06` (Consolidate overlapping Settings items from `11.4.6`, `INS v3.3.0`, `PLM v3.4.0`, `V11.10`, and `Mock Spec` cleanly into **18 Unified Categories across 6 Groups**).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `SettingsHubRoute` (#65), `FarmProfileSettingsRoute` (#66), `AlertPreferencesRoute` (#67), `QuickActionsCustomizeRoute` (#68), `BackupAndDriveRoute` (#69), `DataHealthRapidFixRoute` (#70), and all **18 Settings destinations/sub-sheets** cleanly organized under Groups **A–F**, enforcing zero dead-end toggles (every setting connects cleanly to DataStore, `UserPreferencesEntity`, `FarmerEntity`, or WorkManager).
- **Exit Gate:** Every single one of the 18 Settings screens displays real values, persists across restarts/cloud sync, enforces minimum bounds (min 2 Dashboard sections, min 3 Quick Grid tiles, `1–10` backup retention, `2–10` 30d epidemic threshold), links Conflict Courtroom (`0/7/30d`), and checks Play `AppUpdateManager`.

### Engineering & Taxonomy Contracts (`Ch 10 §4`)
- **Group A — Farm & Operational Preferences (`#1–#4`):**
  1. `Farm Profile` (`FarmProfileSettingsRoute` #66 — Photo, mandatory Owner Name, Farm Name, Village/District/State, Emergency Vet/Tech/Feed contacts, Co-op Name & Member ID, Optional Bank Ref for Loan PDFs).
  2. `Language, Display & Accessibility` (`gu`/`hi`/`en` instant switch, Sunlight / Red OLED Night / Standard Dark/Light, Font Scale `Normal/Large/XL`, Fixed `DD/MM/YYYY` & `₹1,25,000` Indian currency live preview).
  3. `Dashboard & FAB` (Density `Standard/Compact -30%/Analytics`, Reorderable sections min `2`, Alert limit `3–10` [def `6`], FAB Left/Right & `56/64.dp`, Context toggle, **Quick Actions Reorder/Toggle min `3`** on `QuickActionsCustomizeRoute` #68).
  4. `Default Form Values` (Quick/Detailed/Ask mode, Quick Breed `"Desi / Mixed"` auto-skip, Weight-based Deworming toggle, Adult deworm `45–120d` [def `90d`], Calf locked `30d`, Vaccines, Milk Default Method, Home `2.0L`, Default ₹/L, Calf feeding table, AI hours `7 AM–7 PM`).
- **Group B — Herd, Breeding, Biosecurity & Alerts (`#5–#8`):**
  5. `Alert Timing & Dry Rules` (`AlertPreferencesRoute` #67 — Vacc `1–30d`, Deworm `5–30d`, Heat `1–3d`, Calving `3–10d`, PD `60–90d` def `75d`, Dehorn start `21–56d` / hard stop `150d`, Dry Mode `Smart/Always/Passive`).
  6. `Notifications & Sound` (Lock-screen Push, 07:00 AM Digest Time, Sounds, Vibration, 3-Day Inactivity Nudge, Launcher Badge; defers to OS DND).
  7. `Breeding, Prolapse & Biosecurity` (`30d` **Herd Epidemic Alert Threshold `2–10`** [def `3`], Quarantine lock rules, Post-Loss involution defaults [`EED 60 / Mid 90 / Late 120 / Stillbirth 90`], `V11.10` Optional Detailed Bunk/BCS Close-Up toggle).
  8. `Livestock Insurance Defaults` (Premium `15d/7d`, Expiry `30d`, Govt scheme presets, Default Bank IFSC/Insurer).
- **Group C — Milk & Financials (`#9–#10`):**
  9. `Milk Tracking & Allocation` (Track A vs Track B Opt-In Individual toggle, Default Shift Times, `3x` Noon milking toggle, Co-op Format presets).
  10. `Financial Ledger & Categories` (`CategoryManagementRoute` #50, *Udhar* aging `7d/30d`, **ROI Cost Mode `Direct Only` vs `Pro-Rata ALU`**, Privacy Mask default).
- **Group D — Sync, Backup & Data Health (`#11–#14`):**
  11. `Sync & Storage` (Auto/WiFi/Manual/2 AM, Last Sync, Pending Queue count, `[Force Sync Now]`, `[View Sync Log]`, `drive.file` Media toggle).
  12. `4-Layer Backup & Restore` (`BackupAndDriveRoute` #69 — Cloud, Local SAF 2 AM, Manual AES-ZIP, Drive, `[Restore Replace/Merge]`).
  13. `Data Management & Lifecycle` (`Export-First` 2-Yr Cold Archive toggle ON, Storage slider `100MB–2GB` def `500MB`, 5-photo / 3-receipt caps, `DismissedAlertsArchiveRoute` #16).
  14. `Data Health & Integrity` (`DataHealthRapidFixRoute` #70 — Incomplete Records quick-fix, 8-Point Audit Report, **`ConflictCourtroomRoute` #18 [`Day 0 / 7 / 30` SLA status link]**, 30d Trash Bin).
- **Group E — AI, Security & Privacy (`#15–#16`):**
  15. `AI Assistant & Voice` (Voice lang, TTS speed `0.75x–1.5x`, Show English Translation, Response length, Bottom AI Tab 5 toggle, Auto-Delete `30/60/90d/Never`, 15–30d 100-Name Bank `[Update Name Bank Now]`, AI Cache stats & `[Clear AI Cache]`).
  16. `Security, Devices & Privacy` (Biometric/4-digit PIN across 5 scopes + auto-lock `Immediate/1/5/15m` + `FLAG_SECURE`, **Trusted Devices List**, Financial AI Consent + **`"View What AI Sees"`**, 2-Yr `AiHealthAudit` history, Account Delete / Factory Reset `DELETE ALL DATA` + Google re-auth + pre-wipe SAF export).
- **Group F — Support & Sandbox (`#17–#18`):**
  17. `Help, Support & About` (Offline searchable Guide `gu/hi/en`, 30 FAQs, Replay Tour, Anonymized Bug Report, App `v12.0.0.4` / Schema `v4.3`, **`"What's New"`** changelog sheet, Play **`AppUpdateManager`** check, **E&O Medical Terms of Use**, Open-Source Licenses).
  18. `Developer Sandbox & Mock Data` (Visible strictly when `BuildConfig.DEBUG` via 7-tap version unlock -> opens Phase 49 Sandbox).

### 5 Micro-Steps
1. **Step 47.1 — Build `SettingsHubRoute` (#65) Grouped Index & Group A Screens (`#1–#4`):**
   - Implement `#66` (`FarmProfileSettingsRoute`), `#68` (`QuickActionsCustomizeRoute`), and Group A screens with live Indian format preview (`DD/MM/YYYY`, `₹1,25,000`), Bank Ref input, and minimum section (`2`) / Quick Grid tile (`3`) invariants.
2. **Step 47.2 — Build Group B Settings (`#5–#8`: `#67`, Timing `21–56d`/`150d`, Post-Loss Involution, Epidemic `2–10`, Insurance):**
   - Implement `AlertPreferencesRoute` (#67) & Group B screens syncing live into `AlertEvaluator` flows, Close-Up Detailed mode toggle, Post-Loss involution clocks, and `WorkManager` channel configs.
3. **Step 47.3 — Build Group C & D Screens (`#9–#12`: `#69`, Milk Opt-In, Finance ALU, Sync Log & 4-Layer Backups):**
   - Wire Track B Individual Milk toggle, `CategoryManagementRoute`, `ConflictCourtroomRoute`, and `BackupAndDriveRoute` (#69) SAF/Drive launchers.
4. **Step 47.4 — Build Group D Lifecycle (`#13–#14`: `#70`, Conflict Courtroom `0/7/30d`) & Group E Security/AI (`#15–#16`):**
   - Wire Trash Bin restore, `DataHealthRapidFixRoute` (#70), `ConflictCourtroomRoute` `0/7/30d` link, `[Update Name Bank Now]`, `"View What AI Sees"`, Trusted Devices remote revoke, 2-Yr AI Audit Viewer, and `CF-02` Factory Reset.
5. **Step 47.5 — Build Group F Support (`#17–#18`: `"What's New"`, E&O Medical Terms, Licenses, `AppUpdateManager` & Debug Gate):**
   - Implement offline searchable FAQ/Help viewer (`gu`/`hi`/`en`), `"What's New"` release modal, E&O Medical Terms + Open-Source Licenses viewer, Play In-App Update (`FLEXIBLE`/`IMMEDIATE`) trigger, and 7-tap `BuildConfig.DEBUG` Sandbox bridge.

### Verification Matrix
- **Robolectric CUJ Test (`SettingsConsistencyTest` @ `@Config(sdk = [36])`):** Verify attempting to uncheck Quick Actions below `3` items is blocked; flip `showAiBottomTab = true` -> verify `bottom_nav_ai` appears and `top_bar_ai_btn` hides on `DashboardRoute`; verify Factory Reset requires Google re-auth + `"DELETE ALL DATA"` + exports SAF safety snapshot first.

---

## Phase 48 — Nightly `02:00 AM` Cold Archive & 8-Point Self-Healing Audit Worker

- **Phase Dependency Gate:** Phases 07, 09, 14, 43, 45 & 47 completed.
- **Resolved Conflicts:** `CF-15` (Zero Cloud Functions; client-side `WorkManager` runs Export-First 2-Year Cold Archival and 8-Point Audit deterministically offline).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `NightlyMaintenanceWorker` (periodic window `02:00–04:00 AM` local + foreground launch catch-up when `> 24h` overdue) executing **Export-First 2-Year Cold Archival** (`> 730d`), **8-Point Data Integrity Audit**, **Day-8 Grandfathered Auto-Flagger**, non-destructive Summary Counter Auto-Repair, and expired tombstone/draft/cache cleanups.
- **Exit Gate:** Nightly worker never silently deletes user records, generates pre-archive SAF/app-dir snapshots when `exportBeforeArchive == true`, logs every anomaly into `data_integrity_log`, surfaces `DataHealthRapidFixRoute` (#70), and prunes `> 30d` orphan-free tombstones, `> 7d` drafts, `> 365d` dismissed alerts, and stale AI cache partitions safely.

### Engineering & Audit Contracts (`Ch 03 §5.2–5.3`, `Ch 10 §5`)
- **Schedule Window:** Periodic `WorkManager` anchored to local `02:00–04:00 AM` (`BatteryNotLow = true`). On `AppResume`, if `now - appMetadata.lastIntegrityAuditAt > 24h`, schedules immediate low-priority catch-up.
- **2-Year Cold Archival (`> 730 days`):** Scans Heat, AI, Vax, Deworm, Health, Production, Financial rows (`> 730d`), plus Alerts (`> 6m` dismissed/resolved). Optionally exports JSON snapshot first -> moves to local `archived_*` tables & Firestore `archived_{collection}` in `500`-doc batches, stamping `appMetadata.lastAutoArchiveAt`.
- **The 8-Point Integrity Audit:**
  1. *Orphaned Child Records* (calving/treatment with missing/deleted parent).
  2. *Chronological Date Conflicts* (`eventDate < animal.dateOfBirth` or `calvingDate < aiDate`).
  3. *Status Inconsistencies* (`productionStage == DRY` with today's non-error Milk, or `Pregnant + Open` flag collision).
  4. *Missing Expected Records* (`AI > 85d` without PD, `Pregnancy > 40d` overdue).
  5. *Data Quality Issues* (duplicate tags, negative weights/totals, broken Dam/Sire links).
  6. *Incomplete Records* (`Quick Entry` omissions flagged non-punitively in `incomplete_records`, never faking `0` as missing).
  7. *Soft-Delete Parent/Child Orphans* (parent deleted `isDeleted = true` with active un-deleted children).
  8. *Animal Summary Staleness* (`totalCalvings`, `lactationNumber`, `lifetimePregnancyLossCount`, `totalMilkL` vs sum of child rows -> auto-repaired deterministically).

### 5 Micro-Steps
1. **Step 48.1 — Build `NightlyMaintenanceWorker` & 24h Foreground Catch-Up Scheduler:**
   - Wire `WorkManager` unique periodic work (`ExistingPeriodicWorkPolicy.KEEP`) + AppResume staleness detector updating `app_metadata`.
2. **Step 48.2 — Implement Export-First 2-Year Cold Archive (`archived_*`) Engine:**
   - Export pre-archive JSON snapshot before moving `> 730d` operational rows cleanly into local & Firestore archive stores (`500`-doc batches) and stamping `appMetadata.lastAutoArchiveAt`.
3. **Step 48.3 — Implement All 8 Audit Checks & `DataIntegrityLogEntity` Writer:**
   - Execute Points `1–8` in a read-consistent transaction, stamping Day-8 expired Purchase Grace placeholders `isGrandfathered = true` cleanly (`Phase 14`).
4. **Step 48.4 — Build Non-Destructive Summary Auto-Repair & `DataHealthRapidFixRoute` (#70) UI:**
   - Auto-recompute stale `AnimalEntity` counters on mismatch without touching biological inputs; render Rapid Fix Queue (`"15 vaccinations missing costs [Add Now]"`).
5. **Step 48.5 — Run Expired Tombstone (`>30d` Orphan-Proof), `FormDraft` (`>7d`), `DismissedAlert` (`>1y`) & AI Cache Purges:**
   - Enforce parent/child dependency check before hard-purging `deletion_metadata` entries (`Ch 03 §5.2`) and log reclaimed MB to `data_integrity_log`.

### Verification Matrix
- **Worker & Integrity Test (`NightlyAudit8PointTest`):** Seed (a) a cow with `lactationNumber = 1` but `2` valid Calvings, (b) an AI `90d` old with no PD, (c) a `35d`-old tombstone whose children are also `35d`-deleted, and (d) an active `10d`-old tombstone -> run `NightlyMaintenanceWorker` -> verify `lactationNumber` auto-repairs to `2`, Audit #4 logs missing PD, `35d` tombstone purges cleanly, and `10d` tombstone survives intact.

---

## Phase 49 — Debug-Only Sample Farm Generator, Google Play Audit & R8 Optimization

- **Phase Dependency Gate:** All 42 Entities & Phases 01–48 completed.
- **Resolved Conflicts:** `CF-12` (Strict **`BuildConfig.DEBUG`** isolation + `isMockData = true` + `syncStatus = EXCLUDED` so 0 bytes touch production Firestore), `CF-14` & `CF-17` (Google Play Policy compliance + `<= 25 MB` APK / `<= 250 MB` RAM / `<= 1.8s` Baseline Profile cold start).

### High-Level Milestone & Completion Gate
- **Milestone:** Build the Debug-Only Realistic **13-Table Mock Farm Generator & Clean Wipe** (`Mock Farm Sandbox` per `Mock Data Generator Upgrade Specification`), execute the pre-release **Google Play Developer Policy Audit**, and lock release R8 shrinking + **`androidx.profileinstaller` Baseline Profiles** + debug `StrictMode`.
- **Exit Gate:** Generator screen compiles/appears strictly inside `BuildConfig.DEBUG` (completely pruned in `release` APKs by R8); generated rows hard-stamp `isMockData = true` and bypass `SyncQueueDao`; `Sold-First` co-op & animal milk metrics balance consistently across 1–12m history; APK budget stays `<= 25 MB` and debug `StrictMode` reports zero main-thread disk/network violations.

### Engineering & Generator Contracts (`Ch 10 §4#18`, `Ch 10 §3,§6`)
- **Debug Sandbox Controls (`if (BuildConfig.DEBUG)` Only):**
  - Herd Size Slider (`25–300`, default `40`: `15` Cows, `10` Buffaloes, `8` Heifers, `5` Calves, `2` Bulls — Gir/Kankrej/HF Cross & Murrah/Jaffarabadi/Mehsani mix).
  - History Depth Selector (`1 / 3 / 6 / 9 / 12 months`).
  - **10 Module Toggles & 8 Stress Scenarios:** Include `Close-Up Maternity Gate`, `Repeat Breeder (>=3 AIs)`, `Twin Calving`, `Retained Placenta 18h + Prolapse`, `3-Cow 30d Herd Epidemic`, `Active Withdrawal + Mastitis Recurrence`, `Amul Spatial PDF Batch + *Udhar* Debts`, `Insurance Active Policy + Pending Claim`.
  - **`Sold-First` Math Parity:** Uses exact age-tiered calf allocation (`4.5/3.5/2.5L`), home usage (`2.0L/shift`), and Co-op rate (`₹36–68/L`) so zero artificial NaN/negative totals appear in the 20 Reports.
  - **Clean Wipe:** `[Remove Mock Data]` deletes `WHERE isMockData = 1` cleanly leaving real farmer rows untouched; `[Fresh Start]` requires typing `"DELETE"`.
- **Play & Performance Baseline:** Zero `READ_MEDIA_*` permissions, `<= 30` char `"Dairy Sathi"`, Baseline Profile (`profileinstaller`), R8 resource shrinking, debug `StrictMode` thread policy.

### 5 Micro-Steps
1. **Step 49.1 — Build `BuildConfig.DEBUG`-Guarded Developer Sandbox UI (`25–300` Herd + 8 Stress Scenarios):**
   - Hide Settings Category #18 and generator entry points strictly behind `if (BuildConfig.DEBUG)` checks.
2. **Step 49.2 — Implement Deterministic 13-Table Farm Seeder (`Sold-First` Consistent & `isMockData = true`):**
   - Generate Animals, Groups, Heats, `36h` Split/Auto-Fail AIs, PDs, Twin Calvings, Close-Ups, Loss/Epidemic, Vaccines/50-Camp/Dehorn, Treatments/Withdrawal, Bi-Monthly + Daily Milk, Categories/Transactions/*Udhar*/Feed, and Insurance Policies/Claims atomically.
   - Verify `SyncQueueDao` ignores every `isMockData = true` row.
3. **Step 49.3 — Implement `[Remove Mock Data]` & Typed `"DELETE"` `[Fresh Start]` Wipe:**
   - Provide live pre-seed preview table counts (`~1,850` records), `WHERE isMockData = 1` surgical purge, and guarded wipe.
4. **Step 49.4 — Run Google Play Developer Program Policy & Manifest Verification Checklist:**
   - Audit merged manifest, permissions (`PickVisualMedia` vs storage), `<= 30` char title (`Dairy Sathi`), zero DCL, `WorkManager` inexact alarms, and AI Medical/Privacy gates (`Ch 10 §3`).
5. **Step 49.5 — Configure Baseline Profiles (`profileinstaller`), Release R8 & Debug `StrictMode`:**
   - Add baseline profile generation rules targeting cold launch `<= 1.8s` & Herd scroll `60 FPS`; configure R8 keep rules for `kotlinx.serialization`, `PDFBox-Android`, and Firebase AI models; enable debug `StrictMode` verifying zero main-thread disk IO.

### Verification Matrix
- **Integration & Release Safety Test (`DebugSandboxAndReleaseGuardTest`):** Seed 40-cow 6-month farm -> assert `SyncQueueDao.countAll() == 0` -> run `Remove Mock Data` -> assert `0` mock rows remain across all 42 tables while pre-existing real rows remain `100%` intact; verify Release build strips sandbox completely.

---

## Phase 50 — Master Automated Verification Playbook (JVM Unit + Room + Robolectric `@Config(sdk = [36])`)

- **Phase Dependency Gate:** Phases 01–49 completed.
- **Resolved Conflicts:** Environment mandate (**Zero `adb` / Zero Android Emulator / Zero `androidTest/`**; execute all domain, DB, security, and Compose UI Critical User Journeys deterministically on the JVM via `./gradlew :app:testDebugUnitTest` with Robolectric `4.16.1` pinned to `@Config(sdk = [36])`).

### High-Level Milestone & Completion Gate
- **Milestone:** Build and run the comprehensive 5-suite automated verification matrix validating every deterministic biological equation, conflict resolution (`CF-01..CF-AI06`), Room schema/FTS5 migration, Category A–F Validation Firewall invariant, **Offline Chaos Playbook (`Ch 10 §6.3 #3`)**, and interactive Compose UI Critical User Journey across **all canonical `testTag`s (`Ch 10 §6.2`)** on `360dp` Compact and `840dp` Expanded screen sizes.
- **Exit Gate:** `100%` of unit, DAO/FTS5, worker, Offline Chaos, and Robolectric `@Config(sdk = [36])` Compose UI tests pass deterministically under `./gradlew :app:testDebugUnitTest`, and final `compile_applet` succeeds cleanly with zero warnings/regressions.

### Verification Suites Blueprint (`Ch 10 §6.2–6.3`)
1. **Suite A — Biological, Breeding & Economics Pure JVM Tests (`DairyDomainUnitTest`):**
   - Species constants (`Cow 280d / Buff 310d`), Lactation Age (`CF-HD01`), Weighted Estrus & `7 AM–7 PM` Shift Clamp, **`36h` Double-AI Split (`35h 59m`) vs Universal Auto-Fail (`36h 01m`) (`CF-B01`)**, `PLM v3.4.0` 7-type classifier, `Therapeutic_Termination` & `Mummification`, Twin Survivor branch, `V11.10` Ketosis/Dystocia, Cow-only Dehorning `28–150d` (`CF-11`), `MAX()` Milk Withdrawal (`CF-HL01`), Base-100 Health Score (`CF-HL04`), `Sold-First` Conservation, Wood's 305d & `DMI`, `COP/L` & Pro-Rata `1.0/0.5 ALU` ROI (`CF-F05`), and `INS v3.3.0` Claim FSM (`CF-F07`).
2. **Suite B — Parsers, Security Sanitizers & 24-Alert Engine Tests (`DairyParsersAndSafetyTest`):**
   - `SpatialPdfStatementParser` `(X, Y)` clustering (`±3.0 pt`) + `±₹0.05` check + `canIndex` split-can & 6-tuple dup guard (`CF-M01`).
   - `CoopSmsRegexParser` (Amul Zero-Space dual payload + colon + Gujarati SMS + year rollover).
   - `ItemFirstNoteParser` (`#Hashtag` + Gujarati ASR debris strip) & Keypad Trailing-Operator Sanitizer (`"1200 +"` -> `1200.00`).
   - `IFSC` Regex, Levenshtein `<= 2` Category Dedup (`CF-F08`), `.dsanimal` OTP Privacy Stripper, `FinancialPiiSanitizer`, `AiMathGuardParser`, Red-Cord Medical Triage & Output Filter, `AlertEvaluator` `24`-Type / Top-6 tie-breaker on `1,000+` alerts (`<= 200ms`), and `Gemini` Split-Timeout Failover (`25s/35s`, zero `CancellationException` catch).
3. **Suite C — Room Schema, `@Fts5`, Soft-Delete, Worker & Offline Chaos Tests (`DairyRoomAndWorkerTest`):**
   - All 42 Entities & 24 Compound Indexes schema validation, Cross-Script FTS (`Ganga`/`ગંગા`/`गंगा`/`GJ101` + `"Ganag"` Levenshtein `<= 1` fallback `< 50ms`), 30-Day Recursive Soft Delete & Restore, Offline-to-Cloud `LOCAL_OFFLINE_FARMER -> uid` merge, `QueryCache` 50 MB LRU eviction, and `NightlyMaintenanceWorker` 8-Point Audit.
   - **Offline Chaos Playbook (`Ch 10 §6.3 #3`):** Simulate 30 days completely offline (animals, heifer births, `36h` AIs, Co-op milk, *Udhar*, soft deletes) -> restore network -> verify Tier 1–4 `SyncQueue` deterministic drain -> inject concurrent Tablet conflict (`SOLD` vs `DECEASED`) -> resolve inside `ConflictCourtroomRoute` -> run Layer 3 SAF Export -> wipe DB -> run `Merge Restore` -> assert `SHA-256` checksum pass & `100%` record parity.
4. **Suite D — Category A–F Firewall & Zero-Trust Rule Verification (`ValidationAndSecurityMatrixTest`):**
   - Exhaustive boundary tests across all 6 Firewall categories (`Cat A..F`), PBKDF2 `5/10/15`-fail PIN Lockout & 5 Scopes, and Firestore rules unit assertions (`farmers/{uid}` owner-only, `public_reference` read-only, deny-all catch-all).
5. **Suite E — Robolectric Compose CUJs (`@Config(sdk = [36])`, `DairySathiRobolectricTest`):**
   - Verify Onboarding Gujarati -> Offline Room launch -> `DashboardRoute` (`bottom_nav_*`, `primary_orange_fab`).
   - Assert **every canonical `testTag` (`Ch 10 §6.2`)**: `bottom_nav_dashboard`, `bottom_nav_herd`, `bottom_nav_milk`, `bottom_nav_money`, `bottom_nav_ai`, `primary_orange_fab`, `top_bar_search_btn`, `top_bar_ai_btn`, `top_bar_notifications_btn`, `offline_sync_pill`, `nav_drawer_close_btn`, `animal_select_picker`, `submit_animal_btn`, `scan_qr_tag_btn`, `milk_save_btn`, `milk_pdf_import_btn`, `milk_method_ocr_tab`, `milk_copilot_confirm_all_btn`, `tx_save_btn`, `tx_category_sort_btn`, `tx_category_show_more_btn`, `calc_keypad_grid`, `debt_settle_btn`, `feed_restock_btn`, `category_merge_btn`, `heat_save_btn`, `ai_save_btn`, `pd_result_selector`, `calving_save_btn`, `closeup_report_issue_btn`, `slide_to_confirm_ration_gate`, `prolapse_emergency_btn`, `batch_health_camp_save_btn`, `health_episode_save_btn`, `insurance_policy_save_btn`, `insurance_claim_save_btn`, `insurance_claim_advance_btn`, `dashboard_alert_card_{id}`, `alert_snooze_btn`, `alert_dismiss_btn`, `epidemic_quarantine_banner`, `ai_voice_mic_btn`, `ai_send_btn`, `ai_what_ai_sees_btn`, `medical_certificate_export_btn`, `sync_conflict_merge_btn`, `emergency_crash_json_export_btn`.
   - Verify **`48.dp / 60.dp` Touch Target Bounds**, `2.0x` Font Scale zero-clipping, `BackHandler` drawers/sheets, and **`360dp` Phone BottomNav vs `840dp` Tablet NavigationRail**.

### 5 Micro-Steps
1. **Step 50.1 — Implement Suite A (`DairyDomainUnitTest`) Covering Herd, Breeding, Health, Milk & Finance Math:**
   - Parametrize species (`Cow`/`Buffalo`) and conflict edge cases (`35.9h` vs `36.1h`, `150d` vs `151d`) cleanly in JUnit 4.
2. **Step 50.2 — Implement Suite B (`DairyParsersAndSafetyTest`) for PDF, SMS, `#Hashtag`, MathGuard & AI Safety:**
   - Add golden test fixtures for zero-space Amul SMS, Gujarati ASR strings, scrambled `(X,Y)` coordinates, and medical output interception strings.
3. **Step 50.3 — Implement Suite C (`DairyRoomAndWorkerTest`) for 42-Table DB, FTS5, Tombstones, 2 AM Audit & Offline Chaos:**
   - Run under Robolectric Application context (`@Config(sdk = [36])`) testing WAL, Room transactions, `DeletionMetadata`, `WorkManagerTestInitHelper`, and the full **30-Day Offline Chaos -> Sync -> Conflict Courtroom -> SAF Restore** end-to-end replay.
4. **Step 50.4 — Implement Suite D (`ValidationAndSecurityMatrixTest`) for Firewall Categories A–F, PBKDF2 & Firestore Rules:**
   - Assert every Category A–F rejection/warning/cascade code maps to localized user-friendly string resources with zero raw SQL/HTTP jargon.
5. **Step 50.5 — Implement Suite E (`DairySathiRobolectricTest`) Canonical `testTag`s & Responsive CUJs:**
   - Assert `composeTestRule.waitForIdle()` before every assertion; verify all **47** canonical `testTag` classes, minimum `48.dp` bounds, `2.0x` font scaling, and `Compact` vs `Expanded` `BoxWithConstraints` responsiveness, then run `./gradlew :app:testDebugUnitTest` + `compile_applet`.

### Verification Matrix
- **Final Release Readiness Gate:**
  - `./gradlew :app:testDebugUnitTest` -> `100%` tests PASS across Suites A–E (`0` skipped critical security/math specs).
  - `compile_applet` -> Build PASS (`release` & `debug` APK shrink limits `<= 25 MB` verified).
