# 07. Milk Production, Waste Tracking, Spatial PDF Ingestion & OCR Specification

**Canonical Baseline:** Handoff `V11.4.6` (§10) + TSD (`§40–§41, §44–§48`) + `Milk Selling Data Tracking App Features.md` (`MILK-PDF-IMP`, `MILK-COMP-AUDIT`, `MILK-PDF-S1ST`) + Validation Rules (`5. Business validation Rules.md`).  
**Target Platform:** Native Android (Kotlin, Jetpack Compose M3, Room SQLite, CameraX, Android Photo Picker, `PDFBox-Android` + `PdfRenderer`, `Firebase.ai` Vision, Vico/Canvas Charts).

---

## 1. Dual-Mode Milk Architecture (Financial vs. Biological)

Dairy Sathi deliberately separates **Farm-Level Cooperative Accounting** (required, built around verified payment slips) from **Individual Animal Productivity Tracking** (optional, built around biological lactation curves):

| Dimension | Track A: Farm-Level Bi-Monthly & Co-op Ledger *(Default ON)* | Track B: Individual Animal Daily Milk *(Default OFF)* |
| :--- | :--- | :--- |
| **Activation** | Always enabled on `MilkRecordsListRoute` | Opt-in via `Settings > Milk Production > Enable Individual Animal Tracking` |
| **Primary Purpose** | Revenue alignment, KCC auditability, total herd yield (Sold-First) | Peak yield, persistency, mastitis/fever early drop detection, Wood's curves |
| **Input Cadence** | Bi-Monthly (`1–15`, `16–End`) or Amul/Co-op PDF Shift Rows | `Morning`, `Noon` (optional 3x milking), `Evening`, or `FullDay` |
| **Room Persistence** | `production_records` (`animalId = null`) + `milk_coop_ledger` + `financial_transactions` | `production_records` (`animalId != null`, `periodType = SHIFT/DAILY`) — *or normalized index `animal_id + recording_date`* |
| **Income Generation** | Auto-creates locked `INCOME > Milk Sales` ledger row (when price/amount > 0) | **Zero financial rows** (prevents double-counting; strictly biological) |
| **Safety Locks** | Enforces cooperative invoice math & anti-double-counting | Blocks **Dry** cows and blocks adding **Milk Sold** for animals under active **Milk Withdrawal Lock** |

---

## 2. The "Sold-First" Allocation Engine & Form Specification

### 2.1 Core Conservation Equation
Farmers rarely weigh buckets at milking time, but they possess exact cooperative slips for milk delivered. Therefore, `totalProducedLiters` is **strictly read-only and calculated deterministically in Kotlin**—never entered by the user or computed by an LLM:

$$\text{Total Production (L)} = \text{Milk Sold} + \text{Calf Consumption} + \text{Home Consumption} + \text{Waste / Spoilage}$$

### 2.2 Three-Method Input Selector & Adaptive Memory
At the top of the Farm Milk Entry screen (`BiMonthlyMilkFormRoute`), a 3-way M3 `SingleChoiceSegmentedButtonRow` selects the ingestion channel:
1. **`Camera OCR`** — Scan physical dairy slip via CameraX or Photo Picker -> `Firebase.ai` Vision extraction.
2. **`Paste SMS`** — Deterministic offline Kotlin Regex parser across Indian cooperative templates.
3. **`Manual Entry`** — Field-optimized bi-monthly / shift form.

- **Smart Default Memory:** `UserPreferences.milkEntryDefaultMethod` persists the farmer's last successfully saved method and pre-selects it on the next visit.

### 2.3 Manual 7-Section Form Layout
1. **Section 1 — Method & Period Selector:**
   - Quick Presets: `[1st Half: 1–15]` | `[2nd Half: 16–End of Month]` | `[Custom Range]`.
   - Validation: `periodStart <= periodEnd <= Today`. Standard cycle is 14–16 days; any deviation triggers a Category B warning: *"Period is X days (standard is 15). Is this correct?"*. Overlapping date ranges check existing `production_records` and prompt a merge/overlap warning.
