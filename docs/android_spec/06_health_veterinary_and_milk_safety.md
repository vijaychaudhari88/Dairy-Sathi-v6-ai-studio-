# 06. Health, Veterinary, EVP & Milk Withdrawal Safety Spec (Dairy Sathi — Native Android)

> **Primary Canonical Sources:** `11.4.6` (§11.2 Health Forms, §18, Universal Dismissal), `Dairy Sathi NotebookLM TSD.md` (§36 Vaccination, §37 Deworming, §38 Sick Bay/Episodes, §40–41 Health Register & Health Score, §56 Dry/Health, §67 EVP Knowledge Base, §86 Batch Operations), `Dairy Sathi Master PRD 2.md` (Part 24 Inventory), `5. Gemini-Dairy Sathi NotebookLM 5 Business validation Rules.md` (Dehorning, Calf Deworming, 24h Escalation, Milk Withdrawal).
> **Android Architecture Alignment:** Kotlin Coroutines + Room `@Transaction` atomic batch writers + WorkManager reminders + Bundled offline EVP JSON Asset (`assets/knowledge/evp_protocols.json` + Firestore delta sync) + `Firebase.ai` Tier 1 Triage with Medical Liability Guardrails.

---

## 1. Preventive Health: Vaccination Engine & Mass Camp Writer

### 1.1 Protocol Schedule Catalog (`vaccination_protocols.json`)
Bundled locally in `assets/knowledge/vaccination_protocols.json` (zero-latency offline evaluation) and updated silently on launch if a newer protocol version is published:

| Vaccine / Disease | Target Group (`species` / `age` / `gender`) | Frequency / Calendar | Mandatory Status | Default Next Due Interval |
|---|---|---|---|---|
| **FMD** (Foot & Mouth Disease) | All Cattle & Buffalo `> 4 months` | Bi-annual (`Feb` & `Aug`) + **21-day calf booster** if `doseNumber == 1 && age < 1 yr` | Mandatory (`Red` if overdue) | **`180 days`** |
| **HS** (Haemorrhagic Septicaemia) | All `> 6 months` | Annual Pre-Monsoon (`May–Jun`) | Mandatory | **`365 days`** |
| **BQ** (Black Quarter) | All `> 6 months` | Annual Pre-Monsoon (`May–Jun`) | Mandatory | **`365 days`** |
| **Brucellosis** (Strain 19 / RB51) | **Female Calves (`4–8 months`) ONLY** | **Once in lifetime** | Mandatory; **HARD BLOCK / Critical Contraindication on Pregnant cows** | Lifetime (`null`) |
| **LSD** (Lumpy Skin Disease) | All `> 4 months` | Annual (`1 yr`) | Govt Advisory | **`365 days`** |
| **PPR** (Small/Buffalo variant) | Buffalo `> 4 months` (Regional) | As configured | Advisory | **`365 days`** |
| **Rabies** / **IBR** / **Anthrax** / **TB** / **Mastitis** / **Theileriosis** | Species/age specific (`Theileriosis` cross-bred calves `@ 3m`) | Annual or once | Optional / Risk-based | **`365 days`** (user-editable) |
| **Other** | Custom vaccine text (`<= 50 chars`) | User interval | Optional | User-defined |

