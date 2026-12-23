# Volume 09 — Phases 42 to 46: Unified 24-Type Alert Engine & `Firebase.ai` Gemini Architecture

**Phase Coverage:** Phases `42` – `46` (`25` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/09_alerts_engine_and_gemini_ai.md`, `06 §4.3,§7`, `10 §3,§6`, `README §2` (`CF-04`, `CF-B07`, `CF-HL02`, `CF-F07`, `CF-AI01` – `CF-AI06`)  
**Target Outcome:** Complete **Zero-Write Client-Side 24-Type Alert Engine** (`<= 200ms` for 1,000+ alerts, Dashboard Top-6 priority tie-breaker, Boomerang Snooze, 1-Yr Dismissal Archive, `WorkManager` Notification Channels + **3-Day Inactivity Nudge**) AND the full **`Firebase.ai` + App Check** Intelligence Subsystem (`CF-AI01` Firebase AI Logic SDK over raw BYOK keys, `gemini-4-hydrogen` `LOW` -> `gemini-3.5-flash-lite` `MINIMAL` `25s/35s` failover, 4-Tier Fair-Share Quota & Token-Bucket Circuit Breaker, Overnight `02:00 AM` Deferred Queue, **Ch 03 `1h` Financial Calc Cache vs Ch 09 `7d` AI Narrative Cache (`ai_chat_cache`)**, `97%` RAG Compression + Pending `SyncQueue` Injection, `AiMathGuardParser`, 6-Point Medical Liability Firewall, Multimodal Chat for all 12 Use Cases + **`AiHistoryAndSavedRoute` (#64)**, Offline Breeding & Finance Calculators, **30 Bundled Offline FAQs**, and Honest Offline `SpeechRecognizer`/`TextToSpeech` + 20-Condition Health Tree).

---

## Phase 42 — Zero-Write 24-Type `AlertEvaluator` & Dashboard Top-6 Priority Engine

- **Phase Dependency Gate:** Phase 06 & Domain Modules (Phases 11–40) completed.
- **Resolved Conflicts:** `CF-B07`, `CF-F07` & `CF-AI03` (**Unified 24-Type `AlertType` Registry** reconciling Base 14 + Insurance 2 + PLM 5 + Close-Up 2 + Brucellosis Quarantine 1; zero daily computed columns saved in Room/Firestore saving ~46,500 writes/month).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `AlertEvaluator` computing `daysOverdue`, `daysUntilDue`, `effectivePriority`, `isPulseAnimated`, and `isVisibleInActiveFeed` reactively on `Dispatchers.Default` across all **24 `AlertType` enums**, plus the **Dashboard Pinned Critical Banners & Top-6 Deterministic Tie-Breaker Engine**.
- **Exit Gate:** Observing `1,000` active `AlertEntity` rows recomputes all priorities in `<= 200ms`; Dashboard (`DashboardRoute` #5) pins `HERD_EPIDEMIC_WARNING`, `BRUCELLOSIS_QUARANTINE_ACTIVE`, and `Maternity Watchlist` above strictly `6` Top Urgent cards sorted deterministically (`RED -> ORANGE -> YELLOW`, most overdue, biological tie-breaker).

### Engineering & Alert Contracts
- **Zero-Write Schema (`AlertEntity` #29):** Persists only immutable anchors (`dueDate`, `basePriority`, `dismissible`, `dismissed`, `phase1Dismissed`, `snoozed`, `snoozeUntil`, `costEstimate`).
- **Complete 24-Type Registry (`Ch 09 §2.1`):**
  - *Breeding (`#1–#5`):* `HEAT_EXPECTED`, `CALVING_EXPECTED`, `CALVING_OVERDUE`, `BREEDING_PENDING`, `PD_TEST_DUE`.
  - *Health (`#6–#9, #14`):* `VACCINATION_DUE` (Dismissible Bulk/Reason), `DEWORMING_DUE` (High-friction breeding female), `DEHORNING_DUE` (Cow Calves `28–150d` ONLY; Female non-dismissible / Male dismissible), `HEALTH_FOLLOW_UP`, `SEVERE_HEALTH_NO_TREATMENT` (`24h` Snooze-Only).
  - *Status (`#10–#13`):* `BARREN_WARNING`, `CULL_AGE_APPROACHING`, `DRY_PERIOD_REMINDER` (3-Phase `phase1Dismissed` aware), `POST_CALVING_BREEDING_PENDING`.
  - *Insurance (`#15–#16`):* `INSURANCE_PREMIUM_DUE`, `INSURANCE_POLICY_EXPIRING`.
  - *PLM (`#17–#21`):* `RETAINED_PLACENTA_CHECK` (`18h` Non-bulk-dismissible), `HERD_DISEASE_SCREENING`, `HERD_EPIDEMIC_WARNING` (Rolling 30d `>=3`), `POST_LOSS_REBREEDING_RECOMMENDED`, `REPEAT_BREEDER_EVALUATION`.
  - *Close-Up (`#22–#23`):* `TRANSITION_FEED_PROCUREMENT (-26d)`, `CLOSE_UP_RATION_START (-21d` Non-dismissible; turns Red `-19d+`).
  - *Biosecurity (`#24`):* `BRUCELLOSIS_QUARANTINE_ACTIVE` (Red Non-dismissible Lock).
