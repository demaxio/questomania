const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_kvestomania";
const BOB_UID = "bob_kvestomania";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validStoryPayload(userId, ts) {
  return {
    userId,
    title: "Тени у Стеклянного Вокзала",
    author: "Алиса В.",
    synopsis: "Мистическая детективная новелла.",
    coverKey: "builtin:bg_station",
    startSceneId: "scene_1",
    sceneCount: 1,
    characterCount: 1,
    hudConfig: {
      showStatsBar: true,
      showHealthBar: true,
      showCharacterNames: true,
      showSceneCounter: true,
      typewriterSpeed: 28,
      dialogueBoxOpacity: 0.9,
    },
    stats: [
      { id: "health", name: "Здоровье", initialValue: 100, minValue: 0, maxValue: 100, colorHex: "#E07A70", displayAsBar: true },
    ],
    characters: [
      { id: "alisa", name: "Алиса", accentColorHex: "#F4B860", portraitKey: "builtin:char_alisa" },
    ],
    backgrounds: [
      { id: "bg_station", name: "Вокзал", assetKey: "builtin:bg_station", assetKind: "BACKGROUND" },
    ],
    audioTracks: [
      { id: "audio_rain", name: "Дождь", assetKey: "builtin:audio_station", assetKind: "AUDIO" },
    ],
    scenes: [
      {
        id: "scene_1",
        title: "Платформа",
        speakerId: "alisa",
        text: "Поезд прибывает ровно в полночь.",
        backgroundId: "bg_station",
        backgroundAnim: "KEN_BURNS",
        musicId: "audio_rain",
        charactersOnStage: [
          { characterId: "alisa", position: "CENTER", animation: "RISE", activeSpeaker: true },
        ],
        choices: [],
        nextSceneId: "",
        entryStatEffects: {},
      },
    ],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSavePayload(userId, storyId, ts) {
  return {
    userId,
    storyId,
    storyTitle: "Тени у Стеклянного Вокзала",
    slotLabel: "Слот 1",
    sceneId: "scene_1",
    sceneTitle: "Платформа",
    scenePreview: "Поезд прибывает ровно в полночь.",
    statValues: { health: 100, trust: 20 },
    visitedSceneIds: ["scene_1"],
    autoSave: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write stories or saves", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).collection("stories").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("stories").doc("story_1").set(validStoryPayload(ALICE_UID, ts))
  );
  await assertFails(db.collection("users").doc(ALICE_UID).collection("saves").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("saves").doc("save_1").set(validSavePayload(ALICE_UID, "story_1", ts))
  );
});

test("Owner can list empty collections, create, partially update, and delete stories", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const storiesRef = aliceDb.collection("users").doc(ALICE_UID).collection("stories");

  // Empty list query succeeds
  await assertSucceeds(storiesRef.get());

  // Create without @DocumentId id field succeeds
  await assertSucceeds(storiesRef.doc("story_1").set(validStoryPayload(ALICE_UID, ts)));

  // Partial update preserving createdAt and userId succeeds
  await assertSucceeds(
    storiesRef.doc("story_1").update({
      title: "Тени у Стеклянного Вокзала (изд. 2)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    storiesRef.doc("story_2").set({
      ...validStoryPayload(ALICE_UID, ts),
      id: "story_2",
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    storiesRef.doc("story_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    storiesRef.doc("story_3").set(validStoryPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Delete succeeds
  await assertSucceeds(storiesRef.doc("story_1").delete());
});

test("Owner can create, update, list, and delete cloud saves", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const savesRef = aliceDb.collection("users").doc(ALICE_UID).collection("saves");

  await assertSucceeds(savesRef.get());
  await assertSucceeds(savesRef.doc("save_auto_story_1").set(validSavePayload(ALICE_UID, "story_1", ts)));

  await assertSucceeds(
    savesRef.doc("save_auto_story_1").update({
      sceneId: "scene_2",
      sceneTitle: "Обсерватория",
      scenePreview: "Маркус закрыл книгу.",
      statValues: { health: 85, trust: 35 },
      visitedSceneIds: ["scene_1", "scene_2"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject changing immutable storyId
  await assertFails(
    savesRef.doc("save_auto_story_1").update({
      storyId: "story_other",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid storyId regex
  await assertFails(
    savesRef.doc("save_bad").set(validSavePayload(ALICE_UID, "bad/id", ts))
  );

  await assertSucceeds(savesRef.doc("save_auto_story_1").delete());
});

test("Cross-user isolation blocks reading or mutating another user's stories and saves", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("stories").doc("bob_story").set(validStoryPayload(BOB_UID, ts));
    await ctx.firestore().collection("users").doc(BOB_UID).collection("saves").doc("bob_save").set(validSavePayload(BOB_UID, "bob_story", ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("stories").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("stories").doc("bob_story").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("stories").doc("bob_story").update({ title: "Hijack" }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("saves").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("saves").doc("bob_save").delete());
});

test("Owner cannot spoof another userId inside document payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("stories").doc("spoof_1").set(validStoryPayload(BOB_UID, ts))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("saves").doc("spoof_save").set(validSavePayload(BOB_UID, "s1", ts))
  );
});
