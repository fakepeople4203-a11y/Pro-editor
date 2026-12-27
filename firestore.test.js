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
const ADMIN_EMAIL = "arainbrandarainbrand152@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write profiles, projects, or posts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(unauthDb.collection("communityPosts").where("visibility", "==", "PUBLIC").get());
});

test("User profile enforces FREE start, blocks self-upgrade, and protects cross-user PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Edits",
      handle: "alice_edits",
      membershipTier: "FREE",
      aiCredits: 25,
      watermarkEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-upgrade attempt blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipTier: "PREMIUM",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Decrementing own AI credits allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aiCredits: 24,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Cannot create profile starting as PREMIUM
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob_ed",
      membershipTier: "PREMIUM",
      aiCredits: 999,
      watermarkEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow ghost field rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob_ed",
      membershipTier: "FREE",
      aiCredits: 25,
      watermarkEnabled: true,
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User projects subcollection isolates owner and rejects future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      title: "Neon Reel Cut",
      projectType: "VIDEO",
      aspectRatio: "9:16",
      durationMs: 12000,
      clipCount: 3,
      watermarkEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_future").set({
      userId: ALICE_UID,
      title: "Bad Time",
      projectType: "PHOTO",
      aspectRatio: "1:1",
      durationMs: 0,
      clipCount: 1,
      watermarkEnabled: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Extra @DocumentId `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_id").set({
      id: "proj_id",
      userId: ALICE_UID,
      title: "Bad ID Field",
      projectType: "PHOTO",
      aspectRatio: "1:1",
      durationMs: 0,
      clipCount: 1,
      watermarkEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Community posts require PUBLIC query filter and allow safe likes increment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("communityPosts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Edits",
      title: "Midnight Tokyo LUT",
      caption: "Graded in Pro Editor",
      mediaType: "VIDEO",
      aspectRatio: "9:16",
      filterUsed: "Obsidian Neon",
      visibility: "PUBLIC",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds; unfiltered rejected
  await assertSucceeds(
    bobDb.collection("communityPosts").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("communityPosts").get());

  // Bob can like, cannot edit title
  await assertSucceeds(
    bobDb.collection("communityPosts").doc("post_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("communityPosts").doc("post_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Admin email spoofing rejected when email_verified is false; verified admin succeeds", async () => {
  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const verifiedAdminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    spoofedDb.collection("appConfig").doc("studio").set({
      announcement: "Hacked",
      creatorWatermarkText: "Fake",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    verifiedAdminDb.collection("appConfig").doc("studio").set({
      announcement: "Welcome to Pro Editor by Yaseen Edits!",
      featuredTemplateTitle: "Neon Tokyo Reel",
      creatorWatermarkText: "Yaseen Edits",
      updatedAt: now,
    })
  );
});

test("Direct messages isolate sender and recipient via memberUids", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "Alice",
      recipientId: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      body: "Love your latest grade!",
      createdAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("messages").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("messages").get());
});