- **Dashboard Tie-Breaker Sequence (`Ch 09 §2.2`):** `CALVING_EXPECTED` / `RETAINED_PLACENTA_CHECK` -> `SEVERE_HEALTH_NO_TREATMENT` -> `CLOSE_UP_RATION_START` -> `DEWORMING_DUE` -> `HEALTH_FOLLOW_UP` -> `VACCINATION_DUE` -> `PD_TEST_DUE` -> `HEAT_EXPECTED` -> `POST_CALVING_BREEDING_PENDING` -> `DEHORNING_DUE` -> `BARREN_WARNING` / `REPEAT_BREEDER_EVALUATION` -> `INSURANCE_PREMIUM_DUE` -> `DRY_PERIOD_REMINDER` -> `CULL_AGE_APPROACHING`.
- **Visual Motion:** `RED` critical cards run a subtle `2000ms` infinite alpha pulse (`0.65f..1.0f`) automatically disabled when OS `AnimatorDurationScale == 0`.

### 5 Micro-Steps
1. **Step 42.1 — Implement Pure `AlertEvaluator` & `ComputedAlertUiModel` on `Dispatchers.Default`:**
   - Transform `Flow<List<AlertEntity>>` using `ClockOffsetNormalizer.serverNormalizedNow()` without emitting Room writes; benchmark `1,000` rows `<= 200ms`.
2. **Step 42.2 — Implement Escalation Rules for All 24 `AlertType` Cases:**
   - Encode exact `Yellow -> Orange -> Red -> Green` transitions (including `DRY_PERIOD_REMINDER` `phase1Dismissed` passive switch and Female `DEHORNING_DUE` lock).
3. **Step 42.3 — Build Top-6 Dashboard Biological Tie-Breaker Sorter & Pinned Top Banners:**
   - Pin `HERD_EPIDEMIC_WARNING` (`epidemic_quarantine_banner`), `BRUCELLOSIS_QUARANTINE_ACTIVE`, and `Maternity Watchlist` above Top-6 cards (`dashboard_alert_card_{id}`).