2. **Section 2 — Sold-First Anchor Card (Highlighted):**
   - `Milk Sold (Liters)` (numeric decimal, mandatory `>= 0`).
   - Optional Cooperative Metadata: Cooperative Name autocomplete (*Banas Dairy, Amul, Dudhsagar, Sabarkantha, Sumul, Mother Dairy, Other*), Receipt/Slip Number, Fat %, SNF %.
   - **Sanity Bounds:**
     - `> 2,000 L` in a 15-day period -> Category B typo confirmation (*"Extremely high volume—verify?"*).
     - `< 50 L` when herd has `>= 5` active `MILKING` females -> soft verification warning.
     - `Sold == 0` when `(Calf + Home + Waste) > 0` -> Category B confirmation (*"No milk sold? Confirm 0 sold and select primary reason."*).
3. **Section 3 — Calf Milk Consumption Calculator (Expandable):**
   - Auto-scans Room `animals` for calves aged `0–90 days` active during `[periodStart..periodEnd]`:
     - `0–15 days`: `4.5 L/day`
     - `16–30 days`: `4.5 L/day`
     - `31–60 days`: `3.5 L/day`
     - `61–90 days`: `2.5 L/day`
     - `91+ days`: `0.0 L/day`
   - Formula adjusts automatically if a calf was born/sold mid-period (prorated active days).
   - **Unusual Calf Volume Dialog:** If the farmer manually edits `calfConsumptionLiters` to deviate `> ±35%` from the age-based formula (e.g., entering 200L with 1 calf), a Category B warning prompts to confirm or recalculate.
4. **Section 4 — Home Consumption Per-Shift Calculator:**
   - Prompts for **Per-Shift Home Usage (L)** (pre-filled from `UserPreferencesEntity.defaultHomeConsumptionPerShift` [`homePerShiftLiters` alias], default `1.5–2.0L`), with optional **AM vs PM Split** toggle and **Days Absent / Guest Override** (default = `periodDays`).
   - Calculation: `(morningLiters + eveningLiters) × activeDays` (or `perShift × 2 × activeDays`).
   - **Sanity Guard:** Input `> 10 L per shift` triggers Category B confirmation (*"Very high per-shift home use—verify?"*).
5. **Section 5 — Waste & Spoilage Tracking (Collapsible, Auto-Expands when `> 0`):**
   - Helper caption: *"Include: Spilled, contaminated, mastitis, or withdrawal-discarded milk"*.
   - **`wasteReason` Enum (Mandatory if `wasteSpoilageLiters > 0` OR if `soldLiters == 0 && total > 0`):**
     - `SPILL` (Accidental spill / transport loss)
     - `MASTITIS` (Udder infection discard)
     - `WITHDRAWAL` (Antibiotic / Dewormer withdrawal period discard)
     - `QUALITY` (Cooperative rejection due to sourness/adulteration/low Fat-SNF)
     - `STORAGE` (Cooling failure spoilage)
     - `COLOSTRUM_NO_CALF` (Non-sellable early colostrum)
     - `OTHER` (prompts `wasteNotes`)
   - **>10% Spoilage Crisis Warning:** If `waste / totalProduced > 0.10`, triggers Category B dialog highlighting economic impact and asking for confirmation.
   - **Zero-Sum Block (Category A):** Saving is hard-blocked if `sold + calf + home + waste == 0` (*"Enter at least one milk volume"*).
6. **Section 6 — Read-Only Calculated Total Breakdown Box:**
   - Live Compose card showing itemized liters and `% share` of each bucket (`Sold %`, `Calf %`, `Home %`, `Waste %`), plus **Lost Revenue Badge** (`wasteLiters × pricePerLiter` highlighted in Red/Amber).
