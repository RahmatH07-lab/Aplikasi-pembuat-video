const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_architect_01";
const BOB_UID = "bob_director_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Modern Tropical Villa Build",
    prompt: "Pembangunan rumah 2 lantai modern dari tanah kosong dengan struktur AutoCAD",
    dimensionMode: "MODE_3D",
    visualStyle: "AUTOCAD_CONSTRUCTION",
    renderEngine: "GEMINI_LOCAL_MP4",
    renderStatus: "COMPLETED",
    totalDurationSec: 18.0,
    autoDurationEnabled: true,
    autoMusicEnabled: true,
    musicTrackId: "arch_pulse",
    musicVolume: 0.75,
    transitionStyle: "CAD_BLUEPRINT_WIPE",
    cadOverlayEnabled: true,
    structuralSummary: "Luas 180m2, grid kolom 4x4m, pondasi footplat beton bertulang.",
    scenes: [
      {
        sceneNumber: 1,
        phaseLabel: "01. Tanah Kosong & Survei",
        visualPrompt: "Empty tropical plot with CAD boundary stakes",
        narration: "Tahap persiapan lahan dan pengukuran batas kapling.",
        durationSec: 3.0,
        cameraMotion: "ZOOM_IN",
        cadProgressPercent: 10,
        localImagePath: "",
      },
    ],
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

test("Unauthenticated user cannot read, list, or write video_projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("video_projects").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("video_projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Owner can create, list, partial update, and delete valid video_projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("video_projects");

  await assertSucceeds(col.doc("proj_1").set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("proj_1").update({
      totalDurationSec: 24.0,
      musicTrackId: "cinematic_horizon",
      cloudVideoUrl: "https://replicate.delivery/sample.mp4",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(col.doc("proj_1").delete());
});

test("Cross-user access and identity spoofing are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("video_projects")
      .doc("bob_proj")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("video_projects").doc("bob_proj").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("video_projects").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("video_projects")
      .doc("spoof_proj")
      .set(validProjectPayload(BOB_UID))
  );
});

test("Shadow fields, @DocumentId 'id', immutable createdAt mutation, and invalid enums fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("video_projects");

  // Reject @DocumentId 'id' in payload
  await assertFails(
    col.doc("proj_bad_id").set(validProjectPayload(ALICE_UID, { id: "proj_bad_id" }))
  );

  // Reject ghost field
  await assertFails(
    col.doc("proj_ghost").set(validProjectPayload(ALICE_UID, { isAdmin: true }))
  );

  // Reject invalid visualStyle enum
  await assertFails(
    col.doc("proj_bad_enum").set(validProjectPayload(ALICE_UID, { visualStyle: "PIXEL_ART" }))
  );

  // Reject future timestamp
  await assertFails(
    col.doc("proj_future").set(
      validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Create valid doc then reject createdAt mutation
  await assertSucceeds(col.doc("proj_imm").set(validProjectPayload(ALICE_UID)));
  await assertFails(
    col.doc("proj_imm").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