4. **Step 42.4 — Build Dashboard Screen (`DashboardRoute` #5) 7 KPI Cards, 3×2 Fertility Grid & Reduce-Motion Pulse:**
   - Render 7 Herd/Insurance cards, 3×2 Fertility summary, Top-6 Alert strip, Recent Activity Timeline, and Incomplete Records badge.
5. **Step 42.5 — Integrate Live Event-Driven Inline Watchlist Chips:**
   - Bridge `activeMilkSafeDate`, `>= 30%` yield drop, `V11.10` Ketosis, and Medicine/Feed low-stock chips smoothly into Dashboard & Animal Status headers without altering the 24-Type enum.

### Verification Matrix
- **Unit & Performance Test (`AlertEvaluator24Test`):** Evaluate `1,200` alerts across all 24 types in `< 200ms`; verify snoozed alert (`snoozeUntil = tomorrow`) is filtered out of active feed and wakes automatically when clock advances past `snoozeUntil`; verify `CALVING_EXPECTED` outranks `CULL_AGE_APPROACHING` when both are due today.

---

## Phase 43 — `ShowAllAlertsRoute`, Dismissal Archive & `WorkManager` Notification Channels

- **Phase Dependency Gate:** Phase 42 completed.
- **Resolved Conflicts:** `CF-HL02` (Universal Mandatory-Reason Dismissal for `VACCINATION_DUE` [Bulk allowed], `DEWORMING_DUE` [elevated warning on breeding females], Male `DEHORNING_DUE`, routine `>14d` `HEALTH_FOLLOW_UP`; strictly shield `SEVERE_HEALTH_NO_TREATMENT`, `HERD_EPIDEMIC_WARNING`, `RETAINED_PLACENTA_CHECK`, `CLOSE_UP_RATION_START`, `BRUCELLOSIS_QUARANTINE_ACTIVE`, Female Calf `DEHORNING_DUE` as **Snooze-Only**).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `ShowAllAlertsRoute` (#15, Multi-filter drawer, Cost slider `₹0–₹5,000`, Long-press Bulk Mode permitting Bulk Dismiss **only** on homogeneous `VACCINATION_DUE`), Boomerang Snooze (`1d`, `3d`, `1w`, `14d`, `"Until Next Cycle"`, Custom + `10s` Undo), `DismissedAlertsArchiveRoute` (#16, `1-year` retention & `[Restore Alert]`), and `AlertNotificationWorker` with 3 Play-compliant Android Notification Channels, **3-Day Inactivity Nudge (`Settings #6`)**, & Launcher Badges.
- **Exit Gate:** Mixed bulk selection including 1 Calving or Female Dehorning alert disables `Bulk Dismiss`; dismissing a `VACCINATION_DUE` writes a `365d` row in `dismissed_alerts_archive` and logs `Activity #13`; `AlertNotificationWorker` respects OS DND and fires the 3-day inactivity nudge when enabled; `POST_NOTIFICATIONS` prompts only after onboarding/first alert.

### Engineering & Notification Contracts
- **Boomerang Snooze (`alert_snooze_btn`):** Options: `1d`, `3d`, `1w`, `14d`, `Until Next Cycle` (+21d/next check), Custom Date (`RETAINED_PLACENTA` restricted `1h`/`3h` only). Sets `snoozed = true, snoozeUntil = date` with **10-second Snackbar `[Undo]`**.
- **Permanent Dismissal (`alert_dismiss_btn`):** `60%` scrim modal requiring standardized reason (*Completed elsewhere*, *Vet advised skip*, *Unavailable*, *Financial*, *Sold/Deceased* [triggers status link], *Not applicable*, *Other* [`<=200`-char note]). Writes `DismissedAlertArchiveEntity(retentionUntil = +365d)` synced at SyncQueue Tier 2.
- **Notification Channels (`AlertNotificationWorker`, 6h periodic + 07:00 AM digest + `3-Day Inactivity Nudge`; respects OS DND natively):**
  1. `channel_critical_alerts` (`IMPORTANCE_HIGH` — Calving `-3d`/Overdue, Severe 24h, Retained Placenta 18h, Epidemic, Close-Up `-19d`).
  2. `channel_daily_digest` (`IMPORTANCE_DEFAULT` — Morning 07:00 AM Herd/Milk/Vaccine/Insurance summary + **3-Day Inactivity Nudge** checking `now - lastActiveAt > 72h` when enabled in `Settings #6`).
  3. `channel_ai_overnight` (`IMPORTANCE_DEFAULT` — 06:00 AM completed overnight Gemini analyses).

### 5 Micro-Steps
1. **Step 43.1 — Build `ShowAllAlertsRoute` (#15), Filter Sheet & Homogeneous Bulk Guard:**
   - Implement filters (`Priority`, `Category`, `Animal`, `Species`, `Date Range`, `Cost ₹0–₹5,000`, Search); enable Bulk Dismiss strictly when every selected item is `VACCINATION_DUE`.
2. **Step 43.2 — Implement Universal Boomerang Snooze & 10-Second Undo Snackbar:**
   - Implement duration sheet + retained-placenta `1h`/`3h` restriction + instant Undo restore.
3. **Step 43.3 — Build Mandatory-Reason Dismissal Modal & `DismissedAlertsArchiveRoute` (#16, `1-Yr` Restore):**
   - Render 70% opacity historical archive cards with `[Restore Alert]` recomputing priority against today immediately.
4. **Step 43.4 — Build `AlertNotificationWorker`, 3 OS Notification Channels & 3-Day Inactivity Nudge:**
   - Register channels cleanly on app startup; group digest notifications cleanly using `NotificationCompat.InboxStyle` (never abusing exact alarms); fire gentle 3-day inactivity check-in when `now - lastActiveAt > 72h` and enabled (`Settings #6`).
5. **Step 43.5 — Wire Contextual `POST_NOTIFICATIONS` Permission & Herd/Launcher Count Badges:**
   - Request runtime notification permission after first alert/onboarding only; keep bottom-nav Herd red badge and launcher icon number count live-updated via `Flow`.

### Verification Matrix
- **Unit & Robolectric Test (`AlertActionsAndNotificationsTest`):** Select 2 `VACCINATION_DUE` + 1 `CALVING_EXPECTED` -> verify `Bulk Dismiss` stays disabled; dismiss 1 `VACCINATION_DUE` -> verify `DismissedAlertArchiveEntity` `retentionUntil == now + 365d`; test `[Restore Alert]` moves item back cleanly to active feed; verify `73h` inactivity triggers digest nudge when `inactivityNudgeEnabled == true`.

---

## Phase 44 — `Firebase.ai`, Mandatory App Check & Failover Streaming Engine

- **Phase Dependency Gate:** Phase 01, Phase 08 & Phase 09 completed.
- **Resolved Conflicts:** `CF-04`, `CF-AI01` (**Firebase AI Logic `Firebase.ai` + App Check replaces Opt-In raw BYOK API key entry completely**, preserving 4-tier quota & optional 5th `AI` Tab toggle) & `CF-AI02` (`gemini-4-hydrogen` `ThinkingLevel.LOW` -> `gemini-3.5-flash-lite` `ThinkingLevel.MINIMAL` `25s/35s` failover).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement `App Check` initialization in `MainActivity.onCreate()`, lazy `Firebase.ai` model builders (`gemini-4-hydrogen` `LOW` & `gemini-3.5-flash-lite` `MINIMAL`), strict **Split-Timeout (`25_000L` -> `35_000L`) Failover Engine**, and **`Schema.obj` + `generateContentStream()`** structured JSON collector without any client-side API key configuration (`CF-AI01`).
- **Exit Gate:** `MainActivity.onCreate()` installs App Check synchronously with `.commit()` before Compose UI or ViewModels initialize; transient `429/503/Timeout` cleanly fails over from `gemini-4-hydrogen` to `gemini-3.5-flash-lite`, while `CancellationException`, `HTTP 400`, and `HTTP 403` never mis-trigger failover or get swallowed.

### Engineering & SDK Contracts
- **App Check Boot Sequence (`MainActivity.onCreate()`, `Ch 09 §5.1`):**
  ```kotlin
  // Must run BEFORE setContent {} or any ViewModel initialization
  FirebaseApp.initializeApp(this)
  if (BuildConfig.DEBUG) {
      val token = intent.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
      // Persist token synchronously using .commit() into com.google.firebase.appcheck.debug.store.<persistenceKey>
      FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
  } else {
      val siteKey = getString(resources.getIdentifier("recaptcha_site_key", "string", packageName))
      FirebaseAppCheck.getInstance().installAppCheckProviderFactory(RecaptchaAppCheckProviderFactory.getInstance(siteKey))
  }
  ```
- **Model & Streaming Contract (`GeminiAiClient`, `Ch 09 §5.2`):**
  - Primary Reasoning/Vision: `"gemini-4-hydrogen"` (`ThinkingLevel.LOW` — *never* `MINIMAL`, which throws HTTP 400). Timeout: `25_000L` ms.
  - Lightweight / Fallback: `"gemini-3.5-flash-lite"` (`ThinkingLevel.MINIMAL`). Timeout: `35_000L` ms (total bounded `<= 60s`).
  - Failover Allowlist: `TimeoutCancellationException`, `RequestTimeoutException`, `QuotaExceededException` (429), transient `ServerException` (`429/503/504`). **NEVER** fail over on `HTTP 400`, `HTTP 403` (App Check), or `CancellationException` (always rethrow `CancellationException`).
  - JSON Extraction: Always `Schema.obj(...)` (never `Schema.object`), `responseMimeType = "application/json"`, `maxOutputTokens = 4096` (`8192` batch), `generateContentStream()` collected into `StringBuilder` -> `kotlinx.serialization.json.Json.decodeFromString(...)`.

### 5 Micro-Steps
1. **Step 44.1 — Implement Mandatory `configureAppCheck(this, intent)` in `MainActivity.onCreate()`:**
   - Guard `.commit()` persistence for debug token before `setContent {}` and safe `recaptcha_site_key` resource lookup in release builds.
2. **Step 44.2 — Build Lazy `Firebase.ai` `GenerativeModel` Providers (`by lazy` — Zero BYOK Key UI `CF-AI01`):**
   - Configure `gemini-4-hydrogen` (`ThinkingLevel.LOW`) and `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) cleanly inside `GeminiAiRepository` with zero eager startup allocations and zero raw API key prompts.
3. **Step 44.3 — Implement Split-Timeout (`25s -> 35s`) Failover & Strict Exception Classifier:**
   - Wrap primary invocation in `withTimeout(25_000L)`, rethrowing `CancellationException` cleanly while failing over strictly on transient/timeout faults within `<= 60s` total budget.
4. **Step 44.4 — Implement `generateContentStream()` + `Schema.obj` Structured JSON Collector:**
   - Stream chunks cleanly without markdown stripping into `kotlinx.serialization` DTO parsers (wiring Phase 12 Cultural Names & Phase 33 Slip OCR directly).
5. **Step 44.5 — Run Static Secrets & SDK Purity Check:**
   - Verify `.env.example`, `build.gradle.kts`, and Kotlin packages contain zero `GEMINI_API_KEY`, `BuildConfig.GEMINI_API_KEY`, or deprecated `gemini-1.5` / `gemini-pro` references.

### Verification Matrix
- **Unit & Failover Test (`GeminiFailoverPolicyTest`):** Simulate `TimeoutCancellationException` on primary `gemini-4-hydrogen` -> verify fallback invokes `gemini-3.5-flash-lite` cleanly; simulate `HTTP 403` and `CancellationException` -> verify failover does NOT trigger and coroutine cancellation propagates cleanly.

---

## Phase 45 — 4-Tier Fair-Share Quota, Nightly `2 AM` Deferral, `97%` RAG & Math Guard

- **Phase Dependency Gate:** Phase 09, Phase 38, Phase 42 & Phase 44 completed.
- **Resolved Conflicts:** `Ch 09 §6–7` (Free-tier `1,500 RPD` sustainability via Token-Bucket Breaker, 4-Tier Priority Queue, `2–4 AM` Deferred Worker, `97%` RAG Compression, Pending `SyncQueue` Injection, clean separation between **Ch 03 `1h` deterministic Room financial report cache (`FINANCE_REPORT`)** and **Ch 09 `7d` AI narrative/insight cache (`ai_chat_cache`)**, and Kotlin `AiMathGuardParser`).

### High-Level Milestone & Completion Gate
- **Milestone:** Build the local Token-Bucket Circuit Breaker, 4-Tier Priority Queue (`Tier 1 300 RPD Reserved` -> `Tier 4 Best-Effort`), `DeferredAiWorker` (`02:00–04:00 AM` local + 6 AM digest), 6-Partition `50 MB` Multi-Tier AI Cache (distinct from `1h` deterministic `FINANCE_REPORT`), **`AiContextBuilder` (`97%` compression + dirty `SyncQueue` injection)**, Multi-Animal Batch Chunker (`max 10`, `5s` gap), and **`AiMathGuardParser`**.
- **Exit Gate:** Prompt payloads shrink from `~10,000` raw tokens to `~200–350` compressed tokens + dirty `SyncQueue` summary (`📱 Using latest offline data` chip); local device trips circuit breaker cleanly at `100 req/24h` without ever blocking Tier 1 Red-Cord vet routing; any hallucinated currency/liter delta from Gemini is overwritten cleanly by `AiMathGuardParser`.

### Engineering & RAG Contracts
- **4-Tier Fair-Share & Device Circuit Breaker (`Ch 09 §6.1`):**
  - Device safety valve (`DataStore ai_quota_prefs`): Soft warning at `80%` (`80` req or `400k` tokens), cooldown until midnight IST at `100` req / `500k` tokens.
  - Priority Tiers: `Tier 1` (Critical Health, `300 RPD` reserved never throttled), `Tier 2` (Breeding/EVP/OCR `<=30s`), `Tier 3` (Finance/Reports `<=2m` or Offer Overnight), `Tier 4` (Names/Help `<=5m` or `[Use Offline]`).
  - Wait UX: `<10s` spinner; `10–60s` `"Generating..."`; `>60s` offers `[Wait] / [Process Overnight] / [Use Offline Answer]`.
- **Two-Layer Finance Caching Separation (`03 §4.3` vs `09 §6.3`):**
  - `FINANCE_REPORT` (`1h` TTL, `QueryCache`): Holds exact deterministic Kotlin `COP/L`, `P&L`, and `Break-Even` numbers, invalidated immediately on any transaction write.
  - `ai_chat_cache` (`7d` TTL for Finance narratives): Holds natural-language Gemini commentary generated from pre-computed sanitized summaries, invalidated on underlying metric shifts.
- **`AiContextBuilder` (`97%` Compression + Pending Sync Injection, `Ch 09 §7.1`):**
  - Prepends `<= 200` tokens from `sync_queue WHERE status != 'SYNCED'` (`"RECENT LOCAL CHANGES: Ganga marked SOLD 2h ago"`) triggering UI chip `📱 Using latest offline data`.
  - Summarizes 30d herd/milk/heats/withdrawals into `~200–350` tokens (never raw ledger dumps). Batch cap: `10` animals/req (`<= 8,000` input tokens, `5s` inter-chunk delay).
- **`AiMathGuardParser` (`Ch 09 §7.2`):** Scans generated text for rupee/liter/% numbers against pre-computed Kotlin DTOs; flags `AI_MATH_ERROR_CORRECTED` and patches mismatches cleanly.

### 5 Micro-Steps
1. **Step 45.1 — Implement Token-Bucket Device Circuit Breaker (`ai_quota_prefs`):**
   - Track daily request & token counts with midnight IST rollover; emit `80%` soft toast and cooldown lock without blocking Tier 1 local Red-Cord triage.
2. **Step 45.2 — Build Shared 4-Tier Priority Dispatcher & Wait-Time UX Controls:**
   - Schedule concurrent coroutines cleanly across Priority Tiers 1–4 with cancellation & `[Process Overnight]` escape hatches above `60s`.
3. **Step 45.3 — Build `DeferredAiWorker` (`02:00–04:00 AM` Local) & 6 AM Completion Digest:**
   - Drain `deferred_ai_requests` table under `NetworkType.CONNECTED + BatteryNotLow`; cache into `query_cache` (`ai_chat_cache`) and fire `channel_ai_overnight` notification + `"NEW"` Insights badge.
4. **Step 45.4 — Implement 6-Partition AI Cache (`50 MB` Cap), `AiContextBuilder` (`97%` RAG) & Batch Chunker:**
   - Enforce tiered TTLs (`EVP Never`, `Names 30d`, `Breeding 14d`, `Health 72h`, `AI Finance Narrative 7d` vs `Deterministic Calc 1h`, `FTS5 5m`) + dirty `SyncQueue` injection + 10-animal chunking (`5s` pause).
5. **Step 45.5 — Implement `AiMathGuardParser` Regex/DTO Verifier:**
   - Assert every LLM prompt injects `"ALL numeric calculations are pre-computed and authoritative"`; reconcile mismatches against Kotlin DTOs before display.

### Verification Matrix
- **Unit & Compression Test (`RagAndMathGuardTest`):** Serialize a 5-year farm (2,000 production rows, 1 pending offline sale in `sync_queue`) -> verify `AiContextBuilder` outputs `< 400` tokens containing the pending sale summary; pass a mocked LLM response inflating profit `"₹12,000 -> ₹95,000"` through `AiMathGuardParser` -> verify patched back to `"₹12,000"` and `AI_MATH_ERROR_CORRECTED` logged.

---

## Phase 46 — Medical Liability Firewall, Multimodal `AiChatRoute`, History & Offline Voice/EVP

- **Phase Dependency Gate:** Phase 28, Phase 44 & Phase 45 completed.
- **Resolved Conflicts:** `CF-AI01` (Optional Bottom Tab 5 toggle `showAiBottomTab`), `CF-AI04` (**Native Android `SpeechRecognizer` + `TextToSpeech`** probing `gu-IN`/`hi-IN` offline packs instead of broken web Speech API; Honest Offline Voice modal).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the **6-Layer Medical Liability & Vet Firewall** (`ai_health_audit_logs`), Multimodal **`AiChatRoute`** (#10, `ai_voice_mic_btn`, `ai_send_btn`) + **`AiHistoryAndSavedRoute`** (#64, `20`-thread retention `30/60/90d/Never`, Bookmarks, WhatsApp PDF/Text share) supporting all **12 AI Use Cases** with native `gu`/`hi`/`en` prompting, **`SpeechRecognizer` / `TextToSpeech` Offline Probe**, and Offline Fallbacks (**20-Condition Health Decision Tree + 30 Bundled Offline FAQs + Offline Breeding & Finance Calculators + EVP Search + Queued Chat**).
- **Exit Gate:** Red-Cord phrases (`"downer"`, `"આફરો"`, `"खड़ी नहीं हो रही"`, `"temp > 104"`) abort cloud AI immediately `< 5ms` offline and open `[ 📞 CALL VET ]`; unapproved AI diagnoses (`"no need for vet"`, `"give 50 mg"`) are intercepted cleanly; `AiHistoryAndSavedRoute` manages bookmarked advice & pruning cleanly; missing `gu-IN` offline packs trigger the Honest Offline Voice sheet + 30 FAQs + deterministic calculators cleanly.

### Engineering & Safety Contracts
- **6-Layer Medical Liability Firewall (`Ch 09 §8`):**
  1. *Pre-Network Red-Cord Triage:* Exact trilingual emergency scan (`not standing`, `downer`, `severe bleeding`, `bloat`, `seizure`, `temp > 104`, `બેભાન`, `આફરો`, `खड़ी नहीं हो रही`) aborts AI -> Red Emergency Card + `Intent.ACTION_DIAL` Vet + First-Aid.
  2. *System Prompt Guardrail:* Never diagnose definitively, never prescribe `mg`/`ml` drug dosages.
  3. *First-Time Health AI Consent Modal:* Non-bypassable `ai_disclaimer_accepted` + timestamp.
  4. *Persistent Amber Disclaimer Banner* pinned cleanly on every health card.
  5. *Pre-Display Output Interception Filter:* Blocks localized equivalents of `"diagnosed with"`, `"definitely has"`, `"no need for vet"`, `"give [X] mg"` -> replaces cleanly with safe Vet Referral card.
  6. *2-Year Immutable Audit Log:* Persists `AiHealthAuditLogEntity` (`retention = 2 yrs`).
- **Multimodal `AiChatRoute` (#10), `AiHistoryAndSavedRoute` (#64) & 12 AI Use Cases (`Ch 09 §9`):**
  - Supports: 1. Symptom Photo Triage (`<=120 KB`), 2. Breeding Opt, 3. Finance Narrative (`Phase 41 Sanitizer` required), 4. EVP Finder, 5. Herd Compare Tables (Vico), 6. Seasonal Watchdog, 7. Voice Form Slot Extraction (`Schema.obj`), 8. Cultural Names, 9. Report Summaries, 10. Drop Anomaly Explainers, 11. ICAR Benchmarks, 12. Contextual Coach.
  - Dock: `64.dp` Mic button (Blue Idle -> Pulsing Red Listening -> Spinner), 4-line box, Attachment sheet (`Photo`, `Picker`, `QR`), Send (`ai_send_btn`).
  - `AiHistoryAndSavedRoute` (#64): Stores last `20` threads with configurable auto-prune (`30/60/90d/Never`), starred Bookmarks, search, and **WhatsApp PDF / Formatted Text Share (`Intent.ACTION_SEND`)**.
  - **Offline Deterministic Helpers:** Offline **20-Condition Health Decision Tree**, **`30` Bundled Searchable Offline FAQs (`gu`/`hi`/`en`)**, Offline **Breeding (ECD/Dry/Window)** & **Finance (EMI/Ration/Profit)** calculators, EVP Search, and Queued Chat (`[Queue Question for Online Reply]`).

### 5 Micro-Steps
1. **Step 46.1 — Build Pre-Network Trilingual Red-Cord Emergency Scanner & Vet Dialer:**
   - Run instant keyword/clinical triage prior to any network queue; render non-dismissible Vet Call card cleanly offline.
2. **Step 46.2 — Enforce Consent Modal, Output Interception Filter & 2-Year `AiHealthAuditLog` Writer:**
   - Scan every completed Gemini health stream prior to Compose emission; persist query, response, disclaimer flag, and model used for 2 years.
3. **Step 46.3 — Build `AiChatRoute` (#10), `AiHistoryAndSavedRoute` (#64) & All 12 AI Use Case Routers:**
   - Pass active screen/animal context (`"Viewing Ganga (GJ-101)"`); build **`AiHistoryAndSavedRoute` (#64)** preserving last `20` local threads (`30/60/90d/Never` prune), Bookmarks, and WhatsApp PDF/Text sharing.
4. **Step 46.4 — Wire Native `gu`/`hi`/`en` Prompting, Bilingual Toggle & `[Report Translation Issue]`:**
   - Inject natural rural livestock instructions per active locale without Google Translate APIs.
5. **Step 46.5 — Implement `SpeechRecognizer`/`TextToSpeech` Probe, 20-Condition Tree, 30 FAQs & Offline Calculators:**
   - Query `RecognizerIntent.EXTRA_PREFER_OFFLINE` & installed voice models; show **Honest Offline Voice UX** modal (`[Type Instead]`, `[Download Offline Language]`, `[Save Draft]`) if missing, alongside the **20-Condition Health Tree**, **`30` Bundled Offline FAQs**, **Offline Breeding & Finance Deterministic Calculators**, and `[Queue Question for Online Reply]`.

### Verification Matrix
- **Unit & Safety Firewall Test (`MedicalFirewallAndVoiceTest`):**
  - Input `"મારી ગાય આફરો થયો છે અને ઊભી નથી થતી"` -> verify cloud AI receives `0` calls and Red-Cord Emergency screen renders immediately.
  - Pass mocked AI output `"You can give 50 mg Enrofloxacin and no need for vet"` through `MedicalOutputFilter` -> assert output is suppressed cleanly and Vet Referral replaces it + logged to `ai_health_audit_logs`.
  - Verify offline mode surfaces all `30` FAQs & deterministic Breeding/Finance calculators without requiring network.
