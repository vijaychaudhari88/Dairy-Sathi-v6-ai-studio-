# 09 — Alerts Engine & Gemini AI Architecture

> **Canonical Sources:** `11.4.6` (§5, §7, §8, §12.3–12.4, §14–15), `Dairy Sathi NotebookLM TSD.md` (§42, §53–§54, §61–§63), `Dairy Sathi Transition Tracker Spec.md` (`V11.10`), `Managing Pregnancy Prolapse Scenarios.md` (`PLM v3.4.0`), `Dairy Sathi Insurance Module Spec.md` (`INS v3.3.0`), `Dairy Sathi App_ Firebase & Gemini Optimization.md`, and Platform Rule (`firebase-ai-logic-android` + `AppCheck`).
> **Scope:** Complete client-side Alert Engine (Unified 24-Type Alert Registry, Dashboard Top-6 Priority Engine, Universal Dismissal & Boomerang Snooze Framework, WorkManager Notifications & Launcher Badges), Native `Firebase.ai` + App Check Architecture, 4-Tier Fair-Share Quota & Overnight Queue, 97% RAG Context Compression, Deterministic Math Guard, Medical Liability Firewall, 12 AI Use Cases, Chat UI, Voice/Offline Fallbacks, and Explicit Conflicts (`CF-AI01..CF-AI06`).

---

## 1. Zero-Write Client-Side Alert Architecture

Introduced in Schema v3.2.0 (`11.4.6`), the Alert Engine stores **only immutable anchor fields** in Room/Firestore (`dueDate`, `basePriority`, `dismissible`, `snoozed`, `snoozeUntil`, `phase1Dismissed`) and computes all time-varying fields **deterministically in Kotlin on `Flow` emission**. Storing zero daily countdown columns yields a **77% Firestore write reduction** (~46,500 writes/month saved per farm).

### 1.1 Client-Side Computed State (`ComputedAlertUiModel`)

Every Room query observing `alerts WHERE isDeleted = 0 AND dismissed = 0` runs through `AlertEvaluator.evaluate(entity, todayLocalDate)` on `Dispatchers.Default` (`<= 200ms` for 1,000+ alerts):

```kotlin
data class ComputedAlertUiModel(
    val entity: AlertEntity,
    val daysOverdue: Int,         // max(0, ChronoUnit.DAYS.between(dueDate, today))
    val daysUntilDue: Int,        // max(0, ChronoUnit.DAYS.between(today, dueDate))
    val isOverdue: Boolean,       // today.isAfter(dueDate)
    val effectivePriority: AlertPriority, // RED / ORANGE / YELLOW / GREEN
    val isPulseAnimated: Boolean, // true when RED critical (2000ms subtle alpha pulse)
    val isVisibleInActiveFeed: Boolean // false if snoozed && today < snoozeUntil
)
```

### 1.2 Progressive Traffic-Light Escalation & Visual Coding

| Priority | Left Border & Indicator | Semantics & Motion |
| :--- | :--- | :--- |
| **`RED` (Critical / Overdue)** | `4.dp` Red border + filled dot | Past `dueDate`, clinical emergency, retained placenta, epidemic, or ignored `-19d` Close-Up. Features a **2,000ms infinite subtle alpha pulse** (`0.65f..1.0f`) disabled automatically when OS "Reduce Motion" is enabled. |
| **`ORANGE` (Due Today / Action)** | `4.dp` Orange border + filled dot | Scheduled for today, active drying `-15..0d`, or `Day -21` Maternity Transfer gate. |
| **`YELLOW` (Upcoming / Planning)** | `4.dp` Amber border + dot | Advance preparation (`1–7` days before due date or Day `-26` feed procurement). |
| **`GREEN` (Confirmed Completion)** | `4.dp` Green border + check | Transitional Phase-3 Dry Period confirmation (`Day 0` -> auto-clears `Day +1`). |

---

## 2. Unified 24-Type Alert Registry

Early baseline docs list **14** alert types (`11.4.6` / `TSD §53`); subsequent domain extensions add **Insurance (`15–16`)**, **Pregnancy Loss & Prolapse (`17–21`)**, **Exception-Based Close-Up (`22–23`)**, and **Biosecurity Quarantine (`24`)** — see **`CF-AI03`**.

### 2.1 Master Alert Taxonomy

