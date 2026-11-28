import { useMemo, useState } from "react";
import {
  TRIAGE_LABEL, contraindications, estimateWeight, pediatricDoses, regionalSynthesis, startTriage, templateSitrep,
  type Injury, type Patient, type Transport, type Triage,
} from "@/lib/triage";
import { usePatientRecords } from "@/hooks/use-patient-records";
import { CloudControls } from "./CloudControls";
import { Button } from "@/components/ui/button";
import type { AIResult, NetMode } from "@/lib/hybrid";
import { cn } from "@/lib/utils";

const TRI_CLS: Record<Triage, string> = {
  IMMEDIATE: "bg-t-red text-background shadow-[0_0_24px_-6px_var(--t-red)]", DELAYED: "bg-t-yellow text-background shadow-[0_0_24px_-6px_var(--t-yellow)]",
  MINIMAL: "bg-t-green text-background shadow-[0_0_24px_-6px_var(--t-green)]", EXPECTANT: "bg-t-black text-foreground",
};
const TRI_BORDER: Record<Triage, string> = { IMMEDIATE: "border-l-t-red", DELAYED: "border-l-t-yellow", MINIMAL: "border-l-t-green", EXPECTANT: "border-l-t-black" };
const TRI_DOT: Record<Triage, string> = { IMMEDIATE: "bg-t-red", DELAYED: "bg-t-yellow", MINIMAL: "bg-t-green", EXPECTANT: "bg-t-black" };
const INJURIES: { id: Injury; label: string }[] = [
  { id: "burns", label: "Burns" }, { id: "blunt", label: "Blunt trauma" }, { id: "hemorrhage", label: "Hemorrhage" },
  { id: "inhalation", label: "Inhalation" }, { id: "fracture", label: "Fracture" }, { id: "penetrating", label: "Penetrating" },
];
const stable = (p: Patient) => p.vitals.sbp >= 90 && p.vitals.spo2 >= 94 && p.vitals.gcs >= 14 && p.vitals.hr <= 120 && p.vitals.rr > 0;

function Telemetry({ mode, result }: { mode: NetMode; result?: AIResult | null }) {
  const cloud = mode === "online";
  return (
    <div data-testid="telemetry" className={cn("mt-4 rounded-lg border px-3 py-2 font-mono text-[11px] leading-relaxed", cloud ? "border-cloud/30 bg-cloud/5 text-cloud" : "border-neon/30 bg-neon/5 text-neon")}>
      {cloud ? "☁️ Handed off to Cloud Gemini via Firebase AI Logic | Regional Synthesis Active"
        : "⚡ Executed On-Device (Gemini Nano) | 0ms Network Latency | 100% Air-Gapped | $0 Cost"}
      {result && <div className="mt-1 text-muted-foreground">engine: {result.source === "rules" ? "local protocol engine" : result.source === "nano" ? "Gemini Nano" : "Cloud Gemini"} · {result.ms}ms{result.note ? ` · ${result.note}` : ""}</div>}
    </div>
  );
}

function Panel({ title, children, className, aside }: { title: string; children: React.ReactNode; className?: string; aside?: React.ReactNode }) {
  return (
    <section className={cn("glass rounded-2xl border border-border p-5", className)}>
      <div className="mb-4 grid grid-cols-[minmax(0,1fr)_auto] items-center gap-2">
        <h2 className="flex min-w-0 items-center gap-2 font-display text-[13px] font-semibold uppercase tracking-[0.18em] text-foreground/90">
          <span className="h-3.5 w-1 shrink-0 rounded-full bg-gradient-brand" /><span className="truncate">{title}</span>
        </h2>
        {aside}
      </div>
      {children}
    </section>
  );
}

const lbl = "text-[10px] font-medium uppercase tracking-[0.14em] text-muted-foreground";
const num = "mt-1 w-full normal-case tracking-normal rounded-lg border border-input bg-surface px-2.5 py-2 font-mono text-base text-foreground transition-colors focus:border-ring focus:outline-hidden focus:ring-2 focus:ring-ring/30";
const sel_ = "rounded-lg border border-input bg-surface px-2.5 py-1.5 text-foreground focus:outline-hidden focus:ring-2 focus:ring-ring/30";

