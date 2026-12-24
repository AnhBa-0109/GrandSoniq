/**
 * Kiểm thử tích hợp Firestore Security Rules & Cloud Functions trên Firebase Emulator
 * Chạy qua:
 *   firebase emulators:exec --only auth,firestore,functions "node functions/test-rbac-emulator.js"
 */
const assert = require("node:assert/strict");
const admin = require("firebase-admin");

const PROJECT_ID = "grandsoniq";
const AUTH_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST || "127.0.0.1:9099";
const FIRESTORE_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8080";
const FUNCTIONS_HOST = process.env.FUNCTIONS_EMULATOR_HOST || "127.0.0.1:5001";

process.env.FIREBASE_AUTH_EMULATOR_HOST = AUTH_HOST;
process.env.FIRESTORE_EMULATOR_HOST = FIRESTORE_HOST;

admin.initializeApp({ projectId: PROJECT_ID });
const db = admin.firestore();
const auth = admin.auth();

const FIRESTORE_BASE = `http://${FIRESTORE_HOST}/v1/projects/${PROJECT_ID}/databases/(default)/documents`;
const FUNCTIONS_BASE = `http://${FUNCTIONS_HOST}/${PROJECT_ID}/us-central1`;

function toFirestoreValue(v) {
  if (v === null || v === undefined) return { nullValue: null };
  if (typeof v === "boolean") return { booleanValue: v };
  if (typeof v === "number") {
    return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  }
  if (typeof v === "string") return { stringValue: v };
  if (Array.isArray(v)) {
    return { arrayValue: { values: v.map(toFirestoreValue) } };
  }
  if (typeof v === "object") {
    const fields = {};
    for (const [k, val] of Object.entries(v)) {
      fields[k] = toFirestoreValue(val);
    }
    return { mapValue: { fields } };
  }
  return { stringValue: String(v) };
}

function toFirestoreDoc(obj) {
  const fields = {};
  for (const [k, val] of Object.entries(obj)) {
    fields[k] = toFirestoreValue(val);
  }
  return { fields };
}

async function clearEmulators() {
  await fetch(`http://${FIRESTORE_HOST}/emulator/v1/projects/${PROJECT_ID}/databases/(default)/documents`, {
    method: "DELETE"
  });
  await fetch(`http://${AUTH_HOST}/emulator/v1/projects/${PROJECT_ID}/accounts`, {
    method: "DELETE"
  });
}

async function createAuthToken(uid, email, claims = {}) {
  try {
    await auth.createUser({ uid, email, emailVerified: true });
  } catch (e) {
    if (e?.code !== "auth/uid-already-exists") throw e;
  }
  if (Object.keys(claims).length > 0) {
    await auth.setCustomUserClaims(uid, claims);
  }
  const customToken = await auth.createCustomToken(uid, claims);
  const res = await fetch(
    `http://${AUTH_HOST}/identitytoolkit.googleapis.com/v1/accounts:signInWithCustomToken?key=fake-api-key`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token: customToken, returnSecureToken: true })
    }
  );
  const json = await res.json();
  if (!res.ok || !json.idToken) {
    throw new Error(`Không lấy được idToken cho ${uid}: ${JSON.stringify(json)}`);
  }
  return json.idToken;
}

async function fsRequest(method, path, idToken, body = null, query = "") {
  const url = `${FIRESTORE_BASE}/${path}${query ? `?${query}` : ""}`;
  const res = await fetch(url, {
    method,
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json"
    },
    body: body ? JSON.stringify(body) : undefined
  });
  const text = await res.text();
  return { status: res.status, ok: res.ok, body: text ? JSON.parse(text) : null };
}

async function callFunction(name, idToken, data = {}) {
  const res = await fetch(`${FUNCTIONS_BASE}/${name}`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${idToken}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({ data })
  });
  const json = await res.json().catch(() => ({}));
  return { status: res.status, ok: res.ok, json };
}

