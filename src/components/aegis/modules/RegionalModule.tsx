import { useIncident } from "@/components/aegis/incident-context";
import { ModuleHeader, Panel, Telemetry, TRI_CLS, lbl } from "@/components/aegis/shared";
import type { Triage } from "@/lib/triage";
import { cn } from "@/lib/utils";

export function RegionalModule() {
  const { mode, setMode, storage, patients, synth, sitrep, busy, genSitrep } = useIncident();
  const online = mode === "online";

  return (
    <div className="space-y-5">
      <ModuleHeader
        number="05 · Coordinate"
        title="Regional Command"
        description="Escalate from casualty-level care to regional logistics: hospital load balancing, transport prioritization, and incident command reporting."
        actions={<span className={cn("rounded-full border px-3 py-1.5 font-mono text-[10px] font-semibold uppercase tracking-wider", online ? "border-cloud/40 bg-cloud/10 text-cloud" : "border-border bg-surface text-muted-foreground")}>{online ? "● Uplink active" : "○ Uplink offline"}</span>}
      />
      <Panel title="Cloud escalation &amp; regional synthesis" className={online ? "border-cloud/40 shadow-[0_0_60px_-30px_var(--cloud)]" : ""}>
        {!online ? (
          <div className="mx-auto max-w-xl rounded-xl border border-dashed border-border bg-surface px-6 py-12 text-center">
            <div className="font-display text-xl font-semibold">Regional uplink unavailable</div>
            <p className="mt-3 text-sm leading-relaxed text-muted-foreground">
              🔒 {storage.pending} patient updates saved on this device{storage.canSync ? "." : " · Sign in and restore connectivity to sync."}
            </p>
            <button onClick={() => setMode("online")} className="mt-6 rounded-lg border border-cloud/50 bg-cloud/10 px-6 py-2.5 text-xs font-bold uppercase tracking-[0.16em] text-cloud transition-colors hover:bg-cloud/20">
              Restore uplink
            </button>
          </div>
        ) : (
          <div className="space-y-6">
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
              {(Object.keys(synth.counts) as Triage[]).map((triage) => (
                <div key={triage} className={cn("rounded-xl px-4 py-3 text-center", TRI_CLS[triage])}>
                  <div className="font-display text-3xl font-bold">{synth.counts[triage]}</div>
                  <div className="text-[10px] font-bold tracking-wider">{triage}</div>
                </div>
              ))}
            </div>
            <div className="rounded-lg border border-border bg-surface px-4 py-3 font-mono text-xs text-muted-foreground">
              Teams: {Object.entries(synth.byTeam).map(([team, count]) => `${team} ${count}`).join(" · ")}
            </div>
            <div className="grid items-start gap-6 xl:grid-cols-2">
              <section>
                <h3 className={cn(lbl, "mb-3")}>Hospital load balancing</h3>
                <div className="space-y-3">
                  {synth.allocation.map((allocation) => (
                    <div key={allocation.hospital} className="rounded-xl border border-border bg-surface p-4 text-sm">
                      <div className="mb-2 flex justify-between gap-3">
                        <span>{allocation.hospital}</span>
                        <span className="font-mono text-muted-foreground">{allocation.assigned}/{allocation.capacity}</span>
                      </div>
                      <div className="h-1.5 overflow-hidden rounded-full bg-muted">
                        <div className="h-full rounded-full bg-gradient-brand" style={{ width: `${Math.min(100, (allocation.assigned / allocation.capacity) * 100)}%` }} />
                      </div>
                    </div>
                  ))}
                </div>
              </section>
              <section>
                <h3 className={cn(lbl, "mb-3")}>Transport priority queue</h3>
                <ol className="space-y-1.5 font-mono text-xs">
                  {synth.queue.map((item, index) => (
                    <li key={item.tag} className="grid grid-cols-[1.5rem_3rem_minmax(0,1fr)_auto] items-center gap-2 rounded-lg border border-border bg-surface px-3 py-2.5">
                      <span className="text-muted-foreground">{index + 1}.</span>
                      <span className={cn("rounded px-1 text-center font-bold", TRI_CLS[item.triage])}>{item.tag}</span>
                      <span className="truncate">{item.dest}</span>
                      <span className={item.mode === "AIR" ? "text-cloud" : ""}>{item.mode === "AIR" ? "🚁 AIR" : "🚑 GND"}</span>
                    </li>
                  ))}
                </ol>
              </section>
            </div>
            <section className="rounded-xl border border-cloud/25 bg-cloud/5 p-4">
              <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                <div>
                  <h3 className="font-display text-sm font-semibold uppercase tracking-[0.16em]">Incident command SITREP</h3>
                  <p className="mt-1 text-xs text-muted-foreground">Generate a structured report from {patients.length} registered casualties.</p>
                </div>
                <button onClick={genSitrep} disabled={busy} className="shrink-0 rounded-xl bg-cloud px-5 py-2.5 text-xs font-bold uppercase tracking-[0.16em] text-background shadow-[0_10px_30px_-12px_var(--cloud)] disabled:opacity-60">
                  {busy ? "Synthesizing…" : "Generate SITREP"}
                </button>
              </div>
              {sitrep && <pre className="mt-4 whitespace-pre-wrap rounded-lg border border-border bg-surface p-4 font-mono text-xs leading-relaxed">{sitrep.text}</pre>}
            </section>
          </div>
        )}
        <Telemetry mode={mode} result={sitrep} />
      </Panel>
    </div>
  );
}
