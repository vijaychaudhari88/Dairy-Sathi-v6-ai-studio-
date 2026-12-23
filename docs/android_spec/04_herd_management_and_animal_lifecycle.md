# Chapter 04 — Herd Management & Animal Lifecycle Specification

**Authoritative Baseline:** V11.4.6 (`TSD` Sections 20–28, 64, 78–80, 91; `09. ref handoff v9` Screen 3; `5. Validation Rules`; `web_master_list` R–T)  
**Target Native Stack:** Kotlin, Jetpack Compose Material 3, Room SQLite (`AnimalEntity`, `animals_fts` `@Fts5`, `DeletionMetadataEntity`, `FormDraftEntity`), ML Kit Barcode/QR (`Play Services` / bundled), CameraX + `PickVisualMedia`, Firebase AI Logic (`Firebase.ai`).

---

## 1. Animal Master Entity & Core Classification System

Every animal on the farm is anchored by `AnimalEntity` (`animals` table) using a locally generated, collision-free **20-character base62 Firebase Auto-ID (`animalId`)** (8 chars timestamp + 12 chars 72-bit random entropy) so newborn/purchased cattle can be created completely offline without server ID collisions.

### 1.1 Immutable Core Biology (`Species` & `Gender`)
Both `species` and `gender` are **locked immediately after animal creation** if any dependent records exist (Category A / F integrity lock), because changing them invalidates gestation math (`280d` vs `310d`), dehorning eligibility, and female-only production logs:

| Species Enum | Scientific Classification | Gestation Period | Standard Dry Period | Supported Predefined Breeds (Filterable + Searchable + `"Other - Custom"`) |
| :--- | :--- | :---: | :---: | :--- |
| **`COW`** | *Bos taurus* / *Bos indicus* | **280 days** | 60–75 days (`75d` alert anchor) | **Indigenous:** `Gir`, `Kankrej`, `Sahiwal`, `Red Sindhi`, `Tharparkar`, `Rathi`<br>**Exotic:** `Holstein Friesian (HF)`, `Jersey`<br>**Crossbred:** `HF Cross`, `Jersey Cross`, `Desi / Mixed` |
| **`BUFFALO`** | *Bubalus bubalis* | **310 days** | **90 days** | `Murrah`, `Jaffarabadi`, `Mehsani (Mehsana)`, `Banni`, `Surti`, `Nili-Ravi`, `Pandharpuri`, `Desi / Mixed` |

- Top 3 regional Gujarat breeds (`Gir`, `Kankrej`, `HF Cross` for Cows; `Murrah`, `Mehsani`, `Jaffarabadi` for Buffaloes) float to the top of the breed autocomplete dropdown when farm location is Gujarat.

### 1.2 Automated Age Category State Machine
`ageGroup` (`CALF`, `WEANER`, `HEIFER`, `YOUNG_BULL`, `BULL`, `ADULT`) is derived deterministically in Kotlin from `dateOfBirth` + `gender` + `totalCalvings` / `lactationNumber` using `serverNormalizedNow`:

| Age / Condition | Gender | Computed `ageGroup` | Automated Transition Trigger |
| :--- | :---: | :--- | :--- |
| **0 – 6 months** (`0..182d`) | Male / Female | **`CALF`** | Auto-transitions to `WEANER` at 7 months |
| **7 – 12 months** (`183..365d`) | Male / Female | **`WEANER`** | Auto-transitions to `HEIFER` (F) or `YOUNG_BULL` (M) at 13 months |
| **13+ months** & `totalCalvings == 0` & `lactationNumber == 0` | Female | **`HEIFER`** | **Never auto-upgrades by age!** Upgrades to `ADULT` (`Cow`/`Buffalo`) **strictly upon first `CalvingRecord` save** (or purchased `lactationNumber > 0`) |
| `totalCalvings >= 1` OR `lactationNumber >= 1` | Female | **`ADULT`** (`Cow`/`Buffalo`) | Permanent adult classification |
| **13 – 24 months** (`366..730d`) | Male | **`YOUNG_BULL`** | Auto-transitions to `BULL` at 25 months |
| **25+ months** (`731d+`) | Male | **`BULL`** | Permanent adult male classification |

### 1.3 Production Stage State Machine (Females Only)
Males and `CALF`/`WEANER` animals have `productionStage = NOT_APPLICABLE`. Adult females support **orthogonal biological dimensions** that can overlap when valid:

