const { getMessaging } = require("firebase-admin/messaging");
const { admin, uniqueStrings } = require("./helpers");

const MUSIC_RELEASES_CHANNEL = "grandsoniq_music_releases";
const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token"
]);
const ARRAY_CONTAINS_ANY_LIMIT = 10;

function extractArtistIds(raw = {}) {
  const explicit = uniqueStrings(raw.artistIds);
  if (explicit.length > 0) return explicit;
  return uniqueStrings([raw.artistId]);
}

function extractArtistLabel(raw = {}, fallback = "Nghệ sĩ bạn theo dõi") {
  const names = uniqueStrings(raw.artistNames);
  if (names.length > 0) return names.join(", ");
  const single = String(raw.artistName || "").trim();
  return single || fallback;
}

function extractSongNotificationInput(songId, songData = {}) {
  const cleanId = String(songId || songData.id || "").trim();
  const artistIds = extractArtistIds(songData);
  const title = String(songData.title || "").trim() || "Bài hát mới";
  const artistLabel = extractArtistLabel(songData);
  const dedupKey = `new_song_${cleanId}`;

  return {
    kind: "song",
    targetId: cleanId,
    artistIds,
    dedupKey,
    payload: {
      type: "new_song",
      title: `${artistLabel} vừa phát hành bài hát mới`,
      body: `Nghe ngay "${title}" trên GrandSoniq.`,
      songId: cleanId,
      albumId: String(songData.albumId || "").trim(),
      artistId: artistIds[0] || ""
    }
  };
}

function extractAlbumNotificationInput(albumId, albumData = {}) {
  const cleanId = String(albumId || albumData.id || "").trim();
  const artistIds = extractArtistIds(albumData);
  const title = String(albumData.title || "").trim() || "Album mới";
  const artistLabel = extractArtistLabel(albumData);
  const dedupKey = `new_album_${cleanId}`;

  return {
    kind: "album",
    targetId: cleanId,
    artistIds,
    dedupKey,
    payload: {
      type: "new_album",
      title: `${artistLabel} vừa phát hành album mới`,
      body: `Khám phá album "${title}" ngay hôm nay.`,
      songId: "",
      albumId: cleanId,
      artistId: artistIds[0] || ""
    }
  };
}

async function claimNotificationDedup(db, dedupKey) {
  if (!dedupKey) return true;
  const cleanKey = String(dedupKey).replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 140);
  const logRef = db.collection("notification_logs").doc(cleanKey);
  try {
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(logRef);
      if (snap.exists) {
        throw new Error("DUPLICATE_NOTIFICATION");
      }
      tx.set(logRef, {
        dedupKey: cleanKey,
        createdAt: admin.firestore.FieldValue.serverTimestamp()
      });
    });
    return true;
  } catch (err) {
    if (err && err.message === "DUPLICATE_NOTIFICATION") {
      return false;
    }
    throw err;
  }
}

async function findFollowerRecipients(db, artistIds) {
  const cleanArtists = uniqueStrings(artistIds);
  if (cleanArtists.length === 0) return [];

  const usersById = new Map();
  const fields = ["followingArtistIds", "favoriteArtistIds"];

  for (let i = 0; i < cleanArtists.length; i += ARRAY_CONTAINS_ANY_LIMIT) {
    const chunk = cleanArtists.slice(i, i + ARRAY_CONTAINS_ANY_LIMIT);
    const snapshots = await Promise.all(
      fields.map((field) =>
        db.collection("users").where(field, "array-contains-any", chunk).get()
      )
    );
    for (const snap of snapshots) {
      for (const doc of snap.docs) {
        if (!usersById.has(doc.id)) {
          usersById.set(doc.id, {
            uid: doc.id,
            ref: doc.ref,
            data: doc.data() || {}
          });
        }
      }
    }
  }

  return Array.from(usersById.values());
}

async function deliverToRecipient({
  db,
  messaging = getMessaging(),
  recipient,
  dataMap,
  dedupKey = "",
  dryRun = false
}) {
  const settings = recipient.data.notificationSettings || {};
  if (settings.newReleases === false) {
    return { sent: 0, failed: 0, skippedMuted: 1, skippedNoTokens: 0, skippedDuplicate: 0 };
  }

  const tokens = uniqueStrings(recipient.data.fcmTokens);
  if (tokens.length === 0) {
    return { sent: 0, failed: 0, skippedMuted: 0, skippedNoTokens: 1, skippedDuplicate: 0 };
  }

  if (dryRun) {
    return { sent: tokens.length, failed: 0, skippedMuted: 0, skippedNoTokens: 0, skippedDuplicate: 0 };
  }

  if (dedupKey) {
    const allowed = await claimNotificationDedup(db, `${recipient.uid}_${dedupKey}`);
    if (!allowed) {
      return { sent: 0, failed: 0, skippedMuted: 0, skippedNoTokens: 0, skippedDuplicate: 1 };
    }
  }

  try {
    const response = await messaging.sendEachForMulticast({
      tokens,
      notification: {
        title: dataMap.title,
        body: dataMap.body
      },
      data: dataMap,
      android: {
        priority: "normal",
        notification: {
          channelId: MUSIC_RELEASES_CHANNEL,
          color: "#DFFF73"
        }
      }
    });

    const invalidTokens = [];
    (response.responses || []).forEach((item, index) => {
      const code = item?.error?.code || "";
      if (!item?.success && INVALID_TOKEN_CODES.has(code)) {
        invalidTokens.push(tokens[index]);
      }
    });

    if (invalidTokens.length > 0) {
      await recipient.ref.update({
        fcmTokens: admin.firestore.FieldValue.arrayRemove(...invalidTokens)
      });
    }

    return {
      sent: Number(response.successCount || 0),
      failed: Number(response.failureCount || 0),
      skippedMuted: 0,
      skippedNoTokens: 0,
      skippedDuplicate: 0
    };
  } catch (err) {
    console.warn(`[fcm] Lỗi gửi tới ${recipient.uid}:`, err?.message || "unknown");
    return { sent: 0, failed: tokens.length, skippedMuted: 0, skippedNoTokens: 0, skippedDuplicate: 0 };
  }
}