export function AegisApp() {
  const [mode, setMode] = useState<NetMode>("offline");
  const storage = usePatientRecords(mode === "online");
  const { patients } = storage;
  const [saveError, setSaveError] = useState<string | null>(null);
  const [selected, setSelected] = useState<string | null>("A-02");
  const [filter, setFilter] = useState<{ triage: Triage | "ALL"; transport: Transport | "ALL"; stability: "ALL" | "STABLE" | "UNSTABLE" }>({ triage: "ALL", transport: "ALL", stability: "ALL" });
  const [form, setForm] = useState({ team: "Alpha", age: 30, ambulatory: false, hr: 110, sbp: 110, dbp: 70, spo2: 96, rr: 22, gcs: 15, symptoms: "", allergies: "", meds: "" });
  const [inj, setInj] = useState<Injury[]>([]);
  const [bedside, setBedside] = useState<AIResult | null>(null);
  const [sitrep, setSitrep] = useState<AIResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [listening, setListening] = useState(false);

  const sel = patients.find((p) => p.id === selected) ?? null;
  const preview = startTriage({ age: form.age, ambulatory: form.ambulatory, vitals: form, injuries: inj });
  const synth = useMemo(() => regionalSynthesis(patients), [patients]);
  const shown = patients.filter((p) => (filter.triage === "ALL" || p.triage === filter.triage) && (filter.transport === "ALL" || p.transport === filter.transport)
    && (filter.stability === "ALL" || (filter.stability === "STABLE") === stable(p)));

  async function admit(e: React.FormEvent) {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    const n = patients.filter((p) => p.team === form.team).length + 1;
    const tag = `${form.team[0]}-${String(n).padStart(2, "0")}`;
    const p: Patient = {
      id: crypto.randomUUID(), tag, team: form.team, age: form.age, weightKg: estimateWeight(form.age), ambulatory: form.ambulatory,
      vitals: { hr: form.hr, sbp: form.sbp, dbp: form.dbp, spo2: form.spo2, rr: form.rr, gcs: form.gcs }, injuries: inj,
      allergies: form.allergies.split(",").map((s) => s.trim()).filter(Boolean), meds: form.meds.split(",").map((s) => s.trim()).filter(Boolean),
      symptoms: form.symptoms, transport: "AWAITING", createdAt: Date.now(), ...preview,
    };
    setSaveError(null);
    try { await storage.persist(p); }
    catch { setSaveError("Patient could not be saved on this device. Please retry before clearing the intake."); setBusy(false); return; }
    setSelected(p.id); setInj([]); setForm((f) => ({ ...f, symptoms: "", allergies: "", meds: "" }));
    await analyse(p);
  }

  async function analyse(p: Patient) {
    setBusy(true); setBedside(null);
    const alerts = contraindications(p);
    const fallback = `${TRIAGE_LABEL[p.triage]}. ${p.rationale.join("; ")}. ${alerts.length ? `Alerts: ${alerts.map((a) => a.text).join(" | ")}` : "No contraindications flagged."}`;
    const { runHybrid } = await import("@/lib/hybrid");
    const prompt = `You are a field paramedic triage assistant. In 3 terse bullet lines, give immediate bedside actions for: age ${p.age}, HR ${p.vitals.hr}, BP ${p.vitals.sbp}/${p.vitals.dbp}, SpO2 ${p.vitals.spo2}, RR ${p.vitals.rr}, GCS ${p.vitals.gcs}, injuries ${p.injuries.join(",") || "none"}, allergies ${p.allergies.join(",") || "none"}, meds ${p.meds.join(",") || "none"}, notes: ${p.symptoms}. START category: ${p.triage}.`;
    setBedside(await runHybrid(mode, prompt, fallback)); setBusy(false);
  }

  async function genSitrep() {
    setBusy(true); setSitrep(null);
    const { runHybrid } = await import("@/lib/hybrid");
    const fallback = templateSitrep(synth, patients.length);
    const prompt = `Write a concise incident command SITREP (numbered sections: Situation, Triage, Transport, Hospital load, Requests) from this data: ${JSON.stringify({ counts: synth.counts, teams: synth.byTeam, queue: synth.queue.slice(0, 8), allocation: synth.allocation })}`;
    setSitrep(await runHybrid("online", prompt, fallback)); setBusy(false);
  }

  function dictate() {
    const W = window as unknown as { SpeechRecognition?: new () => SR; webkitSpeechRecognition?: new () => SR };
    type SR = { lang: string; onresult: (e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void; onend: () => void; start: () => void };
    const C = W.SpeechRecognition ?? W.webkitSpeechRecognition;
    if (!C) { alert("Voice input isn't supported in this browser."); return; }
    const r = new C(); r.lang = "en-US"; setListening(true);
    r.onresult = (e) => setForm((f) => ({ ...f, symptoms: `${f.symptoms} ${e.results[0]?.[0]?.transcript ?? ""}`.trim() }));
    r.onend = () => setListening(false); r.start();
  }

  const online = mode === "online";
  const pedWeight = sel ? sel.weightKg : estimateWeight(form.age);

  return (
    <div className="min-h-screen text-foreground">
      <header className="sticky top-0 z-10 border-b border-border bg-background/70 backdrop-blur-xl">
        <div className="mx-auto grid max-w-[1560px] grid-cols-[minmax(0,1fr)_auto] items-center gap-4 px-5 py-3.5">
          <div className="flex min-w-0 items-center gap-3">
            <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-gradient-brand font-display text-lg font-bold text-primary-foreground shadow-[0_0_30px_-6px_var(--neon)]">Æ</div>
            <div className="min-w-0">
              <h1 className="truncate font-display text-xl font-bold tracking-[0.2em]">AEGIS<span className="text-gradient">//</span>TRIAGE</h1>
              <p className="truncate font-mono text-[10px] tracking-wider text-muted-foreground">MCI DRILL · OPERATION FAULTLINE · M6.9 EARTHQUAKE · SECTOR 4</p>
            </div>
          </div>
          <div className="flex items-center gap-3">
            <span className="hidden text-[10px] font-medium uppercase tracking-[0.18em] text-muted-foreground lg:inline">Simulate Network State</span>
            <div role="group" aria-label="Simulate Network State" className="flex rounded-xl border border-border bg-surface p-1 text-xs font-semibold">
              <button aria-pressed={!online} onClick={() => setMode("offline")} className={cn("rounded-lg px-3 py-2 transition-all", !online ? "bg-neon text-background shadow-[0_0_20px_-4px_var(--neon)]" : "text-muted-foreground hover:text-foreground")}>⚡ Offline Field Mode</button>
              <button aria-pressed={online} onClick={() => setMode("online")} className={cn("rounded-lg px-3 py-2 transition-all", online ? "bg-cloud text-background shadow-[0_0_20px_-4px_var(--cloud)]" : "text-muted-foreground hover:text-foreground")}>☁️ Online Uplink Mode</button>
            </div>
          </div>
        </div>
        <div className={cn("flex items-center justify-center gap-2 border-t px-4 py-1.5 font-mono text-[11px] font-medium", online ? "border-cloud/20 bg-cloud/10 text-cloud" : "border-neon/20 bg-neon/10 text-neon")}>
          <span className={cn("pulse-dot size-1.5 rounded-full", online ? "bg-cloud" : "bg-neon")} />
          {online ? "UPLINK ESTABLISHED — escalating to regional command via Firebase AI Logic" : "NO CONNECTIVITY — all inference running on-device, air-gapped"}
        </div>
      </header>

      <CloudControls status={storage.status} syncing={storage.syncing} canSync={storage.canSync} guestCount={storage.guestCount} onSync={storage.sync} onImport={storage.importGuest} />

      <div className="mx-auto max-w-[1560px] px-5 pt-5">
        <div className="grid grid-cols-2 gap-3 md:grid-cols-5">
          {(Object.keys(synth.counts) as Triage[]).map((t) => (
            <div key={t} className="glass rounded-xl border border-border px-4 py-3">
              <div className="flex items-center gap-2 text-[10px] font-medium uppercase tracking-[0.16em] text-muted-foreground"><span className={cn("size-2 rounded-full", TRI_DOT[t])} />{TRIAGE_LABEL[t].split(" · ")[1]}</div>
              <div className="mt-1 font-display text-3xl font-bold tabular-nums">{synth.counts[t]}</div>
            </div>
          ))}
          <div className="glass col-span-2 rounded-xl border border-border px-4 py-3 md:col-span-1">
            <div className="text-[10px] font-medium uppercase tracking-[0.16em] text-muted-foreground">Total casualties</div>
            <div className="mt-1 font-display text-3xl font-bold tabular-nums text-gradient">{patients.length}</div>
          </div>
        </div>
      </div>

      <main className="mx-auto grid max-w-[1560px] gap-5 p-5 lg:grid-cols-[380px_minmax(0,1fr)_420px]">
        <Panel title="Patient Intake">
          <form onSubmit={admit} className="space-y-4">
            <div className="grid grid-cols-3 gap-2.5">
              {([["hr", "HR bpm"], ["sbp", "SBP"], ["dbp", "DBP"], ["spo2", "SpO₂ %"], ["rr", "Resp /min"], ["gcs", "GCS 3-15"]] as const).map(([k, l]) => (
                <label key={k} className={lbl}>{l}
                  <input type="number" className={num} value={form[k]} min={0} max={k === "gcs" ? 15 : k === "spo2" ? 100 : 300} onChange={(e) => setForm({ ...form, [k]: Number(e.target.value) })} />
                </label>
              ))}
              <label className={lbl}>Age
                <input type="number" className={num} value={form.age} min={0} max={110} onChange={(e) => setForm({ ...form, age: Number(e.target.value) })} />
              </label>
              <label className={cn(lbl, "col-span-2")}>Team
                <select className={num} value={form.team} onChange={(e) => setForm({ ...form, team: e.target.value })}>
                  {["Alpha", "Bravo", "Charlie", "Delta"].map((t) => <option key={t}>{t}</option>)}
                </select>
              </label>
            </div>
            <label className="flex cursor-pointer items-center gap-2.5 rounded-lg border border-border bg-surface px-3 py-2.5 text-sm"><input type="checkbox" className="size-4 accent-primary" checked={form.ambulatory} onChange={(e) => setForm({ ...form, ambulatory: e.target.checked })} />Walking wounded (ambulatory)</label>
            <fieldset>
              <legend className={cn(lbl, "mb-1.5")}>Injuries</legend>
              <div className="grid grid-cols-2 gap-1.5">
                {INJURIES.map((i) => {
                  const on = inj.includes(i.id);
                  return <button type="button" key={i.id} aria-pressed={on} onClick={() => setInj(on ? inj.filter((x) => x !== i.id) : [...inj, i.id])}
                    className={cn("flex items-center gap-2 rounded-lg border px-2.5 py-2 text-left text-sm font-medium transition-all", on ? "border-t-red/60 bg-t-red/15 text-foreground" : "border-border bg-surface text-muted-foreground hover:border-foreground/20 hover:text-foreground")}>
                    <span className={cn("size-2 rounded-full", on ? "bg-t-red" : "bg-muted")} />{i.label}</button>;
                })}
              </div>
            </fieldset>
            <label className={cn(lbl, "block")}>Symptoms (voice / text)
              <div className="flex gap-1.5">
                <textarea rows={2} className={cn(num, "font-sans text-sm normal-case tracking-normal")} value={form.symptoms} onChange={(e) => setForm({ ...form, symptoms: e.target.value })} placeholder="e.g. crush injury, pale, confused" />
                <button type="button" onClick={dictate} aria-label="Dictate symptoms" className={cn("mt-1 rounded-lg border px-3 transition-colors", listening ? "border-t-red bg-t-red/15 text-t-red" : "border-border bg-surface hover:border-foreground/20")}>🎙</button>
              </div>
            </label>
            <div className="grid grid-cols-2 gap-2.5">
              <label className={lbl}>Allergies<input className={cn(num, "font-sans text-sm")} value={form.allergies} onChange={(e) => setForm({ ...form, allergies: e.target.value })} placeholder="penicillin" /></label>
              <label className={lbl}>Current meds<input className={cn(num, "font-sans text-sm")} value={form.meds} onChange={(e) => setForm({ ...form, meds: e.target.value })} placeholder="warfarin" /></label>
            </div>
            <div className={cn("rounded-lg p-2.5 text-center font-display text-sm font-bold uppercase tracking-[0.16em] transition-colors", TRI_CLS[preview.triage])}>Live START: {TRIAGE_LABEL[preview.triage]}</div>
            {saveError && <p role="alert" className="text-sm text-destructive">{saveError}</p>}
            <Button disabled={busy || !storage.ready} className="h-auto w-full rounded-xl bg-gradient-brand py-3.5 font-display text-sm font-bold uppercase tracking-[0.18em] text-primary-foreground shadow-[0_10px_30px_-10px_var(--neon)] transition-transform hover:-translate-y-0.5 disabled:opacity-60">Triage &amp; register patient</Button>
          </form>
        </Panel>

        <div className="min-w-0 space-y-5">
          <Panel title="Bedside AI Triage">
            {sel ? (
              <div>
                <div className={cn("grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 rounded-xl border border-border border-l-4 bg-surface p-4", TRI_BORDER[sel.triage])}>
                  <div className="min-w-0"><div className="font-display text-4xl font-bold tracking-wider">{sel.tag}</div><div className="truncate text-sm text-muted-foreground">{sel.age}y · {sel.weightKg}kg · Team {sel.team} · {sel.symptoms}</div></div>
                  <span className={cn("rounded-lg px-3 py-1.5 text-xs font-bold uppercase tracking-wider", TRI_CLS[sel.triage])}>{TRIAGE_LABEL[sel.triage]}</span>
                </div>
                <div className="mt-3 grid grid-cols-3 gap-2 sm:grid-cols-6">
                  {([["HR", sel.vitals.hr], ["SBP", sel.vitals.sbp], ["DBP", sel.vitals.dbp], ["SpO₂", sel.vitals.spo2], ["RR", sel.vitals.rr], ["GCS", sel.vitals.gcs]] as const).map(([k, v]) => (
                    <div key={k} className="rounded-lg border border-border bg-surface px-2 py-2 text-center"><div className="text-[10px] uppercase tracking-wider text-muted-foreground">{k}</div><div className="font-mono text-lg font-semibold tabular-nums">{v}</div></div>
                  ))}
                </div>
                <ul className="mt-4 space-y-1.5 text-sm">{sel.rationale.map((r) => <li key={r} className="flex gap-2"><span className="text-neon">▸</span>{r}</li>)}</ul>
                <label className={cn(lbl, "mt-4 block")}>Transport status
                  <select aria-label="Patient transport status" className={cn(sel_, "mt-1 block w-full text-sm")} value={sel.transport} disabled={!storage.ready} onChange={async (e) => {
                    setSaveError(null);
                    try { await storage.persist({ ...sel, transport: e.target.value as Transport }); }
                    catch { setSaveError("Transport update could not be saved. Please retry."); }
                  }}>
                    {(["AWAITING", "GROUND", "AIR", "TREATED_ON_SITE"] as Transport[]).map((t) => <option key={t} value={t}>{t.replaceAll("_", " ")}</option>)}
                  </select>
                </label>
                <div className="mt-4 space-y-2">
                  {contraindications(sel).map((a) => <div key={a.text} className={cn("rounded-lg border px-3 py-2 text-sm font-medium", a.level === "critical" ? "border-t-red/40 bg-t-red/10" : "border-t-yellow/30 bg-t-yellow/5")}>{a.level === "critical" ? "⛔" : "⚠"} {a.text}</div>)}
                  {contraindications(sel).length === 0 && <div className="text-sm text-muted-foreground">No drug contraindications or allergies flagged.</div>}
                </div>
                <button onClick={() => analyse(sel)} disabled={busy} className="mt-4 rounded-lg border border-primary/50 bg-primary/10 px-4 py-2 text-xs font-bold uppercase tracking-[0.16em] text-primary transition-colors hover:bg-primary/20 disabled:opacity-60">{busy ? "Running…" : "Run AI bedside assessment"}</button>
                {bedside && <pre className="mt-3 whitespace-pre-wrap rounded-lg border border-border bg-surface p-3 font-mono text-xs leading-relaxed">{bedside.text}</pre>}
                <Telemetry mode={mode} result={bedside} />
              </div>
            ) : <p className="text-sm text-muted-foreground">Select a patient on the board.</p>}
          </Panel>

          <Panel title="Live Incident Board" aside={<span className="font-mono text-xs text-muted-foreground">{shown.length}/{patients.length} shown</span>}>
            <div className="mb-4 flex flex-wrap gap-2 text-xs">
              <select aria-label="Filter by triage" className={sel_} value={filter.triage} onChange={(e) => setFilter({ ...filter, triage: e.target.value as Triage | "ALL" })}>
                <option value="ALL">All triage</option>{(Object.keys(TRIAGE_LABEL) as Triage[]).map((t) => <option key={t} value={t}>{TRIAGE_LABEL[t]}</option>)}
              </select>
              <select aria-label="Filter by transport" className={sel_} value={filter.transport} onChange={(e) => setFilter({ ...filter, transport: e.target.value as Transport | "ALL" })}>
                {["ALL", "AWAITING", "GROUND", "AIR", "TREATED_ON_SITE"].map((t) => <option key={t} value={t}>{t === "ALL" ? "All transport" : t.replaceAll("_", " ")}</option>)}
              </select>
              <select aria-label="Filter by vitals" className={sel_} value={filter.stability} onChange={(e) => setFilter({ ...filter, stability: e.target.value as "ALL" })}>
                <option value="ALL">All vitals</option><option value="STABLE">Stable</option><option value="UNSTABLE">Unstable</option>
              </select>
            </div>
            <div className="grid gap-2.5 sm:grid-cols-2 2xl:grid-cols-3">
              {shown.map((p) => (
                <button key={p.id} onClick={() => { setSelected(p.id); setBedside(null); }} className={cn("group rounded-xl border border-border border-l-4 bg-surface p-3 text-left transition-all hover:-translate-y-0.5 hover:border-foreground/20", TRI_BORDER[p.triage], selected === p.id && "ring-2 ring-ring/60")}>
                  <div className="flex items-center justify-between"><span className="font-display text-lg font-bold tracking-wider">{p.tag}</span><span className={cn("rounded-md px-1.5 py-0.5 text-[10px] font-bold", TRI_CLS[p.triage])}>{p.triage}</span></div>
                  <div className="mt-1 font-mono text-[11px] text-muted-foreground">HR {p.vitals.hr} · BP {p.vitals.sbp}/{p.vitals.dbp} · SpO₂ {p.vitals.spo2} · GCS {p.vitals.gcs}</div>
                  <div className="mt-2 flex justify-between gap-2 whitespace-nowrap text-[11px]"><span className={cn("font-medium", stable(p) ? "text-t-green" : "text-t-red")}>{stable(p) ? "● STABLE" : "● UNSTABLE"}</span><span className="text-muted-foreground">{p.transport.replaceAll("_", " ")}</span></div>
                </button>
              ))}
            </div>
          </Panel>
        </div>

        <div className="min-w-0 space-y-5">
          <Panel title="Pediatric Dosage Calculator">
            <p className="mb-3 text-xs text-muted-foreground">{sel ? `${sel.tag}: ` : ""}est. weight <b className="font-mono text-foreground">{pedWeight} kg</b> (APLS: (age+4)×2)</p>
            <table className="w-full text-xs"><tbody>
              {pediatricDoses(pedWeight).map((d) => <tr key={d.drug} className="border-b border-border last:border-0"><td className="py-2 pr-2 font-medium">{d.drug}<div className="font-mono font-normal text-muted-foreground">{d.perKg} · max {d.max}</div></td><td className="text-right font-mono text-base font-semibold text-neon">{d.dose}</td></tr>)}
            </tbody></table>
            <Telemetry mode="offline" />
          </Panel>

          <Panel title="Regional Command (Cloud Escalation)" className={online ? "border-cloud/40 shadow-[0_0_60px_-30px_var(--cloud)]" : ""}>
            {!online ? (
              <div className="rounded-xl border border-dashed border-border bg-surface p-5 text-center text-sm text-muted-foreground">
                🔒 Regional command uplink unavailable. {storage.pending} patient updates saved on this device{storage.canSync ? "." : " · Sign in and restore connectivity to sync."}
                <button onClick={() => setMode("online")} className="mt-4 block w-full rounded-lg border border-cloud/50 bg-cloud/10 py-2.5 text-xs font-bold uppercase tracking-[0.16em] text-cloud transition-colors hover:bg-cloud/20">Restore uplink</button>
              </div>
            ) : (
              <div className="space-y-5">
                <div className="grid grid-cols-4 gap-1.5 text-center">{(Object.keys(synth.counts) as Triage[]).map((t) => <div key={t} className={cn("rounded-lg py-2", TRI_CLS[t])}><div className="font-display text-2xl font-bold">{synth.counts[t]}</div><div className="text-[9px] font-bold tracking-wider">{t}</div></div>)}</div>
                <div className="font-mono text-xs text-muted-foreground">Teams: {Object.entries(synth.byTeam).map(([k, v]) => `${k} ${v}`).join(" · ")}</div>
                <div>
                  <h3 className={cn(lbl, "mb-2")}>Hospital load balancing</h3>
                  {synth.allocation.map((a) => <div key={a.hospital} className="mb-2.5 text-xs"><div className="mb-1 flex justify-between"><span>{a.hospital}</span><span className="font-mono text-muted-foreground">{a.assigned}/{a.capacity}</span></div><div className="h-1.5 overflow-hidden rounded-full bg-muted"><div className="h-full rounded-full bg-gradient-brand" style={{ width: `${Math.min(100, (a.assigned / a.capacity) * 100)}%` }} /></div></div>)}
                </div>
                <div>
                  <h3 className={cn(lbl, "mb-2")}>Transport priority queue</h3>
                  <ol className="space-y-1 font-mono text-xs">{synth.queue.map((q, i) => <li key={q.tag} className="grid grid-cols-[1.5rem_3rem_minmax(0,1fr)_auto] items-center gap-1.5 rounded-md px-1 py-0.5 hover:bg-surface"><span className="text-muted-foreground">{i + 1}.</span><span className={cn("rounded px-1 text-center font-bold", TRI_CLS[q.triage])}>{q.tag}</span><span className="truncate">{q.dest}</span><span className={q.mode === "AIR" ? "text-cloud" : ""}>{q.mode === "AIR" ? "🚁 AIR" : "🚑 GND"}</span></li>)}</ol>
                </div>
                <button onClick={genSitrep} disabled={busy} className="w-full rounded-xl bg-cloud py-2.5 text-xs font-bold uppercase tracking-[0.16em] text-background shadow-[0_10px_30px_-12px_var(--cloud)] disabled:opacity-60">{busy ? "Synthesizing…" : "Generate SITREP"}</button>
                {sitrep && <pre className="whitespace-pre-wrap rounded-lg border border-border bg-surface p-3 font-mono text-xs leading-relaxed">{sitrep.text}</pre>}
              </div>
            )}
            <Telemetry mode={mode} result={sitrep} />
          </Panel>
        </div>
      </main>
    </div>
  );
}
