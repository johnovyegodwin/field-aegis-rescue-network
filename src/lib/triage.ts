export type Triage = "IMMEDIATE" | "DELAYED" | "MINIMAL" | "EXPECTANT";
export type Transport = "AWAITING" | "GROUND" | "AIR" | "TREATED_ON_SITE";
export type Injury = "burns" | "blunt" | "hemorrhage" | "inhalation" | "fracture" | "penetrating";

export interface Vitals {
  hr: number; sbp: number; dbp: number; spo2: number; rr: number; gcs: number;
}
export interface Patient {
  id: string; tag: string; team: string; age: number; weightKg: number; ambulatory: boolean;
  vitals: Vitals; injuries: Injury[]; allergies: string[]; meds: string[]; symptoms: string;
  triage: Triage; transport: Transport; createdAt: number; rationale: string[];
}

export const TRIAGE_LABEL: Record<Triage, string> = {
  IMMEDIATE: "Immediate · Red", DELAYED: "Delayed · Yellow", MINIMAL: "Minimal · Green", EXPECTANT: "Expectant · Black",
};

/** START (adult) / JumpSTART-style (child < 8) algorithm. Deterministic so it works fully offline. */
export function startTriage(p: Pick<Patient, "age" | "ambulatory" | "vitals" | "injuries">): { triage: Triage; rationale: string[] } {
  const { vitals: v, age } = p;
  const r: string[] = [];
  const child = age < 8;
  if (p.ambulatory && v.rr > 0 && v.gcs >= 14) { r.push("Ambulatory, follows commands"); return { triage: "MINIMAL", rationale: r }; }
  if (v.rr === 0) { r.push("Apneic after airway repositioning"); return { triage: "EXPECTANT", rationale: r }; }
  if (v.gcs <= 3 && v.hr === 0) { r.push("No pulse, unresponsive"); return { triage: "EXPECTANT", rationale: r }; }
  const rrHigh = child ? v.rr > 45 || v.rr < 15 : v.rr > 30;
  if (rrHigh) r.push(`Respirations ${v.rr}/min out of range`);
  const perfusion = v.hr > 120 || v.sbp < 90 || v.spo2 < 90;
  if (perfusion) r.push(`Perfusion compromised (HR ${v.hr}, SBP ${v.sbp}, SpO₂ ${v.spo2}%)`);
  const mental = v.gcs < 13;
  if (mental) r.push(`Altered mental status (GCS ${v.gcs})`);
  if (p.injuries.includes("hemorrhage") && v.sbp < 100) r.push("Uncontrolled hemorrhage with hypotension");
  if (p.injuries.includes("inhalation") && v.spo2 < 94) r.push("Inhalation injury with desaturation");
  if (rrHigh || perfusion || mental || r.length) return { triage: "IMMEDIATE", rationale: r };
  r.push("Breathing, perfusing, follows commands, non-ambulatory");
  return { triage: "DELAYED", rationale: r };
}

export interface Alert { level: "critical" | "warning"; text: string }
const RULES: { drug: string; when: (p: Patient) => string | null }[] = [
  { drug: "Morphine", when: (p) => p.vitals.sbp < 90 ? "Hypotension (SBP<90): opioids may precipitate collapse" : p.vitals.rr < 12 ? "Respiratory depression risk (RR<12)" : null },
  { drug: "Ketamine", when: (p) => p.vitals.sbp > 180 ? "Severe hypertension: ketamine raises BP" : null },
  { drug: "TXA", when: (p) => p.meds.some((m) => /estrogen|contracept/i.test(m)) ? "Thrombosis risk with estrogen therapy" : null },
  { drug: "Ibuprofen/NSAIDs", when: (p) => p.injuries.includes("hemorrhage") || p.meds.some((m) => /warfarin|apixaban|clopidogrel/i.test(m)) ? "Bleeding risk: avoid NSAIDs" : null },
  { drug: "Succinylcholine", when: (p) => p.injuries.includes("burns") ? "Burns: hyperkalemia risk after 24h" : null },
];
export function contraindications(p: Patient): Alert[] {
  const out: Alert[] = [];
  for (const a of p.allergies) {
    if (/penicillin|amox/i.test(a)) out.push({ level: "critical", text: "PENICILLIN ALLERGY — avoid amoxicillin/ampicillin; caution cephalosporins" });
    else if (/morphine|opioid|codeine/i.test(a)) out.push({ level: "critical", text: "OPIOID ALLERGY — use ketamine or fentanyl with monitoring" });
    else if (/latex/i.test(a)) out.push({ level: "warning", text: "LATEX ALLERGY — use nitrile gloves / latex-free kit" });
    else if (/sulfa/i.test(a)) out.push({ level: "warning", text: "SULFA ALLERGY — avoid sulfonamide antibiotics" });
    else if (a.trim()) out.push({ level: "warning", text: `Reported allergy: ${a}` });
  }
  if (p.meds.some((m) => /warfarin|apixaban|rivaroxaban/i.test(m))) out.push({ level: "critical", text: "ANTICOAGULATED — expect severe bleeding, prioritise TXA & pressure" });
  for (const r of RULES) { const t = r.when(p); if (t) out.push({ level: "warning", text: `${r.drug}: ${t}` }); }
  return out;
}

