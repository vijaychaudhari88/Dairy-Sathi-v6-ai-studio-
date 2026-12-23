# Volume 06 — Phases 29 to 33: `Sold-First` Milk, Wood's 305d Curve, Spatial `(X,Y)` PDF Parser, CLAHE OCR & SMS Regex

**Phase Coverage:** Phases `29` – `33` (`25` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/07_milk_production_waste_and_ocr.md`, `09 §5.2`, `10 §1,§6` (`CF-M01` – `CF-M08`, `CF-AI05`)  
**Target Outcome:** Complete Dual-Track Milk Engine (`Track A` Bi-Monthly Cooperative Ledger vs `Track B` Opt-In Individual Animal Shift Entry), deterministic `Sold-First` allocation math (zero-sold confirm, additive Co-op bonus receipt adjustment, empty-state `"UPLOAD COOPERATIVE REPORT"` CTA), **Wood's 305-day Hybrid Lactation & `DMI` Ration Curves**, **Native Spatial `(X,Y)` `PDFBox-Android` + `PdfRenderer` Amul/Co-op PDF Parser** with exact 6-tuple duplicate guard, `canIndex` Multi-Pour grouping & Reverse-Allocation Hydration, **Client Grayscale CLAHE (`<= 80 KB`) `Firebase.ai` Slip OCR** (`30s` timeout / `OcrPendingWorker` / `1%`–`5%` math gate), and **< 10ms Offline Zero-Space Co-op SMS Regex Engine**.

---

## Phase 29 — Dual-Track Milk Ledger (`Sold-First`) & Bi-Monthly 7-Section Form

- **Phase Dependency Gate:** Phase 06, Phase 14 & Phase 27 completed.
- **Resolved Conflicts:** `CF-M02` (Standardize on age-tiered Calf consumption `4.5/3.5/2.5 L` across both manual entry and PDF hydration), `CF-M03` (Block `Milk Sold` on withdrawn animals; allow `Waste(WITHDRAWAL)`), `CF-M05` (Consolidated `"UPLOAD COOPERATIVE REPORT"` `60.dp` CTA inside Milk empty state & TopBar), `07 §2.3` (Price per Liter optional in Quick Entry; Additive Co-op Bonus Receipts adjust effective rate cleanly).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `MilkRecordsListRoute` (#8, with `"UPLOAD COOPERATIVE REPORT"` empty-state CTA) & `BiMonthlyMilkFormRoute` (#44, `testTag = "milk_save_btn"`, method tabs `milk_method_ocr_tab` / `sms` / `manual`) around the strictly deterministic **"Sold-First" Conservation Equation**, Age-Tiered Calf Calculator, Home Per-Shift Calculator, Waste Crisis Guard (`> 10%` & `Sold == 0` guard), Additive Co-op Bonus Receipt adjuster, and optional `INCOME > INC_MILK` atomic link.
- **Exit Gate:** `totalProducedLiters` is strictly read-only (`Sold + Calf + Home + Waste`); zero total sum is Cat-A blocked; `Sold == 0` with non-zero Calf/Home/Waste requires Category B confirmation + mandatory primary reason; Additive Co-op Bonuses update effective `pricePerLiter` without failing `Sold * Price`; leaving `pricePerLiter` blank saves cleanly without a dummy `₹0` financial row.

### Engineering & Calculation Contracts
- **Conservation Equation (`Ch 07 §2.1`):**
  $$\text{totalProducedLiters} = \text{soldLiters} + \text{calfConsumptionLiters} + \text{homeConsumptionLiters} + \text{wasteSpoilageLiters}$$
- **Age-Tiered Calf Formula (`CF-M02`):** Scans active calves aged `0–90d` overlapping `[periodStart..periodEnd]` (prorating births/exits mid-period):
  - `0–15d`: `4.5 L/day`; `16–30d`: `4.5 L/day`; `31–60d`: `3.5 L/day`; `61–90d`: `2.5 L/day`; `91+d`: `0.0 L/day`.
  - Manual edit deviating `> ±35%` triggers Category B confirmation.
- **Home Per-Shift Calculator:** `(morningLiters + eveningLiters) * activeDays` (default `homePerShiftLiters` `1.5–2.0 L`, AM/PM split, Guest/Absent days override; `> 10 L/shift` Category B confirm).
- **Zero-Sold & Waste Rules (`Ch 07 §2.3`):**
  - If **`soldLiters == 0 && (calf + home + waste) > 0`**: trigger Category B confirmation dialog requiring a primary reason (*Own Consumption Only*, *Withheld / Mastitis*, *Private Sales Offline*, *Festival / Calf Feeding*).
  - **Waste Enum (`wasteReason`, Mandatory when `waste > 0`):** `SPILL`, `MASTITIS`, `WITHDRAWAL`, `QUALITY`, `STORAGE`, `COLOSTRUM_NO_CALF`, `OTHER`. **`waste / total > 0.10`** triggers `>10% Spoilage Crisis` confirmation + displays Red Lost Revenue badge (`wasteLiters * pricePerLiter`).
- **Additive Co-op Bonus Receipts (`Ch 07 §2.3 #7`):** Support adding secondary society bonus/arrear payouts (`Bonus ₹`) onto a Co-op slip: recalculates effective realized `pricePerLiter = (BaseAmount + BonusAmount) / soldLiters` cleanly without failing base `Sold * Price` validation.
- **Sold-Only Revenue:** `Gross Revenue = (soldLiters * pricePerLiter) + bonusAmount` (strictly excludes Home/Calf/Waste).

### 5 Micro-Steps
1. **Step 29.1 — Build Track A (`Bi-Monthly Co-op`) vs Track B (`Individual`) Decoupling & `MilkRecordsListRoute` (#8):**
   - Default Track A ON / Track B Opt-In (`Settings -> Milk`); render Empty-State `"UPLOAD COOPERATIVE REPORT"` `60.dp` CTA (`CF-M05`); ensure Track B logs **never** emit `TransactionEntity` income rows (preventing double-counting).
2. **Step 29.2 — Implement 3-Method Input Selector & Smart Default Memory:**
   - Build `SingleChoiceSegmentedButtonRow` (`Camera OCR` / `Paste SMS` / `Manual Entry`) persisting `UserPreferences.milkEntryDefaultMethod`.
3. **Step 29.3 — Build 7-Section `BiMonthlyMilkFormRoute` (#44, `1–15` / `16–End` Presets & Additive Bonus):**
   - Implement Sections 1–2 (`Sold-First` Co-op Anchor: Society Name autocomplete, Slip #, Fat/SNF, Additive Co-op Bonus adjuster, `> 2,000L` / `< 50L` sanity checks, overlapping period detector).
4. **Step 29.4 — Implement Dynamic Age-Tiered Calf & Home Per-Shift Prorated Calculators:**
   - Compute active calf days cleanly in Kotlin (`Dispatchers.Default`) across birth/sale transitions; wire `±35%` deviation & `> 10L` sanity prompts.
5. **Step 29.5 — Implement `Sold == 0` Confirm, Mandatory Waste Enum & Atomic `INC_MILK` Link:**
   - Enforce `Zero-Sum Block` (`total == 0`), `Sold == 0 && (calf+home+waste) > 0` Cat-B primary-reason dialog, `> 10%` Spoilage warning, optional `pricePerLiter` handling, and atomic `TransactionEntity(isAutoGenerated = true, linkedProductionId = productionId)`.

### Verification Matrix
- **Unit Test (`SoldFirstConservationTest`):** Verify 1 calf turning `30d -> 31d` mid-period (`Days 1–15`) accurately prorates `4.5 L` and `3.5 L` days; verify `sold == 0` with `home = 30` triggers Category B reason prompt; verify Co-op Bonus `₹500` on `400L @ ₹40` adjusts effective rate cleanly to `₹41.25/L`; verify `pricePerLiter = null` creates `0` `TransactionEntity` rows.

---

## Phase 30 — Individual Shift Milk, Copilot Grid & Wood's 305-Day Curves

- **Phase Dependency Gate:** Phase 27 & Phase 29 completed.
- **Resolved Conflicts:** `CF-M04` (`> 15%` Watchlist Amber highlight vs **`>= 30%` Immediate Batch Clinical Pop-up**), `CF-HL01` (Active Withdrawal blocks `Sold`, allows `Waste(WITHDRAWAL)` / `Calf Feed`).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement opt-in Track B Individual Daily/Shift milk recording (`Voice -> 60.dp Stepper -> Rapid-Fire Copilot Grid` `IndividualMilkBatchFormRoute` #45, `testTag = "milk_copilot_confirm_all_btn"`), Clinical Yield Drop alerts (`15%`/`30%`), **Hybrid Wood's 305-Day Lactation Curve ($Y(t) = a \cdot t^b \cdot e^{-ct}$)**, **DMI Ration Benchmark**, and 15% Bi-Monthly Tier Reconciliation.
- **Exit Gate:** Farmers batch-confirm 30 cows in seconds using 7-day rolling Copilot defaults; a `>= 30%` single-shift drop pops immediate Mastitis/Fever triage linking directly into `HealthTreatmentFormRoute`; Wood's curve adapts transparently across Scenarios A–D (`>60%` to `0%` individual data).

### Engineering & Analytics Contracts
- **Eligibility Filter (`Ch 07 §3.1`):** `productionStage IN (MILKING, RECENTLY_CALVED)`. Tapping a `DRY` cow triggers hard-stop redirect (*Record Early Calving or Update Stage*). Active withdrawal cows show Red Lock badge forcing `WASTE(WITHDRAWAL)`/`CALF_FEED` attribution.
- **Copilot & Outlier Guard:**
  - Pre-fills dimmed 7-day shift average (`[Confirm All]` or per-row `[✓]`; `ImeAction.Next` stepping; Swipe Left -> `0L` skip reason).
  - Precision toggle: `EXACT` vs `ESTIMATE` (`~` prefix).
  - `> +50%` High Outlier -> Fat-finger verify banner (`55` vs `5.5`).
  - `>= 15%` (3d vs 7d) -> Dashboard Watchlist Amber; `>= 30%` drop -> Immediate Red/Orange clinical pop-up with `[Log Health Issue]`.
- **Hybrid Wood's 305d & DMI Formulas (`Dispatchers.Default`, `30m` Cache):**
  - $Y(t) = a \cdot t^b \cdot e^{-ct}$ fitted against breed curves & scaled to Bi-Monthly herd anchor.
  - Persistency `% = (Month_N_Avg / Month_N-1_Avg) * 100` (flags `< 88%` drop + Bottom 10% watchlist).
  - **DMI Target (`kg/day`):** `(currentWeightKg * 0.025) + (MilkYield_L * 0.5)`.
  - Scenarios A (`>60%` solid), B (`30–60%` dashed bridge), C (`<30%` uncertainty band), D (`0%` herd-scaled).

### 5 Micro-Steps
1. **Step 30.1 — Build 3-Tier Individual Capture (`Voice` Parser, `60.dp` Profile Stepper, `IndividualMilkBatchFormRoute` #45):**
   - Implement voice slot parser (`"Ganga morning 8.5 liters"`), profile `±0.5L` stepper, and tabular batch screen supporting Morning / Noon (`3x` toggle) / Evening / FullDay.
2. **Step 30.2 — Implement Copilot 7-Day Rolling Auto-Fill, `EXACT/ESTIMATE` & Swipe-to-Skip:**
   - Query 7-day per-shift mean in Room, bind `Confirm All`, wire swipe gestures, and enforce Phase 27 Withdrawal attribution guard.
3. **Step 30.3 — Implement Fat-Finger (`+50%`) & Two-Tier Clinical Yield Drop (`15%`/`30%`) Engine:**
   - Trigger instant dialog at `>= 30%` drop pre-routing `animalId + "Sudden milk drop"` into `HealthTreatmentFormRoute`.
4. **Step 30.4 — Build Hybrid Wood's 305d Fitter, Persistency Tracker & `DMI` Ration Calculator:**
   - Compute Wood's curve coefficients, peak DIM (`45–70d`), 305d forecast, monthly persistency, and `DMI kg/day` inside `QueryCache`.
5. **Step 30.5 — Render Vico/Canvas Interactive Curve Overlays & 15% Tier Reconciliation Banner:**
   - Render Scenarios A–D with Peak Star, Today marker, Previous Lactation toggle, Breed Ideal overlay, and pinned `🏥 / 💊` markers; evaluate `SUM(individual)` vs Bi-Monthly (`±5%` Green / `5–15%` Amber / `>15%` Review Banner).

### Verification Matrix
- **Unit & Curve Test (`WoodsCurveAndDropTest`):** Verify `10.0 L` 7d avg -> `6.5 L` entry (`-35%`) triggers `CLINICAL_DROP_30_PERCENT` dialog; verify `Weight 450kg + 16L Milk -> DMI = 19.25 kg/day`; verify Wood's curve evaluates monotonically cleanly without `NaN` for $t = 1..305$.

---

## Phase 31 — Native Spatial `(X,Y)` Cooperative PDF Parser (`PDFBox-Android`)

- **Phase Dependency Gate:** Phase 29 completed.
- **Resolved Conflicts:** `CF-M01` (`±₹0.05` 5-paise strict math validation on digital PDFs vs `1%/5%` OCR), `CF-M05` (PDF upload consolidated **exclusively** in `MilkRecordsListRoute` TopAppBar `milk_pdf_import_btn` + Empty-State card), `CF-M08` (`MILK-COMP-AUDIT` Fat/SNF species bounds as soft warnings on PDF import vs permissive SMS extraction).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the spatial coordinate cooperative PDF statement engine using **`com.tom-roush:pdfbox-android`**, reconstructing multi-column Amul/Banas rows by bounding-box `(X, Y)` positions (`±3.0 pt`), falling back cleanly to 200 DPI `android.graphics.pdf.PdfRenderer` OCR on scanned PDFs, and executing 4-tier validation + **`canIndex`** Multi-Pour Split-Can grouping + **exact 6-tuple duplicate check `(Date, Shift, Liters, Fat, SNF, Amount)`** & SHA-256 batch deduplication.
- **Exit Gate:** Scrambled text-stream PDFs parse into accurate `[Date, Shift, Species, Liters, Fat, SNF, Rate, Amount]` rows cleanly; multi-pour cans on the same shift (`canIndex = 1, 2`) group cleanly rather than failing duplicate checks unless the exact 6-tuple matches; scanned image PDFs trigger `PdfRenderer` fallback automatically.

### Engineering & Parser Contracts
- **Spatial `(X, Y)` Algorithm (`SpatialPdfStatementParser` on `Dispatchers.IO`):**
  1. Subclass `PDFTextStripper`, overriding `writeString(text: String, textPositions: List<TextPosition>)` to emit `PositionedToken(text, x, y, width, height)`.
  2. Cluster tokens into horizontal rows using **`|y1 - y2| <= 3.0f` pt** tolerance.
  3. Sort rows top-to-bottom (`y` asc) and tokens left-to-right (`x` asc).
  4. Calibrate column X-anchor intervals dynamically from header tokens (`Date`, `Shift/Sft`, `Type/Milk`, `Qty/Ltr`, `Fat`, `SNF`, `Rate`, `Amt` across 6–8 column co-op variants).
  5. **Scanned PDF Guard:** If `totalSelectableGlyphs < 50` across PDF, render each page at `200 DPI` using `android.graphics.pdf.PdfRenderer` -> pass bitmaps to Phase 33 Vision OCR pipeline with user notice.
- **4-Tier Audit Validation (`MILK-COMP-AUDIT`, `Ch 07 §5.2`):**
  - *Tier 1:* Date `dd-MM-yyyy`, Shift `M/E`, Milk `C/B`, positive floats, shift max `<= 150.0 L`.
  - *Tier 2:* Cow Fat `3.0–5.5%` / SNF `8.0–9.5%`; Buffalo Fat `5.5–12.0%` / SNF `8.5–11.0%` (`CF-M08` soft warning on PDF rows; bypasses current `DRY` lock for historical slips, while SMS parser stays permissive).
  - *Tier 3:* $|\text{Liters} \times \text{Rate} - \text{Amount}| \le ₹0.05$.
  - *Tier 4:* Footer Sum vs Parsed Sum check; **Multi-Pour Split-Can** grouping by `(Date, Shift)` assigning sequential **`canIndex = 1, 2...`** for split accordion display; **exact 6-tuple duplicate check `(Date, Shift, Liters, Fat, SNF, Amount)`** + `fileSha256` batch check; **30-Day Dynamic `M` / `E` Shift Average** flagging `> ±50%` volume anomalies.

### 5 Micro-Steps
1. **Step 31.1 — Wire Consolidated `OpenDocument("application/pdf")` Triggers & `fileSha256` Batch Guard:**
   - Place `milk_pdf_import_btn` solely in `MilkRecordsListRoute` TopAppBar + Empty-State card (`CF-M05`); compute SHA-256 on intake to warn re-uploads of identical PDF files.
2. **Step 31.2 — Implement `PDFBox-Android` Bounding-Box `(X,Y)` Stripper & `±3.0 pt` Row Clustering:**
   - Extract exact glyph boxes on `Dispatchers.IO`; cluster & sort tokens cleanly per page without merging adjacent rows.
3. **Step 31.3 — Build Adaptive 6–8 Column Header Anchor Mapper & `PdfRenderer` 200 DPI Fallback:**
   - Handle missing optional columns (`SNF` absent on older fat-only societies) and hand off `< 50` glyph scanned PDFs cleanly to `PdfRenderer`.
4. **Step 31.4 — Implement 4-Tier Validation Engine & `±₹0.05` Row Math Checker:**
   - Validate structure, species bounds (`CF-M08` soft warning), 5-paise multiplication tolerance, and footer total parity.
5. **Step 31.5 — Implement `canIndex` Multi-Pour Grouping, Exact 6-Tuple Duplicate Guard & 30-Day `M/E` Anomaly Scan:**
   - Assign sequential `canIndex` (`1, 2...`) to same-`(Date, Shift)` cans; block duplicate *only* on exact 6-tuple `(Date, Shift, Liters, Fat, SNF, Amount)` collision; query trailing 30d Morning/Evening means separately.

### Verification Matrix
- **Unit Test (`SpatialPdfParserTest`):** Feed synthetic multi-column `TextPosition` stream simulating scrambled stream order (Fat column emitted before Date in PDF bytes, same Y `±2.5pt`) -> verify reconstructed columns align 100%, `Can 1 + Can 2` on `12-07 E` retain `canIndex = 1, 2` (passing distinct amounts while exact 6-tuple duplicates flag red), and `11.25 * 36.76 = 413.55` vs `413.65` triggers Tier-3 `> ₹0.05` warning.

---

## Phase 32 — PDF Import Review UI & Reverse-Allocation Hydration

- **Phase Dependency Gate:** Phase 31 completed.
- **Resolved Conflicts:** `CF-M02` (Hydration uses age-tiered Calf formula), `CF-M06` (`MilkImportBatchEntity` + `MilkCoopLedgerEntity` + consolidated `ProductionRecordEntity`), `Ch 07 §5.3` (`BR-S1ST-04` Non-destructive Merge).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `MilkPdfImportReviewRoute` (#46, Action Required vs Ready tabs, 2×2 Hydration Summary Card, `canIndex` Split-Pour accordions, Copy-Paste Text Fallback, Editable Reconciliation Grid) and the atomic **Reverse-Allocation Hydration & Non-Destructive Room Merge** (`MilkImportBatchEntity` + `MilkCoopLedgerEntity` + consolidated period `ProductionRecordEntity` + `1` `INCOME` row per bi-monthly cycle).
- **Exit Gate:** Farmers inspect flagged pours, edit inline or paste text from DRM PDFs, and commit an entire month's Amul statement atomically without wiping manually recorded Calf/Home/Waste buckets or double-counting Milk Income.

### Engineering & Transaction Contracts
- **3-Method Import Resilience (`Ch 07 §5.4`):**
  1. Primary Spatial PDF Upload -> populated into Review UI (`canIndex` nested under parent Date/Shift accordion).
  2. `PdfTextPasteSheet`: Paste copied statement lines directly into row/delimiter parser for DRM/corrupted PDFs.
  3. Editable Spreadsheet Grid inside Review UI to fix/add missing rows pre-commit.
- **Atomic Commit & Non-Destructive Merge (`BR-S1ST-04`, Room `@Transaction`):**
  - Insert `MilkImportBatchEntity` (`#21`) + all pours (`canIndex` preserved) into `MilkCoopLedgerEntity` (`#20`).
  - Group pours by `[1–15]` / `[16–End]` period into `ProductionRecordEntity` (`#19`):
    - **If period record already exists:** Co-op PDF updates **`soldLiters`, weighted `fatPercentage`/`snfPercentage`, `pricePerLiter`, and linked `TransactionEntity.amount`** (**Financial Authority**), while **preserving existing `calfConsumptionLiters`, `homeConsumptionLiters`, `wasteSpoilageLiters`, and notes** (**Biological Authority**).
    - **If fresh period:** **Reverse-Allocation Hydration** fills `calfConsumptionLiters` (age-tiered) + `homeConsumptionLiters` (`homePerShift * 2 * days`), stamps `isSystemHydrated = true`, and shows adjustment banner.

### 5 Micro-Steps
1. **Step 32.1 — Build `MilkPdfImportReviewRoute` (#46) Layout, Hydration 2×2 Card & Split-Pour Accordions:**
   - Render filename chip, `Extracted Sold / Reconstructed Calf / Estimated Home / Recalculated Total` card, `[!] Action Required (N)` vs `Ready to Import (M)` tabs, expandable `Pour 01 / 02` (`canIndex`) rows, and sticky `60.dp` `SAVE VALIDATED ENTRIES`.
2. **Step 32.2 — Build `PdfTextPasteSheet` Fallback & Editable Reconciliation Grid + `[Approve Override]`:**
   - Parse pasted tabular text cleanly and support cell editing + override approvals inside the Action Required queue.
3. **Step 32.3 — Implement Reverse-Allocation Hydration Engine (`Age-Tiered Calf + Per-Shift Home`):**
   - Compute hydrated buckets for new periods (`isSystemHydrated = true`) cleanly using active herd state across `[periodStart..periodEnd]`.
4. **Step 32.4 — Implement Non-Destructive `BR-S1ST-04` Room `@Transaction` Merge:**
   - Commit `MilkImportBatchEntity`, `MilkCoopLedgerEntity`, consolidated `ProductionRecordEntity`, and **1 consolidated `INC_MILK` `TransactionEntity` per bi-monthly cycle** cleanly.
5. **Step 32.5 — Surface Hydrated Period Banner & SyncQueue Enqueue:**
   - Show post-save banner prompting farmer inspection if system hydration initialized home/calf defaults; enqueue Tier 3 batch sync.

### Verification Matrix
- **Room Merge Test (`PdfNonDestructiveMergeTest`):** Seed manual bi-monthly record (`Sold=400, Calf=45, Home=30, Waste=12 (MASTITIS)`) -> commit Amul PDF totaling `492.43 L` across 30 pours -> assert `soldLiters == 492.43`, `calf == 45`, `home == 30`, `waste == 12`, `MilkCoopLedger` has 30 rows, and `financial_transactions` contains **exactly 1** consolidated `INC_MILK` row.

---

## Phase 33 — `<= 80 KB` Grayscale CLAHE OCR & Zero-Space Co-op SMS Regex Engine

- **Phase Dependency Gate:** Phase 03, Phase 10, Phase 29 & Phase 44 (`Firebase.ai` contract) integrated cleanly via repository interface.
- **Resolved Conflicts:** `CF-M01` (`1%` soft warning / `5%` hard review math gate on OCR/SMS totals vs `±₹0.05` digital PDF), `CF-M07` (`Firebase.ai` `gemini-4-hydrogen` -> `gemini-3.5-flash-lite` Vision OCR instead of deprecated `gemini-pro-vision`), `CF-AI05` (`<= 80 KB` OCR receipt tier vs `~300 KB` BYOS photo tier).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the rural-2G-optimized Receipt OCR pipeline (CameraX translucent framing overlay + Play Photo Picker -> off-thread `1024px` 8-bit grayscale + **CLAHE contrast enhancement** targeting **`<= 80 KB`**, hard cap `250 KB` -> Network-aware Router: **`30s` WiFi/4G instant OCR**, **`3G` Run-Now vs Defer choice**, **`2G/Offline` `OcrPendingWorker` draft preservation** -> `Firebase.ai` Vision JSON extractor with **Red `< 80%` Explicit Tap-Confirm Save Block** & **`1%` warn / `5%` review math gate**) AND the **`< 10ms` Offline Zero-Space Co-op SMS Regex Engine** storing verbatim `rawSmsPayload`.
- **Exit Gate:** Thermal dot-matrix slips sharpen cleanly under CLAHE and upload at `<= 80 KB` (`30s` WiFi/4G timeout); offline/2G slips preserve entered fields + `<= 80 KB` image into `OcrPendingWorker`; saving OCR with any Red `< 80%` field or `> 5%` math deviation is blocked until tapped/reviewed; pasting real zero-space Amul SMS extracts both shift and 15-day cumulative totals offline in `< 10ms`.

### Engineering & Parser Contracts
- **CLAHE Grayscale Receipt Prep (`ReceiptImageProcessor` on `Dispatchers.IO`):**
  1. Decode via `PickVisualMedia` or CameraX -> downscale longest edge to `1024px`.
  2. Convert to 8-bit Luminance -> run pure-Kotlin tile **CLAHE (Contrast Limited Adaptive Histogram Equalization)** (`8x8` grid, clip limit `2.5`) to sharpen faded blue/purple thermal receipts without native C++ OpenCV APK bloat (`CF-17`)!
  3. Compress adaptive JPEG quality (`78 -> 55`) until **`<= 80 KB`** (`hard cap 250 KB`).
- **Network-Aware OCR Router & Timeout (`Ch 07 §4.2`):**
  - *WiFi / 4G:* Execute `Firebase.ai` Vision call immediately with **`30_000L` ms** timeout (`<= 80 KB` upload `< 3s`).
  - *3G:* Prompt **`[Run OCR Now]`** (~10s) vs **`[Save Slip & Defer to WiFi]`**.
  - *2G / Offline:* Store draft + local `<= 80 KB` slip path into **`OcrPendingWorker`** (`WorkManager` waiting for `UNMETERED` / fast network) so farmers never lose slips in barns.
- **`Firebase.ai` Vision Schema (`MilkSlipOcrSchema`) & Math Gate (`CF-M01`):**
  - Extracts `{periodStart, periodEnd, milkSoldLiters, pricePerLiter, totalAmount, fatPercent, snfPercent, coopName, receiptNumber}` + per-field `confidence: Int (0..100)` (`>= 95%` Green `Verified ✓`, `80–94%` Amber `Please verify ⚠️`, `< 80%` Red `Review carefully 🚩` -> **Save blocked until user taps/verifies every Red cell**).
  - **Math Discrepancy Gate:** Compare `milkSoldLiters * pricePerLiter` vs `totalAmount`: **`1%–5%` delta -> Amber Warning**; **`> 5%` delta -> Hard Review confirmation block**.
- **Zero-Space Amul / Banas SMS Regex Engine (`CoopSmsRegexParser` < 10ms offline):**
  - *Pattern 1 (Zero-Space Dual-Payload):* Matches `Cd-(\d+)\(\((\d+)\)\)Dt-(\d{2}-\d{2}-\d{2,4})Sft-(Mor|Eve)Milk-([CB])Qty-([\d.]+)Fat-([\d.]+)SNF-([\d.]+)Amt-([\d.]+)Rate-([\d.]+)Total-(\d{2}-\d{2})\s*[ME]\s*to\s*(\d{2}-\d{2})\s*[ME]Qty-([\d.]+)\s*-\s*[CB]Sft-(\d+)A\.Fat-([\d.]+)Rs\.-([\d.]+)`.
  - *Pattern 2 (Key-Value Colon):* `Date: ... Qty: ... Fat: ... Rate: ... Rs: ...`.
  - *Pattern 3 (Vernacular Gujarati/Hindi):* `બનાસ ડેરી ... તા\.(\d{2}/\d{2}) થી (\d{2}/\d{2}) લીટર ([\d.]+) રકમ રૂ\.([\d.,]+)`.
  - *Year Ambiguity:* Missing year resolves to current year (`±45d`), stepping back 1 year if projected future. Preserves verbatim `rawSmsPayload` + `[View Original SMS]` accordion.

### 5 Micro-Steps
1. **Step 33.1 — Build CameraX Framing Overlay & Zero-Permission `PickVisualMedia` Slip Capture:**
   - Wire CameraX preview with translucent receipt alignment box + flash toggle + graceful denial fallback to Photo Picker / Manual.
2. **Step 33.2 — Implement Pure-Kotlin `1024px` Grayscale + CLAHE Compressor (`<= 80 KB`):**
   - Implement `Dispatchers.Default` 8x8-tile CLAHE luminance enhancer + adaptive JPEG loop hitting `<= 80 KB` (zero OpenCV `.so` bloat).
3. **Step 33.3 — Wire Network-Aware Router (`30s` WiFi/4G vs `3G` Choice vs `2G/Offline` `OcrPendingWorker`):**
   - Wrap live WiFi/4G Vision requests in `30s` timeout; offer instant-vs-defer on 3G; persist offline draft + enqueue `OcrPendingWorker` cleanly on 2G/Offline.
4. **Step 33.4 — Build `Firebase.ai` Vision Extraction View, Red-Field Tap Lock & `1%/5%` Math Gate (`CF-M01`):**
   - Render Green/Amber/Red field borders matching `0..100` confidence; track `verifiedRedFieldIds` set and block `Save` until empty of unconfirmed Red fields; enforce `1%` warning / `>5%` hard review gate (`CF-M01`).
5. **Step 33.5 — Build `< 10ms` 3-Format Co-op SMS Regex Parser, Year Resolver & `rawSmsPayload` Accordion:**
   - Read `ClipboardManager` cleanly on `Paste SMS` tab, parse all 3 SMS formats offline permissively, enforce `1%/5%` math gate, and save verbatim string into `ProductionRecordEntity.rawSmsPayload`.

### Verification Matrix
- **Unit & Parser Test (`OcrAndSmsRegexTest`):**
  - Run `CoopSmsRegexParser` against `"Cd-1190((114))Dt-10-07-26Sft-MorMilk-CQty-34.38Fat-4.1SNF-9.1Amt-1263.81Rate-36.76Total-01-07 M to 15-07 EQty-492.43 - CSft-19A.Fat-3.7Rs.-17114.42"` -> assert exact extraction of both `34.38 L / ₹1263.81` shift AND `492.43 L / 19 shifts / ₹17114.42` cumulative totals in `< 10ms`.
  - Test Gujarati `"બનાસ ડેરી ..."` & missing-year future rollover (`28-12` read on `05-01` -> previous year).
  - Verify `CLAHE` compressor outputs `<= 80 KB` on a `4000x3000` test bitmap, OCR confidence `72` blocks Save until tapped, and `> 5%` math discrepancy triggers hard review block.
