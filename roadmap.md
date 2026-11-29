# Cloud persistence
- [x] Rename removable platform branding and project-owned paths to Triage without breaking required integrations; verify the app.
- [x] Connect private account-owned patient storage and sign-in (accounts only, no responder profiles).
- [x] Preserve offline patient intake and sync queued updates on reconnect.
- [x] Verify registration, reload, transport updates, and account isolation.

# Firebase AI connection
- [x] Add the supplied public Firebase web registration with environment overrides.
- [x] Verify a real cloud SITREP response from the 12-casualty drill through the configured cloud Gemini lane.

# Modular incident workspace
- [x] Give Patient Intake, Bedside AI Triage, Live Incident Board, Pediatric Dosage Calculator, and Regional Command dedicated routes and navigation.
- [x] Preserve shared patient selection, network mode, offline persistence, and AI results while moving between modules.
- [x] Verify module routing and the intake-to-bedside workflow in the preview.

# AI Studio mobile rebuild prompt
- [x] Deliver a detailed native Android and iPhone prompt using Expo/React Native, preserving the existing Aegis workflows and offline-first behavior.

# Native Android source publication
- [x] Inspect the uploaded Android archive and check for private credential files.
- [x] Rewrite the standalone Android README to match the implemented offline and cloud behavior.
- [x] Upload the Android source to the existing public `johnovyegodwin/Triage-Mobile` repository.
- [x] Verify all 77 uploaded files and the revised README against the checked local package.