### 1.2 Individual & 50+ Animal Mass Batch Camp Workflow
- **Routes:** `@Serializable data class VaccinationFormRoute(val animalId: String? = null, val isBatchMode: Boolean = false)`
- **Individual Fields:** Animal (all Active, shows `Last Vacc: [Date]`), Date (blocked `< DOB` or future), Vaccine dropdown, Company, Batch/Lot No. (`30 chars`), Dose Volume (`2–5 ml`), Route/Site (`Neck`, `Shoulder`, `Hip`, `Subcutaneous`, `Intramuscular`), Medicine Inventory lot deduction (optional), Veterinarian (`50 chars` hybrid dropdown), Cost (₹), Editable `nextDueIntervalDays`, Adverse Reactions (`200 chars`), Notes (`200 chars`).
- **50+ Animal Batch Camp Wizard (Section 86 Pattern):**
  1. **Step 1 (Protocol Header):** Select Disease/Vaccine, Date, Veterinarian, Batch No., Cost per Dose (or Total Camp Cost), and optionally pick a `MedicineInventoryEntity` vial.
  2. **Step 2 (Smart Eligible Cohort Selector):** Auto-selects all eligible animals filtered by protocol rules (e.g., all cattle `> 4m`, or pre-load via **Custom Group / Shed** e.g. `"North Shed"`). Automatically flags and **deselects / warns** contraindicated animals (e.g., **Pregnant cows blocked from Live Brucellosis vaccine**, acutely `Under Treatment` severe cases flagged amber).
  3. **Step 3 (All-or-Nothing Atomic Room Transaction):**
     - Creates **1 parent `VaccinationCamp` / `batchCampId`** tag.
     - Inserts **$N$ individual `VaccinationEntity` rows** (1 per selected animal so individual `nextDueDate` and Calf 21-day Booster alerts calculate independently!).
     - Creates **1 aggregated `TransactionEntity` Expense** (`Veterinary & Health > Vaccination`) for total camp cost to avoid polluting the financial ledger with 50 identical micro-transactions.
     - Atomically decrements `MedicineInventoryEntity.stockQuantity` by `(doseMl * N)`.
     - Clears existing `VACCINATION_DUE` alerts for that vaccine and schedules future alerts; logs 1 summary Activity Log (`Batch Vaccination: 45 animals — FMD`).

---

## 2. Deworming Schedule Engine (`DewormingEntity`)

### 2.1 Dual-Track Schedule: Calf Intensive (7 Doses) vs. Adult Maintenance
- **Calf Intensive Schedule (`0–6 Months` / `<= 180 days`):**
  - Strictly locks `Repeat Interval = 30 days (Fixed for calves)` (non-editable read-only field in UI) until 180 days completion.
  - Displays visual **`"Dose X of 7"`** checklist bar mapped to DOB: **Day 15 (Dose 1), Day 30 (2), Day 60 (3), Day 90 (4), Day 120 (5), Day 150 (6), Day 180 (7)**.
  - **Missed Dose Recovery Math:** Next due date shifts dynamically from *actual administration date* (`Actual Admin Date + 30 days`, tagged `"Schedule adjusted for late Dose X"`) rather than anchoring blindly to stale calendar dates.
  - **Transition to Adulthood:** After Dose 7 (`>= 180d`), switches to **Adult Schedule** (`90d` default for heifers/adults; range `45–120d`, typically pre-monsoon & post-monsoon or post-calving).
- **Salt Rotation & Teratogenic Safety Checks:**
  - **Medicine Dropdown:** `Albendazole`, `Ivermectin`, `Fenbendazole`, `Levamisole`, `Oxfendazole`, `Other`.
  - **Drug-Resistance Salt Rotation Prompt:** Inspects animal's prior deworming record; if same anthelmintic class was used consecutively, recommends rotating (e.g., `"Last dose was Albendazole — consider rotating to Ivermectin/Fenbendazole to prevent parasite resistance"`).
  - **Early-Pregnancy Teratogenic Guard (Category B Warning):** If animal is `Pregnant` with gestation **`< 45 days`** and user selects **`Albendazole`**, display urgent warning: *"Albendazole carries teratogenic risk in early pregnancy (<45d). Switch to Fenbendazole or confirm vet approval?"*.
- **Default Milk Withdrawal Lookups:** `Levamisole = 48h (2d)`, `Albendazole = 96h (4d)`, `Fenbendazole = 144h (6d)`, `Ivermectin = 28 days` (overridable from `MedicineInventoryEntity` label value).
- **Alert Timing & Gender Strictness:** Fires 5 days before due (`Yellow -> Orange Day 0 -> Red Overdue`). Female calf/heifer alerts carry high-friction confirmation under Universal Dismissal (`CF-HL02`).

---

## 3. Dehorning Welfare Module (`DehorningEntity`)

### 3.1 Hard Biological & Age Guards
- **Species Hard Block (Category A):** Valid **ONLY** for `species == Cow`. **Buffalo calves are strictly excluded** from Dehorning dropdowns, Quick Actions, IAP timelines, and Alert generation.
- **One-Time Procedure Duplicate Block (Category E):** Hard block if a `DehorningEntity` already exists for `animalId`.
- **Alert Auto-Schedule & Expiration:**
  - Auto-created **28 days (4 weeks)** after birth of a Cow calf (configurable `21–56 days` in Settings).
  - Automatically expires and archives once calf reaches **`150 days (5 months)`** of age, OR if species/gender corrected or animal sold/deceased.
  - **Gender Dismissal Rule:** Female Cow calves → strictly protected (**Non-Dismissible** — snooze only until performed or 150d expiry); Male Cow calves → Dismissible with mandatory reason (`CF-HL02`).

