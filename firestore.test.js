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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Noor Learner",
    ageMode: "STUDENT",
    languageCode: "ar",
    comfortText: false,
    xp: 120,
    level: 2,
    streakDays: 3,
    dailyGoalMinutes: 30,
    parentalLimitMinutes: 90,
    safeMode: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts))
  );
  await assertFails(
    unauthDb.collection("community_posts").where("publicVisible", "==", true).get()
  );
  await assertFails(
    unauthDb.collection("study_rooms").where("openRoom", "==", true).get()
  );
});

test("User profile: owner create, partial update, cross-user & ghost-field denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Partial update preserving userId and createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ageMode: "KIDS",
      xp: 170,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user access denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ xp: 9999 })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Tasks, Habits, SavedNotes: owner CRUD & isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Task create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      title: "مراجعة الجبر",
      category: "STUDY",
      completed: false,
      priority: "HIGH",
      dueLabel: "اليوم",
      xpReward: 25,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  // Reject extra `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      title: "Extra id",
      category: "STUDY",
      completed: false,
      priority: "LOW",
      xpReward: 10,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Habit create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("hab_1").set({
      title: "شرب الماء",
      iconKey: "water",
      targetCount: 8,
      currentCount: 2,
      streakCount: 4,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Saved note create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_notes").doc("note_1").set({
      title: "ملخص الفيزياء",
      noteType: "SUMMARY",
      subject: "علوم",
      summaryBullets: ["نقطة ١", "نقطة ٢"],
      mindMapLines: ["الفكرة الرئيسية", "  - فرع ١"],
      quizJson: "[]",
      bestScore: 80,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Community posts & likes: filtered list allowed, unfiltered denied, owner-only mutate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      title: "ملخص تاريخ سريع",
      content: "أهم المحطات العلمية في العصر الذهبي.",
      category: "SUMMARY",
      ageMode: "STUDENT",
      publicVisible: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Filtered public list succeeds
  await assertSucceeds(
    bobDb.collection("community_posts").where("publicVisible", "==", true).get()
  );

  // Unfiltered list fails
  await assertFails(bobDb.collection("community_posts").get());

  // Non-author cannot update or delete
  await assertFails(
    bobDb.collection("community_posts").doc("post_1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("community_posts").doc("post_1").delete());

  // Bob likes Alice's post
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      postId: "post_1",
      active: true,
      createdAt: created,
    })
  );
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").collection("likes").where("active", "==", true).get()
  );
});

test("Study rooms & members: filtered list allowed, member join & isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("study_rooms").doc("room_1").set({
      hostId: ALICE_UID,
      hostName: "Alice",
      title: "غرفة التركيز الهادئة",
      topic: "رياضيات",
      roomCode: "OMNI42",
      focusMinutes: 25,
      openRoom: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("study_rooms").where("openRoom", "==", true).get()
  );
  await assertFails(bobDb.collection("study_rooms").get());

  await assertSucceeds(
    bobDb.collection("study_rooms").doc("room_1").collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      status: "Focusing",
      active: true,
      joinedAt: created,
    })
  );
  await assertFails(
    bobDb.collection("study_rooms").doc("room_1").collection("members").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Spoof",
      status: "Spoof",
      active: true,
      joinedAt: created,
    })
  );
});
