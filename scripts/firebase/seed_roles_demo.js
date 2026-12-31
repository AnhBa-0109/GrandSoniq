const { admin, initFirestore } = require("./lib/helpers");

const DEMO_PASSWORD = "GrandSoniq@123";
const ONE_DAY_MS = 24 * 60 * 60 * 1000;

function buildDemoRoleDefinitions(nowMs) {
  return [
    {
      uid: "demo_free_01",
      email: "free@grandsoniq.demo",
      displayName: "Demo Người nghe Free",
      listeningTier: "free",
      isPremium: false,
      premiumUntil: null,
      adminRoles: [],
      managedArtistIds: [],
      accountStatus: "active",
      lockReason: ""
    },
    {
      uid: "demo_premium_01",
      email: "premium@grandsoniq.demo",
      displayName: "Demo Người nghe Premium",
      listeningTier: "premium",
      isPremium: true,
      premiumUntil: admin.firestore.Timestamp.fromMillis(nowMs + 30 * ONE_DAY_MS),
      adminRoles: [],
      managedArtistIds: [],
      accountStatus: "active",
      lockReason: ""
    },
    {
      uid: "demo_artist_premium_01",
      email: "artist.premium@grandsoniq.demo",
      displayName: "GrandSoniq",
      listeningTier: "premium",
      isPremium: true,
      premiumUntil: admin.firestore.Timestamp.fromMillis(nowMs + 30 * ONE_DAY_MS),
      adminRoles: ["publisher"],
      managedArtistIds: ["art_son_tung_m_tp"],
      accountStatus: "active",
      lockReason: ""
    },
    {
      uid: "demo_editor_free_01",
      email: "editor@grandsoniq.demo",
      displayName: "Biên tập viên GrandSoniq",
      listeningTier: "free",
      isPremium: false,
      premiumUntil: null,
      adminRoles: ["editor"],
      managedArtistIds: [],
      accountStatus: "active",
      lockReason: ""
    },
    {
      uid: "demo_admin_01",
      email: "admin@grandsoniq.demo",
      displayName: "Quản trị viên GrandSoniq",
      listeningTier: "premium",
      isPremium: true,
      premiumUntil: admin.firestore.Timestamp.fromMillis(nowMs + 365 * ONE_DAY_MS),
      adminRoles: ["admin"],
      managedArtistIds: [],
      accountStatus: "active",
      lockReason: ""
    },
    {
      uid: "demo_expired_01",
      email: "expired@grandsoniq.demo",
      displayName: "Demo Premium Hết hạn",
      listeningTier: "premium",
      isPremium: true,
      premiumUntil: admin.firestore.Timestamp.fromMillis(nowMs - 7 * ONE_DAY_MS),
      adminRoles: [],
      managedArtistIds: [],
      accountStatus: "active",
      lockReason: ""
    },
    {
      uid: "demo_locked_01",
      email: "locked@grandsoniq.demo",
      displayName: "Demo Tài khoản Bị khóa",
      listeningTier: "free",
      isPremium: false,
      premiumUntil: null,
      adminRoles: [],
      managedArtistIds: [],
      accountStatus: "locked",
      lockReason: "Tài khoản vi phạm điều khoản sử dụng (Demo)",
      lockedAt: admin.firestore.Timestamp.fromMillis(nowMs - 2 * ONE_DAY_MS)
    }
  ];
}

async function upsertDemoAuthUser(authClient, account) {
  try {
    const existing = await authClient.getUserByEmail(account.email);
    await authClient.updateUser(existing.uid, {
      password: DEMO_PASSWORD,
      displayName: account.displayName,
      emailVerified: true,
      disabled: false
    });
    return existing.uid;
  } catch (err) {
    if (err.code !== "auth/user-not-found") {
      throw err;
    }
    try {
      const created = await authClient.createUser({
        uid: account.uid,
        email: account.email,
        password: DEMO_PASSWORD,
        displayName: account.displayName,
        emailVerified: true,
        disabled: false
      });
      return created.uid;
    } catch (createErr) {
      if (createErr.code === "auth/uid-already-exists") {
        await authClient.updateUser(account.uid, {
          email: account.email,
          password: DEMO_PASSWORD,
          displayName: account.displayName,
          emailVerified: true,
          disabled: false
        });
        return account.uid;
      }
      throw createErr;
    }
  }
}