function buildFcmDataMap(payload = {}, notificationId = "") {
  return {
    notificationId: String(notificationId || `${payload.type || "new_song"}_${Date.now()}`),
    type: String(payload.type || "new_song"),
    title: String(payload.title || "GrandSoniq"),
    body: String(payload.body || ""),
    songId: String(payload.songId || ""),
    albumId: String(payload.albumId || ""),
    artistId: String(payload.artistId || ""),
    playlistId: String(payload.playlistId || ""),
    targetRoute: String(payload.targetRoute || ""),
    critical: "false"
  };
}

async function notifyReleaseToFollowers({
  db,
  messaging = getMessaging(),
  artistIds,
  payload,
  dedupKey,
  dryRun = false
}) {
  const cleanArtists = uniqueStrings(artistIds);
  if (cleanArtists.length === 0) {
    return {
      artistIds: [],
      followersMatched: 0,
      sent: 0,
      failed: 0,
      skippedMuted: 0,
      skippedNoTokens: 0,
      skippedDuplicate: 0,
      dryRun
    };
  }

  const recipients = await findFollowerRecipients(db, cleanArtists);
  let sent = 0;
  let failed = 0;
  let skippedMuted = 0;
  let skippedNoTokens = 0;
  let skippedDuplicate = 0;

  const dataMap = buildFcmDataMap(payload, dedupKey);

  for (const recipient of recipients) {
    const res = await deliverToRecipient({ db, messaging, recipient, dataMap, dedupKey, dryRun });
    sent += res.sent;
    failed += res.failed;
    skippedMuted += res.skippedMuted;
    skippedNoTokens += res.skippedNoTokens;
    skippedDuplicate += res.skippedDuplicate;
  }

  return {
    artistIds: cleanArtists,
    followersMatched: recipients.length,
    sent,
    failed,
    skippedMuted,
    skippedNoTokens,
    skippedDuplicate,
    dryRun
  };
}

async function notifyUserById(
  db,
  uid,
  { songId = "", albumId = "", dryRun = false, skipDedup = true, messaging = getMessaging() } = {}
) {
  const cleanUid = String(uid || "").trim();
  if (!cleanUid) throw new Error("Thiếu uid người nhận.");

  const userRef = db.collection("users").doc(cleanUid);
  const userSnap = await userRef.get();
  if (!userSnap.exists) throw new Error(`Không tìm thấy người dùng: users/${cleanUid}`);

  let input;
  if (albumId) {
    const albSnap = await db.collection("albums").doc(String(albumId).trim()).get();
    if (!albSnap.exists) throw new Error(`Không tìm thấy album: albums/${albumId}`);
    input = extractAlbumNotificationInput(albSnap.id, albSnap.data() || {});
  } else if (songId) {
    const songSnap = await db.collection("songs").doc(String(songId).trim()).get();
    if (!songSnap.exists) throw new Error(`Không tìm thấy bài hát: songs/${songId}`);
    input = extractSongNotificationInput(songSnap.id, songSnap.data() || {});
  } else {
    throw new Error("Cần truyền --album <albumId> hoặc --song <songId> khi gửi test tới --uid.");
  }

  const notificationId = skipDedup ? `${input.dedupKey}_test_${Date.now()}` : input.dedupKey;
  const dataMap = buildFcmDataMap(input.payload, notificationId);
  const recipient = { uid: cleanUid, ref: userRef, data: userSnap.data() || {} };
  const stats = await deliverToRecipient({
    db,
    messaging,
    recipient,
    dataMap,
    dedupKey: skipDedup ? "" : input.dedupKey,
    dryRun: Boolean(dryRun)
  });

  return {
    ...input,
    uid: cleanUid,
    notificationId,
    followersMatched: 1,
    dryRun: Boolean(dryRun),
    ...stats
  };
}

