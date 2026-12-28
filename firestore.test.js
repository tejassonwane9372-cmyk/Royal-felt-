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
const ADMIN_EMAIL = "tejassonwane9372@gmail.com";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, extra = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Alice Royal",
    email: `${uid}@example.com`,
    referralCode: "ROYAL123",
    balanceCents: 10000,
    bonusBalanceCents: 1000,
    totalEarnedCents: 0,
    totalWageredCents: 0,
    matchesPlayed: 0,
    matchesWon: 0,
    winStreak: 0,
    kycStatus: "NOT_SUBMITTED",
    accountStatus: "ACTIVE",
    riskScore: 0,
    createdAt: now,
    updatedAt: now,
    ...extra,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("game_rooms").get());
  await assertFails(unauth.collection("wallet_transactions").get());
  await assertFails(unauth.collection("kyc_submissions").doc(ALICE_UID).get());
  await assertFails(unauth.collection("matches").get());
  await assertFails(unauth.collection("disputes").get());
  await assertFails(unauth.collection("fraud_alerts").get());
});

test("User profile: owner create, PII isolation, block self-verify KYC & shadow fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(alice.collection("users").get());

  // Shadow field injection rejected
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({ ...validUserPayload(BOB_UID), isAdmin: true })
  );

  // Self-verifying KYC rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      kycStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Submitting KYC -> PENDING allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      kycStatus: "PENDING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Valid mobile number & displayName update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice R.",
      phoneNumber: "+919876543210",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Oversized mobile number rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      phoneNumber: "+9198765432109876543210987",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Admin email spoofing rejected when email_verified is false; verified admin allowed", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  const spoofedAdmin = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedAdmin.collection("users").get());
  await assertFails(
    spoofedAdmin.collection("users").doc(ALICE_UID).update({
      kycStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const realAdmin = testEnv.authenticatedContext("admin_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(realAdmin.collection("users").get());
  await assertSucceeds(
    realAdmin.collection("users").doc(ALICE_UID).update({
      kycStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Wallet transactions: scoped queries pass, unfiltered list fails, cross-user denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("wallet_transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "DEPOSIT",
      gateway: "STRIPE",
      amountCents: 2500,
      status: "COMPLETED",
      referenceId: "str_sbx_1001",
      description: "Sandbox deposit via Stripe",
      sandboxMode: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("wallet_transactions").doc("tx_upi").set({
      userId: ALICE_UID,
      type: "DEPOSIT",
      gateway: "UPI",
      amountCents: 1000,
      status: "COMPLETED",
      referenceId: "upi_sbx_1002",
      description: "Sandbox deposit via UPI",
      sandboxMode: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("wallet_transactions").doc("tx_daily").set({
      userId: ALICE_UID,
      type: "DAILY_BONUS",
      gateway: "SYSTEM",
      amountCents: 1000,
      status: "COMPLETED",
      referenceId: "day_20814",
      description: "Daily loyalty check-in bonus",
      sandboxMode: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(alice.collection("wallet_transactions").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("wallet_transactions").get());
  await assertFails(bob.collection("wallet_transactions").doc("tx_1").get());
});

test("KYC submission: owner creates PENDING, cannot self-verify; admin reviews", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("kyc_submissions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Royal",
      documentType: "PASSPORT",
      documentLast4: "4921",
      country: "United States",
      dateOfBirth: "1995-04-12",
      documentAttached: true,
      documentHint: "passport_front.jpg",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    alice.collection("kyc_submissions").doc(ALICE_UID).update({
      status: "VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    admin.collection("kyc_submissions").doc(ALICE_UID).update({
      status: "VERIFIED",
      reviewerNote: "ID verified cleanly",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob submitting Indian AADHAAR document type allowed
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    bob.collection("kyc_submissions").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Kumar",
      documentType: "AADHAAR",
      documentLast4: "8842",
      country: "India",
      dateOfBirth: "1996-08-20",
      documentAttached: true,
      documentHint: "aadhaar_front.jpg",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Multiplayer game rooms: create, list, join, play, finish, and terminal lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("game_rooms").doc("room_1").set({
      hostId: ALICE_UID,
      hostName: "Alice",
      gameType: "TEEN_PATTI",
      title: "Midnight Gold Table",
      stakeCents: 500,
      maxPlayers: 4,
      playerIds: [ALICE_UID],
      playerNames: ["Alice"],
      potCents: 500,
      roundNumber: 1,
      status: "WAITING",
      lastActionText: "Alice opened the table",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bob.collection("game_rooms").get());
  await assertSucceeds(
    bob.collection("game_rooms").doc("room_1").update({
      playerIds: [ALICE_UID, BOB_UID],
      playerNames: ["Alice", "Bob"],
      potCents: 1000,
      status: "PLAYING",
      lastActionText: "Bob joined the table",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    alice.collection("game_rooms").doc("room_1").update({
      status: "FINISHED",
      winnerId: ALICE_UID,
      winnerName: "Alice",
      potCents: 1000,
      lastActionText: "Alice won with Trail of Aces",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal lock prevents non-admin updates after FINISHED
  await assertFails(
    bob.collection("game_rooms").doc("room_1").update({
      potCents: 2000,
      roundNumber: 2,
      status: "PLAYING",
      lastActionText: "Tamper attempt",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Disputes and Fraud Alerts: owner creates, only admin lists fraud alerts & resolves disputes", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("disputes").doc("disp_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      matchId: "match_123",
      gameType: "RUMMY",
      reason: "Connection drop",
      description: "Lost connectivity during final meld declaration round.",
      requestedRefundCents: 500,
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(alice.collection("disputes").get());
  await assertSucceeds(alice.collection("disputes").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(
    admin.collection("disputes").doc("disp_1").update({
      status: "RESOLVED_REFUND",
      adminNote: "Verified drop; refund approved.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    alice.collection("fraud_alerts").doc("fa_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      category: "HIGH_STAKE",
      severity: "MEDIUM",
      scoreDelta: 20,
      summary: "High stake wager ratio detected relative to balance.",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(alice.collection("fraud_alerts").get());
  await assertSucceeds(admin.collection("fraud_alerts").get());
});

test("Referral codes: single-doc lookup works, list denied, self-referral blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("referral_codes").doc("ROYAL123").set({
      ownerUserId: ALICE_UID,
      ownerName: "Alice",
      code: "ROYAL123",
      createdAt: now,
    })
  );
  await assertSucceeds(bob.collection("referral_codes").doc("ROYAL123").get());
  await assertFails(bob.collection("referral_codes").get());

  // Self referral blocked
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("referrals").doc(ALICE_UID).set({
      referredUid: ALICE_UID,
      displayName: "Alice",
      bonusCents: 1000,
      status: "CREDITED",
      createdAt: now,
    })
  );
  // Valid friend referral succeeds
  await assertSucceeds(
    bob.collection("users").doc(ALICE_UID).collection("referrals").doc(BOB_UID).set({
      referredUid: BOB_UID,
      displayName: "Bob",
      bonusCents: 1000,
      status: "CREDITED",
      createdAt: now,
    })
  );
});

test("Leaderboard: non-PII reads for signed-in users, spoof write denied, owner write/delete allowed", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const entry = {
    userId: ALICE_UID,
    displayName: "Alice Royal",
    matchesWon: 5,
    matchesPlayed: 8,
    winStreak: 2,
    totalEarnedCents: 45000,
    updatedAt: now,
  };

  await assertFails(unauth.collection("leaderboard").get());
  await assertSucceeds(alice.collection("leaderboard").doc(ALICE_UID).set(entry));
  await assertSucceeds(bob.collection("leaderboard").get());
  await assertFails(bob.collection("leaderboard").doc(ALICE_UID).set(entry));
  await assertFails(
    alice.collection("leaderboard").doc(ALICE_UID).set({ ...entry, email: "leak@example.com" })
  );
  await assertFails(bob.collection("leaderboard").doc(ALICE_UID).delete());
  await assertSucceeds(alice.collection("leaderboard").doc(ALICE_UID).delete());
});

test("Private rooms with inviteCode and owner account deletion", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(
    alice.collection("kyc_submissions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Royal",
      documentType: "PAN",
      documentLast4: "1234",
      country: "India",
      dateOfBirth: "1995-05-15",
      documentAttached: true,
      documentHint: "pan.jpg",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("game_rooms").doc("priv_1").set({
      hostId: ALICE_UID,
      hostName: "Alice",
      gameType: "RUMMY",
      title: "VIP Practice",
      stakeCents: 500,
      maxPlayers: 6,
      playerIds: [ALICE_UID],
      playerNames: ["Alice"],
      potCents: 500,
      roundNumber: 1,
      status: "WAITING",
      lastActionText: "Alice created private room",
      isPrivate: true,
      inviteCode: "RF98XY",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot delete Alice's account/KYC
  await assertFails(bob.collection("users").doc(ALICE_UID).delete());
  await assertFails(bob.collection("kyc_submissions").doc(ALICE_UID).delete());

  // Alice can delete her own account & KYC records
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).delete());
  await assertSucceeds(alice.collection("kyc_submissions").doc(ALICE_UID).delete());
});
