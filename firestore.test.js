const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Ana García",
    currencyCode: "USD",
    monthlySavingsGoal: 500,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAccount(uid, ts) {
  return {
    userId: uid,
    name: "Cuenta Principal",
    institution: "BBVA",
    accountType: "CHECKING",
    lastFour: "4821",
    balance: 2500.5,
    colorHex: "#10B981",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCategory(uid, ts) {
  return {
    userId: uid,
    name: "Comida",
    kind: "EXPENSE",
    iconKey: "food",
    colorHex: "#F59E0B",
    monthlyBudget: 450,
    systemDefault: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTransaction(uid, accountId, categoryId, ts) {
  return {
    userId: uid,
    title: "Supermercado Central",
    amount: 64.75,
    type: "EXPENSE",
    categoryId,
    categoryName: "Comida",
    accountId,
    accountName: "Cuenta Principal",
    note: "Compra semanal",
    source: "MANUAL",
    occurredAtMillis: Date.now() - 3600000,
    monthKey: "2026-12",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validReminder(uid, ts) {
  return {
    userId: uid,
    title: "Pago de Renta",
    kind: "PAYMENT",
    amount: 850,
    dayOfMonth: 5,
    categoryName: "Hogar",
    enabled: true,
    notifyDaysBefore: 2,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user: denied across all user subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("categories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("reminders").get());
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice's data", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1").set(validAccount(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("categories").doc("cat_1").set(validCategory(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set(validTransaction(ALICE_UID, "acc_1", "cat_1", ts));
    await db.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set(validReminder(ALICE_UID, ts));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_2").set(validAccount(BOB_UID, ts)));
});

test("Owner lifecycle: profile, accounts, categories, transactions, and reminders succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  // Create & update profile
  await assertSucceeds(userRef.set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(userRef.update({
    currencyCode: "MXN",
    monthlySavingsGoal: 1200,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Create & update account
  const accRef = userRef.collection("accounts").doc("acc_1");
  await assertSucceeds(accRef.set(validAccount(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("accounts").get());

  // Create & update category
  const catRef = userRef.collection("categories").doc("cat_food");
  await assertSucceeds(catRef.set(validCategory(ALICE_UID, ts)));
  await assertSucceeds(catRef.update({
    monthlyBudget: 600,
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Create transaction referencing existing account
  const txRef = userRef.collection("transactions").doc("tx_1");
  await assertSucceeds(txRef.set(validTransaction(ALICE_UID, "acc_1", "cat_food", ts)));

  // Atomic batch write: create transaction with counterparty + update account balance
  const batch = aliceDb.batch();
  const tx2Ref = userRef.collection("transactions").doc("tx_2");
  batch.set(tx2Ref, {
    ...validTransaction(ALICE_UID, "acc_1", "cat_food", new Date(Date.now() - 1000)),
    title: "Transferencia recibida",
    counterparty: "Carlos Mendoza",
    amount: 1500,
    type: "INCOME",
  });
  batch.update(accRef, {
    balance: 4000.5,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(batch.commit());

  // Query transactions as Kotlin repository does
  await assertSucceeds(userRef.collection("transactions").orderBy("occurredAtMillis", "desc").get());

  // Create & toggle reminder
  const remRef = userRef.collection("reminders").doc("rem_1");
  await assertSucceeds(remRef.set(validReminder(ALICE_UID, ts)));
  await assertSucceeds(remRef.update({
    enabled: false,
    updatedAt: new Date(Date.now() - 1000),
  }));
});

test("Red team: rejects ghost fields, id field, future timestamps, orphan transactions, and immutable changes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userRef.collection("accounts").doc("acc_1").set(validAccount(ALICE_UID, ts)));
  await assertSucceeds(userRef.collection("categories").doc("cat_1").set(validCategory(ALICE_UID, ts)));

  // 1. Shadow/ghost field injection
  await assertFails(
    userRef.collection("categories").doc("cat_ghost").set({
      ...validCategory(ALICE_UID, ts),
      isAdmin: true,
    })
  );

  // 2. Including @DocumentId `id` field must fail
  await assertFails(
    userRef.collection("accounts").doc("acc_with_id").set({
      id: "acc_with_id",
      ...validAccount(ALICE_UID, ts),
    })
  );

  // 3. Future timestamp tampered beyond request.time must fail
  await assertFails(
    userRef.collection("reminders").doc("rem_future").set(
      validReminder(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // 4. Orphan transaction referencing non-existent account must fail
  await assertFails(
    userRef.collection("transactions").doc("tx_orphan").set(
      validTransaction(ALICE_UID, "non_existent_acc", "cat_1", ts)
    )
  );

  // 5. Immutable createdAt modification on update must fail
  await assertFails(
    userRef.collection("accounts").doc("acc_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 6. Invalid monthKey format must fail
  await assertFails(
    userRef.collection("transactions").doc("tx_bad_month").set({
      ...validTransaction(ALICE_UID, "acc_1", "cat_1", ts),
      monthKey: "2026/12",
    })
  );
});
