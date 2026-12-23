# 05. Breeding, Transition & Pregnancy Loss / Prolapse Specification (Dairy Sathi — Native Android)

> **Primary Canonical Sources:** `App Technical Specification Version.md` (`v12.0.0.3` / `v12.0.0.4` rev, Schema `v4.2.1`/`v4.2.2`), `11.4.6` (§5.2, §6, §11.1–11.2), `Dairy Sathi Transition Tracker Spec.md` (`V11.5`–`V11.10`), `Managing Pregnancy Prolapse Scenarios.md` (`TSD v2.0` + `PLM v3.4.0`), `5. Business validation Rules.md`, `Dairy Sathi NotebookLM TSD.md` (§29–§35).
> **Android Architecture Alignment:** Kotlin Coroutines/Flow + Room `@Transaction` atomic cascades + Jetpack Compose Material 3 UI (`60.dp` gloved-hand targets) + `WorkManager` offline scheduling + `Firebase.ai` (zero client TensorFlow/WebGPU bloat).

---

## 1. Species-Aware Biological Constants Engine

All breeding, gestation, dry-off, and post-loss timers use `serverNormalizedAt` (via rolling NTP/server-offset correction) and branch strictly by `AnimalEntity.species`:

| Biological Parameter | Cow (*Bos taurus / indicus*) | Buffalo (*Bubalus bubalis*) | Android Enforcement Rule |
|---|---|---|---|
| **Full Gestation Period** | **280 days** ($\pm 10\text{d}$) | **310 days** ($\pm 10\text{d}$) | Anchors `expectedCalvingDate` and Close-Up / Dry countdowns |
| **Normal Estrus Cycle** | **18–24 days** (Default 21d) | **21–30 days** (Default 21d/24d) | Drives weighted heat prediction (`±2d` window) |
| **Minimum Breeding Age** | **15 months (450 days)** | **15 months (450 days)** | Category A Hard Block on AI (`>= 450d`); Age `13–14m` Heat Warning |
| **Voluntary Waiting Period (VWP)** | **60 days** post-calving | **60 days** post-calving | Suppresses premature re-breed alerts after normal calving / Phase 1 EED |
| **Post-Calving Breeding Alert** | **+90 days** post-calving | **+90 days** post-calving | Fires "Breeding Due" unless already inseminated |
| **Double / Split Insemination Window** | **$< 36\text{ hours}$** | **$< 36\text{ hours}$** | Merged as secondary straw of same estrus cycle (`v12.0.0.3` Rev / `v4.2.1`) |
| **Optimal AI Technician Window** | **12–24 hours** post-heat (`7:00 AM–7:00 PM` shift clamp) | **12–24 hours** post-heat (`7:00 AM–7:00 PM` shift clamp) | AM/PM rule + night window clamp to earliest 7:00 AM service |
| **PD Test Due Schedule** | **+75 days** (window `60–90d`) | **+75 days** (window `60–90d`) | Overdue escalation at Day `+80` (Orange) and Day `+85` (Red) |
| **Standard Dry Period** | **75 days** (`60–75d`) pre-calving | **90 days** (`75–90d`) pre-calving | Phase 1 Prep `-17d` (`-92d` Cow / `-107d` Buff), Phase 2 `-15d`, Phase 3 `0d` |
| **Close-Up Maternity Window** | **Day -26** (Feed) / **Day -21 to 0** | **Day -26** (Feed) / **Day -21 to 0** | Feed Procurement Alert at `-26d`; Slide-to-Confirm Gate at `-21d` |
| **Min Calving Interval / Gestation Floor** | **250 days** (`240d` min inter-calving) | **280 days** (`240d` min inter-calving) | Category B Warning + Override if `< 250d` Cow / `< 280d` Buffalo |
| **Early Post-Calving Milk Stage** | **7 days** (`Recently_Calved`) | **7 days** (`Recently_Calved`) | Auto-transitions to `Milking` on Day +8 |
| **Repeat Breeder Threshold** | **$\ge 3$ failed AIs** or **$\ge 3$ losses** | **$\ge 3$ failed AIs** or **$\ge 3$ losses** | Sets `repeatBreederFlag = true`; requires vet clearance |

---

## 2. Heat Tracking & Predictive Estrus Engine (`HeatRecordEntity`)

### 2.1 Navigation & `<AnimalSelect/>` Preset
- **Route:** `@Serializable data class HeatFormRoute(val animalId: String? = null, val recordId: String? = null)`
- **Entry Points:** Orange FAB → "Record Heat", IAP Quick Action ("Record Heat"), Heat List FAB, `HEAT_EXPECTED` Alert Card CTA.
- **`formPreset = "heat"` Filter:** Active Female animals $\ge 13$ months (`Heifer`, `Adult`—blocks `Male`, `Calf`, `Weaner`, and `Pregnant` status). Shows `Name (Tag) - Breed - Days Open` with semantic pill (`60–90d` Green, `91–120d` Yellow, `121+d` Red).

### 2.2 Form Fields & Real-Time AM/PM Calculator
1. **Heat Date (`heatDate`)**: Defaults to Today; shortcuts `[Today]`, `[Yesterday]`, `[2 Days Ago]`. Future dates Hard-Blocked; `> 7 days` past triggers Category B Amber Warning.
2. **Heat Time (`heatTime`)**: Optional 12-hour AM/PM picker with quick chips `[Now]`, `[Morning 6 AM]`, `[Afternoon 2 PM]`, `[Evening 6 PM]`.
3. **Heat Intensity (`heatIntensity`, Required)**: Segmented `60.dp` cards with weights for cycle math:
   - `Strong` (`1.5x` weight — standing to be mounted)
   - `Moderate` (`1.0x` weight — mounting others)
   - `Weak` (`0.7x` weight — subtle signs)
   - `Silent` (`0.5x` weight — identified via secondary signs/vet)
