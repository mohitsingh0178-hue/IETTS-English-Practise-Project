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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, timestamp) {
  return {
    userId: uid,
    displayName: "Priya Sharma",
    email: "priya.sharma@example.com",
    cefrLevel: "B2",
    targetBand: 7.5,
    currentBand: 6.5,
    targetAccent: "AMERICAN",
    dailyGoalMinutes: 20,
    todayMinutes: 15,
    correctionStrictness: "BALANCED",
    primaryPurpose: "IELTS Academic Preparation",
    dailyReminderEnabled: true,
    streakFreezeEnabled: true,
    vocabWordAlertEnabled: true,
    themeMode: "LIGHT",
    audioQuality: "STUDIO_HD",
    streakDays: 6,
    bestStreakDays: 14,
    totalPracticeMinutes: 870,
    sessionsCompleted: 48,
    vocabMastered: 184,
    weeklyMinutes: [18, 25, 22, 15, 30, 24, 15],
    bandHistory: [5.5, 5.5, 6.0, 6.0, 6.5, 6.5],
    pronunciationScore: 78,
    grammarScore: 68,
    vocabularyScore: 84,
    fluencyScore: 74,
    createdAt: timestamp,
    updatedAt: timestamp,
  };
}

function validSessionPayload(uid, timestamp) {
  return {
    userId: uid,
    title: "Describe a person who inspired you",
    mode: "IELTS_PART_2",
    topic: "Inspiring Person",
    durationSeconds: 134,
    transcript: "My high school biology teacher, Dr. Aris, profoundly shaped my passion for science.",
    overallBand: 6.5,
    cefrLabel: "B2 Upper-Intermediate",
    fluencyBand: 6.5,
    fluencyNote: "Good pacing, steady flow with minor pauses.",
    lexicalBand: 7.0,
    lexicalNote: "Natural phrases, appropriate idiomatic collocations.",
    grammarBand: 6.0,
    grammarNote: "Minor tense consistency lapses in past narration.",
    pronunciationBand: 6.5,
    pronunciationNote: "Clear pitch intonation, mild vowel reductions.",
    grammarOriginal: "She was teacher which make everyone excited.",
    grammarCorrected: "She was a teacher who made everyone genuinely enthusiastic.",
    grammarExplanation: "Use relative pronoun 'who' for human subjects and keep past tense consistent.",
    vocabUpgrades: [
      "Good|Native Alternatives|Exemplary,Profound",
      "Helped me|High-Band Idiom|Steered my aspirations",
    ],
    strategyTips: [
      "Maintain Past Tense Consistency|Anchor narrative descriptions in the simple past.",
      "Embed Discourse Signposts|Inject cohesive devices such as Consequently and In retrospect.",
    ],
    createdAt: timestamp,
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

test("Unauthenticated user cannot read or write profiles or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, ts))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .set(validSessionPayload(ALICE_UID, ts))
  );
});

test("Owner can create, read, and partially update own profile with valid Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Action 1: Preferences update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      targetAccent: "BRITISH",
      dailyGoalMinutes: 30,
      correctionStrictness: "STRICT",
      themeMode: "DARK",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Progress stats update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currentBand: 7.0,
      todayMinutes: 20,
      sessionsCompleted: 49,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "OLED",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject listing /users collection
  await assertFails(aliceDb.collection("users").get());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice profile and sessions", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .set(validSessionPayload(ALICE_UID, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").delete()
  );
});

test("Owner can create, list, orderBy, and delete own sessions; invalid/id/update rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Empty list query succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").orderBy("createdAt", "desc").get()
  );

  // Create valid session (NO @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .set(validSessionPayload(ALICE_UID, created))
  );

  // Reject extra 'id' field (would break @DocumentId deserialization)
  const payloadWithId = { ...validSessionPayload(ALICE_UID, created), id: "sess_2" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_2").set(payloadWithId)
  );

  // Reject immutable session update
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .update({ overallBand: 9.0 })
  );

  // Owner can delete own session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").delete()
  );
});
