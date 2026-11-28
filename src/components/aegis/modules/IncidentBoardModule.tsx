import { useState } from "react";
import { Link, useNavigate } from "@tanstack/react-router";
import { Plus } from "lucide-react";
import { useIncident } from "@/components/aegis/incident-context";
import { ModuleHeader, Panel, TRI_BORDER, TRI_CLS, sel_, stable } from "@/components/aegis/shared";
import { TRIAGE_LABEL, type Transport, type Triage } from "@/lib/triage";
import { cn } from "@/lib/utils";

type Stability = "ALL" | "STABLE" | "UNSTABLE";

export function IncidentBoardModule() {
  const { patients, selected, selectPatient } = useIncident();
  const navigate = useNavigate();
  const [filter, setFilter] = useState<{ triage: Triage | "ALL"; transport: Transport | "ALL"; stability: Stability }>({
    triage: "ALL",
    transport: "ALL",
    stability: "ALL",
  });
  const shown = patients.filter(
    (patient) =>
      (filter.triage === "ALL" || patient.triage === filter.triage) &&
      (filter.transport === "ALL" || patient.transport === filter.transport) &&
      (filter.stability === "ALL" || (filter.stability === "STABLE") === stable(patient)),
  );

  function openBedside(id: string) {
    selectPatient(id);
    void navigate({ to: "/bedside" });
  }

  return (
    <div className="space-y-5">
      <ModuleHeader
        number="03 · Track"
        title="Live Incident Board"
        description="Maintain scene-wide situational awareness. Open any casualty directly in Bedside AI Triage without losing the shared incident state."
        actions={
          <Link to="/intake" className="inline-flex items-center gap-2 rounded-lg border border-primary/40 bg-primary/10 px-3 py-2 text-xs font-semibold text-primary transition-colors hover:bg-primary/20">
            <Plus className="size-3.5" /> Register casualty
          </Link>
        }
      />
      <Panel title="Casualty registry" aside={<span className="font-mono text-xs text-muted-foreground">{shown.length}/{patients.length} shown</span>}>
        <div className="mb-5 flex flex-wrap gap-2 text-xs">
          <select
            aria-label="Filter by triage"
            className={sel_}
            value={filter.triage}
            onChange={(event) => setFilter({ ...filter, triage: event.target.value as Triage | "ALL" })}
          >
            <option value="ALL">All triage</option>
            {(Object.keys(TRIAGE_LABEL) as Triage[]).map((triage) => <option key={triage} value={triage}>{TRIAGE_LABEL[triage]}</option>)}
          </select>
          <select
            aria-label="Filter by transport"
            className={sel_}
            value={filter.transport}
            onChange={(event) => setFilter({ ...filter, transport: event.target.value as Transport | "ALL" })}
          >
            {["ALL", "AWAITING", "GROUND", "AIR", "TREATED_ON_SITE"].map((transport) => (
              <option key={transport} value={transport}>{transport === "ALL" ? "All transport" : transport.replaceAll("_", " ")}</option>
            ))}
          </select>
          <select
            aria-label="Filter by vitals"
            className={sel_}
            value={filter.stability}
            onChange={(event) => setFilter({ ...filter, stability: event.target.value as Stability })}
          >
            <option value="ALL">All vitals</option>
            <option value="STABLE">Stable</option>
            <option value="UNSTABLE">Unstable</option>
          </select>
        </div>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-4">
          {shown.map((patient) => (
            <button
              key={patient.id}
              aria-label={`Open ${patient.tag} in bedside triage`}
              onClick={() => openBedside(patient.id)}
              className={cn(
                "group rounded-xl border border-border border-l-4 bg-surface p-4 text-left transition-all hover:-translate-y-0.5 hover:border-foreground/20",
                TRI_BORDER[patient.triage],
                selected === patient.id && "ring-2 ring-ring/60",
              )}
            >
              <div className="flex items-center justify-between gap-2">
                <span className="font-display text-xl font-bold tracking-wider">{patient.tag}</span>
                <span className={cn("rounded-md px-1.5 py-0.5 text-[10px] font-bold", TRI_CLS[patient.triage])}>{patient.triage}</span>
              </div>
              <div className="mt-1 text-xs text-muted-foreground">{patient.age}y · Team {patient.team}</div>
              <div className="mt-3 font-mono text-[11px] text-muted-foreground">HR {patient.vitals.hr} · BP {patient.vitals.sbp}/{patient.vitals.dbp} · SpO₂ {patient.vitals.spo2} · GCS {patient.vitals.gcs}</div>
              <div className="mt-3 flex justify-between gap-2 whitespace-nowrap text-[11px]">
                <span className={cn("font-medium", stable(patient) ? "text-t-green" : "text-t-red")}>{stable(patient) ? "● STABLE" : "● UNSTABLE"}</span>
                <span className="text-muted-foreground">{patient.transport.replaceAll("_", " ")}</span>
              </div>
              <div className="mt-3 border-t border-border pt-2 text-[10px] font-semibold uppercase tracking-[0.14em] text-primary opacity-0 transition-opacity group-hover:opacity-100">Open bedside →</div>
            </button>
          ))}
        </div>
        {shown.length === 0 && <p className="py-10 text-center text-sm text-muted-foreground">No casualties match the selected filters.</p>}
      </Panel>
    </div>
  );
}