- **Lactation Axis (Mutually Exclusive):** `MILKING` vs `DRY` (plus temporary `RECENTLY_CALVED` sub-badge for **Days 0–7 post-calving**).
- **Reproductive Axis (Mutually Exclusive):** `OPEN` vs `INSEMINATED` (pending PD) vs `PREGNANT` (PD+ confirmed) vs flagged `isBarrenFlag = true` (`> 120–150` days open) / `repeatBreederFlag = true` (`>= 3` failed AIs or pregnancy losses).
- **Valid Overlaps:** `MILKING + PREGNANT` (standard mid-lactation) and `DRY + PREGNANT` (pre-calving rest).
- **Heifer Constraints:** Heifers (`lactationNumber == 0`) may only hold `OPEN`, `INSEMINATED`, `PREGNANT`, or `BARREN` — **Category A Hard Block** forbids assigning `MILKING` or `DRY` to a Heifer.

| Triggering Event | Automatic Stage & Field Mutations |
| :--- | :--- |
| **Calving Recorded** | `lactationNumber += 1`, `totalCalvings += 1`, `ageGroup = ADULT`, `productionStage = MILKING`, `isPregnantConfirmed = false`, `currentLactationStartDate = calvingDate` (`DIM = 0`), sets **7-day `Recently Calved`** UI badge. If calf onboarded, spawns new `AnimalEntity` with `motherId = dam.animalId`. |
| **PD Test = Positive** | `isPregnantConfirmed = true`, calculates `expectedCalvingDate` (`aiDate + 280d` Cow / `+310d` Buffalo). |
| **Dry Period Phase 3 (Day 0)** | Auto-transitions `MILKING -> DRY`, blocks routine individual milking until reopened/calved, schedules Close-Up transition tracking. |
| **Pregnancy Loss Recorded** | Terminates active pregnancy (`isPregnantConfirmed = false`), increments `lifetimePregnancyLossCount`, cancels dry-off countdown (`dryEndedEarly` if already dry), resets to `OPEN` unless surviving twin confirmed (`isTwinPregnancy && survivingTwinConfirmed`). |
| **New Heat or AI (`>= 36h` post-AI)** | Universal AI Auto-Fail (`v12.0.0.3 rev` / `CF-B01`): auto-fails prior pending AI, animal remains `OPEN`/`INSEMINATED`. |

---

## 2. Dual-Identification System, Barcode/QR & Cultural Naming

Dairy Sathi bridges formal cooperative/government traceability with rural farmer familiarity via the **Dual-Identifier Display Standard**: `"Name (TagNumber)"` (e.g., `"Ganga (GJ-101)"` or `"Ganga"` if tagless).

### 2.1 Ear Tag Number (Formal Immutable Identifier)
- **Requirement:** Optional at Quick Creation (recommended before Insurance Policy creation).
- **Accepted Formats & Masking:**
  - **NDDB / INAPH 12-Digit Govt Tag:** `^\d{12}$` (stored raw or hyphenated, displayed/masked cleanly in Compose as `XXXX-XXXX-XXXX`, e.g., `3400-1562-9843`).
  - **Farm / Cooperative Alphanumeric Tag:** Up to **20 chars**, forced uppercase `[A-Z0-9-]`, e.g., `GJ-101`, `MH-2025-045`.
- **Global Farm Uniqueness:** Unique across **all statuses (`ACTIVE`, `SOLD`, `DECEASED`, `TRANSFERRED`)** within `farmerId` (checked async on field blur `< 200ms` via Room index). Category E Hard Block prevents duplicate tags with a clickable link to the existing animal profile.
- **Post-Creation Immutability & "Lost Tag / Re-tagging" Workflow:**
  - Standard Edit Profile keeps `tagNumber` **locked/read-only** so receipts, QR labels, and historical audit links never silently break.
  - **Re-tagging Workflow (`Profile -> More -> Retag Lost Tag`):** Requires re-authentication/PIN confirmation + explicit warning (`"Old QR labels stop working"`). Moves old tag into `previousTagsJson` (`List<String>`), writes new `tagNumber`, logs `"Tag changed from 101 to 205 (Reason: Lost Tag)"` in `activities`, and **indexes all `previousTagsJson` in `animals_fts`** so searching/scanning an old ear tag still resolves to the animal!
- **ML Kit Barcode/QR & RFID Readiness:**
  - Tapping the camera/scan icon inside Global Search or Add Animal launches CameraX + ML Kit Barcode Scanner supporting **1D (`Code 128`, `Code 39`)** and **2D (`QR Code`, `Data Matrix`)** government tags (`dairysathi://animal/{animalId}` or raw tag string).
  - Reserved `rfidHex: String?` field in `AnimalEntity` supports Bluetooth/USB HID external LF/UHF RFID readers injecting keystrokes directly into the tag box.
- **Clipboard & Tag Pill UI:** Amber/gold high-contrast pill (`Tag` icon + `Roboto Mono` digits); single tap copies tag number to Android clipboard with haptic tick.

