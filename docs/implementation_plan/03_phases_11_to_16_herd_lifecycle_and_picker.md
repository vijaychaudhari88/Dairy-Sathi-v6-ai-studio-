# Volume 03 — Phases 11 to 16: Herd Management, Smart Picker, Purchase Grace, Exit FSM & 8-Card Profile

**Phase Coverage:** Phases `11` – `16` (`30` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/04_herd_management_and_animal_lifecycle.md`, `02_field_first_design_system §6.1`, `10_validation_security_qa §1,§6` (`CF-10`, `CF-HD01` – `CF-HD05`)  
**Target Outcome:** Complete Herd domain engine featuring immutable biology & orthogonal production state machines, Dual-ID (`Name (Tag)`) with NDDB 12-digit masking & ML Kit QR/RFID scanning, offline 100-name (5 taxonomies) + Gemini cultural naming (`15–30d` refresh), `< 15s` Quick Entry + Girth-Tape estimator + Smart `<AnimalSelect/>` (with 6 filter chips), 7-day purchase grace & grandfathered records, exit/transfer `.dsanimal` OTP bundle (explicit enum reasons), `1000-cow` 60fps list + Long-Press Context Sheet, 3-tier custom groups, `ShowAllActivitiesRoute` (#17), `AnimalLineageTreeRoute` (#14), `BreedingHistoryRoute` (#42), `HealthHistoryRoute` (#43), and the 8-Card Individual Animal Profile.

---

## Phase 11 — Species Biology, Age Categories & Orthogonal Production Stage FSM

- **Phase Dependency Gate:** Phase 06 completed.
- **Resolved Conflicts:** `CF-HD01` (Reconcile legal floor `minAgeMonths = 24 + (L-1)*12` with species DOB estimator `Cow 27 + (L-1)*13` / `Buffalo 36 + (L-1)*15`), `04 §1.3` (Orthogonal Lactation × Reproductive axes).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement pure, deterministic Kotlin domain engines governing immutable species biology (`Cow 280d` / `Buffalo 310d`), automated age group transitions, orthogonal lactation × reproductive validation, and 3-source DOB resolution with 5-dot confidence.
- **Exit Gate:** 100% of biological stage transitions and DOB/Lactation bounds execute deterministically in JVM unit tests without database coupling; Heifers (`lactationNumber == 0`) are hard-blocked from `MILKING` or `DRY`.

### Engineering & Domain Contracts
- **`SpeciesConfig` Constants (`Ch 04 §1.1`):**
  - `COW`: Gestation `280d`, Dry `60–75d` (`75d` anchor), Regional top breeds (`Gir`, `Kankrej`, `HF Cross`, plus `Sahiwal`, `Red Sindhi`, `Tharparkar`, `Rathi`, `HF`, `Jersey`, `Jersey Cross`, `Desi / Mixed`, `Other`).
  - `BUFFALO`: Gestation `310d`, Dry `90d`, Regional top breeds (`Murrah`, `Jaffarabadi`, `Mehsani`, plus `Banni`, `Surti`, `Nili-Ravi`, `Pandharpuri`, `Desi / Mixed`, `Other`).
- **`AgeGroupResolver` (`Ch 04 §1.2`):**
  - `0–182d` -> `CALF`; `183–365d` -> `WEANER`; `>= 366d` Male (`366–730d` -> `YOUNG_BULL`, `731d+` -> `BULL`); `>= 366d` Female with `totalCalvings == 0 && lactationNumber == 0` -> `HEIFER` (**never auto-upgrades by age**); `totalCalvings >= 1 || lactationNumber >= 1` -> `ADULT`.
- **`LactationAgeEstimator` (`CF-HD01`):**
  - Legal Cat-A floor: `minAgeMonths = 24 + ((L - 1) * 12)`.
  - DOB backfill estimate: `Cow = 27 + ((L - 1) * 13)` months; `Buffalo = 36 + ((L - 1) * 15)` months (`Medium` 3-dot confidence; `Low` if `L > 8`).

### 5 Micro-Steps
1. **Step 11.1 — Encode `SpeciesConstants`, Regional Breed Catalog & Immutability Guard:**
   - Float Gujarat top-3 breeds to top when farm state == `"Gujarat"`; block modifying `species` or `gender` inside `ValidationFirewall` once any child event exists.
2. **Step 11.2 — Implement Deterministic `AgeGroupResolver`:**
   - Compute `ageGroup` from `dateOfBirth` vs `ClockOffsetNormalizer.serverNormalizedNow()`, `gender`, `totalCalvings`, and `lactationNumber`.
3. **Step 11.3 — Implement Orthogonal `LactationStage × ReproductiveStage` Matrix:**
   - Enforce valid overlaps (`MILKING + PREGNANT`, `DRY + PREGNANT`) while hard-blocking Males/Calves/Weaners (`NOT_APPLICABLE`) and Heifers (`MILKING`/`DRY` Cat-A rejected).
   - Model `RECENTLY_CALVED` (`calvingDate .. calvingDate + 7d`) auto-transitioning to `MILKING` on Day `+8`.
4. **Step 11.4 — Build 3-Source DOB Calculator & 5-Dot Confidence Formatter:**
   - Implement `ACTUAL` (exact `<= today && >= today - 25y`, `5` dots), `AGE_GROUP_ESTIMATE` (`-3m` / `-9m` / `-18m` / `-36m`, `3` dots `"~1y 6m (est.)"`), and `LACTATION_ESTIMATE`.
5. **Step 11.5 — Implement `CF-HD01` Legal Validation Floor vs. Biological Estimation:**
   - Reject saves where `L >= 1` and entered `DOB < 24 + (L - 1) * 12` months; auto-refine confidence prompt after next real calving.

### Verification Matrix
- **Unit Test (`AnimalBiologyEngineTest`):** Assert a 40-month non-calved Female resolves to `HEIFER`; verify `BUFFALO` `L = 3` backfills `66` months (`5y 6m`); verify Cat-A blocks assigning `MILKING` to a Heifer or saving `L = 2` on a `30`-month cow.

---

## Phase 12 — Dual Identification, NDDB Tag Masking, Retagging, QR/RFID & Naming

- **Phase Dependency Gate:** Phase 06 & Phase 11 completed.
- **Resolved Conflicts:** `CF-HD02` (Ear tag immutable in standard Edit; corrections go through PIN-gated Retagging archiving `previousTagsJson`), `CF-HD03` (Quick auto-fallback name `[Species] #[seq]` if blank).

### High-Level Milestone & Completion Gate
- **Milestone:** Build Dairy Sathi's dual identification layer (`"Name (TagNumber)"`), NDDB 12-digit masking, async global tag uniqueness check (`200ms` blur debounce), PIN-protected Lost Tag / Retagging flow searchable via FTS5, ML Kit Barcode/QR + RFID tag scanning, and online/offline cultural naming across all **5 cultural naming taxonomies** (`15–30d` refresh interval + manual `[Update Name Bank Now]`).
- **Exit Gate:** Scanning a physical 1D/2D ear tag or QR sticker resolves active or retagged animals in `< 200ms`; duplicate tags across Active/Archived statuses are hard-blocked with a clickable profile link; `"Suggest Name ✨"` works both online (`Firebase.ai`) and offline (`100`-name bank across 5 taxonomies).

### Engineering & UI Contracts
- **Tag Format & Masking (`Ch 04 §2.1`):**
  - 12-digit NDDB (`^\d{12}$`): masked visually in `Roboto Mono` as `XXXX-XXXX-XXXX`.
  - Alphanumeric Co-op/Farm tag: `<= 20` chars `[A-Z0-9-]` uppercased on input.
  - Uniqueness scope: **All statuses (`ACTIVE`, `SOLD`, `DECEASED`, `TRANSFERRED`)** within `farmerId` checked on `200ms` blur debounce via Room index; duplicate error renders clickable `[View Existing Animal]` pill.
- **Name Uniqueness & 5 Taxonomies (`Ch 04 §2.3`):**
  - `2–50` chars (Gujarati/Hindi/English Unicode); unique among **`ACTIVE` animals only** (`SOLD`/`DECEASED` names reusable). Blank fallback in Quick Mode -> `"[Species] #[seq]"`.
  - **5 Cultural Naming Taxonomies (`cultural_names_100.json`):** *(1) Sacred Deities*, *(2) Sacred Rivers & Nature*, *(3) Auspicious Qualities*, *(4) Physical Traits*, *(5) Festivals & Seasons*. Refreshes every `15–30d` online (`Settings #15` `[Update Name Bank Now]` manual trigger).
- **Deep Link QR Format:** `dairysathi://animal/{animalId}` or raw ear tag strings read via ML Kit (`CODE_128`, `CODE_39`, `QR_CODE`, `DATA_MATRIX`).

### 5 Micro-Steps
1. **Step 12.1 — Implement Dual-ID Formatter & Amber Clipboard Pill:**
   - Render `"Ganga (GJ-101)"` / `"Gauri (3400-1562-9843)"` cleanly without truncation; single tap on Amber tag pill copies raw tag to `ClipboardManager` + emits light haptic tick.
2. **Step 12.2 — Wire Async `200ms` Blur Ear-Tag Validator & Quick Auto-Name Fallback:**
   - Check DB on `200ms` blur debounce; auto-assign `[Species] #[seq]` if Name is empty when Quick-saving with a Tag.
3. **Step 12.3 — Build Locked Edit Tag & PIN-Gated `"Retag Lost Tag"` Flow:**
   - Lock `tagNumber` read-only in `AddEditAnimalRoute` (`edit` mode).
   - Add `Profile -> More -> Retag Lost Tag`: verify PIN / Google re-auth -> warn `"Old QR labels stop working"` -> move old tag into `previousTagsJson` -> update `animals_fts` -> log `ActivityType.ANIMAL_STATUS_CHANGED` (`"Tag changed from 101 to 205"`).
4. **Step 12.4 — Integrate CameraX + ML Kit 1D/2D Barcode Scanner (`scan_qr_tag_btn`) & HID RFID Input:**
   - Build reusable `TagScannerSheet` supporting `CODE_128`, `CODE_39`, `QR_CODE`, `DATA_MATRIX` + flash toggle; parse `dairysathi://animal/{id}` or tag string (`previousTagsJson` FTS5 lookup included); expose optional `rfidHex` focusable input accepting external BT/USB HID keystrokes.
5. **Step 12.5 — Build Cultural Animal Naming Engine (Online `Firebase.ai` + Offline 100-Name 5-Taxonomy Bank):**
   - Bundle `assets/knowledge/cultural_names_100.json` (`50` Female, `50` Male across all 5 taxonomies: Deities, Sacred Rivers/Nature, Auspicious Qualities, Physical Traits, Festivals).
   - Online button (`"Suggest Name ✨"`) calls `Firebase.ai` (`Tier 4` lightweight JSON schema) with non-PII attributes (`species`, `gender`, `breed`, `colorMarkings`, `motherName?`, paired twin support `"Luv & Kush"`), falling back seamlessly to the local 100-name bank (syncing `15–30d` or via `[Update Name Bank Now]`).

### Verification Matrix
- **Unit & Room FTS Test:** Retag `"GJ-101"` -> `"GJ-205"` -> verify `animals_fts MATCH 'gj101*'` resolves to `"GJ-205"`; assert duplicate `"GJ-101"` fails Category E across `SOLD` animals; assert name reuse works on a `DECEASED` ancestor's name.

---

## Phase 13 — Dual-Mode Add/Edit Animal Form & Smart `<AnimalSelect/>` Picker

- **Phase Dependency Gate:** Phase 07, Phase 10, Phase 11 & Phase 12 completed.
- **Resolved Conflicts:** `02 §6.1` (`<AnimalSelect/>` 3 field states, 6 Filter Chips, 12 `formPreset` filters, zero-result Quick-Add escape hatch, dirty draft switch matrix), `04 §3.1` (Quick-Mode `"Desi / Mixed"` auto-skip + Pregnancy/Last-Calving helper).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the `< 15s` Dual-Mode Add/Edit Animal screen (`AddEditAnimalRoute`, `testTag = "submit_animal_btn"`) with optional Breed auto-skip (`"Desi / Mixed"`), Pregnancy/Last-Calving placeholder helper, Schaeffer Girth-Tape weight calculator, 5-photo capture, `FormDraft` keystroke + `30s` background flush / `7d` TTL recovery, AND the platform-wide Smart `<AnimalSelect/>` component (`testTag = "animal_select_picker"`).
- **Exit Gate:** Farmers add an animal in `< 15s` using 4–6 Quick fields or full Detailed mode without dropping draft input; `<AnimalSelect/>` renders all 6 filter chips, accurately filters all 12 biological `formPreset`s, explains ineligible hidden animals, and supports `+ Quick Add` inline return.

### Engineering & UI Contracts
- **Dual-Mode Add/Edit Animal (`AddEditAnimalRoute`):**
  - Top segmented toggle `[🚀 Quick Entry]` (saved in `user_preferences.formEntryMode`) vs `[📋 Detailed Entry]` preserving entered state cleanly.
  - **Quick Fields (4–6):** `Name OR Tag` (+ Sparkle & Scan), `Species`, `Gender`, `Breed` *(respects Settings toggle to auto-skip as `"Desi / Mixed"` for fastest field entry)*, `DOB OR Age Chip`, `Production Stage` (Female `>=13m` only, with `"Months Pregnant 1–9"` / `"Last Calving Date"` helpers that auto-spawn initial placeholder `AiRecord`/`CalvingRecord` entries cleanly).
  - **Detailed Sections (6):** Acquisition (`BORN`/`PURCHASED`/`GIFT`/`TRANSFERRED`), Lineage (`Mother` / `Father` or External Straw ID), Traits + **Schaeffer Girth-Tape Calculator** ($\text{Weight kg} = \frac{\text{Girth}_in^2 \times \text{Length}_in}{300 \times 2.2046}$, `weightSource = GIRTH_TAPE_EST`), Purchase Price & Seller, Custom Group (with inline `"Create new group 'X'?"`), 5-Photo WebP Strip (`PickVisualMedia`/CameraX), Notes (`500` chars + voice mic).
  - Post-save: 5s Undo Snackbar + Action Sheet (`[Add Another]`, `[Record Heat / Vaccine]`, `[View Profile]`).
- **Smart `<AnimalSelect/>` (`ui/components/AnimalSelect.kt`):**
  - Field States: `A` (Unselected `60.dp`), `B` (Selected `40.dp` photo + wrapped tag/name + semantic chip + `48.dp` Clear), `C` (Locked Pre-Selected `🔒` + `[Change Animal]`).
  - **6 Picker Filter Chips (`02 §6.1`):** `All`, `Overdue Heat`, `Heifers`, `Milking`, `Dry`, `Urgent Tasks`.
  - **12 Biological Presets:** `HEAT_REGISTER`, `ARTIFICIAL_INSEMINATION`, `PREGNANCY_DIAGNOSIS`, `CALVING_REGISTER`, `MILK_PRODUCTION`, `DEHORNING`, `TRANSITION_TRACKER`, `VACCINATION`, `DEWORMING`, `HEALTH`, `INSURANCE`, `DAM_SELECTION`/`SIRE_SELECTION`.
  - Expanded Sheet (`75–85%` height, `60%` scrim, `BackHandler`): FTS5 search + Voice + QR scanner, urgency-sorted `72.dp` rows (`Recently Viewed` pinned), **Dual-Index Zero-Result Diagnostics** (Biological Filter Mismatch Amber Alert vs True No Results `+ Quick Add "<Query>"`), and Dirty-Form Draft Switch Matrix (`[Save Draft & Switch]` / `[Discard & Switch]` / `[Keep]`).

### 5 Micro-Steps
1. **Step 13.1 — Build Dual-Mode `AddEditAnimalRoute` & `FormDraft` (`1000ms` + `30s` Flush / `7d` TTL):**
   - Implement segmented mode toggle without clearing fields; wire `"Desi / Mixed"` auto-skip option and Pregnancy/Last-Calving quick helper placeholder creation; persist drafts every `1000ms` + `30s` periodic flush (`7d` TTL) and show post-save 5s Undo + Action Sheet.
2. **Step 13.2 — Implement Lineage Pickers, Inline Group Creator & Schaeffer Girth-Tape Estimator:**
   - Implement live `kg` preview inside Weight bottom dialog writing `weightSource = GIRTH_TAPE_EST`.
3. **Step 13.3 — Wire 5-Photo WebP Compression Strip (`~300 KB` + `1.5 KB` Micro-Thumb):**
   - Integrate Phase 10 Photo Picker & CameraX overlay; support primary photo crown selection and full-screen zoom.
4. **Step 13.4 — Build Core `<AnimalSelect/>` Component (6 Filter Chips) & All 12 `formPreset` Room Queries:**
   - Implement States A/B/C, the **6 Filter Chips** (`All`, `Overdue Heat`, `Heifers`, `Milking`, `Dry`, `Urgent Tasks`), and urgency-sorted `72.dp` modal sheet with voice & QR scanner hooks.
5. **Step 13.5 — Build Dual-Index Zero-Result Diagnostics, Quick-Add Loopback & Dirty Switch Matrix:**
   - Query unfiltered `animals_fts` on 0 preset hits to explain exact rejection reason (e.g., `"Ganga is Dry"` + `[Open Profile]`); preserve cross-animal context (`Date`, `Vet`, `Price`, `Notes`) while resetting biology (`Days Open`, `Linked AI`) on `[Change Animal]`.

### Verification Matrix
- **Robolectric CUJ Test (`@Config(sdk = [36])`):** Fill Quick Entry (`Ganga`, `Cow`, `Female`, `Gir`, `Adult`) -> verify save & Activity write; open `<AnimalSelect(MILK_PRODUCTION)>`, verify all 6 filter chips render, search a `DRY` cow `"Radha"` -> assert Amber Diagnostic Card explains `"stage is Dry"` rather than `"No results"`.

---

## Phase 14 — Purchased Animal 7-Day Grace Period & Grandfathered Protocol

- **Phase Dependency Gate:** Phase 13 & Phase 07 completed.
- **Resolved Conflicts:** `Ch 04 §5` (Tolerance vs Compliance: non-blocking grace/grandfathered daily logs paired with strict edit-time completion gate & analytics isolation).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the 168-hour Purchased Animal Onboarding Grace Period (4 fast-track onboarding flows + purchase auto-expense) and the Day-8 Grandfathered Records Protocol with Data Health resolution tools.
- **Exit Gate:** Purchasing an animal activates a 7-day grace banner, relaxes Category D prerequisites across those 4 fast-track flows, auto-posts `Animal Acquisition` expense, and flags unfinished historical placeholders on Day 8 cleanly.

### Engineering & Domain Contracts
- **168-Hour Grace Trigger (`howAcquired == PURCHASED`):** Sets `purchaseGraceUntil = dateOfEntry + 168 * 3600_000L`. Schedules Day-5 notification (`"Setup period ending in 2 days"`).
- **4 Fast-Track Flows (`Ch 04 §5.1`):**
  - *Flow A (`Already Pregnant`):* Prompts Months Pregnant (`1–9`) or ECD -> spawns `AiRecordEntity(isGrandfathered = true, isExternal = true)` + positive `PregnancyTestEntity` -> sets `isPregnantConfirmed = true` & Dry/Calving countdowns.
  - *Flow B (`Recently Calved / Calf at Foot`):* Backdated `CalvingRecordEntity` + spawns Calf `AnimalEntity` + sets `MILKING` & `lactationNumber >= 1`.
  - *Flow C (`Previous Lactation History`):* `Manual Lactation Override` (`1..15`) + optional Last Calving Date -> triggers `LactationAgeEstimator` (`CF-HD01`).
  - *Flow D (`Purchased Orphaned Calf`):* Permits `motherId = null` displaying `"Mother: Unknown (Purchased)"`.
- **Financial Handshake:** `purchasePrice > 0` writes atomic `EXPENSE > Animal Acquisition > [Species] Purchase` (`isAutoGenerated = true`); changing `PURCHASED -> BORN` prompts voiding the linked transaction.
- **Grandfathered Provenance:** Day-8 nightly scan marks unfinished rows (`isGrandfathered = true`, `missingFieldsJson`, `userVerifiedComplete = false`). Renders Blue Diamond 🔹 (`External`), Rewind ⏪ (`Backfilled`), `📦 Grandfathered` badges; daily milk/heat/vet writes stay unblocked, Conception Rate analytics exclude unverified placeholders (*"Verified records only"*), while opening a grandfathered placeholder in Edit enforces strict completion.

### 5 Micro-Steps
1. **Step 14.1 — Wire 168-Hour Purchase Grace Calculator & Purchased Calf Dehorning Guard:**
   - Auto-stamp `purchaseGraceUntil` on `PURCHASED`; suppress urgent red overdue-dehorning alerts for calves purchased `> 60d` and all adult purchases.
2. **Step 14.2 — Build 4 Fast-Track Purchased Onboarding Sub-Flows:**
   - Dynamically reveal Checkboxes A–D when `howAcquired == PURCHASED` in `AddEditAnimalRoute` and execute atomic multi-entity Room writes on Save.
3. **Step 14.3 — Implement Acquisition Auto-Expense Handshake & Provenance Reversal Prompt:**
   - Wire `purchasePrice` into `TransactionDao` (`isAutoGenerated = true`, `linkedRecordType = "ANIMAL_PURCHASE"`).
4. **Step 14.4 — Implement Day-8 Grandfathered Auto-Flagger & Timeline Provenance Badges:**
   - Detect expired grace placeholders during audit, tag `isGrandfathered = true`, and render Yellow profile review banner + timeline provenance chips.
5. **Step 14.5 — Implement Analytics Exclusion Filter & 4-Option Data Health Resolution Sheet:**
   - Exclude unverified grandfathered AIs from conception KPIs; provide `[Complete Later]`, `[Review & Fill]`, `[Mark as Accurate]`, and `[Delete Placeholder]`.

### Verification Matrix
- **Unit & Integration Test:** Save purchased `"Sita"` with Flow A (`5 Months Pregnant`) + `₹65,000` price -> assert placeholder `AiRecordEntity` (`isExternal = true`), positive `PregnancyTestEntity`, and `₹65,000` `Animal Acquisition` expense all commit in 1 transaction and Conception Rate analytics exclude the external placeholder.

---

## Phase 15 — Herd Exit State Machine, `.dsanimal` OTP Transfer & Archives

- **Phase Dependency Gate:** Phase 07 & Phase 13 completed.
- **Resolved Conflicts:** `CF-02` (Google re-auth / PIN + typed Ear Tag confirmation replaces SMS OTP on permanent deletion), `CF-HD04` (30-day soft delete).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement all non-active herd lifecycles (`SOLD`, `DECEASED`, `TRANSFERRED`, `Soft Deleted`) with exact reason/cause dropdown taxonomies, the privacy-sanitized **6-digit OTP `.dsanimal` Digital Farm-to-Farm Transfer Bundle**, Archived Herd directory + KPI summary strip, and Accounting-aware `[Restore to Active]`.
- **Exit Gate:** Exiting an animal enforces exact exit reasons, cascades alert suppression, orphan calf checks, active insurance claim prompts, and income creation atomically; transferring via `.dsanimal` strips all seller financial/insurance PII cleanly.

### Engineering & Domain Contracts
- **`SOLD` Sale Wizard (`AnimalStatusChangeRoute`):**
  - **6 Sale Reasons (`Ch 04 §6.1`):** `Low Yield`, `Infertility`, `Age`, `Cash Need`, `Surplus`, `Cull`.
  - Validates `saleDate <= today && >= lastEventDate`. If pregnant -> confirms `"Sale includes unborn calf?"`. Atomically sets `status = SOLD`, creates `INCOME > Animal Sales > [Species] Sale` (if `> 0`), auto-dismisses pending alerts (`system_auto_archive`), flags insurance policy review, writes `ANIMAL_STATUS_CHANGED`, shows `10s` Undo toast.
- **`DECEASED` Death Protocol:**
  - **6 Death Causes (`Ch 04 §6.1`):** `Disease`, `Accident`, `Old Age`, `Calving Complication`, `Unknown`, `Other`.
  - Sets `status = DECEASED`, locks biological/milk entries, computes final Age at Death, dismisses active alerts, checks for nursing calf `< 6m` (**Orphan Calf Check**: `"Assign foster mother or bucket feeding"`), and detects active `InsurancePolicyEntity` -> **`[Start Insurance Death Claim]`** deep link!
- **`TRANSFERRED` & `.dsanimal` 6-Digit OTP Transfer Bundle (`Ch 04 §6`):**
  - **3 Transfer Reasons:** `Farm Relocation`, `Temporary Loan`, `Family Gift`.
  - Exports biological Lineage, Breeding, Vaccination, Deworming & Health JSON/QR encrypted/PIN-protected via 6-digit handoff OTP (`Intent.ACTION_SEND` / SAF), **strictly omitting purchase price, sales/P&L, vendor names, and seller insurance policies**.
- **Archived Herd KPI Strip:** Displays counts (`Sold`, `Deceased`, `Transferred`), **Total Sale Value (`₹`)**, and **12-Month Mortality `%`**.
- **Permanent Delete Gate:** Scans child count preview -> primary nudge **`[Archive Instead]`** -> **`[Delete Permanently]`** requires typing exact `tagNumber` (or name) + PIN/Google Re-Auth -> executes 30-day `DeletionMetadataEntity` cascade.

### 5 Micro-Steps
1. **Step 15.1 — Build `SOLD` Sale Wizard (6 Reasons), Pregnant Confirmation & 10-Second Undo Cascade:**
   - Implement 6-reason dropdown + validation + atomic `TransactionEntity` + `AlertDao` suppression + `10s` `BatchRollbackSnapshot` undo.
2. **Step 15.2 — Build `DECEASED` Death Protocol (6 Causes), Orphan Nursing Calf Prompt & Claim Deep-Link:**
   - Implement 6-cause selector; query `animals WHERE motherId == deceasedId AND ageDays < 182` and surface foster/bucket-feeding checklist alongside active Insurance Claim CTA.
3. **Step 15.3 — Implement `TRANSFERRED` (3 Reasons) & `.dsanimal` 6-Digit OTP Export/Import + Zero-PII Stripper:**
   - Strip all financial/insurance/vendor fields before serialization; require 6-digit OTP verification on recipient phone before importing into recipient `farmerId` with new Base62 IDs.
4. **Step 15.4 — Implement Typed-Tag Permanent Delete Protection & Archived Herd Screen + KPIs:**
   - Build `[Active]` | `[Archived]` toggle tabs on Herd directory with summary KPIs (`Sold/Deceased/Transferred counts`, `Total Sale Value`, `12-Month Mortality %`), desaturated grayscale cards, and Read-Only Archived Profile banner.
5. **Step 15.5 — Implement `[Restore to Active]` with Sale-Income Choice & Alert Regeneration:**
   - Prompt `[Delete Sale Income Transaction]` vs `[Keep Transaction]` when restoring a `SOLD` animal; show safety confirm on `DECEASED`; trigger `AlertEvaluator` regeneration immediately.

### Verification Matrix
- **Unit & Serialization Test (`FarmTransferSanitizationTest`):** Generate `.dsanimal` export for an animal with purchase price `₹55,000`, vet bills `₹3,200`, and an active insurance policy -> assert serialized JSON contains **zero** currency/policy/vendor tokens and imports under recipient `farmerId` via 6-digit OTP cleanly.

---

## Phase 16 — Virtualized `1000-Cow` Herd List, 3-Tier Custom Groups & 8-Card Animal Profile

- **Phase Dependency Gate:** Phases 11–15 completed.
- **Resolved Conflicts:** `CF-HD05` (Hybrid Custom Groups), `Ch 04 §7` (8 Accordion Cards including `INS` Card 8, Context Sheet, `BreedingHistoryRoute` #42, `HealthHistoryRoute` #43, `ShowAllActivitiesRoute` #17, `AnimalLineageTreeRoute` #14, and 15 Context-Aware Quick Actions).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the 60fps virtualized Herd List (`AnimalsListRoute`) with Batch Mode + Long-Press Context Sheet, the 3-Tier Custom Groups manager (`CustomGroupsRoute`), **`BreedingHistoryRoute` (#42)**, **`HealthHistoryRoute` (#43)**, **`ShowAllActivitiesRoute` (#17)**, **`AnimalLineageTreeRoute` (#14)**, and the signature **8-Card Individual Animal Profile (`AnimalProfileRoute`)** with 15 context-aware quick actions.
- **Exit Gate:** `AnimalsListRoute` scrolls `1,000+` cows at 60fps (`20`-item incremental paging + Urgent-First sort); `CustomGroupsRoute` protects group renames/deletes; `AnimalProfileRoute` renders all 8 accordions, dynamic Card 1 DIM/Open-Days color bands, Card 3 `🧬` crossbreed badge, and deep history sub-routes (`#14`, `#17`, `#42`, `#43`).

### Engineering & UI Contracts
- **Herd Directory (`AnimalsListRoute`):**
  - Sticky Quick Filter Chips (`All`, `Active`, `Cows`, `Buffaloes`, `Milking`, `Pregnant`, `Dry`, `Heifers`, `Sick`, `Alerts`).
  - Default Sort: **Urgent-First** (`Red -> Orange -> Yellow -> Green -> Gray`), switchable (`Name A-Z`, `Tag Numeric`, `Age`, `DIM`).
  - **Long-Press Animal Card Context Sheet (`04 §7.1`):** Quick menu (`View Profile`, `Record Heat`, `Log Milk`, `Vaccinate`, `Change Status`) + Multi-Select Batch Mode (`[Enter Multi-Select]`: `Assign Group`, `Batch Vax/Deworm`, `Bulk Mark Sold`, `Export PDF`).
- **3-Tier Custom Groups (`CustomGroupsRoute` #13):**
  - Tier 1 System Smart Queries (`Recent Mothers <30d`, `To Dry Off Soon <15d`, `Quarantined`, `Milking`, `Dry`, `Heifers`, `Calves`, `Bulls`).
  - Tier 2 Mutable Presets (`Hospital / Sick Bay`, `Special Care`, `Quarantine`).
  - Tier 3 User Custom (`<= 20 chars`, 8 high-contrast badge colors, single `groupAssignment` string per animal, group summary cards with member count + alerts + 7d yield average).
- **8 Accordion Cards (`AnimalProfileRoute` #7, Session-Preserved Collapse State):**
  1. **Current Status** *(Locked Expanded; dynamic for Female/Male/Calf; **DIM Color Bands:** `0–100d` Green, `101–200d` Blue, `201–305d` Yellow, `305+d` Red; **Open Days Bands:** `60–90d` Green, `91–120d` Yellow, `121+d` Red)*.
  2. **Active Alerts** *(Auto-Expanded if `>0`; Hidden if `0`; max 5 cards + `View All`)*.
  3. **Basic Info & Lineage** *(Expanded; 14 fields, **`🧬` Crossbreed badge**, Mother/Sire links + `AnimalLineageTreeRoute` #14 multi-gen pedigree viewer + Medical Certificate CTA)*.
  4. **Breeding History** *(Collapsed; Repeat Breeder/PLM badge + 4-stat grid + last 5 + **`[View Full Breeding History]` -> `BreedingHistoryRoute` #42** grouped By Lactation Cycle with PDF/CSV export)*.
  5. **Health History** *(Collapsed; 0–100 Score Circular Gauge + 12m Vico trend + AI Sparkle + Withdrawal banner + last 5 + **`[View Full Health History]` -> `HealthHistoryRoute` #43** grouped By Category / Chronological with AI PDF summary)*.
  6. **Offspring** *(Collapsed; Hidden if 0 calves; Genetic comparison CTA)*.
  7. **Activities Timeline** *(Collapsed; Type filters + `6–10` initial + `+20` infinite scroll + **`[View All Activities]` -> `ShowAllActivitiesRoute` #17** with Today/Yesterday/This Week/Earlier sections & tap Activity Detail popup `[View Record]/[Edit]/[Delete]`)*.
  8. **Livestock Insurance (`INS v3.3.0`)** *(Collapsed; active shield card, `earTagSnapshot`, premium due, open claims)*.

### 5 Micro-Steps
1. **Step 16.1 — Build Virtualized `AnimalsListRoute` with Urgent-First Sort, Context Sheet & Skeleton Loaders:**
   - Implement Paging 3 / 20-item incremental `LazyColumn` keyed by `animalId`, `56.dp` avatar + `4.dp` traffic stripe, priority context line, `72.dp` height enforcement, and Long-Press Context Sheet (`View Profile`, `Record Heat`, `Log Milk`, `Vaccinate`, `Change Status`).
2. **Step 16.2 — Wire Multi-Select Batch Mode & `BatchRollbackSnapshot`:**
   - Implement multi-select header (`"3 Selected"`) and batch group assignment / batch health / bulk sale hooks with 10s rollback state.
3. **Step 16.3 — Build 3-Tier `CustomGroupsRoute` (#13) with Yield/Alert Summaries & Safe Reassign Delete:**
   - Cascade group renames across `animals` inside Room `@Transaction`; block deleting non-empty groups without selecting `[Reassign to Target Group]` or `[Set Unassigned]`.
4. **Step 16.4 — Build Parallax `AnimalProfileRoute` Cards 1–3, `QUARANTINE` Banner & `AnimalLineageTreeRoute` (#14):**
   - Build `80.dp` photo + `12.dp` traffic dot + Name (`24.sp` long-press edit) + `(Tag)` (`18.sp` Mono tap-to-copy) + Card 1 exact **DIM (`0–100 / 101–200 / 201–305 / 305+`) & Open Days (`60–90 / 91–120 / 121+`)** color badges + Card 2 alerts + Card 3 **`🧬` crossbreed badge** & multi-gen **`AnimalLineageTreeRoute`** viewer.
5. **Step 16.5 — Complete Accordion Cards 4–8, `BreedingHistoryRoute` (#42), `HealthHistoryRoute` (#43), `ShowAllActivitiesRoute` (#17) & 15 Quick Actions:**
   - Wire Cards 4–8 with session rememberable map, context-rule gating for all 15 Quick Actions (`Ch 04 §7.3`), and full sub-screens: **`BreedingHistoryRoute`** (By Lactation Cycle + PDF/CSV), **`HealthHistoryRoute`** (Category/Chronological + AI PDF summary), and **`ShowAllActivitiesRoute`** (`Today/Yesterday/Week/Earlier`, `+20` scroll, Detail Popup `[View Record]/[Edit]/[Delete]`).

### Verification Matrix
- **Robolectric UI & Performance Test (`@Config(sdk = [36])`):** Load 250 animals -> assert `LazyColumn` renders `Red` overdue animals above `Green` healthy animals -> tap into Female Cow Calf profile and verify Action #6 (`Record Dehorning`) is visible, then switch to Buffalo Calf profile and assert Action #6 is strictly absent; verify Card 1 DIM `210d` renders Yellow, `310d` renders Red, and deleting a populated Custom Group prompts reassignment modal.
