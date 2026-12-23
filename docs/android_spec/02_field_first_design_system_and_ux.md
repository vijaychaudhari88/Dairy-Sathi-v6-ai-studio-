# Chapter 2: Field-First Design System, Material 3 Tokens & UX Architecture

**Document ID:** `DS-SPEC-02`  
**Target Platform:** Native Android (Jetpack Compose + Material Design 3 + WindowSizeClass)  
**Source Corpus Processed:**
- `docs/design/DESIGN_SYSTEM.md`
- `docs/design/Dairy Sathi UI Wireframes.md`
- `docs/design/Action Interface Design.md`
- `docs/design/UX Best Practices.md`
- `docs/design/UX Research Plan.md`
- `docs/design/Dairy Sathi Animal Dropdown Design.md`
- `docs/design/behaviors.md`
- `docs/design/8. Gemini-Dairy Sathi NotebookLM 8 UI styling, components, and UX patterns_ behaviors.md`
- `docs/specs/7. Gemini-Dairy Sathi NotebookLM 7 all tools, libraries, modules, and Ul components.md`
- `docs/specs/App Version Update and Discussion.md` (`v12.0.0.2` Select Category & Sort Bottom Sheet)
- `docs/specs/Dairy Sathi App Technical Specification.md` (Add Transaction & Integrated Calculator Keyboard)
- `docs/handoffs/08. COMPREHENSIVE HANDOFF DOCUMENT V8.0.md` & `docs/notes/2. Dairy Sathi NotebookLM 2.md` (Screen Inventory)
- `docs/plans/Dairy Sathi Native Android Translation Technical Implementation Plan.md` (Phase 4)

---

## 1. Field-First Philosophy & Hardware Reality

Dairy Sathi's UI rejects soft, low-contrast desktop minimalism in favor of **Field-First Design** engineered for rural Gujarat and pan-India dairy farms:
1. **Intense Outdoor Glare:** Direct afternoon sunlight washes out light greys and soft elevation shadows (`elevation` shadows blend with real sunlight shadows). Therefore, **borders (2.dp high-contrast strokes)** replace shadows in Sunlight Mode, and light grey body/label text (`#9CA3AF` or lighter) is strictly banned for vital content.
2. **Pitch-Black Pre-Dawn Barns (4:00 AM – 6:00 AM):** Standard bright white screens destroy scotopic (rod-cell) dark adaptation during morning milking. **Night Vision Red Mode** switches the UI to monochromatic red-on-black so the farmer can look from the screen back to an animal without temporary blindness.
3. **Gloved, Wet, & Calloused Hands ("Fat-Finger" Standard):** Exceeding Android's standard `48.dp` accessibility baseline, **primary interactive controls, action buttons, and form triggers enforce `60.dp` minimum touch targets** (list rows **`72.dp` minimum height**), separated by **`16.dp` non-interactive buffer zones** on critical actions.
4. **Varying Digital Literacy & Cross-Script Fluency:** Icons are **never standalone** on critical actions—they pair with text labels (`Icon + Label`). Trilingual script mixing (`Gujarati` + `Hindi` + `English` loanwords like `"Kapas કપાસ ખોળ"`) is formatted with generous vertical line height (`1.5x`) and monospace numerical alignment.
5. **Low-End Budget Devices:** Animations are restrained (`<= 200ms` functional slide/cross-fade transitions), skeleton shimmers prevent layout shifts, and the app respects OS `AnimatorDurationScale == 0` / Reduce Motion settings.

---

## 2. Adaptive Tri-Mode Theme Engine (Material 3 `ColorScheme`)

Rather than a passive Light/Dark toggle, `DairySathiTheme` computes an adaptive `ColorScheme` driven by **Time-of-Day Scheduler**, **Manual Override** (`Settings -> Dashboard & Display Preferences`), and **Module Semantic State** (e.g., Transaction Type Chrome in Finance).

### 2.1 Environmental Theme Modes

| Theme Mode | Default Schedule / Trigger | Background & Surface | Component Separation | Special Constraints |
| :--- | :--- | :--- | :--- | :--- |
| **Sunlight Mode (Default)** | **06:00 AM – 08:00 PM** (or Always Sunlight) | `#FFFFFF` (`background`), `#F9FAFB` (`surfaceVariant`), `#111827` (`onBackground`) | **2.dp solid `#111827` or `#374151` borders**; elevation `0.dp` (no drop shadows) | **Strictly 7:1 WCAG AAA contrast** for Animal Tags, Quantities, & ₹ Amounts. **No `#9CA3AF` or lighter text.** Active icons must be **Filled**. |
| **Night Vision Red Mode** | **04:00 AM – 06:00 AM** (or Manual Quick Toggle) | `#000000` (OLED True Black `background`), `#0D0202` (`surface`), `#FF3B30` / `#EF4444` (`primary`/`onBackground`) | **Zero shadows (`0.dp`)**; **1.5.dp–2.dp `#7F1D1D` / `#DC2626` high-contrast borders** | **Monochromatic Red Spectrum ONLY.** Suppresses white/blue/green/yellow wavelengths. Toast backgrounds shift to `#1A0000` with `#FF453A` text. |
| **Standard Indoor Mode** | **08:00 PM – 04:00 AM** (or System Default indoor) | `#FFFFFF` / `#F9FAFB` (or Dark Slate `#111827` if OS dark active), `#1F2937` (`onSurface`) | Standard Material 3 tonal elevation (`1.dp–6.dp`) + subtle `#E5E7EB` hairline borders | Permissible secondary text (`#4B5563` / `#6B7280`); balanced indoor contrast (`>= 4.5:1`). |

> **System Conflict Flag (`CF-16`):** The Android system guidelines recommend Dynamic Color (`dynamicLightColorScheme`) on Android 12+. In Dairy Sathi, **Dynamic Color wallpaper extraction MUST be suppressed by default** because wallpaper-derived pastels violate the **7:1 Sunlight Contrast Mandate**, **Red Scotopic Night Vision safety**, and **Traffic-Light clinical alert color semantics** (a pink wallpaper cannot tint a "Red Overdue Calving" badge). Expose an optional toggle only inside `Standard Indoor Mode` if desired, never in Sunlight or Night Vision modes.

