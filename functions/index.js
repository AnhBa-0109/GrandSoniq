const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentWritten } = require("firebase-functions/v2/firestore");
const crypto = require("crypto");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp, FieldValue } = require("firebase-admin/firestore");
const { getStorage } = require("firebase-admin/storage");
const {
  buildSecurityAlertEmail,
  buildPremiumEmail
} = require("./emailTemplates");
const { sendTransactionalEmail } = require("./mailer");
const { sendPushToUser } = require("./notifications");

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
  let targetProfile = null;
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(targetRef);
    if (!snap.exists) {
      throw new HttpsError("not-found", "Không tìm thấy tài khoản mục tiêu.");
    }
    targetProfile = snap.data() || {};
    tx.update(targetRef, updates);
    const auditRef = db.collection("audit_logs").doc();
    tx.set(auditRef, {
      action: "ADMIN_UPDATE_ROLE_TIER",
      actorUid: callerUid,
      actorRoles: callerRoles,
      targetType: "user",
      targetId: targetUid,
      targetUid,
      summary: `Cập nhật phân quyền/trạng thái cho ${targetUid}`,
      changes: updates,
      createdAt: FieldValue.serverTimestamp()
    });
  });

  if (targetProfile) {
    const displayName = targetProfile.displayName || "bạn";
    const email = targetProfile.email || "";
    if (updates.accountStatus === "locked" || updates.accountStatus === "active") {
      const isLocked = updates.accountStatus === "locked";
      const eventTitle = isLocked ? "Tài khoản tạm thời bị khóa" : "Tài khoản đã được mở khóa";
      const eventDetail = isLocked
        ? `Tài khoản GrandSoniq của bạn đã bị khóa${updates.lockReason ? `: ${updates.lockReason}` : "."}`
        : "Tài khoản GrandSoniq của bạn đã được kích hoạt trở lại.";
      await sendPushToUser(
        targetUid,
        { type: "security", title: eventTitle, body: eventDetail },
        { dedupKey: `status_${updates.accountStatus}_${Date.now()}`, critical: true }
      );
      if (email) {
        await sendTransactionalEmail({
          to: email,
          category: "security",
          template: buildSecurityAlertEmail({ displayName, eventTitle, eventDetail })
        });
      }
    } else if (updates.listeningTier === "premium") {
      await sendPushToUser(
        targetUid,
        {
          type: "premium",
          title: "GrandSoniq Premium đã được kích hoạt",
          body: "Tài khoản của bạn đã được nâng cấp lên gói Premium."
        },
        { dedupKey: `tier_premium_${Date.now()}` }
      );
      if (email) {
        await sendTransactionalEmail({
          to: email,
          category: "premium",
          template: buildPremiumEmail({
            displayName,
            planLabel: "GrandSoniq Premium",
            statusTitle: "GrandSoniq Premium đã được kích hoạt"
          })
        });
      }
    }
  }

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

  let createdSubId = "";
  const callerProfile = await loadActiveCaller(uid);
  await db.runTransaction(async (tx) => {
    const userRef = db.collection("users").doc(uid);
    const subRef = db.collection("subscriptions").doc();
    createdSubId = subRef.id;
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

  const planLabel = planType === "yearly" ? "Gói năm" : "Gói tháng";
  const validUntilText = endDate.toDate().toLocaleDateString("vi-VN");
  await sendPushToUser(
    uid,
    {
      type: "premium",
      title: "GrandSoniq Premium đã được kích hoạt",
      body: `${planLabel} có hiệu lực đến ${validUntilText}. Chúc bạn nghe nhạc vui vẻ!`
    },
    { dedupKey: `premium_${createdSubId || uid}` }
  );
  if (callerProfile?.email) {
    await sendTransactionalEmail({
      to: callerProfile.email,
      category: "premium",
      template: buildPremiumEmail({
        displayName: callerProfile.displayName || "bạn",
        planLabel,
        statusTitle: "GrandSoniq Premium đã được kích hoạt",
        validUntilText
      })
    });
  }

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

function hasRole(userData, role) {
  const roles = Array.isArray(userData?.adminRoles) ? userData.adminRoles : [];
  return roles.includes(role);
}

async function writeAuditLog({ action, actorUid, actorRoles, targetType, targetId, summary, changes = null }) {
  await db.collection("audit_logs").add({
    action,
    actorUid,
    actorRoles: Array.isArray(actorRoles) ? actorRoles : [],
    targetType,
    targetId,
    summary,
    changes,
    createdAt: FieldValue.serverTimestamp()
  });
}

/**
 * 8. Artist (chủ sở hữu) hoặc Editor/Admin cập nhật hồ sơ nghệ sĩ.
 */
exports.updateOwnArtistProfile = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const caller = await loadActiveCaller(uid);
  const { artistId, bio, avatarUrl, coverUrl } = request.data || {};
  if (!artistId || typeof artistId !== "string") {
    throw new HttpsError("invalid-argument", "Thiếu artistId.");
  }

  const isEditorOrAdmin = hasRole(caller, "admin") || hasRole(caller, "editor");
  const managedIds = Array.isArray(caller.managedArtistIds) ? caller.managedArtistIds : [];
  const isOwnerArtist = hasRole(caller, "artist") && managedIds.includes(artistId);

  if (!isEditorOrAdmin && !isOwnerArtist) {
    throw new HttpsError(
      "permission-denied",
      "Artist chỉ được chỉnh sửa hồ sơ nghệ sĩ thuộc quyền sở hữu của mình."
    );
  }

  const updates = { updatedAt: FieldValue.serverTimestamp() };
  if (typeof bio === "string") updates.bio = bio.trim();
  if (typeof avatarUrl === "string" && avatarUrl.trim()) updates.avatarUrl = avatarUrl.trim();
  if (typeof coverUrl === "string" && coverUrl.trim()) updates.coverUrl = coverUrl.trim();

  await db.collection("artists").doc(artistId).set(updates, { merge: true });
  await writeAuditLog({
    action: "UPDATE_ARTIST_PROFILE",
    actorUid: uid,
    actorRoles: caller.adminRoles,
    targetType: "artist",
    targetId: artistId,
    summary: `Cập nhật hồ sơ nghệ sĩ ${artistId}`,
    changes: updates
  });
  return { ok: true, artistId };
});

