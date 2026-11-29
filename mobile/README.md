# Aegis Triage — Native Android

Aegis Triage is an offline-first emergency field-care and mass-casualty incident-command app for Android. It is built with Kotlin and Jetpack Compose and runs as a native application, not a WebView or a wrapper around the web version.

The app includes the **Operation Faultline** drill: an M6.9 earthquake in Sector 4 with 12 preloaded casualties. Responders can register and assess casualties, calculate pediatric doses, manage transport, and produce a regional incident report while connectivity is unavailable. Google sign-in, private cloud synchronization, and cloud Gemini assistance are available when online.

> **Clinical verification notice:** This is a drill and decision-support application for trained responders. Always confirm actual weight, allergies, contraindications, and certified local medical protocols before treatment or medication administration. It does not replace professional judgment, emergency dispatch, or certified clinical training.

## How the app works

The six modules share one live incident state. Moving between screens preserves the selected casualty, network mode, local records, pending writes, synchronization status, and latest AI result.

| Module | Function |
| --- | --- |
| **00 · Command — Incident Operations** | Shows casualty totals, current field status, the intake-to-command workflow, and links to every module. |
| **01 · Capture — Patient Intake** | Records team, age, weight, ambulatory status, vital signs, injuries, allergies, medication, and symptoms. A live preview shows the deterministic triage result before registration. Supported devices can use Android speech recognition for symptom dictation after microphone permission is granted. |
| **02 · Assess — Bedside AI Triage** | Shows the selected casualty's triage category and rationale, vital signs, injuries, allergy and medication alerts, and transport disposition. The bedside assessment action produces either a cloud response or an honest local-protocol result. |
| **03 · Track — Live Incident Board** | Lists the casualty registry with filters for triage category, transport status, and vital-sign stability. Selecting a casualty opens that person in Bedside. |
| **04 · Calculate — Pediatric Dosage Calculator** | Uses the entered weight or an age-based estimate to calculate seven weight-based emergency medication doses with per-kilogram rules and absolute maximum doses. |
| **05 · Coordinate — Regional Command** | Aggregates casualties by team and triage category, allocates casualties to four reference hospitals without exceeding available capacity, builds an ordered air/ground transport queue, and generates a five-section SITREP. |

## Offline Field and Online Uplink

The network control is an application-mode selector. Real device connectivity is checked separately before cloud synchronization or cloud inference.

### Offline Field

- START/JumpSTART-style triage, contraindication checks, pediatric dosing, casualty tracking, transport updates, hospital allocation, transport ordering, and local SITREP generation run on the device.
- Bedside assessments and SITREPs use the **Local Protocol Engine**. The current Android on-device AI probe reports Gemini Nano as unsupported; the app does not claim that Gemini Nano generated these responses.
- The AI orchestrator does not call its cloud gateway in Offline Field mode.
- Patient changes are saved locally first and remain available after reopening the app.
- Records created while signed out remain in the guest scope and are not uploaded.

### Online Uplink

- A responder can sign in with Google through Jetpack Credential Manager and Firebase Authentication. Anonymous account creation is not used.
- When the responder is signed in and usable internet is available, eligible patient records synchronize to Cloud Firestore.
- Bedside assessments and regional SITREPs call cloud Gemini through Firebase AI Logic. No Gemini API key is packaged in the APK.
- Firebase App Check is initialized before the interface and Firebase calls.
- A cloud timeout, empty response, unavailable service, or other cloud failure returns the Local Protocol Engine result. Telemetry identifies the result as **rules/local**, not as a successful cloud or on-device AI response.

## Deterministic clinical and coordination rules

### Triage

The local triage engine is a drill-oriented START/JumpSTART-style implementation:

- Ambulatory, breathing, and able to follow commands: **Minimal · Green**.
- Apnoea after airway repositioning, or no pulse with unresponsiveness: **Expectant · Black**.
- Abnormal respiration, compromised perfusion, altered mental status, hemorrhage with hypotension, or inhalation injury with desaturation: **Immediate · Red**.
- Otherwise, a non-ambulatory casualty without an Immediate criterion: **Delayed · Yellow**.

Every result includes the findings that produced the category.

### Safety checks

Allergy, current-medication, vital-sign, and injury rules produce visible critical or warning alerts. Checks include opioid and penicillin allergies, latex and sulfa warnings, anticoagulation, hypotension, respiratory compromise, severe hypertension, hemorrhage, burns, and related medication cautions.

### Pediatric doses

Weight-based calculations include epinephrine IV/IO, epinephrine IM, fentanyl IN, ketamine IV, midazolam IN, tranexamic acid IV, and a normal-saline bolus. Calculated amounts are capped at the protocol maximums. The displayed result must still be verified against the actual patient and local protocol.

### Regional coordination

Hospital allocation considers severity, vital signs, trauma level, burn-unit availability, pediatric suitability, travel time, and remaining beds. Capacity is bounded; casualties beyond available beds remain in a holding queue. The transport queue prioritizes Immediate and Delayed casualties and assigns air or ground modality from the deterministic severity and travel rules.

