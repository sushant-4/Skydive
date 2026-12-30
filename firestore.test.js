const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jarvis_123";
const BOB_UID = "bob_jarvis_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write JARVIS X collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/workflows`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/audit_logs`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/conversations`).get()
  );
  const now = new Date(Date.now() - 1000);
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/workflows/wf_1`).set({
      userId: ALICE_UID,
      name: "Hack",
      description: "",
      enabled: true,
      scheduleMinutes: 0,
      stepsJson: "[]",
      lastStatus: "",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, update, list, and delete workflows matching Kotlin schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/workflows/wf_morning`).set({
      userId: ALICE_UID,
      name: "Morning Brief",
      description: "Open settings and turn off torch",
      enabled: true,
      scheduleMinutes: 60,
      stepsJson: '[{"actionId":"toggle_flashlight","params":{"state":"off"}}]',
      lastStatus: "Succeeded",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/workflows/wf_morning`).update({
      name: "Morning Reset",
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/workflows`).get()
  );

  // Reject ghost field / @DocumentId id injection
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/workflows/wf_bad`).set({
      id: "wf_bad",
      userId: ALICE_UID,
      name: "Bad",
      description: "",
      enabled: true,
      scheduleMinutes: 0,
      stepsJson: "[]",
      lastStatus: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/workflows/wf_future`).set({
      userId: ALICE_UID,
      name: "Future",
      description: "",
      enabled: true,
      scheduleMinutes: 0,
      stepsJson: "[]",
      lastStatus: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/workflows/wf_morning`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/workflows/wf_morning`).delete()
  );
});

test("Cross-user access is denied across workflows, audit_logs, and conversations", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${BOB_UID}/workflows/wf_bob`).set({
      userId: BOB_UID,
      name: "Bob Routine",
      description: "Private",
      enabled: true,
      scheduleMinutes: 0,
      stepsJson: "[]",
      lastStatus: "",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc(`users/${BOB_UID}/audit_logs/log_bob`).set({
      userId: BOB_UID,
      source: "assistant",
      actionId: "open_app",
      targetSummary: "Settings",
      riskLevel: "LOW",
      outcome: "succeeded",
      details: "OK",
      clientTimestampMs: Date.now(),
      createdAt: now,
    });
    await db.doc(`users/${BOB_UID}/conversations/conv_bob`).set({
      userId: BOB_UID,
      title: "Private Chat",
      modelTierId: "balanced",
      messageCount: 2,
      transcriptPreview: "Hello",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.doc(`users/${BOB_UID}/workflows/wf_bob`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/workflows/wf_bob`).update({ name: "Hijack" })
  );
  await assertFails(aliceDb.doc(`users/${BOB_UID}/audit_logs/log_bob`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/conversations/conv_bob`).get()
  );
});

test("Owner can create audit logs and conversation summaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/audit_logs/log_1`).set({
      userId: ALICE_UID,
      source: "voice_wake",
      actionId: "toggle_flashlight",
      targetSummary: "Turn on flashlight",
      riskLevel: "LOW",
      outcome: "succeeded",
      details: "Torch enabled via CameraManager",
      clientTimestampMs: Date.now(),
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/conversations/conv_1`).set({
      userId: ALICE_UID,
      title: "Creator Query",
      modelTierId: "deep_reasoning",
      messageCount: 2,
      transcriptPreview: "User: Who created you? Assistant: Sushant created me.",
      createdAt: now,
      updatedAt: now,
    })
  );
});
