# 08. Financials, Livestock Insurance (`INS v3.3.0`) & Offline Reports Specification

**Canonical Baseline:** Handoff `V11.4.6` + `INS v3.3.0` (`Dairy Sathi Insurance Module Spec.md`) + `v12.0.0.1` / `v12.0.0.2` / `v4.2.0` (`App Specification Document Update.md`, `App Version Update and Discussion.md`, `Dairy Sathi Financial Architecture Analysis.md`, `Dairy Sathi_ Financial Core Explained.md`) + `6. Gemini-Dairy Sathi NotebookLM 6 Reports all.md` + `TSD §49–§53`.  
**Target Platform:** Native Android (Kotlin, Jetpack Compose M3, Room SQLite, `android.graphics.pdf.PdfDocument` + bundled Noto `.ttf`, Vico/Canvas Charts, SAF & Intent Share, `Firebase.ai` with Privacy Anonymizer).

---

## 1. Financial Philosophy: "No-Wallet" Operational Accounting (`v4.2.0`)

Rural dairy farmers reject consumer finance apps that force tracking virtual cash drawers, bank balances, or card accounts. Dairy Sathi enforces a **"No-Wallet" Double-Entry Lite** ledger built to answer two questions:
1. *"Am I making or losing money?"* (**Net Profit** & **Cost of Production per Liter [COP/L]**).
2. *"Which animals are profitable assets vs. silent financial drains?"* (**Profit Per Animal [PPA]**).

### 1.1 Three Root Cash-Flow Tracks & Udhar (Credit) Accrual
Every financial record in `TransactionEntity` (`financial_transactions`) uses a pure BigDecimal-scaled numeric representation (stored cleanly without floating-point drift) across three root tracks:
- **`EXPENSE` (Red Theme `#EF4444`):** Feed, veterinary, labor, utilities, breeding, equipment, insurance premiums, and animal purchases.
- **`INCOME` (Green Theme `#10B981`):** Cooperative/direct milk sales, animal/calf sales, manure, fodder sales, subsidies, and insurance claim payouts.
- **`DEBT_LOAN` (Amber Theme `#F59E0B`):** Bank/KCC loans taken or repaid, lending/recoveries, and advances — **explicitly isolated from operating P&L profit margins** so taking a ₹1,00,000 dairy loan never falsely spikes monthly profit.

### 1.2 Cash Flow, *Udhar* Debts (`debts`), Feed Stock (`feed_stock`) & Unit Economics
- Replacing complex Wallet/Payment Method pickers (`CF-F01`), transactions track **Payment Status** (`COMPLETED` vs `PENDING` / `PARTIALLY_RECEIVED`), paired with dedicated structured ledgers:
  - **`DebtRecordEntity` (`debts`):** Tracks counterparties, *Udhar* payables/receivables, KCC bank loans, principal vs paid installments, and **Cash Flow Aging Buckets** (`0–7 days`, `8–30 days`, `30+ days`).
  - **`FeedStockEntity` (`feed_stock`) & `DailyFeedLogEntity` (`daily_feed_log`):** Links Concentrate, Dry Fodder, Green Fodder, Silage, and Transition Anionic Salts purchases to live stock balances (`kg`), dry-matter protein calculators, and low-stock reorder alerts.
- **Deterministic Farm Unit Economics (Computed Locally on `Dispatchers.Default`):**
  - **Cost of Production per Liter (`COP/L`):** $\text{COP/L} = \frac{\text{Total Operating Expenses} - \text{Non-Milk Operating Income (Manure, Calves)}}{\text{Total Milk Produced (L)}}$.
  - **Daily Break-Even Milk Volume (`L/day`):** $\text{Break-Even (L/day)} = \frac{\text{Daily Fixed + Variable Operating Overhead}}{\text{Avg Realized Price/L} - \text{Marginal Concentrate Cost/L}}$.
  - **Herd Biological Asset Valuation (Collateral & Depreciation):** Aggregates active herd value from `purchasePrice` or species/breed/stage baselines—tracking biological appreciation (`CALF -> HEIFER -> LACTATION 1–3`) and age/barren depreciation (`>= 5th Lactation` or `isBarrenFlag`) for KCC & **DEDS** bank loan appraisals.

