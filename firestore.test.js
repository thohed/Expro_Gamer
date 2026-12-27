const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_player_1";
const BOB_UID = "bob_player_2";
const ADMIN_UID = "super_admin_1";
const STAFF_UID = "staff_member_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (offsetMs = 5000) => new Date(Date.now() - offsetMs);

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

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: "emonislam79799@gmail.com",
    email_verified: true,
  });
}

test("Unauthenticated users cannot read or write protected collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("matches").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("wallets").doc(ALICE_UID).get());
  await assertFails(db.collection("deposits").where("userId", "==", ALICE_UID).get());
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "emonislam79799@gmail.com",
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("games").doc("ff").set({
      name: "Free Fire",
      nameBn: "ফ্রি ফায়ার",
      slug: "free-fire",
      sortOrder: 1,
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Player profile creation blocks privilege escalation and cross-user reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

  // Valid player profile create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      playerCode: "#328536",
      username: "thohed",
      email: "alice@example.com",
      mobile: "01402005687",
      roleId: "player",
      roleName: "Player",
      banned: false,
      matchesPlayed: 0,
      totalKills: 0,
      totalWon: 0,
      termsAccepted: true,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  // Reject self-assigned super_admin role
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      playerCode: "#999999",
      username: "hacker",
      email: "bob@example.com",
      roleId: "super_admin",
      roleName: "Super Admin",
      banned: false,
      matchesPlayed: 0,
      totalKills: 0,
      totalWon: 0,
      termsAccepted: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // PII isolation: Bob cannot read Alice's profile or list users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Shadow update test: Alice cannot inject ghost field or escalate role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      roleId: "super_admin",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("Mobile number and TrxID uniqueness indices prevent duplicates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("mobileIndex").doc("01711223344").set({
      userId: ALICE_UID,
      createdAt: pastDate(),
    })
  );
  await assertFails(
    bobDb.collection("mobileIndex").doc("01711223344").set({
      userId: BOB_UID,
      createdAt: pastDate(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("trxIndex").doc("TRX998877").set({
      userId: ALICE_UID,
      depositId: "dep_1",
      createdAt: pastDate(),
    })
  );
  await assertFails(
    bobDb.collection("trxIndex").doc("TRX998877").set({
      userId: BOB_UID,
      depositId: "dep_2",
      createdAt: pastDate(),
    })
  );
});

test("Wallet cannot be self-inflated by player; Admin can credit wallet", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const superAdminDb = adminContext().firestore();

  await assertSucceeds(
    aliceDb.collection("wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      depositBalance: 0,
      winningBalance: 0,
      updatedAt: pastDate(10000),
    })
  );

  // Player cannot increase their own balance
  await assertFails(
    aliceDb.collection("wallets").doc(ALICE_UID).update({
      depositBalance: 5000,
      updatedAt: pastDate(1000),
    })
  );

  // Super Admin can credit depositBalance
  await assertSucceeds(
    superAdminDb.collection("wallets").doc(ALICE_UID).update({
      depositBalance: 500,
      updatedAt: pastDate(1000),
    })
  );
});