4. **Symptoms Observed (`symptomsJson`)**: Multi-select checkboxes (`Standing Heat`, `Clear Mucus Discharge`, `Swollen Vulva`, `Restlessness`, `Mounting Others`, `Decreased Milk Yield`, `Sniffing/Licking`, `Bellowing/Vocalization`, `Other` + 100-char input).
5. **Behavioral Notes (`notes`)**: Max 200 chars, voice-to-text enabled (`gu` / `hi` / `en`).
6. **Live Optimal AI Window Banner**:
   - Appears immediately when `heatTime` is selected.
   - **Calculation:** `[heatTime + 12h]` to `[heatTime + 18h]` (or up to `+24h` outer bound).
   - **AM/PM Rule:** Heat observed in **AM** → `"Optimum AI Time: Today Evening (PM)"`; Heat observed in **PM** → `"Optimum AI Time: Tomorrow Morning (AM)"`.
   - **7 AM – 7 PM Technician Service Constraint:** If start falls between `7:00 PM` and `7:00 AM`, clamp displayed recommendation to **7:00 AM next service morning** with explanation note.
   - Color badges: Green (upcoming window), Yellow (nearing end of window), Red (missed window).

### 2.3 Save Cascade & Weighted Heat Cycle Algorithm
On **Save Heat** inside Room `withTransaction`:
1. Duplicate check (Category E): Hard-block two Heat records on the exact same animal + calendar date.
2. **Post-Calving VWP Warning (Category B):** If `(heatDate - lastCalvingDate) < 21 days`, warn `"Too soon after calving; uterus may not be involuted"`.
3. **Universal AI Auto-Fail Check (Section 3.3):** If animal has an open/pending `AiRecordEntity` with $\Delta T \ge 36\text{ hours}$, execute the Universal Auto-Fail Cascade (or **Pregnancy Loss Cascade** if the prior AI already had a `Positive` PD!).
4. Update `AnimalEntity.lastHeatDate` and clear any active `HEAT_EXPECTED` alert.
5. **Weighted Cycle Prediction (Triggered when animal has $\ge 3$ heat records):**
   - Compute consecutive intervals $I_k = \text{Heat}_{k} - \text{Heat}_{k-1}$.
   - Discard outliers ($< 15\text{d}$ or $> 35\text{d}$ flagged as `Irregular` so they do not skew predictions) or apply intensity weights $w_k \in \{1.5, 1.0, 0.7, 0.5\}$:
     $$\text{AvgCycle} = \frac{\sum (I_k \cdot w_k)}{\sum w_k}$$
   - Standard deviation check: `< 3d` variance → `"Regular"` (Green); `3–5d` → `"Slightly Irregular"` (Yellow); `> 5d` → `"Irregular — Vet Consult"` (Red) + fallback to species default `21d` (`Cow`) / `24d` (`Buffalo`).
   - Update `AnimalEntity.nextExpectedHeatDate = lastHeatDate + AvgCycle` (when not Pregnant, Sold, Deceased, or in `< 60d` VWP).
   - Auto-schedule `HEAT_EXPECTED` alert (`2 days` before window) and post-window `MISSED_HEAT_CHECK` (`+5 days` after predicted window if unlogged).
6. Post-save Bottom Sheet (10s auto-dismiss): **[Schedule AI Now]** (deep-links to `AiServiceFormRoute` pre-filled), **[Set Reminder]**, **[View Breeding History]**, **[Done]**.

---

## 3. Artificial Insemination (AI) & the 36-Hour State Machine (`AiRecordEntity`)

### 3.1 Eligibility & Data Entry Rules
- **Route:** `@Serializable data class AiServiceFormRoute(val animalId: String? = null, val heatId: String? = null, val recordId: String? = null)`
- **`formPreset = "ai"` Filter:** Female animals (`Cow`/`Buffalo`) $\ge 15\text{ months (450 days)}$ (`Heifer` / `Adult`), `status == Active`, `!isPregnantConfirmed`. Animals with a `HeatRecord` within the past 48 hours bubble to the top with a green `"Recent Heat"` badge.
- **Category A Hard Blocks:**
  - `gender == Male` → Blocked.
  - `ageDays < 450` (calculated via `serverNormalizedAt - dateOfBirth`) → Hard-blocked (`"Animal must be at least 15 months (450 days) old for breeding"`). Wait: for large Bos indicus/buffalo heifers under 3 years, Category A uses strict `450 days`; see Conflict `CF-B02`.
- **Form Fields:**
  - **Female Animal** + **Heat Date Reference** (auto-filled if launched from Heat sheet; warns if $> 7$ days old or $> 48$h gap).
  - **AI Date & AI Time (12h AM/PM):** Soft Category B warning if AI Time is logged between `7:00 PM` and `7:00 AM` (`"Verify time: AI technicians are typically unavailable at night"` to prevent AM/PM typo errors).
  - **Bull / Semen Source (`bullType`):**
    - `Registered_Semen`: Searchable cooperative/local bull catalog (`Bull Name - Breed - Straw Code - Price`), remembers last 5 bulls used, auto-fills cost, reveals **Straw Batch Number** (`batchNumber`) field.
    - `Local_Bull` / `Natural_Service`: Text input (50 chars) + optional Bull Breed + manual Cost (`0` allowed if Natural Service with own bull, else $>0$ prompts auto-expense).
  - **Pedigree Inbreeding Guard (Category B Warning):** When selecting `Registered_Semen` or `Local_Bull` (`fatherId` / bull code), compares lineage against `animal.fatherId`, maternal/paternal grandsires, and half/full siblings; flags *"Close-relative breeding detected — increased inbreeding risk. Confirm or select another sire."*
  - **Semen Quality Notes** (200 chars), **AI Technician** (hybrid dropdown of previous techs + phone number for technician conception-rate analytics), **Cost (₹)** + `"Add to Expenses"` toggle (default ON if cost $>0$).
  - **Live Read-Only Preview Box:** Shows projected **PD Test Due (`AI Date + 75d`)** and **Tentative ECD (`AI + 280d` Cow / `AI + 310d` Buffalo)**.

### 3.2 Backward Heat Auto-Generation & Straw Deduplication
- **Missing Heat Backward Linking (`-24h` / `-12h..24h`):** When an AI is saved and no `HeatRecord` exists within the prior 48 hours for that animal, prompt the farmer (or auto-create on confirm) a synthetic `HeatRecordEntity` (`entryMethod = AUTO`) stamped **`AI Timestamp - 18h`** (or previous day, within the `-12h` to `-24h` window) and link `aiRecord.heatId = heat.heatId`.
- **Straw Deduplication:** If identical `(animalId + aiDate + batchNumber + bullId)` is entered at the exact same timestamp, Category E blocks duplicate entry; if entered `< 36h` later with same/second straw, links as Double Insemination.

