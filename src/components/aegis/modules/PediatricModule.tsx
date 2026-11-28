import { ShieldAlert } from "lucide-react";
import { useIncident } from "@/components/aegis/incident-context";
import { ModuleHeader, Panel, Telemetry, lbl, sel_ } from "@/components/aegis/shared";
import { pediatricDoses } from "@/lib/triage";
import { cn } from "@/lib/utils";

export function PediatricModule() {
  const { patients, sel, selectPatient } = useIncident();

  return (
    <div className="space-y-5">
      <ModuleHeader
        number="04 · Calculate"
        title="Pediatric Dosage Calculator"
        description="Weight-based emergency medication reference powered entirely by the deterministic local protocol engine."
        actions={
          <select
            aria-label="Pediatric patient"
            className={cn(sel_, "max-w-64 text-xs")}
            value={sel?.id ?? ""}
            onChange={(event) => selectPatient(event.target.value)}
          >
            {patients.map((patient) => (
              <option key={patient.id} value={patient.id}>{patient.tag} · {patient.age}y · {patient.weightKg}kg</option>
            ))}
          </select>
        }
      />
      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,1fr)_320px]">
        <Panel title="Weight-based medication doses" aside={sel ? <span className="font-display text-sm font-semibold text-neon">{sel.tag} · {sel.weightKg} kg</span> : undefined}>
          {sel ? (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[560px] text-sm">
                <thead>
                  <tr className="border-b border-border text-left text-[10px] uppercase tracking-[0.14em] text-muted-foreground">
                    <th className="pb-3 pr-4 font-medium">Medication</th>
                    <th className="pb-3 pr-4 font-medium">Weight-based rule</th>
                    <th className="pb-3 pr-4 font-medium">Maximum</th>
                    <th className="pb-3 text-right font-medium">Calculated dose</th>
                  </tr>
                </thead>
                <tbody>
                  {pediatricDoses(sel.weightKg).map((dose) => (
                    <tr key={dose.drug} className="border-b border-border last:border-0">
                      <td className="py-3.5 pr-4 font-medium">{dose.drug}</td>
                      <td className="py-3.5 pr-4 font-mono text-xs text-muted-foreground">{dose.perKg}</td>
                      <td className="py-3.5 pr-4 font-mono text-xs text-muted-foreground">{dose.max}</td>
                      <td className="py-3.5 text-right font-mono text-lg font-semibold text-neon">{dose.dose}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <p className="py-10 text-center text-sm text-muted-foreground">Select a patient to calculate doses.</p>
          )}
          <Telemetry mode="offline" />
        </Panel>
        <div className="space-y-5">
          <Panel title="Patient weight">
            {sel && (
              <div className="rounded-xl border border-neon/25 bg-neon/5 p-5 text-center">
                <div className="font-display text-4xl font-bold text-neon">{sel.weightKg} <span className="text-lg">kg</span></div>
                <div className="mt-2 text-xs text-muted-foreground">{sel.age} years · {sel.tag} · Team {sel.team}</div>
              </div>
            )}
            <p className="mt-4 text-xs leading-relaxed text-muted-foreground">APLS / Broselow-style estimate: weight = (age + 4) × 2 for children aged 1–10 years.</p>
          </Panel>
          <div className="rounded-xl border border-t-yellow/30 bg-t-yellow/5 p-4">
            <div className="flex items-center gap-2 font-display text-xs font-semibold uppercase tracking-[0.14em] text-t-yellow"><ShieldAlert className="size-4" /> Clinical verification</div>
            <p className="mt-2 text-xs leading-relaxed text-muted-foreground">For trained responders. Confirm actual weight, allergies, contraindications, and local medical protocol before administration.</p>
          </div>
          <Panel title="Local calculation">
            <p className={cn(lbl, "normal-case leading-relaxed tracking-normal")}>Every dose is calculated on this device. No patient information or medication request leaves the field terminal.</p>
          </Panel>
        </div>
      </div>
    </div>
  );
}
