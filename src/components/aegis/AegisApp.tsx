import { useMemo, useState } from "react";
import {
  TRIAGE_LABEL, contraindications, estimateWeight, pediatricDoses, regionalSynthesis, startTriage, templateSitrep,
  type Injury, type Patient, type Transport, type Triage,
} from "@/lib/triage";
import { scenarioPatients } from "@/lib/scenario";
import type { AIResult, NetMode } from "@/lib/hybrid";
import { cn } from "@/lib/utils";

const TRI_CLS: Record<Triage, string> = {
  IMMEDIATE: "bg-t-red text-background", DELAYED: "bg-t-yellow text-background",
  MINIMAL: "bg-t-green text-background", EXPECTANT: "bg-t-black text-foreground",
};
const TRI_BORDER: Record<Triage, string> = { IMMEDIATE: "border-t-red", DELAYED: "border-t-yellow", MINIMAL: "border-t-green", EXPECTANT: "border-t-black" };
const INJURIES: { id: Injury; label: string }[] = [
  { id: "burns", label: "Burns" }, { id: "blunt", label: "Blunt trauma" }, { id: "hemorrhage", label: "Hemorrhage" },
  { id: "inhalation", label: "Inhalation" }, { id: "fracture", label: "Fracture" }, { id: "penetrating", label: "Penetrating" },
];
const stable = (p: Patient) => p.vitals.sbp >= 90 && p.vitals.spo2 >= 94 && p.vitals.gcs >= 14 && p.vitals.hr <= 120 && p.vitals.rr > 0;

function Telemetry({ mode, result }: { mode: NetMode; result?: AIResult | null }) {
  const cloud = mode === "online";
  return (
    <div data-testid="telemetry" className={cn("mt-3 border px-2 py-1.5 font-mono text-[11px] leading-snug", cloud ? "border-cloud text-cloud" : "border-neon text-neon")}>
      {cloud ? "☁️ Handed off to Cloud Gemini via Firebase AI Logic | Regional Synthesis Active"
        : "⚡ Executed On-Device (Gemini Nano) | 0ms Network Latency | 100% Air-Gapped | $0 Cost"}
      {result && <div className="mt-1 text-muted-foreground">engine: {result.source === "rules" ? "local protocol engine" : result.source === "nano" ? "Gemini Nano" : "Cloud Gemini"} · {result.ms}ms{result.note ? ` · ${result.note}` : ""}</div>}
    </div>
  );
}

function Panel({ title, children, className }: { title: string; children: React.ReactNode; className?: string }) {
  return (
    <section className={cn("border border-border bg-card p-4", className)}>
      <h2 className="mb-3 text-xs font-bold uppercase tracking-[0.2em] text-muted-foreground">▌{title}</h2>
      {children}
    </section>
  );
}

const num = "w-full border border-input bg-background px-2 py-1.5 font-mono text-lg text-foreground focus:outline-hidden focus:ring-2 focus:ring-ring";