### 2.2 Semantic & Traffic-Light Color Tokens (`Color.kt`)

Note the **Conflict Reconciliation (`CF-16`)**: Earlier handoffs used Blue `#2563EB` for primary buttons, `DESIGN_SYSTEM.md` introduced **High-Vis Action Orange** for outdoor FAB/CTAs against farm greenery/mud, and `v12.0.0.2` (`App Version Update and Discussion.md`) uses **Transaction-Context Adaptive Chrome** (Red for Expense, Green `#16A34A`/`#4CAF50` for Income, Amber `#D97706` for Debt/Loan). All three harmonize cleanly under the following Android Material 3 role mapping:

| Semantic Role | Material 3 Token / Custom Extension | Hex (Sunlight / Standard) | Contrast Pair & Usage Rules |
| :--- | :--- | :--- | :--- |
| **Brand Navigation Primary** | `primary` | `#1D4ED8` (Blue 700 Sunlight) / `#2563EB` (Blue 600 Std) | Active bottom nav indicator (when paired with Orange FAB), links, primary analytical charts, selected filters (`onPrimary = #FFFFFF`). |
| **Field High-Vis Action (FAB & Primary CTA)** | `tertiary` / `LocalDairyColors.actionPrimary` | `#EA580C` (Orange 600 Sunlight) / `#F97316` | **Context-Aware FAB**, "Save Record", "+ Add First Animal" empty-state CTA. Highest visibility in outdoor glare. |
| **Critical / Overdue / Expense / Hard Block** | `error` | `#DC2626` (Red 600) | Border/text `#DC2626`; subtle container `#FEE2E2` (std) / `#F87171` badge. Pulsing 12.dp indicator dot for urgent animal alerts. |
| **Important / Due Today / Need Attention** | `LocalDairyColors.warningUrgent` | `#EA580C` (Orange 600) | Solid indicator `#EA580C` / badge container `#FFEDD5`; "Due Today" alerts, Category B soft warnings. |
| **Upcoming (1–7d) / Caution / Open Stage** | `LocalDairyColors.warningUpcoming` | `#A16207` (Yellow/Amber 700 text on `#FEF08A`) | Notice: `#CA8A04` on white is adjusted to `#A16207` or paired on `#FDE047` background with `#111827` text to guarantee 7:1 sunlight legibility. |
| **Success / Healthy / Income / Green Select** | `secondary` / `LocalDairyColors.success` | `#15803D` (Green 700) / `#16A34A` (Green 600) | Active healthy animals, completed tasks, **Income transactions**, Category Picker "NEW CATEGORY" / "SHOW MORE" / active radio dot (`v12.0.0.2`). |
| **Neutral / Archived / Deceased** | `surfaceVariant` / `outline` | `#F3F4F6` surface, `#4B5563` text (Sun) / `#6B7280` (Std) | Archived cattle (`Sold`, `Deceased`, `Transferred`), inactive tabs, offline slashed icons. |

#### Transaction-Adaptive Header & Rim Styling (`v12.0.0.2`)
Inside Financial entry (`AddTransactionScreen`, `SelectCategoryScreen`), the top segmented tab bar (`EXPENSE` | `INCOME` | `DEBT / LOAN`) and active border strokes adapt dynamically:
- **EXPENSE Active:** `#DC2626` active tab underline (`4.dp`), border highlights, and active connector accents.
- **INCOME Active:** `#16A34A` active tab underline (`4.dp`), primary green confirm controls.
- **DEBT / LOAN Active:** `#D97706` amber tab underline (`4.dp`), high-contrast dark text (`#111827`).

---

## 3. Bundled Typography & Localization Scale (`Type.kt`)

### 3.1 Font Bundling Mandate (Native Android `res/font/`)
Per the Android Typography architecture (`font-util` local `.ttf` workflow—never Downloadable Fonts so rural 0-connectivity devices never drop glyphs):
1. **Primary UI Typeface:** `Inter` (`Regular 400`, `Medium 500`, `SemiBold 600`, `Bold 700`) — clean geometric numerals and Latin UI labels.
2. **Gujarati Script Typeface:** `Noto Sans Gujarati` (`Regular 400`, `Medium 500`, `Bold 700`) — renders complex conjunct ligatures (e.g., *કપાસ ખોળ*, *વિયાણ*, *કૃત્રિમ બીજદાન*) cleanly alongside Latin strings without baseline clipping.
3. **Hindi / Devanagari Script Typeface:** `Noto Sans Devanagari` (fallback / bundled via `font-util`) — seamless script switching between `gu` -> `hi` -> `en`.
4. **Tabular / Numeric Typeface:** `Roboto Mono` (`Medium 500`, `Bold 700`) with `fontFeatureSettings = "tnum"` — **strictly enforced** on Ear Tag IDs, Currency (`₹1,23,456.78`), Milk Volumes (`12.5 L`), Fat/SNF%, Weights, and Dates (`DD/MM/YYYY`) so columns align vertically and `1`/`7`/`0`/`O` cannot be misread.

### 3.2 Material 3 Type Scale & Mixed-Script Rules

