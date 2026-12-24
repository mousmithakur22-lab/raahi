const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_admin_123";
const BOB_UID = "bob_other_456";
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

test("Unauthenticated user cannot read or write any college or user document", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("colleges").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("colleges").doc("c1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Unauth College",
      code: "UA",
      demo: false,
      publishedFloorPlans: false,
      osmImported: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("College isolation: owner CRUD succeeds and another user cannot read, list, or mutate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("colleges").doc("demo_alice").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Indraprastha Institute of Technology",
      code: "IITD-DEMO",
      city: "New Delhi",
      tagline: "Smart Campus",
      demo: true,
      publishedFloorPlans: true,
      osmImported: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query succeeds for owner
  await assertSucceeds(
    aliceDb.collection("colleges").where("ownerId", "==", ALICE_UID).get()
  );

  // Unfiltered query fails
  await assertFails(aliceDb.collection("colleges").get());

  // Cross-tenant access by Bob fails
  await assertFails(bobDb.collection("colleges").doc("demo_alice").get());
  await assertFails(
    bobDb.collection("colleges").where("ownerId", "==", ALICE_UID).get()
  );
  await assertFails(
    bobDb.collection("colleges").doc("demo_alice").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("colleges").doc("demo_alice_2").set({
      id: "demo_alice_2",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Ghost",
      code: "GH",
      demo: false,
      publishedFloorPlans: false,
      osmImported: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("colleges").doc("demo_alice_3").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Future",
      code: "FT",
      demo: false,
      publishedFloorPlans: false,
      osmImported: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
});

test("Subcollections (buildings, places, navEdges, exams, seatAllocations) enforce parent ownership & strict isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("colleges").doc("col_1").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Test Campus",
      code: "TC01",
      demo: false,
      publishedFloorPlans: false,
      osmImported: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("colleges").doc("col_1").collection("buildings").doc("b_main").set({
      collegeId: "col_1",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Block A",
      shortCode: "BLK-A",
      category: "ACADEMIC",
      floors: 3,
      mapX: 300,
      mapY: 400,
      heightMeters: 18,
      colorHex: "#1E5B70",
      floorPlanPublished: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("colleges").doc("col_1").collection("places").doc("p_105").set({
      collegeId: "col_1",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      buildingId: "b_main",
      buildingName: "Block A",
      name: "Lecture Room 105",
      roomNumber: "105",
      type: "CLASSROOM",
      floor: 1,
      capacity: 40,
      mapX: 305,
      mapY: 405,
      floorPlanX: 0.45,
      floorPlanY: 0.35,
      verified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("colleges").doc("col_1").collection("exams").doc("ex_1").set({
      collegeId: "col_1",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      subject: "Data Structures",
      courseCode: "CS201",
      examDate: "2026-12-28",
      session: "Morning (09:30 AM)",
      status: "PUBLISHED",
      totalStudents: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("colleges").doc("col_1").collection("seatAllocations").doc("seat_1").set({
      collegeId: "col_1",
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      examId: "ex_1",
      rollNumber: "230101",
      studentName: "Aarav Sharma",
      buildingId: "b_main",
      buildingName: "Block A",
      floor: 1,
      roomId: "p_105",
      roomNumber: "105",
      seatLabel: "A-01",
      published: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered queries succeed for owner
  await assertSucceeds(
    aliceDb.collection("colleges").doc("col_1").collection("places").where("ownerId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("colleges").doc("col_1").collection("seatAllocations").where("ownerId", "==", ALICE_UID).get()
  );

  // Bob cannot list or write into Alice's college
  await assertFails(
    bobDb.collection("colleges").doc("col_1").collection("places").where("ownerId", "==", ALICE_UID).get()
  );
  await assertFails(
    bobDb.collection("colleges").doc("col_1").collection("places").doc("p_bob").set({
      collegeId: "col_1",
      ownerId: BOB_UID,
      memberUids: [BOB_UID],
      buildingId: "b_main",
      buildingName: "Block A",
      name: "Rogue Room",
      type: "CLASSROOM",
      floor: 1,
      capacity: 10,
      mapX: 100,
      mapY: 100,
      floorPlanX: 0.2,
      floorPlanY: 0.2,
      verified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