async function seedData() {
  const batch = db.batch();
  batch.set(db.collection("users").doc("uid_normal"), {
    uid: "uid_normal",
    email: "normal@grandsoniq.test",
    listening_tier: "free",
    account_status: "active",
    adminRoles: []
  });
  batch.set(db.collection("users").doc("uid_artist"), {
    uid: "uid_artist",
    email: "artist@grandsoniq.test",
    listening_tier: "free",
    account_status: "active",
    adminRoles: ["artist"],
    managedArtistIds: ["art_1"]
  });
  batch.set(db.collection("users").doc("uid_editor"), {
    uid: "uid_editor",
    email: "editor@grandsoniq.test",
    listening_tier: "free",
    account_status: "active",
    adminRoles: ["editor"]
  });
  batch.set(db.collection("users").doc("uid_admin"), {
    uid: "uid_admin",
    email: "admin@grandsoniq.test",
    listening_tier: "premium",
    account_status: "active",
    adminRoles: ["admin"]
  });
  batch.set(db.collection("users").doc("uid_locked_artist"), {
    uid: "uid_locked_artist",
    email: "locked@grandsoniq.test",
    listening_tier: "free",
    account_status: "locked",
    adminRoles: ["artist"],
    managedArtistIds: ["art_1"]
  });

  batch.set(db.collection("user_roles").doc("uid_artist__artist"), {
    user_id: "uid_artist",
    role_code: "artist",
    is_active: true
  });
  batch.set(db.collection("user_roles").doc("uid_editor__editor"), {
    user_id: "uid_editor",
    role_code: "editor",
    is_active: true
  });
  batch.set(db.collection("user_roles").doc("uid_admin__admin"), {
    user_id: "uid_admin",
    role_code: "admin",
    is_active: true
  });
  batch.set(db.collection("user_roles").doc("uid_locked_artist__artist"), {
    user_id: "uid_locked_artist",
    role_code: "artist",
    is_active: true
  });

  batch.set(db.collection("artists").doc("art_1"), {
    id: "art_1",
    name: "Artist One",
    owner_uid: "uid_artist",
    bio: "Initial bio"
  });
  batch.set(db.collection("artists").doc("art_other"), {
    id: "art_other",
    name: "Other Artist",
    owner_uid: "uid_other",
    bio: "Other bio"
  });

  batch.set(db.collection("songs").doc("song_art1_pending"), {
    id: "song_art1_pending",
    title: "Artist 1 Pending Song",
    artist_id: "art_1",
    submitted_by_uid: "uid_artist",
    moderation_status: "pending",
    play_count: 0
  });
  batch.set(db.collection("songs").doc("song_other_pending"), {
    id: "song_other_pending",
    title: "Other Pending Song",
    artist_id: "art_other",
    submitted_by_uid: "uid_other",
    moderation_status: "pending",
    play_count: 5
  });
  batch.set(db.collection("songs").doc("song_violating"), {
    id: "song_violating",
    title: "Violating Song",
    artist_id: "art_other",
    submitted_by_uid: "uid_other",
    moderation_status: "approved",
    play_count: 10
  });

  batch.set(db.collection("feedback_reports").doc("rep_1"), {
    id: "rep_1",
    reporter_uid: "uid_normal",
    status: "open",
    message: "Broken track"
  });

  batch.set(db.collection("audit_logs").doc("log_seed"), {
    id: "log_seed",
    actor_uid: "uid_admin",
    action: "SEED",
    target_type: "system",
    target_id: "init"
  });

  await batch.commit();
}

const results = [];
async function test(name, fn) {
  try {
    await fn();
    results.push({ name, ok: true });
    console.log(`PASS: ${name}`);
  } catch (err) {
    results.push({ name, ok: false, err });
    console.error(`FAIL: ${name}\n`, err);
  }
}

