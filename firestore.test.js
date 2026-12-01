const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_noteberry_123";
const BOB_UID = "bob_noteberry_456";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write vault_meta, encrypted_notes, or encrypted_flashcards", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vault_meta").doc("config").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("encrypted_notes").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("encrypted_flashcards").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("encrypted_notes").doc("note_1").set({
      userId: ALICE_UID,
      ciphertext: "YWJjZGVmZ2hpamtsbW5vcA==",
      iv: "MTIzNDU2Nzg5MDEy",
      contentHash: "0123456789abcdef0123456789abcdef",
      deleted: false,
      clientUpdatedAt: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, read, list, and partially update vault_meta config", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const configRef = aliceDb.collection("users").doc(ALICE_UID).collection("vault_meta").doc("config");

  await assertSucceeds(
    configRef.set({
      userId: ALICE_UID,
      kdfSalt: "MDEyMzQ1Njc4OWFiY2RlZg==",
      kdfIterations: 210000,
      keyVerifierCiphertext: "dGVzdF92ZXJpZmllcl9jaXBoZXJ0ZXh0X2Jhc2U2NA==",
      keyVerifierIv: "MTIzNDU2Nzg5MDEy",
      vaultVersion: 1,
      noteCount: 0,
      flashcardCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(configRef.get());

  // Partial update of sync counts
  await assertSucceeds(
    configRef.update({
      noteCount: 4,
      flashcardCount: 12,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    configRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field injection
  await assertFails(
    configRef.update({
      noteCount: 5,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create, list, partially update, and delete encrypted_notes; rejects invalid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("encrypted_notes");
  const created = new Date(Date.now() - 5000);

  // Empty subcollection list must succeed
  await assertSucceeds(notesCol.get());

  // Valid create matching Kotlin payload (no "id" key)
  await assertSucceeds(
    notesCol.doc("note_abc-123").set({
      userId: ALICE_UID,
      ciphertext: "ZW5jcnlwdGVkX25vdGVfcGF5bG9hZF92MQ==",
      iv: "MTIzNDU2Nzg5MDEy",
      contentHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4",
      deleted: false,
      clientUpdatedAt: 1730000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    notesCol.doc("note_abc-123").update({
      ciphertext: "dXBkYXRlZF9jaXBoZXJ0ZXh0X3Yx",
      iv: "OTg3NjU0MzIxMDk4",
      contentHash: "f6e5d4c3b2a1f6e5d4c3b2a1f6e5d4c3",
      deleted: false,
      clientUpdatedAt: 1730000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra @DocumentId "id" field on create
  await assertFails(
    notesCol.doc("note_bad_id").set({
      id: "note_bad_id",
      userId: ALICE_UID,
      ciphertext: "ZW5jcnlwdGVk",
      iv: "MTIzNDU2Nzg5MDEy",
      contentHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4",
      deleted: false,
      clientUpdatedAt: 1730000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    notesCol.doc("note_future").set({
      userId: ALICE_UID,
      ciphertext: "ZW5jcnlwdGVk",
      iv: "MTIzNDU2Nzg5MDEy",
      contentHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4",
      deleted: false,
      clientUpdatedAt: 1730000000000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid delete
  await assertSucceeds(notesCol.doc("note_abc-123").delete());
});

test("Owner can create, list, and update encrypted_flashcards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cardsCol = aliceDb.collection("users").doc(ALICE_UID).collection("encrypted_flashcards");
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(cardsCol.get());
  await assertSucceeds(
    cardsCol.doc("card_1").set({
      userId: ALICE_UID,
      ciphertext: "ZW5jcnlwdGVkX2ZsYXNoY2FyZF92MQ==",
      iv: "MTIzNDU2Nzg5MDEy",
      deleted: false,
      clientUpdatedAt: 1730000000000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    cardsCol.doc("card_1").update({
      ciphertext: "ZW5jcnlwdGVkX2ZsYXNoY2FyZF92Mg==",
      iv: "OTg3NjU0MzIxMDk4",
      deleted: false,
      clientUpdatedAt: 1730000001000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, write, or delete Alice's encrypted vault", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).collection("encrypted_notes").doc("secret_1").set({
      userId: ALICE_UID,
      ciphertext: "c2VjcmV0X2NpcGhlcnRleHQ=",
      iv: "MTIzNDU2Nzg5MDEy",
      contentHash: "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4",
      deleted: false,
      clientUpdatedAt: 1730000000000,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("encrypted_notes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("encrypted_notes").doc("secret_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("encrypted_notes").doc("secret_1").update({
      deleted: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("encrypted_notes").doc("secret_1").delete());
});
