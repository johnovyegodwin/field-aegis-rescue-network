import { createContext, useContext, useMemo, useState, type Dispatch, type ReactNode, type SetStateAction } from "react";
import { usePatientRecords } from "@/hooks/use-patient-records";
import type { AIResult, NetMode } from "@/lib/hybrid";
import {
  TRIAGE_LABEL,
  contraindications,
  regionalSynthesis,
  templateSitrep,
  type Patient,
} from "@/lib/triage";

type PatientStorage = ReturnType<typeof usePatientRecords>;
type Synthesis = ReturnType<typeof regionalSynthesis>;

interface IncidentContextValue {
  mode: NetMode;
  setMode: Dispatch<SetStateAction<NetMode>>;
  storage: PatientStorage;
  patients: Patient[];
  selected: string | null;
  sel: Patient | null;
  selectPatient: (id: string | null) => void;
  synth: Synthesis;
  bedside: AIResult | null;
  sitrep: AIResult | null;
  busy: boolean;
  saveError: string | null;
  setSaveError: Dispatch<SetStateAction<string | null>>;
  analyse: (patient: Patient) => Promise<void>;
  genSitrep: () => Promise<void>;
}

const IncidentContext = createContext<IncidentContextValue | null>(null);

export function IncidentProvider({ children }: { children: ReactNode }) {
  const [mode, setMode] = useState<NetMode>("offline");
  const storage = usePatientRecords(mode === "online");
  const { patients } = storage;
  const [selected, setSelected] = useState<string | null>("A-02");
  const [bedside, setBedside] = useState<AIResult | null>(null);
  const [sitrep, setSitrep] = useState<AIResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  const sel = patients.find((patient) => patient.id === selected) ?? null;
  const synth = useMemo(() => regionalSynthesis(patients), [patients]);

  function selectPatient(id: string | null) {
    setSelected(id);
    setBedside(null);
  }

  async function analyse(patient: Patient) {
    setBusy(true);
    setBedside(null);
    try {
      const alerts = contraindications(patient);
      const fallback = `${TRIAGE_LABEL[patient.triage]}. ${patient.rationale.join("; ")}. ${alerts.length ? `Alerts: ${alerts.map((alert) => alert.text).join(" | ")}` : "No contraindications flagged."}`;
      const { runHybrid } = await import("@/lib/hybrid");
      const prompt = `You are a field paramedic triage assistant. In 3 terse bullet lines, give immediate bedside actions for: age ${patient.age}, HR ${patient.vitals.hr}, BP ${patient.vitals.sbp}/${patient.vitals.dbp}, SpO2 ${patient.vitals.spo2}, RR ${patient.vitals.rr}, GCS ${patient.vitals.gcs}, injuries ${patient.injuries.join(",") || "none"}, allergies ${patient.allergies.join(",") || "none"}, meds ${patient.meds.join(",") || "none"}, notes: ${patient.symptoms}. START category: ${patient.triage}.`;
      setBedside(await runHybrid(mode, prompt, fallback));
    } finally {
      setBusy(false);
    }
  }

  async function genSitrep() {
    setBusy(true);
    setSitrep(null);
    try {
      const { runHybrid } = await import("@/lib/hybrid");
      const fallback = templateSitrep(synth, patients.length);
      const prompt = `Write a concise incident command SITREP (numbered sections: Situation, Triage, Transport, Hospital load, Requests) from this data: ${JSON.stringify({ counts: synth.counts, teams: synth.byTeam, queue: synth.queue.slice(0, 8), allocation: synth.allocation })}`;
      setSitrep(await runHybrid("online", prompt, fallback));
    } finally {
      setBusy(false);
    }
  }

  const value: IncidentContextValue = {
    mode,
    setMode,
    storage,
    patients,
    selected,
    sel,
    selectPatient,
    synth,
    bedside,
    sitrep,
    busy,
    saveError,
    setSaveError,
    analyse,
    genSitrep,
  };

  return <IncidentContext.Provider value={value}>{children}</IncidentContext.Provider>;
}

export function useIncident() {
  const context = useContext(IncidentContext);
  if (!context) throw new Error("useIncident must be used inside IncidentProvider");
  return context;
}