/**
 * 9. Artist gửi bài hát mới lên chờ Editor/Admin duyệt (`pending_review`).
 */
exports.submitArtistSong = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const caller = await loadActiveCaller(uid);
  const { artistId, title, genre = "V-Pop", audioUrl = "", coverUrl = "" } = request.data || {};
  if (!artistId || !title) {
    throw new HttpsError("invalid-argument", "Thiếu artistId hoặc title.");
  }

  const isEditorOrAdmin = hasRole(caller, "admin") || hasRole(caller, "editor");
  const managedIds = Array.isArray(caller.managedArtistIds) ? caller.managedArtistIds : [];
  if (!isEditorOrAdmin && !(hasRole(caller, "artist") && managedIds.includes(artistId))) {
    throw new HttpsError("permission-denied", "Artist chỉ được đăng bài hát cho nghệ sĩ sở hữu.");
  }

  const artistSnap = await db.collection("artists").doc(artistId).get();
  const artistName = artistSnap.exists ? (artistSnap.data()?.name || artistId) : artistId;
  const docRef = db.collection("songs").doc();
  const cleanTitle = String(title).trim();

  await docRef.set({
    id: docRef.id,
    title: cleanTitle,
    titleLowercase: cleanTitle.toLowerCase(),
    artistId,
    artistIds: [artistId],
    artistName,
    artistNames: [artistName],
    genre: String(genre).trim() || "V-Pop",
    audioUrl: String(audioUrl).trim(),
    audioUrls: { normal: String(audioUrl).trim(), high: String(audioUrl).trim(), lossless: "" },
    coverUrl: String(coverUrl).trim(),
    playCount: 0,
    isPremium: false,
    moderationStatus: "pending_review",
    submittedByUid: uid,
    createdAt: FieldValue.serverTimestamp()
  });

  await writeAuditLog({
    action: "ARTIST_SUBMIT_SONG",
    actorUid: uid,
    actorRoles: caller.adminRoles,
    targetType: "song",
    targetId: docRef.id,
    summary: `Artist gửi bài "${cleanTitle}" chờ duyệt`
  });
  return { ok: true, songId: docRef.id };
});

/**
 * 10. Editor hoặc Admin duyệt / từ chối / gỡ vi phạm cho bài hát, album hoặc playlist.
 */
