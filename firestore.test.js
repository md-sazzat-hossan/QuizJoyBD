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
const MONTH_KEY = "2026-12";
const DATE_KEY = "2026-12-22";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("months").doc(MONTH_KEY).collection("scores").where("score", ">=", 0).get()
  );
  await assertFails(
    unauthDb.collection("referral_codes").doc("QJALICE1").get()
  );
});

test("User profile create, partial update, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "আলিফ আহমেদ",
      referralCode: "QJALICE1",
      totalCorrect: 0,
      totalWrong: 0,
      totalAnswered: 0,
      streakDays: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalCorrect: 1,
      totalAnswered: 1,
      streakDays: 1,
      lastPlayedDate: DATE_KEY,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable referralCode cannot change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referralCode: "QJOTHER1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Referral code mapping and verified one-time referral enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("QJALICE1").set({
      ownerId: ALICE_UID,
      code: "QJALICE1",
      createdAt: now,
    })
  );

  // Self-referral rejected
  await assertFails(
    aliceDb.collection("referrals").doc(ALICE_UID).set({
      referrerId: ALICE_UID,
      referredUserId: ALICE_UID,
      code: "QJALICE1",
      createdAt: now,
    })
  );

  // Bob redeems Alice's valid code
  await assertSucceeds(
    bobDb.collection("referrals").doc(BOB_UID).set({
      referrerId: ALICE_UID,
      referredUserId: BOB_UID,
      code: "QJALICE1",
      createdAt: now,
    })
  );

  // Alice can query her referrals using whereEqualTo("referrerId", ALICE_UID)
  await assertSucceeds(
    aliceDb.collection("referrals").where("referrerId", "==", ALICE_UID).get()
  );

  // Unfiltered referrals list rejected
  await assertFails(bobDb.collection("referrals").get());
});

test("Monthly live leaderboard scores allow aligned query and prevent spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("months").doc(MONTH_KEY).collection("scores").doc(ALICE_UID).set({
      monthKey: MONTH_KEY,
      userId: ALICE_UID,
      displayName: "আলিফ আহমেদ",
      score: 102,
      correctCount: 52,
      wrongCount: 2,
      answeredCount: 54,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot overwrite Alice's score
  await assertFails(
    bobDb.collection("months").doc(MONTH_KEY).collection("scores").doc(ALICE_UID).update({
      score: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Aligned live leaderboard query succeeds
  await assertSucceeds(
    bobDb
      .collection("months")
      .doc(MONTH_KEY)
      .collection("scores")
      .where("score", ">=", 0)
      .orderBy("score", "desc")
      .limit(100)
      .get()
  );

  // Unfiltered query without score >= 0 fails
  await assertFails(
    bobDb.collection("months").doc(MONTH_KEY).collection("scores").get()
  );
});

test("Monthly reward claim enforces eligibility bounds and terminal scratch transition", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Ineligible claim (< 5 referrals or < 100 participants) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rewards").doc(MONTH_KEY).set({
      userId: ALICE_UID,
      monthKey: MONTH_KEY,
      prizeType: "RECHARGE",
      prizeLabel: "মোবাইল রিচার্জ কার্ড",
      claimCode: "QJ-202612-ABC123",
      rank: 1,
      referralCount: 3,
      participantCount: 100,
      scratched: false,
      status: "PENDING_VERIFICATION",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid eligible claim succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rewards").doc(MONTH_KEY).set({
      userId: ALICE_UID,
      monthKey: MONTH_KEY,
      prizeType: "RECHARGE",
      prizeLabel: "মোবাইল রিচার্জ কার্ড",
      claimCode: "QJ-202612-ABC123",
      rank: 1,
      referralCount: 5,
      participantCount: 100,
      scratched: false,
      status: "PENDING_VERIFICATION",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Scratch card reveal transition succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rewards").doc(MONTH_KEY).update({
      scratched: true,
      status: "SCRATCHED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot update after terminal SCRATCHED state
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rewards").doc(MONTH_KEY).update({
      scratched: false,
      status: "PENDING_VERIFICATION",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Quiz history entry create succeeds for valid +2/-1 points only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quiz_history").doc("q_hist_1").set({
      userId: ALICE_UID,
      questionId: "bd_01",
      category: "বাংলাদেশ",
      selectedOption: 1,
      correct: true,
      pointsDelta: 2,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      createdAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("quiz_history").doc("q_hist_2").set({
      userId: ALICE_UID,
      questionId: "bd_02",
      category: "বাংলাদেশ",
      selectedOption: 0,
      correct: true,
      pointsDelta: 100,
      dateKey: DATE_KEY,
      monthKey: MONTH_KEY,
      createdAt: now,
    })
  );
});
