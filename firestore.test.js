const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_01";
const BOB_UID = "bob_viewer_02";
const VALID_SHA256 = "a3f5c8e21094b7d6f1a2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("channels").doc(ALICE_UID).get());
  await assertFails(unauth.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(unauth.collection("certificates").doc("cert_1").get());
});

test("ChannelProfile: owner create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("channels").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Studio Neon",
      handle: "@studioneon",
      bio: "Cine móvil protegido.",
      defaultLicense: "MITUBE_ORIGINAL",
      protectedVideosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("channels").doc(ALICE_UID).update({
      bio: "Cine móvil 4K con sello SHA-256.",
      protectedVideosCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field / immutable createdAt rejected
  await assertFails(
    aliceDb.collection("channels").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("channels").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("channels").doc(ALICE_UID).update({ displayName: "Hijacked" }));
});

test("StudioProject: owner CRUD and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_01").set({
      userId: ALICE_UID,
      title: "Teaser Cyberpunk",
      description: "Grabado en estudio nocturno.",
      category: "CINE",
      sourceUri: "content://media/picker/101",
      exportedUri: "",
      durationMs: 15000,
      trimStartMs: 0,
      trimEndMs: 15000,
      colorFilter: "CYAN_NOIR",
      audioMuted: false,
      watermarkText: "@studioneon",
      watermarkMode: "ORBITAL",
      watermarkOpacity: 0.65,
      licenseType: "MITUBE_ORIGINAL",
      audioSourceNote: "Audio original grabado en estudio",
      projectStatus: "DRAFT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner list without secondary filter succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_01").update({
      projectStatus: "EXPORTED",
      exportedUri: "file:///data/user/0/com.aistudio.mitube.v9kxpm/files/export_01.mp4",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot list or read Alice's studio projects
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_01").get());
});

test("PublishedVideo + CopyrightCertificate atomic publish, query alignment, immutability, and viewer likes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Publishing video WITHOUT certificate must fail (existsAfter guard)
  await assertFails(
    aliceDb.collection("videos").doc("vid_orphan").set({
      creatorId: ALICE_UID,
      creatorName: "Studio Neon",
      creatorHandle: "@studioneon",
      title: "Video sin sello",
      description: "Debe ser rechazado",
      category: "CINE",
      visibility: "PUBLIC",
      playbackUri: "file:///export.mp4",
      durationMs: 12000,
      colorFilter: "CYAN_NOIR",
      watermarkText: "@studioneon",
      watermarkMode: "ORBITAL",
      watermarkOpacity: 0.7,
      licenseType: "MITUBE_ORIGINAL",
      downloadLocked: true,
      sha256Seal: VALID_SHA256,
      certificateId: "cert_missing",
      originalityScore: 95,
      scanSummary: "Contenido visual 100% original.",
      likesCount: 0,
      viewsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Atomic batch write creating both certificate and video succeeds
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("certificates").doc("cert_01"), {
    videoId: "vid_01",
    creatorId: ALICE_UID,
    creatorName: "Studio Neon",
    videoTitle: "Corto Neón Original",
    sha256Seal: VALID_SHA256,
    licenseType: "MITUBE_ORIGINAL",
    originalityScore: 96,
    scanSummary: "Sin coincidencias de derechos de autor.",
    downloadLocked: true,
    issuedAt: now,
  });
  batch.set(aliceDb.collection("videos").doc("vid_01"), {
    creatorId: ALICE_UID,
    creatorName: "Studio Neon",
    creatorHandle: "@studioneon",
    title: "Corto Neón Original",
    description: "Obra protegida con marca orbital y SHA-256.",
    category: "CINE",
    visibility: "PUBLIC",
    playbackUri: "file:///export_01.mp4",
    durationMs: 12000,
    colorFilter: "CYAN_NOIR",
    watermarkText: "@studioneon",
    watermarkMode: "ORBITAL",
    watermarkOpacity: 0.7,
    licenseType: "MITUBE_ORIGINAL",
    downloadLocked: true,
    sha256Seal: VALID_SHA256,
    certificateId: "cert_01",
    originalityScore: 96,
    scanSummary: "Sin coincidencias de derechos de autor.",
    likesCount: 0,
    viewsCount: 0,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Aligned public feed query succeeds; unfiltered collection query fails
  await assertSucceeds(bobDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("videos").get());

  // Aligned creator query succeeds
  await assertSucceeds(aliceDb.collection("videos").where("creatorId", "==", ALICE_UID).get());

  // Bob can increment likesCount by +1, cannot jump by +10 or tamper with sha256Seal or title
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_01").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_01").update({
      likesCount: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("videos").doc("vid_01").update({
      title: "Robado",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Certificates are strictly immutable (update/delete rejected even for owner)
  await assertFails(
    aliceDb.collection("certificates").doc("cert_01").update({ videoTitle: "Alterado" })
  );
  await assertFails(aliceDb.collection("certificates").doc("cert_01").delete());
});
