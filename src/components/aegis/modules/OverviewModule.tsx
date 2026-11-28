import { Link } from "@tanstack/react-router";
import { ArrowUpRight, ChevronRight, Radio, ShieldCheck } from "lucide-react";
import { useIncident } from "@/components/aegis/incident-context";
import { MODULES, ModuleHeader, Panel, TRI_CLS } from "@/components/aegis/shared";
import { TRIAGE_LABEL } from "@/lib/triage";
import { cn } from "@/lib/utils";

export function OverviewModule() {
  const { mode, patients, sel, storage } = useIncident();

  return (
    <div className="space-y-6">
      <ModuleHeader
        number="00 · Command"
        title="Incident Operations"
        description="Five focused field modules share one live casualty registry. Move from admission to regional coordination without losing patient selection, queued updates, or network state."
        actions={
          <Link to="/intake" className="inline-flex items-center gap-2 rounded-xl bg-gradient-brand px-4 py-2.5 text-xs font-bold uppercase tracking-[0.14em] text-primary-foreground">
            Register casualty <ArrowUpRight className="size-4" />
          </Link>
        }
      />

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-5">
        {MODULES.map((module, index) => {
          const Icon = module.icon;
          return (
            <Link
              key={module.to}
              to={module.to}
              className="glass group relative overflow-hidden rounded-2xl border border-border p-5 transition-all hover:-translate-y-1 hover:border-primary/40"
            >
              <div className="absolute right-4 top-4 font-mono text-[10px] text-muted-foreground">0{index + 1}</div>
              <div className="grid size-11 place-items-center rounded-xl border border-primary/25 bg-primary/10 text-primary transition-colors group-hover:bg-primary/20">
                <Icon className="size-5" />
              </div>
              <h2 className="mt-5 font-display text-base font-semibold tracking-wide">{module.title}</h2>
              <p className="mt-2 min-h-20 text-xs leading-relaxed text-muted-foreground">{module.description}</p>
              <div className="mt-4 flex items-center gap-1 text-[10px] font-bold uppercase tracking-[0.14em] text-primary">Open module <ChevronRight className="size-3.5 transition-transform group-hover:translate-x-1" /></div>
            </Link>
          );
        })}
      </div>

      <div className="grid items-start gap-5 lg:grid-cols-[minmax(0,1.25fr)_minmax(300px,0.75fr)]">
        <Panel title="Operational workflow">
          <ol className="grid gap-3 sm:grid-cols-5">
            {MODULES.map((module, index) => {
              const Icon = module.icon;
              return (
                <li key={module.to} className="relative rounded-xl border border-border bg-surface p-4">
                  <div className="flex items-center justify-between">
                    <Icon className="size-4 text-neon" />
                    <span className="font-mono text-[10px] text-muted-foreground">0{index + 1}</span>
                  </div>
                  <div className="mt-3 text-xs font-semibold leading-relaxed">{module.shortTitle}</div>
                  {index < MODULES.length - 1 && <div className="mt-2 h-px bg-gradient-brand opacity-40" />}
                </li>
              );
            })}
          </ol>
        </Panel>

        <Panel title="Current field status">
          <div className="space-y-3">
            <div className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3">
              <Radio className={cn("size-5", mode === "online" ? "text-cloud" : "text-neon")} />
              <div>
                <div className="text-xs font-semibold">{mode === "online" ? "Online Uplink Mode" : "Offline Field Mode"}</div>
                <div className="mt-0.5 text-[11px] text-muted-foreground">{patients.length} casualties in the shared registry</div>
              </div>
            </div>
            {sel && (
              <Link to="/bedside" className="block rounded-xl border border-border bg-surface p-3 transition-colors hover:border-primary/30">
                <div className="text-[10px] uppercase tracking-[0.14em] text-muted-foreground">Selected casualty</div>
                <div className="mt-2 flex items-center justify-between gap-3">
                  <span className="font-display text-xl font-bold">{sel.tag}</span>
                  <span className={cn("rounded-md px-2 py-1 text-[10px] font-bold", TRI_CLS[sel.triage])}>{TRIAGE_LABEL[sel.triage]}</span>
                </div>
              </Link>
            )}
            <div className="flex items-start gap-3 rounded-xl border border-border bg-surface p-3">
              <ShieldCheck className="mt-0.5 size-5 shrink-0 text-neon" />
              <div className="text-[11px] leading-relaxed text-muted-foreground">{storage.status}</div>
            </div>
          </div>
        </Panel>
      </div>
    </div>
  );
}