| # | Enum (`AlertType`) | Category | Trigger / Anchor (`dueDate`) | Escalation Curve | Dismissible? | Auto-Clear Event |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **1** | `HEAT_EXPECTED` | Breeding | 2d before predicted heat (config `1–3d`); weighted avg 3–5 cycles (`Strong 1.5x`, `Weak 0.7x`) | Yellow -> Orange (due day) | Snooze only | Heat / AI recorded or +3d elapsed |
| **2** | `CALVING_EXPECTED` | Breeding | Positive PD sets ECD (`AI + 280d` Cow / `310d` Buffalo); alerts `-7d` | Yellow `-7d` -> Orange `-3d` -> Red `0d+` | Snooze only | Calving or Pregnancy Loss saved |
| **3** | `CALVING_OVERDUE` | Breeding | `ECD + 5d` with no calving | Red (Critical) | Snooze only | Calving or Pregnancy Loss saved |
| **4** | `BREEDING_PENDING` | Breeding | Mature heifer (`>=18m` Cow / `>=24m` Buffalo w/o AI per `CF-10`) OR Open `> 120d` Cow / `> 150d` Buffalo post-calving | Yellow -> Orange -> Red `181d+` | Snooze only | Heat / AI / Pregnant status |
| **5** | `PD_TEST_DUE` | Breeding | `AI + 75d` (config `60–90d`) no PD result | Yellow `75–79d` -> Orange `80–84d` -> Red `85d+` (weekly repeat) | Snooze only | PD `POSITIVE`/`NEGATIVE`/`DOUBTFUL` (+14d snooze) |
| **6** | `VACCINATION_DUE` | Health | `prev.nextDueDate - 7d` | Yellow `-7d` -> Orange `0d` -> Red `+1d+` | **YES (Mandatory Reason + 1y Archive; Bulk Dismiss allowed)** | New Vaccination recorded |
| **7** | `DEWORMING_DUE` | Health | `prev.nextDueDate - 5d` (60–90d cycle; 7-dose calf intensive `0–6m`) | Yellow `-5d` -> Orange `0d` -> Red `+1d+` | **Mandatory-Reason Dismiss** *(high-friction prompt on breeding females per `CF-HL02`)* | New Deworming recorded |
| **8** | `DEHORNING_DUE` | Health | **Cow calves ONLY**: Birth `+28d` to `+150d` (`Buffalo` strictly excluded) | Yellow `28–56d (4–8w)` -> Orange `57–84d (8–12w)` -> Red `85–150d` | **No for Female calves**; Male calves dismissible (`CF-HL02`) | Dehorning recorded or >150d |
| **9** | `HEALTH_FOLLOW_UP` | Health | `followUpDate - 1d` when `followUpRequired = true` | Yellow `-1d` -> Orange `0d` -> Red `+1d+` | Routine / Long-Term (`>14d`) dismissible w/ reason (`CF-HL02`) | Follow-up logged or `outcome = RESOLVED` |
| **10** | `BARREN_WARNING` | Status | Open `>= 150d` Cow / `>= 180d` Buffalo (`365d` Vet Exam / `730d` Cull per `Ch 05`) | Orange `150–364d` -> Red `365d+/730d` | Snooze only | Positive PD or Vet Clearance / status update |
| **11** | `CULL_AGE_APPROACHING` | Status | Species/breed productive age threshold + declining yield trend | Yellow | Snooze only | Sold / Archived status |
| **12** | `DRY_PERIOD_REMINDER` | Status | **3-Phase** anchored to Drying Date (`ECD - 75/90d`): Phase 1 `-17d`, Phase 2 `-15..0d`, Phase 3 `0d` | Yellow -> Orange (downgraded to passive banner if `phase1Dismissed`) -> Green `0d` | Phase 1 & 2 soft-dismissible (reappears next phase) | `status = DRY` / `Day +1` |
| **13** | `POST_CALVING_BREEDING_PENDING` | Status | `90d` post-calving without Heat or AI | Orange `90–120d` -> Red `121d+` | Snooze only | Heat or AI recorded |
| **14** | `SEVERE_HEALTH_NO_TREATMENT` | Health | `severity in {SEVERE, CRITICAL}` with no treatment update `>= 24h` | Red (Urgent) | **Strict Snooze-Only** | Treatment/progress/outcome updated |
| **15** | `INSURANCE_PREMIUM_DUE` | Finance | `INS v3.3.0`: Recurring policy next installment `-15d / -7d` | Yellow `-15d` -> Orange `-7d..0d` -> Red overdue | Snooze only | Renewal payment / receipt logged |
| **16** | `INSURANCE_POLICY_EXPIRING` | Finance | `INS v3.3.0`: Policy `endDate - 30d` / `-7d` | Yellow `-30d` -> Orange `-7d` -> Red expired | Snooze only | Policy renewed or archived |
| **17** | `RETAINED_PLACENTA_CHECK` | Prolapse | `PLM v3.4.0`: `18h` post-calving/abortion if placenta not expelled | Red (Critical) | **Non-bulk-dismissible**; Snooze only until checked | Placenta expulsion / vet removal logged |
| **18** | `HERD_DISEASE_SCREENING` | Prolapse | `PLM v3.4.0`: Post-abortion / placental pathology infectious screen due | Orange -> Red if overdue `>7d` | Snooze only | Brucella/IBR/Lepto lab result saved |
| **19** | `HERD_EPIDEMIC_WARNING` | Prolapse | `PLM v3.4.0`: Rolling 30-day losses `>= threshold` (`default = 3`) | **Red Dashboard Top Banner** | **Non-dismissible & non-bulk-dismissible** | Vet investigation & govt report logged |
| **20** | `POST_LOSS_REBREEDING_RECOMMENDED` | Prolapse | `PLM v3.4.0`: Mandatory uterine involution recovery window elapsed | Yellow -> Orange | Snooze only | Heat / AI / Voluntary Wait saved |
| **21** | `REPEAT_BREEDER_EVALUATION` | Prolapse | `PLM v3.4.0`: `>= 3` lifetime pregnancy losses or `>= 3` failed AIs | Orange | Snooze only | Vet reproductive evaluation logged |
| **22** | `TRANSITION_FEED_PROCUREMENT` | Close-Up | `V11.10`: `ECD - 26d` | Yellow | Resolves via `[Purchased]` (-> Expense form) or `[In Stock]` | Feed purchase logged or confirmed in stock |
| **23** | `CLOSE_UP_RATION_START` | Close-Up | `V11.10`: `ECD - 21d` | Orange `-21..-20d` -> **Red `-19d+`** | **Strictly NON-DISMISSIBLE** | 85% `SlideToConfirmBar` maternity transfer |
| **24** | `BRUCELLOSIS_QUARANTINE_ACTIVE` | Biosecurity | `TSD v2.0`: Positive Brucellosis diagnostic flag on herd/animal | **Red Quarantine Lock** | **Non-dismissible** | Vet/Govt clearance protocol completed |