| Role | Size / Line Height | Weight & Font Family | Android Screen Application |
| :--- | :--- | :--- | :--- |
| `displayLarge` | `36.sp` / `42.sp` | Bold (`Roboto Mono`) | Bi-Monthly Total Milk / Net Profit Hero Figures, Calculator Display. |
| `headlineLarge` | `24.sp` / `32.sp` | Bold (`Inter` / `Noto Sans`) | Top-level Screen Titles (`Dashboard`, `Animal Profile`, `Financials`). |
| `headlineSmall` | `20.sp` / `28.sp` | SemiBold (`Inter` / `Noto Sans`) | Modal Bottom Sheet Headers (`Sort Category`), Section Titles. |
| `titleMedium` | `18.sp` / `26.sp` | SemiBold (`Inter` / `Noto Sans`) | Card Titles, Animal Names on List Cards, `72.dp` Category Parent Rows. |
| `bodyLarge` | `16.sp` / `24.sp` | Regular/Medium (`Inter` / `Noto Sans`) | All form input text, primary list descriptions, button labels (`lineHeight = 1.5x`). |
| `bodyMedium` | `14.sp` / `21.sp` | Regular (`Inter` / `Noto Sans`) | Secondary metadata, helper/error text, Category Leaf Rows, Alert context. |
| `labelSmall` | `12.sp` / `16.sp` | Medium (`Inter` / `Roboto Mono`) | Relative timestamps (`2h ago`), status chips, source badges (`Manual`/`Voice`/`AI`). |

**Typographic Guardrails:**
- **200% Font Scale Resilience:** Every Compose layout (`Row`, `Card`, `Button`) uses flexible wrapping (`maxLines = Int.MAX_VALUE` on animal names/tags or `FlowRow` for chips) instead of fixed `.height(48.dp)` clipping so 150%–200% OS font scaling never truncates vital ear tags or buttons.
- **Locale Numbering & Units:** Always format currency using Indian Lakh/Crore grouping (`₹1,23,456` or `₹1,23,456.50`, no space after `₹`), strictly `DD/MM/YYYY` dates, and metric units (`L`, `kg`, `°C`, `d`).

---

## 4. Gloved-Hand Ergonomics, Spacing, Shapes & Motion (`Dimens.kt`)

### 4.1 Dimension Constants
- **Base Spacing Grid:** `4.dp` multiples (`4.dp`, `8.dp`, `12.dp`, `16.dp`, `20.dp`, `24.dp`, `32.dp`).
- **Standard Horizontal Screen Margin:** `16.dp`.
- **Minimum Touch Targets:**
  - General interactive buttons / form triggers / search bars: **`60.dp` height minimum** (critical actions up to **`64.dp`**).
  - Animal List rows, Activity Timeline rows, Category Parent rows: **`72.dp` minimum height**.
  - Secondary Sheet option rows (e.g., Sort Bottom Sheet): **`56.dp` minimum height** (`>= 48.dp` mandatory Compose rule).
  - Secondary icon buttons (`Clear`, `Close`, `Voice`, `Scan`): Always enclose inside `48.dp`–`60.dp` interactive containers via `Modifier.minimumInteractiveComponentSize()`.
- **Inter-Element Buffer:** `16.dp` spacing between adjacent primary buttons (`Save` / `Cancel` / `Clear`) to eliminate accidental gloved double-taps.
- **Shapes (`Shape.kt`):**
  - Status Badges & Category Tags: `4.dp` (`RoundedCornerShape(4.dp)`).
  - Text Inputs & Buttons: `8.dp` (`RoundedCornerShape(8.dp)`).
  - Cards & Dialogs: `12.dp` (`RoundedCornerShape(12.dp)`).
  - Bottom Sheets: Top corners `16.dp` (`RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)`).
  - Context-Aware FAB: `16.dp` rounded square (`56.dp` standard, **`64.dp`** extended/prominent in Field-First mode).
  - Avatars / Alert Dots / Radio Circles: `CircleShape` (`9999.dp`).

### 4.2 Haptic & Tactile Confirmation Map
Dairy farmers working under bright sky often cannot see subtle visual ripples:
- **Row Tap / Keypad Digit Press / Expansion:** Light haptic (`HapticFeedbackType.TextHandleMove` or `10ms` subtle tick).
- **QR/Barcode Scan Lock / Form Save Commit:** Double-pulse crisp confirmation (`50ms`).
- **Long-Press Trigger (1,000ms hold) & Hard Validation Block:** Medium haptic (`HapticFeedbackType.LongPress` / `50ms` pulse) + optional non-intrusive error tone/vibration for Category A Biological Hard Blocks.

---

## 5. Triadic Navigation Architecture & System Chrome

Dairy Sathi maps the 3-layer PWA navigation model into native **Jetpack Navigation Compose (`@Serializable` type-safe routes)** + **`BackHandler` guards** + **Adaptive `WindowSizeClass` scaffolding**:

### 5.1 Fixed Top App Bar (`60.dp`–`64.dp` + Status Bar Insets) & Breadcrumb Strip
Pinned across primary screens using `Scaffold(topBar = ...)`:
1. **Left:** Hamburger Drawer Toggle `☰` (`60.dp` touch target on root tabs) OR `← Back` (on secondary/detail screens/forms, reversing 1 breadcrumb step) + **Dairy Sathi Title / Dynamic Time-of-Day Greeting (Home) or Screen Title & Item Count (Child)** without truncation (`MaxLines` wrap/scroll, never header-merged breadcrumbs).
2. **Center/Right Compact Action Cluster (`48.dp–60.dp` touch boxes):**
   - **Sync Status Pill (`⚡` / Cloud):** Green Cloud Check (Synced), Orange Spinning/Animated Cloud + count badge (Offline Queue Pending), Red Cloud Warning (Conflict Quarantine or Sync Failed). Tapping opens Sync Queue / Conflict Courtroom.
   - **Night Vision Quick Toggle (Moon/Red-Eye icon):** Optional 1-tap toggle for dark-barn work.
   - **Global Search Trigger (`🔍`):** Opens Full-Screen Search Overlay (FTS5 + Voice + CameraX QR).
   - **AI Assistant Trigger (`✨`) — Mutual Exclusion Rule:**
     - **Default 4-Tab Bottom Nav (`showAiBottomTab = false`):** Show `✨` in TopAppBar across **Home and Child** screens (Online glowing orange/blue, Offline Grey Slashed `"Honest Offline UX"`).
     - **Optional 5-Tab Bottom Nav (`showAiBottomTab = true`):** **HIDE `✨` on the Home/Dashboard TopAppBar** so two AI icons never duplicate on the same screen, while **retaining contextual `✨` in Child/List/Profile TopAppBars** (pre-seeding prompts such as `"Viewing Ganga (GJ-101)"`).
   - **Notification Bell (`🔔`):** Red numeric badge displaying total active alerts; navigates to All Alerts Screen.