### 3.3 The 36-Hour Double Insemination & Universal AI Auto-Fail State Machine (`v12.0.0.3` rev / `v4.2.1`)
> **Supersedes old 24h rule (see Conflict `CF-07` & `CF-B01`):** Double/Split Insemination Window is **36 hours**.

When saving a new **Heat** or **AI** record at timestamp $T_{\text{new}}$, query the latest active/pending `AiRecordEntity` for `animalId` where `pdTestResult IN (Pending, null)` at timestamp $T_{\text{prev}}$ and compute $\Delta T = T_{\text{new}} - T_{\text{prev}}$ (using `serverNormalizedAt`):

| $\Delta T$ Range | Classification | State Machine Action on Prior Pending AI | Consecutive Failure Counter | User Prompt |
|---|---|---|---|---|
| **$< 36\text{ hours}$** | **Same Estrus / Split Double Service** | **NO failure cascade.** New AI flagged `isSplitInsemination = true`, `splitPartnerAiId = prev.aiId`. Original `PD_TEST_DUE` alert remains pegged to primary AI (or updated per setting). | No increment | Info badge: `"Linked to active 36h breeding window (Double Insemination)"` |
| **$36\text{ hours} \text{ to } 17\text{ days}$** | **Short / Irregular Return** | **Auto-Fails prior AI** (`pdTestResult = Negative`, `pdResultMethod = "Auto-Failed by Subsequent Event"`, `outcome = Open_No_Conception`, `status = FAILED`). Clears old `PD_TEST_DUE`. | `+1` | Soft warning confirm dialog: `"Irregular short cycle (<18 days). Save and mark prior AI failed?"` |
| **$18\text{ to } 24\text{ days}$** | **Normal Biological Return** | **Universal Auto-Fail Cascade** executes automatically. | `+1` | Silent cascade + subtle toast |
| **$25\text{ to } 40\text{ days}$** | **Delayed Return / Likely EED** | **Universal Auto-Fail Cascade** executes automatically (or offers Pregnancy Loss EED log if PD was positive). | `+1` | Silent cascade + subtle toast |
| **$41+\text{ days}$** | **Overdue Return / Silent Heat** | **Universal Auto-Fail Cascade**; purges overdue `PD_TEST_DUE` alerts. | `+1` | Silent cascade + subtle toast |

#### 15-Step Atomic Room Transaction (on Auto-Fail Save)
1. Validate Female, Active status, Age $\ge 450$ days.
2. Check active/pending `AiRecordEntity` and evaluate $\Delta T$ vs `36 hours`.
3. Update preceding `ai_records`: `pdTestResult = Negative`.
4. Set `pdResultMethod = "Auto-Failed by Subsequent Event"`.
5. Set `outcome = Open_No_Conception`.
6. Update `serverNormalizedAt` / `userUpdatedAt`.
7. Hard-clear `PD_TEST_DUE` alert linked to `precedingAiId`.
8. Increment `AnimalEntity.consecutiveAiFailures += 1`; if $\ge 3$, flip `repeatBreederFlag = true` and trigger `Alert #21 (Repeat Breeder)`.
9. Force/maintain `AnimalEntity.isPregnantConfirmed = false` (preserving orthogonal `MILKING`/`DRY`/`HEIFER` lactation stage per Ch 04 §1.3).
10. Insert new `HeatRecordEntity` or `AiRecordEntity`.
11. If new event is AI, schedule `PD_TEST_DUE` alert (`aiDate + pdReminderDays`, default `75d`, configurable `60–90d`). Clear any `HEAT_EXPECTED` alert.
12. Create auto-expense in `TransactionEntity` (`Breeding & Reproduction > Insemination Straws`, `isAutoGenerated = true`) if `cost > 0`.
13. Write `ActivityEntity` (`AI_AUTO_FAILED` + `AI_CREATED`/`HEAT_CREATED`).
14. Enqueue mutated records to `SyncQueueDao` (`Tier 2 High Priority`, shared `cascadeId`).
15. Invalidate `QueryCacheDao` (`dashboard_stats`, `animal_profile`, `breeding_history`, `alert_list`) and update FTS5 index post-commit.

---

## 4. Pregnancy Diagnosis (PD) & Breeding Wheel

### 4.1 Integrated & Standalone PD Entry
- **Recommended Path:** Inline action **[Update PD Test Result]** inside AI Record Detail or directly from `PD_TEST_DUE` Alert CTA.
- **Standalone Path:** Quick Actions → "Record Pregnancy Test" (for purchased pregnant cows or unlogged external AI; Category D offers `[Create Placeholder AI Now]` or `[Skip as Orphaned]`).
- **Fields:** Linked AI (`AI on [Date] - Bull: [Name]`), Test Date (warns outside `60–90d` optimal window), Method (`Manual Palpation`, `Kit`, `Ultrasound`), Result (`Positive`, `Negative`, `Inconclusive / Doubtful`), Editable `expectedCalvingDate`, Veterinarian, Cost (₹).

### 4.2 PD Outcomes State Machine
- **Outcome A — `Positive` (Pregnant):**
  - `AnimalEntity.isPregnantConfirmed = true` (preserving orthogonal `MILKING`/`DRY`/`HEIFER` `productionStage` per Ch 04 §1.3), `expectedCalvingDate = aiDate + 280d (Cow) / 310d (Buffalo)` (editable by user), resets `consecutiveAiFailures = 0`.
  - Updates `AiRecordEntity.outcome = Pregnant`.
  - Dismisses `PD_TEST_DUE` alert.
  - Schedules: `CALVING_EXPECTED` (`ECD - 7d`), Dry Period 3-Phase Alerts (`DryDate = ECD - 75d Cow / 90d Buffalo`), and Close-Up Procurement Alert (`ECD - 26d`) & Ration Gate (`ECD - 21d`).
- **Outcome B — `Negative` (Not Pregnant / Empty):**
  - Updates `AiRecordEntity`: `pdTestResult = Negative`, `outcome = Open_No_Conception`.
  - Increments `consecutiveAiFailures += 1`. If `>= 3`, triggers `Repeat Breeder Alert`.
  - **PLM Hook:** If a *prior* PD test on this same AI was `Positive`, automatically switches to the **Pregnancy Loss Auto-Correct Cascade** (§7) instead of a simple failed AI!
  - Reverts/keeps `Open`; generates `HEAT_EXPECTED` alert.
