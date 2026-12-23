"use strict";

// Keep the last 168 hours of observations in a private, admin-only Firestore subcollection.
const HOUR = 3600000;
const DAY = 24 * HOUR;
const localDay = ms => new Date(ms + 7 * HOUR).toISOString().slice(0, 10);

function scoreWeek(snapshots, hours = snapshots.map((_, i) => i)) {
  if (snapshots.length < 2) return [];
  const result = [];
  const last = snapshots.at(-1);
  for (const [id, song] of last) {
    let delta = 0;
    let latest = 0;
    for (let i = 1; i < snapshots.length; i++) {
      const before = snapshots[i - 1].get(id)?.count;
      const after = snapshots[i].get(id)?.count;
      if (before == null || after == null || after < before) {
        delta = latest = 0;
      } else {
        delta += after - before;
        if (hours[i - 1] >= hours.at(-1) - 24) latest += after - before;
      }
    }
    if (delta > 0) result.push({ id, genre: song.genre, delta, latest });
  }
  return result.sort((a, b) => b.delta - a.delta || b.latest - a.latest ||
    (a.id < b.id ? -1 : a.id > b.id ? 1 : 0));
}

function appendSample(history, songs, now) {
  const hour = Math.floor(now / HOUR);
  const entries = history.filter(sample => sample.hour >= hour - 168);
  const last = entries.at(-1);
  if (last && last.at >= now) throw Error("Out-of-order sample");
  // During the first hour, keep the original baseline even if invoked again.
  if (last?.hour === hour && entries.length > 1) entries.pop();
  entries.push({ hour, at: now, counts: Array.from(songs, ([id, s]) => [id, s.count]) });
  return entries;
}

function comparisonRows(existing, now, saved) {
  const today = localDay(now);
  const yesterday = localDay(now - DAY);
  if (saved?.date === today) return saved;
  return { date: today, boards: Object.fromEntries(existing
    .filter(doc => doc.get("date") === yesterday)
    .map(doc => [doc.id, doc.get("rows")])) };
}

function rank(scored, yesterday = []) {
  const old = new Map(yesterday.map(({ id }, index) => [id, index + 1]));
  return scored.slice(0, 50).map(({ id }) => ({ id, previous: old.get(id) ?? null }));
}

function groupCharts(eligible) {
  const scopes = new Map([["global", eligible]]);
  for (const song of eligible) {
    if (!song.genre || song.genre.includes("/")) continue;
    const key = "genre_" + song.genre;
    if (!scopes.has(key)) scopes.set(key, []);
    scopes.get(key).push(song);
  }
  return scopes;
}

const tierFields = ["audio_url", "normal_url", "high_url", "lossless_url"];

function hasTierAudio(tier) {
  return tierFields.some(key => typeof tier[key] === "string" && tier[key].trim());
}

async function publish(projectId) {
  if (!/^[a-z][a-z0-9-]+$/.test(projectId)) throw Error("Invalid project ID");
  const admin = require("firebase-admin");
  admin.initializeApp({ projectId, credential: admin.credential.applicationDefault() });
  const db = admin.firestore();
  const charts = db.collection("weekly_charts");
  const state = charts.doc("global").collection("internal").doc("hourly");
  const saved = await state.get();
  const now = Date.now();
  const date = localDay(now);
  const snapshot = await db.collection("songs").select("play_count", "genre_id", "moderation_status",
    "release_at", "audio_url", "audio_urls").get();
  const songs = new Map();
  for (const doc of snapshot.docs) {
    const s = doc.data();
    if ((s.moderation_status ?? "approved") !== "approved" || s.release_at > now ||
        !Number.isSafeInteger(s.play_count ?? 0) || s.play_count < 0) continue;
    const genre = String(s.genre_id || "").trim().toLowerCase();
    const playable = [s.audio_url, ...Object.values(s.audio_urls || {})].some(url =>
      typeof url === "string" && url.trim());
    songs.set(doc.id, { count: s.play_count ?? 0, genre, playable });
  }
  if (!songs.size) throw Error("Empty song catalog");
  const history = appendSample(saved.exists ? JSON.parse(saved.get("samples")) : [], songs, now);
  const snapshots = history.slice(0, -1).map(sample => new Map(sample.counts.map(([id, count]) => [id, { count }])));
  const scored = scoreWeek([...snapshots, songs], history.map(sample => sample.hour));
  const missing = scored.filter(s => !songs.get(s.id).playable).map(s => s.id);
  const playable = new Set();
  for (let i = 0; i < missing.length; i += 30) {
    const tiers = await db.collection("song_audio_tiers")
      .where("song_id", "in", missing.slice(i, i + 30)).select("song_id", ...tierFields).get();
    for (const doc of tiers.docs) {
      if (hasTierAudio(doc.data())) playable.add(doc.get("song_id"));
    }
  }
  const eligible = scored.filter(s => songs.get(s.id).playable || playable.has(s.id));
  const scopes = groupCharts(eligible);
  const existing = await charts.get();
  const previous = comparisonRows(existing.docs, now, saved.data()?.comparison);
  const batch = db.batch();
  for (const doc of existing.docs) {
    if (doc.id.startsWith("genre_") && !scopes.has(doc.id)) scopes.set(doc.id, []);
  }
  if (scopes.size >= 500) throw Error("Too many scopes for a single publication batch");
  const payload = { samples: JSON.stringify(history), comparison: previous, updated_at: now };
  if (Buffer.byteLength(JSON.stringify(payload)) > 950000) throw Error("Split the hourly state before publishing");
  if (saved.exists) batch.update(state, payload, { lastUpdateTime: saved.updateTime });
  else batch.create(state, payload);
  for (const [key, entries] of scopes) {
    const rows = rank(entries, previous.boards[key]);
    batch.set(charts.doc(key), { date, rows, updated_at: now, window_start: history[0].at });
  }
  await batch.commit();
  console.log(JSON.stringify({ date, samples: history.length, songs: songs.size,
    scopes: scopes.size, ranked: scopes.get("global").length, updated: new Date(now).toISOString() }));
}

module.exports = { scoreWeek, rank, localDay, groupCharts, appendSample, comparisonRows, hasTierAudio };
if (require.main === module) {
  const [, , command, projectId] = process.argv;
  if (command !== "--publish" || !projectId) throw Error("Usage: node weekly-charts.js --publish PROJECT_ID");
  publish(projectId).catch(error => { console.error(error.message); process.exitCode = 1; });
}