3. **Dedicated Breadcrumb Wayfinding Strip (Strictly LTR — Zero RTL Mirroring):**
   - Positioned *below* the TopAppBar (never merged inside TopAppBar): **`40.dp` horizontally scrollable momentum strip** with edge-fade gradient on Phones (`< 600.dp`) and **`48.dp` expanded pill banner** with `[Copy Path]` on Tablets (`>= 600.dp`).
   - Preserves full ear-tag/name readability (`Animals > Ganga (GJ-101) > Dam: Radha`, zero ellipsis `...` clipping) and restores upstream `LazyListState` scroll/filter state on tap.
   - **Explicit Locale Constraint:** Dairy Sathi operates **strictly Left-to-Right (LTR)** across Gujarati, Hindi, and English (`android:supportsRtl="false"`); Urdu/RTL layout mirroring variants are permanently excluded.

### 5.2 Navigation Drawer (`280.dp` Mobile / `320.dp` Tablet `ModalNavigationDrawer`)
Top-right **`[✕]` close button (`48.dp–60.dp` target)** plus backdrop tap, left swipe, and system `BackHandler`. Non-collapsible profile header displays `80.dp` Avatar, Farm Name, Owner Name, Village/District, Google Account status, `[Edit Farm Profile]`, and active herd badge. Below sit **8 expandable accordions** (preserving scroll & expanded state per session) and a **Sticky Legal Footer** (`Dairy Sathi • Schema v4.3.0`, `About / Terms / Privacy`, and confirmation-gated `Logout`):
1. **Home & Analytics:** Dashboard, Financial Dashboard, Reports Hub (10 Core + 6 Advanced Reports + 4 Audit Logs).
2. **Herd Management:** Active Animals, Add New Animal, Archived Animals (Sold/Deceased/Transferred), Custom Groups, Farm-to-Farm OTP Transfer.
3. **Breeding & Reproduction:** Events Calendar, Transition Watchlist (Close-Up `-26d..0` `V11.10`), Heat Register, AI Records, Pregnancy Diagnosis (PD), Calving Register, Pregnancy Loss / Prolapse (`PLM`).
4. **Health & Biosecurity:** Vaccination Register & Batch Camp, Deworming Register, Dehorning Register, Treatments & Withdrawal Locks, Medicine Inventory, Quarantined Animals.
5. **Milk Production & Feed:** Milk Recording (`Sold-First`), Individual Daily Yield, Cooperative PDF/OCR/SMS Importer, Feed Stock & Ration Log.
6. **Finance, Udhar & Insurance:** All Transactions, Categories Management (`Settings`), *Udhar* Debts & Receivables, Livestock Insurance Policies & Claims.
7. **Dairy Sathi AI & Knowledge:** AI Chat, Saved Responses, Ethno-Veterinary Protocols (EVP) Library.
8. **Settings & Data Health:** **18-Category Settings**, Data Health ("Rapid Fix" & Incomplete Records Queue), 4-Layer Local/SAF/Drive Backups, Security & Trusted Devices.

### 5.3 Bottom Navigation Bar (`NavigationBar`) vs `NavigationRail`
- **Compact Phones (`< 600.dp`) — Primary 4-Tab Field-First Bar (`CF-AI01`):** Keeps wider `>= 72.dp` thumb targets (`NavigationBar`, `64.dp–80.dp` height, `16.dp` bottom clearance above bar beneath the FAB, `testTag`s: `bottom_nav_dashboard`, `bottom_nav_herd`, `bottom_nav_milk`, `bottom_nav_money`):
  1. **Home** (`DashboardRoute`)
  2. **Herd** (`AnimalsListRoute`) — **Red circular badge** showing count of animals with active `RED`/`ORANGE` alerts.
  3. **Milk** (`MilkRecordsListRoute`) — Quick access to Sold-First, Daily Shift Grid & Co-op PDF Import.
  4. **Finance** (`FinanceDashboardRoute`) — Net Profit, Income/Expense, *Udhar*, and Insurance summary.
  *(Note: **Events Calendar** lives inside Dashboard Calendar card, Herd tab filter, and Navigation Drawer; enabling `Settings > Dashboard > Show AI Tab` appends Tab 5 `AI` `bottom_nav_ai` and hides TopBar `✨` on Home only.)*
- **Medium / Expanded Tablets & Foldables (`>= 600.dp` via `WindowSizeClass`):**
  - Replace bottom `NavigationBar` with persistent left **`NavigationRail`** (`Expanded` uses `PermanentNavigationDrawer` or rail + 2/3-column canonical layouts, including direct shortcuts to `EventsCalendarRoute` and `AiChatRoute`).
  - **List-Detail Canonical Layout** on tablets: Animal List (left 40%) + Individual Animal Profile (right 60%); Category Tree / Transaction List (left) + Detail/Editor (right).
  - Single-column forms constrain width via `Modifier.widthIn(max = 600.dp).align(Alignment.CenterHorizontally)` or switch to 2-column `(Label | Input)` layout.

### 5.4 Context-Aware Floating Action Button (FAB) & Long-Press Override
- **Appearance:** High-visibility Orange (`#EA580C`, `64.dp` Field-First FAB).
- **Single Tap (Context-Aware):**
  - Dashboard -> Opens **12-Tile Quick Actions Overlay**
  - Animals List -> **Add New Animal (`Quick Entry`)**
  - Animal Profile -> Opens **Contextual Quick Actions Sheet pre-locked to that animal** (**15 supported actions**: 12 Base + Policy + Claim + Pregnancy Loss)
  - Heat / AI / Calving / Vax / Deworming / Health Lists -> Opens that specific form directly
  - Milk Records List -> **Bi-Monthly / Daily Milk Entry Form** *(PDF import stays in TopAppBar / Empty State per `CF-M05`)*
  - Transactions / Finance -> **Add Transaction Form (Expense/Income/Debt)**
  - Insurance List -> **Add Insurance Policy / Claim**
