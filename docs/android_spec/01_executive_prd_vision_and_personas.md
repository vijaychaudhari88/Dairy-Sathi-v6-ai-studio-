# Chapter 01 — Executive PRD, Vision, Personas & Security Model

**Sources Consolidated:** `11.4.6` (§1, §8, §9), `Dairy Sathi Master PRD.md`, `Dairy Sathi Master PRD 2.md`, `Dairy Sathi App Product Requirements.md`, `Dairy Sathi Project Summary.md`, `Dairy Sathi Technical Specification Document.md`, `Outline 100.md`, `dairy_sathi_web_master_list.md` (§H, §I).

---

## 1. Product Vision & Philosophy

### 1.1 Product Identity
- **App Name:** **Dairy Sathi** (*તમારા ડેરીનો સાથી* — Your Dairy Companion)
- **Launcher Title (Play-Compliant):** `Dairy Sathi` (11 chars; no emojis, ALL CAPS, or promotional buzzwords)
- **Target Geography & Context:** Modeled for small-to-medium dairy farmers in rural Gujarat (e.g., Banaskantha district / cooperative *mandli* workflows) managing **5–50 animals** (cows and buffaloes), applicable across Indian dairy farms.
- **Pedagogical & Design Philosophy ("Vedanta Chaya" & "Field-First"):** Transition the farmer from memory-based or paper-notebook tracking to active, data-informed herd management with minimal cognitive friction, zero recurring software cost, and absolute reliability in bright sunlight, dark 4 AM cattle sheds, wet/gloved hands, and 2G/offline rural networks.

### 1.2 Five Core Value Pillars
1. **100% Offline-First Authority:** All daily reads, writes, breeding validations, calculations, and search operate instantaneously against on-device Room SQLite without waiting for internet connectivity.
2. **Zero-Cost Forever & Budget-Handset Architecture:** Engineered to run sustainably within Firebase free-tier limits, Firebase AI Logic quotas, zero paid SMS/Cloud Functions dependencies, and a balanced **Cloud-Hybrid Android footprint (`<= 25 MB` APK / `< 250 MB` peak RAM on 2–4 GB phones)** rejecting multi-GB edge LLMs (`CF-17`).
3. **Deterministic Math, Assisted Intelligence:** All biological dates, lactation yields, milk revenue, Cost of Production (COP), and Profit Per Animal (PPA) are calculated deterministically in Kotlin; Gemini AI is strictly an advisor, extractor (OCR), and explainer—never a calculator.
4. **Vernacular-First Accessibility:** Gujarati (`gu`), Hindi (`hi`), and English (`en`) are first-class native string resources (`values-gu/`, `values-hi/`, `values/`) using authentic rural husbandry terminology rather than literal machine translations.
5. **Proactive Biological Safety:** Automated 6-category validation firewall, **24 client-computed alert types** (Base 14 + Insurance 2 + Pregnancy Loss/Prolapse 5 + Close-Up `V11.10` 2 + Brucellosis Quarantine 1), milk-withdrawal food-safety locks, and pregnancy-loss auto-reversion protect herd health and income.

---

## 2. Target User & Animal Personas

### 2.1 Human User Personas
1. **Primary Farmer (Owner-Operator, e.g., Rameshbhai, age 32–55):**
   - Owns 8–25 cows/buffaloes; pours milk morning and evening at the village cooperative dairy (*mandli*).
   - Uses a budget-to-midrange Android smartphone (3–4 GB RAM) in direct sun and at 4:30 AM in low-light sheds.
   - Comfortable with WhatsApp, voice notes, and visual icons; prefers single-tap choices, numeric steppers, and voice/photo entry over long typing.
2. **Co-Operator / Family Member (Spouse or Son, Shared Device or Second Phone):**
   - Records evening milk receipts, feed purchases, and household consumption on a second phone or home tablet using the same farm account.
   - Needs real-time sync indicators and conflict protection when editing overlapping records.
3. **Veterinarian / AI Technician (Indirect Stakeholder):**
   - Reads the farmer's animal timeline, calving/AI dates, active medication withdrawal windows, and health history during barn visits.

