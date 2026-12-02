const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validExpense(userId = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    amountPaise: 24550,
    categoryId: "cat_food",
    dateMillis: Date.now() - 3600_000,
    yearMonth: "2026-12",
    note: "Masala Dosa & Filter Coffee",
    paymentMethod: "UPI",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCategory(userId = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    name: "Subscriptions",
    iconKey: "subscriptions",
    colorHex: 0xff6366f1,
    custom: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBudget(userId = ALICE_UID, categoryId = "cat_food", overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    categoryId,
    limitPaise: 800000,
    createdAt: now,
    updatedAt: now,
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

// --- UNAUTHENTICATED & CROSS-USER ISOLATION ---

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .set(validExpense())
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("categories").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("budgets").get()
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .set(validExpense(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("categories")
      .doc("cat_custom_1")
      .set(validCategory(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("budgets")
      .doc("cat_food")
      .set(validBudget(ALICE_UID, "cat_food"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .update({ amountPaise: 100, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("categories").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("budgets").get()
  );
});

// --- EXPENSE VALIDATION & KOTLIN-MIRRORED PAYLOADS ---

test("Owner can create, list (ordered), partial update, and delete valid expenses", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("expenses")
    .doc("exp_001");

  await assertSucceeds(ref.set(validExpense(ALICE_UID)));

  // Mirror Kotlin ExpenseRepository query: orderBy("dateMillis", DESCENDING)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .orderBy("dateMillis", "desc")
      .get()
  );

  // Mirror Kotlin partial update preserving userId & createdAt
  await assertSucceeds(
    ref.update({
      amountPaise: 32000,
      categoryId: "cat_transport",
      dateMillis: Date.now() - 1800_000,
      yearMonth: "2026-12",
      note: "Auto rickshaw",
      paymentMethod: "CASH",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Expense rejects non-positive, float, or non-integer amountPaise", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("expenses");

  await assertFails(col.doc("exp_zero").set(validExpense(ALICE_UID, { amountPaise: 0 })));
  await assertFails(col.doc("exp_neg").set(validExpense(ALICE_UID, { amountPaise: -500 })));
  await assertFails(col.doc("exp_float").set(validExpense(ALICE_UID, { amountPaise: 12.5 })));
  await assertFails(col.doc("exp_str").set(validExpense(ALICE_UID, { amountPaise: "500" })));
});

test("Expense rejects ghost fields, @DocumentId id key, invalid paymentMethod, future timestamps, and immutable field tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("expenses");

  await assertFails(
    col.doc("exp_id_key").set({ ...validExpense(ALICE_UID), id: "exp_id_key" })
  );
  await assertFails(
    col.doc("exp_ghost").set({ ...validExpense(ALICE_UID), isAdmin: true })
  );
  await assertFails(
    col.doc("exp_pm").set(validExpense(ALICE_UID, { paymentMethod: "CRYPTO" }))
  );
  await assertFails(
    col.doc("exp_ym").set(validExpense(ALICE_UID, { yearMonth: "2026/12" }))
  );
  await assertFails(
    col.doc("exp_future").set(
      validExpense(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );
  await assertFails(
    col.doc("exp_spoof").set(validExpense(BOB_UID))
  );

  // Create valid doc then attempt to mutate createdAt or userId
  await assertSucceeds(col.doc("exp_immut").set(validExpense(ALICE_UID)));
  await assertFails(
    col.doc("exp_immut").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    col.doc("exp_immut").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- CATEGORY VALIDATION ---

test("Owner can create, list, update, and delete custom categories; invalid payloads rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("categories");

  await assertSucceeds(col.doc("cat_subs").set(validCategory(ALICE_UID)));
  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("cat_subs").update({
      name: "Streaming",
      iconKey: "movie",
      colorHex: 0xffec4899,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject empty name, oversized name, invalid iconKey, ghost field
  await assertFails(col.doc("cat_bad1").set(validCategory(ALICE_UID, { name: "" })));
  await assertFails(
    col.doc("cat_bad2").set(validCategory(ALICE_UID, { name: "x".repeat(33) }))
  );
  await assertFails(
    col.doc("cat_bad3").set(validCategory(ALICE_UID, { iconKey: "BAD ICON!" }))
  );
  await assertFails(
    col.doc("cat_bad4").set({ ...validCategory(ALICE_UID), extra: 1 })
  );

  await assertSucceeds(col.doc("cat_subs").delete());
});

// --- BUDGET VALIDATION ---

test("Owner can create, list, update, and delete valid monthly budgets; mismatched or non-positive limits rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("budgets");

  await assertSucceeds(col.doc("cat_food").set(validBudget(ALICE_UID, "cat_food")));
  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("cat_food").update({
      limitPaise: 1200000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject non-positive limitPaise, float limitPaise, categoryId != docId, immutable categoryId change
  await assertFails(
    col.doc("cat_rent").set(validBudget(ALICE_UID, "cat_rent", { limitPaise: 0 }))
  );
  await assertFails(
    col.doc("cat_rent").set(validBudget(ALICE_UID, "cat_rent", { limitPaise: 500.5 }))
  );
  await assertFails(
    col.doc("cat_rent").set(validBudget(ALICE_UID, "cat_food"))
  );
  await assertFails(
    col.doc("cat_food").update({
      categoryId: "cat_rent",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(col.doc("cat_food").delete());
});

// --- STATEMENT SETTINGS VALIDATION ---

test("Owner can create and update statement settings; cross-user and invalid payloads rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const settingsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings")
    .doc("statement");

  const validSettings = {
    userId: ALICE_UID,
    recipientEmail: "alice@example.com",
    autoMonthlyEnabled: true,
    deliveryDayOfMonth: 1,
    includeTransactions: true,
    includeBudgets: true,
    lastSentYearMonth: "",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(settingsRef.set(validSettings));
  await assertSucceeds(settingsRef.get());

  // Cross-user read/write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("statement").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("statement")
      .update({ autoMonthlyEnabled: false, updatedAt: new Date(Date.now() - 1000) })
  );

  // Valid partial update
  await assertSucceeds(
    settingsRef.update({
      deliveryDayOfMonth: 5,
      lastSentYearMonth: "2026-11",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid deliveryDayOfMonth (out of 1..28), invalid lastSentYearMonth, arbitrary settingId, ghost field
  await assertFails(
    settingsRef.update({
      deliveryDayOfMonth: 31,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    settingsRef.update({
      lastSentYearMonth: "2026/11",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("other_doc")
      .set(validSettings)
  );
});