- **Long-Press (`1,000ms` + `50ms` Haptic):** **Universal Override** — regardless of active screen, forces open the full **12-Tile Quick Actions Overlay** so the farmer never has to navigate back to Dashboard to log an unexpected event.
- **Customizable Quick Actions Grid** (`3 cols x 4 rows`, `72.dp+` square cards with Icon + Gujarati/Hindi/EN Label; default 12 visible tiles curated out of 15 supported actions, order & selection customizable in `Settings -> Dashboard & Quick Actions` with min 3 visible):
  1. Record Milk, 2. Add Transaction, 3. Record Heat, 4. Log AI Service, 5. Record PD Test, 6. Record Calving, 7. Add Vaccination, 8. Log Health/Treatment, 9. Report Close-Up / Loss, 10. Scan Bill/Receipt, 11. Add New Animal, 12. Ask Dairy Sathi AI. *(Additional assignable tiles: Record Deworming, Add Insurance Policy, Log Feed/Stock).*

### 5.5 Android Home Screen Launcher Shortcuts (`shortcuts.xml`)
Registered in `AndroidManifest.xml` for Android 7.1+ icon long-press (`4` quick intents):
1. **Record Milk** (`dairysathi://milk/record?source=shortcut`)
2. **Add Transaction** (`dairysathi://finance/add?source=shortcut`)
3. **Log Heat / Breeding** (`dairysathi://breeding/heat?source=shortcut`)
4. **Search Farm** (`dairysathi://search?source=shortcut`)

---

## 6. Core Standardized UI Component Library (`SPEC`)

### 6.1 `<AnimalSelect/>` Smart Picker, Presets & Draft System (`Dairy Sathi Animal Dropdown Design.md`)
Replaces standard dropdowns everywhere an animal is chosen (except bulk batch lists):
1. **Three Trigger Field States (`60.dp` min height, `2.dp` border):**
   - **State A (Unselected):** Search icon + `"Select an animal (Search by tag or name)..."` + chevron.
   - **State B (Selected):** `40.dp` circular photo/species badge + Bold Name (`16.sp`) + Ear Tag & Breed (`14.sp`, **No-Truncation Rule: wraps to line 2 rather than ellipsizing**) + Semantic Context Chip (e.g., `110d Open`, `Due in 12d`, `Milking • 9.5L`) + `48.dp` Clear (`✕`) button.
   - **State C (Locked Pre-Selected from Profile):** When launched from Individual Animal Profile (`animalId` route arg), card sits on `#F9FAFB` surface with a Padlock `🔒` and a **`[Change Animal]`** override link.
2. **12 Biological `formPreset` Filters (Applied Automatically):**
   - `HEAT_REGISTER`: Female, Active, Adult/Heifer (`>= 12–15 mo`), NOT confirmed pregnant.
   - `ARTIFICIAL_INSEMINATION`: Female, Active, breeding age, NOT confirmed pregnant.
   - `PREGNANCY_DIAGNOSIS`: Female, Active, has unconfirmed `AI` record (`>= 45–60d` elapsed).
   - `CALVING_REGISTER`: Female, Active, confirmed pregnant.
   - `MILK_PRODUCTION`: Female, Active, `stage == MILKING` (blocks `DRY`, `CALF`, `MALE`).
   - `DEHORNING`: Active calves `< 150 days` old (Cow calves; warns/blocks Buffalo calves per SOP).
   - `TRANSITION_TRACKER`: Pregnant females within `-21d` to `+21d` of calving.
   - `VACCINATION` / `DEWORMING` / `HEALTH` / `INSURANCE`: All Active animals (with age/species metadata tags).
   - `DAM_SELECTION` / `SIRE_SELECTION`: Female adults (Dam) or Males/AI Sire catalog (Sire).
