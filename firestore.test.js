const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "inspector_alice_01";
const BOB_UID = "inspector_bob_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validInspectionPayload(uid, localId, overrides = {}) {
  const nowPast = new Date(Date.now() - 2000);
  return {
    userId: uid,
    localId: localId,
    inspectionType: "PRE_OWNED",
    status: "DRAFT",
    brand: "Maruti Suzuki",
    model: "Swift",
    variant: "ZXi+ AMT",
    fuelType: "Petrol",
    transmission: "AMT",
    manufacturingYear: 2023,
    odometerKm: 24500,
    registrationNumber: "MH-12-TR-4590",
    vinChassisNumber: "MA3EJKD1S00123456",
    color: "Pearl Arctic White",
    ownershipType: "1st Owner",
    dealerOrSellerName: "Pune Auto Hub",
    cityLocation: "Pune, MH",
    clientName: "Rohan Deshmukh",
    clientPhone: "+91 9823011223",
    inspectorName: "Arjun Sharma",
    overallRemarks: "Clean vehicle with minor front bumper scuff.",
    overallScore: 91,
    okCount: 40,
    minorCount: 2,
    defectCount: 1,
    totalPhotosCount: 4,
    checkpointSummaries: [
      {
        key: "ext_front_bumper",
        category: "Exterior & Body Panels",
        title: "Front Bumper & Grille",
        status: "MINOR",
        remark: "Light scratch on lower left lip",
        photoCount: 1,
        photoRemarks: ["Lower left bumper scuff"],
      },
    ],
    generalPhotoRemarks: ["Front 3/4 view", "Odometer reading"],
    inspectorSigned: true,
    clientSigned: false,
    pdfFileName: "",
    inspectedAtEpochMs: Date.now() - 5000,
    createdAt: nowPast,
    updatedAt: nowPast,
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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ref = unauthDb.collection("users").doc(ALICE_UID).collection("inspections");
  await assertFails(ref.get());
  await assertFails(ref.doc("insp_001").set(validInspectionPayload(ALICE_UID, "insp_001")));
});

