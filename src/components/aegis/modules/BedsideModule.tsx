import { Link } from "@tanstack/react-router";
import { ArrowRight } from "lucide-react";
import { useIncident } from "@/components/aegis/incident-context";
import { ModuleHeader, Panel, Telemetry, TRI_BORDER, TRI_CLS, lbl, sel_ } from "@/components/aegis/shared";
import { contraindications, TRIAGE_LABEL, type Transport } from "@/lib/triage";
import { cn } from "@/lib/utils";

export function BedsideModule() {
  const {
    mode,
    patients,
    sel,
    selectPatient,
    storage,
    bedside,
    busy,
    saveError,
    setSaveError,
    analyse,
  } = useIncident();

  return (
    <div className="space-y-5">
      <ModuleHeader
        number="02 · Assess"
        title="Bedside AI Triage"
        description="Review one casualty's clinical rationale, medication safety alerts, transport state, and AI-assisted bedside actions."
        actions={
          <Link to="/incident-board" className="inline-flex items-center gap-2 rounded-lg border border-border bg-surface px-3 py-2 text-xs font-semibold text-muted-foreground transition-colors hover:text-foreground">
            Incident board <ArrowRight className="size-3.5" />
          </Link>
        }
      />
      <Panel
        title="Selected casualty"
        aside={
          <select
            aria-label="Bedside patient"
            className={cn(sel_, "max-w-56 text-xs")}
            value={sel?.id ?? ""}
            onChange={(event) => selectPatient(event.target.value)}
          >
            {patients.map((patient) => (
              <option key={patient.id} value={patient.id}>{patient.tag} · {patient.age}y · Team {patient.team}</option>
            ))}
          </select>
        }
      >
        {sel ? (
          <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1.15fr)_minmax(320px,0.85fr)]">
            <div>
              <div className={cn("grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 rounded-xl border border-border border-l-4 bg-surface p-4", TRI_BORDER[sel.triage])}>
                <div className="min-w-0">
                  <div className="font-display text-4xl font-bold tracking-wider">{sel.tag}</div>
                  <div className="truncate text-sm text-muted-foreground">{sel.age}y · {sel.weightKg}kg · Team {sel.team} · {sel.symptoms}</div>
                </div>
                <span className={cn("rounded-lg px-3 py-1.5 text-xs font-bold uppercase tracking-wider", TRI_CLS[sel.triage])}>{TRIAGE_LABEL[sel.triage]}</span>
              </div>
              <div className="mt-3 grid grid-cols-3 gap-2 sm:grid-cols-6">
                {([
                  ["HR", sel.vitals.hr],
                  ["SBP", sel.vitals.sbp],
                  ["DBP", sel.vitals.dbp],
                  ["SpO₂", sel.vitals.spo2],
                  ["RR", sel.vitals.rr],
                  ["GCS", sel.vitals.gcs],
                ] as const).map(([label, value]) => (
                  <div key={label} className="rounded-lg border border-border bg-surface px-2 py-3 text-center">
                    <div className="text-[10px] uppercase tracking-wider text-muted-foreground">{label}</div>
                    <div className="font-mono text-lg font-semibold tabular-nums">{value}</div>
                  </div>
                ))}
              </div>
              <h3 className={cn(lbl, "mb-2 mt-5")}>START rationale</h3>
              <ul className="space-y-2 text-sm">
                {sel.rationale.map((reason) => <li key={reason} className="flex gap-2"><span className="text-neon">▸</span>{reason}</li>)}
              </ul>
              <div className="mt-5 grid gap-3 sm:grid-cols-3">
                <div className="rounded-lg border border-border bg-surface p-3">
                  <div className={lbl}>Injuries</div>
                  <div className="mt-1 text-sm">{sel.injuries.join(", ") || "None recorded"}</div>
                </div>
                <div className="rounded-lg border border-border bg-surface p-3">
                  <div className={lbl}>Allergies</div>
                  <div className="mt-1 text-sm">{sel.allergies.join(", ") || "None recorded"}</div>
                </div>
                <div className="rounded-lg border border-border bg-surface p-3">
                  <div className={lbl}>Current meds</div>
                  <div className="mt-1 text-sm">{sel.meds.join(", ") || "None recorded"}</div>
                </div>
              </div>
              <label className={cn(lbl, "mt-5 block max-w-sm")}>
                Transport status
                <select
                  aria-label="Patient transport status"
                  className={cn(sel_, "mt-1 block w-full text-sm")}
                  value={sel.transport}
                  disabled={!storage.ready}
                  onChange={async (event) => {
                    setSaveError(null);
                    try {
                      await storage.persist({ ...sel, transport: event.target.value as Transport });
                    } catch {
                      setSaveError("Transport update could not be saved. Please retry.");
                    }
                  }}
                >
                  {(["AWAITING", "GROUND", "AIR", "TREATED_ON_SITE"] as Transport[]).map((transport) => (
                    <option key={transport} value={transport}>{transport.replaceAll("_", " ")}</option>
                  ))}
                </select>
              </label>
              {saveError && <p role="alert" className="mt-3 text-sm text-destructive">{saveError}</p>}
            </div>
            <div className="rounded-xl border border-border bg-surface/60 p-4">
              <h3 className="font-display text-sm font-semibold uppercase tracking-[0.16em]">Clinical safety &amp; AI assessment</h3>
              <div className="mt-4 space-y-2">
                {contraindications(sel).map((alert) => (
                  <div key={alert.text} className={cn("rounded-lg border px-3 py-2 text-sm font-medium", alert.level === "critical" ? "border-t-red/40 bg-t-red/10" : "border-t-yellow/30 bg-t-yellow/5")}>
                    {alert.level === "critical" ? "⛔" : "⚠"} {alert.text}
                  </div>
                ))}
                {contraindications(sel).length === 0 && <div className="text-sm text-muted-foreground">No drug contraindications or allergies flagged.</div>}
              </div>
              <button
                onClick={() => analyse(sel)}
                disabled={busy}
                className="mt-4 w-full rounded-lg border border-primary/50 bg-primary/10 px-4 py-2.5 text-xs font-bold uppercase tracking-[0.16em] text-primary transition-colors hover:bg-primary/20 disabled:opacity-60"
              >
                {busy ? "Running…" : "Run AI bedside assessment"}
              </button>
              {bedside && <pre className="mt-3 whitespace-pre-wrap rounded-lg border border-border bg-surface p-3 font-mono text-xs leading-relaxed">{bedside.text}</pre>}
              <Telemetry mode={mode} result={bedside} />
            </div>
          </div>
        ) : (
          <div className="py-10 text-center">
            <p className="text-sm text-muted-foreground">Select a casualty from the incident board to begin bedside triage.</p>
            <Link to="/incident-board" className="mt-4 inline-flex items-center gap-2 text-sm font-semibold text-primary">Open incident board <ArrowRight className="size-4" /></Link>
          </div>
        )}
      </Panel>
    </div>
  );
}
