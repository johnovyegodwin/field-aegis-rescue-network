import type { ReactNode } from "react";
import {
  Activity,
  Calculator,
  ClipboardList,
  CloudCog,
  UserPlus,
  type LucideIcon,
} from "lucide-react";
import { cn } from "@/lib/utils";
import type { AIResult, NetMode } from "@/lib/hybrid";
import type { Injury, Patient, Triage } from "@/lib/triage";

export const TRI_CLS: Record<Triage, string> = {
  IMMEDIATE: "bg-t-red text-background shadow-[0_0_24px_-6px_var(--t-red)]",
  DELAYED: "bg-t-yellow text-background shadow-[0_0_24px_-6px_var(--t-yellow)]",
  MINIMAL: "bg-t-green text-background shadow-[0_0_24px_-6px_var(--t-green)]",
  EXPECTANT: "bg-t-black text-foreground",
};

export const TRI_BORDER: Record<Triage, string> = {
  IMMEDIATE: "border-l-t-red",
  DELAYED: "border-l-t-yellow",
  MINIMAL: "border-l-t-green",
  EXPECTANT: "border-l-t-black",
};

export const TRI_DOT: Record<Triage, string> = {
  IMMEDIATE: "bg-t-red",
  DELAYED: "bg-t-yellow",
  MINIMAL: "bg-t-green",
  EXPECTANT: "bg-t-black",
};

export const INJURIES: { id: Injury; label: string }[] = [
  { id: "burns", label: "Burns" },
  { id: "blunt", label: "Blunt trauma" },
  { id: "hemorrhage", label: "Hemorrhage" },
  { id: "inhalation", label: "Inhalation" },
  { id: "fracture", label: "Fracture" },
  { id: "penetrating", label: "Penetrating" },
];

export const MODULES: readonly {
  to: "/intake" | "/bedside" | "/incident-board" | "/pediatric" | "/regional";
  title: string;
  shortTitle: string;
  description: string;
  icon: LucideIcon;
}[] = [
  {
    to: "/intake",
    title: "Patient Intake",
    shortTitle: "Intake",
    description: "Capture vitals, injuries, symptoms, allergies, and medications at the point of injury.",
    icon: UserPlus,
  },
  {
    to: "/bedside",
    title: "Bedside AI Triage",
    shortTitle: "Bedside",
    description: "Review START classification, clinical rationale, safety alerts, and transport status.",
    icon: Activity,
  },
  {
    to: "/incident-board",
    title: "Live Incident Board",
    shortTitle: "Incident Board",
    description: "Filter and track every casualty across field teams, triage categories, and transport states.",
    icon: ClipboardList,
  },
  {
    to: "/pediatric",
    title: "Pediatric Dosage Calculator",
    shortTitle: "Pediatric Dosing",
    description: "Calculate weight-based emergency medication doses without connected services.",
    icon: Calculator,
  },
  {
    to: "/regional",
    title: "Regional Command",
    shortTitle: "Regional Command",
    description: "Coordinate hospital capacity, transport priority, and incident command reporting.",
    icon: CloudCog,
  },
];

export const stable = (p: Patient) =>
  p.vitals.sbp >= 90 && p.vitals.spo2 >= 94 && p.vitals.gcs >= 14 && p.vitals.hr <= 120 && p.vitals.rr > 0;

export function Telemetry({ mode, result }: { mode: NetMode; result?: AIResult | null }) {
  const cloud = mode === "online";
  const engine = result
    ? result.source === "rules"
      ? "local protocol engine"
      : result.source === "nano"
        ? "Gemini Nano"
        : "Cloud Gemini"
    : null;
  const banner = cloud
    ? result?.source === "rules"
      ? "☁️ Cloud uplink unavailable — deterministic protocol engine used | Local record retained"
      : "☁️ Handed off to Cloud Gemini via Firebase AI Logic | Regional Synthesis Active"
    : result?.source === "nano"
      ? "⚡ Executed On-Device (Gemini Nano) | 0ms Network Latency | 100% Air-Gapped | $0 Cost"
      : result
        ? "⚡ Executed locally (deterministic protocol engine) | 0ms Network Latency | 100% Air-Gapped | $0 Cost"
        : "⚡ Air-gapped lane ready | 0ms Network Latency | 100% Air-Gapped | $0 Cost";
  return (
    <div
      data-testid="telemetry"
      className={cn(
        "mt-4 rounded-lg border px-3 py-2 font-mono text-[11px] leading-relaxed",
        cloud ? "border-cloud/30 bg-cloud/5 text-cloud" : "border-neon/30 bg-neon/5 text-neon",
      )}
    >
      {banner}
      {result && (
        <div className="mt-1 text-muted-foreground">
          engine: {engine} · {result.ms}ms
          {result.note ? ` · ${result.note}` : ""}
        </div>
      )}
    </div>
  );
}

export function Panel({
  title,
  children,
  className,
  aside,
}: {
  title: string;
  children: ReactNode;
  className?: string;
  aside?: ReactNode;
}) {
  return (
    <section className={cn("glass rounded-2xl border border-border p-5", className)}>
      <div className="mb-4 grid grid-cols-[minmax(0,1fr)_auto] items-center gap-2">
        <h2 className="flex min-w-0 items-center gap-2 font-display text-[13px] font-semibold uppercase tracking-[0.18em] text-foreground/90">
          <span className="h-3.5 w-1 shrink-0 rounded-full bg-gradient-brand" />
          <span className="truncate">{title}</span>
        </h2>
        {aside}
      </div>
      {children}
    </section>
  );
}

export function ModuleHeader({
  number,
  title,
  description,
  actions,
}: {
  number: string;
  title: string;
  description: string;
  actions?: ReactNode;
}) {
  return (
    <div className="flex flex-col justify-between gap-4 border-b border-border pb-5 sm:flex-row sm:items-end">
      <div className="max-w-3xl">
        <div className="mb-2 font-mono text-[10px] font-semibold uppercase tracking-[0.22em] text-neon">Module {number}</div>
        <h1 className="font-display text-2xl font-bold tracking-wide text-foreground sm:text-3xl">{title}</h1>
        <p className="mt-2 text-sm leading-relaxed text-muted-foreground">{description}</p>
      </div>
      {actions && <div className="flex shrink-0 flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}

export const lbl = "text-[10px] font-medium uppercase tracking-[0.14em] text-muted-foreground";
export const num =
  "mt-1 w-full normal-case tracking-normal rounded-lg border border-input bg-surface px-2.5 py-2 font-mono text-base text-foreground transition-colors focus:border-ring focus:outline-hidden focus:ring-2 focus:ring-ring/30";
export const sel_ =
  "rounded-lg border border-input bg-surface px-2.5 py-1.5 text-foreground focus:outline-hidden focus:ring-2 focus:ring-ring/30";
