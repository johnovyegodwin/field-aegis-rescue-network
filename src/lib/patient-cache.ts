import { openDB, type DBSchema } from "idb";
import type { Patient } from "./triage";

export interface CachedPatient { key: string; scope: string; patient: Patient; revision: string; pending: boolean }
interface FieldDB extends DBSchema {
  patients: { key: string; value: CachedPatient; indexes: { scope: string } };
}
export function openPatientCache(name = "aegis-field-records-v1") {
  return openDB<FieldDB>(name, 1, { upgrade(db) {
    db.createObjectStore("patients", { keyPath: "key" }).createIndex("scope", "scope");
  } });
}
export type PatientCache = Awaited<ReturnType<typeof openPatientCache>>;
export async function cachePatient(db: PatientCache, scope: string, patient: Patient) {
  const row: CachedPatient = { key: `${scope}:${patient.id}`, scope, patient, revision: crypto.randomUUID(), pending: true };
  await db.put("patients", row);
  return row;
}
export async function acknowledgePatient(db: PatientCache, sent: CachedPatient) {
  const tx = db.transaction("patients", "readwrite");
  const current = await tx.store.get(sent.key);
  if (current?.revision === sent.revision) await tx.store.put({ ...current, pending: false });
  await tx.done;
}
export async function cacheRemotePatients(db: PatientCache, scope: string, patients: Patient[]) {
  const tx = db.transaction("patients", "readwrite");
  for (const patient of patients) {
    const key = `${scope}:${patient.id}`;
    const current = await tx.store.get(key);
    if (!current?.pending) await tx.store.put({ key, scope, patient, revision: "cloud", pending: false });
  }
  await tx.done;
}
export function mergePatients(baseline: Patient[], cached: CachedPatient[]): Patient[] {
  const records = new Map(baseline.map((p) => [p.id, p]));
  for (const row of cached) records.set(row.patient.id, row.patient);
  return [...records.values()].sort((a, b) => b.createdAt - a.createdAt || a.id.localeCompare(b.id));
}