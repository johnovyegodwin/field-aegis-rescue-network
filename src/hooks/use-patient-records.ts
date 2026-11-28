import { useCallback, useEffect, useRef, useState } from "react";
import { useServerFn } from "@tanstack/react-start";
import { useCloudSession } from "@/components/aegis/CloudSession";
import { acknowledgePatient, cachePatient, cacheRemotePatients, mergePatients, openPatientCache } from "@/lib/patient-cache";
import { listPatientRecords, savePatientRecords } from "@/lib/patients.functions";
import { scenarioPatients } from "@/lib/scenario";
import type { Patient } from "@/lib/triage";

export function usePatientRecords(uplink: boolean) {
  const { user, ready } = useCloudSession();
  const scope = user?.id ?? "guest";
  const [records, setRecords] = useState<{ scope: string; patients: Patient[] }>({ scope: "", patients: scenarioPatients() });
  const [loadedScope, setLoadedScope] = useState("");
  const [pending, setPending] = useState(0);
  const [queueVersion, setQueueVersion] = useState("");
  const [guestCount, setGuestCount] = useState(0);
  const [network, setNetwork] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [lastSync, setLastSync] = useState(false);
  const activeScope = useRef(scope);
  activeScope.current = scope;
  const running = useRef(false);
  const load = useServerFn(listPatientRecords);
  const save = useServerFn(savePatientRecords);
  const refreshCache = useCallback(async (target: string) => {
    const db = await openPatientCache();
    const rows = await db.getAllFromIndex("patients", "scope", target);
    if (activeScope.current !== target) return;
    setRecords({ scope: target, patients: mergePatients(scenarioPatients(), rows) });
    setPending(rows.filter((r) => r.pending).length);
    setQueueVersion(rows.filter((r) => r.pending).map((r) => r.revision).join(","));
    setGuestCount((await db.getAllFromIndex("patients", "scope", "guest")).length);
    setLoadedScope(target);
  }, []);

  useEffect(() => {
    const update = () => setNetwork(navigator.onLine);
    update();
    window.addEventListener("online", update);
    window.addEventListener("offline", update);
    return () => { window.removeEventListener("online", update); window.removeEventListener("offline", update); };
  }, []);
  useEffect(() => {
    if (!ready) return;
    setError(null); setLastSync(false);
    void refreshCache(scope).catch(() => setError("Device storage unavailable. Patient intake cannot be safely saved."));
  }, [scope, ready, refreshCache]);

  const sync = useCallback(async () => {
    if (!user || !uplink || !network || !ready || loadedScope !== scope || running.current) return;
    running.current = true; setSyncing(true); setError(null);
    const target = scope;
    try {
      const db = await openPatientCache();
      const queued = (await db.getAllFromIndex("patients", "scope", target)).filter((row) => row.pending);
      for (let i = 0; i < queued.length; i += 100) {
        if (activeScope.current !== target) return;
        const batch = queued.slice(i, i + 100);
        await save({ data: { accountId: target, patients: batch.map((row) => row.patient) } });
        for (const row of batch) await acknowledgePatient(db, row);
      }
      const remote: Patient[] = [];
      for (let offset = 0; ; offset += 200) {
        if (activeScope.current !== target) return;
        const page = await load({ data: { accountId: target, offset } });
        remote.push(...page);
        if (page.length < 200) break;
      }
      if (activeScope.current !== target) return;
      await cacheRemotePatients(db, target, remote);
      await refreshCache(target);
      setLastSync(true);
    } catch (e) {
      if (activeScope.current === target) setError(e instanceof Error ? e.message : "Cloud unavailable. Records remain on this device.");
    } finally {
      running.current = false; setSyncing(false);
    }
  }, [user, uplink, network, ready, loadedScope, scope, load, save, refreshCache]);
  useEffect(() => {
    if (uplink && network) setError(null);
  }, [uplink, network]);
  useEffect(() => {
    if (!syncing && !error && (pending > 0 || !lastSync)) void sync();
  }, [sync, pending, queueVersion, syncing, error, lastSync]);
  useEffect(() => {
    if (!user || !uplink || !network) return;
    const focus = () => { void sync(); };
    window.addEventListener("focus", focus);
    return () => window.removeEventListener("focus", focus);
  }, [user, uplink, network, sync]);

  async function persist(patient: Patient) {
    if (!ready || loadedScope !== scope) throw new Error("Patient storage is still loading. Please try again.");
    const db = await openPatientCache();
    await cachePatient(db, scope, patient);
    await refreshCache(scope);
  }
  async function importGuest() {
    if (!user || loadedScope !== scope) return;
    const db = await openPatientCache();
    const guests = await db.getAllFromIndex("patients", "scope", "guest");
    const tx = db.transaction("patients", "readwrite");
    for (const row of guests) {
      const key = `${scope}:${row.patient.id}`;
      if (!(await tx.store.get(key))) await tx.store.put({ ...row, key, scope, revision: crypto.randomUUID(), pending: true });
      await tx.store.delete(row.key);
    }
    await tx.done;
    await refreshCache(scope);
  }
  const status = !ready || loadedScope !== scope ? "Loading saved records…" : syncing ? "Syncing patient records…" : error ? error
    : !user ? `${pending} field records saved on this device · Sign in to sync`
    : !uplink || !network ? `${pending} updates queued · Saved on this device`
    : pending ? `${pending} updates waiting to sync` : lastSync ? "Patient records saved to Lovable Cloud" : "Cloud ready";
  return { patients: records.scope === scope ? records.patients : scenarioPatients(), persist, sync, importGuest,
    pending, guestCount, status, error, syncing, canSync: Boolean(user && uplink && network), ready: ready && loadedScope === scope };
}