*(Note: Event-driven operational banners inside sub-modules—such as `Milk Withdrawal Active`, `>30% Single-Shift Milk Yield Drop`, `Close-Up V11.10 Anomaly (Off-Feed Pre-Partum Ketosis Alert)`, and `Medicine Low Stock / Expiry`—surface inline within their respective Watchlist/Health/Milk cards and feed into Dashboard Urgent Chips rather than mutating the 24-type core `AlertType` enum.)*

### 2.2 Dashboard Top-6 Priority Engine & Screen 5 (`ShowAllAlertsRoute`)

To prevent alert fatigue, Dashboard shows **pinned critical banners** (`HERD_EPIDEMIC_WARNING`, `BRUCELLOSIS_QUARANTINE_ACTIVE`, plus Maternity Watchlist) and strictly the **Top 6 Active Alerts** sorted sequentially:
1. **`effectivePriority`**: `RED` -> `ORANGE` -> `YELLOW`.
2. **`dueDate` / Urgency**: Most overdue (`daysOverdue` descending) -> soonest `daysUntilDue`.
3. **Deterministic Biological Tie-Breaker Hierarchy**:
   `CALVING_EXPECTED` / `RETAINED_PLACENTA_CHECK` -> `SEVERE_HEALTH_NO_TREATMENT` -> `CLOSE_UP_RATION_START` -> `DEWORMING_DUE` -> `HEALTH_FOLLOW_UP` -> `VACCINATION_DUE` -> `PD_TEST_DUE` -> `HEAT_EXPECTED` -> `POST_CALVING_BREEDING_PENDING` -> `DEHORNING_DUE` -> `BARREN_WARNING` / `REPEAT_BREEDER_EVALUATION` -> `INSURANCE_PREMIUM_DUE` -> `DRY_PERIOD_REMINDER` -> `CULL_AGE_APPROACHING`.

- **Screen 5 (`ShowAllAlertsRoute`):** Filter drawer/chips for Priority, Category, Specific Animal, Species, Date Range, Estimated Cost slider (`₹0 – ₹5,000`), and Search. Long-press activates multi-select **Bulk Mode**:
  - **Bulk Snooze** applies unified snooze duration across selection.
  - **Bulk Dismiss** enabled **ONLY** for homogeneous selections of **`VACCINATION_DUE`** (other routine dismissible types per `CF-HL02` require individual mandatory-reason confirmation; `HERD_EPIDEMIC_WARNING`, `RETAINED_PLACENTA_CHECK`, `CLOSE_UP_RATION_START`, `SEVERE_HEALTH_NO_TREATMENT`, `BRUCELLOSIS_QUARANTINE_ACTIVE`, and Female Cow Calf `DEHORNING_DUE` are explicitly shielded).

---

## 3. Universal Dismissal, Boomerang Snooze & Archive

1. **Boomerang Snooze (Available on all non-quarantine alerts):**
   - Options: **1 Day**, **3 Days**, **1 Week**, **14 Days**, **"Until Next Cycle"**, or **Custom Date**.
   - Sets `snoozed = true`, `snoozeUntil = <date>`. Alert disappears immediately with a **10-second Snackbar `[Undo]`** and automatically wakes when `today >= snoozeUntil`, recalculating `effectivePriority`.
2. **Permanent Dismissal (`VACCINATION_DUE`, `TRANSITION_FEED_PROCUREMENT` In-Stock, plus `CF-HL02` Routine Health Exceptions):**
   - Modal (`60%` black scrim) requires selecting a standardized reason: *Already completed elsewhere*, *Vet advised to skip cycle*, *Medicine/Vaccine unavailable*, *Financial constraints*, *Animal sold/deceased* (prompts status update), *Not applicable*, or *Other* (mandatory 200-char note); `DEWORMING_DUE` on breeding females adds an elevated parasite-risk warning.
   - Writes row to **`dismissed_alerts_archive`** with `retentionUntil = dismissedAt + 365 days` and logs entry in `activities`.
   - Synced at **SyncQueue Priority Tier 2** (LWW by `serverNormalizedAt`).
3. **Dismissed Alerts Archive (`Settings -> Alert Management -> Dismissed Archive`):**
   - Displays 70% opacity historical cards with `DISMISSED` badge, reason, and `[Restore Alert]` action (restores to active feed and recomputes priority vs today). Nightly maintenance `WorkManager` (`02:00–04:00 AM`) purges entries past `retentionUntil`.

---

## 4. Native Android Notifications & Badges

