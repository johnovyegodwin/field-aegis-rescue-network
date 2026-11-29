# Field Aegis Rescue Network

Build Aegis Triage: an emergency field care and mass casualty incident command web application using Firebase AI Logic hybrid inference for the #BuildHybridAI hackathon.

Problem & Concept:
In earthquakes, hurricanes, wildfire evacuations, or remote paramedic dispatches, cell towers collapse and internet drops to zero. First responders must triage trauma victims under extreme time pressure with zero connectivity. Aegis Triage provides fast, on-device AI for instant bedside triage and offline medical safety, and automatically escalates to Google Cloud via Firebase AI Logic when connectivity is restored for macro-level disaster coordination.

Core Features to Build:

1. High-Contrast Tactical Incident Command Interface:
   - Rugged, dark-themed field responder UI with high legibility (MIL-STD style, clean emergency typography, neon status indicators).
   - Quick patient intake form: vitals (Heart Rate, Blood Pressure, SpO2, Respiratory Rate, Glasgow Coma Scale), injury checklist (burns, blunt trauma, hemorrhage, inhalation), and voice/text symptom field.

2. On-Device Gemini Nano Triage Engine:
   - Instant START / SALT triage categorization (Immediate/Red, Delayed/Yellow, Minimal/Green, Expectant/Black).
   - Critical bedside drug contraindication and allergy alerts.
   - Emergency pediatric dosage calculator based on estimated weight/age.
   - Runs instantly with 0ms network latency and zero internet requirement.

3. Cloud Escalation via Firebase AI Logic:
   - Aggregates casualty counts across field teams.
   - Regional hospital bed allocation & load-balancing suggestions.
   - Trauma transport priority queue (air medevac vs ground transport).
   - Incident command situation report (SITREP) generation.

4. Live Hybrid Inference Inspector & Network Simulator (Crucial for Hackathon Judges):
   - A prominent toggle in the header: "Simulate Network State" (Offline Field Mode vs Online Uplink Mode).
   - Real-time "Inference Telemetry" badge on every AI card:
     * When Offline: "⚡ Executed On-Device (Gemini Nano) | 0ms Network Latency | 100% Air-Gapped | $0 Cost"
     * When Online / Escalated: "☁️ Handed off to Cloud Gemini via Firebase AI Logic | Regional Synthesis Active"
   - Ability for judges to test both modes live and see the difference immediately.

5. Casualty Registry & Live Incident Board:
   - Filterable patient cards by triage color, transport status, and vitals stability.
   - Pre-loaded with realistic mass-casualty drill scenario data so judges have immediate test data to interact with.

This project was built with [Lovable](https://lovable.dev).

**Live app**: https://field-aegis-rescue-network.lovable.app

## Build with Lovable

Continue developing this project in the [Lovable editor](https://lovable.dev/projects/3c904f24-5b3c-4a41-a1d8-d3eadd6accc1).

- **Ship faster**: describe what you want to build and Lovable handles the code.
- **Stay in sync**: every change made in Lovable is committed straight to this repository.
- **Full ownership**: this code is yours. Push to `main` on GitHub and your changes sync back into Lovable, ready for your next prompt.

## Development

Prefer working locally? You need Node.js and npm — [install with nvm](https://github.com/nvm-sh/nvm#installing-and-updating).

```sh
git clone <this-repository-url>
cd <repository-name>
npm i
npm run dev
```
