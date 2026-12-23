# Dairy Sathi — Native Android PRD & Technical Product Specification Index

**Official Brand / App Name:** Dairy Sathi (*તમારા ડેરીનો સાથી — Your Dairy Companion*)  
**Target Platform:** Native Android (Kotlin, Jetpack Compose, Material Design 3, Room SQLite + FTS5, Firebase Firestore Enterprise, Credential Manager Google Sign-In, Firebase AI Logic + App Check)  
**Unified Data Baseline:** **Unified Android Schema v4.3** (`42` Room Entities + `2` `@Fts5` Virtual Tables, `24` Compound Indexes; reconciling V11.4.6 `v3.2.0` + Insurance & Transition `v3.3.0` (`V11.10` Exception-Based Close-Up) + Prolapse/`PLM v3.4.0` & `milk_coop_ledger` + Item-First Finance `v4.2.0` + Universal `36h` AI Auto-Fail `v4.2.1` + Feed/*Udhar*/Audit & Chapter 09 AI Infrastructure)  
**Corpus Processed:** **106 / 106 files** inside `docs/` (`design/` 8, `handoffs/` 27, `notes/` 11, `plans/` 25, `specs/` 35)

---

## 1. Specification Chapters (`docs/android_spec/`)

| Chapter | Document ID | Title & Primary Scope | Source File |
| :--- | :--- | :--- | :--- |
| **Ch 00** | `DS-SPEC-00` | **Documentation Corpus Audit & Conflict Reconciliation Register** — Version timeline (`V2.0`–`V12.0.0.4`), duplicate inventory, Global Conflicts `CF-01..CF-18`, Schema v4.3 (`42` Entities + `2` FTS5) consolidation map | [`00_corpus_audit_and_conflict_register.md`](./00_corpus_audit_and_conflict_register.md) |
| **Ch 01** | `DS-SPEC-01` | **Executive PRD, Vision, Personas & Security Model** — Zero-loss rural-first ethos, Cloud-Hybrid `<= 25 MB` APK budget (`CF-17`), **3 human personas** (Farmer Rameshbhai, Family Co-Operator, Veterinarian/AI Tech) + Animal Lifecycle persona, Play-compliant security invariants, Global Crash Recovery Boundary, KPIs | [`01_executive_prd_vision_and_personas.md`](./01_executive_prd_vision_and_personas.md) |
| **Ch 02** | `DS-SPEC-02` | **Field-First Design System, Material 3 Tokens & UX Architecture** — Sunlight High-Contrast `#FFFFFF`/`#111827` (Blue `#1D4ED8` + Orange `#EA580C` FAB), OLED Red Night Vision `#000000`/`#FF3B30`, Dynamic Color suppression (`CF-16`), `48/60/72.dp` touch targets, Noto Gujarati/Devanagari typography, 4-tab Nav (+ optional 5th `AI` tab), `15` Quick Actions (`12`-tile default), `10s` Batch Rollback | [`02_field_first_design_system_and_ux.md`](./02_field_first_design_system_and_ux.md) |
| **Ch 03** | `DS-SPEC-03` | **Data Architecture, Unified Schema v4.3, Offline Sync & 4-Layer Backups** — **42 Room Entities + 2 `@Fts5`** cross-script search + **24 Compound Indexes**, dual timestamps (`serverNormalizedAt`), Priority FIFO `SyncQueue`, Conflict Courtroom LWW, `50 MB` QueryCache, `300 KB` BYOS / `80 KB` OCR media tiers, 4-Layer Backup, 30d Recursive Soft Delete, 2 AM 8-Point Audit | [`03_data_architecture_schema_and_sync.md`](./03_data_architecture_schema_and_sync.md) |
| **Ch 04** | `DS-SPEC-04` | **Herd Management & Animal Lifecycle Specification** — Dual-Identifier (`Name (Tag)`), NDDB 12-digit / barcode scan, 6-step onboarding, 7-day purchase grace & grandfathered rules, Schaeffer/Agarwala Girth-Tape weight estimator, 8-Card Profile (`INS` Card 8 + `PLM` badges), 6-digit OTP Farm-to-Farm transfer, 3-Tier Custom Groups, `CF-HD01..HD05` | [`04_herd_management_and_animal_lifecycle.md`](./04_herd_management_and_animal_lifecycle.md) |
| **Ch 05** | `DS-SPEC-05` | **Breeding, Transition & Pregnancy Loss / Prolapse Specification** — Heat/AI backward linking, `36h` Split vs Universal AI Auto-Fail (`v12.0.0.3 rev`), PD `60–90d (75d default)`, 3-Phase Dry Period, `V11.10` Exception-Based Close-Up Tracker (Alerts `#22–#23`), 6-phase Prolapse & Loss Cascade (`Alert #24` Brucellosis Quarantine), `CF-B01..B08` | [`05_breeding_transition_and_prolapse_spec.md`](./05_breeding_transition_and_prolapse_spec.md) |
| **Ch 06** | `DS-SPEC-06` | **Health, Veterinary, EVP & Milk Withdrawal Safety Spec** — 10-Vaccine Scheduler + 50-cow Camp Batching, 7-dose calf deworming, `<150d` cow-only disbudding, `HealthEpisode` + multi-day `TreatmentRecord` (`isCloseUpAnomaly`), `MedicineInventory` atomic decrement, Hard Milk Sale Withdrawal Lock, 30-day Epidemic detector, EVP FTS5 JSON, `CF-HL01..HL05` | [`06_health_veterinary_and_milk_safety.md`](./06_health_veterinary_and_milk_safety.md) |
| **Ch 07** | `DS-SPEC-07` | **Milk Production, Waste Tracking, Spatial PDF Ingestion & OCR Specification** — Normalized Production-vs-Sale split, Waste/Spoilage tracking, `MilkCoopLedgerEntity` (`#20`) + `MilkImportBatchEntity` (`#21`), Amul/Banas coordinate-aware PDF parser + SHA-256 dedup, CameraX CLAHE `<=80 KB` slip prep + `Firebase.ai` OCR, offline SMS regex, `15%`/`30%` yield drop triage, `CF-M01..M08` | [`07_milk_production_waste_and_ocr.md`](./07_milk_production_waste_and_ocr.md) |
| **Ch 08** | `DS-SPEC-08` | **Financials, Livestock Insurance (`INS v3.3.0`) & Offline Reports Specification** — Item-First `#hashtag` multi-item splitter, 2-Depth categories (`Blank Parent -> Level-1 Root`, `MERGE CATEGORY`, `Select Icon`, `Levenshtein <= 2` dedup) + `>5` Virtual Leaf promotion, `FeedStock` / `DailyFeedLog` / *Udhar* `DebtRecordEntity`, auto `isTransitionCost` tagging, Direct vs Pro-Rata ALU ROI toggle, Insurance Policies & Claims, **20 Offline Reports & Exports**, `CF-F01..F09` | [`08_financials_insurance_and_reports.md`](./08_financials_insurance_and_reports.md) |
| **Ch 09** | `DS-SPEC-09` | **Alerts Engine & Gemini AI Architecture** — Unified **24-Type Alert Registry**, Dashboard Top-6 priority engine, Snooze/Dismissal rules + 1y Archive, **`Firebase.ai` + App Check** (`gemini-4-hydrogen` `LOW` -> `gemini-3.5-flash-lite` `MINIMAL` failover), Opt-In BYOK fallback, 4-Tier Fair-Share Queue + Token-Bucket Breaker, Overnight `2–4 AM` Queue, 97% RAG compression + dirty `SyncQueue` injection, `AiMathGuardParser`, 4-Layer Medical Liability Shield + Red-Cord Vet Routing, 12 AI Use Cases, Native `SpeechRecognizer`/`TextToSpeech`, `CF-AI01..AI06` | [`09_alerts_engine_and_gemini_ai.md`](./09_alerts_engine_and_gemini_ai.md) |
| **Ch 10** | `DS-SPEC-10` | **Master Validation Firewall, Security, Unified Settings, QA & Native Android Build Roadmap** — Categories A–F Firewall, Zero-Trust `firestore.rules` + SUMD Trusted Devices + Biometric `AppLock` + `FLAG_SECURE` shoulder-surfing toggle, Emergency Crash SAF JSON Export, `10s` Batch Rollback, Google Play Policy Matrix, Complete **18-Category Unified Settings Map**, 2 AM Nightly Maintenance, Debug-Only Mock Sandbox (`CF-12`), `testTag` registry, 6-Phase Android Build Roadmap | [`10_validation_security_qa_and_build_roadmap.md`](./10_validation_security_qa_and_build_roadmap.md) |