- **Replacing Web Push / Appilix Polling (`CF-14`):** A periodic `WorkManager` task (`AlertNotificationWorker`, every 6h + morning 7:00 AM digest) evaluates `AlertEntity` locally on-device—requiring zero cloud notification server and working 100% offline.
- **Notification Channels:**
  1. `channel_critical_alerts` (Importance `HIGH` — Calving Expected `-3d`, Calving Overdue, Severe Health `24h`, Retained Placenta `18h`, Epidemic, Close-Up `-19d`).
  2. `channel_daily_digest` (Importance `DEFAULT` — Morning 7 AM summary of Today's Milk/Heat/Vaccination/Insurance tasks; respects Android OS Do Not Disturb natively per `Ch 10 §4 #6`).
  3. `channel_ai_overnight` (Importance `DEFAULT` — 6 AM notice when deferred overnight Gemini reports finish).
- **Android Permission Compliance:** `POST_NOTIFICATIONS` requested contextually *only after* the first alert or onboarding completion (Play Policy compliant), with in-app UI functioning identically if denied.
- **Badges:** Bottom-Nav `Herd` tab shows red badge count of animals with active `RED`/`ORANGE` alerts; animal avatar displays `12.dp` traffic-light status dot (`Red / Orange / Green / Gray` archived); Notification channel number badge updates launcher count natively (when enabled in Settings, default `ON`).

---

## 5. Native `Firebase.ai` + App Check Architecture (Replacing Legacy Web/BYOK Proposals)

To eliminate client-side API key theft ("Brazilian Tire Shop" billing exposure) and guarantee Play-Store-grade security while preserving Zero-Cost operation, Native Android **MUST** route all cloud Gemini calls through **Firebase AI Logic (`Firebase.ai`) + Firebase App Check** (`CF-AI01`).

### 5.1 App Check Initialization Contract (Mandatory before any `Firebase.ai` call)

In **`MainActivity.onCreate()`** (never `Application.onCreate()`), **before** `setContent {}` or ViewModel instantiation:
1. Call `configureAppCheck(this, intent)`:
   - Ensure `FirebaseApp.initializeApp(context)` if empty.
   - **`BuildConfig.DEBUG`:** Read optional `"FIREBASE_APPCHECK_DEBUG_TOKEN"` from `intent`, persist into `SharedPreferences("com.google.firebase.appcheck.debug.store.$persistenceKey")` under `"com.google.firebase.appcheck.debug.DEBUG_SECRET"` using synchronous **`.commit()`** (never `.apply()` to avoid HTTP 403 race conditions), then install `DebugAppCheckProviderFactory.getInstance()`.
   - **`!BuildConfig.DEBUG`:** Safely look up string resource `"recaptcha_site_key"` and install `RecaptchaAppCheckProviderFactory.getInstance(siteKey)`.
2. `.env.example` and source code must contain **ZERO** `GEMINI_API_KEY` or `BuildConfig.GEMINI_API_KEY` references.
3. All `GenerativeModel` instances are created **lazily (`by lazy`)** inside `GeminiAiRepository`.

### 5.2 Supported Models, Thinking Config & Split-Timeout Failover (`CF-AI02`)

Legacy docs reference deprecated models (`gemini-pro`, `gemini-1.5-flash`, `gemini-2.0-flash`, `gemini-2.5-flash`). Native Android uses current supported Firebase AI Logic models exclusively:

| Workload Profile | Primary Model & `ThinkingLevel` | Automatic Fallback & `ThinkingLevel` | Per-Attempt Timeout | Rationale |
| :--- | :--- | :--- | :--- | :--- |
| **Multimodal Health / Vision OCR / Reasoning** | `gemini-4-hydrogen` (`ThinkingLevel.LOW`) | `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) | `25_000L` primary -> `35_000L` fallback (`<= 60s` total) | `gemini-4-hydrogen` defaults to `HIGH` and throws HTTP 400 on `MINIMAL`; `LOW` gives optimal speed/accuracy. |
| **Lightweight UI / Names / Quick JSON Cards** | `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) | *(Direct low-latency tier)* | `25_000L` | Ultra-fast response; low quota footprint. |

- **Strict Failover Rules:** Fail over **only** on `TimeoutCancellationException`, `RequestTimeoutException`, `QuotaExceededException` (429), or transient `ServerException` (`429`/`503`/`504`). **Never** fail over on `HTTP 400` bad schema, `HTTP 403` App Check failure, or `CancellationException` (always rethrow `CancellationException`!).
- **Streaming Structured JSON:** All structured workflows use `generateContentStream()` collecting into `StringBuilder` with `responseMimeType = "application/json"`, `Schema.obj(...)` (never `Schema.object`), and `maxOutputTokens = 4096` (`8192` for multi-animal batches). Parse raw JSON directly via `kotlinx.serialization` (zero markdown fence stripping).

---

## 6. Quota Protection, 4-Tier Queue & Overnight Deferral

Operating sustainably within Gemini Free Tier baselines (**1,500 RPD / 60 RPM shared across ~50–100 farms @ ~15–20 avg req/farm/day; 70% Peak `8 AM–8 PM` / 30% Off-Peak**) plus a **Client-Side Token-Bucket Circuit Breaker** protecting individual devices:

### 6.1 Client Circuit Breaker + Shared 4-Tier Priority Queue

