# Aegis Triage

Emergency field-care and mass-casualty incident command for responders working when connectivity fails. Two independent implementations share one clinical protocol:

- **Web app** — the browser/Chrome build in this repository, documented in the first half of this file.
- **Native Android app** — a standalone Kotlin and Jetpack Compose application, documented under [Aegis Triage (Native Android)](#aegis-triage-native-android).

Both run every critical screen with no internet at all; connected services add cloud synthesis and regional coordination on top.

> **Clinical verification notice:** Aegis Triage is a drill and decision-support application for trained responders. Always confirm actual weight, allergies, contraindications and certified local medical protocols before treatment or medication administration.

---

# Web application

Mass casualty incident command for field responders. Every screen runs without internet; connected services add regional coordination on top.

## Network state

The header toggle **Simulate Network State** switches the whole app between two lanes:

- **⚡ Offline Field** — no network calls. Triage, safety checks, dosing and reports are produced locally.
- **☁️ Online Uplink** — synthesis requests are handed to cloud Gemini, and regional coordination is enabled.

The status strip under the header states which lane is active. Each AI card carries a telemetry badge naming the engine that answered, the elapsed time, and whether the result came from the device or the cloud.

## Modules

**Overview (`/`)** — incident summary: casualty counts by triage colour, field-team distribution, transport state, and quick entry into the other modules.

**Patient Intake (`/intake`)** — admit a casualty: heart rate, blood pressure, SpO₂, respiratory rate, Glasgow Coma Scale, an injury checklist (burns, blunt trauma, hemorrhage, inhalation, fracture, penetrating), allergies, current medications, and a free-text symptom field. Submitting classifies the casualty immediately and opens them in Bedside.

**Bedside AI Triage (`/bedside`)** — the selected casualty's START/SALT category, the vitals and findings behind it, drug contraindication and allergy alerts, and transport status. "Run AI bedside assessment" returns clinical guidance from whichever lane is active.

**Live Incident Board (`/incident-board`)** — every registered casualty as a card, filterable by triage colour, transport status and vitals stability. Selecting a card opens that casualty in Bedside.

**Pediatric Dosage Calculator (`/pediatric`)** — weight-based emergency doses for the selected child, with per-kilogram rates and absolute maxima. Weight comes from the entered value or the Broselow-style age estimate.

**Regional Command (`/regional`)** — available in Online Uplink: casualty counts across teams, hospital bed load balancing, the transport priority queue (air medevac vs ground), and a generated incident command SITREP.

## Triage classification

Classification is deterministic and runs on the device. It applies the START algorithm for adults and a JumpSTART-style variant for children under 8: ambulatory and following commands → Minimal; apnoea after airway repositioning or no pulse → Expectant; abnormal respirations, compromised perfusion (HR > 120, SBP < 90, SpO₂ < 90), or GCS < 13 → Immediate; otherwise Delayed. Uncontrolled hemorrhage with hypotension and inhalation injury with desaturation are added to the rationale. Each result lists the findings that produced it.

## Safety checks

Allergy entries and current medications are matched against the casualty's vitals and injuries: opioid and penicillin allergy alerts, anticoagulation, latex and sulfa warnings, and drug-specific contraindications such as morphine in hypotension or succinylcholine after burns.

## Regional synthesis

Hospital allocation scores each casualty by triage severity, GCS, SpO₂ and blood pressure, then assigns them to a facility by trauma level, burn-unit availability, pediatric suitability and remaining beds. Transport is flagged air when the casualty is Immediate, the ground run is long, and the severity score is high; otherwise ground. The SITREP summarises situation, triage counts, transport mix, hospital load and resource requests.

## Storage

The drill opens with a pre-loaded 12-casualty scenario. Signed-in responders save and update their own records in private cloud storage; edits made offline are queued on the device and sync when connectivity and a session return.

---

# Aegis Triage (Native Android)

Offline-first emergency field-care and mass-casualty incident-command Android application built in Kotlin and Jetpack Compose for the Operation Faultline drill (M6.9 earthquake, Sector 4). It is a standalone native app — no WebView and no dependency on the web build — carrying the same triage, safety and dosing protocol.

## Operating modes

**Offline Field Mode (air-gapped)**

- Runs deterministically on-device with zero network calls: START/JumpSTART-style triage, allergy and medication contraindications, APLS/Broselow-style pediatric dosing, casualty tracking, transport disposition updates, regional hospital allocation, the priority transport queue, and the 5-section local protocol SITREP.
- Persists every field record to an account-scoped Room (SQLite) database with a revision-aware offline outbox (`scope`, `patient_id`, `payload_json`, `revision`, `pending`, `updated_at`).
- Bundles the 12 Operation Faultline drill casualties (`A-01` through `D-01`) separately from user edits, so a cold launch with no connectivity opens with the scenario ready.

**Online Uplink Mode**

- Authenticates responders with Google Sign-In through Jetpack Credential Manager (`GetSignInWithGoogleOption`). No anonymous account creation is used.
- Synchronises owner-scoped private casualty records to Cloud Firestore (`patient_records/{ownerId}_{patientId}`) only while signed in, Online Uplink is active, and Android `ConnectivityManager` reports usable internet.
- Guest records stay local and never transfer automatically on sign-in; the responder must tap **Save N local records to my account** to migrate them.
- Escalates bedside assessment and regional SITREP synthesis to cloud Gemini through Firebase AI Logic (`Firebase.ai`), secured by Firebase App Check — no Gemini API key is packaged in the APK. Any cloud or on-device unavailability falls back transparently to the Local Protocol Engine.
- Devices without Android AICore / Gemini Nano support report that honestly and execute the deterministic Local Protocol Engine.

## Modules

**00 · Command (`Incident Operations`)** — overview, workflow pipeline, field status telemetry, and module launchpad.

**01 · Capture (`Patient Intake`)** — rapid point-of-injury registration with live START preview, voice dictation (`SpeechRecognizer` with runtime `RECORD_AUDIO` permission handling), and local-first transactional save.

**02 · Assess (`Bedside AI Triage`)** — shared patient selector (default `A-02`), 3-column vitals tiles, START rationale, deterministic critical/warning contraindication alerts, a 4-way transport selector, and bedside AI with honest inference telemetry.

**03 · Track (`Live Incident Board`)** — filtering by triage, transport and vitals stability (`sbp >= 90 && spo2 >= 94 && gcs >= 14 && hr <= 120 && rr > 0`), a `shown/total` count, and tap-to-inspect navigation.

**04 · Calculate (`Pediatric Dosage Calculator`)** — on-device weight estimation and 7 capped emergency medication dose cards with an explicit on-device privacy notice.

**05 · Coordinate (`Regional Command`)** — offline uplink-unavailable guard, triage and team aggregates, 4-hospital capacity-bounded allocation, the ordered AIR/GROUND transport queue, and Cloud or Local SITREP generation.

## Build and verification

Prerequisites: Android Studio or Gradle (Kotlin DSL, `compileSdk = 36`, `minSdk = 24`), plus a provisioned `app/google-services.json` and the Firebase App Check / reCAPTCHA string resources under `app/src/main/res/values/`.

```bash
# Compile debug APK
gradle :app:assembleDebug

# Run all JUnit + Robolectric JVM tests (clinical engines, Room outbox, guest isolation, Compose navigation)
gradle :app:testDebugUnitTest

# Run Firestore security rules unit tests against the local emulator (port 8085)
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

Physical device notes:

- **Google Sign-In and cloud sync** require Google Play Services with the signed debug or release SHA-1 registered in Firebase.
- **Cloud Gemini (Firebase AI Logic)** is protected by App Check: `DebugAppCheckProviderFactory` in debug builds via the `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra, `RecaptchaAppCheckProviderFactory` in release builds using `R.string.recaptcha_site_key`.