3. **Expanded ModalBottomSheet (`75%–85%` screen height):**
   - **Top Multimodal Search Input (`60.dp`):** Live FTS5 + Cross-Script Phonetic query (`300ms` debounce or `>= 2` chars) + **Voice Mic (`🎙️`)** + **CameraX Ear Tag Scanner (`📷`)**.
   - **Filter Chips Row (`40.dp+`):** *All*, *Overdue Heat*, *Heifers*, *Milking*, *Dry*, *Urgent Tasks*.
   - **Urgency-Sorted `72.dp` Rows:** Shows `Recently Viewed` pinned at top, then all eligible animals sorted by urgency (`124d Open • URGENT` in Red -> Normal).
   - **Dual-Index Zero-Result Diagnostics:**
     - *Case A — Biological Filter Mismatch:* If `"Ganga"` exists in Room DB but was hidden by the form's `formPreset`, display an **Amber Diagnostic Alert Card**: *"Ganga (GJ-101) was found, but cannot be selected for Milk Recording because her stage is 'Dry'."* -> Direct CTA `[Open Ganga's Profile to Update Stage]`.
     - *Case B — True No Results:* Crossed-glass graphic + phonetic/hyphen tips + `[📷 Scan Tag]` + `[🎙️ Speak Name]` + **Sticky `60.dp` Escape Hatch Footer `[+ Quick Add "<Query>" as New Animal]`**, which opens the Quick Entry Animal sheet pre-filled with the query (numeric -> Ear Tag; alphabetic -> Name), saves in `< 10s`, and auto-injects the new `animal_id` back into the parent form without losing inputs!
4. **Locked Override, Scoped Drafts & Switch Preservation Matrix (`form_drafts` Table):**
   - Auto-saves every **`1000ms`** keystroke debounce (`30s` background periodic flush) keyed `${form_preset}:${animal_id}` with **`7-day` nightly 2 AM purge**.
   - Tapping `[Change Animal]` on a **Clean** form opens the picker immediately.
   - Tapping `[Change Animal]` on a **Dirty** form pops a confirmation dialog: **`[Save Draft & Switch]`**, **`[Discard & Switch]`**, or **`[Keep Current Animal]`**.
   - **Switch Reset-vs-Preservation Matrix:** *Preserves* shared farm/visit context (`Date/Time`, `Vet/Technician Name`, `Medicine/Straw Unit Price`, `General Notes`) while *Resetting/Recalculating* animal-specific biology (`Linked AI`, `Days Open`, `Weight-based Dosage`, `7-day Milk Baseline`). If the newly chosen animal already has a saved draft, a floating **Draft Found Banner** offers 1-tap `[Restore Draft]` / `[Discard]`.

### 6.2 Integrated Financial Calculator Keypad & Category Tree (`v12.0.0.2`)
From `Dairy Sathi App Technical Specification.md`, `App Version Update and Discussion.md`, and `Dairy Sathi Financial Architecture Analysis.md`:
1. **Focus-to-Open Custom Calculator Keypad (`AddTransactionScreen`):**
   - Replaces the cramped system keyboard when entering ₹ amounts or quantities.
   - Grid of `60.dp x 60.dp` keys: digits `0–9`, `.`, `00` (optional), Backspace `⌫`, **Inline Math Operators** (`÷`, `×`, `-`, `+`, `=`) color-coded in light blue/orange, and `[Done / Apply]`.
   - Live secondary expression line above the hero amount (e.g., `500 + 250 + 140 =` over **`₹890.00`** in `Roboto Mono`).
   - **Trailing Operator Sanitizer:** Tapping Save with `"1200 +"` gracefully strips the trailing operator in Kotlin and commits `₹1,200.00` instead of crashing or nagging; triggers a soft sanity toast above extreme thresholds (`>= ₹10,00,000`).
2. **Select Category Screen (`MOD-FIN-CAT-SELECT-032`) & Categories Management (`Settings`):**
   - Top Bar (`60.dp`): `← Back`, Title `Select Category`, Sort icon (`☰`), Search icon (`🔍`).
   - 3 Adaptive Tabs (`48.dp`, `4.dp` active bar): **`EXPENSE`** (Red) | **`INCOME`** (Green) | **`DEBT / LOAN`** (Amber).
   - `[⊕] NEW CATEGORY` full-width `56.dp` green action row right below tabs.
   - **2-Depth Collapsible Tree with `2.dp` High-Contrast Connectors:** Parent Category (`72.dp` row, `48.dp` circular icon) -> vertical `2.dp` `#111827` (or theme-colored) branch lines -> Child Leaf Node (`56.dp` left indent, `60.dp` touch target) -> `▼ SHOW MORE / વધુ જુઓ` inline progressive expansion (`top 4`).
   - **Quick-Save `General` Fallback vs. Strict Leaf Guard (`CF-F03`):** Expanded Master folders expose a visible **`General` fallback leaf chip** for 1-tap outdoor speed while keeping terminal `subCategoryId` referential integrity intact.
   - **Blank-Parent Level-1 Root Promotion, Merge & `Select Icon` Sheet (`Financial Architecture Analysis.md`):** Inside **`Settings > Finance > Categories Management`**, leaving `Parent Category` blank on New/Edit dynamically updates the preview and promotes the node to a **Level-1 Root (`parentId = null`)**; **`MERGE CATEGORY`** atomically migrates historical transactions between categories; **`Select Icon`** presents a 5-column grid (`BASIC` bundled vector symbols vs `DOWNLOADED` tabs, **`64.dp` target, `1.45` line-height**). System defaults (`isSystemDefault = true`) lock delete/rename; custom deletes prompt atomic reassignment or archival.
   - **Sort Bottom Sheet Overlay:** Tapping `☰` dims background 60% black and slides up a `16.dp` top-radius sheet with `56.dp` radio rows (`24.dp` green-filled radio indicator) switching instantaneously (`<= 150ms` auto-dismiss) between: **Most Frequently Used**, **Alphabetical (Gujarati -> Devanagari -> Latin)**, and **Recently Used**.

### 6.3 Smart Form Inputs, Timeline Cards, Modals & Batch Rollback Patterns
1. **Quick vs Detailed Entry Toggle:** Segmented pill at the top of Animal, Breeding, Health, and Milk forms. Quick Mode shows only mandatory 3–5 fields (`< 15s` completion); Detailed Mode unlocks lineage, purchase details, photos, batch numbers, and vet notes.
2. **Inline Unit Inputs & Read-Only Auto-Math Boxes:** Inputs display permanent trailing units (`₹`, `L`, `kg`, `°C`, `d`). Auto-computed totals (e.g., `Total Produced = Sold + Calf + Home + Waste`) display inside a tinted locked container (`🔒`) so farmers understand how totals are calculated without accidentally editing derived numbers.
3. **Milk Yield Sliders & Stepper Calculator:** `+` / `-` `60.dp` stepper buttons alongside direct keypad input for Calf and Home milk estimates.
4. **Full-Focus Note & Suggestion Sub-Overlay:** Tapping "Note / Details" opens a distraction-free workspace with Voice Mic (`🎙️`), Gujarati ASR filler stripping, quick hashtag autocomplete (`#feed`, `#health`, `#transition`), and category-prioritized past note suggestions anchored cleanly above the IME.
5. **Dual-Mode Validation Banners:**
   - **Red Hard Block Banner:** Stops save (`Save` disabled), scrolls screen automatically to the invalid field, vibrates `50ms`, explains biological rule clearly.
   - **Amber/Yellow Soft Warning Banner:** Allows intentional save via explicit `[Override & Save]` checkbox/button (e.g., yield variance `> 30%`, backdated event `> 30d`).