export function AegisApp() {
  const [mode, setMode] = useState<NetMode>("offline");
  const [patients, setPatients] = useState<Patient[]>(() => scenarioPatients());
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
    const n = patients.filter((p) => p.team === form.team).length + 1;
    const tag = `${form.team[0]}-${String(n).padStart(2, "0")}`;
    const p: Patient = {
      id: `${tag}-${patients.length}`, tag, team: form.team, age: form.age, weightKg: estimateWeight(form.age), ambulatory: form.ambulatory,
      vitals: { hr: form.hr, sbp: form.sbp, dbp: form.dbp, spo2: form.spo2, rr: form.rr, gcs: form.gcs }, injuries: inj,
      allergies: form.allergies.split(",").map((s) => s.trim()).filter(Boolean), meds: form.meds.split(",").map((s) => s.trim()).filter(Boolean),
      symptoms: form.symptoms, transport: "AWAITING", createdAt: Date.now(), ...preview,
    };
    setPatients((ps) => [p, ...ps]); setSelected(p.id); setInj([]); setForm((f) => ({ ...f, symptoms: "", allergies: "", meds: "" }));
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
    <div className="min-h-screen bg-background text-foreground">
      <header className="sticky top-0 z-10 border-b-2 border-border bg-background/95 backdrop-blur">
        <div className="mx-auto grid max-w-[1500px] grid-cols-[minmax(0,1fr)_auto] items-center gap-3 px-4 py-3">
          <div className="min-w-0">
            <h1 className="truncate text-2xl font-bold tracking-widest">AEGIS<span className="text-neon">//</span>TRIAGE</h1>
            <p className="truncate font-mono text-[11px] text-muted-foreground">MCI DRILL · OPERATION FAULTLINE · M6.9 EARTHQUAKE · SECTOR 4</p>
          </div>
          <div className="flex items-center gap-3">
            <span className="hidden text-xs uppercase tracking-widest text-muted-foreground sm:inline">Simulate Network State</span>
            <div role="group" aria-label="Simulate Network State" className="flex border-2 border-border font-mono text-xs font-semibold">
              <button aria-pressed={!online} onClick={() => setMode("offline")} className={cn("px-3 py-2", !online ? "bg-neon text-background" : "text-muted-foreground")}>⚡ Offline Field Mode</button>
              <button aria-pressed={online} onClick={() => setMode("online")} className={cn("px-3 py-2", online ? "bg-cloud text-background" : "text-muted-foreground")}>☁️ Online Uplink Mode</button>
            </div>
          </div>
        </div>
        <div className={cn("px-4 py-1 text-center font-mono text-[11px] font-semibold", online ? "bg-cloud text-background" : "bg-neon text-background")}>
          {online ? "UPLINK ESTABLISHED — escalating to regional command via Firebase AI Logic" : "NO CONNECTIVITY — all inference running on-device, air-gapped"}
        </div>
      </header>

      <main className="mx-auto grid max-w-[1500px] gap-4 p-4 lg:grid-cols-[380px_minmax(0,1fr)_420px]">
        <Panel title="Patient Intake">
          <form onSubmit={admit} className="space-y-3">
            <div className="grid grid-cols-3 gap-2">
              {([["hr", "HR bpm"], ["sbp", "SBP"], ["dbp", "DBP"], ["spo2", "SpO₂ %"], ["rr", "Resp /min"], ["gcs", "GCS 3-15"]] as const).map(([k, l]) => (
                <label key={k} className="text-[11px] uppercase tracking-wider text-muted-foreground">{l}
                  <input type="number" className={num} value={form[k]} min={0} max={k === "gcs" ? 15 : 300} onChange={(e) => setForm({ ...form, [k]: Number(e.target.value) })} />
                </label>
              ))}
              <label className="text-[11px] uppercase tracking-wider text-muted-foreground">Age
                <input type="number" className={num} value={form.age} min={0} max={110} onChange={(e) => setForm({ ...form, age: Number(e.target.value) })} />
              </label>
              <label className="col-span-2 text-[11px] uppercase tracking-wider text-muted-foreground">Team
                <select className={num} value={form.team} onChange={(e) => setForm({ ...form, team: e.target.value })}>
                  {["Alpha", "Bravo", "Charlie", "Delta"].map((t) => <option key={t}>{t}</option>)}
                </select>
              </label>
            </div>
            <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="size-5 accent-primary" checked={form.ambulatory} onChange={(e) => setForm({ ...form, ambulatory: e.target.checked })} />Walking wounded (ambulatory)</label>
            <fieldset>
              <legend className="mb-1 text-[11px] uppercase tracking-wider text-muted-foreground">Injuries</legend>
              <div className="grid grid-cols-2 gap-1.5">
                {INJURIES.map((i) => {
                  const on = inj.includes(i.id);
                  return <button type="button" key={i.id} aria-pressed={on} onClick={() => setInj(on ? inj.filter((x) => x !== i.id) : [...inj, i.id])}
                    className={cn("border px-2 py-2 text-left text-sm font-semibold", on ? "border-t-red bg-t-red/20 text-foreground" : "border-border text-muted-foreground")}>{on ? "■" : "□"} {i.label}</button>;
                })}
              </div>
            </fieldset>
            <label className="block text-[11px] uppercase tracking-wider text-muted-foreground">Symptoms (voice / text)
              <div className="flex gap-1.5">
                <textarea rows={2} className={cn(num, "text-sm")} value={form.symptoms} onChange={(e) => setForm({ ...form, symptoms: e.target.value })} placeholder="e.g. crush injury, pale, confused" />
                <button type="button" onClick={dictate} aria-label="Dictate symptoms" className={cn("border px-3", listening ? "border-t-red text-t-red" : "border-border")}>🎙</button>
              </div>
            </label>
            <div className="grid grid-cols-2 gap-2">
              <label className="text-[11px] uppercase tracking-wider text-muted-foreground">Allergies<input className={cn(num, "text-sm")} value={form.allergies} onChange={(e) => setForm({ ...form, allergies: e.target.value })} placeholder="penicillin" /></label>
              <label className="text-[11px] uppercase tracking-wider text-muted-foreground">Current meds<input className={cn(num, "text-sm")} value={form.meds} onChange={(e) => setForm({ ...form, meds: e.target.value })} placeholder="warfarin" /></label>
            </div>
            <div className={cn("p-2 text-center text-sm font-bold uppercase tracking-widest", TRI_CLS[preview.triage])}>Live START: {TRIAGE_LABEL[preview.triage]}</div>
            <button disabled={busy} className="w-full bg-primary py-3 text-sm font-bold uppercase tracking-widest text-primary-foreground disabled:opacity-60">Triage &amp; register patient</button>
          </form>
        </Panel>

        <div className="space-y-4">
          <Panel title="Bedside AI Triage">
            {sel ? (
              <div>
                <div className={cn("grid grid-cols-[minmax(0,1fr)_auto] items-center gap-2 border-l-4 pl-3", TRI_BORDER[sel.triage])}>
                  <div className="min-w-0"><div className="font-mono text-3xl font-bold">{sel.tag}</div><div className="truncate text-sm text-muted-foreground">{sel.age}y · {sel.weightKg}kg · Team {sel.team} · {sel.symptoms}</div></div>
                  <span className={cn("px-3 py-1.5 text-sm font-bold uppercase", TRI_CLS[sel.triage])}>{TRIAGE_LABEL[sel.triage]}</span>
                </div>
                <ul className="mt-3 space-y-1 font-mono text-sm">{sel.rationale.map((r) => <li key={r}>▸ {r}</li>)}</ul>
                <div className="mt-3 space-y-1.5">
                  {contraindications(sel).map((a) => <div key={a.text} className={cn("border-l-4 px-2 py-1.5 text-sm font-semibold", a.level === "critical" ? "border-t-red bg-t-red/15" : "border-t-yellow bg-t-yellow/10")}>{a.level === "critical" ? "⛔" : "⚠"} {a.text}</div>)}
                  {contraindications(sel).length === 0 && <div className="text-sm text-muted-foreground">No drug contraindications or allergies flagged.</div>}
                </div>
                <button onClick={() => analyse(sel)} disabled={busy} className="mt-3 border border-primary px-3 py-2 text-xs font-bold uppercase tracking-widest text-primary disabled:opacity-60">{busy ? "Running…" : "Run AI bedside assessment"}</button>
                {bedside && <pre className="mt-3 whitespace-pre-wrap border border-border bg-background p-3 font-mono text-xs">{bedside.text}</pre>}
                <Telemetry mode={mode} result={bedside} />
              </div>
            ) : <p className="text-sm text-muted-foreground">Select a patient on the board.</p>}
          </Panel>

          <Panel title="Live Incident Board">
            <div className="mb-3 flex flex-wrap gap-2 font-mono text-xs">
              <select aria-label="Filter by triage" className="border border-input bg-background p-1.5" value={filter.triage} onChange={(e) => setFilter({ ...filter, triage: e.target.value as Triage | "ALL" })}>
                <option value="ALL">All triage</option>{(Object.keys(TRIAGE_LABEL) as Triage[]).map((t) => <option key={t} value={t}>{TRIAGE_LABEL[t]}</option>)}
              </select>
              <select aria-label="Filter by transport" className="border border-input bg-background p-1.5" value={filter.transport} onChange={(e) => setFilter({ ...filter, transport: e.target.value as Transport | "ALL" })}>
                {["ALL", "AWAITING", "GROUND", "AIR", "TREATED_ON_SITE"].map((t) => <option key={t} value={t}>{t === "ALL" ? "All transport" : t.replaceAll("_", " ")}</option>)}
              </select>
              <select aria-label="Filter by vitals" className="border border-input bg-background p-1.5" value={filter.stability} onChange={(e) => setFilter({ ...filter, stability: e.target.value as "ALL" })}>
                <option value="ALL">All vitals</option><option value="STABLE">Stable</option><option value="UNSTABLE">Unstable</option>
              </select>
              <span className="ml-auto self-center text-muted-foreground">{shown.length}/{patients.length} shown</span>
            </div>
            <div className="grid gap-2 sm:grid-cols-2 2xl:grid-cols-3">
              {shown.map((p) => (
                <button key={p.id} onClick={() => { setSelected(p.id); setBedside(null); }} className={cn("border-l-4 border bg-background p-2.5 text-left", TRI_BORDER[p.triage], selected === p.id && "ring-2 ring-ring")}>
                  <div className="flex items-center justify-between"><span className="font-mono text-lg font-bold">{p.tag}</span><span className={cn("px-1.5 text-[10px] font-bold", TRI_CLS[p.triage])}>{p.triage}</span></div>
                  <div className="font-mono text-[11px] text-muted-foreground">HR {p.vitals.hr} · BP {p.vitals.sbp}/{p.vitals.dbp} · SpO₂ {p.vitals.spo2} · GCS {p.vitals.gcs}</div>
                  <div className="mt-1 flex justify-between text-[11px]"><span className={stable(p) ? "text-t-green" : "text-t-red"}>{stable(p) ? "● STABLE" : "● UNSTABLE"}</span><span className="text-muted-foreground">{p.transport.replaceAll("_", " ")}</span></div>
                </button>
              ))}
            </div>
          </Panel>
        </div>

        <div className="space-y-4">
          <Panel title="Pediatric Dosage Calculator">
            <p className="mb-2 font-mono text-xs text-muted-foreground">{sel ? `${sel.tag}: ` : ""}est. weight <b className="text-foreground">{pedWeight} kg</b> (APLS: (age+4)×2)</p>
            <table className="w-full font-mono text-xs"><tbody>
              {pediatricDoses(pedWeight).map((d) => <tr key={d.drug} className="border-b border-border"><td className="py-1 pr-2">{d.drug}<div className="text-muted-foreground">{d.perKg} · max {d.max}</div></td><td className="text-right text-base font-bold text-neon">{d.dose}</td></tr>)}
            </tbody></table>
            <Telemetry mode="offline" />
          </Panel>

          <Panel title="Regional Command (Cloud Escalation)" className={online ? "border-cloud" : ""}>
            {!online ? (
              <div className="border border-dashed border-border p-4 text-center text-sm text-muted-foreground">
                🔒 Uplink unavailable. {patients.length} casualties are queued locally and will sync when connectivity returns.
                <button onClick={() => setMode("online")} className="mt-3 block w-full border border-cloud py-2 text-xs font-bold uppercase text-cloud">Restore uplink</button>
              </div>
            ) : (
              <div className="space-y-4">
                <div className="grid grid-cols-4 gap-1 text-center">{(Object.keys(synth.counts) as Triage[]).map((t) => <div key={t} className={cn("py-2", TRI_CLS[t])}><div className="font-mono text-2xl font-bold">{synth.counts[t]}</div><div className="text-[10px] font-bold">{t}</div></div>)}</div>
                <div className="font-mono text-xs text-muted-foreground">Teams: {Object.entries(synth.byTeam).map(([k, v]) => `${k} ${v}`).join(" · ")}</div>
                <div>
                  <h3 className="mb-1 text-xs font-bold uppercase tracking-widest">Hospital load balancing</h3>
                  {synth.allocation.map((a) => <div key={a.hospital} className="mb-1.5 text-xs"><div className="flex justify-between"><span>{a.hospital}</span><span className="font-mono">{a.assigned}/{a.capacity}</span></div><div className="h-1.5 bg-muted"><div className="h-full bg-cloud" style={{ width: `${Math.min(100, (a.assigned / a.capacity) * 100)}%` }} /></div></div>)}
                </div>
                <div>
                  <h3 className="mb-1 text-xs font-bold uppercase tracking-widest">Transport priority queue</h3>
                  <ol className="space-y-1 font-mono text-xs">{synth.queue.map((q, i) => <li key={q.tag} className="grid grid-cols-[1.5rem_3rem_minmax(0,1fr)_auto] items-center gap-1"><span className="text-muted-foreground">{i + 1}.</span><span className={cn("px-1 text-center font-bold", TRI_CLS[q.triage])}>{q.tag}</span><span className="truncate">{q.dest}</span><span className={q.mode === "AIR" ? "text-cloud" : ""}>{q.mode === "AIR" ? "🚁 AIR" : "🚑 GND"}</span></li>)}</ol>
                </div>
                <button onClick={genSitrep} disabled={busy} className="w-full bg-cloud py-2 text-xs font-bold uppercase tracking-widest text-background disabled:opacity-60">{busy ? "Synthesizing…" : "Generate SITREP"}</button>
                {sitrep && <pre className="whitespace-pre-wrap border border-border bg-background p-3 font-mono text-xs">{sitrep.text}</pre>}
              </div>
            )}
            <Telemetry mode={mode} result={sitrep} />
          </Panel>
        </div>
      </main>
    </div>
  );
}