1. **Local Device Safety Valve (`DataStore ai_quota_prefs` + `ai_health_audit_logs`):** Soft warning toast at **80%** daily device budget (`100` req/24h or `500,000` tokens/24h); trips local cooldown until midnight IST on breach (never affects Tier 1 Red-Cord vet contact routing).
2. **4-Tier Request Allocation:**
   - **Tier 1 (Critical Health):** **300 RPD (20%) Strictly Reserved Pool** — never throttled; unused capacity rolls into dynamic pool near UTC day-end.
   - **Tier 2 (High — Breeding / EVP / Milk OCR):** Dynamic hourly fair-share (`<= 30s` wait).
   - **Tier 3 (Medium — Financial Insights / Reports):** Dynamic fair-share (`<= 2m` wait, or auto-offered **Overnight Deferral**).
   - **Tier 4 (Low — Animal Names / General Help):** Best-effort (`<= 5m` wait, animated queue position + `[Cancel]` / `[Use Offline]`).
3. **Wait-Time UX Thresholds:** `<10s` subtle spinner; `10–60s` *"Generating detailed analysis…"* progress indicator; `>60s` peak queue shows *"Estimated wait ~2m — [Wait] / [Process Overnight] / [Use Offline Answer]"*.

### 6.2 Overnight `WorkManager` Deferred Queue (`2:00 AM – 4:00 AM` Local)

- Heavy requests (6-month Herd Breeding Performance, All-Animal ROI Ranking, Multi-year Trend/What-If Financial Forecasts) deferred during peak hours enqueue into `deferred_ai_requests` Room table.
- A constrained `WorkManager` (`NetworkType.CONNECTED`, `BatteryNotLow = true`, time window `02:00–04:00` local) processes queued jobs up to capacity, caches results into `query_cache` (`ai_chat_cache` partition) & `ai_health_audit_logs`, and fires a **6:00 AM** `channel_ai_overnight` notification + `"NEW"` Insights badge.

### 6.3 Multi-Tier AI Cache TTLs (50 MB Cap, Nightly 02:00–04:00 AM Purge)

| Cache Partition | Table / Store | TTL / Refresh Policy | Expected Hit Rate & Savings |
| :--- | :--- | :--- | :--- |
| **EVP & ICAR Knowledge** | `evp_protocols_cache` (pre-bundled permanent + delta) | **Never expires offline** (`30-day` delta sync refresh online) | `~90%` (~180 req/day saved) |
| **Farm Animal Name Suggestions** | `DataStore` (`farm_names_cache`) | **30 days** | `~80%` (~100 req/day saved) |
| **Breeding Cycle Patterns** | `query_cache` (`animalId + last3HeatHash`) | **14 days** (invalidates on Heat/AI write) | `~60–70%` (~50 req/day saved) |
| **Per-Animal Health/Prod Analysis** | `query_cache` (`animalId + analysisType + date`) | **72 hours** | `~50–60%` (~30 req/day saved) |
| **AI Financial P&L Narratives** | `query_cache` (`monthYear + summaryHash`) | **7 days** (vs `1h` deterministic Room reports in `03 §4.3`; invalidates on Tx write) | `~40–50%` (~20 req/day saved) |
| **FTS5 Search Results** | In-memory `LruCache` | **5 minutes** | `~30–40%` |

- `NightlyMaintenanceWorker` (`02:00–04:00 AM` local window, `Ch 03 §5.3` / `Ch 10 §5`) purges expired AI cache rows and logs freed MB to `data_integrity_log`; `Settings -> Advanced -> Clear AI Cache` + `Settings -> About -> AI Cache Stats` display hit rate and storage size.

---

## 7. 97% RAG Context Compression, Batching & Math Guard

### 7.1 RAG Pipeline & Sync-Queue Pending Change Injection

Because Dairy Sathi is offline-first, Room's `SyncQueueDao` may hold edits not yet synced to Firestore. Before building any prompt (`AiContextBuilder` on `Dispatchers.Default`):
1. **Local Dirty-State Merge (`<= 200 tokens`):** Query `sync_queue WHERE status != 'SYNCED'` for matching `animalId` / farm events. Prepend authoritative summary:
   `RECENT LOCAL CHANGES (Pending Cloud Sync): Ganga (GJ-101) marked SOLD 2h ago.`
   Whenever injected, the chat bubble displays a prominent chip: **`📱 Using latest offline data`**.
2. **97% Context Compression (`~10,000 -> ~200–350 tokens`):** Raw `production_records` and `financial_transactions` are **never** serialized verbatim. Kotlin aggregates 30-day totals, 7-day rolling yield deltas, latest lactation stage, active alerts, last 3 heat cycles, and active medication withdrawals into a tight JSON summary.
3. **Bundled Local Knowledge Assets:** Core **ICAR Ethno-Veterinary Protocols (EVP — ~200 entries)** and Gujarat regional seasonal calendars live inside encrypted-at-rest APK `assets/knowledge/*.json` indexed into FTS5 so zero external vector DB is needed.
4. **Intelligent Batch Analysis:** Multi-select `N` animals (`max = 10` per request, `<= 8,000` input tokens; auto-splits larger selections into sequential chunks with 5s spacing) packs compact per-animal summaries (`50–100 tokens/animal`) into one `Schema.obj` batch call returning per-animal cards—slashing API calls by **67%–90%**.