### 2.2 The Animal Lifecycle Persona
Every cow or buffalo is tracked as a living state machine with unique identity (`animal_id`), optional 12-digit NDDB ear tag (`tag_number`), colloquial name (`name`), lineage (`mother_id`, `father_id`), species (`Cow` / `Buffalo`), breed, gender, acquisition source (`Born` / `Purchased` / `Gift` / `Transferred`), biological age group, production stage, and reproductive stage.

---

## 3. Multi-Language & Localization Architecture (i18n)

### 3.1 Language Priority & Strict Fallback Cascade
1. **Supported Locales:** Gujarati (`gu`, default), Hindi (`hi`), English (`en`).
2. **Runtime Language Switching:** Instant in-app locale switching via Jetpack DataStore + `AppCompatDelegate.setApplicationLocales(...)` without app restart or data loss; syncs `preferred_language` to the `farmers` profile in Firestore.
3. **Strict Resource Fallback Cascade:** `Selected Language (gu/hi)` → `Hindi (hi, if gu missing)` → `English (en)` — never displays raw string keys.
4. **Native Rural Terminology:** Uses domain-accurate Gujarati/Hindi terms (e.g., *પાડી / વાછરડી* vs *વાછરડો*, *વેતર / ગરમી* for heat, *ગાભણ* for pregnant, *વિયાણ* for calving, *ખોળ / કપાસિયા* for concentrate feed).

### 3.2 Regional Formatting & Layout Cushions
- **Indian Numbering System:** All currency and large counts format using Lakhs and Crores (`₹1,23,456.00` via `en-IN` / `gu-IN` `NumberFormat`) rather than Western thousands/millions.
- **Date & Time Display:** Strictly `DD/MM/YYYY` and 12-hour `hh:mm a` (e.g., `22/12/2026`, `05:30 AM`) in UI; stored internally as UTC `Instant` + local offset metadata.
- **Text Expansion Cushion:** Gujarati and Hindi strings expand 20–30% horizontally and require extra vertical line-height for conjuncts and vowel signs (*matras*). All Compose buttons, chips, and tabs must allow `maxLines` expansion or fluid width without clipping at up to `200%` system font scale.
- **Strictly LTR Layout (`android:supportsRtl="false"`):** Per explicit product scoping (`02 §4.3`), regional languages (`gu`/`hi`/`en`) lock left-to-right alignment permanently (`RTL/Urdu variants excluded`), while Compose screens still use clean `Start`/`End` padding tokens and `Icons.AutoMirrored`.

---

## 4. Zero-Cost Sustainability Budgets & Resource Quotas

| Resource Layer | Free-Tier Ceiling | Target Capacity (50–100 Farms) | Engineering Enforcement Strategy |
| :--- | :--- | :--- | :--- |
| **Firestore Storage** | 1 GiB | 500–800 MB | Normalized schema, compressed thumbnails/local media, 24-month auto-archive to cold archive tables |
| **Firestore Reads** | 50,000 / day | 30,000–40,000 / day | Room local-first reads (0 cloud reads for UI), `query_cache` (tiered TTLs 2m–30d), delta sync listeners |
| **Firestore Writes** | 20,000 / day | 15,000–20,000 / day | Zero stored alert computed fields (`46,500` writes/month saved), `WriteBatch` for animal summaries, WorkManager 2 AM audits (0 Cloud Functions) |
| **Gemini AI Calls** | 1,500 RPD / 60 RPM | ~15–20 avg req/farm/day | 4-tier Fair-Share Priority Queue, 97% token-compressed context summaries, bundled 30-day delta-refreshed EVP JSON, static offline FAQ/calculators |
| **Push / SMS Costs** | $0 | $0 | In-app polling + local Android `NotificationManager` / `WorkManager` reminders; zero paid SMS OTP (`CredentialManager` Google Sign-In) |

---

## 5. Single-User Multi-Device Access, Security & Privacy

### 5.1 Single-Account Multi-Device (SUMD) Model
- **One Account Per Farm:** Authenticated via **Google Sign-In (`GetSignInWithGoogleOption`)** through Jetpack `CredentialManager` and Firebase Auth.
- **Unlimited Concurrent Devices:** Farmer's phone, family tablet, or temporary replacement device can sign into the same Google account concurrently with full read/write access and zero complex RBAC overhead.
- **Multi-Device Awareness Banners:** When incoming Firestore deltas show another `device_last_modified` edited the active record within 5 minutes, display a non-blocking banner (*"Edited on [Device Name] 2 mins ago"*) and live update snackbar.

