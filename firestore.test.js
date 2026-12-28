const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Sung Jinwoo",
    level: 1,
    currentXp: 0,
    rank: "E",
    unspentPoints: 0,
    strength: 0,
    vitality: 0,
    agility: 0,
    endurance: 0,
    sense: 0,
    currentStreak: 0,
    longestStreak: 0,
    totalPushUps: 0,
    totalSitUps: 0,
    totalSquats: 0,
    totalRunMeters: 0,
    targetPushUps: 100,
    targetSitUps: 100,
    targetSquats: 100,
    targetRunMeters: 10000,
    penaltyModeEnabled: true,
    soundHapticsEnabled: true,
    alarmEnabled: true,
    alarmHour: 5,
    alarmMinute: 0,
    penaltiesSurvived: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validQuest(dateKey, ts) {
  return {
    dateKey,
    pushUps: 0,
    sitUps: 0,
    squats: 0,
    runMeters: 0,
    stepsCount: 0,
    questStarted: false,
    targetPushUps: 100,
    targetSitUps: 100,
    targetSquats: 100,
    targetRunMeters: 10000,
    status: "ACTIVE",
    rewardClaimed: false,
    xpEarned: 0,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated access denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("quests").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("penalties").get());
});

test("Owner profile supports 0-based stats, alarm config, and quota streak reset", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      alarmEnabled: true,
      alarmHour: 6,
      alarmMinute: 30,
      targetPushUps: 80,
      currentStreak: 0,
      updatedAt: updated,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      alarmHour: 25,
      updatedAt: updated,
    })
  );
});

test("Quest supports start flag, pedometer steps, and quota clamping update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("quests").doc("2026-12-24");
  await assertSucceeds(ref.set(validQuest("2026-12-24", created)));
  await assertSucceeds(ref.update({ questStarted: true, updatedAt: updated }));
  await assertSucceeds(ref.update({ runMeters: 3040, stepsCount: 4000, updatedAt: updated }));
  await assertSucceeds(ref.update({ targetPushUps: 50, pushUps: 50, status: "ACTIVE", updatedAt: updated }));
});

test("Penalty supports calisthenics task updates and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const resolved = new Date(Date.now() - 1000);

  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("penalties").doc("penalty_2026-12-23");
  await assertSucceeds(
    ref.set({
      sourceDateKey: "2026-12-23",
      status: "ACTIVE",
      durationSeconds: 14400,
      deadlineAtMs: Date.now() + 14400000,
      burpees: 0,
      plankSeconds: 0,
      mountainClimbers: 0,
      jumpingJacks: 0,
      startedAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(ref.update({ burpees: 25, plankSeconds: 90, updatedAt: resolved }));
  await assertSucceeds(ref.update({ status: "SURVIVED", resolvedAt: resolved, updatedAt: resolved }));
  await assertFails(ref.update({ burpees: 50, updatedAt: resolved }));
});
