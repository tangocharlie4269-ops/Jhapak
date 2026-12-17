const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver_101";
const BOB_UID = "bob_driver_202";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    driverName: "Ramesh Kumar",
    mobileNumber: "9876543210",
    vehicleRegNumber: "KA-01-AA-4521",
    vehicleType: "AUTO_RICKSHAW",
    platformPreference: "BOTH",
    assistantActive: false,
    onlineStatus: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validSettings(uid, now) {
  return {
    userId: uid,
    autoAcceptEnabled: false,
    minimumFare: 60.0,
    maxPickupDistanceKm: 2.5,
    minEarningsPerKm: 15.0,
    preferredAreas: ["Indiranagar", "Koramangala"],
    workStartHour: 7,
    workStartMinute: 0,
    workEndHour: 22,
    workEndMinute: 0,
    platformFilter: "BOTH",
    minTripDistanceKm: 1.5,
    avoidShortTrips: true,
    voiceAlertsEnabled: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validRide(uid, now) {
  return {
    userId: uid,
    platform: "OLA",
    pickupLocation: "Indiranagar Metro",
    destination: "MG Road",
    estimatedFare: 110.0,
    pickupDistanceKm: 1.2,
    tripDistanceKm: 4.5,
    earningsPerKm: 24.44,
    recommended: true,
    recommendationReason: "Matches fare and Rs/km rules",
    decision: "ACCEPTED",
    decisionSource: "MANUAL",
    rideTimestampMs: Date.now(),
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated access to profiles, settings, and rides is denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("rides").get()
  );
});

test("Owner can create and partially update DriverProfile; cross-user and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Partial update matching Kotlin DriverRepository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      assistantActive: true,
      onlineStatus: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        onlineStatus: false,
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      driverName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create, update, and read AutoAcceptSettings; invalid bounds and other doc IDs fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .set(validSettings(ALICE_UID, now))
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .update({
        minimumFare: 80.0,
        autoAcceptEnabled: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Wrong doc ID rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("other")
      .set(validSettings(ALICE_UID, now))
  );

  // Negative fare rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .update({
        minimumFare: -10.0,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Cross-user read denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .get()
  );
});

test("Owner can create and list RideRecords; @DocumentId id key, decision tampering, and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("rides")
      .doc("ride_001")
      .set(validRide(ALICE_UID, now))
  );

  // Subcollection list query without filter succeeds for owner (even when empty for another user)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rides").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("rides").get()
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("rides").get()
  );

  // Adding @DocumentId "id" key fails
  const withId = { ...validRide(ALICE_UID, now), id: "ride_002" };
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("rides")
      .doc("ride_002")
      .set(withId)
  );

  // Changing terminal decision fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("rides")
      .doc("ride_001")
      .update({
        decision: "REJECTED",
        updatedAt: new Date(Date.now() - 500),
      })
  );
});