async function main() {
  await clearEmulators();
  await seedData();

  const tokens = {
    normal: await createAuthToken("uid_normal", "normal@grandsoniq.test"),
    artist: await createAuthToken("uid_artist", "artist@grandsoniq.test", { roles: ["artist"], adminRoles: ["artist"], managedArtistIds: ["art_1"] }),
    editor: await createAuthToken("uid_editor", "editor@grandsoniq.test", { roles: ["editor"], adminRoles: ["editor"] }),
    admin: await createAuthToken("uid_admin", "admin@grandsoniq.test", { roles: ["admin"], adminRoles: ["admin"] }),
    lockedArtist: await createAuthToken("uid_locked_artist", "locked@grandsoniq.test", { roles: ["artist"], accountStatus: "locked" })
  };

  // ========================
  // 1. FIRESTORE RULES TESTS
  // ========================
  await test("Rules: normal user cannot escalate adminRoles on own user doc", async () => {
    const res = await fsRequest(
      "PATCH",
      "users/uid_normal",
      tokens.normal,
      toFirestoreDoc({ adminRoles: ["admin"] }),
      "updateMask.fieldPaths=adminRoles"
    );
    assert.equal(res.status, 403);
  });

  await test("Rules: editor cannot grant admin role in user_roles and cannot edit tier_policies", async () => {
    const roleRes = await fsRequest(
      "POST",
      "user_roles",
      tokens.editor,
      toFirestoreDoc({ uid: "uid_editor", role_code: "admin", is_active: true }),
      "documentId=uid_editor__admin"
    );
    assert.equal(roleRes.status, 403);

    const tierRes = await fsRequest(
      "PATCH",
      "tier_policies/free",
      tokens.editor,
      toFirestoreDoc({ daily_skip_limit: 9 }),
      "updateMask.fieldPaths=daily_skip_limit"
    );
    assert.equal(tierRes.status, 403, JSON.stringify(tierRes.body));
  });

  await test("Rules: artist and editor cannot read audit_logs; admin can read but cannot update/delete", async () => {
    const artistRead = await fsRequest("GET", "audit_logs/log_seed", tokens.artist);
    assert.equal(artistRead.status, 403);

    const editorRead = await fsRequest("GET", "audit_logs/log_seed", tokens.editor);
    assert.equal(editorRead.status, 403);

    const adminRead = await fsRequest("GET", "audit_logs/log_seed", tokens.admin);
    assert.equal(adminRead.status, 200);

    const adminUpdate = await fsRequest(
      "PATCH",
      "audit_logs/log_seed",
      tokens.admin,
      toFirestoreDoc({ action: "TAMPERED" }),
      "updateMask.fieldPaths=action"
    );
    assert.equal(adminUpdate.status, 403);

    const adminDelete = await fsRequest("DELETE", "audit_logs/log_seed", tokens.admin);
    assert.equal(adminDelete.status, 403);
  });

  await test("Rules: rejects any client write containing camelCase fields", async () => {
    const camelUserUpdate = await fsRequest(
      "PATCH",
      "users/uid_normal",
      tokens.normal,
      toFirestoreDoc({ displayName: "Camel Hack" }),
      "updateMask.fieldPaths=displayName"
    );
    assert.equal(camelUserUpdate.status, 403);

    const camelBannerCreate = await fsRequest(
      "POST",
      "home_banners",
      tokens.editor,
      toFirestoreDoc({ id: "banner_camel", title: "Camel", isActive: true }),
      "documentId=banner_camel"
    );
    assert.equal(camelBannerCreate.status, 403);
  });

  await test("Rules: artist can update name/bio/avatar/cover on own artist profile, blocked on is_verified/owner_uid & other artist", async () => {
    const ownOk = await fsRequest(
      "PATCH",
      "artists/art_1",
      tokens.artist,
      toFirestoreDoc({
        name: "Artist One",
        name_lowercase: "artist one",
        bio: "Updated bio via rules",
        avatar_url: "https://cdn.test/a.jpg"
      }),
      "updateMask.fieldPaths=name&updateMask.fieldPaths=name_lowercase&updateMask.fieldPaths=bio&updateMask.fieldPaths=avatar_url"
    );
    assert.equal(ownOk.status, 200, JSON.stringify(ownOk.body));

    const verifiedTamper = await fsRequest(
      "PATCH",
      "artists/art_1",
      tokens.artist,
      toFirestoreDoc({ is_verified: true }),
      "updateMask.fieldPaths=is_verified"
    );
    assert.equal(verifiedTamper.status, 403);

    const ownerTamper = await fsRequest(
      "PATCH",
      "artists/art_1",
      tokens.artist,
      toFirestoreDoc({ owner_uid: "uid_other" }),
      "updateMask.fieldPaths=owner_uid"
    );
    assert.equal(ownerTamper.status, 403);

    const otherFail = await fsRequest(
      "PATCH",
      "artists/art_other",
      tokens.artist,
      toFirestoreDoc({ bio: "Hijack" }),
      "updateMask.fieldPaths=bio"
    );
    assert.equal(otherFail.status, 403);

    const lockedFail = await fsRequest(
      "PATCH",
      "artists/art_1",
      tokens.lockedArtist,
      toFirestoreDoc({ bio: "Locked update" }),
      "updateMask.fieldPaths=bio"
    );
    assert.equal(lockedFail.status, 403);
  });

  await test("Rules: artist can create pending song for own artist, blocked from approved/other artist/play_count tamper", async () => {
    const createOk = await fsRequest(
      "POST",
      "songs",
      tokens.artist,
      toFirestoreDoc({
        id: "song_art1_rules_ok",
        title: "New Track",
        artist_id: "art_1",
        submitted_by_uid: "uid_artist",
        moderation_status: "pending",
        play_count: 0
      }),
      "documentId=song_art1_rules_ok"
    );
    assert.equal(createOk.status, 200, JSON.stringify(createOk.body));

    const createApprovedFail = await fsRequest(
      "POST",
      "songs",
      tokens.artist,
      toFirestoreDoc({
        id: "song_art1_rules_bad",
        title: "Sneaky Approved",
        artist_id: "art_1",
        submitted_by_uid: "uid_artist",
        moderation_status: "approved",
        play_count: 0
      }),
      "documentId=song_art1_rules_bad"
    );
    assert.equal(createApprovedFail.status, 403);

    const playTamper = await fsRequest(
      "PATCH",
      "songs/song_art1_pending",
      tokens.artist,
      toFirestoreDoc({ play_count: 999999 }),
      "updateMask.fieldPaths=play_count"
    );
    assert.equal(playTamper.status, 403);

    const playPlusOne = await fsRequest(
      "PATCH",
      "songs/song_violating",
      tokens.normal,
      toFirestoreDoc({ play_count: 11 }),
      "updateMask.fieldPaths=play_count"
    );
    assert.equal(playPlusOne.status, 200, JSON.stringify(playPlusOne.body));
  });

  await test("Rules: artist full submit flow (song + song_artists + song_audio_tiers + album + audit_log)", async () => {
    const songRes = await fsRequest(
      "POST",
      "songs",
      tokens.artist,
      toFirestoreDoc({
        id: "song_art1_full_ok",
        title: "Full Flow Track",
        title_lowercase: "full flow track",
        artist_id: "art_1",
        artist_ids: ["art_1"],
        artist_name: "Artist One",
        genre_id: "vpop",
        album_id: null,
        track_number: 0,
        publisher_id: "",
        cover_url: null,
        short_video_url: null,
        duration_ms: 210000,
        play_count: 0,
        lyrics: "[00:01.00]Hello",
        is_premium: false,
        moderation_status: "pending",
        submitted_by_uid: "uid_artist",
        reviewed_by: null,
        reviewed_at: null,
        review_note: null
      }),
      "documentId=song_art1_full_ok"
    );
    assert.equal(songRes.status, 200, JSON.stringify(songRes.body));

    const creditRes = await fsRequest(
      "POST",
      "song_artists",
      tokens.artist,
      toFirestoreDoc({
        song_id: "song_art1_full_ok",
        artist_id: "art_1",
        role: "main",
        position: 1
      }),
      "documentId=song_art1_full_ok__art_1"
    );
    assert.equal(creditRes.status, 200, JSON.stringify(creditRes.body));

    const tierRes = await fsRequest(
      "POST",
      "song_audio_tiers",
      tokens.artist,
      toFirestoreDoc({
        song_id: "song_art1_full_ok",
        normal_url: null,
        high_url: "https://cdn.test/song.mp3",
        lossless_url: "https://cdn.test/song.flac"
      }),
      "documentId=song_art1_full_ok"
    );
    assert.equal(tierRes.status, 200, JSON.stringify(tierRes.body));

    const albumRes = await fsRequest(
      "POST",
      "albums",
      tokens.artist,
      toFirestoreDoc({
        id: "album_art1_full_ok",
        title: "Full Flow Album",
        title_lowercase: "full flow album",
        artist_id: "art_1",
        artist_name: "Artist One",
        publisher_id: "",
        cover_url: null,
        song_ids: ["song_art1_full_ok"],
        moderation_status: "pending",
        submitted_by_uid: "uid_artist",
        reviewed_by: null,
        reviewed_at: null,
        review_note: null
      }),
      "documentId=album_art1_full_ok"
    );
    assert.equal(albumRes.status, 200, JSON.stringify(albumRes.body));

    const auditRes = await fsRequest(
      "POST",
      "audit_logs",
      tokens.artist,
      toFirestoreDoc({
        id: "log_art1_full_ok",
        actor_uid: "uid_artist",
        actor_email: "artist@test.local",
        actor_roles: ["artist"],
        action: "SUBMIT_ARTIST_SONG",
        target_type: "song",
        target_id: "song_art1_full_ok",
        summary: "Đăng bài hát chờ duyệt"
      }),
      "documentId=log_art1_full_ok"
    );
    assert.equal(auditRes.status, 200, JSON.stringify(auditRes.body));

    // Artist MUST be able to run a list query for their own pending/removed submissions
    const listOwnRaw = await fetch(`${FIRESTORE_BASE}:runQuery`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${tokens.artist}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        structuredQuery: {
          from: [{ collectionId: "songs" }],
          where: {
            fieldFilter: {
              field: { fieldPath: "submitted_by_uid" },
              op: "EQUAL",
              value: { stringValue: "uid_artist" }
            }
          }
        }
      })
    });
    const listOwnSongsRes = { status: listOwnRaw.status, body: await listOwnRaw.json() };
    assert.equal(listOwnSongsRes.status, 200, JSON.stringify(listOwnSongsRes.body));
    const returnedIds = (listOwnSongsRes.body || [])
      .map((row) => row.document?.name?.split("/").pop())
      .filter(Boolean);
    assert.ok(returnedIds.includes("song_art1_full_ok"), `Expected song_art1_full_ok in ${returnedIds}`);
    assert.ok(returnedIds.includes("song_art1_pending"), `Expected song_art1_pending in ${returnedIds}`);
  });

  await test("Rules: editor can manage editorial playlists & home_banners directly, artist cannot", async () => {
    const bannerOk = await fsRequest(
      "POST",
      "home_banners",
      tokens.editor,
      toFirestoreDoc({ id: "banner_rules", title: "Top Hits", is_active: true }),
      "documentId=banner_rules"
    );
    assert.equal(bannerOk.status, 200, JSON.stringify(bannerOk.body));

    const artistBannerFail = await fsRequest(
      "POST",
      "home_banners",
      tokens.artist,
      toFirestoreDoc({ id: "banner_fail", title: "Rogue", is_active: true }),
      "documentId=banner_fail"
    );
    assert.equal(artistBannerFail.status, 403);

    const editorialPlOk = await fsRequest(
      "POST",
      "playlists",
      tokens.editor,
      toFirestoreDoc({
        id: "pl_editorial_rules",
        name: "Editorial Picks",
        category: "editorial",
        owner_id: "uid_editor",
        is_public: true
      }),
      "documentId=pl_editorial_rules"
    );
    assert.equal(editorialPlOk.status, 200, JSON.stringify(editorialPlOk.body));
  });

  // ========================
  // 2. CLOUD FUNCTIONS TESTS
  // ========================
  await test("Functions: updateOwnArtistProfile enforces ownership and writes Audit Log", async () => {
    const ownFn = await callFunction("updateOwnArtistProfile", tokens.artist, {
      artistId: "art_1",
      bio: "Fn updated bio",
      avatarUrl: "https://cdn.test/fn-avatar.png"
    });
    assert.equal(ownFn.status, 200, JSON.stringify(ownFn.json));

    const otherFn = await callFunction("updateOwnArtistProfile", tokens.artist, {
      artistId: "art_other",
      bio: "Hack"
    });
    assert.equal(otherFn.status, 403);
  });

  await test("Functions: submitArtistSong forces pending moderation status & artist cannot review", async () => {
    const subRes = await callFunction("submitArtistSong", tokens.artist, {
      artistId: "art_1",
      title: "Cloud Submitted Song",
      audioUrl: "https://cdn.test/song.mp3",
      moderationStatus: "approved"
    });
    assert.equal(subRes.status, 200, JSON.stringify(subRes.json));
    const createdId = subRes.json.result.songId;
    const savedSong = (await db.collection("songs").doc(createdId).get()).data();
    assert.equal(savedSong.moderation_status, "pending");

    const reviewByArtist = await callFunction("reviewCatalogSubmission", tokens.artist, {
      targetType: "song",
      targetId: createdId,
      moderationStatus: "approved"
    });
    assert.equal(reviewByArtist.status, 403);
  });

  await test("Functions: editor manages editorial playlists, banners, moderation, removal, reports, and cannot escalate/config tiers", async () => {
    const plRes = await callFunction("upsertEditorialPlaylist", tokens.editor, {
      name: "Weekly Highlights",
      description: "Curated by editor",
      songIds: ["song_violating"]
    });
    assert.equal(plRes.status, 200, JSON.stringify(plRes.json));

    const bannerRes = await callFunction("upsertHomeBanner", tokens.editor, {
      title: "New Banner",
      subtitle: "Fresh Hits",
      targetType: "playlist",
      targetId: plRes.json.result.playlistId
    });
    assert.equal(bannerRes.status, 200, JSON.stringify(bannerRes.json));

    const approveRes = await callFunction("reviewCatalogSubmission", tokens.editor, {
      targetType: "song",
      targetId: "song_other_pending",
      moderationStatus: "approved",
      reviewNote: "Looks clean"
    });
    assert.equal(approveRes.status, 200, JSON.stringify(approveRes.json));

    const removeRes = await callFunction("removeViolatingContent", tokens.editor, {
      targetType: "song",
      targetId: "song_violating",
      reason: "Copyright violation"
    });
    assert.equal(removeRes.status, 200, JSON.stringify(removeRes.json));

    const reportRes = await callFunction("handleFeedbackReport", tokens.editor, {
      reportId: "rep_1",
      status: "resolved",
      resolutionNote: "Fixed track URL"
    });
    assert.equal(reportRes.status, 200, JSON.stringify(reportRes.json));

    const escalateRes = await callFunction("setAccountRoleAndTier", tokens.editor, {
      targetUid: "uid_editor",
      roles: ["admin"]
    });
    assert.equal(escalateRes.status, 403);

    const tierRes = await callFunction("updateTierQuotaConfig", tokens.editor, {
      freeDailySkipLimit: 9
    });
    assert.equal(tierRes.status, 403);
  });

  await test("Functions: admin manages roles, account lock, tier quotas & generates Audit Logs", async () => {
    const roleRes = await callFunction("setAccountRoleAndTier", tokens.admin, {
      targetUid: "uid_normal",
      roles: ["editor"],
      accountStatus: "active"
    });
    assert.equal(roleRes.status, 200, JSON.stringify(roleRes.json));
    const updatedUser = (await db.collection("users").doc("uid_normal").get()).data();
    assert.deepEqual(updatedUser.admin_roles, ["editor"]);

    const lockRes = await callFunction("setAccountRoleAndTier", tokens.admin, {
      targetUid: "uid_normal",
      accountStatus: "locked",
      lockReason: "Test violation lock"
    });
    assert.equal(lockRes.status, 200, JSON.stringify(lockRes.json));

    const tierRes = await callFunction("updateTierQuotaConfig", tokens.admin, {
      freeDailySkipLimit: 8,
      freeDailyAiPlaylistLimit: 3,
      premiumDailyAiPlaylistLimit: 60
    });
    assert.equal(tierRes.status, 200, JSON.stringify(tierRes.json));

    const logsSnap = await db.collection("audit_logs").get();
    const actions = logsSnap.docs.map((d) => d.data().action);
    assert.ok(actions.includes("UPDATE_OWN_ARTIST_PROFILE"), "Missing UPDATE_OWN_ARTIST_PROFILE audit log");
    assert.ok(actions.includes("SUBMIT_ARTIST_SONG"), "Missing SUBMIT_ARTIST_SONG audit log");
    assert.ok(actions.includes("UPSERT_EDITORIAL_PLAYLIST"), "Missing UPSERT_EDITORIAL_PLAYLIST audit log");
    assert.ok(actions.includes("UPSERT_HOME_BANNER"), "Missing UPSERT_HOME_BANNER audit log");
    assert.ok(actions.includes("REVIEW_SUBMISSION"), "Missing REVIEW_SUBMISSION audit log");
    assert.ok(actions.includes("REMOVE_VIOLATING_CONTENT"), "Missing REMOVE_VIOLATING_CONTENT audit log");
    assert.ok(actions.includes("HANDLE_FEEDBACK_REPORT"), "Missing HANDLE_FEEDBACK_REPORT audit log");
    assert.ok(actions.includes("ASSIGN_REVOKE_ROLES"), "Missing ASSIGN_REVOKE_ROLES audit log");
    assert.ok(actions.includes("LOCK_ACCOUNT"), "Missing LOCK_ACCOUNT audit log");
    assert.ok(actions.includes("UPDATE_TIER_POLICY"), "Missing UPDATE_TIER_POLICY audit log");
  });

  const failed = results.filter((r) => !r.ok);
  console.log(`\nSummary: ${results.length - failed.length}/${results.length} emulator integration tests passed.`);
  if (failed.length > 0) {
    process.exit(1);
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
