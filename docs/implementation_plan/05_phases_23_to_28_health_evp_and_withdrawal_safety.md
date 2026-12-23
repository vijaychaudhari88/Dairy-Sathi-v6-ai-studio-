# Volume 05 — Phases 23 to 28: Preventive Health, `Sick Bay`, Withdrawal Safety, Health Score & EVP

**Phase Coverage:** Phases `23` – `28` (`30` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/06_health_veterinary_and_milk_safety.md`, `09 §8`, `10 §1` (`CF-11`, `CF-HL01` – `CF-HL05`)  
**Target Outcome:** Complete preventive and clinical veterinary subsystem featuring 10-vaccine protocol scheduling + **50+ Animal Mass Batch Camp atomic writer**, Calf 7-dose intensive deworming (`Oral Drench`/`Bolus`/`Injection`/`Pour-On`, Weight-Based Dosing, `Oxfendazole 96h`) & early-pregnancy Albendazole guard, **Cow-Only (`28–150d`) Dehorning** (`DehorningListRoute` #33, `<=14d` Chemical Paste vs `Hot Iron` pre-28d rule, pain-relief `"I CONFIRM"`), parent `HealthEpisode` + child `TreatmentRecord` (with `prolapseType` sync, condition-filtered symptoms, `>103°F` escalation vs `>104°F` EVP block) inside **`Sick Bay`**, **24h Severe Untreated Escalation (`Alert #14`)**, `MedicineInventory`, Quarantine propagation, **`MAX()` Milk Withdrawal Safety Lock**, **Base-100 Health Score**, and bundled **Offline `500 KB` ICAR/NDDB EVP Handbook (`@Fts5` + 30d cloud delta sync)**.

---

## Phase 23 — Vaccination Protocol Engine & 50+ Animal Mass Batch Camp Writer

- **Phase Dependency Gate:** Phase 06, Phase 11 & Phase 13 completed.
- **Resolved Conflicts:** `Ch 06 §1.2` (Batch camp creates **1 parent `batchCampId`**, **$N$ individual `VaccinationEntity` rows**, and **1 consolidated Expense transaction** to prevent ledger pollution).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `assets/knowledge/vaccination_protocols.json`, `VaccinationFormRoute` (#35, with 21-day Calf FMD Booster logic), `VaccinationListRoute` (#31), and the 3-step `BatchHealthCampRoute` (#36, `testTag = "batch_health_camp_save_btn"`) supporting 50+ cattle in one atomic Room transaction.
- **Exit Gate:** Brucellosis vaccine (`4–8m` Female Calves Only) hard-blocks Pregnant cows and Males during both individual and batch eligibility screening; 50-cow FMD camp creates `50` individual `VaccinationEntity` records, decrements vial stock by `(doseMl * 50)`, and creates `1` summary expense.

### Engineering & Domain Contracts
- **Bundled Protocol Matrix (`vaccination_protocols.json` `Ch 06 §1.1`):**
  - `FMD`: `> 4m` Cattle & Buffalo, Bi-annual (`180d`) + **auto-schedules `21-day` Calf Booster** if `doseNumber == 1 && ageDays < 365`.
  - `HS` & `BQ`: `> 6m` All, Annual (`365d`, pre-monsoon May–Jun).
  - `BRUCELLOSIS` (`Strain 19 / RB51`): **Female Calves (`4–8m`) ONLY**, Lifetime (`nextDueDate = null`); **HARD BLOCK on Pregnant cows & Males**.
  - `LSD` (`365d`, `> 4m`), `PPR` (Buffalo regional), `THEILERIOSIS` (Crossbred calves `@ 3m`), `RABIES`/`IBR`/`ANTHRAX`/`TB`/`MASTITIS` (`365d` editable), `OTHER` (`<= 50 chars`).
- **Atomic Batch Camp (`BatchCampWriter`):** Single Room `@Transaction` tagging `batchCampId`: inserts $N$ `VaccinationEntity` rows, inserts `1` `TransactionEntity` (`Veterinary & Health > Vaccination`), decrements `MedicineInventoryEntity.stockQuantity`, clears `VACCINATION_DUE`, schedules next/booster alerts, and logs 1 summary `ActivityEntity`.

### 5 Micro-Steps
1. **Step 23.1 — Bundle `vaccination_protocols.json` & Protocol Eligibility Evaluator:**
   - Load JSON offline into memory on `Dispatchers.IO`; implement `ProtocolEligibilityEngine.isEligible(animal, vaccineType, doseNumber)` returning `ELIGIBLE`, `WARN_UNDER_TREATMENT`, or `HARD_BLOCK_CONTRAINDICATED(reason)`.
2. **Step 23.2 — Build Individual `VaccinationFormRoute` (#35), `VaccinationListRoute` (#31) & 21-Day Calf FMD Booster:**
   - Wire `<AnimalSelect(VACCINATION)>` showing `Last Vacc: [Date]`; enforce Category D ±1d duplicate vaccine check and Category A future/`< DOB` block. Auto-calculate `+21d` booster for first-dose calves `< 1 yr` on FMD; build filterable `VaccinationListRoute`.
3. **Step 23.3 — Build `BatchHealthCampRoute` (#36) Steps 1–2 (Protocol Header & Smart Cohort Selector):**
   - Implement Group/Shed quick-select (`CustomGroups`) and bulk checklist cards showing individual status tags.
4. **Step 23.4 — Enforce Pregnant-Cow Brucellosis Contraindication & Severe-Illness Amber Deselection:**
   - Automatically deselect & lock Pregnant animals on Live Brucellosis camps with red contraindication chips; flag active severe `HealthEpisode` animals amber.
5. **Step 23.5 — Build All-or-Nothing 50+ Batch `@Transaction` Writer & `10s` Rollback Undo:**
   - Execute atomic $N$-row `VaccinationEntity` insert + `1` aggregated Expense + Inventory deduction + `BatchRollbackSnapshot` (`10s` Undo).

### Verification Matrix
- **Room & Contraindication Test:** Select a Pregnant adult cow `"Lakshmi"` and a `5`-month female calf `"Gauri"` in a `BRUCELLOSIS` Batch Camp -> assert `"Lakshmi"` is hard-blocked (`HARD_BLOCK`) and `"Gauri"` succeeds with `nextDueDate = null`; run 50-cow `FMD` camp -> assert `50` `VaccinationEntity` rows and exactly `1` `TransactionEntity` row exist.

---

## Phase 24 — Deworming Engine (7-Dose Calf Intensive & Anthelmintic Rotation)

- **Phase Dependency Gate:** Phase 06 & Phase 11 completed.
- **Resolved Conflicts:** `CF-HL02` (Elevated confirmation warning before dismissing `DEWORMING_DUE` on breeding females), `Ch 06 §2.1` (Fixed 30d calf schedule adjusting from *actual administration date*; Weight-Based Dosing option; 4 Administration Methods; exact **`Oxfendazole` `96h / 4d`** withdrawal).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `DewormingFormRoute` (#37) and `DewormingListRoute` (#32) featuring the **Calf Intensive (`0–6m`) Locked 7-Dose Schedule (`Dose X of 7`)**, dynamic missed-dose recovery shifting, Adult `90d` maintenance transition, 4 Administration Methods, Weight-Based `ml` dose helper (`Settings #4`), Anthelmintic Drug-Class Rotation prompts, and **`< 45d` Pregnancy Albendazole Teratogenic Guard**.
- **Exit Gate:** Calves `<= 180d` lock `Repeat Interval = 30 days (Fixed)` and render the `Dose X of 7` bar; giving `Albendazole` to a cow confirmed `< 45d` pregnant fires the urgent teratogenic warning dialog; default withdrawal hours (`Oxfendazole 96h`, `Ivermectin 28d`, etc.) propagate into Phase 27.

### Engineering & Domain Contracts
- **Calf Intensive Timeline (`<= 180d`):** Milestones mapped to DOB: **Day 15 (#1), 30 (#2), 60 (#3), 90 (#4), 120 (#5), 150 (#6), 180 (#7)**. Next due shifts dynamically from actual admin date (`actualAdminDate + 30d`, labeled `"Schedule adjusted for late Dose X"`). After Dose 7 / `> 180d` -> Adult Maintenance (`90d` default, `45–120d` configurable).
- **Administration Methods & Weight Dosing (`Ch 06 §2.1`):**
  - Routes (`route`): **`Oral Drench`**, **`Bolus`**, **`Injection`**, **`Pour-On`**.
  - Optional Weight-Based Dosing toggle (`Settings #4`): auto-computes suggested `ml/tablets` from `animal.currentWeightKg` (live/girth-tape) × label rate.
- **Anthelmintic Drug Classes & Exact Default Withdrawals (`Ch 06 §2.1`):**
  - *Benzimidazoles:* `Albendazole` (`96h / 4d`), `Fenbendazole` (`144h / 6d`), **`Oxfendazole` (`96h / 4d`)**.
  - *Macrocyclic Lactones:* `Ivermectin` (`28d`).
  - *Imidazothiazoles:* `Levamisole` (`48h / 2d`).
- **Safety Rules:** Same-class consecutive use -> `"Salt Rotation Prompt"`; `isPregnantConfirmed && gestationDays < 45 && medicine == Albendazole` -> Category B Teratogenic Warning recommending `Fenbendazole`.

### 5 Micro-Steps
1. **Step 24.1 — Build Calf `Dose X of 7` Progress Bar, 30-Day Lock & Route/Weight Controls (`DewormingFormRoute` #37 / `DewormingListRoute` #32):**
   - Detect `ageDays <= 180`; lock interval UI control read-only at `30d` and track `doseSequenceNumber` `1..7`; add Administration Method (`Oral Drench`, `Bolus`, `Injection`, `Pour-On`) and `Settings #4` Weight-Based Dosing toggle.
2. **Step 24.2 — Implement Late-Dose Dynamic Shift & Adult `90d` Maintenance Transition:**
   - Recalculate `nextDueDate = dewormingDate + 30d` (Calf) or `+ adultDewormingIntervalDays` (Adult) cleanly after Dose 7.
3. **Step 24.3 — Build Anthelmintic Salt-Rotation Analyzer:**
   - Query animal's latest `DewormingEntity`; map medicine to chemical class; emit non-blocking amber rotation prompt on consecutive class repeat.
4. **Step 24.4 — Implement Early-Pregnancy (`< 45d`) Albendazole Teratogenic Dialog:**
   - Join `ai_records` to compute gestation age when `isPregnantConfirmed == true`; display switch-to-`Fenbendazole` vs Vet-Approved override dialog.
5. **Step 24.5 — Propagate `milkWithdrawalUntil` (`Oxfendazole 96h` Aligned), Inventory Deduction & `CF-HL02` Hook:**
   - Compute `dewormingDate + withdrawalHours` (`Oxfendazole 96h`, `Albendazole 96h`, `Fenbendazole 144h`, `Levamisole 48h`, `Ivermectin 28d`), trigger Phase 27 `MAX()` lock update, deduct inventory, and schedule `DEWORMING_DUE (-5d)`.

### Verification Matrix
- **Unit Test (`DewormingScheduleTest`):** Log Dose 2 late at Day `42` -> verify Dose 3 due locks to Day `72` (`+30d`) rather than Day `60`; log `Albendazole` on Day `25` Pregnant cow -> assert `TERATOGENIC_WARNING` fires; verify `Oxfendazole` stamps `+96h` (`4d`) and `Ivermectin` stamps `+28d` `milkWithdrawalUntil`.

---

## Phase 25 — Cow-Only Dehorning Welfare Module (`28–150d`)

- **Phase Dependency Gate:** Phase 06 & Phase 11 completed.
- **Resolved Conflicts:** `CF-11` & `CF-HL03` (Buffalo calves strictly excluded; Cow calves `0–27d` pre-window distinguishing `Chemical Paste <= 14d (2w)` optimal vs `Hot Iron` *"below 4-week minimum"* warning, `28–56d` Green, `57–84d` Amber, `85–150d` Red Surgical Caution, `> 150d` Hard Stop & alert expiration; mandatory Pain Relief `"I CONFIRM"` friction on `None`), `CF-HL02` (Female cow calf alert non-dismissible; Male dismissible).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `DehorningFormRoute` (#38) and **`DehorningListRoute` (#33)** strictly enforcing Cow-only (`28–150d`) age bands, `0–27d` method-specific guidance (`Chemical Paste <= 14d` vs `Hot Iron` 4-week minimum warn), one-time uniqueness, pain-management welfare confirmation, batch multi-calf disbudding (`Veterinary & Health > Dehorning`), and automatic Day-150 alert expiration.
- **Exit Gate:** Buffalo calves never appear in Dehorning pickers or alerts; Cow calves `> 150d` fail Category A Hard Block; selecting `Pain Management = None` requires typing `"I CONFIRM"` before saving; batch disbudding creates `Veterinary & Health > Dehorning` auto-expense cleanly.

### Engineering & Domain Contracts
- **Strict Eligibility Matrix (`Ch 06 §3`):**
  - `species == BUFFALO` -> **Category A Hard Block**.
  - Existing `DehorningEntity` for `animalId` -> **Category E Duplicate Block**.
  - Age `0–27d`: **`Chemical Paste` (`<= 14d / 2w` optimal)** vs **`Hot Iron` (warns `"below 4-week minimum — defer to Day 28"`)**.
  - Age `28–56d (4–8w)`: 🟢 **Green (`Optimal`)**.
  - Age `57–84d (8–12w)`: 🟡 **Amber (`Upper Optimal — Hot Iron`)**.
  - Age `85–150d (12–21w)`: 🔴 **Red (`Suboptimal — Vet/Surgical Advised`)**.
  - Age `> 150d`: 🚫 **Hard Stop (`Licensed Veterinary Surgery Required`)** & auto-archives `DEHORNING_DUE`.
- **Mandatory Pain Welfare Check:** Options `Local Anesthesia`, `Sedation + Local`, `Meloxicam`, `None`. Choosing `None` triggers typing `"I CONFIRM"` inside a red Welfare Friction Dialog.

### 5 Micro-Steps
1. **Step 25.1 — Enforce Buffalo Exclusion, One-Time Lock, `DehorningListRoute` (#33) & `<AnimalSelect(DEHORNING)>`:**
   - Filter exclusively `species == COW && ageDays <= 150 && notDehorned` (default quick chip `6–16 weeks`); build **`DehorningListRoute` (#33)** showing eligible cow calves by traffic-light age band.
2. **Step 25.2 — Implement 4-Tier Traffic-Light Age Bands & `0–27d` Method-Aware Guidance Card:**
   - Branch `0–27d` banner cleanly (`Chemical Paste <= 14d` optimal vs `Hot Iron` *"below 4-week minimum"* warning) and adapt live color cards (`28–56d` Green .. `>150d` Hard Stop).
3. **Step 25.3 — Wire `+28d` Auto-Alert Scheduling & Day-150 Auto-Expiration Check:**
   - Spawn `DEHORNING_DUE` on Cow Calf calving/creation; auto-expire whenever `ageDays > 150` inside `AlertEvaluator` and nightly worker.
4. **Step 25.4 — Build Mandatory Pain-Management Selector & `"I CONFIRM"` Welfare Modal:**
   - Require explicit pain relief selection; block save on `None` behind typed `"I CONFIRM"` welfare modal (`CF-HL03`).
5. **Step 25.5 — Support Batch Multi-Calf Disbudding (`DehorningFormRoute` #38) & `Dehorning` Expense Link:**
   - Allow selecting multiple eligible `6–16w` cow calves cleanly inside `DehorningFormRoute` and log consolidated **`Veterinary & Health > Dehorning`** expense (`isAutoGenerated = true`).

### Verification Matrix
- **Unit & UI Test (`DehorningWelfareTest`):** Assert Buffalo calf receives `CAT_A_SPECIES_BLOCKED`; assert `151`-day Cow calf fails save & expires alert; assert `10`-day calf passes `Chemical Paste` cleanly while firing warn on `Hot Iron`; assert selecting `None` pain relief blocks Save button until `"I CONFIRM"` is typed.

---

## Phase 26 — Parent `HealthEpisode` / Child `TreatmentRecord`, `Sick Bay`, 24h Alert & Pharmacy

- **Phase Dependency Gate:** Phase 13, Phase 15 & Phase 22 completed.
- **Resolved Conflicts:** `CF-HL05` (Parent `HealthEpisodeEntity` + Child mutable `TreatmentRecordEntity` with transparent 1:1 auto-episode for single visits), `CF-HL02` (Routine `>14d` follow-up dismissible with reason; **24h Severe Escalation** strictly snooze-only).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `HealthTreatmentFormRoute` (#39, `testTag = "health_episode_save_btn"`), `HealthTreatmentListRoute` (#34, **`Sick Bay` Dashboard**), **24-Hour Untreated Severe Escalation (`Alert #14`, repeating 12h)**, **180-Day Chronic Mastitis Recurrence Detector**, Outcome `DIED -> Deceased Archive` Cascade, Phase 22 **`TreatmentRecordEntity.prolapseType`** emergency bridge, dynamic per-condition symptom chips, `>103°F` escalation vs `>104°F` EVP block distinction, and **`MedicineInventoryEntity` Open-Vial Fractional Deduction** (`MedicineInventoryRoute` #40).
- **Exit Gate:** Farmers log a quick symptom case in `< 15s`, append daily antibiotic vials inside `Sick Bay`, see `Alert #14` trigger red if `Severe/Critical` stays untreated 24h, automatically invoke Phase 22 Uterine Prolapse Emergency when `prolapseType == UTERINE` is logged, and track open vial `ml` balances with Expiry & `<= 20%` low-stock alerts.

### Engineering & Data Contracts
- **Episode + Child Treatment Schema (`Ch 06 §4.1`):**
  - `HealthEpisodeEntity`: `conditionName` (`Mastitis`, `Diarrhea/Scours`, `Fever/Pyrexia`, `Ketosis/Milk Fever`, `Metritis`, `Foot Rot`, `Bloat`, `Pneumonia`, `LSD`, `Anemia`, `Injury/Wound`, `Heat Stress`, `Prolapse`, `Other`), `onsetDate`, `severity` (`MILD`/`MODERATE`/`SEVERE`/`CRITICAL`), `primaryTreatmentType` (`EVP`/`VETERINARY`/`COMBINED`/`MONITORING`), `outcome` (`ONGOING`/`RECOVERING`/`RESOLVED`/`CHRONIC`/`DIED`/`EUTHANIZED`), `totalEpisodeCost` (auto-summed across children), `activeWithdrawalUntil`.
  - `TreatmentRecordEntity`: Linked `episodeId`, `treatmentDate`, `medicationName`, `inventoryItemId?`, `dosageQuantity`, `dosageUnit`, `route`, `milkWithdrawalDays`, `milkWithdrawalUntil`, `isCloseUpAnomaly`, **`prolapseType` (`NONE`/`VAGINAL`/`CERVICAL`/`UTERINE`)**, `evpProtocolId?`, `visitOrMedicineCost`.
- **Dynamic Symptoms, Temperature Thresholds & Recurrence Rules (`Ch 06 §4.3`):**
  - *Dynamic Per-Condition Symptom Chips:* Selecting `Mastitis` surfaces (`Swollen Quarter`, `Clots/Flakes`, `Watery/Bloody Milk`, `Warm Udder`, `Drop in Yield`); selecting `Fever` surfaces (`Off Feed`, `Shivering`, `Rapid Breathing`, `Dry Muzzle`, `Sunken Eyes`), etc.
  - *Temperature Rules:* **`> 103°F`** triggers red `"Escalate to Vet if fever > 103°F or no gain in 24–48h"` banner; **`> 104°F`** triggers **Hard EVP Exclusion Block** (`Phase 28`).
  - **`Alert #14` (`SEVERE_HEALTH_NO_TREATMENT`):** Fires Red Non-Dismissible every `12h` if `severity IN (SEVERE, CRITICAL)` and `24h` elapsed since `onsetDate` with zero treatments/costs/outcome transitions.
  - **Mastitis Recurrence:** `>= 2` distinct `Mastitis` episodes in 180d -> Amber hygiene/CMT banner; `>= 3` -> chronic systemic alert in Profile & AI Summary.
- **`MedicineInventoryEntity` Fractional Stock Deduction:**
  - Validate `expiryDate < today` -> Red Warning; `stockQuantity < dosageUsed` -> Out-of-Stock override prompt; `newStock <= 0.20 * initialStock` -> Low Stock alert.

### 5 Micro-Steps
1. **Step 26.1 — Build Dual-Mode `HealthTreatmentFormRoute` (#39), Condition-Filtered Symptoms & `prolapseType` Bridge:**
   - Quick mode requires only Animal, Condition, dynamically filtered condition-specific symptom(s), and Severity (`MONITORING` default). Detailed adds temp (`>103°F` escalate / `>104°F` EVP block), weight, `prolapseType` (`NONE`/`VAGINAL`/`CERVICAL`/`UTERINE` routing directly to Phase 22 Emergency Overlay!), EVP integration, Multi-Medicine Picker, Follow-up, Cost & 5 photos.
2. **Step 26.2 — Build `Sick Bay` Dashboard (`HealthTreatmentListRoute` #34) & 1-Tap `[+ Add Daily Treatment]`:**
   - Sort `ONGOING` / `RECOVERING` cases by Severity DESC (`"Ganga — Mastitis (Day 3)"`); pre-link `episodeId` cleanly when logging daily follow-ups, atomically summing `totalEpisodeCost`.
3. **Step 26.3 — Implement `WorkManager` 24-Hour Untreated Severe Escalation (`Alert #14`) & `>14d` Review:**
   - Schedule 24h verification check on Severe/Critical episode save; repeat 12h non-dismissibly until treatment/outcome logged; fire dismissible `>14d` chronic check.
4. **Step 26.4 — Implement Chronic Mastitis Detector & Outcome `DIED` / Reversal Cascade:**
   - Query 180d Mastitis count on save; hook `outcome == DIED / EUTHANIZED` directly into Phase 15 Deceased Cascade (and allow `Died -> Recovered` restoration with `Activity` audit).
5. **Step 26.5 — Build `MedicineInventoryRoute` (#40) & Open-Vial Atomic Deduction Repository:**
   - Implement catalog CRUD, expiry badge alerts, `20%` low-stock threshold alerts, and `@Transaction` deduction on Treatment/Vax/Deworming save.

### Verification Matrix
- **Room & Inventory Test:** Create `100 ml` `Melonex` vial (`expiry = +90d`) -> log 3 daily treatments of `15 ml` + `30 ml` + `38 ml` -> assert `stockQuantity == 17.0 ml`, `totalEpisodeCost` sums all 3 treatments, and `LOW_STOCK` triggers at `<= 20.0 ml`. Verify `24h` worker raises `Alert #14` on untreated `CRITICAL` fever and `prolapseType = UTERINE` opens Phase 22 emergency triage.

---

## Phase 27 — Contagious Quarantine Biosecurity & `MAX()` Milk Withdrawal Safety Lock

- **Phase Dependency Gate:** Phase 22, Phase 24 & Phase 26 completed.
- **Resolved Conflicts:** `CF-HL01` & `CF-M03` (**Concurrent `MAX()` Date Lock**: Hard-block `Milk Sold` on individuals under active withdrawal while **explicitly allowing `Waste (WITHDRAWAL)`** logging so lactation analytics remain accurate; show Urgent Warning banner during Co-op Farm Bulk entry).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement Contagious Quarantine automation (`QuarantineListRoute` #41) and the concurrent **`MAX()` Milk Withdrawal Safety Engine** synchronized across Deworming, Clinical Treatments, Animal Profiles, and Milk Entry forms.
- **Exit Gate:** Concurrent treatments never shorten an existing longer withdrawal lock; `Milk Sold` is hard-blocked on withdrawn cows while `Waste (WITHDRAWAL)` saves cleanly; contagious diagnoses (`FMD`, `LSD`, `Brucellosis`, `Anthrax`, `Rabies`, `TB`) propagate the `☣️ QUARANTINE` badge herd-wide.

### Engineering & Domain Contracts
- **Concurrent Withdrawal Formula (`Ch 06 §6.2`):**
  $$\text{newMilkSafeDate} = \max(\text{animal.activeMilkSafeDate} \text{ ?: } 0,\; \text{treatmentDate} + \text{withdrawalDays})$$
  `animal.withdrawalSource = recordId / medicationName` producing the maximum date.
- **Quarantine Triggers:** Condition in `{FMD, LSD, BRUCELLOSIS, ANTHRAX, RABIES, TB}`, `PLM` Brucellosis Positive (`Phase 22`), or manual Sick Bay / Group (`Quarantine Pen`) toggle -> sets `animal.quarantineFlag = true`, surfaces Red **`☣️ QUARANTINE`** banner on Card 1, Herd Cards, & Dashboard Counter, and locks non-dismissible isolation alert until `quarantineEndDate` + vet clearance.

### 5 Micro-Steps
1. **Step 27.1 — Implement Auto-Contagious & Manual Quarantine State Machine (`QuarantineListRoute` #41):**
   - Trigger `quarantineFlag = true` automatically on notifiable disease saves; build Biosecurity Shed list & Vet Clearance release workflow.
2. **Step 27.2 — Propagate Red `☣️ QUARANTINE` Chip & Isolation Lock Across UI:**
   - Render prominent chip on Dashboard Counter, `AnimalsListRoute`, `<AnimalSelect/>`, and `AnimalProfileRoute` Card 1.
3. **Step 27.3 — Build Concurrent `MAX()` Withdrawal Recalculator across Deworming & Treatments:**
   - Execute deterministic `maxOf` recomputation whenever a Deworming or Treatment is inserted, edited, or soft-deleted so edits cleanly shorten/extend `activeMilkSafeDate` accurately.
4. **Step 27.4 — Wire Persistent Withdrawal Lock Banner & Individual `Milk Sold` Hard-Block:**
   - Render `"🥛 MILK WITHDRAWAL ACTIVE — Safe after DD/MM/YYYY (X days left)"` on Card 1 & Card 5; block `Sold` selection in Phase 30 Milk Entry while offering 1-tap `WASTE(WITHDRAWAL)` / `CALF_FEED` logging.
5. **Step 27.5 — Wire Co-op Bi-Monthly Milk Warning for Active Herd Withdrawals:**
   - Query active withdrawn cows inside Phase 29 Co-op form (`"2 cows are in withdrawal — verify withheld milk is logged under Waste"`).

### Verification Matrix
- **Unit & Integration Test (`WithdrawalLockMaxTest`):** Give `Fenbendazole (6d)` on Day 1 -> safe Day 7; give `Meloxicam (4d)` on Day 2 -> safe date stays Day 7 (`max(7, 6)`); give `Ivermectin (28d)` on Day 3 -> safe jumps to Day 31 (`max(7, 31)`); soft-delete Day 3 `Ivermectin` -> safe date cleanly reverts to Day 7!

---

## Phase 28 — Composite Health Score (0–100) & Offline ICAR EVP Handbook

- **Phase Dependency Gate:** Phases 23–27 completed.
- **Resolved Conflicts:** `CF-HL04` (**Base-100 Deduction Engine** paired with compliance summary % indicator), `Ch 06 §7.2` (Hard-Coded EVP Medical Exclusion Gatekeeper).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the **Base-100 Composite Health Score** circular gauge & `+10` CTA Breakdown Sheet inside Animal Profile Card 5, and bundle the offline **ICAR/NDDB Ethno-Veterinary Practices (`assets/knowledge/evp_protocols.json`, ~500 KB, ~200 entries + 30d Firestore `/public_reference/` delta sync)** `@Fts5` searchable handbook (`EvpKnowledgeBaseRoute` #63) with ICAR % Efficacy Badges governed by the Hard-Coded Medical Exclusion Firewall.
- **Exit Gate:** Health Score recomputes in `< 10ms` and invalidates immediately on any health write; searching `"હળદર"` or `"Mastitis"` returns validated EVP cards with ICAR badges (`92.09% Mastitis`, `97.41% Diarrhea`, `97.79% Pyrexia`) `< 50ms` offline; EVP recommendations **strictly block** on `Severe/Critical` cases, Notifiable Diseases, Prolapse, Bloat, Milk Fever, or Fever `> 104°F`.

### Engineering & Clinical Contracts
- **Base-100 Deduction Engine (`HealthScoreCalculator`, `24h` `QueryCache` TTL):**
  - Start `100` -> Active `HealthEpisode` (`-20`), Chronic Episode (`-15`), Recovered within 30d (`-5`), Each Overdue Mandatory Vaccine missed past `±7d` (`-10`), Overdue Deworming (`-5`), High Disease Incidence `> 3` episodes in 12m (`-10`), Delayed Recovery (`-5`) -> Clamp `0..100`.
  - Color Tiers: `90–100` 🟢 Excellent, `75–89` 🟡 Good, `60–74` 🟠 Fair, `< 60` 🔴 Poor.
- **Bundled `assets/knowledge/evp_protocols.json` (~500 KB, ~200 ICAR/NDDB Entries):**
  - Seeded into `evp_protocols_cache` + `evp_protocols_fts` on first DB open; syncs deltas online every `30d` from Firestore `/public_reference/evp_protocols`.
  - Renders verified ICAR field validation chips: e.g., **`"92.09% Validated — Mastitis"`**, **`"97.41% Validated — Diarrhea"`**, **`"97.79% Validated — Pyrexia"`**.
- **Hard-Coded EVP Medical Gatekeeper (`EvpSafetyGatekeeper`, Non-Overridable):**
  - **NEVER** suggest EVP remedies when: (1) `severity IN (SEVERE, CRITICAL)` -> emit `"🚨 URGENT: Contact veterinarian immediately"`, (2) Notifiable Contagious Diseases (`FMD, Anthrax, Brucellosis, LSD, Rabies, TB`), OR (3) Surgical/Metabolic Emergencies (`Prolapse, Fractures, Acute Bloat, Milk Fever, Snake Bite, Downer Cow, Fever > 104°F, Off-feed > 24h`).
  - Every EVP view pins a non-dismissible Liability Footer & Red Escalation Box (`"Escalate if fever > 103°F or no gain in 24–48h"`).

### 5 Micro-Steps
1. **Step 28.1 — Implement Base-100 `HealthScoreCalculator` & Cache Invalidation Hooks:**
   - Hook DAO writes across Vaccination, Deworming, Dehorning, and HealthEpisodes to purge `HEALTH_SCORE` cache keys cleanly.
2. **Step 28.2 — Build Card 5 Circular Score Gauge & Interactive Breakdown Sheet:**
   - Render Canvas progress arc + clickable deduction breakdown (`"-10: FMD Overdue -> [Record FMD Now]"`).
3. **Step 28.3 — Bundle `assets/knowledge/evp_protocols.json` (~500 KB / ~200 Entries), `evp_protocols_fts` & 30d Sync:**
   - Seed `evp_protocols_cache` + `@Fts5` virtual index supporting English, Gujarati, Hindi, and herb keywords (`Turmeric / હળદર`, `Cumin / જીરું`); sync 30d deltas from Firestore `/public_reference/evp_protocols`.
4. **Step 28.4 — Build `EvpKnowledgeBaseRoute` (#63), ICAR `%` Badges, Calf/Adult Scaler & `[Use This Protocol]`:**
   - Render ICAR efficacy chips (`92.09% Mastitis`, `97.41% Diarrhea`, `97.79% Pyrexia`), dynamically scale ingredient weights by `Calf` vs `Adult`, and embed 1-tap auto-fill inside `HealthTreatmentFormRoute` (`EVP` / `Combined` mode).
5. **Step 28.5 — Enforce Hard-Coded EVP Medical Gatekeeper (`>104°F` Block) & Non-Dismissible Liability Banner:**
   - Gate form cards and Phase 46 Gemini prompts through `EvpSafetyGatekeeper` so prohibited conditions strictly suppress herbal mixes and display Emergency Vet contacts (`>103°F` escalate / `>104°F` block).

### Verification Matrix
- **Unit & FTS5 Test (`HealthScoreAndEvpTest`):** Assert `Active Mastitis (-20) + 1 Overdue FMD (-10) + Overdue Deworm (-5) = 65 (🟠 Fair)`; verify `EvpSafetyGatekeeper` blocks Mastitis `CRITICAL`, `Fever 104.5°F`, or `Acute Bloat` from returning herbal steps; benchmark Gujarati `@Fts5` query `"હળદર"` `< 50ms`.