## Local storage, accounts, and synchronization

- **Room/SQLite** stores patient JSON in `patient_cache`, keyed by account scope and patient ID.
- Each record has a unique revision, pending flag, and update timestamp.
- Guest and signed-in account records are isolated. One account cannot read another account's local or cloud records.
- Guest records never transfer automatically at sign-in. The responder must explicitly choose **Save N local records to my account**.
- Every edit is saved locally before cloud synchronization.
- Pending writes are cleared only after Firestore acknowledges the same revision. Failed writes remain queued for retry.
- A newer local edit cannot be marked synchronized by an older cloud acknowledgement.
- Downloaded cloud records do not overwrite records with pending local edits.
- Account changes invalidate in-flight synchronization so stale completions are discarded.
- Firestore security rules deny access by default and restrict patient records to their authenticated owner.

The 12 drill casualties are bundled separately from user edits and merged into the visible registry at runtime. The initial drill contains 6 Immediate, 2 Delayed, 3 Minimal, and 1 Expectant casualty.

## Project structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                 # App Check, local storage, sync, connectivity, and UI startup
├── data/
│   ├── ai/                         # Cloud gateway, local fallback, and AI orchestration
│   ├── firebase/                   # Google auth, Firestore, and App Check
│   ├── local/                      # Room database, repository, and patient JSON codec
│   ├── network/                    # Real Android connectivity monitoring
│   └── sync/                       # Revision-aware synchronization coordinator
├── domain/
│   ├── data/                       # Operation Faultline drill records
│   ├── engine/                     # Triage, contraindication, pediatric, and regional rules
│   └── model/                      # Patient, triage, transport, and AI models
└── ui/
    ├── components/                 # Shared native Compose components
    ├── navigation/                 # Module destinations
    ├── screens/                    # Six application modules
    ├── state/                      # Shared incident state and actions
    └── theme/                      # Tactical visual system and bundled fonts

firestore.rules                     # Owner-scoped cloud access rules
firestore.test.js                   # Firestore security-rules tests
```

## Requirements

- Android Studio with Android SDK 36
- A JDK supported by Android Gradle Plugin 9.1.1
- Gradle 9.3.1, or an equivalent compatible Gradle installation
- Android 7.0/API 24 or later on the target device
- Google Play Services for Google sign-in on a physical device
- A Firebase Android app for authentication, Firestore, AI Logic, and App Check

The archive contains Gradle wrapper properties but not the `gradlew` scripts or wrapper JAR. Use a compatible system Gradle installation, or generate the wrapper in Android Studio before using `./gradlew` commands.

## Firebase configuration

1. Create or select a Firebase project and register the Android application ID from `app/build.gradle.kts`.
2. Download the Firebase-generated `google-services.json` and place it at `app/google-services.json`. This private local configuration file is not included in the source archive.
3. Update `firestore_database_id` and `recaptcha_site_key` in `app/src/main/res/values/firebase_applet_config.xml` for the Firebase project. Update the named database in `firebase.json` as well when deploying the supplied rules.
4. Enable Google as a Firebase Authentication sign-in provider.
5. Register the debug or release signing certificate SHA-1 in the Firebase Android app settings.
6. Create the configured Firestore database and deploy `firestore.rules`.
7. Enable Firebase AI Logic and App Check for the application. Debug builds use the debug App Check provider; release builds use the configured reCAPTCHA provider.
8. Keep signing keystores, store passwords, key passwords, and App Check debug tokens out of version control.

For local debug signing, the build expects `debug.keystore` in the repository root. Android Studio can create a debug certificate, or an existing local debug keystore can be copied there. The file is gitignored.

Release signing reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from the environment. The default keystore path is `my-upload-key.jks`; do not commit it.

## Build and test

From the project root:

```bash
# Compile the debug APK
gradle :app:assembleDebug

# Run the JUnit and Robolectric tests
gradle :app:testDebugUnitTest
```

The JVM tests cover clinical rules, exact dose caps, drill totals, hospital capacity, AI-source reporting, local persistence, revision acknowledgement, failed-write retention, guest import, account isolation, and navigation state.

The Firestore rules tests require Node.js, the Firebase CLI, `@firebase/rules-unit-testing`, and a running Firestore emulator on port 8085:

```bash
# Install the test dependency locally
npm install --no-save @firebase/rules-unit-testing firebase

# Start the emulator in a separate terminal
firebase emulators:start --only firestore

# Run the security-rules tests
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

The security tests cover unauthenticated denial, owner create/read/update/delete, cross-account denial, owner-filtered queries, spoofed ownership, unexpected fields, invalid values, immutable ownership fields, and future timestamps.

## Important limits

- The current source does not implement Gemini Nano inference. Offline generated guidance is deterministic Local Protocol Engine output.
- Cloud AI and cloud synchronization require a correctly configured Firebase project and real connectivity.
- Hospital names, capacities, travel times, and Operation Faultline casualty records are drill data, not live dispatch or hospital feeds.
- Speech dictation depends on device speech-recognition support and microphone permission.
- No clinical output should be used without verification by a qualified responder under certified local protocols.
