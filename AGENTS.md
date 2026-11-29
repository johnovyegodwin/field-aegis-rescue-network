<!-- LOVABLE:BEGIN -->
> [!IMPORTANT]
> This project is connected to [Lovable](https://lovable.dev). Avoid rewriting
> published git history — force pushing, or rebasing/amending/squashing commits
> that are already pushed — as it rewrites history on Lovable's side and the
> user will likely lose their project history.
>
> Commits you push to the connected branch sync back to Lovable and show up in
> the editor, so keep the branch in a working state.

## What Lovable manages

Rules outside this block are the project's own. Change the pieces below in
Lovable, not by hand. With the [Lovable MCP](https://mcp.lovable.dev)
connected, `send_message` asks Lovable to do it; otherwise ask the user to
use the editor.

- **Database.** Do not add or edit `supabase/migrations/` or `drizzle/`.
  Ask Lovable to change the schema.
- **Generated files.** Do not edit a file whose header says it is automatically
  generated.
- **AI gateway.** Keep model calls on Lovable's gateway, and keep
  `LOVABLE_API_KEY` out of browser code.
- **Connectors.** Lovable provides native connectors. `list_connectors` shows
  which are enabled; `add_connector` only returns the dashboard link. When a
  connector is enabled, calls go through the connector gateway and need
  `LOVABLE_API_KEY`. When Lovable does not provide one, users can bring their
  own key and store it in Secrets.
- **Secrets.** Lovable manages them. Do not put secret values in the repo.
<!-- LOVABLE:END -->

- Triage, contraindication, dosing and regional synthesis logic lives in deterministic `src/lib/triage.ts` — must work with zero connectivity and acts as fallback when no AI model is available.
- AI calls go through `src/lib/hybrid.ts`, imported dynamically from handlers because Firebase is browser-only: the offline lane must never open a network request (Chrome on-device model, then the deterministic protocol engine), and only the online lane reaches the cloud (Firebase AI Logic ONLY_IN_CLOUD). `src/lib/firebase.config.ts` supplies public web registration values with VITE_FIREBASE_* overrides so browser configuration is available without exposing server secrets.
- Persist user-created or edited patients through authenticated server functions and owner-scoped RLS; keep the public drill usable without sign-in so offline triage remains available.
- Use account-scoped IndexedDB caches and a revision-aware outbox for offline patient updates; remove queued writes only after Cloud acknowledges the same revision, and never automatically transfer guest data between accounts.
- Online AI lane calls Gemini server-side via src/lib/gemini.functions.ts with the GOOGLE_API_KEY secret (user's own key, chosen over built-in gateway); Firebase AI Logic is the browser fallback.
- Incident workflow uses dedicated routed modules beneath a shared IncidentProvider so navigation preserves patient selection, network mode, offline persistence, and in-flight AI results.
- Keep the auth adapter under `src/integrations/triage` and error reporting under `src/lib/triage-error-reporting.ts`; preserve generated adapter contents, vendor imports, and platform telemetry identifiers to avoid breaking sign-in and diagnostics.