### 2.2 Animal Name & Cultural Naming Engine
- **Constraints:** `2–50 characters` supporting Gujarati (`ગુજરાતી`), Hindi (`हिन्दी`), and English Unicode, digits, spaces, and hyphens. Unique among **`ACTIVE` animals only** (deceased/sold animal names like `"Lakshmi"` may be reused across generations).
- **Quick-Add Auto-Fallback:** If the farmer leaves Name blank in Quick Mode while providing a Tag Number (or selects Quick auto-name), the app assigns `[Species] #[seq]` (e.g., `"Cow 4"`) so every animal always has a human label.
- **AI Cultural Name Suggestions (`"Suggest Name ✨"`):**
  - Available in **Add Animal Form** and **Calving Form** (independent buttons for *Calf 1* and *Calf 2* when twins occur, asking Gemini for paired names like *"Luv & Kush"* / *"Riddhi & Siddhi"*).
  - **Online Path (`Firebase.ai`, Tier 4 Priority Queue):** Sends *only* non-PII attributes (`species`, `gender`, `breed`, `colorMarkings`, `currentDate/festival/season`, `district/state`, `appLanguage`, `motherName?`, and user theme preferences from Settings) -> receives `5–8` native-script names + cultural meaning via `Schema.obj` JSON (e.g., *"ગૌરી (Gauri) — દેવી પાર્વતીનું નામ"*). User taps `[Use This Name]` or `[Generate More]`.
  - **Offline Path (`ai_name_bank`):** Local JSON asset seeded with **100 culturally curated names (50 Male, 50 Female)** across 5 taxonomies (*Deities*, *Sacred Rivers/Nature*, *Auspicious Qualities*, *Physical Traits like Kali/Gori*, *Festivals*). **WorkManager refreshes this 100-name seasonal bank silently every 15 days at 02:00 AM** when online (`Settings -> AI Features` provides manual `[Update Name Bank Now]` + theme checkboxes).

---

## 3. DOB Resolution, Confidence & Lactation-Based Age Estimation

Every animal records `dateOfBirth: LocalDate` paired with `dobSource` and a **5-dot Visual Confidence Indicator**:

| Entry Method | `dobSource` Enum | Calculation Rule | Confidence UI | Profile Age Display |
| :--- | :--- | :--- | :---: | :--- |
| **A. Exact Date Picker** | `ACTUAL` | Farmer picks verified birth date (`<= today` and `>= today - 25 years`) | `●●●●● High` | `"3y 2m"` |
| **B. Age Group Quick Select** | `AGE_GROUP_ESTIMATE` | Midpoint back-calculation:<br>• `Calf (0–6m)` -> `-3 months`<br>• `Weaner (7–12m)` -> `-9 months`<br>• `Heifer (13–24m)` -> `-18 months` *(immediately breeding-eligible `>= 15m`)*<br>• `Adult (25+m)` -> `-36 months` | `●●●○○ Medium` | `"~1y 6m (est.)"` |
| **C. Lactation-Based Estimation (Purchased Cows/Buffaloes)** | `LACTATION_ESTIMATE` | Reconciled baseline (`L = lactationNumber >= 1`):<br>• **Minimum Legal / Validation Floor (Cat A):** `minAgeMonths = 24 + ((L - 1) * 12)` *(blocks `L >= 1` if DOB < 24m, or `Heifer` + `L >= 1`)*<br>• **Biological Estimate for DOB Backfill:** `Cow: 27 + ((L - 1) * 13) months`; `Buffalo: 36 + ((L - 1) * 15) months` | `●●●○○ Medium` *(Low if L > 8)* | `"~4y 5m (est. from 3rd lact.)"` *(auto-refines confidence note on next farm calving)* |

---

## 4. Add / Edit Animal Form (`Quick Entry` vs. `Detailed Entry`)

- **Top Segmented Toggle:** `[🚀 Quick Entry]` (Default, remembered per user in `user_preferences.formEntryMode`) vs `[📋 Detailed Entry]`. Switching toggles sections in place without losing entered values.
- **Draft Auto-Save (`FormDraftEntity`):** Every keystroke persists to `form_drafts` (`draftId = "ANIMAL_CREATE:new"`) so incoming calls or switching tabs never drops partially filled data.
- **Quick Entry (4–6 Visible Fields, target `< 15 seconds`):**
  1. `Name OR Tag Number` (plus `"Suggest Name ✨"` & Barcode/QR scan icon).
  2. `Species` (`Cow` / `Buffalo` large toggle cards).
  3. `Gender` (`Female` / `Male` large toggle cards).
  4. `Breed` (Searchable chip/dropdown; can auto-default to `"Desi / Mixed"` if Quick Mode skip enabled in settings).
  5. `Exact DOB OR Age Group chip` (`Calf`/`Weaner`/`Heifer`/`Adult`).
  6. `Current Production Stage chips` *(only visible if Female & age >= 13m)*: `Milking` / `Dry` + `Pregnant` / `Open` + quick helper (*"Months Pregnant 1–9"* or *"Approx Last Calving Date"* which triggers System Auto-Generation of placeholder history).