/** Broselow-style estimate (APLS): weight = (age + 4) × 2 for 1–10 yrs. */
export function estimateWeight(age: number) {
  if (age < 1) return 6; if (age <= 10) return (age + 4) * 2; return Math.min(70, 3 * age + 7);
}
export interface Dose { drug: string; perKg: string; dose: string; max: string }
export function pediatricDoses(weightKg: number): Dose[] {
  const w = Math.max(1, weightKg);
  const d = (mgkg: number, max: number, unit = "mg") => `${Math.min(mgkg * w, max).toFixed(mgkg * w < 1 ? 2 : 1)} ${unit}`;
  return [
    { drug: "Epinephrine (1:10,000) IV/IO", perKg: "0.01 mg/kg", dose: d(0.01, 1), max: "1 mg" },
    { drug: "Epinephrine IM (anaphylaxis)", perKg: "0.01 mg/kg", dose: d(0.01, 0.5), max: "0.5 mg" },
    { drug: "Fentanyl IN", perKg: "1.5 mcg/kg", dose: d(1.5, 100, "mcg"), max: "100 mcg" },
    { drug: "Ketamine IV (analgesia)", perKg: "0.3 mg/kg", dose: d(0.3, 25), max: "25 mg" },
    { drug: "Midazolam IN (seizure)", perKg: "0.2 mg/kg", dose: d(0.2, 10), max: "10 mg" },
    { drug: "TXA IV", perKg: "15 mg/kg", dose: d(15, 1000), max: "1 g" },
    { drug: "Normal saline bolus", perKg: "20 mL/kg", dose: d(20, 1000, "mL"), max: "1 L" },
  ];
}

export interface Hospital { name: string; traumaLevel: 1 | 2 | 3; bedsFree: number; icuFree: number; burnUnit: boolean; groundMin: number; airMin: number }
export const HOSPITALS: Hospital[] = [
  { name: "St. Mercy Level I Trauma", traumaLevel: 1, bedsFree: 6, icuFree: 2, burnUnit: true, groundMin: 42, airMin: 14 },
  { name: "Ridgeview Regional", traumaLevel: 2, bedsFree: 14, icuFree: 4, burnUnit: false, groundMin: 25, airMin: 10 },
  { name: "Valley Community", traumaLevel: 3, bedsFree: 22, icuFree: 1, burnUnit: false, groundMin: 12, airMin: 6 },
  { name: "Northgate Children's", traumaLevel: 1, bedsFree: 5, icuFree: 3, burnUnit: true, groundMin: 55, airMin: 18 },
];

export interface Synthesis {
  counts: Record<Triage, number>; byTeam: Record<string, number>;
  queue: { tag: string; triage: Triage; mode: "AIR" | "GROUND"; dest: string; score: number }[];
  allocation: { hospital: string; assigned: number; capacity: number }[];
}
const SEV: Record<Triage, number> = { IMMEDIATE: 3, DELAYED: 2, MINIMAL: 1, EXPECTANT: 0 };
export function regionalSynthesis(patients: Patient[]): Synthesis {
  const counts: Record<Triage, number> = { IMMEDIATE: 0, DELAYED: 0, MINIMAL: 0, EXPECTANT: 0 };
  const byTeam: Record<string, number> = {};
  for (const p of patients) { counts[p.triage]++; byTeam[p.team] = (byTeam[p.team] ?? 0) + 1; }
  const load = new Map(HOSPITALS.map((h) => [h.name, 0]));
  const queue = patients
    .filter((p) => p.triage === "IMMEDIATE" || p.triage === "DELAYED")
    .map((p) => ({ p, score: SEV[p.triage] * 100 + (15 - p.vitals.gcs) * 4 + Math.max(0, 95 - p.vitals.spo2) * 2 + Math.max(0, 100 - p.vitals.sbp) }))
    .sort((a, b) => b.score - a.score)
    .map(({ p, score }) => {
      const needsBurn = p.injuries.includes("burns"); const child = p.age < 16;
      const pick = HOSPITALS
        .filter((h) => (load.get(h.name) ?? 0) < h.bedsFree && (!needsBurn || h.burnUnit || p.triage !== "IMMEDIATE"))
        .sort((a, b) => (p.triage === "IMMEDIATE" ? a.traumaLevel - b.traumaLevel : 0) + (child && b.name.includes("Children") ? 1 : 0) - (child && a.name.includes("Children") ? 1 : 0) || a.groundMin - b.groundMin)[0] ?? HOSPITALS[0]!;
      load.set(pick.name, (load.get(pick.name) ?? 0) + 1);
      const mode: "AIR" | "GROUND" = p.triage === "IMMEDIATE" && pick.groundMin > 20 && score > 340 ? "AIR" : "GROUND";
      return { tag: p.tag, triage: p.triage, mode, dest: pick.name, score };
    });
  return { counts, byTeam, queue, allocation: HOSPITALS.map((h) => ({ hospital: h.name, assigned: load.get(h.name) ?? 0, capacity: h.bedsFree })) };
}

export function templateSitrep(s: Synthesis, total: number) {
  const air = s.queue.filter((q) => q.mode === "AIR").length;
  return `SITREP — MCI DRILL "OPERATION FAULTLINE"
1. SITUATION: ${total} casualties registered across ${Object.keys(s.byTeam).length} field teams.
2. TRIAGE: RED ${s.counts.IMMEDIATE} / YELLOW ${s.counts.DELAYED} / GREEN ${s.counts.MINIMAL} / BLACK ${s.counts.EXPECTANT}.
3. TRANSPORT: ${s.queue.length} queued — ${air} air medevac, ${s.queue.length - air} ground.
4. HOSPITAL LOAD: ${s.allocation.map((a) => `${a.hospital} ${a.assigned}/${a.capacity}`).join("; ")}.
5. REQUESTS: Additional ALS units for RED backlog; burn supplies to St. Mercy.`;
}
