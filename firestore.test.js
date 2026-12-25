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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("ledgerEntries").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        userId: ALICE_UID,
        type: "EXPENSE",
        amount: 250,
        category: "FOOD",
        paymentMethod: "CASH",
        note: "Lunch",
        dateMillis: Date.now(),
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("User profile: owner create, partial update, cross-user denial, and shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      language: "EN",
      currency: "BDT",
      seededSampleData: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update of language & currency succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      language: "BN",
      currency: "USD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      language: "EN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow/ghost field injection fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Transactions: Kotlin create, list, partial update, delete, and security boundaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list query succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        userId: ALICE_UID,
        type: "EXPENSE",
        amount: 450.5,
        category: "FOOD",
        paymentMethod: "MFS",
        note: "Groceries at Swapno",
        dateMillis: Date.now() - 3600000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .update({
        amount: 480.0,
        note: "Updated groceries",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_2")
      .set({
        id: "tx_2",
        userId: ALICE_UID,
        type: "INCOME",
        amount: 5000,
        category: "SALARY_FREELANCE",
        paymentMethod: "BANK",
        note: "Bonus",
        dateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject non-positive amount & future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_3")
      .set({
        userId: ALICE_UID,
        type: "EXPENSE",
        amount: 0,
        category: "FOOD",
        paymentMethod: "CASH",
        note: "",
        dateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_4")
      .set({
        userId: ALICE_UID,
        type: "EXPENSE",
        amount: 100,
        category: "FOOD",
        paymentMethod: "CASH",
        note: "",
        dateMillis: Date.now(),
        createdAt: new Date(Date.now() + 60000),
        updatedAt: created,
      })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .delete()
  );
});

test("Ledger entries: Kotlin create, settlement, update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ledgerEntries")
      .doc("le_1")
      .set({
        userId: ALICE_UID,
        contactName: "Rahim Bhai",
        contactPhone: "01711000000",
        direction: "GIVEN",
        settlement: false,
        amount: 1500,
        note: "Emergency loan",
        dateMillis: Date.now() - 86400000,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ledgerEntries")
      .doc("le_2")
      .set({
        userId: ALICE_UID,
        contactName: "Rahim Bhai",
        contactPhone: "",
        direction: "TAKEN",
        settlement: true,
        amount: 1500,
        note: "Settled via bKash",
        dateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject invalid direction or empty contactName
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ledgerEntries")
      .doc("le_bad")
      .set({
        userId: ALICE_UID,
        contactName: "",
        contactPhone: "",
        direction: "GIVEN",
        settlement: false,
        amount: 100,
        note: "",
        dateMillis: Date.now(),
        createdAt: created,
        updatedAt: created,
      })
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ledgerEntries").get()
  );
});

test("HisabKhata 2.0: new payment methods, business categories, and optional scope validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Business transaction with BKASH and SALES succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_biz_1")
      .set({
        userId: ALICE_UID,
        type: "INCOME",
        amount: 12500.75,
        category: "SALES",
        paymentMethod: "BKASH",
        scope: "BUSINESS",
        note: "Shop daily sales",
        dateMillis: Date.now() - 2000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Business expense with NAGAD/ROCKET/OTHER_ACCOUNT succeeds
  for (const [id, method, cat] of [
    ["tx_nagad", "NAGAD", "INVENTORY"],
    ["tx_rocket", "ROCKET", "BUSINESS_EXPENSE"],
    ["tx_other", "OTHER_ACCOUNT", "OTHER"],
  ]) {
    await assertSucceeds(
      aliceDb
        .collection("users")
        .doc(ALICE_UID)
        .collection("transactions")
        .doc(id)
        .set({
          userId: ALICE_UID,
          type: "EXPENSE",
          amount: 500,
          category: cat,
          paymentMethod: method,
          scope: "BUSINESS",
          note: "Test",
          dateMillis: Date.now() - 2000,
          createdAt: created,
          updatedAt: created,
        })
    );
  }

  // Invalid scope fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_bad_scope")
      .set({
        userId: ALICE_UID,
        type: "EXPENSE",
        amount: 200,
        category: "FOOD",
        paymentMethod: "CASH",
        scope: "INVALID",
        note: "",
        dateMillis: Date.now() - 2000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Ledger entry create + update with scope: BUSINESS succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ledgerEntries")
      .doc("le_biz_1")
      .set({
        userId: ALICE_UID,
        contactName: "Karim Traders",
        contactPhone: "01812000000",
        direction: "GIVEN",
        settlement: false,
        amount: 3200,
        scope: "PERSONAL",
        note: "Invoice due",
        dateMillis: Date.now() - 2000,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ledgerEntries")
      .doc("le_biz_1")
      .update({
        scope: "BUSINESS",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Invalid ledger scope fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("ledgerEntries")
      .doc("le_biz_bad")
      .set({
        userId: ALICE_UID,
        contactName: "Karim Traders",
        contactPhone: "",
        direction: "TAKEN",
        settlement: false,
        amount: 100,
        scope: "ENTERPRISE",
        note: "",
        dateMillis: Date.now() - 2000,
        createdAt: created,
        updatedAt: created,
      })
  );
});
