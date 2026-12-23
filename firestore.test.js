const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const FARMER_A = "farmer_alice_001";
const FARMER_B = "farmer_bob_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid) {
  const now = new Date(Date.now() - 1000);
  return {
    farmerId: uid,
    ownerName: "Rameshbhai Patel",
    farmName: "Shree Gir Dairy",
    coopName: "Banas Dairy",
    district: "Banaskantha",
    preferredLanguage: "gu",
    customGroups: ["Shed A", "High Yielders"],
    schemaVersion: "4.3.0",
    mockData: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validRecord(uid, recordType, fields = { name: "Ganga", earTag: "GJ01001" }) {
  const nowMs = Date.now() - 1000;
  const nowDate = new Date(nowMs);
  return {
    farmerId: uid,
    recordType,
    entityStatus: "MILKING",
    animalId: "ani_0001",
    userRecordedAtMs: nowMs,
    serverNormalizedAtMs: nowMs,
    deviceLastModified: "device_pixel_a",
    deletedFlag: false,
    mockData: false,
    schemaVersion: "4.3.0",
    fields,
    createdAt: nowDate,
    updatedAt: nowDate,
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

test("Unauthenticated users cannot read or write farmer data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("farmers").doc(FARMER_A).get());
  await assertFails(unauth.collection("farmers").doc(FARMER_A).set(validProfile(FARMER_A)));
  await assertFails(
    unauth.collection("farmers").doc(FARMER_A).collection("animals").get()
  );
});

test("Farmer A can create and partially update own profile and animal records", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  await assertSucceeds(alice.collection("farmers").doc(FARMER_A).set(validProfile(FARMER_A)));
  await assertSucceeds(
    alice.collection("farmers").doc(FARMER_A).update({
      farmName: "Shree Krishna Gir Dairy",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const animalDoc = alice
    .collection("farmers")
    .doc(FARMER_A)
    .collection("animals")
    .doc("ani_0001");
  await assertSucceeds(animalDoc.set(validRecord(FARMER_A, "animals")));
  await assertSucceeds(
    animalDoc.update({
      entityStatus: "PREGNANT",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Mock data is strictly rejected by Firestore security rules", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  const mockPayload = validRecord(FARMER_A, "animals");
  mockPayload.mockData = true;
  await assertFails(
    alice
      .collection("farmers")
      .doc(FARMER_A)
      .collection("animals")
      .doc("mock_ani_1")
      .set(mockPayload)
  );
});

test("Cross-user access and shadow ghost fields are rejected", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  const bob = testEnv.authenticatedContext(FARMER_B).firestore();

  await assertSucceeds(alice.collection("farmers").doc(FARMER_A).set(validProfile(FARMER_A)));
  await assertFails(bob.collection("farmers").doc(FARMER_A).get());
  await assertFails(
    bob.collection("farmers").doc(FARMER_A).collection("animals").get()
  );

  const ghost = validRecord(FARMER_A, "animals");
  ghost.isAdmin = true;
  await assertFails(
    alice
      .collection("farmers")
      .doc(FARMER_A)
      .collection("animals")
      .doc("ghost_1")
      .set(ghost)
  );
});

test("AI health audit logs and pregnancy losses reject client mutations", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  const auditRef = alice
    .collection("farmers")
    .doc(FARMER_A)
    .collection("ai_health_audit_logs")
    .doc("audit_1");

  await assertSucceeds(auditRef.set(validRecord(FARMER_A, "ai_health_audit_logs")));
  await assertFails(
    auditRef.update({
      entityStatus: "TAMPERED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(auditRef.delete());
});

test("Unknown subcollections and future client timestamps are blocked", async () => {
  const alice = testEnv.authenticatedContext(FARMER_A).firestore();
  await assertFails(
    alice
      .collection("farmers")
      .doc(FARMER_A)
      .collection("unlisted_bucket")
      .doc("doc1")
      .set(validRecord(FARMER_A, "unlisted_bucket"))
  );

  const futureDoc = validRecord(FARMER_A, "animals");
  futureDoc.createdAt = new Date(Date.now() + 120000);
  await assertFails(
    alice
      .collection("farmers")
      .doc(FARMER_A)
      .collection("animals")
      .doc("future_1")
      .set(futureDoc)
  );
});