### 7.2 Deterministic Calculations Boundary & Regex Math Guard

LLMs **never** compute arithmetic (`Profit`, `Cost/L`, `Margin %`, `Mean`, `Days in Milk`, `Gestation ECD`).
1. Kotlin computes 100% of metrics first and injects them into the JSON context.
2. System instruction enforces: `"ALL numeric calculations are pre-computed and authoritative. Interpret trends; NEVER recalculate or alter provided numbers."`
3. Before rendering, **`AiMathGuardParser`** scans generated numbers matching monetary/liter/percentage tokens against the Kotlin-computed DTO. Any mismatch flags `AI_MATH_ERROR_CORRECTED` in telemetry and replaces/annotates the figure with the exact deterministic value.

### 7.3 Financial PII Anonymizer

Before Financial Insights prompts leave the device:
- Mandatory **one-time Opt-In Modal** (`financial_ai_consent = true` synced).
- Strips farmer name, exact village, vendor phone/names (`Kisan Agro` -> `[VENDOR_001]`), exact transaction dates (`15/11/2025` -> `Month 11, Week 3`), and bank/claim numbers.
- **`View What AI Sees`** modal in `Settings -> Privacy` renders side-by-side Raw vs Anonymized JSON before transmission.

---

## 8. Medical Liability & Veterinary Safety Firewall

1. **Red-Cord Instant Local Triage (Pre-Network):** Before calling `Firebase.ai`, local keyword/toggle detection scans for emergency phrases across `gu`/`hi`/`en` (`"not standing"`, `"downer"`, `"severe bleeding"`, `"bloat"`, `"seizure"`, `"temp > 104"`, `"બેભાન"`, `"આફરો"`, `"खड़ी नहीं हो रही"`). If matched, AI generation is **aborted immediately** and replaced with a full-width Red Emergency Banner + **1-Tap Call Vet** (`Intent.ACTION_DIAL`) and **Emergency First-Aid / Hospitalize** button.
2. **Hardcoded System Guardrail:** *"You are an educational dairy livestock assistant, NOT a licensed veterinarian. Never issue definitive diagnoses, never prescribe drug dosages (mg/ml), and always recommend veterinary examination for moderate/severe symptoms."*
3. **First-Time Health AI Consent Modal:** Non-bypassable dialog (`ai_disclaimer_accepted` + timestamp) before first health query.
4. **Persistent Disclaimer Banner:** Every health AI response card pins an amber top banner in exact localized legal text (*"⚠️ Educational Information Only. Not veterinary medical advice. Consult a qualified veterinarian..."*).
5. **Output Interception Filter:** Pre-display scanner checks localized equivalents of prohibited strings (`"diagnosed with"`, `"definitely has"`, `"no need for vet"`, `"give [X] mg"`). If triggered, output is suppressed and replaced cleanly with the safe Vet Referral card.
6. **2-Year Immutable Audit Log:** `ai_health_audit_logs` records `queryText`, `sanitizedResponse`, `disclaimerShown = true`, `modelUsed`, and `userRecordedAt` with **2-year retention** (`Settings -> Data & Privacy -> AI Usage History`).

---

## 9. The 12 Core AI Features & Multimodal Interface

### 9.1 The 12 AI Use Cases

1. **Multimodal Health Symptom Triage (`Tier 1`):** Compressed photo (`<= 120 KB` fast 2G triage upload / `~300 KB` BYOS WebP store, max `20 MB` API cap) + voice/text symptoms + RAG animal history -> probable conditions + severity + safe EVP/vet next steps.
2. **Precision Breeding Optimization (`Tier 2`):** Analyzes 3–5 weighted heat cycles, seasonal conception rates, and calving ease -> optimal 12–18h AI timing & sire advice.
3. **Financial Intelligence & Anomaly Narrative (`Tier 3`):** Explains deterministic feed-to-milk spikes, ROI outliers, and budget cuts.
4. **EVP Herbal Protocol Finder (`Tier 2`):** Searches ICAR-backed Gujarati/Hindi herbal preparations + withdrawal reminders.
5. **Conversational Herd Query (`Tier 2–3`):** Natural queries (*"Compare Ganga and Lakshmi last 30 days"*) rendering native **Vico / Compose comparison tables**.
6. **Seasonal & Weather Watchdog (`Tier 3`):** Gujarat summer heat-stress, monsoon HS/BQ vaccination, and winter yield advisories.
7. **Voice-First Form Extraction (`Tier 2`):** Natural-language utterance parsed into structured `Schema.obj` slots to pre-fill Heat/Milk/Expense forms (*user confirms before Save*).
8. **Cultural Animal Name Generator (`Tier 4`):** 5–8 breed/gender-appropriate Gujarati/Hindi/nature names with meanings.
9. **Executive PDF Report Summaries (`Tier 3`):** Converts monthly P&L and veterinary PDFs into plain-language spoken/written summaries.
10. **Predictive Anomaly Explanations (`Tier 2`):** Explains sudden `>=30%` single-shift yield drops or Close-Up Ketosis risk alerts.
11. **ICAR Benchmarking (`Tier 3`):** Compares calf mortality, calving interval, and Fat/SNF% against regional dairy norms.
12. **Contextual App Help & Onboarding Coach (`Tier 4`):** Guides farmers through OCR, SMS setup, or Dry Period rules inside the chat.

