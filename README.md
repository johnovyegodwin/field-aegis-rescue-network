# Aegis Triage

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