---

## 2. Pre-Code Phase 1 Checklist (Verify When Starting Kotlin Implementation)

Before generating Kotlin application modules in Phase 1 (`Ch 10 §7`), execute these environment & platform sync tasks first:
1. **Brand Synchronization:** Rename `"Dairy Farm"` -> **`"Dairy Sathi"`** consistently across `/metadata.json`, `/app/src/main/res/values/strings.xml` (`app_name`), and `/settings.gradle.kts` (`rootProject.name`). Keep `applicationId` untouched (`com.aistudio.dairyfarm.kpxmvr` or set once if placeholder) and keep `namespace` unchanged.
2. **Provision Firebase AI Logic:** Run Firebase provisioning ensuring `requestedProducts = ["firestore", "ai_logic"]` (Database ID `ai-studio-android-dairyfar-5c42eac5-ad23-4e3e-bf6d-9adb9a3882c0` is already configured; verify `firebase_applet_config.xml` / `google-services.json` includes AI Logic + App Check).
3. **App Check Initialization:** Call `configureAppCheck(this, intent)` in `MainActivity.onCreate()` before any `Firebase.ai` usage (`DebugAppCheckProviderFactory` in debug + `.commit()`, `RecaptchaAppCheckProviderFactory` with safe `recaptcha_site_key` resource lookup in release).
4. **Custom Adaptive App Icon:** Follow `app-icon-generation` skill to replace the default Android launcher icon with a sunlit emerald/ivory Dairy Sathi icon.
5. **Local Typography:** Run `font-util` CLI (`android-typography` skill) to bundle local `.ttf` files for **Noto Sans**, **Noto Sans Gujarati**, and **Noto Sans Devanagari** into `res/font/`.
6. **Clean Gradle Dependencies:** Use constructor injection (`AppContainer` + keyed `ViewModelProvider.Factory` per `uid`), Kotlinx Serialization, WorkManager, CameraX, PdfBox/native PDF parser, Vico charts, Coil, Credential Manager, Room + FTS5, and `firebase-ai`. Comment out unused dependencies.