- **Detailed Entry (All Quick Fields + 6 Expandable Sections):**
  - **Acquisition & Date of Entry:** `dateOfEntry` (`<= today`, `>= dob`), `howAcquired` (`BORN`, `PURCHASED`, `GIFT`, `TRANSFERRED`).
  - **Parentage (Lineage):** `Mother` (`<AnimalSelect/>` filtered to Female adults/archived mothers; optional `Unknown (Purchased)` if orphaned calf) + `Father/Sire` (`<AnimalSelect/>` filtered to Farm Bulls **OR** free-text external AI Bull/Straw ID).
  - **Physical Traits & Girth-Tape Live Weight Calculator:** `currentWeightKg`, `weightLastRecorded`, `colorMarkings`, plus optional inline **Tape Estimator** (`Heart Girth in inches` + `Body Length in inches` -> Schaeffer formula $\frac{\text{Girth}^2 \times \text{Length}}{300 \times 2.2046}\text{ kg}$, tagged `weightSource = GIRTH_TAPE_EST`).
  - **Purchase & Financial Link *(if `PURCHASED`)*:** `purchasePrice (₹)`, Seller Name/Contact, plus **Purchased Fast-Track Checkboxes** (§5).
  - **Group Assignment:** Searchable dropdown mapped to `custom_groups_list` + inline `"Create new group 'X'?"` action.
  - **Media (Up to 5 Photos — BYOS v3.5.0 Tier):** Photo Picker (`PickVisualMedia`) or CameraX with cow/buffalo viewfinder overlay guide; compressed client-side to **`<= 1600px` max edge, WebP 88% (`~300 KB ±50 KB`)** stored under the 500 MB local LRU Media Manager + `1.5 KB (48×48)` Firestore micro-thumbnail, 1 marked `primaryPhotoUrl`. *(OCR receipts use compact `<= 80 KB` grayscale).*
  - **Notes:** 500-char counter + voice-to-text button.
- **Post-Save Flow:** Writes `AnimalEntity` + updated `animals_fts` index + `ActivityEntity` (`18 types`) + (`WriteBatch`/SyncQueue Tier 2) -> shows 5-sec **Undo** snackbar + Post-Submit Action Sheet (`[Add Another Animal]`, `[Record Heat / Vaccine]`, `[View Profile]`).

---

## 5. Purchased Animal 7-Day Grace Period & Grandfathered Records System

### 5.1 7-Day (168-Hour) Setup Grace Period
Activated automatically when `howAcquired == PURCHASED` (`purchaseGraceUntil = dateOfEntry + 168h`):
1. **Validation Relaxation:** Temporarily suspends Category D (Missing Prerequisite) hard blocks so farmers can record an external calving or dry-off without a preceding AI record, backfill retrospective dates, or omit dam/sire lineage.
2. **Proactive Reminder:** Day 5 push/in-app alert: *"Setup period ending in 2 days — complete animal history for [Name]"*. Auto-expires cleanly at hour 168.
3. **Purchased Calf Exceptions:** Calves purchased at `> 60 days` suppress urgent red overdue-dehorning alarms; adult purchases never trigger retroactive dehorning alerts.
4. **4 Fast-Track Onboarding Flows:**
   - **Flow A — Purchased Pregnant (`"Already Pregnant"`):** Prompts approximate months pregnant (`1–9`) or expected calving date -> creates placeholder `AiRecordEntity` (`isGrandfathered = true`, `isExternal = true`) + positive `PregnancyTestEntity`, sets `isPregnantConfirmed = true`, and starts Dry-Off & Calving countdowns immediately.
   - **Flow B — Purchased with Calf (`"Recently Calved / Calf at Foot"`):** Creates backdated `CalvingRecordEntity`, spawns a linked Newborn `AnimalEntity` (`motherId = dam.animalId`), sets `productionStage = MILKING` & `DIM`, and links `lactationNumber >= 1`.
   - **Flow C — Purchased Dry / Lactating (`"Previous Lactation History"`):** Reveals `Manual Lactation Override` (`1..15`) + optional `Last Calving Date` -> computes Lactation-Based Age Estimation (§3) and initializes DIM or Dry period cleanly.
   - **Flow D — Purchased Orphaned Calf:** Permits `motherId = null` on a calf/weaner without validation error; Profile Basic Info renders *"Mother: Unknown (Purchased)"*.
