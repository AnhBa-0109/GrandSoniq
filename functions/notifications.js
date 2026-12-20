const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

const CHANNEL_BY_TYPE = {
  account: "grandsoniq_account_security",
  security: "grandsoniq_account_security",
  new_song: "grandsoniq_music_releases",
  new_album: "grandsoniq_music_releases",
  premium: "grandsoniq_premium",
  social: "grandsoniq_social",
  system: "grandsoniq_system"
};

function isUserSubscribedToType(settingsDoc, type, critical = false) {
  if (critical && type === "security") return true;
  const s = settingsDoc || {};
  switch (type) {
    case "account":
    case "security":
    case "social":
      return s.notif_account_security !== false && s.accountSecurity !== false;
    case "new_song":
    case "new_album":
      return s.notif_new_releases !== false && s.newReleases !== false;
    case "premium":
      return s.notif_premium_updates !== false && s.premiumUpdates !== false;
    case "system":
    default:
      return s.notif_system_announcements !== false && s.systemAnnouncements !== false;
  }
}

function sanitizeDedupKey(rawKey, fallback = "") {
  const source = String(rawKey || fallback || "").trim();
  return source.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 120);
}

function buildUserNotificationId(uid, dedupKey) {
  return `${uid}__${sanitizeDedupKey(dedupKey, Date.now())}`.slice(0, 240);
}

async function claimNotificationDedup(db, dedupKey) {
  if (!dedupKey) return true;
  const cleanKey = sanitizeDedupKey(dedupKey);
  const logRef = db.collection("notification_logs").doc(cleanKey);
  try {
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(logRef);
      if (snap.exists) {
        throw new Error("DUPLICATE_NOTIFICATION");
      }
      tx.set(logRef, {
        dedup_key: cleanKey,
        created_at: FieldValue.serverTimestamp()
      });
    });
    return true;
  } catch (err) {
    if (err && err.message === "DUPLICATE_NOTIFICATION") {
      return false;
    }
    return true;
  }
}

async function persistUserNotification(db, uid, data, { dedupKey = "", critical = false, source = "cloud_function" } = {}) {
  const cleanDedup = sanitizeDedupKey(dedupKey || data.notificationId || `${data.type}_${Date.now()}`);
  const docId = buildUserNotificationId(uid, cleanDedup);
  const docRef = db.collection("user_notifications").doc(docId);
  try {
    let created = false;
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(docRef);
      if (snap.exists) {
        return;
      }
      created = true;
      tx.set(docRef, {
        id: docId,
        user_id: uid,
        dedup_key: cleanDedup,
        type: data.type,
        title: data.title,
        body: data.body,
        song_id: data.songId || "",
        album_id: data.albumId || "",
        artist_id: data.artistId || "",
        playlist_id: data.playlistId || "",
        target_route: data.targetRoute || "",
        is_critical: Boolean(critical),
        source,
        is_read: false,
        read_at: null,
        created_at: FieldValue.serverTimestamp()
      });
    });
    return { created, docId, dedupKey: cleanDedup };
  } catch (err) {
    console.warn(`[notif] Không thể lưu lịch sử thông báo ${docId}:`, err?.message || "unknown");
    return { created: false, docId, dedupKey: cleanDedup };
  }
}

function normalizeLanguageCode(raw) {
  const clean = String(raw || "").trim().toLowerCase();
  if (clean === "en" || clean.startsWith("en-") || clean.startsWith("en_")) return "en";
  return "vi";
}

function resolveLocalizedPayload(payload, settingsData = {}) {
  const lang = normalizeLanguageCode(settingsData.language_code ?? settingsData.languageCode);
  const type = String(payload.type || "system").toLowerCase();
  if (typeof payload.localize === "function") {
    return payload.localize(lang);
  }
  if (type === "new_song" && (payload.artistName || payload.songTitle)) {
    const artist = payload.artistName || (lang === "en" ? "An artist you follow" : "Nghệ sĩ bạn theo dõi");
    const songTitle = payload.songTitle || (lang === "en" ? "New track" : "Bài hát mới");
    return lang === "en"
      ? { title: `${artist} released a new song`, body: `Listen to "${songTitle}" on GrandSoniq now.` }
      : { title: `${artist} vừa phát hành bài hát mới`, body: `Nghe ngay "${songTitle}" trên GrandSoniq.` };
  }
  if (type === "new_album" && (payload.artistName || payload.albumTitle)) {
    const artist = payload.artistName || (lang === "en" ? "An artist you follow" : "Nghệ sĩ bạn theo dõi");
    const albumTitle = payload.albumTitle || (lang === "en" ? "New album" : "Album mới");
    return lang === "en"
      ? { title: `${artist} released a new album`, body: `Explore the album "${albumTitle}" today.` }
      : { title: `${artist} vừa phát hành album mới`, body: `Khám phá album "${albumTitle}" ngay hôm nay.` };
  }
  return {
    title: String(payload.title || "GrandSoniq"),
    body: String(payload.body || "")
  };
}

