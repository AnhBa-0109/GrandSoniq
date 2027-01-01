// npx firebase-tools emulators:exec --project demo-grandsoniq-presence --only auth,database "node scripts/firebase/test-listening-presence-rules.js"
const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");

const project = "demo-grandsoniq-presence";
const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
const dbHost = process.env.FIREBASE_DATABASE_EMULATOR_HOST;
assert.match(authHost || "", /^(?:127\.0\.0\.1|localhost):\d+$/);
assert.match(dbHost || "", /^(?:127\.0\.0\.1|localhost):\d+$/);
assert.equal(process.env.GCLOUD_PROJECT, project);

async function testAccount() {
  const response = await fetch(`http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      email: `${randomUUID()}@example.test`,
      password: "DemoPassword1!",
      returnSecureToken: true
    })
  });
  assert.ok(response.ok);
  const { localId: uid, idToken } = await response.json();
  assert.ok(uid && idToken);
  return { uid, idToken };
}

async function request(actor, method, path, data, allowed = true) {
  const url = new URL(`http://${dbHost}/${path}.json`);
  url.searchParams.set("ns", `${project}-default-rtdb`);
  if (actor) url.searchParams.set("auth", actor.idToken);
  const response = await fetch(url, {
    method,
    headers: { "Content-Type": "application/json" },
    body: data === undefined ? undefined : JSON.stringify(data)
  });
  const result = await response.json();
  if (allowed) assert.ok(response.ok, `${method} ${path}: ${response.status} ${JSON.stringify(result)}`);
  else assert.ok([401, 403].includes(response.status), `${method} ${path}: expected denial, got ${response.status}`);
  return result;
}

async function main() {
  const [host, friend, stranger] = await Promise.all(Array.from({ length: 3 }, testAccount));
  const presence = `listening_presence/${host.uid}`;
  const session = `${presence}/session`;
  const privacy = `presence_privacy/${host.uid}`;
  const outgoing = `presence_follows/${host.uid}/${friend.uid}`;
  const incoming = `presence_follows/${friend.uid}/${host.uid}`;
  const timestamp = Date.now() - 1_000;
  const playing = { song_id: "song_123", updated_at: timestamp };
  await request(host, "PUT", session, playing, false);
  await request(host, "PUT", privacy, { private: false, updated_at: timestamp });
  await request(friend, "PUT", outgoing, true, false);
  await request(friend, "PUT", session, playing, false);
  await request(host, "PUT", session, playing);
  await request(host, "PUT", outgoing, true);
  await request(friend, "GET", presence, undefined, false);
  await request(friend, "PUT", incoming, true);
  assert.equal((await request(friend, "GET", presence)).session.song_id, playing.song_id);
  await request(stranger, "GET", presence, undefined, false);
  await request(null, "GET", presence, undefined, false);

  await request(host, "PUT", privacy, { private: true, updated_at: timestamp + 1 }, false);
  await request(host, "PATCH", "", {
    [privacy]: { private: true, updated_at: timestamp + 1 },
    [presence]: null
  });
  assert.equal(await request(friend, "GET", presence), null);
  await request(host, "PUT", session, playing, false);
  await request(host, "PUT", privacy, { private: false, updated_at: timestamp }, false);

  await request(host, "PUT", privacy, { private: false, updated_at: timestamp + 2 });
  await request(host, "PUT", session, playing);
  await request(friend, "DELETE", incoming);
  await request(friend, "GET", presence, undefined, false);
  console.log("RTDB listening presence rules passed.");
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
