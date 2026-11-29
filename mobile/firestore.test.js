const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "responder_alice_001";
const BOB_UID = "responder_bob_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPatientPayload(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    ownerId,
    patientId: "pat-001",
    tag: "A-05",
    team: "Alpha",
    age: 34,
    weightKg: 75,
    ambulatory: false,
    vitals: {
      hr: 138,
      sbp: 82,
      dbp: 50,
      spo2: 86,
      rr: 34,
      gcs: 11,
    },
    injuries: ["hemorrhage", "blunt"],
    allergies: ["penicillin"],
    meds: ["warfarin"],
    symptoms: "Crush injury left leg under collapsed slab",
    triage: "IMMEDIATE",
    transport: "AWAITING",
    rationale: ["Adult tachypnea (RR 34 > 30)", "Hypotension (SBP 82 < 90 mmHg)"],
    patientCreatedAt: Date.now() - 5000,
    revision: "rev-001",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read, list, or write patient_records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("patient_records").get());
  await assertFails(
    unauthDb
      .collection("patient_records")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("patient_records")
      .doc(`${ALICE_UID}_pat-001`)
      .set(validPatientPayload(ALICE_UID))
  );
});

test("Authenticated owner can create, read, update transport, full-sync update, and delete own record", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docId = `${ALICE_UID}_pat-001`;
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("patient_records")
      .doc(docId)
      .set(validPatientPayload(ALICE_UID, { createdAt: created, updatedAt: created }))
  );

  await assertSucceeds(aliceDb.collection("patient_records").doc(docId).get());

  // Action 1: Transport update
  await assertSucceeds(
    aliceDb.collection("patient_records").doc(docId).update({
      transport: "GROUND",
      revision: "rev-002",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 2: Full record sync update preserving ownerId, patientId, createdAt
  await assertSucceeds(
    aliceDb.collection("patient_records").doc(docId).update({
      transport: "AIR",
      symptoms: "Updated airway secured, preparing air evac",
      revision: "rev-003",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(aliceDb.collection("patient_records").doc(docId).delete());
});

test("Cross-user isolation: Alice cannot read, update, overwrite, or delete Bob's records", async () => {
  const bobDocId = `${BOB_UID}_pat-001`;
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("patient_records")
      .doc(bobDocId)
      .set(validPatientPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("patient_records").doc(bobDocId).get());
  await assertFails(
    aliceDb.collection("patient_records").doc(bobDocId).update({
      transport: "AIR",
      revision: "rev-hijack",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("patient_records").doc(bobDocId).delete());
  await assertFails(
    aliceDb
      .collection("patient_records")
      .where("ownerId", "==", BOB_UID)
      .get()
  );
});

test("Client query alignment: owner-filtered list succeeds, unfiltered list fails", async () => {
  const aliceDocId = `${ALICE_UID}_pat-001`;
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("patient_records")
      .doc(aliceDocId)
      .set(validPatientPayload(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb
      .collection("patient_records")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );
  await assertFails(aliceDb.collection("patient_records").get());
});

test("Hardened bounds reject ownerId spoofing, ghost fields, immutable mutation, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docId = `${ALICE_UID}_pat-001`;
  const created = new Date(Date.now() - 10000);

  // Spoofed ownerId
  await assertFails(
    aliceDb
      .collection("patient_records")
      .doc(`${BOB_UID}_spoof`)
      .set(validPatientPayload(BOB_UID))
  );

  // Ghost field / @DocumentId 'id' leakage
  await assertFails(
    aliceDb
      .collection("patient_records")
      .doc(`${ALICE_UID}_ghost`)
      .set(validPatientPayload(ALICE_UID, { id: "bad", isAdmin: true }))
  );

  // Future timestamp
  await assertFails(
    aliceDb
      .collection("patient_records")
      .doc(`${ALICE_UID}_future`)
      .set(validPatientPayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) }))
  );

  // Invalid triage enum
  await assertFails(
    aliceDb
      .collection("patient_records")
      .doc(`${ALICE_UID}_badenum`)
      .set(validPatientPayload(ALICE_UID, { triage: "CRITICAL" }))
  );

  // Valid create, then attempt to mutate ownerId or createdAt
  await assertSucceeds(
    aliceDb
      .collection("patient_records")
      .doc(docId)
      .set(validPatientPayload(ALICE_UID, { createdAt: created, updatedAt: created }))
  );

  await assertFails(
    aliceDb.collection("patient_records").doc(docId).update({
      ownerId: BOB_UID,
      revision: "rev-002",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("patient_records").doc(docId).update({
      createdAt: new Date(Date.now() - 500),
      revision: "rev-002",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
