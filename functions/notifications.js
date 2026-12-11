const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

const CHANNEL_BY_TYPE = {
  account: "grandsoniq_account_security",
  security: "grandsoniq_account_security",
  new_song: "grandsoniq_music_releases",
  new_album: "grandsoniq_music_releases",
  premium: "grandsoniq_premium",
  system: "grandsoniq_system"
};

function isUserSubscribedToType(settingsDoc, type, critical = false) {
  if (critical && type === "security") return true;
  const s = settingsDoc || {};
  switch (type) {
    case "account":
    case "security":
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
        createdAt: FieldValue.serverTimestamp()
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
    : (userData.notificationSettings || {});
  const type = String(payload.type || "system").toLowerCase();
  if (!isUserSubscribedToType(settingsData, type, critical)) {
    return { sent: 0, reason: "muted_by_user_preference" };
  }

  const deviceTokens = devicesSnap.docs
    .map((d) => String(d.data()?.fcm_token || d.data()?.fcmToken || "").trim())
    .filter(Boolean);
  const legacyTokens = Array.isArray(userData.fcmTokens)
    ? userData.fcmTokens.map((t) => String(t || "").trim()).filter(Boolean)
    : [];
  const tokens = [...new Set([...deviceTokens, ...legacyTokens])];
  if (tokens.length === 0) return { sent: 0, reason: "no_tokens" };

  if (dedupKey) {
    const allowed = await claimNotificationDedup(db, `${uid}_${dedupKey}`);
    if (!allowed) return { sent: 0, reason: "duplicate" };
  }

  const channelId = CHANNEL_BY_TYPE[type] || CHANNEL_BY_TYPE.system;
  const notificationId = dedupKey || `${type}_${uid}_${Date.now()}`;
  const data = {
    notificationId: String(notificationId),
    type,
    title: String(payload.title || "GrandSoniq"),
    body: String(payload.body || ""),
    songId: String(payload.songId || ""),
    albumId: String(payload.albumId || ""),
    artistId: String(payload.artistId || ""),
    playlistId: String(payload.playlistId || ""),
    targetRoute: String(payload.targetRoute || ""),
    critical: critical ? "true" : "false"
  };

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
      await userRef.update({
        fcmTokens: FieldValue.arrayRemove(...invalidTokens)
      });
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