7. **Section 7 — Revenue & Pricing Box (`"Sold Only"` Anchor):**
   - `Price per Liter (₹)` is **optional** during Quick Entry (`V11.2+` rule): if left blank or `0`, the `ProductionRecordEntity` saves cleanly and skips creating a `TransactionEntity`.
   - When entered (`> 0`):
     - `Gross Revenue = Milk Sold × Price per Liter` (strictly excludes Home, Calf, and Waste; edited receipt bonuses adjust effective `pricePerLiter` rather than breaking the formula).
     - Atomic Room write creates/updates `TransactionEntity` (`INCOME > INC_MILK`, `isAutoGenerated = true`, `linkedProductionId = productionId`, `transactionDate = periodEnd`).

---

## 3. Individual Animal Milk Tracking & Wood's Lactation Curve

### 3.1 Multi-Modal Entry Priority & "Rapid-Fire" Batch Grid (`IndividualMilkBatchFormRoute`)
- **Tier 2 Entry Priority Order (Opt-In Shift/Daily Flow):**
  1. **Rank 1 — Voice-First Quick Log:** Hands-free Gujarati/Hindi/English `SpeechRecognizer` entry from Dashboard/Profile (*"Ganga morning 8.5 liters"*).
  2. **Rank 2 — Individual Profile / FAB `60.dp` Stepper:** Fast `±0.5L` tactile stepper card directly inside an animal's profile or quick FAB sheet.
  3. **Rank 3 — Batch Herd Entry Grid (`IndividualMilkBatchFormRoute`):** Multi-row rapid tabular entry across milking animals.
- **Tier 2 -> Tier 1 Auto-Summation:** When Individual Animal Tracking is active, recorded daily/shift liters automatically pre-sum into `ProductionRecordEntity` for the corresponding bi-monthly `[1–15]` / `[16–End]` period; any manual override diverging **`> 15%`** triggers a soft variance verification prompt.
- **Eligibility Filter:** Queries `animals` where `productionStage IN ('MILKING', 'RECENTLY_CALVED')` (`isMilking == true`). Any animal in **`DRY`** stage is excluded/blocked (tapping a dry cow profile opens Category C prompt: *"Animal is marked Dry. Record early calving or change status to Milking?"*).
- **Session Selector:** Date (defaults today, retroactive up to 7 days), Shift (`MORNING`, `NOON` if 3x milking enabled in Settings, `EVENING`, or `FULL_DAY`), Filter Chips (`All Milking`, `High Priority <60 DIM or Low Yield`, `Not Recorded Today`, `Recorded Today`), Sort (`Tag`, `Name`, `Lowest Average`, `Last Recorded`).
- **Precision Mode Toggle:**
  - `EXACT` (scale-measured, default solid contrast)
  - `ESTIMATE` (`~` prefix, muted tint—encouraged so farmers record without kitchen scales; 30% days recorded still builds reliable curves).
- **"Copilot" One-Tap Auto-Fill:** Pre-fills light-gray predicted yield using the animal's **last 7-day shift rolling average**, dimmed with `[Confirm All]` or per-row `[✓]` and keyboard `ImeAction.Next` stepping between `60.dp` row inputs. Swiping left logs `0 L` with quick skip chip (`Calf drank all`, `Bucket kicked`, `Milked elsewhere`).
- **Fat-Finger & Clinical Drop Anomaly Engine:**
  - **High Outlier (`> +50%` over 7-day avg, e.g., typing `55` instead of `5.5`):** Immediate inline amber banner (*"Unusually high. Verify?"*).
  - **Severe Yield Drop (`>= 20%` vs 7-day avg warning; `>= 30%` critical clinical flag):** Orange/Red dialog (*"[Animal] dropped 32% from [X]L avg to [Y]L. Possible Mastitis/Fever?"*) with one-tap **`[Log Health Issue]`** pre-routing into `HealthTreatmentFormRoute`.
