/**
 * Chuẩn hóa toàn bộ dữ liệu Firestore về chuẩn `snake_case` an toàn, idempotent.
 *
 * Chạy kiểm tra trước (không ghi dữ liệu):
 *   node scripts/firebase/normalize_snake_case.js --dry-run
 *
 * Chạy ghi thật lên Firestore (`grandsoniq`):
 *   node scripts/firebase/normalize_snake_case.js
 */
const { admin, initFirestore } = require("./lib/helpers");

const EXPLICIT_KEY_MAP = {
  users: {
    displayName: "display_name",
    avatarUrl: "avatar_url",
    listeningTier: "listening_tier",
    premiumActivatedAt: "premium_activated_at",
    premiumUntil: "premium_until",
    accountStatus: "account_status",
    lockReason: "lock_reason",
    lockedAt: "locked_at",
    createdAt: "created_at",
    emailVerified: "email_verified",
    emailVerifiedAt: "email_verified_at",
    birthDate: "birth_date",
    adminRoles: "admin_roles",
    managedArtistIds: "managed_artist_ids",
    isPrivateListening: "is_private_listening",
    currentSongId: "current_song_id",
    currentSongTitle: "current_song_title",
    currentSongArtist: "current_song_artist",
    currentSongCover: "current_song_cover",
    listenedTrackCount: "listened_track_count",
    totalViews: "total_views",
    topArtists: "top_artists",
    recentSongIds: "recent_song_ids",
    favoriteSongIds: "favorite_song_ids",
    favoriteArtistIds: "favorite_artist_ids",
    followingArtistIds: "following_artist_ids",
    followingUserIds: "following_user_ids",
    savedAlbumIds: "saved_album_ids",
    savedPlaylistIds: "saved_playlist_ids",
    followerCount: "follower_count",
    followingCount: "following_count",
    fcmTokens: "fcm_tokens",
    fcmUpdatedAt: "fcm_updated_at",
    notificationSettings: "notification_settings",
    profileSetupCompleted: "profile_setup_completed",
    profileDetailsCompleted: "profile_details_completed",
    recentReactionEmoji: "recent_reaction_emoji"
  },
  artists: {
    followerCount: "follower_count",
    avatarUrl: "avatar_url",
    coverUrl: "cover_url",
    isVerified: "is_verified",
    ownerUid: "owner_uid",
    nameLowercase: "name_lowercase",
    updatedAt: "updated_at"
  },
  songs: {
    playCount: "play_count",
    artistId: "artist_id",
    artistIds: "artist_ids",
    artistName: "artist_name",
    artistNames: "artist_names",
    albumId: "album_id",
    trackNumber: "track_number",
    publisherId: "publisher_id",
    playlistIds: "playlist_ids",
    genreId: "genre_id",
    audioUrl: "audio_url",
    audioUrls: "audio_urls",
    coverUrl: "cover_url",
    durationMs: "duration_ms",
    isPremium: "is_premium",
    moderationStatus: "moderation_status",
    submittedByUid: "submitted_by_uid",
    reviewedBy: "reviewed_by",
    reviewedAt: "reviewed_at",
    reviewNote: "review_note",
    titleLowercase: "title_lowercase",
    createdAt: "created_at"
  },
  playlists: {
    songIds: "song_ids",
    ownerId: "owner_id",
    ownerName: "owner_name",
    coverUrl: "cover_url",
    isPublic: "is_public",
    isCollaborative: "is_collaborative",
    collaboratorIds: "collaborator_ids",
    memberRoles: "member_roles",
    lastEditedBy: "last_edited_by",
    createdAt: "created_at",
    updatedAt: "updated_at"
  },
  listening_rooms: {
    hostId: "host_id",
    memberIds: "member_ids",
    maxMembers: "max_members",
    trackId: "track_id",
    trackTitle: "track_title",
    trackArtist: "track_artist",
    isPlaying: "is_playing",
    positionMs: "position_ms",
    updatedAtMs: "updated_at_ms",
    lastReactionEmoji: "last_reaction_emoji",
    lastReactionFrom: "last_reaction_from",
    reactionAtMs: "reaction_at_ms",
    isActive: "is_active",
    createdAt: "created_at",
    updatedAt: "updated_at"
  },
  blends: {
    memberIds: "member_ids",
    matchPercent: "match_percent",
    blendedSongIds: "blended_song_ids",
    dateKey: "date_key",
    updatedAt: "updated_at",
    notifyOnUpdate: "notify_on_update",
    allowMemberAdd: "allow_member_add",
    favoriteBy: "favorite_by",
    seenBy: "seen_by"
  }
};

function toSnakeCase(key) {
  return String(key)
    .replace(/([a-z0-9])([A-Z])/g, "$1_$2")
    .replace(/([A-Z]+)([A-Z][a-z])/g, "$1_$2")
    .toLowerCase();
}

function normalizeNotificationSettingsMap(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return raw;
  const map = {
    accountSecurity: "notif_account_security",
    newReleases: "notif_new_releases",
    premiumUpdates: "notif_premium_updates",
    systemAnnouncements: "notif_system_announcements"
  };
  const out = {};
  for (const [k, v] of Object.entries(raw)) {
    const target = map[k] || toSnakeCase(k);
    if (out[target] === undefined) {
      out[target] = v;
    }
  }
  return out;
}