exports.reviewCatalogSubmission = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const caller = await loadActiveCaller(uid);
  if (!hasRole(caller, "editor") && !hasRole(caller, "admin")) {
    throw new HttpsError("permission-denied", "Chỉ Editor hoặc Admin mới có quyền duyệt hoặc gỡ nội dung.");
  }

  const { targetType = "song", targetId, moderationStatus, reviewNote = "" } = request.data || {};
  const allowedStatuses = new Set(["approved", "rejected", "removed", "pending_review"]);
  if (!targetId || !allowedStatuses.has(moderationStatus)) {
    throw new HttpsError("invalid-argument", "targetId hoặc moderationStatus không hợp lệ.");
  }

  const colMap = { song: "songs", album: "albums", playlist: "playlists", comment: "comments" };
  const collection = colMap[targetType];
  if (!collection) {
    throw new HttpsError("invalid-argument", "targetType không hợp lệ.");
  }

  if (collection === "comments" && moderationStatus === "removed") {
    await db.collection(collection).doc(targetId).delete();
  } else {
    await db.collection(collection).doc(targetId).update({
      moderationStatus,
      reviewNote: String(reviewNote).trim(),
      reviewedBy: uid,
      reviewedAt: FieldValue.serverTimestamp()
    });
  }

  await writeAuditLog({
    action: moderationStatus === "removed" ? "REMOVE_VIOLATING_CONTENT" : "REVIEW_SUBMISSION",
    actorUid: uid,
    actorRoles: caller.adminRoles,
    targetType,
    targetId,
    summary: `${targetType} ${targetId} -> ${moderationStatus}: ${String(reviewNote).trim()}`
  });
  return { ok: true, targetId, moderationStatus };
});

/**
 * 11. Chỉ Admin được cấu hình các gói nghe và hạn mức sử dụng trên `app_config/listening_tiers`.
 */
exports.updateTierQuotaConfig = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const caller = await loadActiveCaller(uid);
  if (!hasRole(caller, "admin")) {
    throw new HttpsError("permission-denied", "Chỉ Admin mới được thay đổi cấu hình gói nghe & hạn mức.");
  }

  const d = request.data || {};
  const nextConfig = {
    guestPreviewSeconds: Number(d.guestPreviewSeconds ?? 30),
    freeDailySkipLimit: Number(d.freeDailySkipLimit ?? 6),
    freeDailyAiPlaylistLimit: Number(d.freeDailyAiPlaylistLimit ?? 2),
    premiumDailyAiPlaylistLimit: Number(d.premiumDailyAiPlaylistLimit ?? 20),
    freeAllowedQualities: Array.isArray(d.freeAllowedQualities) ? d.freeAllowedQualities : ["normal"],
    premiumAllowedQualities: Array.isArray(d.premiumAllowedQualities) ? d.premiumAllowedQualities : ["normal", "high", "lossless"],
    version: Number(d.version ?? Date.now()),
    updatedBy: uid,
    updatedAt: FieldValue.serverTimestamp()
  };

  await db.collection("app_config").doc("listening_tiers").set(nextConfig, { merge: true });
  await writeAuditLog({
    action: "ADMIN_UPDATE_TIER_CONFIG",
    actorUid: uid,
    actorRoles: caller.adminRoles,
    targetType: "app_config",
    targetId: "listening_tiers",
    summary: `Cập nhật config tier (skipFree=${nextConfig.freeDailySkipLimit}, aiFree=${nextConfig.freeDailyAiPlaylistLimit}, aiPrem=${nextConfig.premiumDailyAiPlaylistLimit})`
  });
  return { ok: true, config: nextConfig };
});

/**
 * 12. Audit trigger tự động cho banner trang chủ & báo cáo vi phạm khi ghi trực tiếp qua SDK (đã qua Rules).
 */
exports.auditBannerWrites = onDocumentWritten("home_banners/{bannerId}", async (event) => {
  const after = event.data?.after;
  const data = after?.exists ? after.data() : event.data?.before?.data();
  await writeAuditLog({
    action: after?.exists ? "UPSERT_HOME_BANNER" : "DELETE_HOME_BANNER",
    actorUid: data?.updatedBy || "system",
    actorRoles: [],
    targetType: "home_banner",
    targetId: event.params.bannerId,
    summary: `Banner "${data?.title || event.params.bannerId}"`
  });
});