- **Milk Withdrawal Safety Lock Enforcement (Reconciled `CF-HL01`):**
  - If the animal has an active **`activeMilkSafeDate >= recordingDate`** (computed `MAX()` across `DewormingEntity.milkWithdrawalUntil` and `TreatmentRecordEntity.milkWithdrawalUntil`) or active `quarantineFlag`, the row renders a bright **Red Withdrawal Lock Badge** (`Locked until DD MMM`). Volume can still be logged under `CALF_FEED` or `WASTE (WITHDRAWAL)` so lactation totals stay intact, while **`Milk Sold` attribution is hard-blocked** (`CF-HL01`).

### 3.2 Hybrid Wood's 305-Day Lactation Curve & Ration (`DMI`) Engine
Because rural farmers skip days, Dairy Sathi renders a **Hybrid Curve** computed on `Dispatchers.Default` and cached in `QueryCacheEntity`:
$$Y(t) = a \cdot t^b \cdot e^{-c t}$$
where $t = \text{Days in Milk (DIM)}$, fitted/scaled against breed baseline parameters (`Gir`, `Kankrej`, `HF`, `Murrah`, `Jaffarabadi`, etc.) and anchored by Bi-Monthly herd totals:
- **Lactation Persistency & Ration Companion Metrics:**
  - **Peak Yield & Persistency (%):** Tracks peak DIM (`~45–70d`), 305-day projected yield, and monthly **Persistency (`(Month_N_Avg / Month_N-1_Avg) × 100`)**; flagging rapid late-decline (`< 88%/month`) or early drying candidates.
  - **Dry Matter Intake (`DMI`) Ration Benchmark:** Computes daily target `DMI (kg/day) = (currentWeightKg × 0.025) + (MilkYield_L × 0.5)` inside Feed/Production analytics to flag underfed peak producers before ketosis or persistency crash occurs.
- **Confidence Scenarios (Visual + Banner Transparency):**
  - `Scenario A (>60% days logged)`: Solid Blue curve + exact recorded dots (*"High confidence curve"*).
  - `Scenario B (30–60% days)`: Solid + Dashed interpolation bridged via Wood's shape (*"Moderate confidence"*).
  - `Scenario C (<30% days)`: Dotted gray + shaded uncertainty band (*"Limited tracking—record more days"*).
  - `Scenario D (0% individual, Bi-Monthly only)`: Dotted herd-average curve scaled by active milking count.
- **Interactive Overlays (Vico / Compose Canvas):** Pinch-to-zoom, tap dot tooltip (`Date, DIM, Liters`), **Peak Yield Star**, **Today Vertical Marker**, toggleable **Previous Lactation**, **Breed Ideal Standard**, and **Health/Deworming Icons (`🏥 / 💊`)** pinned along the X-axis. Bottom 10% persistency performers are surfaced on the Dashboard Watchlist & Culling recommendations.

### 3.3 Bi-Monthly vs. Individual Data Reconciliation
At period close (comparing `SUM(individual_records)` vs `Bi-Monthly Total Production`):
- **`±5%` Variance:** Green check (`"Individual tracking aligns with cooperative data"`).
- **`5%–15%` Variance:** Amber info (`"Normal variance from unrecorded days or home/calf differences"`).
- **`> 15%` Variance:** Orange Alert Banner with `[Review Estimates]` and `[Add Explanation Note]`.

---

## 4. CameraX Receipt OCR & Offline SMS Regex Pipelines

### 4.1 CameraX & Photo Picker Compression Pipeline (`< 80 KB` Target)
1. **Acquisition (Play Policy Compliant):**
   - Live receipt scan uses **CameraX** (`CAMERA` runtime permission with translucent framing overlay, flash toggle, and manual fallback on denial).
   - Existing gallery slip import uses **Android Photo Picker** (`ActivityResultContracts.PickVisualMedia(ImageOnly)`) — **zero storage permissions (`READ_MEDIA_IMAGES` forbidden)**.