function isMeaningful(value) {
  if (value === undefined || value === null) return false;
  if (typeof value === "string") return value.trim().length > 0;
  if (Array.isArray(value)) return value.length > 0;
  return true;
}

function buildNormalizedPatch(collectionId, data, deleteSentinel) {
  const keyMap = EXPLICIT_KEY_MAP[collectionId] || {};
  const patch = {};
  const reasons = [];

  for (const [rawKey, rawVal] of Object.entries(data)) {
    if (!/[A-Z]/.test(rawKey)) continue;

    // Xử lý riêng cờ legacy `isPremium` -> gộp vào `listening_tier` nếu chưa có
    if (collectionId === "users" && rawKey === "isPremium") {
      if (data.listening_tier === undefined && data.listeningTier === undefined) {
        patch.listening_tier = rawVal === true ? "premium" : "free";
      }
      patch[rawKey] = deleteSentinel;
      reasons.push(`drop legacy ${rawKey}`);
      continue;
    }

    const snakeKey = keyMap[rawKey] || toSnakeCase(rawKey);
    const existingSnake = patch[snakeKey] !== undefined ? patch[snakeKey] : data[snakeKey];

    let normalizedValue = rawVal;
    if (collectionId === "users" && snakeKey === "notification_settings") {
      normalizedValue = normalizeNotificationSettingsMap(rawVal);
    }

    if (
      existingSnake === undefined ||
      (!isMeaningful(existingSnake) && isMeaningful(normalizedValue))
    ) {
      patch[snakeKey] = normalizedValue;
    } else if (typeof existingSnake === "number" && typeof normalizedValue === "number" && normalizedValue > existingSnake) {
      patch[snakeKey] = normalizedValue;
    }

    patch[rawKey] = deleteSentinel;
    reasons.push(`${rawKey} -> ${snakeKey}`);
  }

  return { patch, reasons };
}

async function main() {
  const args = process.argv.slice(2);
  const isDryRun = args.includes("--dry-run");
  const keyArg = args.find((arg) => !arg.startsWith("--"));

  const db = initFirestore(__dirname, keyArg);
  const deleteSentinel = admin.firestore.FieldValue.delete();
  const targetCollections = Object.keys(EXPLICIT_KEY_MAP);

  let totalDocsScanned = 0;
  let totalDocsUpdated = 0;
  const operations = [];

  for (const colName of targetCollections) {
    const snap = await db.collection(colName).get();
    totalDocsScanned += snap.size;

    for (const doc of snap.docs) {
      const data = doc.data() || {};
      const { patch, reasons } = buildNormalizedPatch(colName, data, deleteSentinel);

      if (Object.keys(patch).length > 0) {
        totalDocsUpdated += 1;
        operations.push({
          ref: doc.ref,
          patch,
          label: `${colName}/${doc.id}: ${reasons.join(", ")}`
        });
      }

      // Đảm bảo user có `admin_roles` hoặc `adminRoles` được đồng bộ sang `user_roles/{uid}__{role}`
      if (colName === "users") {
        const rawRoles = Array.isArray(patch.admin_roles)
          ? patch.admin_roles
          : (Array.isArray(data.admin_roles) ? data.admin_roles : (Array.isArray(data.adminRoles) ? data.adminRoles : []));
        for (const r of rawRoles) {
          const cleanRole = String(r || "").trim().toLowerCase();
          if (!cleanRole || cleanRole === "user") continue;
          const roleDocId = `${doc.id}__${cleanRole}`;
          const roleRef = db.collection("user_roles").doc(roleDocId);
          operations.push({
            ref: roleRef,
            isMergeSet: true,
            patch: {
              user_id: doc.id,
              role_code: cleanRole,
              granted_by: "normalize_snake_case"
            },
            label: `sync user_roles/${roleDocId}`
          });
        }
      }
    }
  }

  console.log(`Đã quét ${totalDocsScanned} documents. Tìm thấy ${totalDocsUpdated} documents cần chuẩn hóa snake_case.`);
  for (const op of operations) {
    console.log(`  • ${op.label}`);
  }

  if (isDryRun) {
    console.log("\n[DRY-RUN] Chưa ghi dữ liệu lên Firestore.");
    return;
  }

  const BATCH_LIMIT = 400;
  for (let i = 0; i < operations.length; i += BATCH_LIMIT) {
    const chunk = operations.slice(i, i + BATCH_LIMIT);
    const batch = db.batch();
    for (const op of chunk) {
      if (op.isMergeSet) {
        batch.set(op.ref, op.patch, { merge: true });
      } else {
        batch.update(op.ref, op.patch);
      }
    }
    await batch.commit();
  }

  console.log(`\n✓ Hoàn tất chuẩn hóa ${totalDocsUpdated} documents sang snake_case trên Firestore.`);
}

main().catch((err) => {
  console.error("Lỗi chuẩn hóa snake_case Firestore:", err);
  process.exit(1);
});
