import "fake-indexeddb/auto";
import { describe, expect, it } from "vitest";
import { acknowledgePatient, cachePatient, cacheRemotePatients, mergePatients, openPatientCache } from "@/lib/patient-cache";
import { scenarioPatients } from "@/lib/scenario";

describe("Offline patient persistence", () => {
  it("retains a new patient and transport update after reopening device storage", async () => {
    const name = `reload-${crypto.randomUUID()}`;
    const db = await openPatientCache(name);
    const baseline = scenarioPatients();
    const source = baseline[0];
    if (!source) throw new Error("Missing fixture");
    const patient = { ...source, id: "new-patient", tag: "A-04", transport: "AIR" as const };
    await cachePatient(db, "responder-a", patient);
    db.close();
    const reopened = await openPatientCache(name);
    const rows = await reopened.getAllFromIndex("patients", "scope", "responder-a");
    expect(mergePatients(baseline, rows).find((p) => p.id === "new-patient")?.transport).toBe("AIR");
    expect(rows[0]?.pending).toBe(true);
    reopened.close();
  });
  it("never shows one responder's cached patient to another responder", async () => {
    const db = await openPatientCache(`isolation-${crypto.randomUUID()}`);
    const patient = scenarioPatients()[0];
    if (!patient) throw new Error("Missing fixture");
    await cachePatient(db, "responder-a", patient);
    expect(await db.getAllFromIndex("patients", "scope", "responder-b")).toEqual([]);
    expect(await db.getAllFromIndex("patients", "scope", "guest")).toEqual([]);
    db.close();
  });
  it("does not clear an offline update made while an earlier revision is syncing", async () => {
    const db = await openPatientCache(`revision-${crypto.randomUUID()}`);
    const patient = scenarioPatients()[0];
    if (!patient) throw new Error("Missing fixture");
    const sent = await cachePatient(db, "responder-a", patient);
    await cachePatient(db, "responder-a", { ...patient, transport: "GROUND" });
    await acknowledgePatient(db, sent);
    const row = await db.get("patients", sent.key);
    expect(row?.pending).toBe(true);
    expect(row?.patient.transport).toBe("GROUND");
    db.close();
  });
  it("marks an acknowledged revision saved and preserves pending edits against stale Cloud reads", async () => {
    const db = await openPatientCache(`merge-${crypto.randomUUID()}`);
    const patient = scenarioPatients()[0];
    if (!patient) throw new Error("Missing fixture");
    const sent = await cachePatient(db, "responder-a", patient);
    await acknowledgePatient(db, sent);
    expect((await db.get("patients", sent.key))?.pending).toBe(false);
    await cachePatient(db, "responder-a", { ...patient, transport: "AIR" });
    await cacheRemotePatients(db, "responder-a", [patient]);
    expect((await db.get("patients", sent.key))?.patient.transport).toBe("AIR");
    db.close();
  });
});