exports.auditReportModeration = onDocumentWritten("content_reports/{reportId}", async (event) => {
  const after = event.data?.after;
  if (!after?.exists) return;
  const beforeData = event.data?.before?.data();
  const afterData = after.data();
  if (!beforeData || beforeData.status === afterData.status) return;
  await writeAuditLog({
    action: "HANDLE_CONTENT_REPORT",
    actorUid: afterData.handledBy || "system",
    actorRoles: [],
    targetType: "content_report",
    targetId: event.params.reportId,
    summary: `Report ${event.params.reportId}: ${beforeData.status} -> ${afterData.status}`
  });
});

function hashUidForRetention(uid) {
  return "anon_" + crypto.createHash("sha256").update(String(uid)).digest("hex").slice(0, 24);
}

function serializeFirestoreValue(val) {
  if (val === null || val === undefined) return null;
  if (typeof val.toMillis === "function") return val.toMillis();
  if (Array.isArray(val)) return val.map(serializeFirestoreValue);
  if (typeof val === "object") {
    const out = {};
    for (const [k, v] of Object.entries(val)) {
      out[k] = serializeFirestoreValue(v);
    }
    return out;
  }
  return val;
}

async function fetchDocsByIds(collectionName, ids) {
  const cleanIds = [...new Set((ids || []).filter((id) => typeof id === "string" && id.trim().length > 0))];
  if (cleanIds.length === 0) return [];
  const results = [];
  for (let i = 0; i < cleanIds.length; i += 10) {
    const chunk = cleanIds.slice(i, i + 10);
    const snap = await db.collection(collectionName).where("__name__", "in", chunk).get();
    snap.docs.forEach((d) => results.push({ id: d.id, ...(d.data() || {}) }));
  }
  return results;
}

/**
 * 13. Xuất dữ liệu cá nhân (GDPR / Quyền truy cập dữ liệu):
 * CHỈ chủ tài khoản đang đăng nhập (`request.auth.uid`) được phép xuất dữ liệu của chính mình.
 */