async function notifyNewSongData(db, songId, songData, options = {}) {
  const input = extractSongNotificationInput(songId, songData);
  const stats = await notifyReleaseToFollowers({
    db,
    messaging: options.messaging,
    artistIds: input.artistIds,
    payload: input.payload,
    dedupKey: input.dedupKey,
    dryRun: Boolean(options.dryRun)
  });
  return { ...input, ...stats };
}

async function notifyNewAlbumData(db, albumId, albumData, options = {}) {
  const input = extractAlbumNotificationInput(albumId, albumData);
  const stats = await notifyReleaseToFollowers({
    db,
    messaging: options.messaging,
    artistIds: input.artistIds,
    payload: input.payload,
    dedupKey: input.dedupKey,
    dryRun: Boolean(options.dryRun)
  });
  return { ...input, ...stats };
}

async function notifyNewSongById(db, songId, options = {}) {
  const cleanId = String(songId || "").trim();
  if (!cleanId) throw new Error("Thiếu songId.");
  const snap = await db.collection("songs").doc(cleanId).get();
  if (!snap.exists) throw new Error(`Không tìm thấy bài hát: songs/${cleanId}`);
  return notifyNewSongData(db, cleanId, snap.data() || {}, options);
}

async function notifyNewAlbumById(db, albumId, options = {}) {
  const cleanId = String(albumId || "").trim();
  if (!cleanId) throw new Error("Thiếu albumId.");
  const snap = await db.collection("albums").doc(cleanId).get();
  if (!snap.exists) throw new Error(`Không tìm thấy album: albums/${cleanId}`);
  return notifyNewAlbumData(db, cleanId, snap.data() || {}, options);
}

async function notifyRecentReleases(db, { sinceMinutes = 60, dryRun = false, messaging } = {}) {
  const cutoffMs = Date.now() - Math.max(1, Number(sinceMinutes) || 60) * 60 * 1000;
  const cutoffTs = admin.firestore.Timestamp.fromMillis(cutoffMs);

  const [songSnap, albumSnap] = await Promise.all([
    db.collection("songs").where("createdAt", ">=", cutoffTs).get(),
    db.collection("albums").where("releaseDate", ">=", cutoffTs).get()
  ]);

  const results = [];
  for (const doc of songSnap.docs) {
    results.push(await notifyNewSongData(db, doc.id, doc.data() || {}, { dryRun, messaging }));
  }
  for (const doc of albumSnap.docs) {
    results.push(await notifyNewAlbumData(db, doc.id, doc.data() || {}, { dryRun, messaging }));
  }
  return results;
}

function readHeader(req, name) {
  const headers = req?.headers || {};
  const direct = headers[name] ?? headers[name.toLowerCase()];
  return Array.isArray(direct) ? direct[0] : direct;
}

/**
 * Handler HTTP (tương thích Vercel Serverless / Express) để kích hoạt gửi FCM
 * từ webhook hoặc backend ngoài mà không cần Firebase Blaze Cloud Functions.
 */
async function handleNotifyReleaseHttpRequest(req, res, { db, messaging, secret = process.env.RELEASE_WEBHOOK_SECRET } = {}) {
  const method = String(req?.method || "POST").toUpperCase();
  if (method !== "POST") {
    return res.status(405).json({ error: "Method not allowed" });
  }

  const configuredSecret = String(secret || "").trim();
  if (!configuredSecret) {
    return res.status(500).json({ error: "RELEASE_WEBHOOK_SECRET is not configured" });
  }

  const authHeader = String(readHeader(req, "authorization") || "").trim();
  const customHeader = String(readHeader(req, "x-release-secret") || "").trim();
  const providedSecret = authHeader.startsWith("Bearer ")
    ? authHeader.slice("Bearer ".length).trim()
    : customHeader;

  if (!providedSecret || providedSecret !== configuredSecret) {
    return res.status(401).json({ error: "Unauthorized" });
  }

  try {
    const body = typeof req.body === "string" ? JSON.parse(req.body || "{}") : (req.body || {});
    const dryRun = Boolean(body.dryRun);
    const results = [];

    if (body.songId) {
      results.push(await notifyNewSongById(db, body.songId, { dryRun, messaging }));
    }
    if (body.albumId) {
      results.push(await notifyNewAlbumById(db, body.albumId, { dryRun, messaging }));
    }
    if (!body.songId && !body.albumId) {
      const recent = await notifyRecentReleases(db, {
        sinceMinutes: body.sinceMinutes || 60,
        dryRun,
        messaging
      });
      results.push(...recent);
    }

    return res.status(200).json({ ok: true, results });
  } catch (err) {
    return res.status(400).json({ error: err?.message || "Bad request" });
  }
}

module.exports = {
  MUSIC_RELEASES_CHANNEL,
  extractArtistIds,
  extractArtistLabel,
  extractSongNotificationInput,
  extractAlbumNotificationInput,
  findFollowerRecipients,
  notifyReleaseToFollowers,
  notifyUserById,
  notifyNewSongData,
  notifyNewAlbumData,
  notifyNewSongById,
  notifyNewAlbumById,
  notifyRecentReleases,
  handleNotifyReleaseHttpRequest
};
