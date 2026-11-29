import { Link, Outlet, useLocation } from "@tanstack/react-router";
import { LayoutDashboard } from "lucide-react";
import { useIncident } from "./incident-context";
import { CloudControls } from "./CloudControls";
import { NativeAndroidButton } from "./NativeAndroidButton";
import { MODULES, TRI_DOT } from "./shared";
import { TRIAGE_LABEL, type Triage } from "@/lib/triage";
import { cn } from "@/lib/utils";

export function AegisApp() {
  const { mode, setMode, storage, patients, synth } = useIncident();
  const location = useLocation();
  const online = mode === "online";

  return (
    <div className="min-h-screen text-foreground">
      <header className="border-b border-border bg-background/80 backdrop-blur-xl md:sticky md:top-0 md:z-20">
        <div className="mx-auto flex max-w-[1560px] flex-wrap items-center justify-between gap-3 px-4 py-3 sm:px-5">
          <Link to="/" className="flex min-w-0 items-center gap-3" aria-label="Aegis Triage incident overview">
            <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-gradient-brand font-display text-lg font-bold text-primary-foreground shadow-[0_0_30px_-6px_var(--neon)]">Æ</div>
            <div className="min-w-0">
              <div className="truncate font-display text-xl font-bold tracking-[0.2em]">AEGIS<span className="text-gradient">//</span>TRIAGE</div>
              <p className="truncate font-mono text-[9px] tracking-wider text-muted-foreground sm:text-[10px]">MCI DRILL · OPERATION FAULTLINE · M6.9 EARTHQUAKE · SECTOR 4</p>
            </div>
          </Link>
          <div className="flex items-center gap-2">
            <span className="hidden text-[10px] font-medium uppercase tracking-[0.18em] text-muted-foreground xl:inline">Simulate Network State</span>
            <div role="group" aria-label="Simulate Network State" className="flex rounded-xl border border-border bg-surface p-1 text-[11px] font-semibold sm:text-xs">
              <button
                aria-pressed={!online}
                onClick={() => setMode("offline")}
                className={cn("rounded-lg px-2.5 py-2 transition-all sm:px-3", !online ? "bg-neon text-background shadow-[0_0_20px_-4px_var(--neon)]" : "text-muted-foreground hover:text-foreground")}
              >
                ⚡ Offline Field
              </button>
              <button
                aria-pressed={online}
                onClick={() => setMode("online")}
                className={cn("rounded-lg px-2.5 py-2 transition-all sm:px-3", online ? "bg-cloud text-background shadow-[0_0_20px_-4px_var(--cloud)]" : "text-muted-foreground hover:text-foreground")}
              >
                ☁️ Online Uplink
              </button>
            </div>
          </div>
        </div>
        <div className={cn("flex items-center justify-center gap-2 border-t px-4 py-1.5 text-center font-mono text-[10px] font-medium sm:text-[11px]", online ? "border-cloud/20 bg-cloud/10 text-cloud" : "border-neon/20 bg-neon/10 text-neon")}>
          <span className={cn("pulse-dot size-1.5 shrink-0 rounded-full", online ? "bg-cloud" : "bg-neon")} />
          {online ? "UPLINK ESTABLISHED — escalating to regional command via Firebase AI Logic" : "NO CONNECTIVITY — all inference running on-device, air-gapped"}
        </div>
      </header>

      <CloudControls status={storage.status} syncing={storage.syncing} canSync={storage.canSync} guestCount={storage.guestCount} onSync={storage.sync} onImport={storage.importGuest} />

      <nav aria-label="Incident modules" className="border-b border-border bg-background/90 backdrop-blur-xl md:sticky md:top-[69px] md:z-10">
        <div className="mx-auto flex max-w-[1560px] gap-1 overflow-x-auto px-3 py-2 sm:px-5">
          <Link
            to="/"
            activeOptions={{ exact: true }}
            activeProps={{ className: "border-primary/50 bg-primary/10 text-primary" }}
            inactiveProps={{ className: "border-transparent text-muted-foreground hover:bg-surface hover:text-foreground" }}
            className="flex shrink-0 items-center gap-2 rounded-lg border px-3 py-2 text-xs font-semibold transition-colors"
          >
            <LayoutDashboard className="size-4" /> Overview
          </Link>
          {MODULES.map((module) => {
            const Icon = module.icon;
            return (
              <Link
                key={module.to}
                to={module.to}
                activeProps={{ className: "border-primary/50 bg-primary/10 text-primary" }}
                inactiveProps={{ className: "border-transparent text-muted-foreground hover:bg-surface hover:text-foreground" }}
                className="flex shrink-0 items-center gap-2 rounded-lg border px-3 py-2 text-xs font-semibold transition-colors"
              >
                <Icon className="size-4" /> {module.shortTitle}
              </Link>
            );
          })}
        </div>
      </nav>

      <div className="mx-auto max-w-[1560px] px-4 pt-4 sm:px-5">
        <div className="grid grid-cols-3 gap-2 sm:grid-cols-6 sm:gap-3">
          {(Object.keys(synth.counts) as Triage[]).map((triage) => (
            <div key={triage} className="glass rounded-xl border border-border px-2 py-2.5 sm:px-4">
              <div className="flex items-center gap-1.5 text-[8px] font-medium uppercase tracking-[0.12em] text-muted-foreground sm:text-[10px] sm:tracking-[0.16em]">
                <span className={cn("size-1.5 shrink-0 rounded-full sm:size-2", TRI_DOT[triage])} />
                <span className="truncate">{TRIAGE_LABEL[triage].split(" · ")[1]}</span>
              </div>
              <div className="mt-0.5 font-display text-2xl font-bold tabular-nums sm:text-3xl">{synth.counts[triage]}</div>
            </div>
          ))}
          <div className="glass col-span-2 rounded-xl border border-border px-2 py-2.5 sm:col-span-1 sm:px-4">
            <div className="truncate text-[8px] font-medium uppercase tracking-[0.12em] text-muted-foreground sm:text-[10px] sm:tracking-[0.16em]">Total</div>
            <div className="mt-0.5 font-display text-2xl font-bold tabular-nums text-gradient sm:text-3xl">{patients.length}</div>
          </div>
        </div>
      </div>

      <main className="mx-auto max-w-[1560px] p-4 pb-28 sm:p-5 sm:pb-28 lg:p-6 lg:pb-28">
        <Outlet />
      </main>
      <NativeAndroidButton compact={location.pathname === "/bedside"} />
    </div>
  );
}
