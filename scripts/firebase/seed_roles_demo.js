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
      displayName: "Demo Nghệ sĩ + Premium",
      listeningTier: "premium",
      isPremium: true,
      premiumUntil: admin.firestore.Timestamp.fromMillis(nowMs + 30 * ONE_DAY_MS),
      adminRoles: ["artist"],
      managedArtistIds: ["art_son_tung_m_tp"],
      accountStatus: "active",
      lockReason: ""
    },
    {
      uid: "demo_editor_free_01",
      email: "editor@grandsoniq.demo",
      displayName: "Demo Biên tập viên (Free)",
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
      displayName: "Demo Quản trị viên",
      listeningTier: "premium",
      isPremium: true,
      premiumUntil: admin.firestore.Timestamp.fromMillis(nowMs + 365 * ONE_DAY_MS),
      adminRoles: ["admin", "editor"],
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

    const docData = {
      uid,
      displayName: account.displayName,
      email: account.email,
      avatarUrl: "",
      listeningTier: account.listeningTier,
      isPremium: account.isPremium,
      premiumUntil: account.premiumUntil,
      adminRoles: account.adminRoles,
      managedArtistIds: account.managedArtistIds,
      accountStatus: account.accountStatus,
      lockReason: account.lockReason,
      lockedAt: account.lockedAt || null,
      settings: {
        audioQuality: account.listeningTier === "premium" ? "lossless" : "high",
        wifiOnlyDownload: true,
        dataSaver: false
      },
      createdAt: admin.firestore.Timestamp.fromMillis(nowMs)
    };

    await db.collection("users").doc(uid).set(docData, { merge: true });
    console.log(
      `✓ ${account.email} (uid=${uid}) -> tier=${account.listeningTier}, roles=[${account.adminRoles.join(",")}], status=${account.accountStatus}`
    );
  }

  await db.collection("app_config").doc("listening_tiers").set(
    {
      guestPreviewSeconds: 30,
      freeDailySkipLimit: 6,
      freeDailyAiPlaylistLimit: 2,
      premiumDailyAiPlaylistLimit: 20,
      freeAllowedQualities: ["normal"],
      premiumAllowedQualities: ["normal", "high", "lossless"],
      guestCanBrowseCatalog: true,
      freeCanUseBlend: true,
      freeCanJoinLiveJam: true,
      freeCanImportPlaylist: true,
      freeCanUseMusicDna: true,
      freeCanMultiDeviceSync: true,
      premiumCanCreateLiveJam: true,
      version: 1,
      updatedAt: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );
  console.log("✓ app_config/listening_tiers đã đồng bộ cấu hình hạn mức lên Firestore.");

  await db.collection("home_banners").doc("banner_demo_01").set(
    {
      id: "banner_demo_01",
      title: "Nhạc Việt Chọn Lọc 2026",
      subtitle: "Tuyển tập do Editor GrandSoniq biên tập",
      imageUrl: "",
      targetType: "playlist",
      targetId: "pl_top_vpop",
      priority: 10,
      isActive: true,
      updatedBy: "demo_editor_free_01",
      updatedAt: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );

  await db.collection("content_reports").doc("report_demo_01").set(
    {
      id: "report_demo_01",
      reporterUid: "demo_free_01",
      targetType: "comment",
      targetId: "cmt_001",
      reason: "Nội dung spam (Mẫu test Editor)",
      detail: "Báo cáo mẫu để kiểm thử quy trình xử lý báo cáo của Editor/Admin.",
      status: "open",
      resolutionNote: "",
      handledBy: "",
      createdAt: admin.firestore.Timestamp.fromMillis(nowMs),
      updatedAt: admin.firestore.Timestamp.fromMillis(nowMs)
    },
    { merge: true }
  );
  console.log("✓ Đã seed home_banners/banner_demo_01 và content_reports/report_demo_01.");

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