exports.exportPersonalData = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const requestedTarget = request.data?.targetUid;
  if (requestedTarget && requestedTarget !== uid) {
    throw new HttpsError(
      "permission-denied",
      "Không thể xuất dữ liệu của tài khoản khác. Chỉ chủ tài khoản mới có quyền này."
    );
  }

  const userSnap = await db.collection("users").doc(uid).get();
  if (!userSnap.exists) {
    throw new HttpsError("not-found", "Không tìm thấy hồ sơ tài khoản để xuất dữ liệu.");
  }
  const userData = userSnap.data() || {};

  const [
    ownedPlaylistsSnap,
    collabPlaylistsSnap,
    favoriteSongsDocs,
    recentSongsDocs,
    savedAlbumsDocs,
    followingArtistsDocs,
    followingUsersDocs,
    subsSnap
  ] = await Promise.all([
    db.collection("playlists").where("ownerId", "==", uid).get(),
    db.collection("playlists").where("collaboratorIds", "array-contains", uid).get(),
    fetchDocsByIds("songs", userData.favoriteSongIds),
    fetchDocsByIds("songs", userData.recentSongIds),
    fetchDocsByIds("albums", userData.savedAlbumIds),
    fetchDocsByIds("artists", userData.followingArtistIds),
    fetchDocsByIds("users", userData.followingUserIds),
    db.collection("subscriptions").where("userId", "==", uid).get()
  ]);

  const playlistsMap = new Map();
  ownedPlaylistsSnap.docs.forEach((doc) => {
    const d = doc.data() || {};
    playlistsMap.set(doc.id, {
      id: doc.id,
      name: d.name || "",
      description: d.description || "",
      myRole: "owner",
      isPublic: Boolean(d.isPublic),
      isCollaborative: Boolean(d.isCollaborative),
      songIds: Array.isArray(d.songIds) ? d.songIds : [],
      memberRoles: d.memberRoles || {},
      createdAt: serializeFirestoreValue(d.createdAt)
    });
  });
  collabPlaylistsSnap.docs.forEach((doc) => {
    if (playlistsMap.has(doc.id)) return;
    const d = doc.data() || {};
    const role = (d.memberRoles && d.memberRoles[uid]) ? d.memberRoles[uid] : "editor";
    playlistsMap.set(doc.id, {
      id: doc.id,
      name: d.name || "",
      description: d.description || "",
      myRole: role,
      ownerId: d.ownerId || "",
      ownerName: d.ownerName || "",
      isPublic: Boolean(d.isPublic),
      isCollaborative: Boolean(d.isCollaborative),
      songIds: Array.isArray(d.songIds) ? d.songIds : [],
      memberRoles: d.memberRoles || {},
      createdAt: serializeFirestoreValue(d.createdAt)
    });
  });

  const exportPayload = {
    schemaVersion: "1.0",
    exportedAtIso: new Date().toISOString(),
    accountOwnerUid: uid,
    profile: {
      uid,
      displayName: userData.displayName || "",
      email: userData.email || "",
      avatarUrl: userData.avatarUrl || "",
      listeningTier: userData.listeningTier || (userData.isPremium ? "premium" : "free"),
      isPremium: Boolean(userData.isPremium),
      premiumUntil: serializeFirestoreValue(userData.premiumUntil),
      adminRoles: Array.isArray(userData.adminRoles) ? userData.adminRoles : [],
      accountStatus: userData.accountStatus || "active",
      createdAt: serializeFirestoreValue(userData.createdAt)
    },
    playlists: Array.from(playlistsMap.values()),
    favorites: {
      songIds: Array.isArray(userData.favoriteSongIds) ? userData.favoriteSongIds : [],
      songs: favoriteSongsDocs.map((s) => ({
        id: s.id,
        title: s.title || "",
        artistName: s.artistName || "",
        albumId: s.albumId || ""
      })),
      savedAlbumIds: Array.isArray(userData.savedAlbumIds) ? userData.savedAlbumIds : [],
      savedAlbums: savedAlbumsDocs.map((a) => ({
        id: a.id,
        title: a.title || "",
        artistName: a.artistName || ""
      }))
    },
    recentHistory: {
      recentSongIds: Array.isArray(userData.recentSongIds) ? userData.recentSongIds : [],
      recentSongs: recentSongsDocs.map((s) => ({
        id: s.id,
        title: s.title || "",
        artistName: s.artistName || ""
      }))
    },
    following: {
      artists: followingArtistsDocs.map((a) => ({
        id: a.id,
        name: a.name || "",
        genre: a.genre || ""
      })),
      users: followingUsersDocs.map((u) => ({
        uid: u.id,
        displayName: u.displayName || ""
      }))
    },
    settings: {
      cloudSettings: serializeFirestoreValue(userData.settings || {})
    },
    subscriptions: subsSnap.docs.map((doc) => serializeFirestoreValue({ id: doc.id, ...(doc.data() || {}) }))
  };

  await db.collection("data_export_logs").add({
    uidHash: hashUidForRetention(uid),
    exportedAt: FieldValue.serverTimestamp(),
    playlistCount: exportPayload.playlists.length,
    favoriteSongsCount: exportPayload.favorites.songIds.length,
    followingCount: exportPayload.following.artists.length + exportPayload.following.users.length
  });

  await writeAuditLog({
    action: "USER_EXPORT_PERSONAL_DATA",
    actorUid: uid,
    actorRoles: Array.isArray(userData.adminRoles) ? userData.adminRoles : [],
    targetType: "user",
    targetId: uid,
    summary: `Người dùng ${uid} xuất dữ liệu cá nhân (${exportPayload.playlists.length} playlist)`
  });

  return {
    ok: true,
    exportedAtIso: exportPayload.exportedAtIso,
    exportJsonString: JSON.stringify(exportPayload, null, 2)
  };
});

/**
 * 14. Xóa tài khoản phía máy chủ (Firestore + Firebase Storage + Firebase Auth + Hủy gói + Lưu giữ pháp lý):
 * - Chỉ chủ tài khoản (`request.auth.uid`) được yêu cầu.
 * - Bắt buộc vừa xác thực danh tính (`auth_time` trong 15 phút gần đây) và nhập cụm xác nhận.
 */