async function sendPushToUser(uid, payload, { dedupKey = "", critical = false } = {}) {
  const db = getFirestore();
  if (!uid) return { sent: 0, reason: "missing_uid" };

  const userRef = db.collection("users").doc(uid);
  const [userSnap, settingsSnap, devicesSnap] = await Promise.all([
    userRef.get(),
    db.collection("user_settings").doc(uid).get(),
    db.collection("user_devices").where("user_id", "==", uid).get()
  ]);
  if (!userSnap.exists) return { sent: 0, reason: "user_not_found" };

  const userData = userSnap.data() || {};
  const settingsData = settingsSnap.exists
    ? (settingsSnap.data() || {})
    : (userData.notification_settings || userData.notificationSettings || {});
  const type = String(payload.type || "system").toLowerCase();
  if (!isUserSubscribedToType(settingsData, type, critical)) {
    return { sent: 0, reason: "muted_by_user_preference" };
  }

  if (dedupKey) {
    const allowed = await claimNotificationDedup(db, `${uid}_${dedupKey}`);
    if (!allowed) return { sent: 0, reason: "duplicate" };
  }

  const localized = resolveLocalizedPayload(payload, settingsData);
  const channelId = CHANNEL_BY_TYPE[type] || CHANNEL_BY_TYPE.system;
  const notificationId = sanitizeDedupKey(dedupKey || `${type}_${Date.now()}`);
  const data = {
    notificationId: String(notificationId),
    type,
    title: String(localized.title || "GrandSoniq"),
    body: String(localized.body || ""),
    songId: String(payload.songId || ""),
    albumId: String(payload.albumId || ""),
    artistId: String(payload.artistId || ""),
    playlistId: String(payload.playlistId || ""),
    targetRoute: String(payload.targetRoute || ""),
    critical: critical ? "true" : "false"
  };

  const persisted = await persistUserNotification(db, uid, data, {
    dedupKey: notificationId,
    critical,
    source: "cloud_function"
  });

  const deviceTokens = devicesSnap.docs
    .map((d) => String(d.data()?.fcm_token || d.data()?.fcmToken || "").trim())
    .filter(Boolean);
  const rawLegacyList = Array.isArray(userData.fcm_tokens)
    ? userData.fcm_tokens
    : (Array.isArray(userData.fcmTokens) ? userData.fcmTokens : []);
  const legacyTokens = rawLegacyList.map((t) => String(t || "").trim()).filter(Boolean);
  const tokens = [...new Set([...deviceTokens, ...legacyTokens])];
  if (tokens.length === 0) {
    return { sent: 0, savedHistory: persisted.created, reason: "no_tokens" };
  }

  try {
    const messaging = getMessaging();
    const res = await messaging.sendEachForMulticast({
      tokens,
      notification: {
        title: data.title,
        body: data.body
      },
      data,
      android: {
        priority: type === "security" || type === "account" || type === "premium" ? "high" : "normal",
        notification: {
          channelId,
          color: "#DFFF73"
        }
      }
    });

    const invalidTokens = [];
    res.responses.forEach((item, idx) => {
      const code = item.error?.code || "";
      if (
        !item.success &&
        (code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token")
      ) {
        invalidTokens.push(tokens[idx]);
      }
    });
    if (invalidTokens.length > 0) {
      const tokenClean = {};
      if (Array.isArray(userData.fcm_tokens)) tokenClean.fcm_tokens = FieldValue.arrayRemove(...invalidTokens);
      if (Array.isArray(userData.fcmTokens)) tokenClean.fcmTokens = FieldValue.arrayRemove(...invalidTokens);
      if (Object.keys(tokenClean).length > 0) {
        await userRef.update(tokenClean);
      }
    }
    return { sent: res.successCount, failed: res.failureCount };
  } catch (err) {
    console.warn(`[fcm] Lỗi gửi thông báo tới ${uid}:`, err?.message || "unknown");
    return { sent: 0, reason: "send_failed" };
  }
}

module.exports = {
  sendPushToUser,
  isUserSubscribedToType
};
