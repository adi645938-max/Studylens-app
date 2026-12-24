const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validProfile(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Aarav Sharma",
    age: 14,
    gradeLevel: "Class 9",
    academicBand: "Secondary",
    board: "CBSE",
    subjects: ["Physics", "Chemistry", "Mathematics"],
    preferredLanguage: "English",
    difficultyPreference: "Medium",
    onboardingDone: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validChapter(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Motion and Laws of Force",
    subject: "Physics",
    gradeLevel: "Class 9",
    board: "CBSE",
    language: "English",
    pageCount: 2,
    status: "ready",
    saved: false,
    completed: false,
    masteryPercent: 0,
    extractedText: "Newton's first law states that an object remains at rest...",
    extractedEquations: ["F = ma", "v = u + at"],
    extractedTables: [],
    extractedHeadings: ["Inertia", "Momentum"],
    understoodConcepts: [],
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write any student collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/chapters`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/profile/main`).set(validProfile(ALICE_UID))
  );
  await assertFails(
    db.doc(`users/${ALICE_UID}/chapters/ch_1`).set(validChapter(ALICE_UID))
  );
});

test("Owner can create, update, and list profile and chapters with Kotlin parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.doc(`users/${ALICE_UID}/profile/main`);
  await assertSucceeds(profileRef.set(validProfile(ALICE_UID)));
  await assertSucceeds(
    profileRef.update({
      preferredLanguage: "Hinglish",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const chapterRef = aliceDb.doc(`users/${ALICE_UID}/chapters/ch_1`);
  await assertSucceeds(chapterRef.set(validChapter(ALICE_UID)));
  await assertSucceeds(
    chapterRef.update({
      saved: true,
      understoodConcepts: ["Inertia"],
      masteryPercent: 40,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/chapters`).get());

  // Reject ghost field on create
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/chapters/ch_ghost`).set({
      ...validChapter(ALICE_UID),
      isAdmin: true,
    })
  );

  // Reject @DocumentId `id` written inside doc
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/chapters/ch_id`).set({
      id: "ch_id",
      ...validChapter(ALICE_UID),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    chapterRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/chapters/ch_future`).set({
      ...validChapter(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access is strictly denied across collections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/chapters/ch_1`).set(validChapter(ALICE_UID))
  );
  await assertFails(bobDb.doc(`users/${ALICE_UID}/chapters/ch_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/chapters/ch_1`).update({ saved: true })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/chapters`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/profile/main`).set(validProfile(BOB_UID))
  );
});

test("Worksheets, immutable testAttempts, and conversations obey rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1500);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/worksheets/ws_1`).set({
      userId: ALICE_UID,
      chapterId: "ch_1",
      chapterTitle: "Motion",
      subject: "Physics",
      difficulty: "Medium",
      questionCount: 5,
      formats: ["Single MCQ"],
      questions: [{ questionId: "q1", prompt: "What is F=ma?" }],
      createdAt: now,
      updatedAt: now,
    })
  );

  const attemptRef = aliceDb.doc(`users/${ALICE_UID}/testAttempts/at_1`);
  await assertSucceeds(
    attemptRef.set({
      userId: ALICE_UID,
      chapterId: "ch_1",
      chapterTitle: "Motion",
      subject: "Physics",
      worksheetId: "ws_1",
      mode: "mcq_test",
      totalQuestions: 5,
      correctCount: 4,
      incorrectCount: 1,
      unattemptedCount: 0,
      scorePercent: 80,
      elapsedSeconds: 120,
      topicScores: { Force: 100, Momentum: 50 },
      weakTopics: ["Momentum"],
      evaluations: [{ questionId: "q1", status: "correct" }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Test attempts are immutable
  await assertFails(attemptRef.update({ scorePercent: 100 }));

  const convRef = aliceDb.doc(`users/${ALICE_UID}/conversations/cv_1`);
  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      chapterId: "ch_1",
      chapterTitle: "Motion",
      topicName: "Inertia",
      mode: "Simple",
      messages: [{ role: "user", text: "Explain inertia", timestampMs: 1000 }],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    convRef.update({
      mode: "Conceptual",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});