### 9.2 Native Multilingual Prompting (`gu` / `hi` / `en`)

- **Zero Google Translate API overhead:** Language preference (`gu` / `hi` / `en`) is passed directly into `systemInstruction` (*"Respond naturally in spoken rural Gujarati using standard veterinary terms like તાવ/વેતર, રસીકરણ, not literary/academic jargon or Hinglish."*).
- **Bilingual Learning Toggle (`Settings -> AI Assistant -> Show English Translation`):** Keeps primary native response at top + collapsible *"View in English"* card underneath.
- **Translation Issue Flag:** Every AI message includes a `[Report Translation Issue]` action capturing query + response + 500-char user note.

### 9.3 AI Assistant Chat Screen (`AiChatRoute`)

- **Access Points:** Universal Header Sparkle `✨` (passes current screen/animal context chip), Orange FAB **1000ms Long-Press**, Notification overnight digest tap, or optional Bottom Nav customization (`CF-AI01`).
- **Layout:**
  - Fixed Header: `"Dairy Sathi AI"`, active context pill (e.g., `Ganga (GJ-101)` — tappable to switch/clear context), Offline status indicator, Clear Chat, and AI Settings (`⚙️`).
  - Message Feed: User bubbles (Primary Blue, right), AI bubbles (Surface card, left) supporting **Markdown**, **Play/Pause TTS Waveform**, **Full-screen image zoom**, **Vico charts/tables**, **`Action Card` pre-fill CTAs** (`[Record Vaccination ->]` opens pre-filled compose route), **RAG Source Citations**, **3–4 Follow-up Suggestion Chips**, and **Bookmark Star (`Saved Responses`)**. History keeps last 20 threads locally (`30/60/90d/Never` auto-prune) + WhatsApp PDF/Text share.
  - Bottom Multimodal Input Dock: **64.dp** circular Mic button (Blue Idle -> Pulsing Red Listening -> Spinner), expandable 4-line text box, Paperclip/Camera sheet (`Take Photo`, `Photo Picker`, `Scan QR`), and dynamic Send icon.

---

## 10. Native Android Voice (`SpeechRecognizer` / `TextToSpeech`) & Offline Fallbacks (`CF-AI04`)

When `NetworkCapabilities` indicates offline OR the Gemini quota/circuit breaker trips, AI degrades cleanly with **zero fake AI output**:

1. **Voice Input (`android.speech.SpeechRecognizer` + `TextToSpeech`):**
   - Replaces Web Speech API limitations (`CF-AI04`). On Android 13+ / supported devices, queries `RecognizerIntent.EXTRA_PREFER_OFFLINE` and verifies whether `gu-IN` / `hi-IN` / `en-IN` offline voice packs exist on the device.
   - If online or offline pack is installed -> runs real-time speech-to-text; if confidence `< 70%` -> prompts *"Didn't catch clearly — retry or snap a photo?"*.
   - If offline AND no local vernacular pack is installed -> enforces **Honest Offline Voice UX**: mic shows offline slash + bottom sheet explaining Gujarati/Hindi voice pack isn't cached offline (`[Type Instead]`, `[Download Offline Language in System Settings]`, `[Save Draft]`).
   - Voice Playback uses Android `TextToSpeech` (configurable `0.75x–1.5x` rate) or pre-cached audio summaries.
2. **Offline Health Decision Tree (20 Core Conditions):** Rule-based interactive symptom questionnaire matching localized Mastitis, FMD, Bloat, Milk Fever, Ketosis, Diarrhea, Tick Fever, and Prolapse triage + bundled **Offline EVP JSON Handbook** via FTS5 search (`<= 50ms`).
3. **Offline Breeding & Finance Calculators:** Deterministic Heat Prediction (`Cycle ± 2d`), Dry Period, Feed DM% calculators, and **Vico / Compose raw financial charts**.
4. **Offline 100-Name Cultural Bank:** Bundled JSON of `50 Female` (*Ganga, Lakshmi, Gauri, Radha, Narmada, Tulsi...*) and `50 Male` (*Shiva, Krishna, Arjun, Balram, Nandi...*) filtered by gender & species, refreshed every 15–30 days online.
5. **Queued Offline Chat Mode:** When offline, typing/speaking in `AiChatRoute` shows an `Offline Quick Help` banner (30 bundled FAQs + FTS5 EVP search + `[Queue Question for Online Reply]`).

---

## 11. Explicit Conflict Register (`CF-AI*`)

