import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} from "@firebase/rules-unit-testing";

const DATABASE_ID = "ai-studio-android-e1462bd2-887c-44e0-9a43-6a6b4b21bd47";
const PROJECT_ID = "gen-lang-client-0993599395";
const RULES = fs.readFileSync("firestore.rules", "utf8");

function validBackupPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId,
    saltBase64: "MDEyMzQ1Njc4OWFiY2RlZg==",
    kdfIterations: 256000,
    keyVersion: 1,
    schemaVersion: 1,
    profileCipher: "e2e:v1:cHJvZmlsZV9jaXBoZXJ0ZXh0",
    questCipher: "e2e:v1:cXVlc3RfY2lwaGVydGV4dA==",
    logsCipher: "e2e:v1:bG9nc19jaXBoZXJ0ZXh0",
    customExercisesCipher: "e2e:v1:Y3VzdG9tX2NpcGhlcnRleHQ=",
    weeklyBossCipher: "e2e:v1:Ym9zc19jaXBoZXJ0ZXh0",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: RULES,
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

test.after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test("denies unauthenticated read and write", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
  const ref = unauthDb.collection("users").doc("alice").collection("backup").doc("state");
  await assertFails(ref.get());
  await assertFails(ref.set(validBackupPayload("alice")));
});

test("denies cross-user read and write", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DATABASE_ID);
  await assertSucceeds(
    aliceDb.collection("users").doc("alice").collection("backup").doc("state").set(validBackupPayload("alice"))
  );
  await assertFails(
    bobDb.collection("users").doc("alice").collection("backup").doc("state").get()
  );
  await assertFails(
    bobDb.collection("users").doc("alice").collection("backup").doc("state").set(validBackupPayload("alice"))
  );
});

test("allows owner to create, update, read, and delete valid encrypted backup", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
  const ref = aliceDb.collection("users").doc("alice").collection("backup").doc("state");
  const initial = validBackupPayload("alice");
  await assertSucceeds(ref.set(initial));
  const snap = await assertSucceeds(ref.get());
  assert.equal(snap.exists, true);

  await assertSucceeds(
    ref.update({
      profileCipher: "e2e:v1:dXBkYXRlZF9wcm9maWxl",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(ref.delete());
});

test("rejects low kdfIterations, ghost fields, oversized ciphertext, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
  const ref = aliceDb.collection("users").doc("alice").collection("backup").doc("state");

  await assertFails(ref.set(validBackupPayload("alice", { kdfIterations: 10000 })));
  await assertFails(ref.set(validBackupPayload("alice", { extraGhostField: "nope" })));
  await assertFails(ref.set(validBackupPayload("alice", { profileCipher: "x".repeat(200001) })));
  await assertFails(
    ref.set(validBackupPayload("alice", { updatedAt: new Date(Date.now() + 3600 * 1000) }))
  );
});

test("rejects mutating immutable userId or createdAt on update", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DATABASE_ID);
  const ref = aliceDb.collection("users").doc("alice").collection("backup").doc("state");
  await assertSucceeds(ref.set(validBackupPayload("alice")));

  await assertFails(
    ref.update({
      userId: "bob",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 100000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