2. **Pre-Upload Client Compression (Rural 2G/3G Optimization):**
   - Downscale longest edge to `1024px`.
   - Convert to **8-bit Grayscale + CLAHE/Contrast boost** to sharpen faded dot-matrix thermal cooperative slips.
   - Compress JPEG to adaptive target **`<= 80 KB` (hard cap `250 KB`)**, saving `~95%` bandwidth.
3. **Network-Aware Routing (`ConnectivityManager`):**
   - **WiFi / 4G:** Immediate `Firebase.ai` Vision call (30s timeout).
   - **3G:** Slow-connection notice allowing immediate run or offline deferral.
   - **Offline / 2G:** Stores compressed image locally + creates an `OCR_PENDING` WorkManager job; draft form stays editable.

### 4.2 `Firebase.ai` Vision Structured OCR Extraction
- Calls `Firebase.ai.generativeModel(modelName = "gemini-4-hydrogen", generationConfig { thinkingConfig { thinkingLevel = ThinkingLevel.LOW }; responseMimeType = "application/json"; responseSchema = MilkSlipOcrSchema })` with split-timeout failover (`25s -> 35s`) to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) per Chapter 09 §5.2 & Quota Guard.
- Multilingual prompt parses Gujarati (`અમૂલ / બનાસ ડેરી`), Hindi, and English slips into structured JSON (`periodStart, periodEnd, milkSoldLiters, pricePerLiter, totalAmount, fatPercent, snfPercent, coopName, receiptNumber`) **plus per-field confidence (`0..100`)**.
- **Unified Confidence UI Badges:**
  - `>= 95%` (**High**): Green tint + `"Verified ✓"`.
  - `80–94%` (**Medium**): Amber tint + `"Please verify ⚠️"`.
  - `< 80%` or missing (**Low**): Red border + `"Review carefully 🚩"` -> **Save button blocked until the user explicitly taps/confirms every Red field**.

### 4.3 Zero-Cost Offline SMS Regex Engine
- **UX:** Farmer copies cooperative payout SMS -> taps `Paste SMS` -> auto-reads `ClipboardManager` (Android 12+ toast safe) inside scrollable paste sheet.
- **Format Dictionary (runs `< 10ms` completely offline):**
  1. **Real Zero-Space Dual-Payload Amul / Banas SMS Pattern:** e.g., `Cd-1190((114))Dt-10-07-26Sft-MorMilk-CQty-34.38Fat-4.1SNF-9.1Amt-1263.81Rate-36.76Total-01-07 M to 15-07 EQty-492.43 - CSft-19A.Fat-3.7Rs.-17114.42` — tokenizes without spaces to extract:
     - **Current Shift:** `coopMemberId` (`1190`), `coopCenterCode` (`114`), `recordingDate` (`10-07-26`), `shiftType` (`Mor` -> `MORNING` / `Eve` -> `EVENING`), species (`C` -> `COW` / `B` -> `BUFFALO`), `soldLiters` (`34.38`), `fatPercentage` (`4.1`), `snfPercentage` (`9.1`), `amount` (`1263.81`), `pricePerLiter` (`36.76`).
     - **15-Day Cumulative Running Totals:** `periodStart` (`01-07 M`), `periodEnd` (`15-07 E`), period liters (`492.43`), `cumulativeShifts` (`19`), period avg fat (`3.7`), and cumulative payout (`17114.42`).
  2. **Key-Value Space/Colon Format:** `Date: 01/12/2025..15/12/2025 Qty: 450.0 Ltr Fat: 6.8% Rate: 54.00 Rs: 24300`
  3. **Vernacular Gujarati / Hindi Bank-Linked Alerts:** e.g., `બનાસ ડેરી ... તા.01/12 થી 15/12 લીટર 380 રકમ રૂ.17100 જમા`
- **Year Ambiguity Rule:** If an SMS omits the year, assume current year if within `±45 days` of today; if resulting date is in the future, step back 1 year.
- **Audit Preservation:** Exact raw SMS string stored verbatim in **`ProductionRecordEntity.rawSmsPayload`** (and `TransactionEntity.smsTextImported`) with expandable `[View Original SMS]` accordion on the detail screen.