test("Room ID & password stay hidden from non-participants and before unlock", async () => {
  const superAdminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    superAdminDb.collection("matches").doc("match_1").set({
      matchNumber: "#111625",
      title: "BR DUO REGULAR",
      gameId: "free_fire",
      modeId: "ff_br_duo",
      mapName: "Bermuda",
      platform: "Mobile",
      matchType: "Duo",
      scheduledAtMillis: Date.now() + 3600_000,
      entryFee: 10,
      perKillReward: 6,
      prizePool: 405,
      maxPlayers: 48,
      joinedCount: 0,
      status: "UPCOMING",
      roomReleased: false,
      eFootball: false,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  await assertSucceeds(
    superAdminDb.collection("matches").doc("match_1").collection("roomSecrets").doc("credentials").set({
      roomId: "88442211",
      roomPassword: "EXPO",
      released: false,
      unlockAtMillis: Date.now() + 3600_000,
      updatedAt: pastDate(10000),
    })
  );

  // Alice joins match_1
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").collection("participants").doc(ALICE_UID).set({
      userId: ALICE_UID,
      matchId: "match_1",
      username: "thohed",
      inGameName: "THOHED_FF",
      inGameUid: "2233445566",
      kills: 0,
      position: 0,
      winningAmount: 0,
      paidEntryFee: 10,
      joinedAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Before unlock: neither Bob (non-participant) nor Alice (participant) can read credentials
  await assertFails(bobDb.collection("matches").doc("match_1").collection("roomSecrets").doc("credentials").get());
  await assertFails(aliceDb.collection("matches").doc("match_1").collection("roomSecrets").doc("credentials").get());

  // Admin releases room credentials
  await assertSucceeds(
    superAdminDb.collection("matches").doc("match_1").collection("roomSecrets").doc("credentials").update({
      released: true,
      updatedAt: pastDate(1000),
    })
  );

  // Now Alice (participant) can read credentials, Bob (non-participant) still cannot
  await assertSucceeds(aliceDb.collection("matches").doc("match_1").collection("roomSecrets").doc("credentials").get());
  await assertFails(bobDb.collection("matches").doc("match_1").collection("roomSecrets").doc("credentials").get());
});

test("RBAC custom role permissions work for Staff without wallet access", async () => {
  const superAdminDb = adminContext().firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();

  await assertSucceeds(
    superAdminDb.collection("roles").doc("staff").set({
      name: "Staff",
      description: "Match & Room Moderator",
      isSystem: true,
      permissions: {
        matches: { view: true, create: true, edit: true, delete: false, approve: false },
        roomRelease: { view: true, create: true, edit: true, delete: false, approve: false },
        wallets: { view: false, create: false, edit: false, delete: false, approve: false },
      },
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  await assertSucceeds(
    superAdminDb.collection("admins").doc(STAFF_UID).set({
      userId: STAFF_UID,
      email: "staff@expogamer.bd",
      roleId: "staff",
      roleName: "Staff",
      assignedBy: ADMIN_UID,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  // Staff can create a match
  await assertSucceeds(
    staffDb.collection("matches").doc("match_staff_1").set({
      matchNumber: "#111630",
      title: "CS 1V1 NIGHT",
      gameId: "free_fire",
      modeId: "ff_cs",
      mapName: "Kalahari",
      platform: "Mobile",
      matchType: "1v1",
      scheduledAtMillis: Date.now() + 7200_000,
      entryFee: 20,
      perKillReward: 0,
      prizePool: 35,
      maxPlayers: 2,
      joinedCount: 0,
      status: "UPCOMING",
      roomReleased: false,
      eFootball: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Staff cannot read or approve wallets/deposits
  await assertFails(staffDb.collection("wallets").get());
  await assertFails(staffDb.collection("deposits").get());
});

test("User-scoped queries succeed while unfiltered protected queries fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const superAdminDb = adminContext().firestore();

  await assertSucceeds(
    aliceDb.collection("deposits").doc("dep_1").set({
      userId: ALICE_UID,
      username: "thohed",
      invoiceNumber: "INV261209103432553",
      amount: 100,
      methodId: "bkash",
      methodName: "bKash",
      flowType: "GATEWAY",
      status: "PENDING",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  await assertSucceeds(aliceDb.collection("deposits").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("deposits").get());
  await assertSucceeds(superAdminDb.collection("deposits").get());
});

test("Players can submit and update kill/score/screenshot proof and admins can end matches", async () => {
  const superAdminDb = adminContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    superAdminDb.collection("matches").doc("match_proof_1").set({
      matchNumber: "#111700",
      title: "BR SOLO PROOF TEST",
      gameId: "free_fire",
      modeId: "ff_br_solo",
      mapName: "Bermuda",
      platform: "Mobile",
      matchType: "Solo Match",
      scheduledAtMillis: Date.now() - 600_000,
      durationMinutes: 30,
      endAtMillis: Date.now() + 1200_000,
      entryFee: 10,
      perKillReward: 5,
      prizePool: 300,
      maxPlayers: 48,
      joinedCount: 0,
      status: "LIVE",
      roomReleased: true,
      eFootball: false,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    })
  );

  // Alice creates submission with claimedKills, claimedRank, screenshotUri
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_proof_1").collection("submissions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      matchId: "match_proof_1",
      username: "thohed",
      teamName: "Solo Squad",
      roomCode: "N/A",
      claimedScore: "Rank #1 • 7 Kills",
      claimedKills: 7,
      claimedRank: 1,
      screenshotUri: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/",
      status: "PENDING",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Alice updates claimedKills & claimedRank
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_proof_1").collection("submissions").doc(ALICE_UID).update({
      claimedScore: "Rank #1 • 8 Kills",
      claimedKills: 8,
      claimedRank: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot overwrite Alice's submission
  await assertFails(
    bobDb.collection("matches").doc("match_proof_1").collection("submissions").doc(ALICE_UID).update({
      claimedKills: 0,
      updatedAt: pastDate(1000),
    })
  );

  // Admin can end the match early
  await assertSucceeds(
    superAdminDb.collection("matches").doc("match_proof_1").update({
      status: "COMPLETED",
      endAtMillis: Date.now(),
      updatedAt: pastDate(1000),
    })
  );
});