async function main() {
  const args = process.argv.slice(2);
  const isDryRun = args.includes("--dry-run");
  const keyArg = args.find((arg) => !arg.startsWith("--"));
  const nowMs = Date.now();
  const demoAccounts = buildDemoRoleDefinitions(nowMs);

  if (isDryRun) {
    console.log(`[DRY-RUN] Sẽ tạo/cập nhật ${demoAccounts.length} tài khoản demo (password: ${DEMO_PASSWORD}):`);
    demoAccounts.forEach((acc) => {
      console.log(
        `  • ${acc.email} | tier=${acc.listeningTier} | roles=[${acc.adminRoles.join(",")}] | status=${acc.accountStatus}`
      );
    });
    return;
  }

  const db = initFirestore(__dirname, keyArg);
  const authClient = admin.auth();

  for (const account of demoAccounts) {
    const uid = await upsertDemoAuthUser(authClient, account);
    await authClient.setCustomUserClaims(uid, {
      listeningTier: account.listeningTier,
      adminRoles: account.adminRoles,
      accountStatus: account.accountStatus
    });

    const isOrgOrStaff = account.adminRoles.some((role) =>
      ["publisher", "editor", "admin"].includes(role)
    );
    const docData = {
      uid,
      display_name: account.displayName,
      email: account.email,
      email_verified: true,
      email_verified_at: admin.firestore.Timestamp.fromMillis(nowMs),
      avatar_url: null,
      ...(isOrgOrStaff ? {} : { gender: "unspecified", birth_date: null }),
      onboarding_status: "completed",
      listening_tier: account.listeningTier,
      premium_activated_at: account.isPremium ? admin.firestore.Timestamp.fromMillis(nowMs) : null,
      premium_until: account.premiumUntil,
      admin_roles: account.adminRoles,
      managed_artist_ids: account.managedArtistIds,
      account_status: account.accountStatus,
      lock_reason: account.lockReason || null,
      locked_at: account.lockedAt || null,
      created_at: admin.firestore.Timestamp.fromMillis(nowMs)
    };

    await db.collection("users").doc(uid).set(docData, { merge: true });
    await db.collection("user_settings").doc(uid).set(
      {
        user_id: uid,
        language_code: "vi",
        audio_quality: account.listeningTier === "premium" ? "lossless" : "high",
        wifi_only_download: true,
        data_saver: false,
        notif_account_security: true,
        notif_new_releases: true,
        notif_premium_updates: true,
        notif_system_announcements: true,
        updated_at: admin.firestore.Timestamp.fromMillis(nowMs)
      },
      { merge: true }
    );
    for (const roleCode of account.adminRoles) {
      await db.collection("user_roles").doc(`${uid}__${roleCode}`).set(
        {
          user_id: uid,
          role_code: roleCode,
          granted_by: "seed_roles_demo",
          granted_at: admin.firestore.Timestamp.fromMillis(nowMs)
        },
        { merge: true }
      );
    }
    console.log(
      `✓ ${account.email} (uid=${uid}) -> tier=${account.listeningTier}, roles=[${account.adminRoles.join(",")}], status=${account.accountStatus}`
    );
  }

  await db.collection("tier_policies").doc("free").set(
    {
      tier_code: "free",
      preview_seconds: 30,
      daily_skip_limit: 6,
      daily_ai_playlist_limit: 2,
      can_create_live_jam: false,
      can_join_live_jam: true,
      can_use_music_dna: true,
      can_multi_device_sync: true,
      version: 1,
      updated_at: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );
  await db.collection("tier_policies").doc("premium").set(
    {
      tier_code: "premium",
      preview_seconds: null,
      daily_skip_limit: null,
      daily_ai_playlist_limit: 50,
      can_create_live_jam: true,
      can_join_live_jam: true,
      can_use_music_dna: true,
      can_multi_device_sync: true,
      version: 1,
      updated_at: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );
  console.log("✓ tier_policies/{free,premium} đã đồng bộ cấu hình hạn mức snake_case lên Firestore.");

  await db.collection("artists").doc("art_son_tung_m_tp").set(
    {
      id: "art_son_tung_m_tp",
      name: "Sơn Tùng M-TP",
      name_lowercase: "sơn tùng m-tp",
      owner_uid: "fvhP6cy9a6Y0BTkMbsY0aQVk22b2",
      updated_at: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );

  await db.collection("publishers").doc("pub_grandsoniq").set(
    {
      id: "pub_grandsoniq",
      name: "GrandSoniq",
      representative_uid: "demo_artist_premium_01",
      is_verified: true,
      status: "active",
      updated_at: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );

  await db.collection("home_banners").doc("banner_demo_01").set(
    {
      id: "banner_demo_01",
      title: "Nhạc Việt Chọn Lọc 2026",
      subtitle: "Tuyển tập do Editor GrandSoniq biên tập",
      image_url: "",
      target_type: "playlist",
      target_id: "pl_top_vpop",
      priority: 10,
      is_active: true,
      updated_by: "demo_editor_free_01",
      updated_at: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );

  await db.collection("feedback_reports").doc("report_demo_01").set(
    {
      id: "report_demo_01",
      user_id: "demo_free_01",
      category: "content",
      target_type: "comment",
      target_id: "cmt_001",
      title: "Nội dung spam (Mẫu test Editor)",
      content: "Báo cáo mẫu để kiểm thử quy trình xử lý báo cáo của Editor/Admin.",
      status: "open",
      resolution_note: "",
      handled_by: "",
      created_at: admin.firestore.Timestamp.fromMillis(nowMs),
      updated_at: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );
  console.log("✓ Đã seed home_banners/banner_demo_01 và feedback_reports/report_demo_01 (snake_case).");

  console.log(`\nHoàn tất tạo ${demoAccounts.length} tài khoản demo trên Firebase Auth & Firestore.`);
  console.log(`Mật khẩu dùng chung để test: ${DEMO_PASSWORD}`);
}

if (require.main === module) {
  main().catch((err) => {
    console.error("Lỗi seed tài khoản demo phân quyền:", err);
    process.exit(1);
  });
}

module.exports = {
  DEMO_PASSWORD,
  buildDemoRoleDefinitions
};
