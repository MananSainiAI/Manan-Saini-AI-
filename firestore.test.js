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

test("Unauthenticated users are denied all reads and writes", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Sneaky",
      preview: "",
      mode: "ULTIMATE",
      persona: "GENERAL",
      pinned: false,
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User preferences: owner create, partial update, immutable checks, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      selectedMode: "ULTIMATE",
      selectedPersona: "GENERAL",
      customInstruction: "Be concise.",
      motionPhysicsEnabled: true,
      hapticsEnabled: true,
      lightingIntensity: 0.85,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedMode: "DEEP_THINK",
      lightingIntensity: 0.7,
      updatedAt: updated,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: updated,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedMode: "FLASH",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject cross-user access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      selectedMode: "FLASH",
      updatedAt: updated,
    })
  );
});

test("Conversations and messages: full lifecycle and strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const convRef = aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1");
  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Quantum physics",
      preview: "Explain superposition",
      mode: "ULTIMATE",
      persona: "GENERAL",
      pinned: false,
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId 'id' field in payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Bad payload",
      preview: "",
      mode: "ULTIMATE",
      persona: "GENERAL",
      pinned: false,
      messageCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid message inside existing conversation
  await assertSucceeds(
    convRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "user",
      text: "Explain superposition simply.",
      mode: "ULTIMATE",
      hasImage: false,
      createdAt: created,
    })
  );

  // Reject orphan message referencing missing conversation
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("missing_conv")
      .collection("messages")
      .doc("msg_orphan")
      .set({
        userId: ALICE_UID,
        conversationId: "missing_conv",
        role: "user",
        text: "Orphan",
        mode: "ULTIMATE",
        hasImage: false,
        createdAt: created,
      })
  );

  // Reject message update (immutable turn log)
  await assertFails(convRef.collection("messages").doc("msg_1").update({ text: "Tampered" }));

  // List queries allowed for owner, denied for other user
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").orderBy("updatedAt", "desc").get()
  );
  await assertSucceeds(convRef.collection("messages").orderBy("createdAt", "asc").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );

  // Partial conversation update (pin + title + preview + count)
  await assertSucceeds(
    convRef.update({
      pinned: true,
      messageCount: 2,
      preview: "Superposition means...",
      updatedAt: updated,
    })
  );

  // Reject invalid enum mode
  await assertFails(
    convRef.update({
      mode: "INVALID_MODE",
      updatedAt: updated,
    })
  );
});

test("Saved prompts: CRUD, category enum validation, cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const promptRef = aliceDb.collection("users").doc(ALICE_UID).collection("savedPrompts").doc("p_1");
  await assertSucceeds(
    promptRef.set({
      userId: ALICE_UID,
      title: "Code Reviewer",
      body: "Review this Kotlin snippet for leaks and Compose performance.",
      category: "Coding",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    promptRef.update({
      title: "Senior Code Reviewer",
      category: "Strategy",
      updatedAt: updated,
    })
  );

  await assertFails(
    promptRef.update({
      category: "Hacking",
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedPrompts").orderBy("updatedAt", "desc").get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedPrompts").get());
  await assertSucceeds(promptRef.delete());
});
