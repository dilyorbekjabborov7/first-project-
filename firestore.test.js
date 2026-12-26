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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const INITIAL_BOARD =
  "....k......ppp.....................................PPP......K...";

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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Grandmaster",
    rating: 1200,
    tier: "KNIGHT",
    wins: 0,
    losses: 0,
    draws: 0,
    seasonPoints: 0,
    soundEnabled: true,
    hapticsEnabled: true,
    boardTheme: "ROYAL_MIDNIGHT",
    showHints: true,
    showCoordinates: true,
    autoFlipLocal: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoom(whiteUid, ts) {
  return {
    roomCode: "RM7K2P",
    mode: "QUICK",
    status: "WAITING",
    whiteUserId: whiteUid,
    whiteDisplayName: "Alice",
    whiteRating: 1200,
    blackUserId: "",
    blackDisplayName: "",
    blackRating: 0,
    memberUids: [whiteUid],
    boardCompact: INITIAL_BOARD,
    turn: "WHITE",
    whiteLiquidity: 5,
    blackLiquidity: 5,
    remainingSeconds: 900,
    sequenceNumber: 0,
    lastMoveNotation: "",
    lastActionBy: whiteUid,
    winnerColor: "NONE",
    endReason: "NONE",
    whiteScore: 3,
    blackScore: 3,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("leaderboard").get());
  await assertFails(db.collection("match_rooms").get());
  await assertFails(db.collection("tournaments").get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
});

test("User profile: owner CRUD allowed, cross-user denied, shadow field rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts))
  );
  await assertFails(
    aliceDb.collection("users").doc("bad_profile").set({
      ...validProfile("bad_profile", ts),
      isAdmin: true,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "RoyalCat",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Leaderboard: public read for signed-in, owner-only write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      rating: 1320,
      tier: "BISHOP",
      wins: 5,
      losses: 2,
      draws: 1,
      seasonPoints: 55,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("leaderboard").get());
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({ rating: 999 })
  );
});

test("Match room lifecycle: create, join, move, sequence check, terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").set(validRoom(ALICE_UID, ts))
  );
  await assertSucceeds(
    bobDb.collection("match_rooms").where("status", "==", "WAITING").get()
  );

  // Bob joins
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").update({
      blackUserId: BOB_UID,
      blackDisplayName: "Bob",
      blackRating: 1180,
      memberUids: [ALICE_UID, BOB_UID],
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 5000),
    })
  );

  // Charlie cannot move in Alice vs Bob match
  await assertFails(
    charlieDb.collection("match_rooms").doc("room_1").update({
      boardCompact: INITIAL_BOARD,
      turn: "BLACK",
      whiteLiquidity: 6,
      blackLiquidity: 6,
      remainingSeconds: 880,
      sequenceNumber: 1,
      lastMoveNotation: "e2-e4",
      lastActionBy: CHARLIE_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice performs valid move #1
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").update({
      boardCompact: INITIAL_BOARD,
      turn: "BLACK",
      whiteLiquidity: 6,
      blackLiquidity: 6,
      remainingSeconds: 885,
      sequenceNumber: 1,
      lastMoveNotation: "e2-e4",
      lastActionBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Replay attack with same sequenceNumber rejected
  await assertFails(
    bobDb.collection("match_rooms").doc("room_1").update({
      turn: "WHITE",
      remainingSeconds: 880,
      sequenceNumber: 1,
      lastMoveNotation: "e7-e5",
      lastActionBy: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Liquidity > 10 rejected
  await assertFails(
    bobDb.collection("match_rooms").doc("room_1").update({
      whiteLiquidity: 11,
      sequenceNumber: 2,
      lastActionBy: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Finish match & verify terminal lock
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").update({
      status: "FINISHED",
      winnerColor: "WHITE",
      endReason: "RESIGN",
      sequenceNumber: 2,
      lastActionBy: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("match_rooms").doc("room_1").update({
      status: "ACTIVE",
      sequenceNumber: 3,
      lastActionBy: ALICE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Match history & tournament registration payloads match Kotlin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("match_history")
      .doc("hist_1")
      .set({
        userId: ALICE_UID,
        opponentName: "Royal Bot (Expert)",
        mode: "AI_EXPERT",
        result: "WIN",
        endReason: "CHECKMATE",
        playerScore: 14,
        opponentScore: 5,
        turns: 22,
        durationSeconds: 340,
        ratingDelta: 0,
        playedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb.collection("tournaments").doc("tour_1").set({
      name: "Royal Weekend Cup",
      creatorUid: ALICE_UID,
      status: "REGISTRATION",
      maxPlayers: 4,
      participantUids: [ALICE_UID],
      participantNames: ["Alice"],
      entryMinRating: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("tournaments").doc("tour_1").update({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: ["Alice", "Bob"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
