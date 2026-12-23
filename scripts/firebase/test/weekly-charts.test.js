const test = require("node:test");
const assert = require("node:assert/strict");
const { scoreWeek, rank, localDay, groupCharts, appendSample, comparisonRows, hasTierAudio } = require("../weekly-charts");

test("audio tiers accept single and grouped URLs and ignore empty values", () => {
  for (const field of ["audio_url", "normal_url", "high_url", "lossless_url"]) {
    assert.equal(hasTierAudio({ [field]: "track.mp3" }), true);
  }
  assert.equal(hasTierAudio({ normal_url: " ", high_url: null, audio_url: 3 }), false);
});

test("seven days, Vietnam midnight, no credit for initial totals or resets", () => {
  assert.equal(localDay(Date.parse("2026-12-21T17:00:00Z")), "2026-12-22");
  const days = Array.from({ length: 8 }, (_, i) => new Map([
    ["old", { count: 10000 + i }],
    ["new", { count: 2 * i }],
    ["reset", { count: i === 7 ? 0 : 125 }],
    ["inactive", { count: 700 }],
    ["late", { count: i === 7 ? 7 : 0 }]
  ]));
  days[7].set("import", { count: 9000 });
  assert.deepEqual(scoreWeek([days[0]]), []);
  assert.deepEqual(scoreWeek(days).map(s => s.id), ["new", "late", "old"]);
});

test("sort the whole genre before taking 50, compare against yesterday beyond preview", () => {
  const days = Array.from({ length: 8 }, (_, i) =>
    new Map(Array.from({ length: 80 }, (_, j) => [String(j), { count: i * (j + 1), genre: "pop" }])));
  const rows = rank(scoreWeek(days), Array.from({ length: 7 }, (_, j) => ({ id: String(73 + j) })));
  assert.equal(rows.length, 50);
  assert.deepEqual(rows[0], { id: "79", previous: 7 });
  assert.equal(rows[6].previous, 1);
  assert.equal(rows[7].previous, null);
  assert.equal(rows[49].id, "30");
});

test("genre ranking does not truncate the global list before filtering", () => {
  const all = Array.from({ length: 80 }, (_, i) => ({
    id: String(i), genre: i < 60 ? "dance" : "rock"
  }));
  const charts = groupCharts(all);
  assert.equal(rank(charts.get("global")).length, 50);
  assert.equal(rank(charts.get("genre_rock"))[0].id, "60");
  assert.equal(rank(charts.get("genre_rock")).length, 20);
});

test("first hour counts only increases and re-runs never inflate the score", () => {
  const sample = count => new Map([["a", { count }]]);
  let rows = appendSample([], sample(100), 1);
  rows = appendSample(rows, sample(105), 2);
  rows = appendSample(rows, sample(106), 3);
  assert.equal(rows.length, 2);
  assert.equal(scoreWeek([sample(100), sample(106)])[0].delta, 6);
  for (let i = 1; i <= 170; i++) rows = appendSample(rows, sample(106 + i), 3600000 * i);
  assert.equal(rows.length, 169);
  assert.equal(rows[0].hour, 2);
});

test("intraday updates compare with the last board from yesterday", () => {
  const now = Date.parse("2026-12-22T03:00:00Z");
  const prev = comparisonRows([{ id: "global", get: k => k === "date" ? "2026-12-21" : [{id:"a"}] }], now);
  assert.deepEqual(comparisonRows([], now + 3600000, prev).boards.global, [{id:"a"}]);
  assert.deepEqual(comparisonRows([], now + 86400000, prev).boards, {});
});

test("two samples a day preserve a rolling week and a 24-hour tie breaker", () => {
  const samples = Array.from({length: 15}, (_, i) => new Map([
    ["a", {count: i ? 10 : 0}],
    ["b", {count: i === 14 ? 10 : 0}]
  ]));
  const result = scoreWeek(samples, samples.map((_, i) => i * 12));
  assert.deepEqual(result.map(row => [row.id, row.delta, row.latest]), [["b", 10, 10], ["a", 10, 0]]);
});