- **Outcome C — `Inconclusive / Doubtful`:**
  - Keeps animal breeding status unchanged.
  - Snoozes/reschedules `PD_TEST_DUE` alert for **`+14 days`** (`+14d` in UI forms / `+15d` in note text—standardize on **`+14 days` configurable**).

### 4.3 Animal Profile Visual: Breeding Wheel
Inside Card 4 (`Breeding History`) on IAP: circular progress ring across 280/310 gestation days with a diamond PD Milestone marker at Day 75 (Hollow = Pending, Solid Green = Confirmed Pregnant, Solid Red = Negative/Failed).

---

## 5. Calving Record & Post-Calving Chain Reaction (`CalvingRecordEntity`)

### 5.1 Dual-Mode Form & Twin Expansion
- **Quick Entry (5 fields):** Mother (filter `Pregnant`, or Open with Category D backfill), Calving Date, Calf Gender, Calf Health Status (`Alive & Healthy`, `Weak`, `Stillborn`, `Died Shortly After`), Colostrum Fed (`Yes`/`No`).
- **Detailed Entry Additions:** Calving Time (critical for 2–4h colostrum clock), Delivery Type (`Normal`, `Assisted`, `C-Section`), Calving Ease (1–5 star selector; feeds bull calving-ease analytics), **Number of Calves (`Single` / `Twin`)**—selecting `Twin` dynamically expands Calf 1 & Calf 2 sub-cards (`CalfDetailJson`), Birth Weight (kg, warn outside `20–40 kg`), Complications multi-select (`Retained Placenta`, `Prolapse`, `Milk Fever`, `Other`), Placenta Expelled (`Yes`/`No`), Mother Post-Calving Condition, Veterinarian, Cost (₹), up to 5 photos.

### 5.2 Colostrum, Stillbirth & Orphan Integrity Guards
- **Colostrum Mandatory Acknowledgement:** If `colostrumFed == false` (and calf is alive), block submission behind a red safety modal: *"⚠️ CALF AT RISK: Colostrum MUST be fed within 1–2 hours."* Farmer must check `"I acknowledge the calf mortality risk"` to save.
- **Stillbirth vs Premature / Post-Loss Routing:**
  - If `calfStatus == Stillborn` (and single calf), prompts routing / links automatically to **Pregnancy Loss Record (`Stillbirth`)** per `v3.4.0 PLM`.
  - **Lactation Protection Guard (PLM v3.4.0 + TSD v2.0):** If `calfStatus == Stillborn` AND `complications` includes `Prolapse` (or pregnancy did not reach minimum viable lactation threshold and farmer confirms dam is NOT producing milk), code prevents silent `lactationNumber` corruption. Otherwise, Stillbirth at term (`>= 260d` Cow / `>= 290d` Buffalo) increments lactation and enters `Post_Loss` or normal lactation if dam is milking.
  - **Colostrum Waste Prompt:** When `Stillborn` / `Died Shortly After` and dam is milking, prompt farmer to log Days 1–4 colostrum under `wasteReason = COLOSTRUM_NO_CALF`.
- **Calving Deletion Lock (Category A/F):** A `CalvingRecordEntity` cannot be deleted if a linked offspring `AnimalEntity` exists with active records—user must archive/delete the calf first.

### 5.3 Atomic Calving Chain Reaction (On Save)
1. **Mother State Update:**
   - Clear `isPregnantConfirmed = false`; transition `productionStage` (`Milking` / `Dry` / `Heifer`) → **`Recently_Calved`** for 7 days (`recentlyCalvedUntil = calvingDate + 7d`), then auto-transition via `WorkManager` / midnight evaluator to `Milking` (`isMilking = true`).
   - `lactationNumber += 1` (unless blocked by early prolapse-loss guard), `totalCalvings += 1`, `currentLactationStartDate = calvingDate`, `dim = 0`, `expectedCalvingDate = null`, `transitionDietStartedAt = null`.
   - Record dry period completion (`dryPeriodDays = calvingDate - dryDate`).
2. **Newborn Offspring Onboarding:**
   - For each live calf (1 or 2 for Twins), auto-creates `AnimalEntity`:
     - `dob = calvingDate` (`dobSource = ACTUAL`, `howAcquired = BORN`), `species`/`breed` inherited from dam, `motherId = dam.animalId`, `sireId = lastAi.bullId`, auto-placeholder name (`"[DamName]-C01"`, or `"Suggest Name ✨"` Gemini button generating 5 culturally fitting Gujarati/Indian calf names), optional temporary Ear Tag.
3. **Alert Cascades:**
   - Purge `CALVING_EXPECTED` and any remaining `Dry_Off_Phase_1/2/3` alerts linked to `aiRecordId`.
   - Exit Close-Up `"Maternity Watchlist"` carousel automatically.
   - Surface immediate **Colostrum 2h Inline Safety Checklist Card** (`colostrumFed == false` within 6h post-calving — surfaced inline in Profile/Watchlist without adding a 25th enum to the 24-Alert Registry).
   - If calf `species == Cow`: schedule **`DEHORNING_DUE`** alert at `calvingDate + 28 days` (optimal 4–8 weeks; see Dehorning rules in Chapter 06).
   - Schedule **`POST_CALVING_BREEDING_PENDING`** alert at `calvingDate + 90 days`.
4. **Financial & Activity Writes:** Auto-create `Expense` (`Breeding & Reproduction > Calving Assistance`) if `cost > 0`; write Activity Log (`CALVING`); invalidate caches & push to `SyncQueueDao` (`Tier 1/2`).

---

## 6. Barren / Repeat Breeder Detection & 3-Phase Dry Period Automation

### 6.1 Barren & Repeat Breeder State Rules
- **Automatic Repeat Breeder Trigger (`Alert #21`):** Fires when either:
  - `consecutiveAiFailures >= threshold` (default **3** failed AIs), **OR**
  - `lifetimePregnancyLossCount >= threshold` (default **3** losses, configurable `2/3/4`).
- **Days-Open / Time-Based Barren Triggers (Dashboard & Reports):**
  - Warning badge / `"Potential Barren"` prompt at **`> 120`–`150` days open** (Cow) / **`> 180` days open** (Buffalo) (`CF-B04` flags numeric threshold variance).
  - Escalating **Barren Advisories:** `365 days` post-calving without breeding (Orange Vet Exam alert); `730 days` (2 years) without pregnancy (Red Culling Evaluation alert).
  - **Anestrus (Barren) Post-Loss Clocks:** Phase 1 EED (`60d` without heat), Phase 2 Mid-Term (`90d`), Phase 3 Late-Term (`120d`), Phase 4 Stillbirth (`90d` from calving), Mummification (N/A — immediate vet alert).