6. **Toast / Snackbar System (`UI-FEEDBACK-TOAST`) & 10-Second Batch Rollback:**
   - Success (`Cow Saved ✓`), Rich Data (`Saved: 24.5L • ₹1,102`), Neutral Gray Offline Toast (`"Sync Paused — Saved Safely Offline"` — never alarming Red on normal offline drops), Undo Context (`Alert Dismissed [UNDO]` 5s window), and **10-Second Batch Operation Rollback** (`"Batch Updated 42 cows [UNDO]"` backed by an in-memory pre-mutation `BatchRollbackSnapshot`). Night Vision adapts to `#1A0000` red background.
7. **Empty States, Chart Thresholds & Widget-Level Recovery:**
   - **No Animals Yet:** Illustration + `"Start by adding your first animal"` + pulsing Orange CTA `[Add First Animal]`.
   - **No Active Alerts:** Celebration checkmark (`🎉 "Your herd is completely up to date"`).
   - **No Search Results:** Crossed magnifying glass + phonetic tips + `[Clear Filters]`.
   - **Financial Charts Minimum Gate:** Hides broken empty plots until sufficient points exist (`"Add 5 income or expense records to unlock financial graphs"`).
   - **Complex AI Offline Lock & Widget Retry:** Replaces failed AI calls with an honest `"Internet needed"` card + Offline EVP fallback, and wraps heavy charts/widgets in isolated error boundaries offering localized **`[Tap to Reload]`** without crashing the screen.
   - All empty states ship localized (`gu`/`hi`/`en`), and **Milk Calculator (0 Calves)** offers `[Enter Manually]` or `[Add Calves]`.
8. **Gestures & Bulk Selection Mode:**
   - **Pull-to-Refresh (`PullToRefreshBox`):** Online triggers immediate delta sync + cache invalidation; Offline runs local Room integrity/alert recalculation without false network error popups.
   - **Long-Press on Animal Card:** Opens Bottom Sheet Context Menu (*View Profile*, *Record Heat*, *Log Milk*, *Vaccinate*, *Change Status*).
   - **Long-Press on Activity/Alert Card:** Enters Multi-Select Toolbar Mode (`"3 selected"` header + `[Delete Selected]`, `[Snooze Selected]`, `[Export]`).
   - **Scroll-to-Error & State Restoration:** Form submit failures scroll smoothly via `BringIntoViewRequester` to the first invalid field; back navigation preserves `LazyColumn` scroll positions.
9. **Skeleton Loaders & Lazy Pagination (`Paging 3`):** Fixed-height `72.dp` / `80.dp` grey shimmer placeholders prevent layout shifts during initial hydration (`< 300ms` local FTS/Room query); lists page smoothly for 500+ animal commercial herds.

---

## 7. Complete Screen Inventory & Jetpack Compose Route Map (70 Destinations)

Combining V8.0's 47 core screens with V11.4.6–v12.0.0.3 additions (Transition Tracker, Livestock Insurance, Select Category + Calculator, Conflict Courtroom, Batch Camps):