---

## 2. Dynamic Category Architecture & Selection Screen (`v12.0.0.2`)

### 2.1 Hybrid 2-Depth Relational Tree & Taxonomy (100+ Classifications)
To prevent rigid 3-tap drill-down fatigue while keeping analytics granular (`CF-F02`, `CF-F03`), `FinancialCategoryEntity` flattens legacy deep categories into **Master Folders (`parentId = null`) -> Leaf Subcategories (`parentId != null`)**:
- **Income Roots (7 Masters, ~25 Leaves):** *Milk Sales* (Dairy Co-op, Direct Customer, Sweet Shop, Ghee/Curd), *Animal Sales* (Cow, Buffalo, Bull, Heifer, Male/Female Calf, Culled), *Manure & Compost*, *Fodder Sales*, *Subsidies & Insurance* (Insurance Claim Settlement, Breeding Subsidy, Loan Interest Subsidy), *Prizes*, *Other Income*.
- **Expense Roots (12 Masters, ~85 Leaves):** *Animal Acquisition*, *Feed & Fodder* (Concentrates, Green Fodder, Dry Fodder, Silage, Supplements, **Transition Rations: Close-Up Feed `-21d..-1d`, Fresh Cow Feed `+1d..+21d`, Anionic Salts**), *Veterinary & Health* (Vaccination, Deworming, PD Test, Doctor Visit, Surgery, Emergency, Dehorning, Antibiotics, Mastitis, **Transition Metabolic Care, Prolapse/RP Care**), *Breeding & Reproduction* (AI Service Fee, Semen Straw, Obstetrical Fees, Bull Care), *Labor & Wages*, *Utilities*, *Equipment & Machinery*, *Infrastructure & Shed* (**Calving/Isolation Shed Overhead**), *Hygiene & Sanitation*, *Milk Production & Handling*, *Insurance & Registration* (**Insurance Premium**), *Admin & Misc*.
- **Debt/Loan Roots (5 Masters, ~18 Leaves):** *Loan Taken* (KCC, Dairy, Equipment, Co-op, Private), *Loan Repayment* (Principal, Interest, EMI), *Money Lent*, *Money Recovered*, *Pending Receivables/Payables*.

### 2.2 Quick Save Fallback vs. Strict Leaf Guard (`CF-F03`)
- Selecting a terminal leaf binds `subCategoryId` directly.
- **Quick Save Fallback (`v12.0.0.1`):** Tapping a Master Folder reveals its top sub-items *plus* a clear `General (Fallback)` leaf (`isHiddenFallback = true`), eliminating forced 3-level taps when logging mixed bills outdoors (`CF-F03`).
- **System Default Lock:** Pre-seeded categories carry `isSystemDefault = true`, blocking edit, rename, and delete actions to protect report rollups.

### 2.3 Select Category UI (`CategorySelectScreen`)
- **Adaptive Header (`60.dp`) + Tabs (`48.dp`):** Tabs for `EXPENSE | INCOME | DEBT/LOAN` immediately tint screen accents (`Red` / `Green` / `Amber`), preventing cross-flow misfiling. Top bar holds `[Back]`, Title, `[⇅ Sort]`, and `[🔍 Search]`.
- **High-Visibility Tree Rows:**
  - Parent rows: `72.dp` min height; indented Child rows (`56.dp` start offset): `60.dp` min height, connected by thick **`2.dp` high-contrast vector tree lines** (sunlight-safe).
  - **Progressive Disclosure ("Top 4" Threshold):** Folders with `> 4` leaves display only the top 4 (ordered by active sort) inline, followed by a `60.dp` `[▼ SHOW MORE / વધુ જુઓ]` toggle that unspools remaining items inline -> `[▲ SHOW LESS]`.
- **Phonetic Cross-Script Search (`< 50ms`):** FTS5 / Trie search flattens the hierarchy into breadcrumb cards (`"Feed & Fodder > Kapas કપાસ પાણી"`), matching Latin phonetics (`"kapas"`, `"makhai"`, `"daan"`) to Gujarati/Hindi scripts without switching keyboards.
- **Sort Bottom Sheet:** Tapping `[⇅ Sort]` dims the background (`60%` black scrim) and opens an M3 `ModalBottomSheet` (`16.dp` top corners, `56.dp` rows, `24.dp` filled radio rings):
  1. **By Frequency** (`વપરાશ મુજબ` — default for speed),
  2. **Alphabetical A-Z / કક્કાવારી** (fixed layout),
  3. **Recently Used**.
  Selection reorders memory cache within `15ms` and auto-dismisses within `150ms`.
