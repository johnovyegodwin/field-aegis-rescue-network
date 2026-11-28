import { useState } from "react";
import { useNavigate } from "@tanstack/react-router";
import { Button } from "@/components/ui/button";
import { useIncident } from "@/components/aegis/incident-context";
import { INJURIES, ModuleHeader, Panel, TRI_CLS, lbl, num } from "@/components/aegis/shared";
import { estimateWeight, startTriage, TRIAGE_LABEL, type Injury, type Patient } from "@/lib/triage";
import { cn } from "@/lib/utils";

const INITIAL_FORM = {
  team: "Alpha",
  age: 30,
  ambulatory: false,
  hr: 110,
  sbp: 110,
  dbp: 70,
  spo2: 96,
  rr: 22,
  gcs: 15,
  symptoms: "",
  allergies: "",
  meds: "",
};

export function IntakeModule() {
  const { patients, storage, busy, saveError, setSaveError, selectPatient, analyse } = useIncident();
  const navigate = useNavigate();
  const [form, setForm] = useState(INITIAL_FORM);
  const [injuries, setInjuries] = useState<Injury[]>([]);
  const [listening, setListening] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const preview = startTriage({ age: form.age, ambulatory: form.ambulatory, vitals: form, injuries });

  async function admit(event: React.FormEvent) {
    event.preventDefault();
    if (busy || submitting) return;
    setSubmitting(true);
    const nextNumber = patients.filter((patient) => patient.team === form.team).length + 1;
    const patient: Patient = {
      id: crypto.randomUUID(),
      tag: `${form.team[0]}-${String(nextNumber).padStart(2, "0")}`,
      team: form.team,
      age: form.age,
      weightKg: estimateWeight(form.age),
      ambulatory: form.ambulatory,
      vitals: { hr: form.hr, sbp: form.sbp, dbp: form.dbp, spo2: form.spo2, rr: form.rr, gcs: form.gcs },
      injuries,
      allergies: form.allergies.split(",").map((value) => value.trim()).filter(Boolean),
      meds: form.meds.split(",").map((value) => value.trim()).filter(Boolean),
      symptoms: form.symptoms,
      transport: "AWAITING",
      createdAt: Date.now(),
      ...preview,
    };
    setSaveError(null);
    try {
      await storage.persist(patient);
    } catch {
      setSaveError("Patient could not be saved on this device. Please retry before clearing the intake.");
      setSubmitting(false);
      return;
    }
    selectPatient(patient.id);
    setInjuries([]);
    setForm((current) => ({ ...current, symptoms: "", allergies: "", meds: "" }));
    try {
      await analyse(patient);
      await navigate({ to: "/bedside" });
    } finally {
      setSubmitting(false);
    }
  }

  function dictate() {
    const speechWindow = window as unknown as {
      SpeechRecognition?: new () => SpeechRecognitionLike;
      webkitSpeechRecognition?: new () => SpeechRecognitionLike;
    };
    const Recognition = speechWindow.SpeechRecognition ?? speechWindow.webkitSpeechRecognition;
    if (!Recognition) {
      alert("Voice input isn't supported in this browser.");
      return;
    }
    const recognition = new Recognition();
    recognition.lang = "en-US";
    setListening(true);
    recognition.onresult = (event) =>
      setForm((current) => ({
        ...current,
        symptoms: `${current.symptoms} ${event.results[0]?.[0]?.transcript ?? ""}`.trim(),
      }));
    recognition.onend = () => setListening(false);
    recognition.start();
  }

  return (
    <div className="space-y-5">
      <ModuleHeader
        number="01 · Capture"
        title="Patient Intake"
        description="Register a casualty at the point of injury. The live START assessment updates immediately and remains available without connectivity."
      />
      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,1.35fr)_minmax(320px,0.65fr)]">
        <Panel title="Casualty registration">
          <form onSubmit={admit} className="space-y-4">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              {([
                ["hr", "HR bpm"],
                ["sbp", "SBP"],
                ["dbp", "DBP"],
                ["spo2", "SpO₂ %"],
                ["rr", "Resp /min"],
                ["gcs", "GCS 3-15"],
              ] as const).map(([key, label]) => (
                <label key={key} className={lbl}>
                  {label}
                  <input
                    type="number"
                    className={num}
                    value={form[key]}
                    min={0}
                    max={key === "gcs" ? 15 : key === "spo2" ? 100 : 300}
                    onChange={(event) => setForm({ ...form, [key]: Number(event.target.value) })}
                  />
                </label>
              ))}
              <label className={lbl}>
                Age
                <input
                  type="number"
                  className={num}
                  value={form.age}
                  min={0}
                  max={110}
                  onChange={(event) => setForm({ ...form, age: Number(event.target.value) })}
                />
              </label>
              <label className={lbl}>
                Team
                <select className={num} value={form.team} onChange={(event) => setForm({ ...form, team: event.target.value })}>
                  {["Alpha", "Bravo", "Charlie", "Delta"].map((team) => (
                    <option key={team}>{team}</option>
                  ))}
                </select>
              </label>
            </div>
            <label className="flex cursor-pointer items-center gap-2.5 rounded-lg border border-border bg-surface px-3 py-2.5 text-sm">
              <input
                type="checkbox"
                className="size-4 accent-primary"
                checked={form.ambulatory}
                onChange={(event) => setForm({ ...form, ambulatory: event.target.checked })}
              />
              Walking wounded (ambulatory)
            </label>
            <fieldset>
              <legend className={cn(lbl, "mb-1.5")}>Injuries</legend>
              <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
                {INJURIES.map((injury) => {
                  const active = injuries.includes(injury.id);
                  return (
                    <button
                      type="button"
                      key={injury.id}
                      aria-pressed={active}
                      onClick={() => setInjuries(active ? injuries.filter((item) => item !== injury.id) : [...injuries, injury.id])}
                      className={cn(
                        "flex items-center gap-2 rounded-lg border px-2.5 py-2 text-left text-sm font-medium transition-all",
                        active
                          ? "border-t-red/60 bg-t-red/15 text-foreground"
                          : "border-border bg-surface text-muted-foreground hover:border-foreground/20 hover:text-foreground",
                      )}
                    >
                      <span className={cn("size-2 rounded-full", active ? "bg-t-red" : "bg-muted")} />
                      {injury.label}
                    </button>
                  );
                })}
              </div>
            </fieldset>
            <label className={cn(lbl, "block")}>
              Symptoms (voice / text)
              <div className="flex gap-1.5">
                <textarea
                  rows={3}
                  className={cn(num, "font-sans text-sm normal-case tracking-normal")}
                  value={form.symptoms}
                  onChange={(event) => setForm({ ...form, symptoms: event.target.value })}
                  placeholder="e.g. crush injury, pale, confused"
                />
                <button
                  type="button"
                  onClick={dictate}
                  aria-label="Dictate symptoms"
                  className={cn(
                    "mt-1 rounded-lg border px-3 transition-colors",
                    listening ? "border-t-red bg-t-red/15 text-t-red" : "border-border bg-surface hover:border-foreground/20",
                  )}
                >
                  🎙
                </button>
              </div>
            </label>
            <div className="grid gap-3 sm:grid-cols-2">
              <label className={lbl}>
                Allergies
                <input
                  className={cn(num, "font-sans text-sm")}
                  value={form.allergies}
                  onChange={(event) => setForm({ ...form, allergies: event.target.value })}
                  placeholder="penicillin"
                />
              </label>
              <label className={lbl}>
                Current meds
                <input
                  className={cn(num, "font-sans text-sm")}
                  value={form.meds}
                  onChange={(event) => setForm({ ...form, meds: event.target.value })}
                  placeholder="warfarin"
                />
              </label>
            </div>
            <div className={cn("rounded-lg p-2.5 text-center font-display text-sm font-bold uppercase tracking-[0.16em] transition-colors", TRI_CLS[preview.triage])}>
              Live START: {TRIAGE_LABEL[preview.triage]}
            </div>
            {saveError && <p role="alert" className="text-sm text-destructive">{saveError}</p>}
            <Button
              disabled={busy || submitting || !storage.ready}
              className="h-auto w-full rounded-xl bg-gradient-brand py-3.5 font-display text-sm font-bold uppercase tracking-[0.18em] text-primary-foreground shadow-[0_10px_30px_-10px_var(--neon)] transition-transform hover:-translate-y-0.5 disabled:opacity-60"
            >
              {submitting ? "Registering casualty…" : "Triage & register patient"}
            </Button>
          </form>
        </Panel>

        <div className="space-y-5">
          <Panel title="Live protocol assessment">
            <div className={cn("rounded-xl border border-border p-5 text-center", TRI_CLS[preview.triage])}>
              <div className="text-[10px] font-bold uppercase tracking-[0.2em] opacity-80">Projected category</div>
              <div className="mt-1 font-display text-2xl font-bold uppercase tracking-wider">{TRIAGE_LABEL[preview.triage]}</div>
            </div>
            <dl className="mt-4 grid grid-cols-2 gap-3 text-sm">
              <div className="rounded-lg border border-border bg-surface p-3">
                <dt className="text-[10px] uppercase tracking-wider text-muted-foreground">Estimated weight</dt>
                <dd className="mt-1 font-mono text-xl font-semibold">{estimateWeight(form.age)} kg</dd>
              </div>
              <div className="rounded-lg border border-border bg-surface p-3">
                <dt className="text-[10px] uppercase tracking-wider text-muted-foreground">Assigned team</dt>
                <dd className="mt-1 font-display text-xl font-semibold">{form.team}</dd>
              </div>
            </dl>
            <ul className="mt-4 space-y-2 text-sm">
              {preview.rationale.map((reason) => (
                <li key={reason} className="flex gap-2"><span className="text-neon">▸</span>{reason}</li>
              ))}
            </ul>
          </Panel>
          <Panel title="Offline field assurance">
            <p className="text-sm leading-relaxed text-muted-foreground">
              Registration saves to this device first. Signed-in responders can sync queued records when uplink is restored; no cloud response is required to classify this casualty.
            </p>
          </Panel>
        </div>
      </div>
    </div>
  );
}

interface SpeechRecognitionLike {
  lang: string;
  onresult: (event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void;
  onend: () => void;
  start: () => void;
}
