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
- [x] Inspect the Android archive, check for private credential files, and revise its standalone README.
- [x] Add `Triage-Mobile.zip` itself to `field-aegis-rescue-network` and verify its checksum.
- [x] Add the Android source under `mobile/` in `field-aegis-rescue-network` so GitHub lists Kotlin alongside the web languages.

# Native Android launch action
- [x] Add and verify a fixed, animated Android action across every module.
- [x] Replace the website link with the uploaded `Triage-Mobile.apk`, hosted at a stable URL with no expiry so it covers the requested 10-year availability.
- [x] Collapse the Android action to the phone icon on Bedside, expanding on hover, focus or tap, so it no longer covers the assessment button.