- **Category Management, Root Promotion, Fuzzy Dedup & Merge (`Settings > Finance > Categories Management`):**
  - `[+ New Category]` or `"Other - Specify"` (`<= 50 chars`, voice mic enabled) enforces **Levenshtein Distance `<= 2` / Similarity `>= 0.82`** duplicate warnings (`"Did you mean existing 'Kapasiya Khol'?"` — `CF-F08`).
  - **Blank-Parent -> Level-1 Root Promotion:** Leaving Parent Category blank in New/Edit dynamically previews & creates a new **Level-1 Root Folder (`parentId = null, nodeLevel = 1`)**.
  - **`MERGE CATEGORY` Action:** Merges redundant custom categories into a surviving target, atomically updating historical `financial_transactions` + `itemsJson` inside a Room `@Transaction`.
  - **`Select Icon` Modal:** 5-column grid (`BASIC` bundled vector pack vs `DOWNLOADED` pack, **`64.dp` targets, `1.45` minimum line-height**).
  - **Virtual Leaf Auto-Promotion:** Entries exceeding **`5` uses in a bi-monthly cycle** or **`10` cumulative uses** auto-promote from `isVirtualLeaf` to permanent farm subcategories.
  - **Category Deletion Reassignment:** Deleting a custom category with transactions requires atomic reassignment to `General` or a sibling leaf inside Room. System defaults (`isSystemDefault = true`) lock edit/delete.

---

## 3. Add Transaction UX, Calculator Keypad, Item-First Parser & Transitions (`v12.0.0.2`)

### 3.1 Form Layout & Sunlight Ergonomics (`AddEditTransactionRoute`)
1. **Top Bar & Mode Flip (`EXPENSE / INCOME / DEBT_LOAN`):** Instant full-form accent flip + `[✨ AI Assist]` chip.
2. **Custom Arithmetic Keypad Overlay:**
   - Focusing the giant `₹ Amount` field **suppresses the system QWERTY keyboard** and slides up a custom `64.dp`-button numeric keypad (`0–9`, `.`, `C`, Backspace, `÷`, `×`, `-`, `+`, `=`).
   - Top line displays live formula (`4 × 650`), bottom line renders deterministic total (`₹ 2,600`).
   - **Trailing Operator Sanitizer:** Tapping `SAVE` with an unfinished expression like `"1200 +"` gracefully strips the trailing operator in Kotlin and commits `1200.00` without crashing or nagging.