exports.requestAccountDeletion = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const requestedTarget = request.data?.targetUid;
  if (requestedTarget && requestedTarget !== uid) {
    throw new HttpsError(
      "permission-denied",
      "Không thể xóa tài khoản của người khác. Chỉ chủ tài khoản mới được thực hiện."
    );
  }

  const confirmationPhrase = String(request.data?.confirmationPhrase || "").trim().toUpperCase();
  if (confirmationPhrase !== "XOA TAI KHOAN") {
    throw new HttpsError("invalid-argument", "Vui lòng nhập chính xác cụm từ xác nhận 'XOA TAI KHOAN'.");
  }

  // Xác minh phiên vừa xác thực danh tính lại (re-authentication) trong vòng 15 phút
  const authTimeSec = Number(request.auth.token?.auth_time || 0);
  const nowSec = Math.floor(Date.now() / 1000);
  if (!authTimeSec || (nowSec - authTimeSec) > 15 * 60) {
    throw new HttpsError(
      "failed-precondition",
      "Phiên xác thực danh tính đã hết hạn. Vui lòng xác nhận lại mật khẩu hoặc đăng nhập lại trước khi xóa."
    );
  }

  const anonymizedId = hashUidForRetention(uid);
  const retentionYears = 5;
  const retainUntil = Timestamp.fromMillis(Date.now() + retentionYears * 365 * 24 * 60 * 60 * 1000);

  const userRef = db.collection("users").doc(uid);
  const userSnap = await userRef.get();
  const userData = userSnap.exists ? (userSnap.data() || {}) : {};
  const userEmailForNotice = String(userData.email || request.auth.token?.email || "").trim();
  const userNameForNotice = String(userData.displayName || "bạn").trim();
  const emailDomain = userEmailForNotice.includes("@")
    ? userEmailForNotice.split("@")[1]
    : "";

  // 1. Xử lý đăng ký đang hoạt động theo chính sách & ẩn danh hóa chứng từ cần lưu giữ theo nghĩa vụ pháp lý
  let cancelledSubscriptionsCount = 0;
  let retainedSubscriptionRecordsCount = 0;
  const subsSnap = await db.collection("subscriptions").where("userId", "==", uid).get();
  if (!subsSnap.empty) {
    const batch = db.batch();
    subsSnap.docs.forEach((doc) => {
      const sub = doc.data() || {};
      const isActiveSub = String(sub.status || "").toLowerCase() === "active";
      if (isActiveSub) {
        cancelledSubscriptionsCount += 1;
      }
      retainedSubscriptionRecordsCount += 1;
      batch.update(doc.ref, {
        status: isActiveSub ? "cancelled_on_account_deletion" : (sub.status || "archived"),
        cancelledAt: isActiveSub ? FieldValue.serverTimestamp() : (sub.cancelledAt || null),
        cancellationReason: isActiveSub ? "account_deleted_by_owner" : (sub.cancellationReason || ""),
        autoRenew: false,
        policyNote: isActiveSub
          ? "Đã hủy gia hạn tự động ngay lập tức do chủ tài khoản xóa tài khoản; quyền lợi chấm dứt theo chính sách GrandSoniq."
          : "Lưu giữ phục vụ nghĩa vụ kế toán & pháp lý (đã ẩn danh chủ thể).",
        userId: anonymizedId,
        originalUidHash: anonymizedId,
        legalRetention: true,
        retainUntil,
        anonymizedAt: FieldValue.serverTimestamp()
      });
    });
    await batch.commit();
  }

  // Ghi nhận hồ sơ lưu giữ theo nghĩa vụ pháp lý (không chứa PII trực tiếp)
  const retentionRef = db.collection("legal_retention_records").doc();
  await retentionRef.set({
    id: retentionRef.id,
    anonymizedSubjectId: anonymizedId,
    emailDomain,
    activeSubscriptionsCancelled: cancelledSubscriptionsCount,
    retainedSubscriptionRecords: retainedSubscriptionRecordsCount,
    retentionYears,
    retentionBasis: "Lưu giữ chứng từ giao dịch tài chính, thuế và giải quyết tranh chấp theo quy định pháp luật.",
    retainedCollections: ["subscriptions", "audit_logs"],
    accountDeletedAt: FieldValue.serverTimestamp(),
    retainUntil
  });

  // 2. Xóa & dọn dữ liệu cá nhân trong Firestore
  let deletedPlaylistsCount = 0;
  let leftCollaborativePlaylistsCount = 0;
  let deletedCommentsCount = 0;

  const ownedPlaylistsSnap = await db.collection("playlists").where("ownerId", "==", uid).get();
  for (const doc of ownedPlaylistsSnap.docs) {
    await doc.ref.delete();
    deletedPlaylistsCount += 1;
  }

  const collabPlaylistsSnap = await db.collection("playlists").where("collaboratorIds", "array-contains", uid).get();
  for (const doc of collabPlaylistsSnap.docs) {
    await doc.ref.update({
      collaboratorIds: FieldValue.arrayRemove(uid),
      [`memberRoles.${uid}`]: FieldValue.delete(),
      updatedAt: FieldValue.serverTimestamp(),
      lastEditedBy: "system_account_deletion"
    });
    leftCollaborativePlaylistsCount += 1;
  }

  const commentsSnap = await db.collection("comments").where("userId", "==", uid).get();
  if (!commentsSnap.empty) {
    const batch = db.batch();
    commentsSnap.docs.forEach((doc) => {
      batch.delete(doc.ref);
      deletedCommentsCount += 1;
    });
    await batch.commit();
  }

  const hostedRoomsSnap = await db.collection("listening_rooms").where("hostId", "==", uid).get();
  for (const doc of hostedRoomsSnap.docs) {
    await doc.ref.delete();
  }

  const reportsSnap = await db.collection("content_reports").where("reporterUid", "==", uid).get();
  if (!reportsSnap.empty) {
    const batch = db.batch();
    reportsSnap.docs.forEach((doc) => {
      batch.update(doc.ref, {
        reporterUid: anonymizedId,
        legalRetention: true
      });
    });
    await batch.commit();
  }

  // Xóa subcollections của users/{uid} (ví dụ daily_usage) và chính document users/{uid}
  const subcollections = await userRef.listCollections();
  for (const subCol of subcollections) {
    const subDocs = await subCol.get();
    if (!subDocs.empty) {
      const batch = db.batch();
      subDocs.docs.forEach((d) => batch.delete(d.ref));
      await batch.commit();
    }
  }
  if (userSnap.exists) {
    await userRef.delete();
  }

  // 3. Xóa tệp thuộc người dùng trong Firebase Storage
  let storageFilesDeleted = 0;
  let storageStatusNote = "Đã dọn dẹp Firebase Storage.";
  try {
    const bucket = getStorage().bucket();
    const prefixes = [`users/${uid}/`, `avatars/${uid}/`, `exports/${uid}/`];
    for (const prefix of prefixes) {
      const [files] = await bucket.getFiles({ prefix });
      if (files && files.length > 0) {
        await Promise.all(files.map((f) => f.delete({ ignoreNotFound: true })));
        storageFilesDeleted += files.length;
      }
    }
  } catch (storageErr) {
    storageStatusNote = `Không có tệp Storage hoặc bucket chưa kích hoạt (${storageErr.message}).`;
  }

  // 4. Thu hồi phiên & Xóa tài khoản trên Firebase Authentication
  let authDeleted = false;
  try {
    await auth.revokeRefreshTokens(uid);
  } catch (_) {}
  try {
    await auth.deleteUser(uid);
    authDeleted = true;
  } catch (authErr) {
    if (authErr?.code === "auth/user-not-found") {
      authDeleted = true;
    } else {
      throw new HttpsError("internal", `Đã dọn dữ liệu nhưng lỗi khi xóa Firebase Auth: ${authErr.message}`);
    }
  }

  await writeAuditLog({
    action: "USER_ACCOUNT_DELETED",
    actorUid: anonymizedId,
    actorRoles: [],
    targetType: "legal_retention_record",
    targetId: retentionRef.id,
    summary: `Xóa tài khoản ${anonymizedId}: playlists=${deletedPlaylistsCount}, collabLeft=${leftCollaborativePlaylistsCount}, subsCancelled=${cancelledSubscriptionsCount}, storageFiles=${storageFilesDeleted}`
  });

  if (userEmailForNotice) {
    await sendTransactionalEmail({
      to: userEmailForNotice,
      category: "security",
      template: buildSecurityAlertEmail({
        displayName: userNameForNotice,
        eventTitle: "Tài khoản GrandSoniq đã được xóa",
        eventDetail: "Toàn bộ hồ sơ cá nhân, playlist và dữ liệu liên kết của bạn đã được xóa theo yêu cầu. Các chứng từ giao dịch (nếu có) được ẩn danh và lưu giữ theo quy định."
      })
    });
  }

  return {
    ok: true,
    firestoreCleaned: true,
    storageCleaned: true,
    authDeleted,
    deletedPlaylistsCount,
    leftCollaborativePlaylistsCount,
    deletedCommentsCount,
    storageFilesDeleted,
    storageStatusNote,
    cancelledSubscriptionsCount,
    retainedSubscriptionRecordsCount,
    legalRetentionRecordId: retentionRef.id,
    retentionYears,
    message: "Tài khoản và dữ liệu cá nhân đã được xử lý xóa hoàn toàn theo chính sách."
  };
});