### 3.2 Age Traffic-Light Bands, Methods & Mandatory Pain Management
Form calf picker filters Cow calves aged `4–21 weeks` (default quick-filter `6–16 weeks`):

| Calf Age Band | Days | Traffic-Light Status | Age-Matched Method Guidance |
|---|---|---|---|
| **4–8 weeks** *(Optimal)* | `28–56d` | 🟢 **Green** (`Best Practice`) | Caustic Paste (`1–2w` best; warn if `> 8w`) or Hot Iron/Disbudder |
| **8–12 weeks** *(Acceptable)* | `57–84d` | 🟡 **Orange** (`Upper Optimal Limit`) | **Hot Iron** (`Best practice` `6–12w`) |
| **12–21 weeks** *(Suboptimal)* | `85–150d` | 🔴 **Red** (`Stressful & Invasive`) | Warn: *"Calf is older than recommended age. Veterinary assistance / Surgical method advised."* |
| **`> 150 days`** *(Expired)* | `> 150d` | 🚫 **Hard Stop / Vet Redirect** | Alert terminates; form warns procedure requires licensed veterinary surgery |

- **Mandatory Pain Management Welfare Check:**
  - Options: `Local Anesthesia (Cornual Nerve Block)`, `Sedation + Local`, `Systemic Analgesic (Meloxicam)`, `None`.
  - Selecting **`None`** triggers a **Strong Welfare Friction Dialog**: *"Dehorning without pain relief causes severe suffering and delays recovery."* Requires user to type `"I CONFIRM"` (or high-friction 2nd confirmation) to proceed (`CF-HL03`).
- **Financial & Bulk Mode:** Supports batch selection of multiple eligible cow calves (`6–16 weeks`); logs Expense under `Veterinary & Health > Dehorning`.

---

## 4. Clinical Disease Episodes & Treatment Tracking (`HealthEpisodeEntity` + `TreatmentRecordEntity`)

### 4.1 Parent Episode & Mutable Child Treatment Architecture
A sickness is modeled as a **multi-day clinical episode** (`HealthEpisodeEntity` — Parent Case) grouping **one or more mutable interventions** (`TreatmentRecordEntity` / `treatment_records` — Child Treatments):
- **`HealthEpisodeEntity`:** `episodeId`, `animalId`, `conditionName` (`Mastitis`, `Diarrhea/Scours`, `Fever/Pyrexia`, `Ketosis/Milk Fever`, `Metritis`, `Foot Rot`, `Bloat`, `Pneumonia`, `Lumpy Skin Disease`, `Anemia`, `Injury/Wound`, `Heat Stress`, `Other`), `onsetDate`, `severity` (`MILD`/`MODERATE`/`SEVERE`/`CRITICAL`), `primaryTreatmentType` (`EVP`/`VETERINARY`/`COMBINED`/`MONITORING`), `bodyTempF`, `bodyWeightKg`, `outcome` (`ONGOING`/`RECOVERING`/`RESOLVED`/`CHRONIC`/`DIED`/`EUTHANIZED`), `isQuarantined`, `totalEpisodeCost` (auto-summed rollup across child treatments), `activeWithdrawalUntil`, `endDate`.
- **`TreatmentRecordEntity`:** Linked `episodeId`, `treatmentDate`, `dosageQuantity`, `dosageUnit`, `route`, `inventoryItemId?`, `medicationName`, `milkWithdrawalDays`, `milkWithdrawalUntil`, `veterinarian`, `visitOrMedicineCost`, `isCloseUpAnomaly` (from `V11.10` Close-Up form), `evpProtocolId`.