| Conflict ID | Conflicting Docs / Versions | Nature of Conflict | Canonical Android Resolution & Rationale |
| :--- | :--- | :--- | :--- |
| **`CF-AI01`** | `11.4.6` §7 (Central Free Tier Fair-Share 1,500 RPD + Visible ✨ Everywhere) **vs** `Firebase & Gemini Optimization.md` (Opt-in **BYOK Zero-Trust Crypto Vault** hidden default off until user pastes AI Studio key -> 200 req/day breaker + morphing Bottom Nav `4 -> 5` tabs; plus **WebGPU Gemma-2B `150MB` P2P** edge LLM) **vs** `Tech Stack` (`1.6–2.4 GB` AI rejected -> Cloud-Hybrid `<25MB` APK) | **AI Provisioning, Access & On-Device LLM Strategy:** Having rural low-literacy farmers generate and paste 39-char API keys in AI Studio conflicts with Field-First UX and risks accidental Cloud billing if they upgrade billing. Meanwhile shipping a `150MB`–`2.4GB` quantized LLM violates the `<25MB` APK / `<250MB` RAM budget-phone constraint (`CF-17`). | **Canonical (`Firebase.ai` + App Check):** Use **Firebase AI Logic (`Firebase.ai`) with App Check** (zero user API keys, zero `GEMINI_API_KEY` in app/env, zero manual key tutorial required). Retain `11.4.6`'s **4-Tier Fair-Share + Token-Bucket Circuit Breaker + Overnight Queue + Multi-Tier Cache**. Keep **4 fixed Bottom Nav tabs** (`Home`, `Herd`, `Milk`, `Finance`) + TopBar `✨` + FAB 1000ms long-press as default (with an optional `"Show AI Tab in Bottom Bar"` toggle in `Settings` expanding `4 -> 5` tabs per `02 §5.3`). Do **not** bundle a local LLM in v1.0; use the deterministic 20-condition Health Tree + bundled EVP FTS5 JSON for offline resilience. |
| **`CF-AI02`** | `11.4.6` / `TSD §61` (`gemini-pro`, `gemini-pro-vision`, `gemini-1.5-flash`) **vs** Android Platform Rules (`firebase-ai-logic-android`) | **Deprecated Model IDs:** Older specs name `gemini-pro` and `gemini-1.5-flash` (shut down/deprecated). | **Mandatory Platform Resolution:** Exclusively use **`gemini-4-hydrogen` (`ThinkingLevel.LOW`)** with automatic split-timeout (`25s/35s`) failover to **`gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`)** via `Firebase.ai.generativeModel(...)`. |
| **`CF-AI03`** | `11.4.6` / `TSD §53` (`14` Alert Types) **vs** `TSD` (`14` + Transition `2` = `16`) **vs** `PLM v3.4.0` (`+5` = `21`) **vs** `INS v3.3.0` (`+2`) + `TSD v2.0` (`Brucellosis Lock`) = **`24`** | **Alert Count Drift:** Summary headers state `"All 14 alert types"` while specialty specs added 10 more domain alerts. | **Unified 24-Type `AlertType` Registry (§2.1 above):** Support all 24 types in one backward-compatible Kotlin enum, preserving V11.4's client-side `dueDate` zero-write engine across every type. |
| **`CF-AI04`** | `11.4.6` §7.4 ("Honest Offline Voice UX — web browsers cannot do offline gu/hi ASR") **vs** `TSD §61.1` ("Web Speech API on-device edge ASR") | **Web vs Native Voice Capability:** Browser PWAs lack reliable offline `gu-IN`/`hi-IN` speech recognition. | **Native Android Resolution:** Use `android.speech.SpeechRecognizer` (`RecognizerIntent.EXTRA_PREFER_OFFLINE`) + `TextToSpeech`. Dynamically check installed offline language packs on Android: if `gu-IN`/`hi-IN` pack is present, permit offline voice; otherwise surface `11.4.6`'s Honest Offline modal with shortcut to system Offline Speech settings + manual/draft options. |
| **`CF-AI05`** | `Optimization.md` BYOS v3.5.0 (Google Drive `drive.file` `/My Drive/Dairy Sathi Farm Data/Media/` **`~300 KB (±50 KB)` `1600px` WebP** + **`1.5 KB (48×48)` micro-thumbnail** in Firestore + **500 MB LRU** local Media Manager) **vs** `11.4.6` §9 (`Firebase Storage` `<150KB`) **vs** `Ch 07` (`<= 80 KB` OCR slip) | **Cloud Media Storage & Compression Tiers:** Spark-plan `Firebase Storage` quota constraints vs personal Google Drive `drive.file` BYOS and OCR bandwidth savings. | **Harmonized Dual-Tier Resolution (Linked to `CF-06`):** Primary structured JSON sync uses **Firestore** with embedded **`1.5 KB (48×48)`** WebP micro-thumbnails; binary **OCR cooperative slips** compress to **`<= 80 KB` (`1024px` grayscale CLAHE)** for instant 2G uploads, while **Animal / Insurance Evidence photos** target **`~300 KB (±50 KB)` (`1600px` WebP 88%)** managed by a **500 MB LRU cache** & optional **`drive.file` BYOS** vault (`CF-06`, `CF-13`). |
| **`CF-AI06`** | `Dairy Sathi Transition Tracker Spec.md` V11.9 (`Day -12` DMI trend curve + `15MB` TensorFlow.js WebGPU) **vs** Revised `V11.10` (`Exception-Based` no daily bunk log, event-driven trigger) | **Close-Up AI Trigger Mode:** Time-series trend curve requires daily bunk scoring which farmers rejected as tedious. | **Use Latest (`V11.10`):** Daily bunk logs removed (`CF-B05`); predictive ketosis/dystocia AI evaluates event-driven triggers when farmer taps `[⚠️ Report Issue]` on the Maternity Watchlist (`Day -21..0`), backed by deterministic obstetric rules offline + `gemini-4-hydrogen` explanation online. |
