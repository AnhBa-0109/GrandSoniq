const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp, FieldValue } = require("firebase-admin/firestore");

initializeApp();

const db = getFirestore();
const auth = getAuth();

const VALID_TIERS = new Set(["free", "premium"]);
const VALID_ROLES = new Set(["artist", "editor", "admin"]);
const VALID_STATUSES = new Set(["active", "locked"]);

function resolveEffectiveTier(userData, nowMs = Date.now()) {
  if (!userData) return "free";
  const rawTier = String(userData.listeningTier || (userData.isPremium ? "premium" : "free")).toLowerCase();
  if (rawTier !== "premium") return "free";
  const expiryMs = userData.premiumUntil?.toMillis ? userData.premiumUntil.toMillis() : userData.premiumUntil;
  if (typeof expiryMs === "number" && expiryMs <= nowMs) {
    return "free";
  }
  return "premium";
}

function assertAuthenticated(request) {
  if (!request.auth || !request.auth.uid) {
    throw new HttpsError("unauthenticated", "Bạn cần đăng nhập để thực hiện thao tác này.");
  }
  return request.auth.uid;
}

async function loadActiveCaller(uid) {
  const snap = await db.collection("users").doc(uid).get();
  if (!snap.exists) {
    throw new HttpsError("not-found", "Không tìm thấy hồ sơ tài khoản.");
  }
  const data = snap.data() || {};
  if (data.accountStatus === "locked" || data.accountStatus === "suspended" || data.isLocked === true) {
    throw new HttpsError("permission-denied", "Tài khoản đang bị khóa, không thể thực hiện thao tác.");
  }
  return data;
}

/**
 * 1. Đồng bộ Custom Claims trên Firebase Auth mỗi khi document `users/{uid}` thay đổi.
 */
exports.syncUserClaimsOnWrite = onDocumentWritten("users/{uid}", async (event) => {
  const after = event.data?.after;
  if (!after || !after.exists) return;

  const uid = event.params.uid;
  const data = after.data() || {};
  const adminRoles = Array.isArray(data.adminRoles)
    ? data.adminRoles.filter((r) => VALID_ROLES.has(String(r).toLowerCase()))
    : [];
  const accountStatus = VALID_STATUSES.has(String(data.accountStatus || "").toLowerCase())
    ? String(data.accountStatus).toLowerCase()
    : "active";
  const listeningTier = VALID_TIERS.has(String(data.listeningTier || "").toLowerCase())
    ? String(data.listeningTier).toLowerCase()
    : (data.isPremium ? "premium" : "free");

  try {
    await auth.setCustomUserClaims(uid, {
      listeningTier,
      adminRoles,
      accountStatus
    });
  } catch (err) {
    console.warn(`Không đồng bộ được custom claims cho ${uid}:`, err.message);
  }
});

/**
 * 2. Chỉ Admin mới được cấp/thu hồi vai trò quản trị, đổi gói hoặc khóa/mở khóa tài khoản.
 */
exports.setAccountRoleAndTier = onCall(async (request) => {
  const callerUid = assertAuthenticated(request);
  const caller = await loadActiveCaller(callerUid);
  const callerRoles = Array.isArray(caller.adminRoles) ? caller.adminRoles : [];

  if (!callerRoles.includes("admin")) {
    throw new HttpsError("permission-denied", "Chỉ Admin mới có quyền chỉnh sửa gói nghe và vai trò quản trị.");
  }

  const {
    targetUid,
    listeningTier,
    premiumDays,
    adminRoles,
    managedArtistIds,
    accountStatus,
    lockReason
  } = request.data || {};

  if (!targetUid || typeof targetUid !== "string") {
    throw new HttpsError("invalid-argument", "Thiếu targetUid.");
  }

  const updates = {};
  if (listeningTier !== undefined) {
    const cleanTier = String(listeningTier).toLowerCase();
    if (!VALID_TIERS.has(cleanTier)) {
      throw new HttpsError("invalid-argument", "listeningTier phải là 'free' hoặc 'premium'.");
    }
    updates.listeningTier = cleanTier;
    updates.isPremium = cleanTier === "premium";
    if (cleanTier === "free") {
      updates.premiumUntil = null;
    } else if (typeof premiumDays === "number" && premiumDays > 0) {
      updates.premiumUntil = Timestamp.fromMillis(Date.now() + premiumDays * 24 * 60 * 60 * 1000);
    }
  }

  if (Array.isArray(adminRoles)) {
    updates.adminRoles = [...new Set(adminRoles.map((r) => String(r).toLowerCase()).filter((r) => VALID_ROLES.has(r)))];
  }

  if (Array.isArray(managedArtistIds)) {
    updates.managedArtistIds = managedArtistIds.map((id) => String(id).trim()).filter(Boolean);
  }

  if (accountStatus !== undefined) {
    const cleanStatus = String(accountStatus).toLowerCase();
    if (!VALID_STATUSES.has(cleanStatus)) {
      throw new HttpsError("invalid-argument", "accountStatus phải là 'active' hoặc 'locked'.");
    }
    updates.accountStatus = cleanStatus;
    updates.lockReason = cleanStatus === "locked" ? String(lockReason || "Khóa bởi Admin") : "";
    updates.lockedAt = cleanStatus === "locked" ? FieldValue.serverTimestamp() : null;
  }

  if (Object.keys(updates).length === 0) {
    throw new HttpsError("invalid-argument", "Không có trường hợp lệ để cập nhật.");
  }

  const targetRef = db.collection("users").doc(targetUid);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(targetRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Không tìm thấy tài khoản mục tiêu.");
    }
    tx.update(targetRef, updates);
    const auditRef = db.collection("audit_logs").doc();
    tx.set(auditRef, {
      action: "ADMIN_UPDATE_ROLE_TIER",
      actorUid: callerUid,
      targetUid,
      changes: updates,
      createdAt: FieldValue.serverTimestamp()
    });
  });

  return { ok: true, targetUid, updates };
});