### 4.2 Dual-Mode Form (🚀 Quick Entry vs 📋 Detailed Entry) & Sick Bay UI
- **`Sick Bay` Dashboard (`HealthTreatmentListRoute` — Active Filter):** Lists all `ONGOING` & `RECOVERING` episodes sorted by Severity (`"Ganga — Mastitis (Day 3)"`) with 1-tap `[+ Add Daily Treatment]` (pre-links `episodeId`) and `[Mark Resolved]`.
- **Quick Entry (Field Speed):** Requires only Animal, Condition, Severity (`Mild`/`Moderate`/`Severe`/`Critical`), and $\ge 1$ Symptom checkbox (`onsetDate = Today`, `treatmentType = Monitoring_Only`, `status = Active`).
- **Detailed Entry:** 5 collapsible clinical sections including dynamic symptom filtering per condition, EVP Knowledge Base auto-card (`§7`), Multi-Medicine Inventory Picker (`§5`), Recovery & Follow-up scheduler, and Cost/Photo upload.
- **Outcome Cascades:**
  - Setting `status = Died` or `Euthanized` triggers the **Deceased Animal Archive Cascade** (Chapter 04) cleanly, clearing active alerts and terminating milk entry.
  - Retroactively changing `Died -> Recovered` restores the animal to `Active` status (`Category F` audit logged).

### 4.3 Safety Escalations, Chronic Mastitis & Alerts
1. **24-Hour Untreated Severe Escalation (`Alert #14` — `SEVERE_HEALTH_NO_TREATMENT`):** If `severity IN (Severe, Critical)` AND **24 hours** elapse since `onsetDate`/creation with **zero treatment/cost/medication/status update**, fire a **Red Non-Dismissible Alert** repeating every 12 hours (`"URGENT treatment needed — [Animal] — Severe [Condition] — No treatment logged for 24h"`). Clears only when treatment/cost recorded or status updated to `Recovering`/`Resolved`/`Chronic`.
2. **Health Follow-Up Due (`Alert #9` — `HEALTH_FOLLOW_UP`):** Fires 1 day before `followUpDate` (`Yellow -> Orange`).
3. **Long-Term Treatment Review (`Alert #9` Sub-Rule / Sick Bay Review):** Fires if `status == Under_Treatment / Ongoing` for **`> 14 days`** without update (`Orange`, dismissible with reason).
4. **Chronic Mastitis & Recurrence Aggregator:** Counts distinct `Mastitis` (or identical condition) episodes in trailing **180 days / current lactation**:
   - **2+ Mastitis episodes:** Amber banner `"Recurring Mastitis detected — check teat hygiene, milking machine vacuum & subclinical CMT test"`.
   - **3+ occurrences in 6 months:** Flags systemic herd/sanitation anomaly in Animal Profile Health Insights and AI Summary.

---

## 5. Medicine Inventory & Atomic Deduction (`MedicineInventoryEntity`)

- **Pharmacy Catalog Attributes:** `itemId`, `commercialName` (e.g., `Melonex`), `genericSalt` (e.g., `Meloxicam`), `category` (`Antibiotic`, `Anti_Inflammatory`, `Dewormer`, `Vaccine`, `Mineral_Mixture`, `Calcium`, `Antiseptic`), `unit` (`ml`, `tablet`, `bolus`, `gm`, `kg`), `defaultWithdrawalDays`, `batchNumber`, `expiryDate`, `stockQuantity`, `initialStock`, `lowStockThresholdPercent` (`20%` default).
- **"Open Vial" Fractional Usage & Atomic Deduction:**
  - Selecting a medicine from Farm Inventory inside Vaccination, Deworming, or Treatment forms allows fractional consumption (e.g., `-15 ml` from a `100 ml` bottle).
  - **Validations on Save:**
    - If `selectedMedicine.expiryDate < today`: Category B/A Warning banner (**`"EXPIRED MEDICINE: Batch expired on [Date]"`**).
    - If `stockQuantity < dosageUsed`: **"Out of Stock / Insufficient Stock"** warning banner (allows negative/manual external override if farmer bought single dose at clinic, or decrements to `0`).
    - If `newStock <= 0.20 * initialStock`: Triggers Low Stock Notification (`"Low Stock: Meloxicam below 20%"`).

---

## 6. Quarantine Biosecurity & Milk Withdrawal Safety Locks

### 6.1 Contagious Quarantine State
- **Automatic Quarantine Triggers:** Diagnosis of contagious notifiable disease (**FMD, LSD, Brucellosis, Anthrax, Rabies, TB**), OR `Brucellosis Positive` from PLM (`Chapter 05`), OR user toggle `"Quarantine Animal"` on Sick Bay / Animal Group (`Quarantine Pen`).
- **UI Propagation:** Sets `AnimalEntity.quarantineFlag = true` → Renders unmistakable Red **`☣️ QUARANTINE`** chip beside status badge in **Animal Profile Card 1**, Herd List cards, and Dashboard counter. Non-dismissible Isolation Alert remains until quarantine end date + vet clearance.