---

## 3. Master Consolidated Conflict Index

Every cross-document contradiction reconciled under *"Use latest specs and flag conflicts separately"*:

- **Platform & Cross-Cutting Architecture (`00_corpus_audit §3`):**
  - `CF-01` PWA/Workbox/Appilix -> **100% Native Android (Compose + Room + WorkManager)**
  - `CF-02` Phone OTP / Anonymous Auth -> **Google Sign-In via `CredentialManager` exclusively** (Google re-auth / PIN + tag confirm for destructive deletes)
  - `CF-03` Default Firestore vs Named DB -> **Named DB (`R.string.firestore_database_id`) mandatory**
  - `CF-04` Legacy Gemini SDK + API keys -> **`Firebase.ai` + App Check (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`)**
  - `CF-05` Dagger-Hilt vs Lightweight DI -> **Constructor Injection + Keyed ViewModels**
  - `CF-06` Raw Storage Permissions / Firebase Storage -> **Play Photo Picker + CameraX + `300 KB` BYOS WebP (`500 MB` LRU) / `<=80 KB` OCR CLAHE + optional `drive.file` BYOS**
  - `CF-07` AI Auto-Fail Window (`18d` -> `24h` -> `36h`) -> **Universal Auto-Fail `>= 36h`; `< 36h` Split Merge**
  - `CF-08` 3-Depth vs 2-Depth Categories -> **2-Depth Master→Subcategory (`Blank Parent -> Level-1 Root`) + `>5` Virtual Leaf Promotion**
  - `CF-09` Night Vision (`#000000/#FF0000` vs Slate) -> **OLED Red Monochrome (`4–6 AM` / toggle) + Standard Dark/Light**
  - `CF-10` Breeding Min Age -> **`<15m` Hard Block; `15–18m` Indigenous / `15–24m` Buffalo Soft Warning**
  - `CF-11` Dehorning Window -> **Buffalo & `>150d` Hard Block; `0–27d` Pre-Window (Chemical Paste `<=2w` / Hot Iron too young); Green `28–56d (4–8w)`, Amber `57–84d (8–12w)`, Red `85–150d (12–21w)` + pain relief**
  - `CF-12` Mock Data Generator -> **Strictly Debug-Only Sandbox (`BuildConfig.DEBUG` + `isMockData = true`), zero production exposure (`Ch 10 §5`)**
  - `CF-13` Backup Path (`/storage/emulated/0/`) -> **App-scoped `filesDir/backups/` + SAF + `drive.file`**
  - `CF-14` Distribution -> **Google Play App Bundle (AAB) + `AppUpdateManager` + inexact `WorkManager` + `<=30` char title**
  - `CF-15` Cloud Functions -> **Zero Cloud Functions; client `WriteBatch` + WorkManager `02:00 AM`**
  - `CF-16` Dynamic Color & Action Chrome -> **Suppress Dynamic Color in Sunlight/Night Vision; Blue `#1D4ED8` + Orange `#EA580C` FAB + Adaptive Finance Chrome**
  - `CF-17` Edge LLM Stack & APK Budget -> **Cloud-Hybrid `<= 25 MB` APK / `<= 250 MB` RAM; reject `1.6–2.4 GB` WebGPU local LLMs (`Ch 01` / `Ch 09`)**
  - `CF-18` CRDT / BLE P2P Mesh Sync -> **Room SQLite + Device-Aware Field LWW + Conflict Courtroom (`Ch 03 §1.1`)**
- **Herd Module (`04 §9`):** `CF-HD01` (Lactation age validation vs species DOB estimator), `CF-HD02` (Immutable tag + retag flow), `CF-HD03` (Auto-name `[Species] #[seq]` if Name omitted), `CF-HD04` (30d soft delete), `CF-HD05` (Hybrid group storage).
- **Breeding, Transition & Prolapse (`05 §9`):** `CF-B01` (`36h` Split/Auto-Fail), `CF-B02` (PD `60–90d (75d default)` + breeding min age), `CF-B03` (Cow vs Buffalo gestation phases), `CF-B04` (Barren/Repeat-breeder `>=3` threshold), `CF-B05` (`V11.10` Exception-Based Close-Up vs 42d daily bunk tracking), `CF-B06` (Zero-WASM deterministic + Gemini explanation), `CF-B07` (`>=3` events epidemic window + non-colliding 24-Alert IDs), `CF-B08` (`PLM v3.4.0` vs `TSD` Stillbirth lactation increment guard).
- **Health & Milk Safety (`06 §8`):** `CF-HL01` (Hard Milk Sale Withdrawal Lock), `CF-HL02` (Alert dismissibility tiers), `CF-HL03` (Dehorning `4–8w` optimal / `150d` lock), `CF-HL04` (Dual Health Score formula harmonization), `CF-HL05` (`health_episodes` + mutable `treatment_records` split).
- **Milk Production & OCR (`07 §6`):** `CF-M01` (`±₹0.05` PDF vs `1%/5%` OCR/SMS math tolerance), `CF-M02` (Age-tiered calf consumption curve), `CF-M03` (Individual withdrawal sale lock), `CF-M04` (`>15%` Watchlist / `>=30%` Clinical pop-up), `CF-M05` (PDF upload inside Milk Screen only), `CF-M06` (`milk_coop_ledger` #20 + `milk_import_batches` #21), `CF-M07` (`Firebase.ai` `gemini-4-hydrogen` OCR target), `CF-M08` (Species Fat/SNF biological bounds vs SMS ingestion).
- **Financials & Insurance (`08 §7`):** `CF-F01` (Remove Wallet/Payment Method clutter while tracking Payment Status), `CF-F02` (2-Depth categories + Blank Parent Root promotion), `CF-F03` (Visible `General` quick-save fallback), `CF-F04` (`>5` bimonthly virtual promotion), `CF-F05` (Direct-only vs ALU Overhead ROI toggle), `CF-F06` (Unified 18 Settings categories), `CF-F07` (Unified 24 Alert Types count), `CF-F08` (`Levenshtein <= 2` fuzzy category dedup), `CF-F09` (Finance search bar Header vs Bottom Dock).
- **Alerts & Gemini AI (`09 §11`):** `CF-AI01` (`Firebase.ai` + App Check vs Opt-In BYOK Vault / 150MB LLM), `CF-AI02` (`gemini-4-hydrogen` + `gemini-3.5-flash-lite`), `CF-AI03` (24-Type Alert Registry), `CF-AI04` (Native Android `SpeechRecognizer` offline probe), `CF-AI05` (Firestore `1.5KB` micro-thumb + `300KB` BYOS WebP + `<=80KB` OCR), `CF-AI06` (`V11.10` Exception-Based Close-Up AI trigger).

---

## 4. Complete 106-File Corpus Traceability Matrix

Every source document in `docs/` (`design/` 8, `handoffs/` 27, `notes/` 11, `plans/` 25, `specs/` 35) has been audited and synthesized into the Android specification chapters below:

| # | Source File Path (`docs/...`) | Lines | Synthesized Into Chapter(s) |
| :-: | :--- | :-: | :--- |
| 001 | `docs/design/8. Gemini-Dairy Sathi NotebookLM 8 UI styling, components, and UX patterns_ behaviors.md` | 6,878 | Ch 02, Ch 04, Ch 10 |
| 002 | `docs/design/Action Interface Design.md` | 100 | Ch 02, Ch 04 |
| 003 | `docs/design/DESIGN_SYSTEM.md` | 2,344 | Ch 00 (`CF-09`), Ch 02 |
| 004 | `docs/design/Dairy Sathi Animal Dropdown Design.md` | 1,151 | Ch 02, Ch 03, Ch 04 |
| 005 | `docs/design/Dairy Sathi UI Wireframes.md` | 206 | Ch 02, Ch 04, Ch 05 |
| 006 | `docs/design/UX Best Practices.md` | 90 | Ch 01, Ch 02 |
| 007 | `docs/design/UX Research Plan.md` | 30 | Ch 01, Ch 02 |
| 008 | `docs/design/behaviors.md` | 9,139 | Ch 02, Ch 05, Ch 06, Ch 07, Ch 08, Ch 10 |
| 009 | `docs/handoffs/01. COMPREHENSIVE HANDOFF DOCUMENT - PHASE 1 COMPLETION V2.md` | 6,354 | Ch 00, Ch 01, Ch 03, Ch 04 |
| 010 | `docs/handoffs/02. First v COMPREHENSIVE HANDOFF DOCUMENT V3.0.md` | 2,596 | Ch 00, Ch 01, Ch 04, Ch 05 |
| 011 | `docs/handoffs/03. Second v COMPREHENSIVE HANDOFF DOCUMENT V3.0.md` | 4,059 | Ch 00, Ch 03, Ch 05, Ch 06 |
| 012 | `docs/handoffs/03.5 50k Tokens COMPREHENSIVE HANDOFF DOCUMENT V3.5.md` | 1,985 | Ch 00, Ch 03, Ch 06 |
| 013 | `docs/handoffs/03.5 COMPREHENSIVE HANDOFF DOCUMENT V3.5.md` | 3,625 | Ch 00, Ch 03, Ch 06, Ch 07 |
| 014 | `docs/handoffs/04. COMPREHENSIVE HANDOFF DOCUMENT V4.0.md` | 5,333 | Ch 00, Ch 05, Ch 07, Ch 08 |
| 015 | `docs/handoffs/05. COMPREHENSIVE HANDOFF DOCUMENT V5.0.md` | 7,104 | Ch 00, Ch 04, Ch 05, Ch 08 |
| 016 | `docs/handoffs/05.5 50k Tokens COMPREHENSIVE HANDOFF DOCUMENT V5.5.md` | 2,293 | Ch 00, Ch 08, Ch 09 |
| 017 | `docs/handoffs/05.5 COMPREHENSIVE HANDOFF DOCUMENT V5.5.md` | 6,260 | Ch 00, Ch 08, Ch 09 |
| 018 | `docs/handoffs/06. COMPREHENSIVE HANDOFF DOCUMENT V6.0.md` | 7,247 | Ch 00, Ch 03, Ch 08, Ch 09 |
| 019 | `docs/handoffs/07. COMPREHENSIVE HANDOFF DOCUMENT V7.0.md` | 6,715 | Ch 00, Ch 04, Ch 06, Ch 09 |
| 020 | `docs/handoffs/07.5 COMPREHENSIVE HANDOFF DOCUMENT V7.5.md` | 1,559 | Ch 00, Ch 09, Ch 10 |
| 021 | `docs/handoffs/08. COMPREHENSIVE HANDOFF DOCUMENT V8.0.md` | 5,740 | Ch 00, Ch 03, Ch 09, Ch 10 |
| 022 | `docs/handoffs/09. ref handoff v9 Claude-Dairy Sathi V8.0 handoff document review.md` | 9,055 | Ch 00, Ch 04 (`CF-HD02/HD04`), Ch 06, Ch 10 |
| 023 | `docs/handoffs/09.0 COMPREHENSIVE HANDOFF DOCUMENT V9.0 - STANDALONE EDITION.md` | 5,818 | Ch 00, Ch 01, Ch 03, Ch 09 |
| 024 | `docs/handoffs/09.5 cmp Stndaln DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V9.5 COMPLETE STANDALONE.md` | 1,129 | Ch 00, Ch 03, Ch 05, Ch 09 |
| 025 | `docs/handoffs/10.0 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V10.0 COMPLETE STANDALONE.md` | 1,576 | Ch 00, Ch 01, Ch 04, Ch 09 |
| 026 | `docs/handoffs/10.5 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V10.5 COMPLETE STANDALONE.md` | 2,208 | Ch 00, Ch 05, Ch 07, Ch 09 |
| 027 | `docs/handoffs/11.0 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.0 COMPLETE STANDALONE.md` | 1,780 | Ch 00, Ch 03, Ch 08, Ch 10 |
| 028 | `docs/handoffs/11.1 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.1 COMPLETE STANDALONE.md` | 4,464 | Ch 00, Ch 03, Ch 05, Ch 06 |
| 029 | `docs/handoffs/11.1.5 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.1.5 COMPLETE STANDALONE.md` | 5,418 | Ch 00, Ch 05, Ch 07, Ch 08 |
| 030 | `docs/handoffs/11.2 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.2 COMPLETE STANDALONE.md` | 3,924 | Ch 00, Ch 03, Ch 04, Ch 08 |
| 031 | `docs/handoffs/11.3 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.3 COMPLETE STANDALONE.md` | 4,367 | Ch 00, Ch 03, Ch 04, Ch 05 |
| 032 | `docs/handoffs/11.3.5 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.3.5 COMPLETE STANDALONE.md` | 3,051 | Ch 00, Ch 02, Ch 04, Ch 09 |
| 033 | `docs/handoffs/11.4 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.4 COMPLETE STANDALONE.md` | 5,092 | Ch 00, Ch 03, Ch 07, Ch 09 |
| 034 | `docs/handoffs/11.4.5 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.4.5 COMPLETE STANDALONE.md` | 2,910 | Ch 00, Ch 03, Ch 08, Ch 10 |
| 035 | `docs/handoffs/11.4.6 DAIRY SATHI - COMPREHENSIVE HANDOFF DOCUMENT V11.4.6 COMPLETE STANDALONE.md` | 8,308 | Ch 00–Ch 10 (Authoritative Baseline) |
| 036 | `docs/notes/1. Dairy Sathi NotebookLM 1.md` | 6,602 | Ch 01, Ch 03, Ch 04, Ch 10 |
| 037 | `docs/notes/2. Dairy Sathi NotebookLM 2.md` | 14,916 | Ch 03, Ch 05, Ch 06, Ch 07 |
| 038 | `docs/notes/3. Gemini-Temporary Chat.md` | 3,286 | Ch 03, Ch 08, Ch 09, Ch 10 |
| 039 | `docs/notes/Dairy Sathi NotebookLM 2.md` | 10,745 | Ch 04, Ch 05, Ch 06 |
| 040 | `docs/notes/Dairy Sathi NotebookLM 3.md` | 6,227 | Ch 06, Ch 07, Ch 08 |
| 041 | `docs/notes/Dairy Sathi NotebookLM TSD.md` | 25,446 | Ch 03, Ch 04, Ch 05, Ch 06, Ch 07, Ch 08, Ch 09, Ch 10 |
| 042 | `docs/notes/Dairy Sathi_ NotebookLM 1 Discovery Phase Complete.md` | 11,441 | Ch 01, Ch 04, Ch 05 |
| 043 | `docs/notes/Gemini API Tyre Research Plan.md` | 50 | Ch 00, Ch 09 |
| 044 | `docs/notes/Gemini-Dairy Sathi NotebookLM TSD 1.md` | 12,366 | Ch 03, Ch 04, Ch 05, Ch 06 |
| 045 | `docs/notes/Gemini-Dairy Sathi NotebookLM TSD 2.md` | 8,100 | Ch 07, Ch 08, Ch 09, Ch 10 |
| 046 | `docs/notes/Please convert this pdf file to markdown file. Without loosing any information or inventing new thin.md` | 52 | Ch 00 (Corpus provenance note) |
| 047 | `docs/plans/4. Gemini-Dairy Sathi NotebookLM 4 features list.md` | 10,524 | Ch 01, Ch 04–Ch 09 |
| 048 | `docs/plans/9. Gemini-Dairy Sathi NotebookLM 9 Outline 75 + sections.md` | 14,424 | Ch 01, Ch 04–Ch 10 |
| 049 | `docs/plans/AI Studio Android App Vibe Coding Implementation Plan (2).md` | 402 | Ch 00 (§1.1 dup), Ch 10 |
| 050 | `docs/plans/AI Studio Android App Vibe Coding Implementation Plan (3).md` | 402 | Ch 00 (§1.1 dup), Ch 10 |
| 051 | `docs/plans/AI Studio Android App Vibe Coding Implementation Plan.md` | 402 | Ch 01, Ch 02, Ch 10 |
| 052 | `docs/plans/AI Studio Android App Vibe Coding Implementation Plan.pdf.md` | 166 | Ch 00 (§1.1), Ch 10 |
| 053 | `docs/plans/Dairy Sathi Native Android Implementation Plan Phase 1.md` | 165 | Ch 01, Ch 02, Ch 10 |
| 054 | `docs/plans/Dairy Sathi Native Android Translation Technical Implementation Plan (2).md` | 165 | Ch 00 (§1.1 dup), Ch 10 |
| 055 | `docs/plans/Dairy Sathi Native Android Translation Technical Implementation Plan (3).md` | 165 | Ch 00 (§1.1 dup), Ch 10 |
| 056 | `docs/plans/Dairy Sathi Native Android Translation Technical Implementation Plan.md` | 165 | Ch 02, Ch 03, Ch 10 |
| 057 | `docs/plans/Dairy Sathi Native Android Translation Technical Implementation Plan.pdf.md` | 43 | Ch 00 (§1.1), Ch 10 |
| 058 | `docs/plans/Dairy Sathi NotebookLM 4 features list.md` | 17,730 | Ch 01, Ch 04–Ch 09 |
| 059 | `docs/plans/Dairy Sathi NotebookLM 9 Outline 75 + sections.md` | 12,727 | Ch 01, Ch 04–Ch 10 |
| 060 | `docs/plans/Dairy Sathi PWA Implementation Plan (2).md` | 771 | Ch 00 (`CF-01`), Ch 10 |
| 061 | `docs/plans/Dairy Sathi PWA Implementation Plan (3).md` | 343 | Ch 00 (`CF-01`), Ch 10 |
| 062 | `docs/plans/Dairy Sathi PWA Implementation Plan (4).md` | 837 | Ch 00 (`CF-01`), Ch 10 |
| 063 | `docs/plans/Dairy Sathi PWA Implementation Plan (5).md` | 5,048 | Ch 00 (`CF-01`), Ch 03, Ch 10 |
| 064 | `docs/plans/Dairy Sathi PWA Implementation Plan GPE.md` | 211 | Ch 00 (`CF-01`), Ch 10 |
| 065 | `docs/plans/Dairy Sathi PWA Implementation Plan.md` | 1,548 | Ch 00 (`CF-01`), Ch 10 |
| 066 | `docs/plans/Dairy Sathi Project Assistance.md` | 2,774 | Ch 01, Ch 09, Ch 10 |
| 067 | `docs/plans/Dairy Sathi Project Incomplete Items.md` | 1,994 | Ch 00, Ch 05, Ch 08, Ch 10 |
| 068 | `docs/plans/Dairy Sathi Project Summary.md` | 2,571 | Ch 01, Ch 10 |
| 069 | `docs/plans/Dairy Sathi Prompt Map.md` | 475 | Ch 09, Ch 10 |
| 070 | `docs/plans/Dairy Sathi_ Comprehensive 50-Phase Technical Implementation Roadmap.md` | 205 | Ch 00 (`CF-11`), Ch 06, Ch 10 |
| 071 | `docs/plans/Outline 100.md` | 108 | Ch 00 (`CF-11`), Ch 06, Ch 10 |
| 072 | `docs/specs/5. Gemini-Dairy Sathi NotebookLM 5 Business validation Rules.md` | 7,320 | Ch 04, Ch 05, Ch 06, Ch 07, Ch 08, Ch 10 |
| 073 | `docs/specs/6. Gemini-Dairy Sathi NotebookLM 6 Reports all.md` | 2,388 | Ch 07, Ch 08, Ch 10 |
| 074 | `docs/specs/7. Gemini-Dairy Sathi NotebookLM 7 all tools, libraries, modules, and Ul components.md` | 4,696 | Ch 02, Ch 03, Ch 09, Ch 10 |
| 075 | `docs/specs/App Specification Document Update.md` | 450 | Ch 00 (`v4.2.0`), Ch 03, Ch 08 |
| 076 | `docs/specs/App Technical Specification Version.md` | 1,460 | Ch 00 (`v12.0.0.3 rev`/`v12.0.0.4`), Ch 05 (`CF-B01`), Ch 07 (`CF-M03`), Ch 10 |
| 077 | `docs/specs/App Version Update and Discussion.md` | 964 | Ch 00 (`v4.2.0`), Ch 08 (`CF-F02..F04`) |
| 078 | `docs/specs/Application Architecture Technical Specification.md` | 625 | Ch 01, Ch 03, Ch 10 |
| 079 | `docs/specs/Application Technical Specification Document.md` | 340 | Ch 01, Ch 03, Ch 10 |
| 080 | `docs/specs/Architectural Libraries for Dairy Sathi Development.md` | 61 | Ch 02, Ch 03, Ch 10 |
| 081 | `docs/specs/DAIRY SATHI PWA - COMPLETE ARCHITECTURE & CODEBASE SPECIFICATION_STACK_ React 19, Vite 8, Tailwind CSS v4,.md` | 7,739 | Ch 00 (`CF-01`), Ch 03, Ch 06 (`CF-HL03`), Ch 09 |
| 082 | `docs/specs/Dairy Sathi App Product Requirements.md` | 136 | Ch 01, Ch 04, Ch 08 |
| 083 | `docs/specs/Dairy Sathi App Technical Specification (2).md` | 110 | Ch 01, Ch 03, Ch 10 |
| 084 | `docs/specs/Dairy Sathi App Technical Specification.md` | 1,700 | Ch 01, Ch 03, Ch 09, Ch 10 |
| 085 | `docs/specs/Dairy Sathi App_ Firebase & Gemini Optimization.md` | 1,857 | Ch 03 (`CF-18 CRDT`), Ch 09 (`CF-AI01`, `CF-AI05`), Ch 10 |
| 086 | `docs/specs/Dairy Sathi Blueprint.md` | 10 | Ch 00, Ch 01 |
| 087 | `docs/specs/Dairy Sathi Documentation Processed.md` | 13 | Ch 00 |
| 088 | `docs/specs/Dairy Sathi Financial Architecture Analysis.md` | 3,859 | Ch 03, Ch 08 (`CF-F02..F05`) |
| 089 | `docs/specs/Dairy Sathi Insurance Module Spec.md` | 1,116 | Ch 00, Ch 03, Ch 08 (`CF-F06..F07`), Ch 09 |
| 090 | `docs/specs/Dairy Sathi Master PRD 2.md` | 2,051 | Ch 01, Ch 04, Ch 06, Ch 07, Ch 08 |
| 091 | `docs/specs/Dairy Sathi Master PRD.md` | 1,420 | Ch 01, Ch 04, Ch 05, Ch 08 |
| 092 | `docs/specs/Dairy Sathi Master Technical Specification Blueprint.md` | 89 | Ch 01, Ch 03, Ch 10 |
| 093 | `docs/specs/Dairy Sathi PWA Technical Specification.md` | 1,654 | Ch 00 (`CF-01`), Ch 03, Ch 10 |
| 094 | `docs/specs/Dairy Sathi PWA Technical and Feature Spuecification.pdf.md` | 1,605 | Ch 00 (`CF-01`), Ch 03, Ch 10 |
| 095 | `docs/specs/Dairy Sathi Tech Stack & Architecture.md` | 1,427 | Ch 00, Ch 02, Ch 03, Ch 10 |
| 096 | `docs/specs/Dairy Sathi Technical Specification Analysis.md` | 57 | Ch 00, Ch 03, Ch 10 |
| 097 | `docs/specs/Dairy Sathi Technical Specification Document.md` | 121 | Ch 01, Ch 03, Ch 10 |
| 098 | `docs/specs/Dairy Sathi Technical Specification_ Comprehensive Dependency Map.md` | 60 | Ch 03, Ch 09, Ch 10 |
| 099 | `docs/specs/Dairy Sathi Transition Tracker Spec.md` | 1,462 | Ch 00, Ch 03, Ch 05 (`CF-B05..B06`), Ch 09 (`CF-AI06`) |
| 100 | `docs/specs/Dairy Sathi_ Financial Core Explained.md` | 2,873 | Ch 08 |
| 101 | `docs/specs/Managing Pregnancy Prolapse Scenarios.md` | 201 | Ch 00, Ch 03, Ch 05 (`CF-B03..B07`), Ch 09 (`#17–#21`) |
| 102 | `docs/specs/Milk Selling Data Tracking App Features.md` | 3,795 | Ch 03, Ch 07 (`CF-M01..M06`), Ch 08 |
| 103 | `docs/specs/Mock Data Generator Upgrade Specification (2).md` | 1,116 | Ch 00 (`CF-12`), Ch 10 (`§5`) |
| 104 | `docs/specs/Mock Data Generator Upgrade Specification.md` | 317 | Ch 00 (`CF-12`), Ch 10 (`§5`) |
| 105 | `docs/specs/Technical Specification Document Structure.md` | 51 | Ch 00, Ch 10 |
| 106 | `docs/specs/dairy_sathi_web_master_list.md` | 663 | Ch 01, Ch 04–Ch 10 |