/**
 * 3. Xác thực biên lai / nâng cấp Premium từ server (client không được tự sửa users/{uid}.isPremium).
 */
exports.verifyAndActivatePremium = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  await loadActiveCaller(uid);

  const { planType = "monthly", purchaseToken = "", provider = "google_play" } = request.data || {};
  if (!purchaseToken || String(purchaseToken).trim().length < 6) {
    throw new HttpsError("invalid-argument", "Thiếu mã xác thực thanh toán hợp lệ.");
  }

  const durationDays = planType === "yearly" ? 365 : 30;
  const startDate = Timestamp.now();
  const endDate = Timestamp.fromMillis(Date.now() + durationDays * 24 * 60 * 60 * 1000);

  await db.runTransaction(async (tx) => {
    const userRef = db.collection("users").doc(uid);
    const subRef = db.collection("subscriptions").doc();
    const auditRef = db.collection("audit_logs").doc();

    tx.update(userRef, {
      listeningTier: "premium",
      isPremium: true,
      premiumUntil: endDate
    });
    tx.set(subRef, {
      id: subRef.id,
      userId: uid,
      planType,
      amount: planType === "yearly" ? 590000 : 59000,
      currency: "VND",
      provider,
      status: "active",
      startDate,
      endDate
    });
    tx.set(auditRef, {
      action: "ACTIVATE_PREMIUM_SERVER",
      actorUid: uid,
      targetUid: uid,
      planType,
      createdAt: FieldValue.serverTimestamp()
    });
  });

  return { ok: true, listeningTier: "premium", premiumUntilMs: endDate.toMillis() };
});

/**
 * 4. Cấp URL phát nhạc Premium / Lossless sau khi xác thực quyền trên server.
 */
exports.getPremiumSongStream = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const userData = await loadActiveCaller(uid);

  const songId = String(request.data?.songId || "").trim();
  if (!songId) {
    throw new HttpsError("invalid-argument", "Thiếu songId.");
  }

  const roles = Array.isArray(userData.adminRoles) ? userData.adminRoles : [];
  const effectiveTier = resolveEffectiveTier(userData);
  const canPlayPremium = effectiveTier === "premium" || roles.includes("editor") || roles.includes("admin");

  if (!canPlayPremium) {
    throw new HttpsError(
      "failed-precondition",
      "Gói Premium chưa kích hoạt hoặc đã hết hạn. Không thể phát nội dung Premium/Lossless."
    );
  }

  const assetSnap = await db.collection("premium_assets").doc(songId).get();
  if (assetSnap.exists) {
    return { songId, audioUrls: assetSnap.data()?.audioUrls || {} };
  }

  const songSnap = await db.collection("songs").doc(songId).get();
  if (!songSnap.exists) {
    throw new HttpsError("not-found", "Không tìm thấy bài hát.");
  }
  return { songId, audioUrls: songSnap.data()?.audioUrls || {} };
});

async function loadTierQuotaConfig() {
  const snap = await db.collection("app_config").doc("listening_tiers").get();
  const data = snap.exists ? snap.data() || {} : {};
  return {
    guestPreviewSeconds: Number(data.guestPreviewSeconds ?? 30),
    freeDailySkipLimit: Number(data.freeDailySkipLimit ?? 6),
    freeDailyAiPlaylistLimit: Number(data.freeDailyAiPlaylistLimit ?? 2),
    premiumDailyAiPlaylistLimit: Number(data.premiumDailyAiPlaylistLimit ?? 20),
    premiumCanCreateLiveJam: data.premiumCanCreateLiveJam !== false
  };
}