### 6.2 Milk Withdrawal Period Safety Engine (`MAX` Lock Formula)
Whenever a `DewormingEntity` or `TreatmentRecordEntity` with `milkWithdrawalDays > 0` (or `condition == Mastitis` / Antibiotic drug class) is saved:
- **Exact Lock Extension Formula:** Supports concurrent overlapping treatments without prematurely unlocking milk:
  $$\text{newMilkSafeDate} = \max\Big(\text{animal.activeMilkSafeDate} \text{ or } 0,\; \text{treatmentDate} + \text{withdrawalDays}\Big)$$
  $$\text{animal.withdrawalSource} = \text{record contributing the maximum safe date}$$
- **Enforcement Behavior (`CF-HL01` Reconciliation):**
  - Displays a **Persistent Non-Dismissible Event-Driven Safety Lock Banner** on Animal Profile Card 1 & Card 5 (computed live from `activeMilkSafeDate` per Ch 09 §2.1): **`"🥛 MILK WITHDRAWAL ACTIVE — Safe after [Date] ([X] days left) • Source: [Medicine/Mastitis]"`**.
  - **During Individual / Bulk Daily Milk Recording:** Prevents selecting **"Sold"** for locked animals (displays red safety guard: *"Antibiotic/Dewormer residue risk until [Date] — Discard milk or allocate to safe feed"*). Allows recording volume under **`Waste / Spoilage (wasteReason = WITHDRAWAL)`** so yield curves and mastitis milk-loss analytics stay 100% accurate.
  - **During Bi-Monthly Farm Cooperative Entry:** Shows amber alert listing currently withdrawn animals (`"2 cows are in withdrawal — ensure withheld milk is excluded from Dairy Sold and logged under Waste"`).

---

## 7. Composite Health Score (0–100) & EVP Knowledge Base

### 7.1 Composite Health Score Algorithm (Reconciling Point & Weighted Models — `CF-HL04`)
Cached in `QueryCacheEntity` (`TTL = 24h`, invalidated immediately on any vaccination, deworming, dehorning, or health episode write):
- **Primary Formula (Base 100 Penalty + Compliance Weighted):**
  - **Start:** `100`
  - Active `HealthEpisode`: **`-20`**
  - Chronic `HealthEpisode`: **`-15`**
  - Recovered illness within last 30 days: **`-5`**
  - Each Overdue Mandatory Vaccine (`±7d` grace window missed): **`-10`**
  - Overdue Deworming: **`-5`**
  - High Disease Incidence (`> 3` distinct episodes in trailing 12 months): **`-10`** (proportional `-5` to `-15`)
  - Delayed Recovery (`resolutionDays > standardConditionDays * 1.5`): **`-5`**
  - Clamped to **`0..100`**.
- **Color Ring UI (Animal Profile Card 5):** `90–100` 🟢 Excellent, `75–89` 🟡 Good, `60–74` 🟠 Fair (Monitor Closely), `< 60` 🔴 Poor (Attention Needed). Tapping the circular score ring opens a **Score Breakdown Sheet** showing exact point deductions and `+10` actions (e.g., `"-10: FMD Vaccine Overdue → [Record FMD Now]"`).