---

## 5. Coordinate-Based Cooperative PDF Ingestion (`MILK-PDF-IMP` + `MILK-PDF-S1ST`)

Farmers frequently download monthly/yearly `DateWiseReport.pdf` statements from the **Amul Farmers App** or cooperative portals. As discovered in testing, raw PDF text-stream extraction scrambles columns (e.g., swapping `Fat` and `Liters` or merging adjacent rows).

### 5.1 Native Android Spatial `(X, Y)` Coordinate Parser (`PDFBox-Android`)
- **Primary Engine (`Dispatchers.IO`):** Uses **`com.tom-roush:pdfbox-android`** (Apache 2.0) overriding `PDFTextStripper.writeString(text, textPositions)` to extract every glyph/word's **exact bounding box `(X, Y, width, height)`**.
- **Row & Column Reconstruction Algorithm:**
  1. Group text tokens into horizontal rows using **`Y`-coordinate tolerance of `±3.0 pt`**.
  2. Sort rows top-to-bottom (`Y`), and sort tokens within each row left-to-right (`X`).
  3. Map strictly ordered tokens into the 8 cooperative schema columns: `[Date, Shift (M/E), Species (C/B), Liters, Fat %, SNF %, Rate, Amount]` (adaptive header column-anchor calibration handles 6-to-8 column co-op variants).
  4. **Scanned / Non-Text PDF Fallback:** If extracted selectable glyphs `< 50` (rasterized/image-only PDF), render pages at 200 DPI via native **`android.graphics.pdf.PdfRenderer`** and route through the **Gemini Vision OCR Pipeline** with explicit user notice.

### 5.2 Multi-Tier Validation & Multi-Pour Split-Can Grouping (`MILK-COMP-AUDIT`)
1. **Tier 1 (Row Structure):** Date (`dd-MM-yyyy`), Shift (`M`/`E`), Milk Type (`C`/`B`), positive numeric floats, max herd pour sanity `<= 150.0 L` per shift.
2. **Tier 2 (Species Biological Bounds):**
   - **Cow (`C`):** Fat `3.0% – 5.5%`, SNF `8.0% – 9.5%`.
   - **Buffalo (`B`):** Fat `5.5% – 12.0%`, SNF `8.5% – 11.0%`.
   *(Out-of-bounds triggers amber/red warning in Review UI without crashing historical audit records; bypasses live animal `DRY` status lock because historical slips cover cows that are now dry).*
3. **Tier 3 (Strict Row Math Check):** $|\text{Liters} \times \text{Rate} - \text{Amount}| \le ₹0.05$ (5 paise strict check for clean digital PDFs).
4. **Tier 4 (Document Summary & Rolling Shift Volume Anomaly):**
   - Compares `SUM(parsed shift rows)` against the printed **PDF Footer Summary Total**.
   - **Multi-Pour Split-Can Support:** Multiple rows on the same `(Date, Shift)` (e.g., Can 1 `11.25L` + Can 2 `13.48L`) are **grouped cleanly rather than rejected as duplicates**. Duplicate detection checks exact `(Date, Shift, Liters, Fat, SNF, Amount)` equality.
   - **30-Day Dynamic Shift Volume Check:** Computes separate 30-day rolling averages for **Morning (`M`)** and **Evening (`E`)**. Any imported shift differing by `> 50%` from that shift's rolling average is flagged for review.

