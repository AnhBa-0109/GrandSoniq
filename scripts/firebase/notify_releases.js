const dotenv = require("dotenv");
const path = require("path");
const { initFirestore } = require("./lib/helpers");
const {
  notifyNewSongById,
  notifyNewAlbumById,
  notifyRecentReleases,
  notifyUserById
} = require("./lib/releaseNotifier");

const BASE_DIR = __dirname;
dotenv.config({ path: path.join(BASE_DIR, ".env") });

function getArgValue(args, flag) {
  const eqPrefix = `${flag}=`;
  for (let i = 0; i < args.length; i += 1) {
    const current = args[i];
    if (current.startsWith(eqPrefix)) {
      return current.slice(eqPrefix.length).trim();
    }
    if (current === flag && i + 1 < args.length && !args[i + 1].startsWith("--")) {
      return args[i + 1].trim();
    }
  }
  return "";
}

function formatSummary(res) {
  return (
    `[${res.kind}] ${res.targetId} -> nghệ sĩ [${res.artistIds.join(", ")}] | ` +
    `followers=${res.followersMatched}, sent=${res.sent}, failed=${res.failed}, ` +
    `muted=${res.skippedMuted}, noToken=${res.skippedNoTokens}, dup=${res.skippedDuplicate}` +
    `${res.dryRun ? " (DRY-RUN)" : ""}`
  );
}

async function run() {
  const args = process.argv.slice(2);
  const dryRun = args.includes("--dry-run");
  const songId = getArgValue(args, "--song");
  const albumId = getArgValue(args, "--album");
  const uid = getArgValue(args, "--uid");
  const sinceRaw = getArgValue(args, "--since-minutes");
  const keyPath = getArgValue(args, "--key");

  const db = initFirestore(BASE_DIR, keyPath || undefined);
  const results = [];

  if (uid) {
    results.push(await notifyUserById(db, uid, { songId, albumId, dryRun }));
  } else {
    if (songId) {
      results.push(await notifyNewSongById(db, songId, { dryRun }));
    }
    if (albumId) {
      results.push(await notifyNewAlbumById(db, albumId, { dryRun }));
    }
    if (!songId && !albumId) {
      const sinceMinutes = sinceRaw ? Number(sinceRaw) : 60;
      const recent = await notifyRecentReleases(db, { sinceMinutes, dryRun });
      results.push(...recent);
    }
  }

  if (results.length === 0) {
    console.log("Không có bài hát hoặc album mới nào trong khoảng thời gian đã chọn.");
    return;
  }

  for (const item of results) {
    console.log(`✓ ${formatSummary(item)}`);
  }
}

run().catch((err) => {
  console.error("Lỗi notify_releases:", err?.message || err);
  process.exit(1);
});