- **Veterinary Clearance Workflow:** Persistent Orange banner on Card 4 (`Breeding History`) cannot be dismissed without tapping **[Mark as Cleared — Vet Examined]**, opening a bottom sheet requiring a `>= 20-character` veterinary finding note (or logging a `"Reproductive Exam"` health record / marking `productionStage = Barren`). Marking `Barren` suppresses future Heat/Breeding alerts and moves the animal into the **Cost of Open Days** culling report.

### 6.2 3-Phase Dry Period Automation (Dismissal-Aware)
Triggered automatically when `Positive PD` confirms `expectedCalvingDate`:
- **Dry Date Formula:** `DryDate = expectedCalvingDate - 75 days (Cow)` or `- 90 days (Buffalo)` (computed from `serverNormalizedAt`).

| Phase | Timing | Alert Priority | Dismissal-Aware Behavior & UI |
|---|---|---|---|
| **Phase 1: Dry Prep** | `DryDate - 17d` (`-17d` to `-16d`) | 🟡 Yellow (`Dry Period Preparation`) | Includes expandable Best-Practices guide (10-day feed drop, Week 1 once-daily, Week 2 every-48h, 72h stop). Dismissible (`phase1Dismissed = true`). |
| **Phase 2: Drying Process Active** | `DryDate - 15d` to `Day -1` | 🟠 Orange (`Drying Process Active`) OR 🔵 Passive Profile Card | **If `phase1Dismissed == true` (in `Smart` mode):** NO alert card, NO badge increment, NO notification; shows passive blue indicator card on IAP with `[View Protocol]` & `[Mark Complete Early]`. **If NOT dismissed:** Full interactive daily checklist alert (Days 15–11 1x/day, Days 10–6 48h skip, Days 5–1 stop + udder check). User can `[Extend Drying Period (+7/14/21d)]`. |
| **Phase 3: Animal Dry Confirmed** | `DryDate Day 0` midnight | 🟢 Green (5-second Toast only) | Auto-transitions `productionStage: Milking -> Dry`, `isMilking = false`. Toast appears regardless of Phase 1/2 dismissal; auto-expires at Day +1. |

- **Settings Mode (`UserPreferences.dryPeriodAlertMode`):** `SMART` (Default, dismissal-aware), `ALWAYS_ACTIVE` (forces alerts even after dismissal), `PASSIVE_ONLY` (profile badges only, Phase 3 toast still fires).
- **Dry Milk Block:** Any milk recording attempt while `productionStage == Dry` shows a hard-stop dialog (`[View Dry Status]`, `[Update Expected Date]`, `[Report Early Calving]`, `[Close]`).
- **Dry Period Edge Cases:**
  - **Manual Early Dry:** Prompts mandatory reason (`Health issue`, `Low production`, `Vet advice`, `BCS`). If `> 100 days` before ECD, raises Red **Welfare Concern Dialog** (requires 200-char reason + vet recommendation checkbox + 30-day follow-up alert).
  - **Extended Milking Past DryDate:** Fires Orange `"Animal Should Be Dry Now"` alert (`[Mark Dry Now]`, `[Extend 7/14/21d]`, `[Recalculate Calving Date]`; flags Data Health audit if `> 30d` past).
  - **Retrospective ECD Edit:** Recalculates `dryDate` and reschedules Phase 1–3 alerts.
  - **Pregnancy Loss While Dry:** Immediately cancels Dry alerts, transitions animal to **`Dry_And_Open`** (`economicFlag = Dry_And_Open`, `dryEndedEarly = true`, `dryEndedEarlyReason`), and fires Culling Advisory (`§8`).

---

## 7. Close-Up Period & Nutritional Transition Tracker (`V11.10` Exception-First)

> **Scope & Mode Decision (`CF-B05`):** Reconciles `V11.5–V11.9` (full `-21..+21d` daily bunk/BCS tracker) with **`V11.10` Zero-Friction Revision** (`Day -26` procurement + `Day -21` Slide-to-Confirm + Passive Watchlist `-20..0d` with 3-second `"⚠️ Report Issue"` anomaly reporting). `V11.10` Exception-Based Close-Up mode is the **default production workflow**, eliminating daily survey fatigue while preserving optional daily BCS/Bunk entries inside Settings or manual health logs.

### 7.1 Dashboard Widget: "Maternity Watchlist" Carousel
- **Location:** Top of Dashboard (below critical Herd Epidemic / Alert banners) & top of Herd screen.
- **Card UI (`160.dp x 140.dp`):** 32dp Avatar + Tag, large bold countdown (**`"T-Minus 14 Days"`** / **`"Due Today"`**), `4.dp` semantic left border (Blue = Stable `-21..-6d`, Orange = `-5..-1d` or Gate Pending, Red Tint `#FEF2F2` = Anomaly/AI Risk), and single **`60.dp` Action Button: `[ ⚠️ Report Issue ]`**.

### 7.2 Mandatory Two-Step Close-Up Workflow
1. **Step 1 — Procurement Alert (`Day -26` before ECD):**
   - Yellow Alert (**`Alert #22` — `TRANSITION_FEED_PROCUREMENT`**) with shopping cart icon: *"Buy Transition Feed & Anionic Salts for [Animal Name]"*.
   - Tap opens Bottom Sheet: **[Log Feed Purchase]** (deep-links to Expense form pre-filled `Feed & Minerals`, `isTransitionCost = true`) OR **[I Already Have Stock]** (dismisses alert).
2. **Step 2 — Ration Switch Interactive Lock (`Day -21` before ECD — `Alert #23`):**
   - Opening the animal's profile at `<= Day -21` dims the profile under a 40% scrim and presents an elevated **Close-Up Lock Card** (*"Move [Animal Name] to the maternity pen and begin Close-Up Ration & anionic salts"*).
   - **Custom Compose `SlideToConfirmBar` (`80.dp` track, `64.dp` Orange thumb `>>`):**
     - Dragging past **85%** triggers **double haptic vibration** (`HapticFeedbackType.LongPress`), morphs `>>` to `✓` with emerald fill, stamps `AnimalEntity.transitionDietStartedAt = serverNormalizedAt`, unlocks the profile, and places the cow onto the Passive Watchlist.
     - Releasing before 85% springs elastically back to start.
