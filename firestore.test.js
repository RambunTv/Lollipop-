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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, ts) {
  return {
    userId: uid,
    title: "Podcast Teknologi EP 12",
    sourceLang: "Bahasa Indonesia",
    targetLang: "English (US)",
    mode: "PODCAST",
    status: "READY",
    durationSec: 185,
    dubbingEnabled: true,
    lipSyncEnabled: false,
    voiceCloneEnabled: true,
    emotionPreserve: true,
    noiseRemoval: true,
    dualSubtitle: true,
    burnInSubtitle: true,
    originalVolume: 0.2,
    dubbingVolume: 0.95,
    bgMusicVolume: 0.15,
    bgMusicName: "Ambient Tech",
    trimStartSec: 0,
    trimEndSec: 185,
    cropRatio: "16:9",
    subtitlePosition: "BOTTOM",
    subtitleColorHex: "#FFFFFF",
    subtitleFontSize: 18,
    subtitleBgOpacity: 0.65,
    exportQuality: "1080p",
    exportType: "VIDEO_DUBBING",
    thumbnailKey: "podcast",
    segments: [
      {
        startSec: 0,
        endSec: 5,
        speaker: "Speaker 1",
        originalText: "Halo semuanya, selamat datang di episode baru.",
        translatedText: "Hello everyone, welcome to the new episode.",
        emotion: "Warm",
      },
    ],
    chapters: [
      {
        startSec: 0,
        title: "Pembukaan & Topik Utama",
      },
    ],
    clips: [
      {
        startSec: 0,
        endSec: 90,
        label: "Klip 1",
        speed: 1.0,
      },
      {
        startSec: 90,
        endSec: 185,
        label: "Klip 2",
        speed: 1.25,
      },
    ],
    playbackSpeed: 1.0,
    rotationDeg: 0,
    flipHorizontal: false,
    cropZoom: 1.2,
    cropOffsetX: 0.0,
    cropOffsetY: 0.0,
    filterPreset: "TEAL_ORANGE",
    brightness: 0.05,
    contrast: 1.1,
    saturation: 1.15,
    transitionPreset: "FADE",
    overlayText: "Cap Cus Studio",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validVoicePayload(uid, ts) {
  return {
    userId: uid,
    name: "Raka Studio Warm",
    language: "Bahasa Indonesia",
    tone: "Professional",
    gender: "MALE",
    cloneEnabled: true,
    pitch: 1.0,
    speed: 1.0,
    sampleText: "Selamat datang di LinguaVid Studio.",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated user cannot read or write projects or voices", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set(validProjectPayload(ALICE_UID, now))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/voices`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/voices`).doc("voice_1").set(validVoicePayload(ALICE_UID, now))
  );
});

test("Owner can create, list, update, and delete VideoProject matching Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty list query must succeed (does not inspect existing())
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).get());

  // Create without @DocumentId `id`
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set(validProjectPayload(ALICE_UID, created))
  );

  // Partial update keeping createdAt and userId immutable + video editing fields
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
      title: "Podcast Teknologi EP 12 (EN)",
      dualSubtitle: false,
      exportQuality: "4K",
      cropRatio: "9:16",
      rotationDeg: 90,
      flipHorizontal: true,
      cropZoom: 1.8,
      filterPreset: "CINEMA",
      playbackSpeed: 1.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid rotation angle
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
      rotationDeg: 45,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-range cropZoom
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
      cropZoom: 5.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId `id` on create
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_2").set({
      ...validProjectPayload(ALICE_UID, created),
      id: "proj_2",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_3").set(
      validProjectPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Delete succeeds for owner
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").delete());
});

test("Cross-user access to projects and voices is denied", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection(`users/${BOB_UID}/projects`).doc("bob_proj").set(
      validProjectPayload(BOB_UID, created)
    );
    await ctx.firestore().collection(`users/${BOB_UID}/voices`).doc("bob_voice").set(
      validVoicePayload(BOB_UID, created)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/voices`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/voices`).doc("bob_voice").delete());
});

test("Owner can manage custom VoiceProfile records with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/voices`).doc("voice_1").set(validVoicePayload(ALICE_UID, created))
  );

  // Valid update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/voices`).doc("voice_1").update({
      pitch: 1.15,
      speed: 0.95,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid pitch bound rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/voices`).doc("voice_1").update({
      pitch: 5.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid gender enum rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/voices`).doc("voice_2").set({
      ...validVoicePayload(ALICE_UID, created),
      gender: "ROBOT",
    })
  );
});