| # | Route Key (`@Serializable` NavDestination) | Category | Primary Purpose & Key Components |
|---|---|---|---|
| 1 | `OnboardingWelcomeRoute` | Onboarding | Language (`gu`/`hi`/`en`), Brand Hero, Thermal/Field-First intro |
| 2 | `OnboardingAuthRoute` | Onboarding | Google Sign-In (`CredentialManager`) or Continue Offline Mode |
| 3 | `OnboardingFarmProfileRoute` | Onboarding | Owner Name (Req), Farm Name, Village/District/State, Herd size |
| 4 | `OnboardingDataSetupRoute` | Onboarding | Start Fresh (`Quick Add First Animal`), JSON/CSV Import, or Interactive Tour |
| 5 | `DashboardRoute` | Primary Tab 1 | 7 Herd/Insurance Count Cards, Maternity Watchlist, 3x2 Fertility Grid, Top 6 Urgent Alerts, Activity Timeline, AI Insights, Incomplete Records badge |
| 6 | `AnimalsListRoute` | Primary Tab 2 | Active / Archived Tabs, Filter Bar, `72.dp+` Cards with `80.dp` Photo + Alert Dot |
| 7 | `AnimalProfileRoute(animalId)` | Primary Detail | Header (Tag, Photo, Breed, 0–100 Health Score) + 8 Accordion Cards (`INS` Card 8) + Lineage links |
| 8 | `MilkRecordsListRoute` | Primary Tab 3 | Bi-Monthly Sold-First Ledger, Daily Shift Entry, TopAppBar Co-op PDF Import, Waste & Milk Curves |
| 9 | `FinanceDashboardRoute` | Primary Tab 4 | Monthly Income vs Expense (Vico Charts), *Udhar* Pending Payouts, Profitability KPIs |
| 10 | `AiChatRoute(contextRoute?, animalId?)` | Header `✨` / Optional Tab 5 | Context-aware Gemini chat + RAG pending queue + Suggestion chips + Offline Assistant fallback |
| 11–12 | `AddEditAnimalRoute(animalId?, prefill?)`, `AnimalStatusChangeRoute(animalId)` | Herd Forms | Quick vs Detailed toggle, AI/Offline Name Generator, Girth Weight Estimator, Sold/Deceased/Transferred + OTP Farm Transfer |
| 13–14 | `CustomGroupsRoute`, `AnimalLineageTreeRoute(animalId)` | Herd Utility | Group tagging (Barn A / High Yielder), multi-gen Dam/Sire pedigree view |
| 15–18 | `ShowAllAlertsRoute`, `DismissedAlertsArchiveRoute`, `ShowAllActivitiesRoute`, `ConflictCourtroomRoute` | Monitoring | All **24 alert types**, 1-yr dismissal archive, master timeline (18 types), side-by-side multi-device sync conflict merge UI |
| 19–22 | `HeatListRoute`, `AiRecordsListRoute`, `PregnancyListRoute`, `CalvingListRoute` | Breeding Lists | Filterable breeding logs, PD pending badges, `<36h` Split-AI markers, `>=36h` Universal Auto-Fail history |
| 23–26 | `HeatFormRoute`, `AiServiceFormRoute`, `PdTestFormRoute`, `CalvingFormRoute` | Breeding Forms | `<AnimalSelect/>` preset-filtered, calf auto-onboard on calving |
| 27–28 | `EventsCalendarRoute`, `CloseUpWatchlistRoute` | Calendar & `V11.10` | Unified Breeding+Health calendar; `V11.10` Close-Up `Day -26` Feed + `Day -21` Slide-to-Confirm + 3s Report Issue (optional `-21..+21d` log) |
| 29–30 | `PregnancyLossFormRoute(animalId)`, `PregnancyLossDetailRoute(lossId)` | Prolapse & `PLM` | 7 loss types, Uterine Prolapse Red Emergency overlay, Retained Placenta 18h, Brucellosis Quarantine |
| 31–34 | `VaccinationListRoute`, `DewormingListRoute`, `DehorningListRoute`, `HealthTreatmentListRoute` | Health Lists | Compliance status, chronic mastitis tracker, active milk withdrawal countdowns |
| 35–39 | `VaccinationFormRoute`, `BatchHealthCampRoute`, `DewormingFormRoute`, `DehorningFormRoute`, `HealthTreatmentFormRoute` | Health Forms | Individual & 50+ Batch Camp writer, 7-dose calf deworming, buffalo/150d dehorning guard, `MAX()` withdrawal lock calc |
| 40–41 | `MedicineInventoryRoute`, `QuarantineListRoute` | Biosecurity | Stock levels & open-vial auto-deduction, isolated animals & bio-clearance timers |
| 42–43 | `BreedingHistoryRoute(animalId)`, `HealthHistoryRoute(animalId)` | Animal Histories | Per-lactation reproductive cycles; chronological clinical & withdrawal ledger |
| 44–46 | `BiMonthlyMilkFormRoute`, `IndividualMilkBatchFormRoute`, `MilkPdfImportReviewRoute` | Milk Entry & PDF | Bi-monthly/daily Sold-First entry, 305-day lactation curves, SMS Paste, CameraX CLAHE OCR & Spatial `(X,Y)` PDF review |
| 47–52 | `AllTransactionsRoute`, `AddEditTransactionRoute`, `SelectCategoryRoute`, `CategoryManagementRoute`, `DebtsUdharRoute`, `FeedStockRationsRoute` | Finance, *Udhar* & Feed | Item-first `#hashtag` parser, Custom Arithmetic Keypad, 2-depth Category Tree + Merge/Icon Picker, *Udhar* Debts, Feed Stock |
| 53–57 | `InsurancePoliciesRoute`, `InsurancePolicyFormRoute(policyId?)`, `PolicyDetailRoute(id)`, `InsuranceClaimFormRoute(policyId?)`, `ClaimDetailRoute(id)` | Insurance (`v3.3`) | Gov/private livestock policies, 11-char IFSC & photo proof, forward-only death/injury claims |
| 58–60 | `ReportsHubRoute`, `FinancialReportViewerRoute(type)`, `OperationalReportViewerRoute(type)` | Reports | **5 Financial + 5 Operational + 6 Advanced Reports + 4 Logs**, offline `PdfDocument` + CSV/ZIP share |
| 61–64 | `GlobalSearchOverlayRoute`, `FilterBottomSheet`, `EvpKnowledgeBaseRoute`, `AiHistoryAndSavedRoute` | Search & Knowledge | Text/Voice/QR overlay with `All | Animals | Health | Finance` scope chips, last-10 DataStore recent searches (`30d` auto-evict + `[Clear History]`), live Quick Suggestions (`Active Milking Cows (N)`, `Overdue Vaccinations (N)`), slide-in Filter/Sort sheet, EVP offline JSON viewer, AI chat archive |
| 65–70 | `SettingsHubRoute`, `FarmProfileSettingsRoute`, `AlertPreferencesRoute`, `QuickActionsCustomizeRoute`, `BackupAndDriveRoute`, `DataHealthRapidFixRoute` | Settings (**18 Cats**) | **18 Settings categories**, 4-Layer SAF/Drive Backup + 300KB Media Manager, Data Health & Conflict Courtroom, Trusted Devices & Crash Recovery |

---

## 8. Onboarding & First-Time Progressive Guidance

1. **Step 1 — Language First (`WelcomeScreen`):** Select **ગુજરાતી (Gujarati)**, **हिन्दी (Hindi)**, or **English** before any text or auth prompt appears.
2. **Step 2 — Identity & Cloud Choice:** Prominent **"Continue with Google (Fastest & Free Cloud Sync)"** via Jetpack `CredentialManager`, paired with **"Use Offline on This Device"** (full Room capability; later Google Sign-In merges local Room data seamlessly).
3. **Step 3 — Farm Profile (`2 Fields Required`):** Owner Name (Required), Farm Name (Optional, defaults to `"<Owner>'s Dairy Farm"`), Village / Taluka / District / State (for localized weather/vaccine seasonal schedules & regional pricing defaults).
4. **Step 4 — Data Launchpad:**
   - **Add Your First Animal** (launches Quick Entry `< 15s` flow)
   - **Import Backup** (JSON / CSV via Android Storage Access Framework `OpenDocument`)
   - **Interactive Guided Tour** (4 spotlight cards covering Herd/Milk KPIs & Sold-First math, 64.dp Orange FAB, Traffic-Light Alerts, and 4-Tab Nav + ✨ AI Trigger).
5. **Post-Onboarding Progressive Help (`SYS-HELP-CONTEXT`):**
   - **First-Visit Section Spotlights:** 1 dismissible callout per major tab on first open.
   - **Days 1–7 "Did You Know?" Tips:** Daily rotating tip banner covering offline Voice Search, Backups, and Long-Press FAB.
   - **Screen-Specific AI Chips:** Opening AI Chat from Animal Profile auto-loads *"When should I breed Ganga?"* / *"Is Ganga profitable?"*; opening from Finance loads *"Analyze feed cost trends"*.