3. **Step 3 — Passive Monitoring (`Day -20` to `Day 0`) & 3-Second Anomaly Sheet:**
   - If healthy, the farmer logs **nothing**.
   - Tapping **[ ⚠️ Report Issue ]** opens a `64.dp` zero-typing Bottom Sheet with massive toggles:
     - `[ Off Feed / Barely Eating ]` (`Untouched` / `< 50%` bunk intake)
     - `[ Severe Udder Edema / Swelling ]`
     - `[ Foul / Cloudy Discharge ]` (`Clear String` triggers 24–48h labor-imminent toast)
     - `[ Downer Cow (Can't Stand) ]`
     - Optional quick sliders (when toggled in Settings `Detailed Close-Up Mode`): Visual Bunk Score (`Empty / Crumbs / Thin Layer / Half / Untouched` + Day `-1` 100%-Intake Verification Trap) and `60.dp` Tactile BCS Slider (`1.0–5.0` in `0.25` haptic detent ticks).
   - **Deterministic Kotlin Pre-Calving Risk Evaluator (Android Native Replacement for WASM/WebGPU `CF-B06`):**
     - Evaluates immediately offline (`< 5ms`):
       - **Pre-Partum Ketosis Alert (Red Modal):** Triggered if `Off Feed` flagged within 7 days of ECD (or intake `< 60%` for 2 consecutive optional logs) prior to calving → Immediate Propylene Glycol (300ml) drench advisory + non-dismissible vet contact banner.
       - **Dystocia Risk Alert:** Triggered if `Severe Udder Edema` + rapid late-dry BCS (`>= 4.25` / upward trend) around Day `-5` → Advises placing veterinarian on standby.
     - Saves a standard `TreatmentRecordEntity` (`treatment_records`) / `HealthEpisodeEntity` flagged **`isCloseUpAnomaly = true`**, optionally invoking `Firebase.ai` (Tier 1) when online for tailored vernacular rescue protocol + Medical Disclaimer.
   - **Strict Exit Rule:** Cannot be manually paused; exits *only* upon saving a `CalvingRecordEntity` or `PregnancyLossEntity`.

---

## 8. Pregnancy Loss Management (`PLM v3.4.0`) & Prolapse Emergency Protocol (`TSD v2.0`)

### 8.1 Gestational Loss Classification (7 Types + Mummification)
`gestationalAgeDays = lossDate - aiRecord.aiDate` (via `serverNormalizedAt`). Species thresholds:

| # | `LossType` Enum | Cow Gestation Window | Buffalo Gestation Window | Dam Lactation / Stage Outcome | Retained Placenta Risk & Default Wait |
|---|---|---|---|---|---|
| 1 | `Early_Embryonic_Death` (EED) | Day `1–45` | Day `1–45` | Reverts to `Open`; keeps `Milking` if lactating; respects 60d VWP | None; re-breed **`21d`** (next cycle) |
| 2 | `Early_Abortion` | Day `46–90` | Day `46–90` | Reverts to `Open` (`Dry_And_Open` if dry) | Low (`60d` min wait; `75d` if placenta retained) |
| 3 | `Mid_Term_Abortion` | Day `91–180` | Day `91–180` | Reverts to `Open` (`Dry_And_Open` if dry); `Alert #18` Brucellosis check | High `>50%` (`60–75d` wait; **`90d`** if placenta retained) |
| 4 | `Late_Term_Abortion` | Day `181–259` | Day `181–289` | Reverts to `Open` or `Dry_And_Open` (Culling Advisory); `Alert #18` + `Alert #19` epidemic contribution | Almost Certain (`75–90d` Cow / **`90–105d`** Buffalo with vet clearance) |
| 5 | `Stillbirth` | Day `260–294` (`Term+14d`) | Day `290–324` (`Term+14d`) | **Creates linked `CalvingRecord`**; enters **`Recently_Calved` -> `Milking`** (`lactationType = Post_Loss`) unless prolapse-blocked; colostrum waste prompt | Same post-calving VWP (`60d` / `90d` Buffalo) |
| 6 | `Premature_Live_Birth` | Day `230–259` | Day `260–289` | **Creates linked `CalvingRecord` + Newborn `AnimalEntity`** (Neonatal care); enters `Recently_Calved` -> `Milking` | Same post-calving VWP + neonatal watch |
| 7 | `Therapeutic_Termination` | Any day | Any day | Reverts to `Open` (suppresses disease/quarantine investigation; requires reason + vet + date) | Gestational-age based (`45–60d`) |
| *Cond.* | `Mummification` | Typically 3–5m+ | Common in Murrah | **Suppresses Heat Return Prediction**; fires Red Missed-Calving (`ECD + 7d`) + Prostaglandin Vet Required alert | Post-expulsion vet clearance |

*(Note on `Stillbirth`/`Premature` vs `Late_Term` boundary: `v3.4.0` defines Cow Late-Term `181–259`, Premature Live `230–259`, Stillbirth `260+` vs earlier `TSD v2.0` rough `0–90 / 91–200 / 201–260 / 261+`; **strictly enforce `v3.4.0` boundaries** with conflict `CF-B03` flagged).*

