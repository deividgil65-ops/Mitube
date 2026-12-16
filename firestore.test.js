const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_deivid_00";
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

test("Verified Badges: only verified deividgil65@gmail.com gets GOLD and grants BLUE; others default NONE and cannot self-assign", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", { email: "deividgil65@gmail.com", email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "deividgil65@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Regular user cannot create channel with BLUE or GOLD badge
  await assertFails(
    aliceDb.collection("channels").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Studio",
      handle: "@alice",
      bio: "Bio",
      defaultLicense: "MITUBE_ORIGINAL",
      verifiedBadge: "BLUE",
      protectedVideosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user creates channel with NONE
  await assertSucceeds(
    aliceDb.collection("channels").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Studio",
      handle: "@alice",
      bio: "Bio",
      defaultLicense: "MITUBE_ORIGINAL",
      verifiedBadge: "NONE",
      protectedVideosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user cannot self-upgrade verifiedBadge or list all channels
  await assertFails(
    aliceDb.collection("channels").doc(ALICE_UID).update({
      verifiedBadge: "BLUE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("channels").get());

  // Unverified email spoofing deividgil65@gmail.com MUST fail
  await assertFails(spoofAdminDb.collection("channels").get());
  await assertFails(
    spoofAdminDb.collection("channels").doc(ALICE_UID).update({
      verifiedBadge: "BLUE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified deividgil65@gmail.com gets GOLD badge on own channel
  await assertSucceeds(
    realAdminDb.collection("channels").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Deivid Official",
      handle: "@deivid",
      bio: "Fundador mitube",
      defaultLicense: "MITUBE_ORIGINAL",
      verifiedBadge: "GOLD",
      protectedVideosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified deividgil65@gmail.com can list channels and grant/revoke BLUE badge on Alice
  await assertSucceeds(realAdminDb.collection("channels").get());
  await assertSucceeds(
    realAdminDb.collection("channels").doc(ALICE_UID).update({
      verifiedBadge: "BLUE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    realAdminDb.collection("channels").doc(ALICE_UID).update({
      verifiedBadge: "NONE",
      updatedAt: new Date(Date.now() - 300),
    })
  );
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

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
});

test("PublishedVideo + CopyrightCertificate: badge integrity, admin badge sync, query alignment, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "deividgil65@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("channels").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Studio Neon",
      handle: "@studioneon",
      bio: "Cine móvil",
      defaultLicense: "MITUBE_ORIGINAL",
      verifiedBadge: "NONE",
      protectedVideosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot forge creatorBadge: "BLUE" when her channel is NONE
  const forgedBatch = aliceDb.batch();
  forgedBatch.set(aliceDb.collection("certificates").doc("cert_forged"), {
    videoId: "vid_forged",
    creatorId: ALICE_UID,
    creatorName: "Studio Neon",
    videoTitle: "Video Falso",
    sha256Seal: VALID_SHA256,
    licenseType: "MITUBE_ORIGINAL",
    originalityScore: 95,
    scanSummary: "Original.",
    downloadLocked: true,
    issuedAt: now,
  });
  forgedBatch.set(aliceDb.collection("videos").doc("vid_forged"), {
    creatorId: ALICE_UID,
    creatorName: "Studio Neon",
    creatorHandle: "@studioneon",
    creatorBadge: "BLUE",
    title: "Video Falso",
    description: "Intento de insignia falsa",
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
    certificateId: "cert_forged",
    originalityScore: 95,
    scanSummary: "Original.",
    likesCount: 0,
    viewsCount: 0,
    createdAt: now,
    updatedAt: now,
  });
  await assertFails(forgedBatch.commit());

  // Valid publish with creatorBadge: "NONE" succeeds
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
    creatorBadge: "NONE",
    title: "Corto Neón Original",
    description: "Obra protegida.",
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

  // Verified superAdmin syncs BLUE badge onto Alice's video
  await assertSucceeds(
    realAdminDb.collection("videos").doc("vid_01").update({
      creatorBadge: "BLUE",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Aligned public feed query succeeds; unfiltered query fails
  await assertSucceeds(bobDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("videos").get());

  // Bob can increment likesCount by +1
  await assertSucceeds(
    bobDb.collection("videos").doc("vid_01").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Certificates remain immutable
  await assertFails(aliceDb.collection("certificates").doc("cert_01").delete());
});

test("Moderation: superAdmin can delete any video & comment; video creator can delete comments on own video", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const charlieUid = "charlie_viewer_03";
  const charlieDb = testEnv.authenticatedContext(charlieUid, { email: "charlie@example.com", email_verified: true }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "deividgil65@gmail.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates channel + video vid_01
  await assertSucceeds(
    aliceDb.collection("channels").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Studio Neon",
      handle: "@studioneon",
      bio: "Bio",
      defaultLicense: "MITUBE_ORIGINAL",
      verifiedBadge: "NONE",
      protectedVideosCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("certificates").doc("cert_01"), {
    videoId: "vid_01",
    creatorId: ALICE_UID,
    creatorName: "Studio Neon",
    videoTitle: "Corto Neón Original",
    sha256Seal: VALID_SHA256,
    licenseType: "MITUBE_ORIGINAL",
    originalityScore: 96,
    scanSummary: "Original.",
    downloadLocked: true,
    issuedAt: now,
  });
  batch.set(aliceDb.collection("videos").doc("vid_01"), {
    creatorId: ALICE_UID,
    creatorName: "Studio Neon",
    creatorHandle: "@studioneon",
    creatorBadge: "NONE",
    title: "Corto Neón Original",
    description: "Obra protegida.",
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
    scanSummary: "Original.",
    likesCount: 0,
    viewsCount: 0,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  const commentsCol = bobDb.collection("videos").doc("vid_01").collection("comments");

  // Bob cannot forge a GOLD comment badge
  await assertFails(
    commentsCol.doc("c_forged").set({
      videoId: "vid_01",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "@bob",
      authorBadge: "GOLD",
      text: "Soy falso admin",
      createdAt: now,
    })
  );

  // Bob posts two comments
  await assertSucceeds(
    commentsCol.doc("c_bob_1").set({
      videoId: "vid_01",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "@bob",
      authorBadge: "NONE",
      text: "Primer comentario de Bob",
      createdAt: now,
    })
  );
  await assertSucceeds(
    commentsCol.doc("c_bob_2").set({
      videoId: "vid_01",
      authorId: BOB_UID,
      authorName: "Bob",
      authorHandle: "@bob",
      authorBadge: "NONE",
      text: "Segundo comentario de Bob",
      createdAt: now,
    })
  );

  // Charlie posts a comment
  await assertSucceeds(
    charlieDb.collection("videos").doc("vid_01").collection("comments").doc("c_charlie_1").set({
      videoId: "vid_01",
      authorId: charlieUid,
      authorName: "Charlie",
      authorHandle: "@charlie",
      authorBadge: "NONE",
      text: "Comentario de Charlie",
      createdAt: now,
    })
  );

  // Charlie cannot delete Bob's comment or Alice's video
  await assertFails(charlieDb.collection("videos").doc("vid_01").collection("comments").doc("c_bob_1").delete());
  await assertFails(charlieDb.collection("videos").doc("vid_01").delete());

  // Video creator (Alice) CAN delete Bob's comment on her own video
  await assertSucceeds(
    aliceDb.collection("videos").doc("vid_01").collection("comments").doc("c_bob_1").delete()
  );

  // Comment author (Bob) CAN delete his own remaining comment
  await assertSucceeds(commentsCol.doc("c_bob_2").delete());

  // SuperAdmin (deividgil65@gmail.com) CAN delete Charlie's comment AND Alice's video
  await assertSucceeds(
    realAdminDb.collection("videos").doc("vid_01").collection("comments").doc("c_charlie_1").delete()
  );
  await assertSucceeds(realAdminDb.collection("videos").doc("vid_01").delete());
});