### 5.2 Session Persistence & Inactivity Guard
- **No Forced Short-Term Timeout:** Farmers working offline for days/weeks must never be locked out of their local Room database.
- **90-Day Inactivity Re-Auth:** Track `last_active_at` locally; if zero app opens or interactions occur for **90 consecutive days**, prompt fresh Google Sign-In on next launch while keeping all local Room data intact until sign-in completes.

### 5.3 "Shoulder Surfing" & Critical Action Protection
- **App Switcher Blur (`FLAG_SECURE` / Obscure Overlay):** Optional (and recommended default in Settings → Security) `WindowManager.LayoutParams.FLAG_SECURE` or Compose privacy veil when backgrounded so neighbors/bystanders cannot read financial totals in Android Recents.
- **Header Financial Privacy Mask (`₹****`):** One-tap eye icon in the top bar toggles masking of all rupee amounts across Dashboard, Animal Profile, and Finance screens while showing the app to visitors.
- **Optional Local App PIN Lock:** 4-digit on-device PIN (stored salted/hashed in EncryptedSharedPreferences / Android Keystore) with a custom `60.dp` numeric keypad and 15-minute background auto-lock option.
- **Multi-Step Guard for Destructive Actions:**
  - *Permanent Delete / Factory Reset:* Impact summary (linked records count) → Google Re-authentication (`CredentialManager`) → Type exact Ear Tag (for animal) or `"DELETE ALL DATA"` confirmation phrase → Automatic pre-wipe JSON safety backup export via SAF before wipe.
  - *Full Data Export:* Optional password-protected ZIP or encrypted JSON warning before exporting sensitive financial/vendor data.

---

## 6. User Onboarding & "First 5 Minutes" Experience

1. **Screen 1 — Welcome & Language Selector:** Instantaneous trilingual toggle (`ગુજરાતી` / `हिन्दी` / `English`) at the top + 3 swipeable value-prop cards (*Offline Milk & Expense Ledger*, *Smart Breeding & Dry-Period Alerts*, *Field-First Night & Sunlight Modes*).
2. **Screen 2 — Google Sign-In Gate:** Clean single-button **Continue with Google** (`GetSignInWithGoogleOption`) + silent auto-sign-in attempt (`GetGoogleIdOption`) on returning installs, paired with an optional *"Use Offline on This Device"* preview path (all Firestore cloud sync & multi-device features remain gated behind Google Sign-In per `CF-02`). Once authenticated, immediately pulls existing cloud farm data if present, or launches Farm Setup for new farms.
3. **Screen 3 — Farm Profile Setup:**
   - *Mandatory:* Owner Name (`full_name`).
   - *Optional / Smart Defaults:* Farm Name, Village, Taluka, District (default `Banaskantha`), State (`Gujarat`), Dairy Cooperative Member toggle + *Mandli* name, approximate herd size slider, default primary species (`Cow` / `Buffalo`).
4. **Screen 4 — Data Setup Pathways:**
   - **Start Fresh (Add First Animal)** → Opens Quick Entry Animal Form.
   - **Restore from Backup (JSON)** → Launches Android Storage Access Framework (`OpenDocument`) picker, validates schema version, and restores records.
   - **Take Quick Tour** → Launches the 4-step interactive spotlight tutorial.
5. **4-Step Interactive Spotlight Tutorial:** Highlights (1) Dashboard Herd & Fertility KPIs, (2) Context-Aware 64.dp Orange FAB (+ 1000ms long-press 12-tile Quick Grid), (3) Traffic-Light Alerts Bell & Archive, and (4) 4-Tab Bottom Navigation (`Home`, `Herd`, `Milk`, `Finance`) + Top Bar `✨ AI` Trigger — with optional Android `TextToSpeech` voice narration in the selected language and a one-tap Skip/Exit control.
6. **Global Crash Safety & Emergency Offline Export:** Uncaught Compose/Coroutine errors route to a safe Recovery Boundary screen offering **1-tap Emergency JSON Database Dump via SAF** without requiring normal ViewModels or network access.
