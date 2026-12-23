# Volume 01 — Phases 01 to 05: Foundation, Adaptive Tri-Mode Theme, Localization & Navigation Shell

**Phase Coverage:** Phases `01` – `05` (`25` Micro-Steps)  
**Primary Spec Sources:** `docs/android_spec/README.md §2`, `00_corpus_audit §3` (`CF-01`, `CF-05`, `CF-09`, `CF-14`, `CF-16`, `CF-17`), `01_executive_prd §1–3,§6`, `02_field_first_design_system_and_ux.md`, `10_validation_security_qa_and_build_roadmap.md §3,§6–7`  
**Target Outcome:** A compiled, branded Native Android shell (`Dairy Sathi`) with custom adaptive launcher icon & Android 12+ SplashScreen, bundled Gujarati/Devanagari/Roboto/Roboto Mono fonts, Tri-Mode Field-First Material 3 Theme (`Sunlight`, `OLED Red Night Vision`, `Standard Indoor`), strictly LTR lock, runtime i18n, 70 `@Serializable` routes, `UI-FEEDBACK-TOAST` 5-archetype system, 5 canonical empty states, `PullToRefreshBox`, adaptive `NavigationBar`/`NavigationRail`, `64.dp` Orange FAB (`1000ms` long-press), onboarding wizard, 12-tile Quick Grid, `FilterBottomSheetRoute` (#62), and `GlobalSearchOverlayRoute` (#61).

---

## Phase 01 — Project Identity, Gradle Configuration & Custom Adaptive App Icon

- **Phase Dependency Gate:** Fresh Android Gradle Kotlin DSL template (`minSdk 24`, `targetSdk 37`, `compileSdk 37`, AGP `9.1.1`, Kotlin `2.4.21`).
- **Resolved Conflicts:** `CF-01` (100% Native Android), `CF-05` (Manual `AppContainer` constructor DI), `CF-14` (`AAB` + `WorkManager`, `<=30` char title), `CF-17` (`<=25 MB` APK / `<=250 MB` RAM budget).

### High-Level Milestone & Completion Gate
- **Milestone:** Lock app identity, Firebase provisioning config verification (`docs/android_spec/README.md §2`), dependencies, permissions posture, launcher shortcuts, and custom emerald/ivory adaptive app icon before writing feature code.
- **Exit Gate:** `metadata.json`, `strings.xml`, and `settings.gradle.kts` match `"Dairy Sathi"`; `firebase_applet_config.xml` & `google-services.json` match real provisioned project ID + named DB; unused template libraries are trimmed; custom adaptive icon + 5 density `.png` / `_round.png` files replace default `.webp` assets; `compile_applet` passes cleanly.

### Engineering & Resource Contracts
- **App Identity Contract:**
  - `metadata.json` `"name"`: `"Dairy Sathi"` (preserve `"MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API"` inside `"majorCapabilities"`).
  - `app/src/main/res/values/strings.xml` `app_name`: `"Dairy Sathi"` (11 chars; Play-compliant: zero emojis, ALL CAPS, or promotional terms).
  - `settings.gradle.kts`: `rootProject.name = "Dairy Sathi"`.
  - `app/build.gradle.kts`: `namespace = "com.example"` unchanged; `applicationId = "com.aistudio.dairyfarm.kpxmvr"` (immutable once set).
- **Pre-Code Firebase Provisioning Contract (`docs/android_spec/README.md §2 #2`):**
  - Confirm `requestedProducts = ["firestore", "ai_logic"]` is provisioned with zero mock `"remixed-project-id"` placeholders in `google-services.json`.
  - Confirm named Firestore database ID (`R.string.firestore_database_id` in `firebase_applet_config.xml`) resolves to `ai-studio-android-dairyfar-5c42eac5-ad23-4e3e-bf6d-9adb9a3882c0`.
- **Validated Version Catalog Baseline (`gradle/libs.versions.toml`):**
  - Core: `androidx-core-ktx`, `androidx-core-splashscreen`, `androidx-lifecycle-runtime-ktx`, `androidx-lifecycle-viewmodel-compose`, `androidx-activity-compose`, `androidx-navigation-compose`, `kotlinx-serialization-json`.
  - UI & Charts: Material 3 (`material-icons-extended`), `coil-compose`, `vico` (Compose charting), `androidx-window` (`WindowSizeClass`), `androidx-profileinstaller`.
  - Persistence & Sync: `room-runtime`, `room-ktx`, `room-compiler` (KSP), `room-paging`, `androidx-datastore-preferences`, `androidx-work-runtime-ktx`, `androidx-paging-compose`.
  - Auth, Firebase & AI: `firebase-bom` (`35.1.0`), `firebase-firestore`, `firebase-auth`, `firebase-ai`, `firebase-appcheck-playintegrity` / `appcheck-debug`, `androidx-credentials`, `play-services-auth`, `googleid`.
  - Capture & Docs: `camera-camera2`, `camera-lifecycle`, `camera-view`, `mlkit-barcode-scanning`, `com.tom-roush:pdfbox-android` (Apache 2.0), `google-api-services-drive` (optional BYOS).
  - Test: `junit`, `robolectric` (`4.16.1`), `androidx-compose-ui-test-junit4`, `kotlinx-coroutines-test`.
- **Forbidden Declarations:** Zero `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `MANAGE_EXTERNAL_STORAGE`, `ui-text-google-fonts`, `sqlcipher`, `local.properties`, or `BuildConfig.GEMINI_API_KEY`.

### 5 Micro-Steps
1. **Step 1.1 — Synchronize Platform Identity, Firebase Config Check & Toolchain:**
   - Update `metadata.json` (`name`, `description`), `res/values/strings.xml` (`app_name = "Dairy Sathi"`), and `settings.gradle.kts` (`rootProject.name = "Dairy Sathi"`).
   - Verify `namespace = "com.example"` remains intact, `applicationId` is locked, `google-services.json` + `firebase_applet_config.xml` contain valid provisioned credentials, and `debug.keystore` / `signingConfigs` stay untouched.
2. **Step 1.2 — Curate Version Catalog (`libs.versions.toml`) & Trim Unused Dependencies:**
   - Add KSP plugin aligned strictly to the existing Kotlin version (`2.4.21`), plus Room, Navigation Compose, SplashScreen API, Kotlinx Serialization, DataStore, WorkManager, CameraX, ML Kit Barcode, PDFBox-Android, Vico, Coil, Credential Manager, WindowSizeClass, ProfileInstaller, and Firebase BOM libraries (`runtime firebase-ai` wrapped cleanly in Phase 44).
   - Comment out or remove unused template dependencies to stay comfortably under the `25 MB` APK ceiling (`CF-17`).
3. **Step 1.3 — Configure `AndroidManifest.xml` Least-Privilege Permissions & Strictly LTR Lock:**
   - Set `android:supportsRtl="false"` explicitly on `<application>` (`02 §5.1`, `01 §3.2`).
   - Declare only normal install-time permissions (`INTERNET`, `ACCESS_NETWORK_STATE`, `VIBRATE`) plus contextual runtime permissions (`CAMERA` for QR/Receipt capture, `RECORD_AUDIO` for Voice Assist, `POST_NOTIFICATIONS` for API 33+ alert digests, `USE_BIOMETRIC`). Do **not** declare any storage/media read permissions.
   - Configure `FileProvider` inside `<application>` scoped exclusively to `filesDir/backups/` and `cacheDir/exports/` for SAF and WhatsApp `Intent.ACTION_SEND` sharing.
4. **Step 1.4 — Generate Custom Adaptive Launcher Icon & Android 12+ SplashScreen (`app-icon-generation` Workflow):**
   - Generate a bold high-contrast foreground dairy emblem (`dairy_sathi_icon_foreground.png` styled sunlit cream cow/buffalo silhouette + emerald/amber shield accent on solid `#1B5E20` hex background) cleaning up temporary generator artifacts per naming hygiene (`"dairy_sathi"`).
   - Configure `res/drawable/ic_launcher_foreground.xml` (`<layer-list>` centering within `66dp` safe zone), solid `#1B5E20` `ic_launcher_background.xml`, `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`, and `Theme.DairySathi.Starting` (`windowSplashScreenAnimatedIcon`, `windowSplashScreenBackground = #1B5E20`).
   - Use ImageMagick `convert` to generate true PNG `ic_launcher.png` and circular-masked RGBA `ic_launcher_round.png` across `mdpi` (`48px`), `hdpi` (`72px`), `xhdpi` (`96px`), `xxhdpi` (`144px`), and `xxxhdpi` (`192px`), deleting all default `.webp` launcher icons.
5. **Step 1.5 — Register Static App Launcher Shortcuts (`res/xml/shortcuts.xml`):**
   - Define 4 Android 7.1+ quick-launch intents linked to `dairysathi://` deep links (`Record Milk`, `Add Transaction`, `Log Heat / Breeding`, `Search Farm`).
   - Bind `<meta-data android:name="android.app.shortcuts" android:resource="@xml/shortcuts" />` onto `MainActivity` inside `AndroidManifest.xml`.

### Verification Matrix
- **Build Check:** `compile_applet` succeeds after Gradle sync & resource merge with zero AAPT2 duplicate icon conflicts.
- **Manifest Lint Check:** Inspect merged manifest confirming `supportsRtl="false"`, zero `READ_MEDIA_IMAGES`/`READ_EXTERNAL_STORAGE`, valid `SplashScreen` theme, and valid `shortcuts.xml` schema.

---

## Phase 02 — Bundled Typography (`font-util`) & Tri-Mode Field-First Material 3 Theme

- **Phase Dependency Gate:** Phase 01 completed.
- **Resolved Conflicts:** `CF-09` (True OLED Red Night Vision `#000000/#FF3B30`), `CF-16` (Suppress Dynamic Color in Sunlight/Night; pair `#1D4ED8` Brand Blue with `#EA580C` Orange FAB + Adaptive Finance Chrome).

### High-Level Milestone & Completion Gate
- **Milestone:** Build the offline-guaranteed trilingual typography system and adaptive Tri-Mode Material 3 Theme Engine (`Sunlight`, `OLED Red Night Vision`, `Standard Indoor`) with `CompositionLocal` design tokens.
- **Exit Gate:** All `.ttf` assets live locally under `res/font/`; every color token meets WCAG AAA `>= 7:1` contrast in Sunlight Mode and pure red-spectrum emission in Night Vision Mode; tactile `Dimens` & `Haptic` utilities compile cleanly.

### Engineering & UI Contracts
- **Static Local Typography (`ui/theme/Type.kt`):**
  - Bundled families via `font-util`: `"Inter"`, `"Noto Sans Gujarati"`, `"Noto Sans Devanagari"`, `"Roboto Mono"`.
  - Custom composite `FontFamily` chaining Latin `Inter` with Gujarati and Devanagari fallback weights so mixed strings (`"Kapas કપાસ 1400"`) render without tofu (`□`) or clipped *matras*.
  - `TabularMonoTypography`: `Roboto Mono` (`Medium`/`Bold`) with `fontFeatureSettings = "tnum"` applied to every ear tag, ₹ currency, liter count, % metric, and `DD/MM/YYYY` timestamp.
  - Type scale matches `02 §3.2`: `displayLarge` (`36sp/42sp`), `headlineLarge` (`24sp/32sp`), `headlineSmall` (`20sp/28sp`), `titleMedium` (`18sp/26sp`), `bodyLarge` (`16sp/24sp`), `bodyMedium` (`14sp/21sp`), `labelSmall` (`12sp/16sp`).
- **`DairyExtendedColors` (`CompositionLocalProvider(LocalDairyColors provides ...)`):**
  - `actionPrimary`: `#EA580C` (Sunlight) / `#FF3B30` (Night) / `#F97316` (Standard)
  - `warningUrgent`: `#EA580C` / badge `#FFEDD5`
  - `warningUpcoming`: `#A16207` text on `#FEF08A` / `#FDE047` chip (`#111827` text) for 7:1 outdoor legibility
  - `success`: `#15803D` (Sun) / `#16A34A` (Std) / `#B91C1C` (Night muted-safe)
  - `borderStroke`: `2.dp` `#111827` (Sun), `1.5.dp` `#7F1D1D` (Night), `1.dp` `#E5E7EB` (Std)
  - `useFlatElevation`: `Boolean` (`true` in Sunlight/Night -> `0.dp` shadow; `false` in Indoor).
- **Finance Module Chrome (`TransactionChromeTheme`):** Wraps financial screens with dynamic top accent & `4.dp` active tab bar tint (`EXPENSE = #DC2626`, `INCOME = #16A34A`, `DEBT_LOAN = #D97706`).

### 5 Micro-Steps
1. **Step 2.1 — Install Static Local Font Files via `font-util`:**
   - Execute a single command: `font-util install "Inter" "Noto Sans Gujarati" "Noto Sans Devanagari" "Roboto Mono" --target app/src/main/res/font`.
   - Build `DairyFontFamilies` in `Type.kt` referencing `R.font.*` exclusively.
2. **Step 2.2 — Define M3 Type Scale & `200%` Font-Scale Guardrails:**
   - Implement `AppTypography` with `lineHeight >= 1.45x` on body/title roles to prevent Devanagari/Gujarati conjunct overlap.
   - Provide helper `Text` wrappers/modifiers enforcing fluid height (`Modifier.defaultMinSize(minHeight = ...)` instead of fixed `.height(...)`) and `maxLines = Int.MAX_VALUE` on ear tags & action labels.
3. **Step 2.3 — Build Tri-Mode `Color.kt` & Time-of-Day Theme Scheduler:**
   - Define `SunlightColorScheme` (`#FFFFFF` bg, `#F9FAFB` surfaceVariant, `#111827` onBackground, `#1D4ED8` primary, `#DC2626` error), `NightVisionRedColorScheme` (`#000000` bg, `#0D0202` surface, `#FF3B30` primary/onSurface — zero non-red light), and `StandardIndoorLight/DarkColorScheme`.
   - Implement `ThemeModeResolver` (`SUNLIGHT`, `NIGHT_VISION`, `STANDARD`, `AUTO_SCHEDULE`): `04:00–05:59` -> `NIGHT_VISION`, `06:00–19:59` -> `SUNLIGHT`, `20:00–03:59` -> `STANDARD`. Suppress `dynamicLightColorScheme` in Sunlight & Night Vision (`CF-16`).
4. **Step 2.4 — Implement `Shape.kt`, `Dimens.kt` & Gloved-Hand Layout Tokens:**
   - Define `AppShapes` (`4.dp` badges, `8.dp` inputs/buttons, `12.dp` cards/dialogs, `16.dp` bottom-sheet top corners & FAB).
   - Define `DairyDimens`: `TouchTargetMin = 48.dp`, `FieldButtonHeight = 60.dp`, `PrimaryCtaHeight = 64.dp`, `ListRowMinHeight = 72.dp`, `SheetOptionHeight = 56.dp`, `ButtonBufferGap = 16.dp`, `ScreenHorizontalMargin = 16.dp`.
5. **Step 2.5 — Implement `FieldCard` / `FieldButton` Primitives & Haptic Controller:**
   - Build reusable `FieldSurfaceCard` automatically switching between `0.dp + 2.dp Solid Border` (Sunlight/Night) and tonal elevation (Indoor).
   - Implement `DairyHaptics` utility mapping `LightTick` (digit/row tap), `DoubleConfirm` (`50ms` QR lock / save commit), and `HardBlockPulse` (`HapticFeedbackType.LongPress` for Cat-A stops & 1000ms FAB hold), respecting OS Reduce Motion (`AnimatorDurationScale == 0`).

### Verification Matrix
- **Unit Test (`ThemeContrastAndScheduleTest`):** Verify `04:30` resolves to `NIGHT_VISION`, `13:00` resolves to `SUNLIGHT`, `21:30` resolves to `STANDARD`, and WCAG contrast ratios pass `>= 7.0` on all primary/text Sunlight pairs.
- **Robolectric UI Test (`@Config(sdk = [36])`):** Render `FieldButton` at `fontScale = 2.0f` and assert bounds `>= 60.dp` height with zero text clipping exceptions.

---

## Phase 03 — Trilingual Localization, Indian Formatting, DataStore & Clock Normalizer

- **Phase Dependency Gate:** Phase 02 completed.
- **Resolved Conflicts:** `01 §3` & `02 §5.1` (Strictly LTR layout; `gu`/`hi`/`en` native agricultural vocabulary; zero Western million/billion commas).

### High-Level Milestone & Completion Gate
- **Milestone:** Wire native Gujarati (`values-gu/`), Hindi (`values-hi/`), and English (`values/`) localization, deterministic Indian formatters, `UserPreferences` DataStore persistence, and rolling 5-sample server clock offset normalization.
- **Exit Gate:** Language flips live without losing in-progress screen state; amounts always format in Lakhs/Crores; timestamps calibrate cleanly across offline clock drift.

### Engineering & Data Contracts
- **Supported Locale Codes:** `"gu"` (Default), `"hi"`, `"en"`.
  - Switcher invokes `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(langCode))` and mirrors preference into `UserPreferences` + `FarmerEntity.preferredLanguage`.
  - Strict string resource ID convention (`snake_case` prefixes: `nav_*`, `herd_*`, `breed_*`, `health_*`, `milk_*`, `fin_*`, `ins_*`, `ai_*`, `err_cat_a_*`, `err_cat_b_*`).
- **`IndianFormatters` (`domain/util/IndianFormatters.kt`):**
  - `formatInr(amount: BigDecimal, masked: Boolean = false): String` -> `"₹1,23,456.00"` or `"₹ ****"` when header privacy mask is active.
  - `formatDate(epochMs: Long): String` -> strictly `"DD/MM/YYYY"` (`DateTimeFormatter.ofPattern("dd/MM/yyyy")`).
  - `formatTime12h(epochMs: Long): String` -> strictly `"hh:mm a"` (`05:30 AM`).
  - `formatLiters(liters: Double): String` -> `"12.5 L"` (`DecimalFormat("#,##0.#")` in Indian grouping).
- **`ClockOffsetNormalizer` (`domain/time/ClockOffsetNormalizer.kt`):**
  - Stores rolling deque of last 5 `timeOffsetMs = serverUtcMs - deviceUtcMs` inside `PreferencesDataStore`.
  - Exposes `serverNormalizedNow(): Long = System.currentTimeMillis() + avgOffsetMs` and `timestampConfidence(): TimestampConfidence`.
  - Emits `clockDriftWarningFlow: StateFlow<Long?>` whenever `|serverTime - deviceTime| > 3_600_000L` (`> 1 hour`).
- **`UserPreferencesRepository` (Jetpack `Preferences DataStore`):** Persists theme mode, language, privacy mask state, onboarding progress, notification toggle, AI tab flag, milk entry default method, home-milk per-shift default (`2.0L`), FAB handedness (`RIGHT`/`LEFT`), and `lastActiveAt` (for 90-day inactivity check).

### 5 Micro-Steps
1. **Step 3.1 — Create Multilingual Resource Trees (`values/`, `values-gu/`, `values-hi/`):**
   - Author comprehensive agricultural dictionaries using natural vernacular terminology (*વેતર*, *ગાભણ*, *વિયાણ*, *કપાસિયા ખોળ*, *ઉધાર*, *મંડળી*).
   - Validate zero untranslated fallback crashes via strict Android resource completeness (`gu -> hi -> en`).
2. **Step 3.2 — Implement Live Locale Switching & `UserPreferences` DataStore:**
   - Build `UserPreferencesKeys` + `UserPreferencesRepository` exposing `Flow<UserPreferencesState>`.
   - Wire `LocaleSwitcher` to update both `AppCompatDelegate` and DataStore atomically.
3. **Step 3.3 — Build `IndianFormatters` & `DisplayManager` Rotation Safe Wrapper:**
   - Implement Indian Lakh/Crore currency formatter with custom integer grouping (avoiding JVM locale bugs on older API 24–26 devices) and privacy-mask toggle.
   - Implement `Context.currentDisplayRotation(): Int` strictly using `context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0` for downstream CameraX/sensor orientation safety.
4. **Step 3.4 — Build `ClockOffsetNormalizer` & Drift Banner Trigger:**
   - Persist last 5 HTTP/Firestore server handshake deltas cleanly in DataStore.
   - Compute `TimestampConfidence` (`VERIFIED_NTP`, `ESTIMATED_OFFSET`, `CLOCK_DRIFT_WARNING`) and expose banner trigger when drift exceeds 1 hour.
5. **Step 3.5 — Wire App-Launch Session & 90-Day Inactivity Tracker:**
   - Track `lastActiveAt` on `ON_RESUME` / foreground events.
   - Compute `requiresInactivityReauth = (now - lastActiveAt) > 90.days` (keeping all local Room data unlocked offline if `<= 90d`).

### Verification Matrix
- **Unit Test (`IndianFormattersTest`):** Assert `123456.75` formats as `"₹1,23,456.75"`, `10000000` formats as `"₹1,00,00,000.00"`, privacy mode emits `"₹ ****"`, and `ClockOffsetNormalizer` averages rolling 5 offsets and flags `> 3600_000L` drift.

---

## Phase 04 — Single-Activity Shell, 70 `@Serializable` Routes & Adaptive System Chrome

- **Phase Dependency Gate:** Phase 03 completed.
- **Resolved Conflicts:** `CF-AI01` (Default 4-tab Bottom Nav + TopBar `✨`, optional 5th `AI` Tab hides Home `✨` to avoid duplication), `02 §5.1` (Breadcrumbs below TopAppBar, strictly LTR), `02 §5.2–6.3` (8 Accordion Drawer structure, `UI-FEEDBACK-TOAST` 5-archetype system, 5 Canonical Empty States, `PullToRefreshBox`).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the complete type-safe Navigation Compose graph covering all **70 destinations**, the Single-Activity Edge-to-Edge `Scaffold`, adaptive `NavigationBar`/`NavigationRail`, `64.dp` Orange Context-Aware FAB (`1000ms` long-press override), 8-accordion `ModalNavigationDrawer`, Breadcrumb strip, `UI-FEEDBACK-TOAST` 5-archetype host, 5 Canonical Empty States + `[Tap to Reload]` card error boundaries, `PullToRefreshBox`, and Global Crash Recovery Boundary.
- **Exit Gate:** All 70 `@Serializable` routes resolve with `BackHandler` safety; Phone (`360dp`) renders Bottom Nav while Tablet (`>=600dp`) switches cleanly to `NavigationRail` + List-Detail panes; Offline actions display neutral gray confirmation pills (never red errors); uncaught errors route to Crash Recovery SAF Export.

### Engineering & Route Contracts
- **70 `@Serializable` Route Keys (`ui/navigation/DairyRoutes.kt`):**
  - *Onboarding (1–4):* `OnboardingWelcomeRoute`, `OnboardingAuthRoute`, `OnboardingFarmProfileRoute`, `OnboardingDataSetupRoute`.
  - *Primary Shell (5–10):* `DashboardRoute`, `AnimalsListRoute(filterGroup?, initialPreset?)`, `AnimalProfileRoute(animalId)`, `MilkRecordsListRoute`, `FinanceDashboardRoute`, `AiChatRoute(contextRoute?, animalId?, prefillPrompt?)`.
  - *Herd (11–14):* `AddEditAnimalRoute(animalId?, prefillNameOrTag?, fromPreset?)`, `AnimalStatusChangeRoute(animalId)`, `CustomGroupsRoute`, `AnimalLineageTreeRoute(animalId)`.
  - *Monitoring (15–18):* `ShowAllAlertsRoute`, `DismissedAlertsArchiveRoute`, `ShowAllActivitiesRoute(animalId?)`, `ConflictCourtroomRoute`.
  - *Breeding & Transition & PLM (19–30):* `HeatListRoute`, `AiRecordsListRoute`, `PregnancyListRoute`, `CalvingListRoute`, `HeatFormRoute`, `AiServiceFormRoute`, `PdTestFormRoute`, `CalvingFormRoute`, `EventsCalendarRoute`, `CloseUpWatchlistRoute`, `PregnancyLossFormRoute(animalId?, aiId?)`, `PregnancyLossDetailRoute(lossId)`.
  - *Health & Biosecurity (31–43):* `VaccinationListRoute`, `DewormingListRoute`, `DehorningListRoute`, `HealthTreatmentListRoute`, `VaccinationFormRoute`, `BatchHealthCampRoute`, `DewormingFormRoute`, `DehorningFormRoute`, `HealthTreatmentFormRoute`, `MedicineInventoryRoute`, `QuarantineListRoute`, `BreedingHistoryRoute(animalId)`, `HealthHistoryRoute(animalId)`.
  - *Milk & Finance & Feed (44–52):* `BiMonthlyMilkFormRoute(recordId?, method?)`, `IndividualMilkBatchFormRoute`, `MilkPdfImportReviewRoute(batchId?)`, `AllTransactionsRoute`, `AddEditTransactionRoute(txId?, defaultType?, prefillCatId?, animalId?)`, `SelectCategoryRoute(type)`, `CategoryManagementRoute`, `DebtsUdharRoute`, `FeedStockRationsRoute`.
  - *Insurance & Reports (53–60):* `InsurancePoliciesRoute`, `InsurancePolicyFormRoute(policyId?, animalId?)`, `PolicyDetailRoute(policyId)`, `InsuranceClaimFormRoute(policyId?, claimId?)`, `ClaimDetailRoute(claimId)`, `ReportsHubRoute`, `FinancialReportViewerRoute(reportType)`, `OperationalReportViewerRoute(reportType)`.
  - *Search, Knowledge & Settings (61–70):* `GlobalSearchOverlayRoute`, `FilterBottomSheetRoute`, `EvpKnowledgeBaseRoute`, `AiHistoryAndSavedRoute`, `SettingsHubRoute`, `FarmProfileSettingsRoute`, `AlertPreferencesRoute`, `QuickActionsCustomizeRoute`, `BackupAndDriveRoute`, `DataHealthRapidFixRoute` (plus sub-routes for Settings 18 categories).
- **8 Accordion Drawer Categories (`02 §5.2`):**
  1. `Farm Home` -> `DashboardRoute`, `ShowAllAlertsRoute`, `ShowAllActivitiesRoute`
  2. `Herd` -> `AnimalsListRoute`, `CustomGroupsRoute`, `ArchivedHerd`
  3. `Breeding` -> `HeatListRoute`, `AiRecordsListRoute`, `PregnancyListRoute`, `CalvingListRoute`, `EventsCalendarRoute`, `CloseUpWatchlistRoute`
  4. `Health` -> `VaccinationListRoute`, `DewormingListRoute`, `DehorningListRoute`, `HealthTreatmentListRoute`, `MedicineInventoryRoute`, `QuarantineListRoute`, `EvpKnowledgeBaseRoute`
  5. `Milk` -> `MilkRecordsListRoute`, `BiMonthlyMilkFormRoute`, `IndividualMilkBatchFormRoute`
  6. `Finance & Insurance` -> `FinanceDashboardRoute`, `AllTransactionsRoute`, `DebtsUdharRoute`, `FeedStockRationsRoute`, `InsurancePoliciesRoute`
  7. `Reports` -> `ReportsHubRoute`, `FinancialReportViewerRoute`, `OperationalReportViewerRoute`
  8. `AI & Settings` -> `AiChatRoute`, `AiHistoryAndSavedRoute`, `SettingsHubRoute`, `BackupAndDriveRoute`, `DataHealthRapidFixRoute`
  - *Sticky Footer:* `"Dairy Sathi • Schema v4.3.0"`, `[About / Terms / Privacy]`, `[Sign Out]` (when signed in).
- **`UI-FEEDBACK-TOAST` 5-Archetype Host (`02 §6.2`):**
  1. `Success Toast` (`3s` auto-dismiss, emerald pill or `#1A0000` in Night Vision).
  2. `Rich Data Toast` (`4s` with inline KPI/price metric).
  3. `Offline Action Toast` (`3s` **Neutral Gray `#374151`** — `"Saved on Phone — Syncs later"`, **never alarming Red**).
  4. `Single Undo Snackbar` (`5s` countdown + `[UNDO]` button).
  5. `BatchRollbackSnapshot Snackbar` (`10s` countdown for multi-row operations).
- **5 Canonical Empty States & Isolated Error Boundary (`02 §6.3`):**
  1. `No Animals`: Calf illustration + pulsing `#EA580C` `[+ Add First Animal]` CTA.
  2. `No Active Alerts`: `"🎉 All Clear — Herd is Healthy"`.
  3. `No Search Results`: Crossed magnifying glass + `[Clear Filters]`.
  4. `Finance < 5 Records`: `"Add 5 records to unlock charts"` progress ring.
  5. `AI Offline Lock`: Offline badge + `[Save Question to Queue]` / `[Use Offline Tree]` + **Per-Widget Error Boundary Card (`[Tap to Reload]`)** isolating failures cleanly.
- **Mandatory Compose `testTag`s:** `bottom_nav_dashboard`, `bottom_nav_herd`, `bottom_nav_milk`, `bottom_nav_money`, `bottom_nav_ai`, `primary_orange_fab`, `top_bar_search_btn`, `top_bar_ai_btn`, `top_bar_notifications_btn`, `offline_sync_pill`, `nav_drawer_close_btn`, `emergency_crash_json_export_btn`.

### 5 Micro-Steps
1. **Step 4.1 — Declare 70 Type-Safe `@Serializable` Routes & `dairysathi://` Deep Links:**
   - Implement `DairyRoutes.kt` with nullable primitive/String route args and deep-link URI patterns (`dairysathi://animal/{animalId}`, `dairysathi://milk/record`, `dairysathi://finance/add`, `dairysathi://breeding/heat`, `dairysathi://search`).
2. **Step 4.2 — Build Edge-to-Edge `DairySathiScaffold`, `60.dp` TopAppBar, Sync Pill & `PullToRefreshBox`:**
   - Call `enableEdgeToEdge()` in `MainActivity.onCreate()` and apply `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)`.
   - Implement TopAppBar with Hamburger `☰` / `← Back`, `SyncStatusPill` (`Green Check`, `Orange Spinning + Count`, `Red Warning`), optional Night Vision quick toggle, Search (`🔍`), Bell (`🔔` with red active alert badge), Header Privacy Mask (`₹ ****` eye toggle), mutual-exclusion `✨ AI` icon, and `PullToRefreshBox` (online: triggers Firestore delta pull + `QueryCache` refresh; offline: runs local Room integrity recalculation quietly with neutral gray confirmation).
3. **Step 4.3 — Wire Adaptive `NavigationBar` vs `NavigationRail`, `UI-FEEDBACK-TOAST` & 5 Empty States:**
   - Calculate `WindowWidthSizeClass` cleanly (`Compact` `<600.dp` vs `Medium/Expanded` `>=600.dp`) paired with `BoxWithConstraints` for panes.
   - Render `NavigationBar` (`64–80.dp`) with 4 primary tabs (`Home`, `Herd` w/ alert count badge, `Milk`, `Finance`) + conditional 5th `AI` tab (`16.dp` clearance beneath FAB), switching to persistent `NavigationRail` + `widthIn(max = 600.dp)` form centering on tablets; embed `DairyToastHost` (5 archetypes incl. `#1A0000` Night mode), 5 Canonical Empty States, and `WidgetErrorBoundary` (`[Tap to Reload]`).
4. **Step 4.4 — Implement Context-Aware `64.dp` Orange FAB & `1000ms` Long-Press Override:**
   - Implement custom `pointerInput(Unit) { detectTapGestures(...) }` holding `1000ms` + `50ms` haptic pulse: short tap dispatches per active route (`Dashboard -> 12-Grid`, `Herd -> Add Animal`, `AnimalProfile -> 15 Quick Actions`, `Milk -> Bi-Monthly Form`, `Finance -> Add Tx`, `Insurance -> Policy/Claim`); `1000ms` hold universally triggers the **12-Tile Quick Actions Overlay** from any screen. Support Left/Right handedness flip (`user_preferences.fabPosition`).
5. **Step 4.5 — Build 8-Accordion Drawer, LTR Breadcrumb Strip & Crash Recovery Boundary:**
   - Build `ModalNavigationDrawer` (`280.dp` Phone / `320.dp` Tablet) with `80.dp` Farm Header, `✕` close button (`nav_drawer_close_btn`), 8 stateful collapsible accordions mapping all routes cleanly, and sticky footer (`Dairy Sathi • Schema v4.3.0`, `About/Terms/Privacy`, Logout).
   - Add dedicated LTR `40.dp` (`48.dp` tablet) horizontal Breadcrumb strip *below* the TopAppBar restoring scroll states on tap.
   - Install `Thread.setDefaultUncaughtExceptionHandler` + `CrashRecoveryActivity` rendering 1-tap **Emergency SAF JSON Database Dump** (`emergency_crash_json_export_btn`) bypassing broken ViewModels.

### Verification Matrix
- **Robolectric UI Test (`@Config(sdk = [36])`):** Assert all `bottom_nav_*` tags and `primary_orange_fab` render on `360dp` Compact screen; verify `NavigationRail` appears at `840dp` Tablet width; test `1000ms` long-press on FAB triggers Quick Actions overlay on sub-screens; verify Offline Toast uses neutral gray style and zero alarming red banners; verify `BackHandler` closes drawer before popping nav stack.

---

## Phase 05 — Onboarding Wizard, 12-Tile Quick Grid, `FilterBottomSheet` & Global Search

- **Phase Dependency Gate:** Phase 04 completed.
- **Resolved Conflicts:** User Clarification Decision #2 (Start offline in Room seamlessly, sign in via Credential Manager anytime without blocking farmers outdoors), `02 §6.2` (Strict 60% dim scrim, `16.dp` top corners, `BackHandler` dismiss on all bottom sheets).

### High-Level Milestone & Completion Gate
- **Milestone:** Implement the "First 5 Minutes" zero-friction Onboarding flow, the customizable `12`-tile Quick Actions Grid (`3x4` from 15 actions), Full-Screen `GlobalSearchOverlayRoute` (#61), slide-in Multi-Criteria `FilterBottomSheetRoute` (#62), and progressive first-visit spotlights.
- **Exit Gate:** A farmer chooses language first (`gu/hi/en`), optionally signs in or proceeds offline into Room, sets Owner Name + Farm Profile in `< 30s`, and navigates a working Quick Grid, Filter Bottom Sheet, and Global Search shell.

### Engineering & UI Contracts
- **4-Screen Onboarding State Machine (`OnboardingViewModel`):**
  1. `OnboardingWelcomeRoute`: Live trilingual switcher (`ગુજરાતી`, `हिन्दी`, `English`) + 3 swipeable Field-First value cards.
  2. `OnboardingAuthRoute`: Prominent **`[Continue with Google]`** (`CredentialManager` wired in Phase 08) + secondary **`[Use Offline on This Device]`** button unlocking immediate local Room persistence (`CF-02` note: Cloud Sync badge remains dormant until signed in).
  3. `OnboardingFarmProfileRoute`: Owner Name (`full_name`, **Mandatory**), Farm Name (defaults `"<Owner>'s Dairy Farm"`), Village, Taluka, District (default `"Banaskantha"`), State (`"Gujarat"`), Cooperative Member toggle + *Mandli* name, herd size slider, default primary species (`COW`/`BUFFALO`).
  4. `OnboardingDataSetupRoute`: 3 cards — `[Add First Animal]` (`Quick Entry`), `[Restore from Backup (JSON)]` (SAF `OpenDocument`), `[Take Quick Tour]` (4-step spotlight).
- **12-Tile Customizable Quick Grid (15 Actions Registry):**
  - Renders 3 columns × 4 rows of `72.dp+` square tactile cards (`Icon + Label`) inside `ModalBottomSheet` (`60%` black scrim, `16.dp` top corner radius, drag-down & `BackHandler` dismiss).
  - Default 12 of **15 supported actions**: `Record Milk`, `Add Transaction`, `Record Heat`, `Log AI`, `Record PD`, `Record Calving`, `Add Vaccine`, `Log Health`, `Report Close-Up / Loss`, `Scan Bill / Receipt`, `Add Animal`, `Ask AI`; plus assignable **`Deworming`**, **`Insurance Policy`**, and **`Feed Stock`**. Enforces `minimum 3 visible tiles`.
- **Global Search Overlay (`GlobalSearchOverlayRoute` #61) & Filter Sheet (`FilterBottomSheetRoute` #62):**
  - `GlobalSearchOverlayRoute`: Scope filter chips (`All | Animals | Health | Finance`), DataStore last-10 searches (`30-day` auto-eviction + `[Clear History]`), Dynamic Quick Suggestions (`Active Milking Cows (N)`, `Overdue Vaccinations (N)`), Voice Mic (`🎙️`), and Ear-Tag QR Scan (`📷`).
  - `FilterBottomSheetRoute`: Reusable slide-in multi-criteria filter + sort bottom sheet (`60%` scrim, `16.dp` top corners, `56.dp` filter rows) filtering Species, Stage, Custom Group, Alert Priority, Date Range, and Cost/Amount bands with `[Reset All]` & `[Apply (N Matches)]`.

### 5 Micro-Steps
1. **Step 5.1 — Build Trilingual Onboarding Screens 1–4 (`Welcome` -> `Auth` -> `Farm Profile` -> `Launchpad`):**
   - Persist onboarding completion flag + farm profile defaults into DataStore (`farmers` sync queued cleanly once Phase 06 DB & Phase 08 Auth activate).
2. **Step 5.2 — Implement 4-Step Interactive Spotlight & Android `TextToSpeech` Tour:**
   - Render animated spotlight cutouts over (1) Herd/Milk KPIs, (2) `64.dp` Orange FAB & long-press, (3) Traffic-light Alerts Bell, and (4) 4-Tab Nav + TopBar `✨`.
   - Wire optional `TextToSpeech` voice narration in active locale (`gu`/`hi`/`en`) + `Skip` control.
3. **Step 5.3 — Build 12-Tile Quick Actions Modal (`15`-Action Registry) & Customization State:**
   - Render `ModalBottomSheet` (`60%` scrim, `16.dp` radius, `BackHandler`) with `72.dp` cards and `16.dp` spacing. Wire `QuickActionsOrder` persistence (`minimum 3` from the `15` actions).
4. **Step 5.4 — Build `GlobalSearchOverlayRoute` (#61) & `FilterBottomSheetRoute` (#62):**
   - Build full-screen search overlay with `60.dp` autofocus input, `300ms` debounce flow, DataStore recent-10 chip list (`30d` TTL + Clear), and quick-count chips ready to connect to Phase 06 `@Fts5` DAOs.
   - Build reusable `FilterBottomSheetRoute` (`60%` scrim, `BackHandler`, live match counter) shared across Herd, Alerts, Finance, and Search.
5. **Step 5.5 — Implement Post-Onboarding First-Visit Callouts & Days 1–7 Daily Tips:**
   - Track `firstVisitShown` flags per primary tab (`Home`, `Herd`, `Milk`, `Finance`) and rotating Days 1–7 `"Did You Know?"` banner (Voice Search, Backups, Long-Press FAB).

### Verification Matrix
- **Robolectric CUJ Test (`OnboardingAndShellCujTest` @ `@Config(sdk = [36])`):** Step through Gujarati selection -> `"Use Offline"` -> enter Owner Name `"Rameshbhai"` -> verify landing on `DashboardRoute`; assert empty Owner Name disables Continue button; verify Global Search saves and clears recent 10 queries in DataStore and `FilterBottomSheetRoute` dismisses cleanly on `BackHandler`.