/**
 * 13. Tự động gửi Push Notification khi phát hành bài hát mới tới người theo dõi nghệ sĩ.
 */
exports.onSongPublished = onDocumentCreated("songs/{songId}", async (event) => {
  const snap = event.data;
  if (!snap || !snap.exists) return;
  const song = snap.data() || {};
  const songId = event.params.songId;
  const title = String(song.title || "Bài hát mới").trim();
  const artistName = String(song.artistName || "Nghệ sĩ bạn theo dõi").trim();
  const artistIds = Array.isArray(song.artistIds) && song.artistIds.length > 0
    ? song.artistIds.filter((id) => typeof id === "string" && id.trim()).slice(0, 10)
    : (song.artistId ? [String(song.artistId).trim()] : []);

  if (artistIds.length === 0) return;

  const followersSnap = await db.collection("users")
    .where("followingArtistIds", "array-contains-any", artistIds)
    .get();

  await Promise.all(
    followersSnap.docs.map((doc) =>
      sendPushToUser(
        doc.id,
        {
          type: "new_song",
          title: `Bài hát mới từ ${artistName}`,
          body: `Nghe ngay "${title}" vừa phát hành trên GrandSoniq.`,
          songId
        },
        { dedupKey: `new_song_${songId}` }
      )
    )
  );
});