### 8.2 5 Entry Triggers & Twin Exception
Pregnancy loss cascade triggers from:
1. **PD Override:** Updating a previously `Positive` PD test to `Negative`.
2. **Health Record Trigger:** Logging `Abortion`, `Miscarriage`, `Pregnancy Prolapse`, or `Mummified Fetus Expelled` (`Severe`/`Critical`) while animal is `Pregnant` or `Dry`.
3. **Late Heat Return (when Positive PD):** Logging Heat while an active pregnancy exists (prompts confirmation: `"Animal is marked Pregnant — report Early Pregnancy Loss?"`).
4. **Natural Service Failure:** Failure after `bullType = Natural_Service`.
5. **Manual Declaration Form (IAP Quick Action #15 — "Record Pregnancy Loss"):** Visible for Active females who are `Pregnant`, `Dry`, OR `Open` with a `Positive` PD within the last `310 days` and no `calving_record` (capturing missed EED).

**Twin Pregnancy Surviving-Sibling Branch (`survivingTwinConfirmed = true`):**
- If one fetus aborts/is delivered prematurely in a confirmed twin pregnancy and farmer selects **`Surviving twin confirmed alive`**, log the partial `PregnancyLossRecord`, **suppress pregnancy closure, keep `isPregnantConfirmed = true`, keep `CALVING_EXPECTED` and `Dry` alerts active**, and schedule a 7-day veterinary re-check!

### 8.3 Pre-Calving & Post-Calving Prolapse Emergency Protocol
- When condition `Pregnancy Prolapse` (`Vaginal`, `Cervical`, or **`Uterine`**) is logged:
  - Immediate interactive triage: *"Is tissue partially visible while lying down (Vaginal/Cervical) or is the entire uterus outside the body (Uterine)?"*
  - **`Uterine` Prolapse:** Launches a **Full-Screen Red Non-Dismissible Emergency Overlay**:
    - Big 1-Tap `[ 📞 CALL EMERGENCY VET ]` (dials `emergencyVetContact` from Settings or record `vetContact`).
    - Illustrated 4-step stabilization instructions: *1. Keep dam calm/lying in clean shaded area; 2. Cover exposed uterus with clean moist cloth soaked in lukewarm saline/potassium permanganate solution; 3. Do NOT push back unwashed or tie tightly; 4. Protect from crowding/dogs.*
    - Non-dismissible until `[Vet Contacted / Attended]` logged.

### 8.4 Endemic Brucellosis, Quarantine Lock & Biosecurity Cascades
- **Retained Placenta 18-Hour Timer (`Alert #17`):** Whenever `retainedPlacenta` is `Yes` or `Unknown` at `lossTime` (or `userRecordedAt`), schedules a **local `WorkManager` (`OneTimeWorkRequest`) notification** delayed `18 hours` (`12h`/`18h`/`24h` configurable in Settings). Non-dismissible until `retainedPlacentaResolvedDate` is entered (`snooze` restricted to `1h`/`3h` only; bulk dismiss disabled).
- **Safe Disposal Prompt:** Checklist confirmation that aborted fetus/placenta was buried deep or burned cleanly (biohazard control against Brucellosis spread to dogs/other cattle).
- **Brucellosis Escalation (`Mid_Term` / `Late_Term` / `Stillbirth`):**
  - Displays non-dismissible zoonotic hygiene warning (*gloves, no bare-hand contact*).
  - If `brucellosisTestOrdered == Yes/Pending`, triggers **`Alert #18 (Herd Disease Screening)`** + yellow `"Lab Results Pending"` chip on Card 4 header + Pregnancy Loss Detail Card 4.
  - **Brucellosis Positive Cascade:**
    1. Sets `AnimalEntity.quarantineFlag = true` → injects prominent Red **`QUARANTINE`** chip beside status badge in **Animal Profile Card 1** and increments Dashboard `"Animals in quarantine: [N]"` red counter.
    2. Locks herd exposure audit & fires **Critical Herd Brucellosis Alert** (Non-dismissible until `governmentReportingDone == true` AND `quarantineEndDate != null`).
    3. Appends immutable entry to `statusHistoryJson` and logs **Activity Type 18 (`Lab Results Updated`)**.
- **Herd Epidemic Detection (`Alert #19`):**
  - Room query (`Index 19: farmId + lossDate + lossType`) runs on every save and app foregrounding: counts all non-deleted `pregnancy_loss_records` in rolling **30 days**.
  - When count $\ge N$ (**default `3`**, configurable `2/3/4/5` in Settings; see `CF-B07`):
    - Renders full-width **Red Dashboard Top Banner** overriding normal card order: *"⚠ HERD ALERT: [N] pregnancy losses in last 30 days — possible disease. Tap to view."*
    - Bulk dismiss disabled until veterinary visit and/or government reporting is logged; Tier 1 Gemini AI analyzes pattern across affected animals (e.g., feedlot/mycotoxin vs infectious abortion cluster).
- **Insurance Integration (`INS v3.3.0` Handoff):** Auto-queries `InsurancePolicyEntity` for active cover; if 1 active policy exists, auto-links `insurancePolicyId` and surfaces amber tappable badge (`"Insurance policy may apply — tap to inspect"`). Note standard government schemes often apply `> 90 days` gestation threshold for claims.

### 8.5 Atomic 15-Step PLM Transaction, Scoped Alert Purge & Screens
All PLM writes execute inside a single Room `@Transaction` (tagged with shared `cascadeId` in `SyncQueueDao`):
1. Insert `PregnancyLossEntity`.
2. Update `AiRecordEntity.outcome` (`Pregnancy_Lost` / `Resulted_In_Stillbirth`) & `pdTestResult` (if overridden).
3. Update `AnimalEntity`: set `isPregnantConfirmed = false` (plus `economicFlag = DRY_AND_OPEN` if `DRY`, or `productionStage = RECENTLY_CALVED` for term `Stillbirth`/`Premature_Live_Birth`), `expectedCalvingDate = null`, `lastBreedingDate = null`, `earliestRebreedDate`, `lifetimePregnancyLossCount += 1`, `lastPregnancyLossDate`, `lastPregnancyLossPhase`, `repeatBreederFlag` (if threshold reached), `quarantineFlag` (if applied), `dryEndedEarly` / `dryEndedEarlyReason`.
4. **Scoped Ghost Alert Purge:** Hard-delete *only* future alerts where `animalId == target AND linkedAiId == targetAiId AND type IN (Calving_Expected, Dry_Off_Phase_1, Dry_Off_Phase_2, Dry_Off_Phase_3, PD_Test_Due)` — preserving alerts belonging to any prior lactations or surviving pregnancies!
5. Generate applicable PLM Alerts (`#17`–`#21`) + update rolling `Alert #19` Epidemic count.
6. Prompt / create `CalvingRecordEntity` (for `Stillbirth` / `Premature_Live_Birth`) and newborn `AnimalEntity` (for live premature).
7. Write **`🤖 AUTO-GENERATED`** `ActivityEntity` (`Activity Type 17: PREGNANCY_LOSS_RECORDED`).
8. Invalidate `QueryCacheDao` (`dashboard_stats`, `animal_profile`, `breeding_history`, `alert_list`, `recent_activities`) and update FTS5 search index post-commit.

**New Screens:**
- **Screen A — `PregnancyLossFormRoute(animalId)`:** 9-section adaptive Compose form (1. Loss Date/Time & Auto-Gestation Badge; 2. Loss Type 7-Card Selector; 3. Twin Survival Guard; 4. Clinical Signs; 5. Fetal/Placenta Biohazard Disposal; 6. Retained Placenta 18h Toggle; 7. Vet Intervention & Cost; 8. Adaptive Brucellosis/Quarantine Investigation; 9. Delivery Details / Follow-up Notes) + post-save 15-action confirmation checklist.
- **Screen B — `PregnancyLossDetailRoute(lossId)`:** Full-width urgency banner, 7 collapsible cards (1. Overview + Insurance link; 2. Animal at Loss + Grandfathered note; 3. Retained Placenta & Health; 4. Disease Investigation + `[Update Test Results]` Bottom Sheet; 5. Delivery Details + `[Create Calving/Calf]`; 6. Chronological Follow-Up Timeline + `[Add Follow-Up Note]`; 7. Therapeutic Termination Details).

---

## 9. Flagged Breeding, Transition & PLM Conflicts

| Conflict ID | Topic | Earlier / Alternate Spec | Latest Spec Adopted in Chapter 05 | Android Engineering Resolution |
|---|---|---|---|---|
| **CF-B01** *(updates CF-07)* | **Double Insemination Window** | **24 hours** (`11.4.6`, `TSD.md`, early `v12.0.0.3` lines 1–273) | **36 hours** (`App Technical Specification Version.md` lines 274–415, `v12.0.0.3` rev / `v4.2.1` & `v12.0.0.4` / `v4.2.2`) | Implement **36 hours** (`< 36h` merge; `>= 36h` Universal AI Auto-Fail). Migrate any 24–35.9h falsely failed historical records during schema migration. |
| **CF-B02** | **PD & Minimum Breeding Age Bounds** | Heat form `13+m`, PD `60–90d` vs `90d` (`TSD.md` §30), Doubtful retest `+15d` (`TSD.md` §31) | AI hard block **`>= 15 months (450 days)`** (`v12.0.0.4`), PD default **`75 days`** (`60–90d` configurable), Doubtful **`+14d`** | Enforce `450d` hard block on AI, warn `13–14m` on Heat; make PD days (`75d` default) & Doubtful (`14d` default) configurable in Breeding Settings. |
| **CF-B03** | **Gestation Phase Boundaries (Prolapse vs PLM)** | `TSD v2.0` (`Prolapse` lines 1–720): Cow phases `0–90`, `91–200`, `201–260`, `261+`; Buffalo `0–100`, `101–220`, `221–280`, `281+` | **`PLM v3.4.0`** (`lines 732+`): EED `1–45`, Early `46–90`, Mid `91–180`, Late `181–259` (Cow) / `181–289` (Buff), Premature Live `230–259`/`260–289`, Stillbirth `260+`/`290+` | Adopt **`PLM v3.4.0` clinical loss thresholds** (aligned to real retained-placenta & Brucellosis clinical onset at Day 46/91/181) paired with **`TSD v2.0` Uterine Prolapse Emergency & Mummification flows**. |
| **CF-B04** | **Barren / Repeat Breeder Thresholds** | `> 120d` open (`11.4.6` / `5. Validation`), `3+` failed AIs (`TSD`), `365d` / `730d` no conception | `>= 3` failed AIs OR `>= 3` lifetime losses (`PLM v3.4.0`, configurable `2/3/4`) + Days Open alerts (`> 120d`/`150d` Cow, `> 180d` Buff) | Track both `consecutiveAiFailures >= 3` and `lifetimePregnancyLossCount >= 3` for `Alert #21`; surface `>120/150/180d` open in Reports & Card badges. |
| **CF-B05** | **Transition Tracker Mode (42-Day Daily vs Zero-Friction Close-Up)** | `V11.5–V11.6`: Daily Bunk/BCS/Rumination/Temp from Day `-21` to `+21` (`transition_monitoring_logs`) | **`V11.10`**: Close-Up (`-26d` to `0`) **Exception-Based ("No News Is Good News")** via `transitionDietStartedAt` + `treatment_records.isCloseUpAnomaly` | Default to **`V11.10` Exception-Based Close-Up** (`SlideToConfirmGate` + 3s `Report Issue` sheet); expose optional `"Enable Detailed Daily Transition Log (-21d to +21d)"` toggle in Settings. |
| **CF-B06** | **Transition Predictive ML Runtime** | PWA specs prescribe a 15MB TensorFlow.js WASM/WebGPU neural net | Native Android (`App-Size Optimized`, zero bloated WASM runtime) | Execute **deterministic biological rules in Kotlin Coroutines** (`Off Feed < 7d -> Ketosis Risk`, `Severe Edema + High BCS -> Dystocia Risk`) + **`Firebase.ai`** (Tier 1) clinical advisory when online. |
| **CF-B07** | **Herd Epidemic Rolling Window & Alert ID Collisions** | Transition spec numbered `#15–#16`; Insurance numbered `#15–#16`; PLM numbered `#17–#21` + Epidemic `2` in early draft vs **`3` (configurable `2–5`)** in `PLM v3.4.0` | **`PLM v3.4.0` default = `3` losses in 30 days (configurable `2/3/4/5`)**; Unified non-colliding Alert IDs | Standardize **Unified 24-Type Alert Registry** in Chapter 09 §2.1: Base `1–14`, Insurance `15–16`, PLM `17–21` (`17` Retained Placenta, `18` Disease Screening, `19` Herd Epidemic, `20` Re-Breed, `21` Repeat Breeder), Close-Up `22–23` (`22` Feed Procurement, `23` Ration Start), Brucellosis Quarantine `24`. |
| **CF-B08** | **Stillbirth Lactation Increment Guard** | `PLM v3.4.0 §4.8` auto-increments `lactationNumber += 1` for term `Stillbirth`; `TSD v2.0 §7.2` blocks `lactationNumber` increment on Prolapse/Stillbirth unless calf alive | **Prompted Conditional Guard (`§5.2`)**: Term Stillbirth (`>=260d` Cow / `>=290d` Buff) increments `lactationNumber` (`lactationType = POST_LOSS`) *only* if dam is confirmed milking, blocking increment when prolapse-loss aborted without lactation | Prevents silent herd average milk yield distortion while honoring colostrum-milking term losses. |