test("Authenticated owner: valid Kotlin create, list, draft update, submit, and PDF name update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("inspections");

  // Empty subcollection list query matches Kotlin repository observeCloudInspections()
  await assertSucceeds(col.get());

  // Create draft inspection (no @DocumentId `id` field in map)
  const docRef = col.doc("insp_001");
  await assertSucceeds(docRef.set(validInspectionPayload(ALICE_UID, "insp_001")));

  // List & Get succeed for owner
  await assertSucceeds(col.get());
  await assertSucceeds(docRef.get());

  // Partial update on DRAFT transitioning to SUBMITTED succeeds
  await assertSucceeds(
    docRef.update({
      status: "SUBMITTED",
      overallScore: 88,
      pdfFileName: "DrivecheckIN_MH12TR4590_20261127.pdf",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state SUBMITTED: updating pdfFileName + updatedAt succeeds
  await assertSucceeds(
    docRef.update({
      pdfFileName: "DrivecheckIN_MH12TR4590_v2.pdf",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Terminal state SUBMITTED: tampering with score or reverting to DRAFT fails
  await assertFails(
    docRef.update({
      overallScore: 100,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    docRef.update({
      status: "DRAFT",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Owner can delete own inspection
  await assertSucceeds(docRef.delete());
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's inspections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("inspections")
      .doc("insp_alice")
      .set(validInspectionPayload(ALICE_UID, "insp_alice"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceCol = bobDb.collection("users").doc(ALICE_UID).collection("inspections");

  await assertFails(aliceCol.get());
  await assertFails(aliceCol.doc("insp_alice").get());
  await assertFails(aliceCol.doc("insp_alice").update({ brand: "Tampered", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceCol.doc("insp_alice").delete());
  await assertFails(aliceCol.doc("insp_bob_inject").set(validInspectionPayload(BOB_UID, "insp_bob_inject")));
});

test("Schema hardening: rejects ghost fields, id field, spoofed userId, future timestamps, and invalid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("inspections");

  // Ghost field (Shadow Update test)
  await assertFails(
    col.doc("insp_ghost").set(validInspectionPayload(ALICE_UID, "insp_ghost", { isVerified: true }))
  );

  // Explicit @DocumentId `id` field must be rejected
  await assertFails(
    col.doc("insp_with_id").set(validInspectionPayload(ALICE_UID, "insp_with_id", { id: "insp_with_id" }))
  );

  // Identity spoofing
  await assertFails(
    col.doc("insp_spoof").set(validInspectionPayload(BOB_UID, "insp_spoof"))
  );

  // Tampered future timestamp
  await assertFails(
    col.doc("insp_future").set(
      validInspectionPayload(ALICE_UID, "insp_future", {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Invalid enum or out-of-range score
  await assertFails(
    col.doc("insp_bad_score").set(validInspectionPayload(ALICE_UID, "insp_bad_score", { overallScore: 150 }))
  );
  await assertFails(
    col.doc("insp_bad_type").set(validInspectionPayload(ALICE_UID, "insp_bad_type", { inspectionType: "USED" }))
  );

  // Immutable createdAt mutation on update
  await assertSucceeds(col.doc("insp_imm").set(validInspectionPayload(ALICE_UID, "insp_imm")));
  await assertFails(
    col.doc("insp_imm").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

function validTemplatePayload(uid, localId, overrides = {}) {
  const nowPast = new Date(Date.now() - 2000);
  return {
    userId: uid,
    localId: localId,
    name: "SUV 4x4 Complete PDI",
    carType: "SUV",
    description: "Includes 4WD transfer case, roof rails, and 3rd row checks.",
    items: [
      {
        key: "suv_4wd_check",
        category: "Suspension & Drive",
        title: "4x4 / AWD Transfer Case & Diff Lock",
        guidance: "Test 4H/4L engagement and warning lights",
      },
    ],
    createdAt: nowPast,
    updatedAt: nowPast,
    ...overrides,
  };
}

test("Checklist templates: owner CRUD succeeds while unauthenticated, cross-user, and malformed writes fail", async () => {
  const unauthCol = testEnv.unauthenticatedContext().firestore()
    .collection("users").doc(ALICE_UID).collection("checklist_templates");
  await assertFails(unauthCol.get());
  await assertFails(unauthCol.doc("tpl_1").set(validTemplatePayload(ALICE_UID, "tpl_1")));

  const aliceCol = testEnv.authenticatedContext(ALICE_UID).firestore()
    .collection("users").doc(ALICE_UID).collection("checklist_templates");
  await assertSucceeds(aliceCol.get());
  await assertSucceeds(aliceCol.doc("tpl_1").set(validTemplatePayload(ALICE_UID, "tpl_1")));
  await assertSucceeds(aliceCol.doc("tpl_1").update({
    name: "SUV & Crossover PDI",
    updatedAt: new Date(Date.now() - 500),
  }));

  // Reject ghost field, empty items, and immutable createdAt overwrite
  await assertFails(aliceCol.doc("tpl_ghost").set(validTemplatePayload(ALICE_UID, "tpl_ghost", { isGlobal: true })));
  await assertFails(aliceCol.doc("tpl_empty").set(validTemplatePayload(ALICE_UID, "tpl_empty", { items: [] })));
  await assertFails(aliceCol.doc("tpl_1").update({
    createdAt: new Date(Date.now() - 100),
    updatedAt: new Date(Date.now() - 100),
  }));

  // Cross-user isolation
  const bobAliceCol = testEnv.authenticatedContext(BOB_UID).firestore()
    .collection("users").doc(ALICE_UID).collection("checklist_templates");
  await assertFails(bobAliceCol.get());
  await assertFails(bobAliceCol.doc("tpl_1").get());
  await assertFails(bobAliceCol.doc("tpl_1").delete());

  await assertSucceeds(aliceCol.doc("tpl_1").delete());
});