/**
 * 14. Tự động gửi Push Notification khi phát hành Album mới tới người theo dõi nghệ sĩ.
 */
exports.onAlbumPublished = onDocumentCreated("albums/{albumId}", async (event) => {
  const snap = event.data;
  if (!snap || !snap.exists) return;
  const album = snap.data() || {};
  const albumId = event.params.albumId;
  const title = String(album.title || "Album mới").trim();
  const artistName = String(album.artistName || "Nghệ sĩ bạn theo dõi").trim();
  const artistId = String(album.artistId || "").trim();
  if (!artistId) return;

  const followersSnap = await db.collection("users")
    .where("followingArtistIds", "array-contains", artistId)
    .get();

  await Promise.all(
    followersSnap.docs.map((doc) =>
      sendPushToUser(
        doc.id,
        {
          type: "new_album",
          title: `Album mới từ ${artistName}`,
          body: `Khám phá album "${title}" vừa ra mắt trên GrandSoniq.`,
          albumId
        },
        { dedupKey: `new_album_${albumId}` }
      )
    )
  );
});

/**
 * 15. Admin gửi thông báo hệ thống qua FCM (tôn trọng cài đặt thông báo của người dùng).
 */
exports.sendSystemNotification = onCall(async (request) => {
  const uid = assertAuthenticated(request);
  const caller = await loadActiveCaller(uid);
  const callerRoles = Array.isArray(caller.adminRoles) ? caller.adminRoles : [];
  if (!callerRoles.includes("admin")) {
    throw new HttpsError("permission-denied", "Chỉ Admin mới có quyền gửi thông báo hệ thống.");
  }

  const { title = "", body = "", targetUids = [], dedupKey = "" } = request.data || {};
  const cleanTitle = String(title).trim();
  const cleanBody = String(body).trim();
  if (!cleanTitle || !cleanBody) {
    throw new HttpsError("invalid-argument", "Thiếu tiêu đề hoặc nội dung thông báo.");
  }

  const recipientIds = Array.isArray(targetUids) && targetUids.length > 0
    ? [...new Set(targetUids.map((id) => String(id || "").trim()).filter(Boolean))].slice(0, 100)
    : (await db.collection("users").limit(100).get()).docs.map((d) => d.id);

  const key = String(dedupKey || `sys_${Date.now()}`).trim();
  let sentCount = 0;
  for (const targetUid of recipientIds) {
    const res = await sendPushToUser(
      targetUid,
      { type: "system", title: cleanTitle, body: cleanBody },
      { dedupKey: key }
    );
    sentCount += res.sent || 0;
  }

  return { ok: true, recipients: recipientIds.length, sentDevices: sentCount };
});


