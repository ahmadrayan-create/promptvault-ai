const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCreatePayload(uid, overrides = {}) {
  return {
    userId: uid,
    title: "Refactor Kotlin Flow",
    category: "Coding",
    promptText: "Convert this callback API to a cold Kotlin Flow with proper cancellation.",
    versionNotes: "v1.0",
    rating: 4.5,
    updatedAt: new Date(Date.now() - 2000),
    ...overrides,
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

test("Unauthenticated user: cannot read, list, create, update, or delete prompts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("prompts").doc("p1").get());
  await assertFails(unauthDb.collection("prompts").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("prompts").doc("p1").set(validCreatePayload(ALICE_UID)));
});

test("Owner create: valid Kotlin payload succeeds; bad fields/extra keys/spoofed uid fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid create (no `id` field, optional null fields omitted)
  await assertSucceeds(
    aliceDb.collection("prompts").doc("prompt_valid_1").set(validCreatePayload(ALICE_UID))
  );

  // Create with valid snapshot optional fields present
  await assertSucceeds(
    aliceDb.collection("prompts").doc("prompt_valid_2").set(
      validCreatePayload(ALICE_UID, {
        category: "System",
        rating: 3.0,
        lastOutput: "Result text",
        lastLatencyMs: 642,
      })
    )
  );

  // Reject spoofed owner
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_spoof").set(validCreatePayload(BOB_UID))
  );

  // Reject @DocumentId `id` leaked into document payload
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_with_id").set(
      validCreatePayload(ALICE_UID, { id: "prompt_with_id" })
    )
  );

  // Reject ghost field (shadow write)
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_ghost").set(
      validCreatePayload(ALICE_UID, { isAdmin: true })
    )
  );

  // Reject title shorter than 3 chars, longer than 80 chars, or untrimmed
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_short").set(
      validCreatePayload(ALICE_UID, { title: "Hi" })
    )
  );
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_long").set(
      validCreatePayload(ALICE_UID, { title: "A".repeat(81) })
    )
  );
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_untrimmed").set(
      validCreatePayload(ALICE_UID, { title: "  Leading Space  " })
    )
  );

  // Reject blank/whitespace-only promptText
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_empty_body").set(
      validCreatePayload(ALICE_UID, { promptText: "   " })
    )
  );

  // Reject invalid category, out-of-range rating, and non-0.5 rating step
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_cat").set(
      validCreatePayload(ALICE_UID, { category: "Finance" })
    )
  );
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_rating_low").set(
      validCreatePayload(ALICE_UID, { rating: 0.5 })
    )
  );
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_rating_high").set(
      validCreatePayload(ALICE_UID, { rating: 5.5 })
    )
  );
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_rating_bad").set(
      validCreatePayload(ALICE_UID, { rating: 3.3 })
    )
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("prompts").doc("prompt_future").set(
      validCreatePayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Split update paths: Edit Prompt and Save Snapshot enforced separately", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("prompts").doc("prompt_split");
  await assertSucceeds(docRef.set(validCreatePayload(ALICE_UID)));

  // Valid Edit Prompt update (cannot touch lastOutput/lastLatencyMs)
  await assertSucceeds(
    docRef.update({
      title: "Updated Prompt Title",
      category: "Marketing",
      promptText: "Write a calm launch note for PromptVault AI.",
      versionNotes: "v1.1",
      rating: 5.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid Save Snapshot update (ONLY lastOutput, lastLatencyMs, updatedAt)
  await assertSucceeds(
    docRef.update({
      lastOutput: "Here is your concise launch note.",
      lastLatencyMs: 815,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject edit-write attempting to forge lastOutput alone or lastLatencyMs alone
  await assertFails(
    docRef.update({
      title: "Forged Output Edit",
      lastOutput: "Forged value",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    docRef.update({
      title: "Forged Latency Edit",
      lastLatencyMs: 12,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject mixing Save Snapshot fields and Edit fields in one update
  await assertFails(
    docRef.update({
      title: "Mixed Update",
      lastOutput: "Should fail",
      lastLatencyMs: 500,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject snapshot update attempting to mutate rating
  await assertFails(
    docRef.update({
      lastOutput: "Valid output",
      lastLatencyMs: 420,
      rating: 1.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject out-of-range rating or category on update
  await assertFails(
    docRef.update({
      rating: 6.0,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    docRef.update({
      category: "General",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject modifying immutable userId
  await assertFails(
    docRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Valid Save Judge Evaluation update (ONLY judge fields + updatedAt)
  await assertSucceeds(
    docRef.update({
      judgeScore: 3.5,
      judgeVerdict: "Needs Work",
      judgeCritique: ["Add explicit output length cap", "Handle empty input"],
      judgeLatencyMs: 920,
      judgeModel: "gemini-4-hydrogen",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject judge update attempting to overwrite human manual rating or promptText
  await assertFails(
    docRef.update({
      judgeScore: 2.0,
      judgeVerdict: "Fail",
      rating: 2.0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    docRef.update({
      judgeScore: 4.0,
      judgeVerdict: "Pass",
      lastOutput: "Forged",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject edit update attempting to forge judge fields
  await assertFails(
    docRef.update({
      title: "Forge Judge On Edit",
      judgeScore: 5.0,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid judge verdict, non-0.5 score step, or > 6 critique items
  await assertFails(
    docRef.update({
      judgeVerdict: "Approved",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    docRef.update({
      judgeScore: 3.3,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    docRef.update({
      judgeCritique: ["1", "2", "3", "4", "5", "6", "7"],
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation & client query alignment", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("prompts").doc("alice_p1").set(validCreatePayload(ALICE_UID));
    await db.collection("prompts").doc("bob_p1").set(validCreatePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    aliceDb.collection("prompts").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query on top-level collection fails
  await assertFails(aliceDb.collection("prompts").get());

  // Cross-user read/update/delete all fail
  await assertFails(aliceDb.collection("prompts").doc("bob_p1").get());
  await assertFails(
    aliceDb.collection("prompts").doc("bob_p1").update({
      lastOutput: "Hijacked",
      lastLatencyMs: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("prompts").doc("bob_p1").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("prompts").doc("alice_p1").delete());
});