5. **Financial Handshake:** Entering `purchasePrice > 0` atomically creates an Expense `TransactionEntity` under **`Animal Acquisition > [Species] Purchase`** (`isAutoGenerated = true`). Changing `howAcquired` later from `PURCHASED` to `BORN` prompts the user to void/delete that purchase expense.

### 5.2 Grandfathered Records Protocol (*Tolerance vs. Compliance*)
At **Day 8 (post-grace expiration)** or after a major app schema migration:
- **Auto-Flagging:** Nightly integrity audit scans incomplete placeholder/backfilled rows and stamps `isGrandfathered = true`, `gracePeriodExpired = date`, `missingFieldsJson`, `userVerifiedComplete = false`.
- **Non-Blocking Daily Operations:** Farm operations (adding today's Milk, Heat, AI, Vaccination, or Calving) **succeed normally** even when referencing a grandfathered ancestor record; nightly integrity audits exclude `isGrandfathered` placeholders from Category D false-positive alerts.
- **Strict Edit Gate:** Opening a grandfathered record for editing **revokes leniency** — `"Save"` stays locked until all mandatory fields for that form are filled (or the placeholder is deleted).
- **UI Badging (Provenance Transparency):**
  - Profile Header: Shopping Cart badge (`Purchased`) + Yellow `"⚠️ X historical records need review [Review]"` / `"Setup Grace Period: X days left"` banner.
  - Timeline Badges: **Blue Diamond 🔹 (`External/Estimated`)**, **Rewind Icon ⏪ (`Backfilled`)**, **`📦 Grandfathered (Needs Review)`**.
- **Data Health Wizard (`Settings -> Data Health -> Grandfathered Records`):** 4 non-coercive resolutions: *(1) Complete Later*, *(2) Review & Complete Missing Fields*, *(3) `[Mark as Accurate]`* (`userVerifiedComplete = true`), *(4) `[Delete Placeholder]`*.
- **Analytics Isolation:** Excluded from **Conception Rate / Services per Conception** (*disclaimer: "Verified records only"*), while **included** in Financial P&L and Health medical history.

---

## 6. Herd Exit State Machine, Archived Animals & Restoration

"Preservation-First" design keeps sold, deceased, and transferred cattle out of daily active counts while retaining lifetime ROI, breeding analytics, and offspring pedigree trees indefinitely.

| Status Enum | Trigger & Modal Inputs | Atomic Side Effects (Room `WriteBatch`) |
| :--- | :--- | :--- |
| **`ACTIVE`** | Default on birth/purchase/restore | Included in Herd counts, Alerts, Search priority, Dropdowns |
| **`SOLD`** | **Sale Wizard:** `Sale Date` (`<= today`, `>= last recorded event`), `Sale Price (₹ >= 0)`, optional `Buyer Name`/`Contact`, `Reason` (`Low Yield`/`Infertility`/`Age`/`Cash Need`/`Surplus`/`Cull`). *If Pregnant:* asks `"Confirm sale includes unborn calf?"` -> terminates pregnancy cleanly. | Sets `status = SOLD`, auto-creates Income `TransactionEntity` (`Animal Sales > [Species] Sale`), auto-dismisses all pending alerts (`system_auto_archive`), closes active lactation/dry countdown, writes `ANIMAL_STATUS_CHANGE` activity + Insurance policy `CANCELLED` prompt, shows **10s Undo** toast. |
| **`DECEASED`** | **Death Protocol:** `Death Date`, `Cause` (`Disease`/`Accident`/`Old Age`/`Calving Complication`/`Unknown`/`Other`), optional linked Health Episode & Disposal method. Confirmation dialog required. | Sets `status = DECEASED`, locks all future biological/milk writes, closes lactation, calculates final Age at Death, auto-dismisses all alerts, triggers **Orphan Nursing Calf Check** *(if active calf `< 6m`: prompt "Assign foster mother or bucket feeding")*, and detects active `InsurancePolicyEntity` -> **`[Start Insurance Death Claim]`** deep link! |
| **`TRANSFERRED`** | **Transfer Modal / Digital Farm-to-Farm OTP Transfer:** `Transfer Date`, `Destination/Recipient` (required), `Reason` (`Farm Relocation`/`Temporary Loan`/`Family Gift`), OR **`[Generate 6-Digit Digital Transfer Bundle]`** (exports `.dsanimal` JSON/QR via SAF/Share containing biological Lineage, Breeding, Vaccination, Deworming & Health history while **strictly stripping seller purchase price, P&L, vendor names, and insurance data**; recipient Dairy Sathi phone verifies 6-digit handoff PIN before importing). | Sets `status = TRANSFERRED`, suspends alerts, retains full pedigree links, creates zero financial income. |
| **Soft Deleted (`isDeleted = true`)** | **Delete Protection Gate:** Clicking Delete scans linked rows (`247 activities, 3 offspring...`) and nudges primary button **`[Archive Instead]`**. Selecting **`[Delete Permanently]`** requires typing the exact `tagNumber` (or animal name if tagless) + PIN/re-auth. | Enforces **30-day Recursive Soft Delete** via `DeletionMetadataEntity` (hides animal + all child rows for 30 days inside `Recently Deleted`, with `[Restore with Records]` before hard purge). |

### 6.1 Archived Herd Screen & Restoration Engine
- **Screen:** Second tab on Herd screen (`[Active]` | `[Archived]`) with summary header (Total Sold / Deceased / Transferred, Total Sale Value, 12-Month Mortality %), desaturated grayscale cards, `⚪` gray dot, `[SOLD - ₹45,000]` / `[DIED]` stamps, and filter/sort controls.
- **Read-Only Archived Profile:** Shows banner *"This animal is [Status]. Restore to Active to add new records."* Parentage links from active offspring open Archived Profiles cleanly in read-only mode.
- **Restoration (`[Restore to Active]`):**
  - Restoring `SOLD` detects linked Sale Income transaction and prompts: **`[Delete Sale Income Transaction]`** (mistaken entry) vs **`[Keep Transaction]`** (animal returned / deposit kept).
  - Restoring `DECEASED` shows safety warning confirmation.
  - Clears `statusChangeDate`, resets `status = ACTIVE`, and invokes the **Alert Engine** to regenerate any overdue vaccinations/dry-off/heat alerts immediately.

---

## 7. Individual Animal Profile (`Screen 3` — 8-Card Progressive Disclosure)

**Route:** `AnimalProfileRoute(animalId: String)` — Top-level detail hub reachable from Herd List, Dashboard Alerts, Global Search, Barcode Scan, or Offspring/Parent pedigree links.

### 7.1 Compact Parallax Header & Key Stats Grid
- **Top App Bar:** Back navigation + breadcrumb (`"Animals > Ganga"`), `Search` (scoped to this animal's history), `AI Sparkle ✨` (pre-loaded with this animal's RAG summary), Notification bell, and `More (⋮)` (15 Context-Aware Quick Actions).
- **Identity Zone:**
  - `80.dp` Circular Photo (with full-screen zoom viewer + Add/Change photo sheet; fallback species icon SVG) + `12.dp` Alert Status Dot overlay (`🔴 Red Urgent`, `🟡 Yellow Upcoming`, `🟢 Green Clear`, `⚪ Gray Archived`).
  - **Primary Row:** `Name` (`24.sp` Bold; long-press quick-edit) + `(TagNumber)` (`18.sp` Mono; tap-to-copy) + role badges (`[🛒 Purchased]`, `[☣️ QUARANTINED]` persistent red banner if `quarantineFlag == true`, `[Recently Calved]`).
  - **Secondary Row:** `"Gir • Female ♀ • 3y 2m"` + Age confidence indicator.
- **Key Stats Grid (`2x2` Compact / `4-Column` Tablet):** `Status` (Green Active / Gray Archived), `Current State` (color badge e.g. Pregnant/Milking/Dry/Open), `Lactation` (`Lactation 3` or `Not Bred`), and **`Group` chip** (tappable -> jumps to Herd List filtered to that group!).

### 7.2 Eight Expandable Accordion Cards *(State Saved per Session)*

| Card # | Default State | Header Summary & Key Content | Interactive Actions & Drill-Downs |
| :--- | :---: | :--- | :--- |
| **1. Current Status** | **Always Expanded** *(Locked open)* | **Adapts dynamically by Role:**<br>• **Breeding Female:** Fertility badge + Lactation & DIM (`"Lactation 3 • 120 DIM"` color-coded `0–100` Green / `101–200` Blue / `201–305` Yellow / `305+` Red), Expected Calving countdown (if pregnant), Open Days (`60–90` Green / `91–120` Yellow / `121+` Red) + Next Heat range (`±2d`), Dry Period countdown, Milk 7-day trend (`↑/→/↓`).<br>• **Male (`Young Bull`/`Bull`):** Purpose (`Breeding`/`Draft`/`Fattening`), sired offspring count, health status.<br>• **Calf/Weaner:** Mother deep link, weaning countdown, growth weight gain (`kg/day`), Dehorning status (`28–56d` Green / `57–84d` Amber / `85–150d` Red; Cow calves only; `>150d` & Buffaloes hard-blocked). | Context buttons at bottom: `[Record Heat]`, `[Add AI]`, `[Record Calving]`, `[Record Dehorning]`, `[Update Weight]`, `[Update Status]` |
| **2. Active Alerts** | **Auto-Expanded if `>0` alerts** *(Hidden if `0`)* | Up to 5 priority-striped cards (`4.dp` Red/Orange/Yellow bar), computed `daysOverdue`, and snooze/dismiss/quick-fix icons. | `[View All Alerts for This Animal]` (if 5+) |
| **3. Basic Information & Lineage** | **Default Expanded** | All 14 master fields: Name (quick edit), Tag (locked + copy), Species, Breed (`🧬` if crossbreed), Gender, DOB + Confidence, Date Joined, Acquired + Purchase Price, Weight + Girth-Tape Estimator, Color/Markings, **Tappable `Mother (Dam)` link**, **Tappable `Father (Sire)` link** (or *"External bull"*), Group chip, Notes + **Interactive Multi-Gen Pedigree Tree viewer**. | `[Edit All Information]`, `[Export Profile (PDF/CSV/JSON)]`, `[Farm Transfer Bundle]` |
| **4. Breeding History** | **Default Collapsed** | Summary header (`"3 calvings • 75% success • Last calved Aug 1"`). Includes Repeat Breeder banner, Pending Lab badge (`PLM`), 4-stat summary grid (`AI Attempts`, `Successful`, `Success Rate %`, `Calves Born`) + last 5 Heat/AI/PD/Calving/Loss entries. | `[View Complete Breeding History]` (Full screen grouped **By Lactation Cycle** with filters & PDF/CSV export) |
| **5. Health History** | **Default Collapsed** | Summary header (`"18 vacc • 12 deworm • 3 issues • ₹12,450"`). Inside: **0–100 Health Score Circular Gauge** (Base-100 Deduction Engine + 5-Factor summary per `CF-HL04`) + 12-month Vico trend chart + Collapsible AI Health Insights ✨ + Active Withdrawal indicator + Last 5 entries. | `[View Complete Health History]` (Grouped **By Category** or **Chronological**, with optional AI health summary PDF export) |
| **6. Offspring** | **Conditional & Collapsed** *(Hidden if `0` calves)* | Summary (`"3 calves (2F, 1M)"`). Lists every calf with photo, status, on-farm/sold location, and milk-yield comparison vs dam. | Tap calf -> **Offspring Profile** (`Animals > Dam > Offspring`); `[Analyze Genetic Performance ✨]` AI button; `[Export Offspring List]` |
| **7. Activities Timeline** | **Default Collapsed** | Filter tabs (`All`, `Health`, `Breeding`, `Financial`, `Insurance`, `Status`), timeline search, date headers (`Today`/`Yesterday`/`This Week`/`Earlier`), initial load 6–10 items + infinite scroll (`+20`). | Tap row -> Activity Detail popup (`[View Record]`, `[Edit]`, `[Delete]`); `[Export Timeline]` |
| **8. Livestock Insurance (`INS v3.3.0`)** | **Conditional / Default Collapsed** | Active policy badge, insurer, Sum Insured (`₹`), coverage icons, immutable `earTagSnapshot`, premium due countdown, and open/settled claims list. | `[Add Policy]`, `[Record Premium]`, `[File Claim]` |

### 7.3 Context-Aware Quick Actions (15 Actions via Top `⋮` & Profile FAB)
`1. Record Heat` *(F `>= 13m`, Active, Open)* • `2. Add Insemination` *(F `>= 15m`, Open)* • `3. Record Calving` *(F Pregnant)* • `4. Add Vaccination` *(Active)* • `5. Add Deworming` *(Active)* • `6. Record Dehorning` *(Cow Calf `<= 150d`, not dehorned)* • `7. Add Health Record` *(Active)* • `8. Record Milk` *(F Milking)* • `9. Update Photo` • `10. Change Status` *(Active)* • `11. Edit Details` • `12. Delete Animal` *(separated by divider, red danger style)* • `13. Add Insurance Policy` *(Active, `INS`)* • `14. File Insurance Claim` *(Active Policy, `INS`)* • `15. Record Pregnancy Loss` *(Pregnant, Dry, or Open w/ positive PD `<= 310d`, `PLM`)*.

---

## 8. Herd List Performance (`1000-Cow Rule`) & 3-Tier Custom Groups

### 8.1 Virtualized Herd Screen (`AnimalsListRoute`)
- **UI Anatomy:** Sticky header (`"My Herd (24)"` + Global Search + Filter badge + Card/Compact toggle) -> Sticky horizontal **Quick Filter Chips** (`All`, `Active`, `Cows`, `Buffaloes`, `Milking`, `Pregnant`, `Dry`, `Heifers`, `Sick`, `Alerts`) -> **`LazyColumn` (Compose keyed by `animalId`)** with **20-item incremental paging** & `shimmer` skeletons -> Context FAB (`+ Cow` -> opens Add Animal).
- **Card Design:** `56.dp` circular avatar + `4.dp` left traffic-light stripe (`Red Urgent` -> `Orange Today` -> `Yellow Upcoming` -> `Green Healthy` -> `Gray Archived`), bold Name + yellow `(Tag)` pill, Breed • Age • Stage line, plus priority context line (*Alert overdue* > *Milking L/day* > *Last activity*).
- **Default Sort & Sieve:** Default sort is **Status Urgent-First** (`Red -> Orange -> Yellow -> Green -> Gray`), switchable to `Name A-Z`, `Tag Numeric`, `Age Youngest/Oldest`, or `DIM`.
- **Long-Press Multi-Select Batch Mode:** Long-pressing any card enters Batch Mode (`"3 Selected"` header + bottom toolbar): `[Assign Group]`, `[Batch Vaccination / Deworming]`, `[Bulk Mark Sold]`, `[Export PDF]`.

### 8.2 Three-Tier Custom Group Management (`CustomGroupsRoute`)
1. **Tier 1 — System Read-Only Smart Groups (Dynamic Queries):** *Recent Mothers* (`< 30d`), *To Dry Off Soon* (`< 15d`), *Quarantined*, *Milking*, *Dry*, *Heifers*, *Calves*, *Bulls*.
2. **Tier 2 — Mutable Operational Presets (Editable/Deletable):** `Hospital / Sick Bay`, `Special Care`, `Quarantine` (pre-seeded in `farmers.customGroupsList`).
3. **Tier 3 — User Custom Groups:** Unlimited sheds/batches (e.g., `"North Shed"`, `"High Yielders"`, `"ઉત્તર શેડ"` in Gujarati), max `20 chars`, 8 high-contrast badge colors.
- **Rules:**
  - **Single-Group Constraint & Status Agnostic:** One `groupAssignment` string per animal (`animals.groupAssignment`, indexed); a `Milking` cow may sit in `Hospital` without biological conflict.
  - **Group-Level Summary Chips:** Each group card on `CustomGroupsRoute` aggregates member count, active `RED`/`ORANGE` alert badge count, and trailing 7-day daily/cow milk yield summary (`QueryCache` 5-min TTL).
  - **Safe Rename & Deletion:** Renaming cascades batch-update across `animals`; deleting a group with members forces explicit modal prompt: **`[Reassign X animals to Target Group]`** or **`[Set Unassigned]`**.

---

## 9. Herd Module Conflicts Flagged Across Documents

| Sub-ID | Discrepancy Across Docs | Authoritative Android Resolution | Source Variance Flagged |
| :--- | :--- | :--- | :--- |
| **CF-HD01** | **Lactation Age Formula** | `minAgeMonths = 24 + (L-1)*12` for **Cat-A legal validation**; species-aware `27+(L-1)*13` (Cow) / `36+(L-1)*15` (Buffalo) for **DOB estimation** | `5. Validation Rules` uses fixed `24 + (L-1)*12`; `TSD §20.3.2` example uses `18m` calving interval + `30m` first calving. |
| **CF-HD02** | **Ear Tag Post-Creation Edit** | **Locked/Immutable** in normal Edit Profile; corrected via **Retagging / Admin Unlock Flow** archiving old tags in `previousTagsJson` | `09. ref handoff v9` line 1903 allows editing Tag in general Edit Form with warning; `TSD §21` & `5. Validation Rules` strictly lock it. |
| **CF-HD03** | **Name Required vs. Name-or-Tag** | Quick Entry accepts `Name OR Tag`; if Name blank, **auto-populates `[Species] #[seq]`** so DB `name` is always non-null and Active-unique | Reconciles `TSD §22.3.1` (*Name OR Tag*) with `5. Validation Rules` (*Name required*). |
| **CF-HD04** | **Profile Permanent Delete** | Uses **30-Day Recursive Soft Delete** (`DeletionMetadataEntity`) behind `"Archive Instead"` nudge + typed Tag confirmation | `09. ref handoff v9` line 1886 stated *"no undo"*; `11.4.6 §9.3` added 30-day restore protection. |
| **CF-HD05** | **Custom Group Storage** | Hybrid: denormalized `animals.groupAssignment` + synced `farmers.customGroupsList` + typed `CustomGroupEntity` (`custom_groups`) for color/order | `TSD §91` uses string array while `TSD §27` defines `groups` table; unified here cleanly. |