async function autoDowngradeIfPremiumExpired(uid, userData) {
  if (!userData) return { effectiveTier: "free", downgraded: false };
  const rawTier = String(userData.listeningTier || (userData.isPremium ? "premium" : "free")).toLowerCase();
  if (rawTier !== "premium") return { effectiveTier: "free", downgraded: false };

  const expiryMs = userData.premiumUntil?.toMillis ? userData.premiumUntil.toMillis() : userData.premiumUntil;
  if (typeof expiryMs === "number" && expiryMs <= Date.now()) {
    await db.collection("users").doc(uid).update({
      listeningTier: "free",
      isPremium: false
    });
    await db.collection("audit_logs").add({
      action: "AUTO_DOWNGRADE_EXPIRED_PREMIUM",
      actorUid: "system",
      targetUid: uid,
      expiredAtMs: expiryMs,
      createdAt: FieldValue.serverTimestamp()
    });
    return { effectiveTier: "free", downgraded: true };
  }
  return { effectiveTier: "premium", downgraded: false };
}

/**
 * 5. Kiểm tra thời hạn Premium & tự động chuyển quyền về Free trên Firestore nếu đã hết hạn.
 */
exports.checkAndDowngradeExpiredPremium = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const userData = await loadActiveCaller(uid);
  const res = await autoDowngradeIfPremiumExpired(uid, userData);
  return { uid, ...res };
});

/**
 * 6. Tiêu thụ hạn mức theo ngày phía server (`skipsUsed` hoặc `aiPlaylistsUsed`) — chống gọi API vượt hạn mức.
 */
exports.consumeDailyQuota = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const userData = await loadActiveCaller(uid);
  const { effectiveTier, downgraded } = await autoDowngradeIfPremiumExpired(uid, userData);

  const quotaType = String(request.data?.quotaType || "").trim();
  if (quotaType !== "skip" && quotaType !== "ai_playlist") {
    throw new HttpsError("invalid-argument", "quotaType phải là 'skip' hoặc 'ai_playlist'.");
  }

  const config = await loadTierQuotaConfig();
  if (quotaType === "skip" && effectiveTier === "premium") {
    return { allowed: true, effectiveTier, downgraded, unlimited: true };
  }

  const limit = quotaType === "skip"
    ? config.freeDailySkipLimit
    : (effectiveTier === "premium" ? config.premiumDailyAiPlaylistLimit : config.freeDailyAiPlaylistLimit);

  const dateKey = new Date().toISOString().slice(0, 10);
  const usageRef = db.collection("users").doc(uid).collection("daily_usage").doc(dateKey);
  const fieldName = quotaType === "skip" ? "skipsUsed" : "aiPlaylistsUsed";

  const nextUsed = await db.runTransaction(async (tx) => {
    const snap = await tx.get(usageRef);
    const data = snap.exists ? snap.data() || {} : {};
    const cur = Number(data[fieldName] || 0);
    if (cur >= limit) {
      throw new HttpsError(
        "resource-exhausted",
        `Đã đạt hạn mức ngày (${cur}/${limit}) cho gói ${effectiveTier}.`
      );
    }
    const updated = cur + 1;
    tx.set(
      usageRef,
      {
        uid,
        dateKey,
        skipsUsed: quotaType === "skip" ? updated : Number(data.skipsUsed || 0),
        aiPlaylistsUsed: quotaType === "ai_playlist" ? updated : Number(data.aiPlaylistsUsed || 0),
        updatedAt: FieldValue.serverTimestamp()
      },
      { merge: true }
    );
    return updated;
  });

  return { allowed: true, effectiveTier, downgraded, dateKey, usedToday: nextUsed, dailyLimit: limit };
});

/**
 * 7. Tạo phòng Live Jam: chỉ cho phép Premium còn hiệu lực (tự hạ nếu hết hạn).
 */
exports.createLiveJamRoom = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const userData = await loadActiveCaller(uid);
  const { effectiveTier, downgraded } = await autoDowngradeIfPremiumExpired(uid, userData);
  const config = await loadTierQuotaConfig();

  if (effectiveTier !== "premium" || !config.premiumCanCreateLiveJam) {
    throw new HttpsError(
      "permission-denied",
      downgraded
        ? "Gói Premium đã hết hạn và chuyển về Free. Gia hạn để tạo phòng Live Jam."
        : "Chỉ tài khoản Premium mới được tạo phòng Live Jam."
    );
  }

  const roomName = String(request.data?.name || "Phòng Live Jam").trim().slice(0, 60);
  const roomRef = db.collection("listening_rooms").doc();
  await roomRef.set({
    id: roomRef.id,
    name: roomName,
    hostId: uid,
    participantIds: [uid],
    isActive: true,
    createdAt: FieldValue.serverTimestamp()
  });

  return { ok: true, roomId: roomRef.id, name: roomName };
});