### 5.3 Safe Ingestion, Reverse-Allocation Hydration & Non-Double-Counting
To resolve the 4 anomalies identified in `MILK-COMP-AUDIT`, saving an approved PDF batch executes a single **Room `@Transaction`**:
1. **Dual-Table Decoupling & Batch Audit:**
   - Records batch metadata (`fileName`, `fileSha256`, `pdfTotalLiters`, `pdfTotalAmount`) inside **`MilkImportBatchEntity` (`milk_import_batches`, Table #21)** and exact per-pour digital slips in **`MilkCoopLedgerEntity` (`milk_coop_ledger`, Table #20)** with `importBatchId` and `reconciliationStatus`.
   - Aggregates pours by bi-monthly period (`1–15`, `16–End`) into **`ProductionRecordEntity` (`production_records`, Table #19)** and creates/updates **one consolidated `INCOME > INC_MILK` `TransactionEntity` per period** (never 60 separate ledger rows per month).
2. **Non-Destructive Merge (`BR-S1ST-04`):** If a manual `ProductionRecordEntity` already exists for `[periodStart..periodEnd]`:
   - Cooperative statement updates `soldLiters`, weighted `fatPercentage`/`snfPercentage`, `pricePerLiter`, and linked `TransactionEntity.amount` (**Financial Authority**).
   - **Preserves** existing `calfConsumptionLiters`, `homeConsumptionLiters`, `wasteSpoilageLiters`, and user notes (**Biological Authority**).
3. **Reverse-Allocation Hydration (`MILK-PDF-S1ST`):** If creating a fresh period from PDF where on-farm consumption was not logged manually, Dairy Sathi hydrates `calfConsumptionLiters` (using active calf count & age formula) and `homeConsumptionLiters` (from `homePerShiftLiters × 2 × days`), tagging the record as system-hydrated so a banner informs the farmer to adjust if needed.

### 5.4 Navigation Route, Fallback Modes & Field-First Import Review UI
- **Consolidated Entry Point:** Following explicit UX consolidation (`Milk Selling Data Tracking App Features.md §Final Navigation Route`), PDF upload lives **solely in the `MilkRecordsListRoute` TopAppBar (`📄 Import Report` icon button with `48.dp+` target)** plus an inline **`60.dp` `"UPLOAD COOPERATIVE REPORT"` button inside the Empty State card** when a selected month has zero records. Removed from Dashboard tiles and the `+` FAB menu to avoid clutter.
- **3-Method Ingestion Resilience (`MilkPdfImportReviewRoute`):**
  1. **Method 1 — Native Spatial `(X,Y)` PDF Parser (`PDFBox-Android` + `PdfRenderer`):** Primary automated upload via Android SAF `OpenDocument("application/pdf")`.
  2. **Method 2 — Copy-Paste Statement Text (`PdfTextPasteSheet`):** Dedicated fallback tab for corrupted/DRM-locked cooperative PDFs where farmers copy table lines from another viewer and paste directly into the spatial/delimiter parser.
  3. **Method 3 — Editable Spreadsheet Reconciliation Grid:** Power-user inline grid inside `MilkPdfImportReviewRoute` allowing rapid cell edits, row additions, or missing pour insertion before batch commit.
- **Review Screen Layout (`MilkPdfImportReviewRoute`):**
  - Displays filename badge, **2×2 Sold-First Hydration Summary Card** (`Extracted Sold`, `Reconstructed Calf`, `Estimated Home`, `Recalculated Total`), and two tabs: **`[!] Action Required (N)`** vs **`Ready to Import (M)`**.
  - Split-pour rows render inside an **expandable accordion** showing `Pour 01`, `Pour 02`, plus inline `[Edit Data]` sheet and `[Approve Override]` buttons above a sticky `60.dp` **`SAVE VALIDATED ENTRIES`** footer.

---

## 6. Explicit Conflict & Ambiguity Register (Milk Module)

| ID | Conflicting Rule / Artifact | Source Conflict | Canonical Native Android Resolution |
| :--- | :--- | :--- | :--- |
| **`CF-M01`** | **Math Consistency Tolerance (OCR/SMS vs PDF)** | `5. Validation Rules.md` specifies **`1%`** tolerance; `TSD §47.5` specifies **`5%`**; `Milk PDF Features` specifies strict **`±₹0.05` (5 paise)**. | Apply tier-by-channel: **`±₹0.05`** for digital **PDF** rows (exact machine numbers); **`1%` warning / `5%` hard review gate** for **Camera OCR & SMS** (accounts for cooperative rounding & bonus deductions). |
| **`CF-M02`** | **Calf Consumption Estimation Formula** | `11.4.6 §10.2` uses age-tiered curve (`0–30d: 4.5L`, `31–60d: 3.5L`, `61–90d: 2.5L`); `Milk PDF Features (BR-S1ST-01)` uses flat **`2.0 L / active calf`**. | Standardize on `11.4.6` **Age-Tiered Calf Formula** across both Manual Calculator and PDF Reverse-Allocation Hydration so analytics don't contradict manual forms. |
| **`CF-M03`** | **Milk Withdrawal Individual Entry Lock** | `11.4.6` warned on withdrawal without blocking; `TSD §38.5` & `v12.0.0.4` enforce a **Hard Sale Lock**. | Enforce **Sale Lock (`Milk Sold` blocked)** for animals under active withdrawal while permitting logging under `Calf Feed` or `Waste (WITHDRAWAL)` (harmonized with `CF-HL01`). |
| **`CF-M04`** | **Individual Yield Drop Alert Threshold** | `TSD §40.2.3` flags **`>15%`** drop (3-day vs 7-day avg); `TSD §45.4.2` & `11.4.6` trigger health warning dialog at **`>=20%–30%`** drop. | Two-tier threshold: **`>15%` Dashboard Watchlist highlight** (amber card); **`>=30%` Immediate Batch-Entry Clinical Pop-up** prompting Mastitis/Fever log. |
| **`CF-M05`** | **PDF Upload Navigation Placement** | Earlier `Milk PDF Features` drafts placed PDF upload inside `+` FAB & Dashboard; final section `Navigation Route` removed both and placed it exclusively in `MilkRecordsScreen` TopAppBar + Empty State. | Adopt final **`MilkRecordsScreen` TopAppBar + Empty-State CTA** placement exclusively. |
| **`CF-M06`** | **`milk_coop_ledger` & `milk_import_batches` Integration** | Early Chapter 03 drafts counted `production_records` alone, whereas `MILK-COMP-AUDIT (v3.4.0)` added **`milk_coop_ledger`** and **`milk_import_batches`** for shift-level Amul pours & SHA-256 dedup. | Include both **`MilkCoopLedgerEntity` (#20)** and **`MilkImportBatchEntity` (#21)** cleanly in Unified Schema v4.3 (42 Entities + 2 `@Fts5`, harmonized in Chapter 03 & Chapter 10). |
| **`CF-M07`** | **OCR Model Target** | `TSD §47.2.4` cites legacy `gemini-pro-vision`; intermediate drafts referenced `gemini-2.5-flash`. | Use **`Firebase.ai` (`gemini-4-hydrogen` `ThinkingLevel.LOW` -> `gemini-3.5-flash-lite` `ThinkingLevel.MINIMAL` failover)** configured via **App Check** and Chapter 09 quota queue (`CF-AI02`). |
| **`CF-M08`** | **Species Fat % & SNF Validation Bounds** | `MILK-COMP-AUDIT` (`Milk Selling Data Tracking App Features.md`) sets Cow Fat `3.0–5.5%`/SNF `8.0–9.5%`, Buffalo Fat `5.5–12.0%`/SNF `8.5–11.0%` (`v12.0.0.4`: Buffalo max `10.5%`); `Dairy Sathi Project Incomplete Items.md` SMS regex cites permissive Fat `2.5–6.0%` / SNF `5.0–11.0%`. | Apply **`MILK-COMP-AUDIT` species-strict bounds (`3.0–5.5` Cow / `5.5–12.0` Buff) as Soft Category B Warning** in Review UI (allows override on unusual colostrum/breed seasonal swings without silent rejection). |