### 7.2 Bundled Offline EVP Knowledge Base (`Section 67`)
- **Storage & Zero-Cost Sync:** Pre-bundled JSON (`assets/knowledge/evp_protocols.json`, ~500 KB) mirrored permanently into Room `EvpProtocolEntity` with `@Fts5` full-text search across English, Gujarati (`મસ્ટાઇટિસ સારવાર`), Hindi, and ingredient names (`Turmeric / હળદર`, `Aloe Vera / કુંવારપાઠું`, `Cumin / જીરું`).
- **ICAR / NDDB Validation Badges:** Displays green validation chip on protocol cards (`"92.09% Validated — ICAR/NDDB"` for Mastitis, `"97.41%"` Diarrhea, `"97.79%"` Pyrexia).
- **Interactive Health Form Integration:** Selecting `Treatment Type = EVP` or `Combined` embeds the matching **EVP Protocol Card** (left Blue border, ingredients scaled by Calf vs Adult, numbered preparation steps) with a 1-tap **`[Use This Protocol]`** button that auto-populates `treatmentDescription` and `medicationListJson`.
- **Hard-Coded Medical Gatekeeper & Non-Dismissible Disclaimer:**
  - **Automatic EVP Exclusions (HARD BLOCK):** The app and Gemini AI **NEVER** recommend EVP remedies for:
    1. `Severity IN (Severe, Critical)` (AI skips herbal advice and emits *"🚨 URGENT: Contact veterinarian immediately"*).
    2. **Notifiable/Contagious Diseases:** FMD, Anthrax, Brucellosis, LSD, Rabies, TB.
    3. **Surgical / Critical Metabolic Emergencies:** Prolapse, Fractures, Acute Bloat, Milk Fever (Hypocalcemia), Snake Bite, Downer Cow, Fever `> 104°F (40°C)`, Off-feed `> 24h`.
  - **Non-Dismissible Liability Footer & Red Escalation Box:** Every EVP screen and AI health card displays *"⚠️ Educational Information Only. This is NOT medical advice. Always consult a qualified veterinarian."* plus a red-bordered escalation threshold box (*"Escalate to Vet if fever > 103°F or no improvement in 24–48h"*).

---

## 8. Flagged Health & Safety Conflicts

| Conflict ID | Topic | Variance Across Docs | Chapter 06 Native Android Resolution |
|---|---|---|---|
| **CF-HL01** | **Milk Withdrawal Enforcement vs Trust Model** | `11.4.6` / `5. Validation Rules` specify a **non-blocking informational badge** permitting milk sales (`CF-M03`); `TSD.md §37.3/38.3`, `PWA Stack Spec #262–264`, and `v12.0.0.4` specify a **Hard Sale Lock** forcing `Waste (withdrawal)` (`MAX(existingLock, date + days)`). | Enforce **`MAX()` date lock**: Block `Milk Sold` on individually tracked animals under active withdrawal while **still permitting logging under `Waste (WITHDRAWAL)`** (preserving yield curves without endangering milk buyers). For farm-bulk entry, surface urgent warning listing locked cows. |
| **CF-HL02** | **Health Alert Dismissibility** | Early docs locked Female Deworming & Female Dehorning as non-dismissible; `11.4.6` made routine alerts dismissible with mandatory reason (`5. Validation Rules` retains protection on Severe 24h & Female Dehorning). | Adopt `11.4.6` **Mandatory-Reason Dismissal** (`1-year` archive) for `VACCINATION_DUE`, routine `DEWORMING_DUE` *(with elevated confirmation prompt on breeding females)*, Male `DEHORNING_DUE`, and routine `HEALTH_FOLLOW_UP` (`>14d` review); keep **`SEVERE_HEALTH_NO_TREATMENT (24h)`**, **Active Milk Withdrawal**, **Quarantine**, and **Female Cow Calf Dehorning (`<=150d`)** strictly protected (**Snooze Only**). Harmonized across Ch 06 and Ch 09. |
| **CF-HL03** | **Dehorning Calf Age Window** | `PWA Stack Spec #256` states `"under 6 Weeks"`; `11.4.6` / `5. Validation` specify Trigger `+28d`, Dropdown filter `6–16 weeks`, Green `4–8w`, Orange `8–12w`, Red `12–21w`, Hard Expiration `150 days (5m)`. | Use **`11.4.6` Traffic-Light Bands (`4–8w` Green, `8–12w` Orange, `12–21w` Red, `>150d` Expire/Hard Stop)** & Buffalo exclusion (`CF-11`). |
| **CF-HL04** | **Health Score Formula** | `TSD §41` shows both a **5-factor weighted percentage formula** (`lines 13012–13024`) and a **100-base deduction formula** (`lines 13155–13166`). | Implement **Base-100 Deduction Engine** (clear, transparent line-item deductions in the Breakdown Sheet, e.g., `-20 Active`, `-15 Chronic`, `-10 Overdue Vac`) plus compliance % indicator in the Health Summary card. |
| **CF-HL05** | **Health Table Structure** | `v3.2.0` (`11.4.6`) uses flat `health_records`; `TSD §38` splits `health_episodes` + child `treatment_records`. | Use **both** (`HealthEpisodeEntity` + `TreatmentRecordEntity` in Room Chapter 03) so multi-day mastitis/fever treatments group cleanly while single-visit entries auto-create a 1:1 episode transparently. |