3. **Category Selector Tile + Payment Status Switch (`Completed` vs `Pending Udhar`) + Date Picker + Optional Animal Linker.**
4. **Transition Period Cost Center Auto-Tagging (`-21d..+21d`):**
   - When linked to an animal (or deep-linked from the Close-Up Transition Hub's `[Log Feed Purchase]` button), Room checks whether `transactionDate` sits within `[expectedCalvingDate - 21d .. lastCalvingDate + 21d]`. If true, `isTransitionCost = true` and `transitionPhaseIndicator` (`close_up`/`calving`/`fresh`) auto-tag the expense cleanly, separating transition rations/salts from standard lactation feed ROI.
5. **Item-First `#Hashtag` Parser & Gujarati ASR Debris Stripper:**
   - Strips Gujarati/Hindi spoken filler particles (*"લખો", "નાખો", "રુપિયા", "આપ્યા", "खर्च"*) before scanning free-text notes (e.g., `"Kapasiya Khol 1400 #feed and medicine 300 #health"`), isolating item names, amounts, and hashtags (`#feed`, `#Ganga`, `#SureshBhai`).
   - Multiple cost pairs trigger the **Transaction Splitter Card**, breaking one multi-item receipt into distinct category sub-allocations cleanly under one parent or split rows.
6. **Full-Screen Distraction-Free Notes Workspace (`NoteComposerSheet`):**
   - Tapping the multi-line Notes container morphs into a focused overlay (no keyboard occlusion):
   - Auto-focused cursor + mixed-script Unicode support + **`SpeechRecognizer` Voice Mic (`60.dp`)** + live **Floating Suggestion Panel** anchored cleanly above the IME displaying frequent vendor chips (`Suresh Bhai`), item tags (`#cotton_seed`), and linked animals (`#Ganga`).
7. **Unified Media Strip & Anti-Double-Tap Duplicate Guard:**
   - Twin `60.dp` triggers (`📷 Capture` via CameraX + `🖼️ Gallery` via Photo Picker) compress receipt photos cleanly off-thread (`<= 80 KB` OCR / `~300 KB` BYOS WebP + `1.5 KB` micro-thumb).
   - **24-Hour Duplicate Check:** Before saving, Room queries `[masterCategoryId + amount + transactionDate within 24h]`. Match triggers double-pulse haptic feedback and a verification sheet (*"Possible duplicate of yesterday's ₹2,600 Cattle Feed entry"*).

---

## 4. Auto-Generated Transactions & Referential Integrity Locks

To eliminate double data entry, operational events trigger atomic Room batch writes that create/update linked `TransactionEntity` rows (`isAutoGenerated = true`):

| Source Operational Event | Trigger Condition | Auto-Generated Ledger Mapping (`financial_transactions`) |
| :--- | :--- | :--- |
| **Bi-Monthly Milk / PDF Sync** | `soldLiters > 0 && pricePerLiter > 0` | `INCOME > Milk Sales > Dairy Cooperative Sale` |
| **Animal Sold** | Status -> `SOLD` + `salePrice > 0` | `INCOME > Animal Sales > [Species] Sale` |
| **Animal Purchased** | New Purchased Animal + `purchasePrice > 0` | `EXPENSE > Animal Acquisition > [Species] Purchase` |
| **Vaccination (Single/Batch)** | `totalCost > 0` | `EXPENSE > Veterinary & Health > Vaccination` |
| **Deworming** | `cost > 0` | `EXPENSE > Veterinary & Health > Deworming` |
| **Health Treatment / Prolapse** | `treatmentCost > 0` | `EXPENSE > Veterinary & Health > Treatment / Transition Care` |
| **Artificial Insemination (AI)** | `cost > 0` | `EXPENSE > Breeding & Reproduction > AI Service Fee` |
| **Calving / Dehorning** | `vetCost > 0` | `EXPENSE > Breeding / Vet > Calving Assistance / Dehorning` |
| **Insurance One-Time / Recurring** | `premiumAmount > 0 && paidDate` | `EXPENSE > Insurance & Registration > Insurance Premium` |
| **Insurance Claim `PAID`** | Claim status -> `PAID` + `amountReceived > 0` | `INCOME > Subsidies & Insurance > Insurance Claim Settlement` |

- **Ledger Integrity Locks & Impact Preview:** Auto-generated rows carry a green **`AUTO-GENERATED`** badge. Direct edits/deletes of `amount`, `date`, or `category` inside Finance are blocked with a direct link (*"Created from Milk Record. [Edit Source Record]"*). Editing or soft-deleting the parent operational record atomically cascades updates/reversals to the linked transaction with an explicit impact dialog (*"Updating this will adjust linked Expense from ₹1,200 to ₹1,500"*).

---

## 5. Livestock Insurance Module (`INS v3.3.0`)

### 5.1 Policy & Claim Rules (`InsurancePolicyEntity` & `InsuranceClaimEntity`)
- **Policy Management:** Mandatory link to an existing `AnimalEntity` (`earTagSnapshot` captured immutably at creation so tag replacements never invalidate physical policy paperwork). Supports **Government** (*Rashtriya Pashudhan Bima Yojana*, *Gujarat Pashudhan Bima Yojana*) & **Private** (*National, New India, Oriental, United India, IFFCO-Tokio, Bajaj Allianz*) autocomplete, coverage multi-select (`DEATH`, `ACCIDENT`, `DISEASE`, `THEFT`), Sum Insured up to `₹99,99,999` (with live **amount-in-words helper** e.g., `"Forty-Five Thousand Rupees"` and soft warning `< ₹5,000`), leap-year-aware `1–5 Years` or `Custom` end date, and `One_Time` vs `Recurring` (`ANNUAL`/`SEMI_ANNUAL`/`QUARTERLY`) premiums. Duplicate policy overlap warns without blocking; animal archival (`SOLD`/`DECEASED`/`TRANSFERRED`) flags `"Animal archived — review policy"`.
- **Claim State Machine & Validations:**
  - Accepts claims only on `ACTIVE` or `CLAIM_FILED` policies, with `incidentDate` strictly inside `[policyStartDate..policyEndDate]` and `<= Today`.
  - Forward-only progression: **`DRAFT -> FILED -> UNDER_REVIEW -> APPROVED / PARTIALLY_APPROVED / REJECTED -> PAID`** (sole backward path: `FILED -> DRAFT`; `PAID` & `REJECTED` are terminal, automatically reverting parent policy to `ACTIVE` or `EXPIRED` when all claims settle).
  - **Smart Death-Claim Linking:** For `DEATH` claims, scans for a `DECEASED` event within `±7 days` and offers 1-tap linking (`linkedDeceasedRecordId`).
  - **Bank & Document Verification:** Enforces strict 11-char Indian **IFSC regex** (`^[A-Z]{4}0[A-Z0-9]{6}$`), masks account number to last 4 digits, collects Vet Certificate, Death Certificate, Post-Mortem report, and up to 5 incident photos (compressed offline), and provides an **AI Sparkle (`✨`) Draft** for the 20–1000 char `incidentDescription` pre-loaded with animal health history (always user-edited before submission).
  - Reconciled **`claimAmountRequested <= sumInsuredAmount`**; **`PAID`** requires `claimAmountReceived` + `settlementDate` and auto-creates the settlement `INCOME` transaction.

### 5.2 Integrated UI & Navigation Footprint
- **5 Dedicated Screens:** `InsurancePoliciesRoute` (4-stat tappable grid, `All | Active | Expiring Soon | Claims Active` tabs, shield-colored policy cards), `InsurancePolicyFormRoute` (Quick/Detailed toggle), `PolicyDetailRoute` (5 collapsible cards + `[Record Premium Payment]`), `InsuranceClaimFormRoute` (Draft vs Submit), `ClaimDetailRoute` (Vertical node timeline + Status Update Bottom Sheet).
- **Cross-App Hooks:** IAP **Card 8 (Insurance)**, IAP Quick Actions **#13–#14** (*Add Policy* / *File Claim*), Activity Types **#14–#16**, Dashboard **Card 7**, Financial Reports auto-subcategories, and Settings Category **#18 (Insurance Alerts)**.

---

## 6. Offline Reporting Engine & Financial AI Privacy Shield

### 6.1 Deterministic Math + Privacy-First AI (`"View What AI Sees"`)
- **Zero AI Arithmetic:** 100% of totals, COP/L, margins, ROI, aging, and currency figures are calculated locally on `Dispatchers.Default` and cached in `QueryCacheEntity` (1-hour TTL, invalidated on any ledger write).
- **Explicit Consent & PII Stripping (`financial_ai_consent`):** Financial data is blocked from leaving the device unless opted in. Before any Gemini call, `FinancialPiiSanitizer` strips vendor names -> `[VENDOR_001]`, cow names/tags -> `[ANIMAL_A]`, exact dates -> `[Month 11]`, and receipt URLs, transmitting only aggregated categorical % and rounded ranges. Users can inspect raw vs. anonymized payloads side-by-side under **`Settings > Privacy > View What AI Sees`**.

### 6.2 Complete Suite of 20 Offline Reports, Audits & Exports (`PdfDocument` + CSV/ZIP)
All reports render cleanly offline using native **`android.graphics.pdf.PdfDocument`** (with bundled Noto Sans Gujarati/Devanagari/Roboto `.ttf` and monospace tabular `Roboto Mono` columns), exportable via **Android SAF** or shared via **`Intent.ACTION_SEND`** to WhatsApp (`6. Gemini-Dairy Sathi NotebookLM 6 Reports all.md`):

| Group | Report / Export Title | Core Logic, Metrics & Export Outputs |
| :--- | :--- | :--- |
| **Financial #1** | **Monthly Profit & Loss (P&L)** | Realized Income (`Sold-First` milk + other) minus Expenses; Net Profit + MoM % deltas; 6-month Income vs Expense bar chart (Vico/Compose). |
| **Financial #2** | **Category Expense Breakdown** | Top cost centers Donut chart + expandable Level 1 -> Leaf drill-down -> individual ledger rows & period variance (`↑ 8%`). |
| **Financial #3** | **Per-Animal Profitability (ROI)** | Linked income minus direct feed/vet/AI/insurance costs, with **Direct-Only vs. Pro-Rata Overhead (ALU) Toggle** (`CF-F05`), Traffic-Light rank, `[Mark for Sale]` culling CTA, and missing-cost disclaimer banner. |
| **Financial #4** | **Cash Flow & *Udhar* Aging** | Separates `COMPLETED` cash position from `PENDING` `debts` receivables/payables; 30-day cash projection + `0–7d / 8–30d / 30+d` overdue aging buckets. |
| **Financial #5** | **Annual Summary (Tax / KCC / DEDS Loan)** | **Indian Financial Year (`April 1 – March 31`)**; farm identity, month-wise P&L matrix, **Herd Biological Asset Valuation & Appreciation/Depreciation Schedule**, **COP/L & Daily Break-Even Milk Volume**, ROI, DEDS subsidy compliance metrics, formal **Signature Block**, and **SAF Receipt-Photo `.zip` Bundle Export**. |
| **Operational #1** | **Breeding Calendar & Timeline** | Today / Tomorrow / This Week / Next 30d prioritized tasks (Heats, 75d PD, Calvings, 90d Breeding Pending) with 1-tap actions + printable PDF checklist. |
| **Operational #2** | **Vaccination & Deworming Compliance** | `On-time (±7d)` compliance % score, Calf 0–6m 7-dose grid checklist, overdue list, and 1-tap batch entry launcher. |
| **Operational #3** | **Barren & Problem Animals** | Critical (`>=3` failed AIs or `730d` open), Monitoring (`2` failed AIs or `365–729d`), Watchlist + **Daily Non-Productive Feed Drain (`₹`)** + Success Stories. |
| **Operational #4** | **Herd Structure & Age Pyramid** | Species/age-stage pyramid, lactation distribution (`1..5+`), **Replacement Pipeline Adequacy**, and 12-month herd inflows/outflows. |
| **Operational #5** | **Disease & Treatment History** | Top 10 conditions, Monsoon/Summer seasonal curves, **Preventive vs. Reactive Spend Ratio**, Chronic repeaters, and EVP success overlay. |
| **Advanced V8–V11.4 (6 Reports)** | **Specialized Domain Analytics** | **11. Transition & Ketosis Cost Report** (`isTransitionCost` ROI); **12. Pregnancy Loss & Epidemic Trend Report**; **13. Insurance Coverage, Premium & Claim ROI**; **14. Chronic Mastitis & Withdrawal Milk-Loss Cost**; **15. Co-op PDF Fat/SNF & Yield Curve Audit**; **16. Dehorning Age-Window & Dry-Period Extended Milking Audit**. |
| **System Logs & Bundles (4 Exports)** | **Audit & Portability Exports** | **17. Master Activity Log** (18 types CSV/PDF); **18. Dismissed Alerts 1-Yr Archive**; **19. Security & Data Integrity Audit Log**; **20. Individual Animal 8-Card Medical Certificate PDF + Farm-to-Farm OTP / Full Backup JSON/ZIP**. |

---

## 7. Explicit Conflict & Ambiguity Register (Financials, Insurance & Reports)

| ID | Conflicting Rule / Artifact | Source Conflict | Canonical Native Android Resolution |
| :--- | :--- | :--- | :--- |
| **`CF-F01`** | **Payment Method Selector Removal** | `11.4.6 §11.2` & `TSD §50` include required `Cash/UPI/Bank/Cheque/Credit` Payment Method dropdown; user explicitly removed Wallet **and** Payment Method in `Dairy Sathi_ Financial Core Explained.md` (`lines 85–160`). | Keep form strictly focused on **`TransactionType` (`EXPENSE`/`INCOME`/`DEBT_LOAN`) + `PaymentStatus` (`COMPLETED`/`PENDING` *Udhar*)** in the UI; retain `paymentMethod` as an optional nullable schema field (`default = "UNSPECIFIED"`) for KCC/PDF backward compatibility. |
| **`CF-F02`** | **Category Depth (3-Depth vs 2-Depth)** | `TSD §50` & `Financial Analysis` define 3-Depth (`Category -> Sub -> Leaf`); `v12.0.0.2 / v4.2.0` (`App Spec Doc Update`) flattens to **2-Depth (`Master -> Leaf`)**. | Implement **`v4.2.0` 2-Depth Tree (`Master -> Leaf`)** in Room (`parentId == null` or non-null) and fold former intermediate Tier-2 labels cleanly into descriptive Leaf names/aliases so search & drill-down stay fast and 1–2 taps deep. |
| **`CF-F03`** | **Strict Leaf Invariant vs. "General" Quick Save** | `v12.0.0.2` (`App Version Update & Discussion` §4.1) enforces strict leaf selection; `v12.0.0.1` (`Financial Architecture Analysis` §4.1) introduces automatic `General (Fallback)` save on parents. | Expose an explicit **`General` fallback leaf chip** inside every expanded Master folder so farmers save in **1 extra tap** without breaking leaf-only referential accounting (`CF-F03`). |
| **`CF-F04`** | **Custom Category Promotion Threshold** | `v12.0.0.2` (`App Spec Doc Update`) says **`> 5`** in a bi-monthly cycle; `v12.0.0.1` says **`> 10`** local/district uses. | Promote locally to permanent farm quick-chip at **`> 5` uses in a bi-monthly cycle OR `> 10` cumulative uses** (`min(5/cycle, 10/total)`), while capping district crowd-sourced telemetry at opt-in anonymized sync. |
| **`CF-F05`** | **Per-Animal Profitability Overhead Distortion** | `Financial Architecture Analysis` (Critical Analysis §1) flags that leaving shared bulk fodder/labor unallocated makes cows without individual vet bills look falsely profitable. | Default Per-Animal ROI to **`Direct Costs + Milk`** with a clear UI badge, and provide a **1-Tap `Allocate Shared Herd Costs (Pro-Rata ALU)` toggle** that distributes bulk Feed/Labor/Utilities across active adults (`1.0 ALU`) and young stock (`0.5 ALU`) transparently. |
| **`CF-F06`** | **18 vs 17+ Settings Categories Count** | `INS v3.3.0` labels Insurance Alerts as "Section 18 (was 17)", whereas `PLM v3.4.0`, `V11.10 Close-Up`, and `v12.0.0.x` add Transition & Prolapse/Biosecurity controls. | Reconcile Settings taxonomy cleanly into **18 Unified Settings categories** across 6 top-level groups in Chapter 10 §4. |
| **`CF-F07`** | **Insurance Alert Count (`16` vs `24`)** | `INS v3.3.0` states `"Total alert types becomes 16"` assuming Base 14 + 2 Insurance, omitting Transition/PLM/Quarantine alerts added in parallel specs. | Reconcile into the single canonical **24-Type Alert Registry** in Chapter 09 (`§2.1`). |
| **`CF-F08`** | **Fuzzy Category Deduplication Threshold** | `Financial Architecture Analysis.md` specifies **Levenshtein Distance `<= 2`**; `Financial Core Explained` & Deca-User specs cite normalized cosine/phonetic similarity `>= 0.82`. | Trigger amber `"Did you mean existing '<Category>'?"` prompt when **Levenshtein `<= 2` OR normalized similarity `>= 0.82`** across Gujarati/Devanagari/Latin tokens. |
| **`CF-F09`** | **Category Search Bar Placement** | `App Version Update & Discussion (v12.0.0.2)` places search trigger in the **Top AppBar** (`🔍`); `Financial Core Explained` sketches a **bottom-docked search bar** inside the picker. | Keep primary `🔍` Search trigger pinned in **Top AppBar** alongside `☰ Sort` (expanding an inline search input when tapped) for ergonomic thumb access above the IME without crowding bottom buttons. |
