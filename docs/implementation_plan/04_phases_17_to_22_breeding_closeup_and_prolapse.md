# Volume 04 — Phases 17 to 22: Breeding, `36h` Auto-Fail, Transition `V11.10` & Prolapse `PLM v3.4.0`

**Phase Coverage:** Phases `17` – `22` (`30` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/05_breeding_transition_and_prolapse_spec.md`, `06_health_veterinary_and_milk_safety.md`, `09 §2.1`, `10 §1` (`CF-07`, `CF-10`, `CF-B01` – `CF-B08`)  
**Target Outcome:** Complete reproductive engine featuring Predictive Estrus (`HeatListRoute` #19) & `7 AM–7 PM` AI technician clamp, **36-Hour Double-AI & 15-Step Universal AI Auto-Fail Transaction** (`AiRecordsListRoute` #20), Circular Breeding Wheel + Twin Calving Cascade (`PregnancyListRoute` #21, `CalvingListRoute` #22, **`EventsCalendarRoute` #27**), Barren Clearance (`Anestrus` post-loss clocks) & 3-Phase Dismissal-Aware Dry Period, **`V11.10` Exception-Based Close-Up (`CloseUpWatchlistRoute` #28 + `SlideToConfirmBar` + Day -1 Empty Trough Trap + Detailed Bunk/BCS)**, and **`PLM v3.4.0` + `TSD v2.0` Pre/Post-Calving Prolapse Triage & Emergency Overlay**, `18h` Retained Placenta Timer, `Mummification` Vet Alert, `Therapeutic_Termination` suppression, Brucellosis Quarantine Lock, and Rolling 30-Day Herd Epidemic Banner.

---

## Phase 17 — Predictive Heat Tracking (`HeatRecordEntity`) & AM/PM Shift Clamp

- **Phase Dependency Gate:** Phase 11, Phase 13 & Phase 16 completed.
- **Resolved Conflicts:** `Ch 05 §2` (`13–14m` Heat Category B warning vs `15m` AI hard block; weighted estrus formula excluding `<15d` / `>35d` outliers).

### High-Level Milestone & Completion Gate
- **Milestone:** Build `HeatFormRoute` (#23, `testTag = "heat_save_btn"`), **`HeatListRoute` (#19)**, live optimal AI window banner with `7 AM – 7 PM` technician clamping, and the weighted estrus cycle predictor across $\ge 3$ recorded heats.
- **Exit Gate:** Selecting any heat time displays live clamped AI service guidance; saving deduplicates same-date heat records, checks 21-day post-calving VWP warning, updates `nextExpectedHeatDate`, `HeatListRoute` summarizes upcoming/overdue estruses cleanly, and post-save offers 1-tap transition to `AiServiceFormRoute`.

### Engineering & Domain Contracts
- **`OptimalAiWindowCalculator` (`Ch 05 §2.2`):**
  - Base window: `[heatTime + 12h .. heatTime + 18h]` (outer `24h`).
  - AM Heat -> `"Optimum AI Time: Today Evening (PM)"`; PM Heat -> `"Optimum AI Time: Tomorrow Morning (AM)"`.
  - **7 AM – 7 PM Shift Clamp:** Any window start between `19:00` and `06:59` clamps displayed start cleanly to **`07:00 AM next service morning`** with explanatory badge. Color coding: Green (upcoming), Yellow (closing soon), Red (missed).
- **`WeightedHeatCyclePredictor` (`>= 3` records):**
  - Consecutive intervals $I_k = \text{Heat}_k - \text{Heat}_{k-1}$. Exclude outliers (`< 15d` or `> 35d`, flagged `Irregular`).
  - Intensity weights: `STRONG = 1.5`, `MODERATE = 1.0`, `WEAK = 0.7`, `SILENT = 0.5`.
  - $\text{AvgCycle} = \frac{\sum (I_k \cdot w_k)}{\sum w_k}$.
  - StdDev tiers: `< 3d` Green (`Regular`), `3–5d` Yellow (`Slightly Irregular`), `> 5d` Red (`Irregular — Vet Consult` -> fallback `21d` Cow / `24d` Buffalo).
  - Schedules `HEAT_EXPECTED` (`nextExpectedHeatDate - 2d`) and post-window `MISSED_HEAT_CHECK` (`+5d`).

### 5 Micro-Steps
1. **Step 17.1 — Wire `<AnimalSelect(HEAT_REGISTER)>` & `13–14m` Heat Maturity Warning:**
   - Filter Active Females `>= 13m`, non-pregnant; hard-block `< 13m` or Male; surface soft Category B confirm at `13–14m`; render Days-Open semantic pill (`60–90d` Green, `91–120d` Yellow, `121+d` Red).
2. **Step 17.2 — Build Heat Form Inputs (`Today/-1d/-2d`, Quick Times, Weighted Intensity Cards, Symptoms):**
   - Implement `60.dp` intensity cards (`Strong 1.5x .. Silent 0.5x`), 9 symptom checkboxes + `100-char Other`, and `200-char` voice-enabled notes (`gu`/`hi`/`en`).
3. **Step 17.3 — Implement Live `OptimalAiWindowCalculator` Banner with `7 AM–7 PM` Clamp:**
   - Update reactive Compose banner immediately on time selection; persist `12–18h` and clamped service window cleanly.
4. **Step 17.4 — Implement `WeightedHeatCyclePredictor` & Duplicate/VWP Guards:**
   - Hard-block duplicate `(animalId, heatDate)` (Category E); trigger Category B warning if `(heatDate - lastCalvingDate) < 21d`; compute weighted cycle when $\ge 3$ heats exist.
5. **Step 17.5 — Build Atomic Heat Save, `HeatListRoute` (#19) & Post-Save AI Action Sheet:**
   - Invoke Universal Auto-Fail if prior pending AI `>= 36h` (or prompt Loss if Pregnant); update `lastHeatDate` / `nextExpectedHeatDate`; build **`HeatListRoute` (#19)** showing active/predicted heat windows & Cycle Consistency chips alongside 10s Post-Save Sheet (`[Schedule AI Now]`, `[Set Reminder]`, `[View Breeding History]`, `[Done]`).

### Verification Matrix
- **Unit Test (`HeatPredictorTest`):** Verify `22:00` Heat clamps Optimal AI Start to `10:00 AM` (`12h` -> next morning, respecting `7 AM–7 PM`); verify `08:00 AM` Heat displays `Today 8:00 PM` or clamps `7 AM–7 PM`; verify weighted cycle ignores a `42d` outlier and weights `STRONG (1.5)` higher than `SILENT (0.5)`.

---

## Phase 18 — Artificial Insemination & the `36h` Double-AI / Auto-Fail State Machine

- **Phase Dependency Gate:** Phase 17 completed.
- **Resolved Conflicts:** `CF-07` & `CF-B01` (**Strictly `36 hours`** threshold: `< 36h` splits/merges as Double Insemination; `>= 36h` triggers the 15-Step Universal AI Auto-Fail), `CF-10` & `CF-B02` (`< 450d` Hard Block; `15–18m` Cow / `15–24m` Buffalo Soft Warning).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `AiServiceFormRoute` (#24, `testTag = "ai_save_btn"`), **`AiRecordsListRoute` (#20)**, Pedigree Inbreeding Guard, backward `-18h` Auto-Heat linking, and the canonical **15-Step Room Auto-Fail `@Transaction`**.
- **Exit Gate:** Logging a second AI `< 36h` merges cleanly with `isSplitInsemination = true` without incrementing `consecutiveAiFailures`; logging Heat or AI `>= 36h` later deterministically auto-fails the pending AI, purges `PD_TEST_DUE`, increments `consecutiveAiFailures`, and triggers `Alert #21` at `>= 3`.

### Engineering & Transaction Contracts
- **`36h` Classifier (`AiStateClassifier`, `Ch 05 §3.3`):** Given latest pending `AiRecordEntity` at $T_{\text{prev}}$ and new Heat/AI at $T_{\text{new}}$ ($\Delta T = T_{\text{new}} - T_{\text{prev}}$ via `serverNormalizedAt`):
  - `< 36h`: **Same Estrus / Split Double AI** (`isSplitInsemination = true`, `splitPartnerAiId = prev.aiId`, no failure increment).
  - `36h .. 17d`: **Short/Irregular Return** -> Soft Confirm Dialog -> executes Universal Auto-Fail (`+1` failure).
  - `18d .. 40d+`: **Normal / Delayed / Overdue Return** -> executes Universal Auto-Fail (`+1` failure) silently with subtle toast (or prompts PLM if `Positive` PD existed).
- **15-Step Atomic Auto-Fail `@Transaction` (`Ch 05 §3.3`):**
  1. Validate Female, Active, Age `>= 450d` (`15–18m` Ind / `15–24m` Buff soft confirm).
  2. Evaluate $\Delta T$ vs `36h` on active pending AI.
  3. Update prior `ai_records.pdTestResult = NEGATIVE`.
  4. Set `pdResultMethod = "Auto-Failed by Subsequent Event"`.
  5. Set `outcome = OPEN_NO_CONCEPTION`.
  6. Stamp `serverNormalizedAt` & `updatedAt`.
  7. Hard-delete `PD_TEST_DUE` linked to `precedingAiId`.
  8. Increment `AnimalEntity.consecutiveAiFailures += 1`; if `>= 3` -> `repeatBreederFlag = true` + generate `Alert #21`.
  9. Maintain `isPregnantConfirmed = false` (preserving orthogonal `MILKING`/`DRY`/`HEIFER`).
  10. Insert new `HeatRecordEntity` / `AiRecordEntity`.
  11. Schedule new `PD_TEST_DUE` (`aiDate + pdReminderDays`, default `75d`) & clear `HEAT_EXPECTED`.
  12. Create auto-expense (`Breeding & Reproduction > Insemination Straws`, `isAutoGenerated = true`) if `cost > 0`.
  13. Write `ActivityEntity` (`AI_AUTO_FAILED` + `AI_CREATED`/`HEAT_CREATED`).
  14. Enqueue all mutated records to `SyncQueueDao` (`Tier 2`, shared `cascadeId`).
  15. Invalidate `QueryCacheDao` & update FTS5 post-commit.

### 5 Micro-Steps
1. **Step 18.1 — Enforce `450d` Breeding Floor, `<AnimalSelect(AI)>` Priority Sort & Night-Time Typo Guard:**
   - Bubble animals with a `< 48h` Heat to top with green `"Recent Heat"` badge; show Category B confirm when AI time is between `7:00 PM` and `7:00 AM`.
2. **Step 18.2 — Build Semen Catalog, Natural Service Form & Pedigree Inbreeding Guard:**
   - Support `Registered_Semen` (cooperative catalog + last-5 history + `batchNumber`), `Local_Bull` / `Natural_Service`, AI Technician dropdown + phone, Cost toggle, and live read-only **PD (`+75d`) & Tentative ECD (`+280d`/`+310d`)** preview box.
   - Check selected Sire vs `animal.fatherId`, grandsires, and siblings; fire Category B Inbreeding risk dialog on match.
3. **Step 18.3 — Implement `-18h` Backward Auto-Heat Generation & Same-Timestamp Straw Deduplication:**
   - Prompt/create synthetic `HeatRecordEntity(entryMethod = AUTO)` stamped `AI - 18h` when no prior Heat exists within 48h; block exact duplicate `(animalId + aiDate + batchNumber + bullId)` (Category E).
4. **Step 18.4 — Build the `36-Hour` Delta Classifier & Split-Insemination Merger:**
   - Implement exact millisecond `36 * 3600_000L` boundary check on `serverNormalizedAt`; handle Split link UI badge (`"Double Insemination"`) vs `36h–17d` confirmation modal.
5. **Step 18.5 — Implement 15-Step Atomic Auto-Fail `@Transaction`, `AiRecordsListRoute` (#20) & Technician Analytics:**
   - Write single Room `@Transaction` method inside `BreedingRepository` covering all 15 steps cleanly; build **`AiRecordsListRoute` (#20)** featuring PD-Pending / Split-Double badges, 1-tap `[Log PD]` action, and technician conception-rate summary view.

### Verification Matrix
- **Room Transaction & Boundary Test (`AiAutoFail36hTest`):** Assert `35h 59m` delta merges cleanly with `consecutiveAiFailures == 0`; assert `36h 01m` auto-fails prior AI with `pdResultMethod = "Auto-Failed by Subsequent Event"`, purges old `PD_TEST_DUE`, preserves `MILKING` lactation stage, and flips `repeatBreederFlag = true` on 3rd failure.

---

## Phase 19 — Pregnancy Diagnosis (`PD`), Breeding Wheel, Twin Calving & `EventsCalendarRoute` (#27)

- **Phase Dependency Gate:** Phase 18 completed.
- **Resolved Conflicts:** `CF-B02` (PD default `75d` inside `60–90d` configurable window; Doubtful retest `+14d`; overdue escalation Day `+80` Orange / `+85` Red weekly repeat), `CF-B08` (Stillbirth lactation guard).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `PdTestFormRoute` (#25, `testTag = "pd_result_selector"`), `PregnancyListRoute` (#21), interactive 280/310-day circular **Breeding Wheel** inside Animal Profile Card 4, Dual-Mode `CalvingFormRoute` (#26, `testTag = "calving_save_btn"`) + `CalvingListRoute` (#22) with Twin sub-cards, `20–40 kg` calf weight guard, **Colostrum `2h` Inline Safety Card (`0–6h`)**, and **`EventsCalendarRoute` (#27)** monthly Breeding + Health scheduler.
- **Exit Gate:** Positive PD schedules Calving (`-7d`), 3-Phase Dry, and Close-Up (`-26d/-21d`); Doubtful snoozes PD by `+14d`; overdue PD escalates Orange at Day `+80` & Red weekly from Day `+85`; Calving upgrades `Heifer -> Adult`, sets 7-day `Recently_Calved`, spawns 1–2 Calves, enforces Colostrum safety, and populates `EventsCalendarRoute`.

### Engineering & Cascade Contracts
- **PD Outcomes FSM & Overdue Escalation (`Ch 05 §4.2`):**
  - `POSITIVE`: `isPregnantConfirmed = true`, editable `expectedCalvingDate` (`280d`/`310d`), `consecutiveAiFailures = 0`, schedules `CALVING_EXPECTED (-7d)`, `DRY_PERIOD_REMINDER` (`-75d/-90d`), `TRANSITION_FEED_PROCUREMENT (-26d)`, `CLOSE_UP_RATION_START (-21d)`.
  - `NEGATIVE`: `outcome = OPEN_NO_CONCEPTION`, `consecutiveAiFailures += 1`; **PLM Override Hook:** if prior PD on same AI was `POSITIVE`, automatically routes into Phase 22 Pregnancy Loss Cascade instead.
  - `INCONCLUSIVE_DOUBTFUL`: Snoozes `PD_TEST_DUE` by **`+14 days`** (`snoozeRetestDate`) without resetting failures.
  - **Overdue PD Escalation:** Day `+75` Pending (`Yellow`) -> Day **`+80` Overdue (`Orange`)** -> Day **`+85+` Urgent (`Red`, repeats weekly)**.
- **Calving Atomic Chain Reaction (`Ch 05 §5.3`):**
  - Calf Birth Weight (`20–40 kg` optimal range; `< 20` or `> 40 kg` fires soft Category B confirmation).
  - Updates Mother: `lactationNumber += 1` (guarded on Prolapse/Stillbirth per Phase 22), `totalCalvings += 1`, `ageGroup = ADULT`, `productionStage = RECENTLY_CALVED` (`recentlyCalvedUntil = calvingDate + 7d` -> Day +8 `MILKING`), `DIM = 0`, clears `isPregnantConfirmed`, `expectedCalvingDate`, `transitionDietStartedAt`, and exits Close-Up Watchlist.
  - Spawns 1 or 2 Calf `AnimalEntity` (`motherId`, `sireId = lastAi.bullId`, `dob = calvingDate ACTUAL`, placeholder `"[Dam]-C01"` or Cultural Name suggestion).
  - **Colostrum `2h` Inline Safety Card (`0–6h` Post-Calving):** Pinned orange/red reminder card on Dam & Newborn Calf profile (`"Feed 2–3 L first colostrum within 2 hours"`) clearing cleanly once marked Fed.
  - Schedules `DEHORNING_DUE (+28d)` for **Cow calves ONLY** and `POST_CALVING_BREEDING_PENDING (+90d)`.

### 5 Micro-Steps
1. **Step 19.1 — Build `PdTestFormRoute` (#25), `PregnancyListRoute` (#21), `CalvingListRoute` (#22) & Day `+80/+85` Overdue Ladder:**
   - Warn if `testDate` outside `60–90d` post-AI; support Method (`Manual Palpation`, `Kit`, `Ultrasound`), editable `expectedCalvingDate`, Cost link, overdue Day `+80` Orange / `+85` weekly Red escalation, and dedicated Confirmed Pregnancies & Calving Directory tabs.
2. **Step 19.2 — Implement PD Outcomes FSM & Breeding Wheel Canvas Widget:**
   - Render `Canvas` circular 280/310-day arc in Card 4 with Day-75 Diamond PD Marker (Hollow = Pending, Solid Green = Confirmed, Solid Red = Failed).
3. **Step 19.3 — Build Dual-Mode `CalvingFormRoute` (#26) with Twin Cards, `20–40 kg` Check & Gestation Guard:**
   - Quick Entry (5 fields) vs Detailed Entry (Calving Ease 1–5 stars, Complications multi-select, Placenta, Post-Calving Condition, `20–40 kg` Category B calf weight sanity bound, 5 photos). Expand Calf 1 & Calf 2 cards (`CalfDetailJson`) cleanly on Twin selection; warn/override if gestation `< 250d` Cow / `< 280d` Buffalo.
4. **Step 19.4 — Enforce Colostrum `2h` Safety Card, Modal Block, Stillbirth Waste Prompt & Deletion Lock:**
   - Surface inline Colostrum `2h` Safety Checklist Card during `0–6h` post-calving; block live-calf save if `colostrumFed == false` behind Red Warning Modal (`"I acknowledge the calf mortality risk"`). Prompt `COLOSTRUM_NO_CALF` logging on stillbirth; enforce Category A/F Calving deletion lock while linked calf exists.
5. **Step 19.5 — Implement Atomic Calving `@Transaction`, Newborn Onboarding & `EventsCalendarRoute` (#27):**
   - Commit Dam update, Calf 1/2 inserts, Alert clears/spawns, `EXPENSE` (`Calving Assistance`), and `Activity` inside 1 Room transaction + `SyncQueue`.
   - Build **`EventsCalendarRoute` (#27)** monthly visual Breeding + Health calendar (Heatmap dots for Expected Heats, PDs, Due Calvings, Vaccinations, Deworming) reachable from Dashboard card, Herd filter, & Navigation Drawer Accordion #3.

### Verification Matrix
- **Room Transaction Test (`CalvingAndPdCascadeTest`):** Confirm `POSITIVE` PD on Buffalo sets `expectedCalvingDate = aiDate + 310d` and schedules Dry `Day 220` + Close-Up `Day 284/289`; assert PD unanswered at `+80d`/`+85d` escalates Orange/Red; record Twin Live Birth for a `HEIFER` -> verify 2 Calf entities + `Heifer -> ADULT` + `lactationNumber = 1` + `DEHORNING_DUE` created (Cow) / `0` dehorning (Buffalo) and Calving deletion locks until calves deleted.

---

## Phase 20 — Barren / Repeat Breeder Detection & 3-Phase Dry Period Automation

- **Phase Dependency Gate:** Phase 19 completed.
- **Resolved Conflicts:** `CF-B04` (Dual trigger: `consecutiveAiFailures >= 3` OR `lifetimePregnancyLossCount >= 3` for `Alert #21`, plus `> 120/150/180d` Open, Anestrus post-loss clocks & `365/730d` advisories), `Ch 05 §6.2` (Dismissal-Aware 3-Phase Dry Automation).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement Barren & Repeat Breeder tracking (including exact **Anestrus Post-Loss Clocks** and `>= 20-char` Vet Clearance enforcement), and the complete Dismissal-Aware **3-Phase Dry Period Engine** (Phase 1 Taper Guide, Phase 2 Step-Down, Phase 3 Midnight transition, Dry Milk Block, Early Welfare Check, Extended Milking, and Dry Loss).
- **Exit Gate:** `phase1Dismissed` cleanly downgrades Phase 2 to a passive blue IAP card under `SMART` mode; attempting to milk a `DRY` cow triggers the hard-stop modal; clearing Repeat Breeder requires a `>= 20-char` veterinary finding; post-loss anestrus timers respect loss severity cleanly.

### Engineering & Domain Contracts
- **Repeat Breeder & Anestrus Matrix (`Ch 05 §6.1`):**
  - `Alert #21`: `consecutiveAiFailures >= threshold` (`3` default) OR `lifetimePregnancyLossCount >= threshold` (`3`).
  - Open Escalations: `120–150d` Cow / `180d` Buffalo (`Warning`), `365d` (`Orange Vet Exam`), `730d` (`Red Culling Evaluation`).
  - **Anestrus (Barren) Post-Loss Involution Clocks:** Resets re-breeding clock after pregnancy loss: `EED 60d`, `Mid-Term 90d`, `Late-Term 120d`, `Stillbirth 90d`, **`Mummification -> Immediate Vet Alert`** (flags `Alert #20` & `Barren` watch if unbred past window).
  - Clearance: Card 4 persistent Orange banner clears only via `[Mark as Cleared — Vet Examined]` (`>= 20-char` vet note OR Reproductive Exam record OR `productionStage = BARREN`).
- **3-Phase Dry Period Schedule (`DryDate = ECD - 75d Cow / - 90d Buffalo`):**
  - *Phase 1 (`-17d` to `-16d` Yellow):* Expandable **Dry Prep Guide** (`10d` before: cut concentrate/feed intake; `Week 1`: reduce to `1x/day` milking; `Week 2`: skip to `48h`; `Last 72h`: abrupt stop + dry-cow intramammary tube checklist). Setting `phase1Dismissed = true` silences Phase 2 alerts in `SMART` mode (rendering a passive blue IAP card instead; `ALWAYS_ACTIVE` overrides; `PASSIVE_ONLY` hides alerts).
  - *Phase 2 (`-15d` to `-1d` Orange):* Daily step-down checklist + `[Extend +7/14/21d]`.
  - *Phase 3 (`Day 0` Midnight Green 5s Toast):* Fires regardless of Phase 1/2 dismissal; flips `MILKING -> DRY`, `isMilking = false`.

### 5 Micro-Steps
1. **Step 20.1 — Implement Repeat Breeder (`Alert #21`), Escalating Open-Days & Anestrus Post-Loss Clocks:**
   - Compute Open Days and exact Anestrus post-loss involution clocks (`EED 60d`, `Mid 90d`, `Late 120d`, `Stillbirth 90d`, `Mummification -> Immediate Vet Alert`) deterministically.
2. **Step 20.2 — Build Mandatory `>= 20-Char` Veterinary Clearance & `Barren` Suppression Sheet:**
   - Enforce minimum 20-char input on clearance; marking `BARREN` halts Heat/Breeding alerts and feeds Culling Cost-of-Open-Days reports.
3. **Step 20.3 — Implement Dismissal-Aware 3-Phase Dry Period Evaluator, Prep Guide & Phase-3 Worker:**
   - Render the 4-stage Dry Prep Guide (`10d` feed cut, `W1 1x/d`, `W2 48h`, `72h` stop) inside Phase 1/2 alerts & IAP cards; transition Phase 1/2/3 cleanly respecting `UserPreferences.dryPeriodAlertMode` (`SMART`/`ALWAYS_ACTIVE`/`PASSIVE_ONLY`).
4. **Step 20.4 — Enforce Dry-Cow Milk Block & Manual Early-Dry (`> 100d`) Welfare Dialog:**
   - Display 4-option hard-stop dialog when recording milk on a `DRY` animal; require `200-char` reason + vet checkbox + 30d follow-up if drying `> 100d` pre-ECD.
5. **Step 20.5 — Handle Extended Milking Past DryDate, Retroactive ECD Shift & `DRY_AND_OPEN` Loss Transition:**
   - Recalculate dry countdowns on ECD edits; trigger Orange overdue-dry alerts (`[Mark Dry Now]`, `[Extend]`, Data Health flag `> 30d`); transition Dry cows suffering loss to `economicFlag = DRY_AND_OPEN`.

### Verification Matrix
- **Unit & Worker Test:** Confirm `phase1Dismissed = true` + `SMART` mode produces zero push notification & passive IAP card during `-15..-1d` while still flipping `MILKING -> DRY` on `Day 0`; verify clearing Repeat Breeder rejects a `10`-char note and accepts a `25`-char vet note; verify `Mummification` emits immediate Vet Alert rather than `60d` wait.

---

## Phase 21 — Close-Up Period & `V11.10` Exception-Based Transition Tracker

- **Phase Dependency Gate:** Phase 19 & Phase 20 completed.
- **Resolved Conflicts:** `CF-B05` & `CF-AI06` (**`V11.10` Exception-Based Close-Up** default, eliminating mandatory daily `-21..+21d` surveys; optional Detailed Bunk/BCS toggle in Settings), `CF-B06` (Zero-WASM deterministic Kotlin Ketosis/Dystocia rules + `Firebase.ai` Tier 1 instead of 15MB TensorFlow.js).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `CloseUpWatchlistRoute` (#28) + Dashboard/Herd **Maternity Watchlist Carousel**, Step 1 `Day -26` Feed Procurement (`Alert #22`), Step 2 `Day -21` Profile Lock & custom **`85%` `SlideToConfirmBar`** (`Alert #23`), Step 3 `3-Second Report Issue` Anomaly Sheet (incl. Clear String Mucus labor alert & optional Bunk/BCS Day `-1` trap), and offline Ketosis/Dystocia risk rules.
- **Exit Gate:** Opening a `<= Day -21` unconfirmed animal dims the profile behind the Lock Card until the user drags the `64.dp` Orange thumb past 85% (double haptic -> emerald `✓` + `transitionDietStartedAt` stamp); tapping `[ ⚠️ Report Issue ]` logs `treatment_records.isCloseUpAnomaly = true` and fires offline Ketosis/Dystocia/Labor guidance immediately.

### Engineering & UI Contracts
- **`CloseUpWatchlistRoute` (#28) & `Maternity Watchlist` Carousel (`testTag = "maternity_watchlist_carousel"`):**
  - Full screen `CloseUpWatchlistRoute` (#28) displays dedicated active watchlist sorted by days to calving (`Red` Anomalies / `-5..-1d`, `Orange` Pending Ration Gate, `Blue` Confirmed On Ration) + summary feed/BCS status.
  - Carousel cards (`160.dp × 140.dp`): 32dp Avatar + Tag, `"T-Minus 14 Days"` / `"Due Today"`, `4.dp` left stripe, and `60.dp` button `[ ⚠️ Report Issue ]` (`testTag = "closeup_report_issue_btn"`).
- **Custom `SlideToConfirmBar` (`testTag = "slide_to_confirm_ration_gate"`):** `80.dp` track, `64.dp` Orange thumb `>>`. Drag `< 85%` springs elastically back (`spring(dampingRatio = 0.7f)`); drag `>= 85%` triggers double `HapticFeedbackType.LongPress`, morphs to Emerald `✓`, saves `transitionDietStartedAt`, clears `Alert #23`, and unlocks profile.
- **Kotlin Pre-Calving Risk Evaluator (`< 5ms` Offline) & Detailed Guards:**
  - *Pre-Partum Ketosis Alert (Red Modal):* `Off Feed` within 7d of ECD (or `< 60%` optional intake x2 days) -> Propylene Glycol (300ml) drench advisory + Vet CTA.
  - *Dystocia Risk Alert:* `Severe Udder Edema` + high BCS (`>= 4.25` in optional detailed mode) around `-5d` -> Vet standby notice.
  - *Mucus Discharge Distinction:* Selecting **Clear String Mucus** triggers `"Sign of approaching labor (24–48 hours)"` toast (distinct from Red foul/cloudy metritis infection path).
  - *Optional Detailed Bunk Score & BCS (`Settings #7` toggle):* **Bunk Score (`Empty / Crumbs / Thin Layer / Half / Untouched`)** + **`0.25`-detent `1.0–5.0` BCS slider**. Selecting **`"Empty Trough (100% Eaten)"` at Day `-1` / `Day 0` fires Category B Trap Alert** (animals naturally reduce intake near labor; verify no typo).

### 5 Micro-Steps
1. **Step 21.1 — Build `CloseUpWatchlistRoute` (#28) & `Maternity Watchlist` Carousel:**
   - Query pregnant females within `[ECD - 26d .. ECD + 5d]` (`transitionDietStartedAt == null` flagged Orange); render full watchlist screen (#28) and `160x140.dp` carousel strip.
2. **Step 21.2 — Implement Step 1 `Day -26` Feed Procurement (`Alert #22`) & Sheet Actions:**
   - Wire `[Log Feed Purchase]` (pre-filling `AddEditTransactionRoute` `Feed & Minerals` with `isTransitionCost = true`) and `[I Already Have Stock]`.
3. **Step 21.3 — Build Step 2 `Day -21` 40% Scrim Lock Card & `SlideToConfirmBar` (`85%` Haptic):**
   - Implement custom Compose drag gesture + elastic spring-back + emerald morph persisting `AnimalEntity.transitionDietStartedAt`.
4. **Step 21.4 — Build `3-Second Report Issue` `64.dp` Sheet & Optional Detailed Bunk (`Day -1` Trap) / `0.25`-BCS Controls:**
   - Render 4 giant toggles (`Off Feed`, `Severe Udder Edema`, `Discharge` [branching Clear String `24–48h` labor toast vs Foul/Cloudy Red alert], `Downer Cow`) + conditional Detailed **Bunk Score (`Empty / Crumbs / Thin Layer / Half / Untouched`)** with Day `-1`/`0` `Empty Trough` Cat-B trap + **`0.25`-detent `1.0–5.0` BCS slider**.
5. **Step 21.5 — Implement Kotlin Ketosis/Dystocia Evaluator, `isCloseUpAnomaly` Save & Strict Exit Lock:**
   - Persist anomaly as `HealthEpisodeEntity` + `TreatmentRecordEntity(isCloseUpAnomaly = true)` & `TransitionLogEntity` (#24); prevent manual watchlist exit until `CalvingRecordEntity` or `PregnancyLossEntity` saves.

### Verification Matrix
- **Robolectric CUJ Test (`CloseUpSlideGateTest` @ `@Config(sdk = [36])`):** Load Cow at `ECD - 19d` (`transitionDietStartedAt == null`) -> assert 40% lock scrim visible -> swipe `slide_to_confirm_ration_gate` 50% and release -> assert stays locked -> swipe 90% -> assert unlocked & `transitionDietStartedAt > 0`; tap `closeup_report_issue_btn` -> check `Off Feed` -> assert Ketosis Red Modal fires offline; select `Empty Trough` at `Day -1` in detailed mode -> assert Cat-B verification prompt fires.

---

## Phase 22 — Pregnancy Loss Management (`PLM v3.4.0`) & Prolapse Emergency (`TSD v2.0`)

- **Phase Dependency Gate:** Phases 18–21 completed.
- **Resolved Conflicts:** `CF-B03` (`PLM v3.4.0` clinical gestational boundaries EED `1–45`, Early `46–90`, Mid `91–180`, Late `181–259/289`, Premature Live `230–259/260–289`, Stillbirth `260+/290+`), `CF-B07` (Epidemic `>= 3` rolling 30d configurable `2–5`; non-colliding IDs `#17–#21`, `#24`), `CF-B08` (Stillbirth lactation guard).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the full **Pregnancy Loss & Prolapse Suite** covering the 7-type classifier + **`Mummification`** & **`Therapeutic_Termination`**, 5 entry triggers, Twin Surviving-Sibling branch, Interactive **Pre-Calving (`Vaginal`/`Cervical`) vs Post-Calving (`Uterine`) Prolapse Triage** & Full-Screen Non-Dismissible **Uterine Prolapse Emergency Overlay**, 18h Retained Placenta timer, Brucellosis Quarantine Lock (`Alert #24`), Rolling 30-Day Herd Epidemic Red Banner (`Alert #19`), Scoped Ghost Alert Purge, and `PregnancyLossFormRoute` (#29) / `PregnancyLossDetailRoute` (#30).
- **Exit Gate:** Recording Uterine Prolapse triggers the non-dismissible red triage screen (lukewarm saline / potassium permanganate cloth guide) until vet contact logged; `Therapeutic_Termination` suppresses infectious Epidemic/Brucellosis alarms; `Mummification` suppresses estrus predictions + adds `ECD + 7d` missed-calving vet warning; recording a partial Twin Loss preserves `isPregnantConfirmed = true`; 3rd loss within 30 days pops the non-dismissible Herd Epidemic Banner.

### Engineering & Transaction Contracts
- **Gestational Classifier (`GestationalLossClassifier`, `Ch 05 §8.1`):** Computes `gestationalAgeDays = lossDate - aiDate` + species (`Cow`/`Buffalo`) -> assigns `LossType`, Retained Placenta risk, and mandatory Re-Breed Wait (`21d` EED -> `90–105d` Late).
  - **`Therapeutic_Termination` (Induced Medical Abortion):** Sets `therapeuticallyInduced = true` and **suppresses automatic Brucellosis / Infectious Herd Epidemic triggers** unless user explicitly flags contagious risk.
  - **`Mummification` Protocol:** Suppresses cyclic Heat prediction timers, creates `Missed-Calving` escalation at `ECD + 7d`, and generates urgent Prostaglandin / veterinary intervention alert (`Immediate Vet Alert`).
- **Pre-Calving vs Post-Calving Prolapse Interactive Triage (`TSD v2.0`, `testTag = "prolapse_emergency_btn"`):**
  - *Stage 1 Triage Selector:* Asks `Before Calving (Vaginal / Cervical)` vs `After Calving / Organ Completely Outside (Uterine)`.
  - `VAGINAL` / `CERVICAL`: Urgent Orange vet referral (`<= 4h`), elevation guidance & truss support note.
  - `UTERINE`: Triggers **Non-Dismissible Full-Screen Red Emergency Overlay**: 1-Tap `[ 📞 CALL EMERGENCY VET ]` + 4 illustrated stabilization steps (incl. **`Wrap organ gently in clean lukewarm saline or mild potassium permanganate-soaked cloth, keep moist and elevated`**); dismisses *only* on `[Vet Contacted / Attended]`.
- **15-Step Atomic PLM `@Transaction` (`Ch 05 §8.5`):**
  - Updates `AiRecordEntity.outcome`, resets `AnimalEntity` (`isPregnantConfirmed = false` [unless `survivingTwinConfirmed == true`], `DRY_AND_OPEN` if Dry, or `RECENTLY_CALVED` for viable Stillbirth), increments `lifetimePregnancyLossCount`, **hard-deletes ONLY future alerts matching `linkedAiId == targetAiId`** (**Scoped Ghost Alert Purge** preserving surviving pregnancies/prior records!), generates Alerts `#17–#21`, scans rolling 30d `Index 19` for `Alert #19` Epidemic threshold (`default 3`, ignoring `therapeuticallyInduced = true`), links active `InsurancePolicyEntity`, and writes immutable `statusHistoryJson` + `Activity #17`.

### 5 Micro-Steps
1. **Step 22.1 — Build `GestationalLossClassifier` (`v3.4.0`), `Therapeutic_Termination` / `Mummification` Rules & `PregnancyLossFormRoute` (#29):**
   - Connect PD Override, Health Abort/Prolapse trigger, Late Heat on Pregnant cow, Natural Service failure, and Quick Action `#15` into the 9-section Form (`Loss Date`, `7-Card Type`, `Twin Guard`, `Signs`, `Biohazard Disposal`, `18h Retained Placenta`, `Vet/Cost`, `Adaptive Brucellosis Screen`, `Delivery/Notes`).
   - Implement `Therapeutic_Termination` infectious-alarm suppression and `Mummification` heat suppression + `ECD + 7d` Prostaglandin vet alert.
2. **Step 22.2 — Implement Twin Surviving-Sibling Branch & `CF-B08` Stillbirth Lactation Guard:**
   - When `isTwinPregnancy && survivingTwinConfirmed`: log partial loss while preserving `isPregnantConfirmed = true`, Calving/Dry alerts, and creating a 7-day Vet re-check alert. On term Stillbirth + Prolapse, ask if dam is milking before incrementing `lactationNumber`.
3. **Step 22.3 — Build Pre/Post-Calving Prolapse Triage & Non-Dismissible Red Emergency Overlay:**
   - Implement interactive Vaginal/Cervical vs Uterine triage dialog; on `UTERINE`, lock UI behind Red Emergency Overlay with `ACTION_DIAL` emergency vet call + 4-step lukewarm saline / potassium permanganate cloth stabilization guide until `[Vet Contacted / Attended]` timestamps the log.
4. **Step 22.4 — Implement 18h Retained Placenta `WorkManager` Timer, Biohazard Disposal & Brucellosis Quarantine (`Alert #24`):**
   - Enqueue `OneTimeWorkRequest` (`18h` default, `12/18/24h` config) non-dismissible until `retainedPlacentaResolvedDate` set; positive Brucellosis flips `quarantineFlag = true` (`Alert #24`, locked until `governmentReportingDone && quarantineEndDate`), appending `Activity #18`.
5. **Step 22.5 — Implement Rolling 30-Day Herd Epidemic (`Alert #19`), Scoped Ghost Purge & `PregnancyLossDetailRoute` (#30):**
   - Execute `Index 19` rolling 30-day query on every loss save & foreground resume -> display full-width Red Top Banner at `>= threshold` (`default 3`). Build 7-card `PregnancyLossDetailRoute` (#30) with `[Update Test Results]` sheet and `[Start Insurance Claim]` CTA badge when `gestationalAgeDays > 90` (`INS v3.3.0`) & active policy exists.

### Verification Matrix
- **Room & PLM Suite Test (`PlmAndProlapseTest`):**
  - Simulate `Cow` loss at Day `200` -> verify `LATE_TERM_ABORTION`, `Alert #18` created, Dry alerts belonging to `targetAiId` purged, and earlier unrelated alerts untouched.
  - Simulate 3 separate cows logging spontaneous abortions within 20 days -> verify `Alert #19` Epidemic Red Banner becomes active; log 3 `Therapeutic_Termination` rows -> assert `Alert #19` does NOT fire.
  - Simulate `isTwinPregnancy && survivingTwinConfirmed == true` -> verify `CALVING_EXPECTED` survives intact; verify `INS` death/loss deep-link highlights `gestationalAgeDays > 90`.
