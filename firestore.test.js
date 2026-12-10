const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSheetPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "La Révolution française (1789)",
    sheetType: "REVISION",
    gradeLevel: "4e",
    subject: "Histoire-Géographie",
    curriculumNote: "Conforme au programme d'Histoire de 4e (Thème 1).",
    estimatedPages: 2,
    photoCount: 2,
    missingElements: ["Définition des États généraux ajoutée d'après le programme."],
    vocabulary: [
      { term: "Tiers État", definition: "Ensemble des roturiers représentant 98 % de la population." }
    ],
    fillInBlanks: [
      { textWithBlanks: "La prise de la _____ a lieu le 14 juillet 1789.", answerKey: "Bastille" }
    ],
    visualAid: {
      kind: "SCHEMA",
      title: "Les trois ordres de l'Ancien Régime",
      instructions: "Complète la pyramide avec les trois ordres.",
      documentText: "Clergé, Noblesse, Tiers État",
      labelsToPlace: ["Clergé", "Noblesse", "Tiers État"],
      correctionHint: "Sommet: Clergé et Noblesse; Base: Tiers État."
    },
    lessonSummary: "En 1789, la crise financière pousse Louis XVI à convoquer les États généraux...",
    exercises: [],
    createdAt: now,
    updatedAt: now,
    ...overrides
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

test("Unauthenticated user cannot read or write preferences or sheets", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sheets").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sheets").doc("sheet_1").set(
      validSheetPayload(ALICE_UID)
    )
  );
});

test("Authenticated owner can create, list, update, and delete study sheets", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sheetRef = aliceDb.collection("users").doc(ALICE_UID).collection("sheets").doc("sheet_1");

  await assertSucceeds(sheetRef.set(validSheetPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("sheets").get());

  await assertSucceeds(
    sheetRef.update({
      title: "La Révolution française - Révision",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(sheetRef.delete());
});

test("Rejects ghost fields, invalid sheetType, pages > 2, and immutable createdAt tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sheetsCol = aliceDb.collection("users").doc(ALICE_UID).collection("sheets");

  // Extra @DocumentId `id` field or ghost field rejected
  await assertFails(sheetsCol.doc("sheet_ghost").set(validSheetPayload(ALICE_UID, { id: "sheet_ghost" })));
  await assertFails(sheetsCol.doc("sheet_type").set(validSheetPayload(ALICE_UID, { sheetType: "QUIZ" })));
  await assertFails(sheetsCol.doc("sheet_pages").set(validSheetPayload(ALICE_UID, { estimatedPages: 4 })));
  await assertFails(
    sheetsCol.doc("sheet_future").set(validSheetPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(sheetsCol.doc("sheet_ok").set(validSheetPayload(ALICE_UID)));
  await assertFails(
    sheetsCol.doc("sheet_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's sheets", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).collection("sheets").doc("alice_sheet").set(
      validSheetPayload(ALICE_UID)
    );
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sheets").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sheets").doc("alice_sheet").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sheets").doc("alice_sheet").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sheets").doc("alice_sheet").delete());
});

test("User preference create and update enforce schema and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const prefRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    prefRef.set({
      userId: ALICE_UID,
      preferredGrade: "4e",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    prefRef.update({
      preferredGrade: "3e",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    prefRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
