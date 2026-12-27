// Run against a local Firestore emulator only. See docs/21_TEST_THU_CONG_PLAYLIST.md.
const { readFileSync } = require("node:fs");
const { join } = require("node:path");
const { assertFails, assertSucceeds, initializeTestEnvironment } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, collection, query, where, writeBatch, serverTimestamp, documentId, runTransaction, setLogLevel } = require("firebase/firestore");

async function main() {
  const env = await initializeTestEnvironment({
    projectId: "demo-grandsoniq",
    firestore: { host: "127.0.0.1", port: 8197,
      rules: readFileSync(join(__dirname, "../../../firestore.rules"), "utf8") }
  });
  try {
    setLogLevel("silent");
    await env.clearFirestore();
    const [a, b, c] = ["owner", "friend", "other"].map(uid => env.authenticatedContext(uid).firestore());
    const guest = env.unauthenticatedContext().firestore();
    await env.withSecurityRulesDisabled(async context => {
      const db = context.firestore();
      for (const id of ["one", "two", "three", "four", "five", "six", "seven", "hidden"]) {
        await setDoc(doc(db, "songs", id), { moderation_status: id === "hidden" ? "pending" : "approved", submitted_by_uid: "other" });
      }
      for (const id of ["owner", "friend", "other"]) {
        await setDoc(doc(db, "users", id), { account_status: "active", roles: ["user"] });
      }
    });
    const ids = ["one", "two", "three", "four", "five", "six", "seven", "hidden"];
    const byId = query(collection(a, "songs"), where(documentId(), "in", ids));
    await assertFails(getDocs(byId));
    console.log("PASS mixed unfiltered query denied");
    const approved = await assertSucceeds(getDocs(query(collection(a, "songs"), where(documentId(), "in", ids.slice(0, 7)))));
    if (approved.size !== 7) throw Error("Expected all seven approved tracks");
    for (const id of ids.slice(0, 7)) await assertSucceeds(getDoc(doc(a, "songs", id)));
    await assertFails(getDoc(doc(a, "songs", "hidden")));
    console.log("PASS playlist containing approved and unavailable tracks");
    const settings = db => doc(db, "user_settings/owner");
    const visibility = db => doc(db, "profile_visibility/owner");
    const flags = { show_playlists:true, show_recent_songs:true, show_recent_artists:true, show_follow_lists:true };
    await assertSucceeds(getDoc(visibility(b)));
    console.log("PASS privacy default");
    await assertFails(getDoc(visibility(guest)));
    await assertFails(getDocs(collection(b, "profile_visibility")));
    await assertSucceeds(setDoc(settings(a), {language_code:"vi",show_playlists:false}));
    await assertFails(getDoc(settings(b)));
    await assertFails(getDoc(visibility(b)));
    await assertFails(setDoc(visibility(a), flags));
    await assertFails(setDoc(visibility(b), {...flags,show_playlists:false}));
    await assertFails(setDoc(visibility(a), {...flags,show_playlists:false,language_code:"vi"}));
    await assertSucceeds(setDoc(visibility(a), {...flags,show_playlists:false}));
    if ((await getDoc(visibility(b))).data().show_playlists !== false) throw Error("hidden playlists visible");
    await assertSucceeds(runTransaction(a, async tx => {
      await tx.get(settings(a));
      tx.set(settings(a), {show_playlists:true,show_follow_lists:false,updated_at:serverTimestamp()}, {merge:true});
      tx.set(visibility(a), {...flags,show_follow_lists:false});
    }));
    const visible = (await getDoc(visibility(b))).data();
    if (!visible.show_playlists || visible.show_follow_lists || Object.keys(visible).length !== 4)
      throw Error("Visibility projection mismatch");
    await assertSucceeds(updateDoc(settings(a), {show_playlists:false}));
    await assertFails(getDoc(visibility(b)));
    await assertFails(getDoc(settings(b)));
    console.log("PASS profile switches, owner-only writes, private settings and stale projection denied");
    const pl = db => doc(db, "playlists/p");
    const member = db => doc(db, "playlist_members/p__friend");
    const song = db => doc(db, "playlist_songs/p__one");
    const links = (db, name) => getDocs(query(collection(db, name), where("playlist_id", "==", "p")));
    const role = member_role => ({ user_id: "friend", playlist_id: "p", member_role });
    const create = writeBatch(a);
    create.set(pl(a), { owner_id: "owner", category: "user", is_public: false, is_collaborative: false });
    create.set(song(a), { playlist_id: "p", song_id: "one", position: 1 });
    create.set(doc(a, "playlist_members/p__owner"), { user_id: "owner", playlist_id: "p", member_role: "owner" });
    await assertSucceeds(create.commit());
    const ai = doc(a, "playlists/ai");
    const batch = writeBatch(a);
    batch.set(ai, { owner_id: "owner", category: "user", is_public: false, is_collaborative: false });
    ids.slice(0, 7).forEach((id, i) => batch.set(doc(a, "playlist_songs/ai__" + id),
      { playlist_id: "ai", song_id: id, position: i + 1, added_by: "owner" }));
    batch.set(doc(a, "playlist_members/ai__owner"), { user_id: "owner", playlist_id: "ai", member_role: "owner" });
    await assertSucceeds(batch.commit());
    for (const is_public of [true, false]) {
      await assertSucceeds(runTransaction(a, async tx => {
        const snap = await tx.get(ai);
        tx.update(ai, { is_public, is_collaborative: false, access_version: (snap.data().access_version || 0) + 1,
          updated_at: new Date(), last_edited_by: "owner" });
      }));
      const read = getDocs(query(collection(c, "playlist_songs"), where("playlist_id", "==", "ai")));
      if (is_public) await assertSucceeds(read); else await assertFails(read);
    }
    await assertSucceeds(getDocs(query(collection(a, "playlists"), where("owner_id", "==", "owner"))));
    console.log("PASS AI playlist owner transaction and visibility of seven tracks");
    await assertSucceeds(links(a, "playlist_members"));
    await assertSucceeds(links(a, "playlist_songs"));
    await assertSucceeds(updateDoc(pl(a), { is_public: true, updated_at: 100, last_edited_by: "owner" }));
    await assertSucceeds(getDoc(pl(guest)));
    await assertSucceeds(getDocs(query(collection(guest, "playlists"), where("is_public","==",true))));
    await assertSucceeds(getDocs(query(collection(a, "playlists"), where("owner_id","==","owner"))));
    await assertSucceeds(getDocs(query(collection(c, "playlist_members"),
        where("playlist_id","==","p"), where("user_id","==","other"))));
    await assertFails(setDoc(member(b), role("editor")));
    await assertSucceeds(links(guest, "playlist_songs"));
    await assertSucceeds(updateDoc(pl(a), { is_public: false }));
    console.log("PASS owner create, read, public and private");
    await assertFails(getDoc(pl(c)));
    await assertFails(links(c, "playlist_songs"));
    await assertFails(getDoc(song(c)));
    await assertFails(links(c, "playlist_members"));
    await assertFails(setDoc(member(b), role("editor")));
    console.log("PASS private relations");
    const grant = writeBatch(a);
    grant.update(pl(a), { access_version: 1, is_public: false });
    grant.set(member(a), role("listener"));
    await assertSucceeds(grant.commit());
    await assertSucceeds(getDoc(pl(b)));
    const myRole = db => getDocs(query(collection(db, "playlist_members"),
      where("playlist_id", "==", "p"), where("user_id", "==", "friend")));
    await assertSucceeds(myRole(b));
    await assertFails(myRole(c));
    await assertFails(links(b, "playlist_members"));
    await assertSucceeds(getDocs(query(collection(b, "playlist_songs"), where("playlist_id", "in", ["p"]))));
    await assertFails(setDoc(doc(b,"playlist_songs/p__two"),{playlist_id:"p",song_id:"two"}));
    await assertFails(updateDoc(member(a), { playlist_id: "another" }));
    await assertSucceeds(links(b, "playlist_songs"));
    await assertSucceeds(getDocs(query(collection(b, "playlist_members"), where("user_id", "==", "friend"))));
    await assertFails(updateDoc(member(b), { member_role: "editor" }));
    await assertFails(updateDoc(pl(b), { is_public: true }));
    await assertFails(deleteDoc(song(b)));
    await assertFails(updateDoc(song(b), { position: 2 }));
    await assertFails(getDoc(pl(c)));
    console.log("PASS restricted listener");
    const follows = (db, from, to) => setDoc(doc(db, "user_following_users", from+"~"+to),
      { follower_uid: from, target_uid: to, created_at: serverTimestamp() });
    const friends = db => getDocs(query(collection(db, "playlists"), where("owner_id","==","owner"),
      where("friends_only","==",true), where("is_public","==",false)));
    await assertSucceeds(updateDoc(pl(a), {friends_only:true}));
    await assertFails(getDoc(pl(b)));
    await assertSucceeds(follows(c, "other", "owner"));
    await assertFails(getDoc(pl(c)));
    await assertFails(links(c, "playlist_songs"));
    await assertFails(friends(c));
    await assertSucceeds(follows(a, "owner", "other"));
    if ((await assertSucceeds(friends(c))).size !== 1) throw Error("Mutual profile query");
    await assertSucceeds(getDoc(pl(c)));
    await assertSucceeds(links(c, "playlist_songs"));
    await assertFails(updateDoc(song(c), {position:8}));
    await assertFails(updateDoc(pl(c), {is_public:true}));
    await assertFails(getDoc(pl(guest)));
    await assertSucceeds(deleteDoc(doc(c,"user_following_users/other~owner")));
    await assertFails(getDoc(pl(c)));
    await assertFails(links(c, "playlist_songs"));
    await assertSucceeds(updateDoc(pl(a), {friends_only:false}));
    console.log("PASS mutual friends, profile query, one-sided follow and revoked friendship");
    const initial = writeBatch(a);
    initial.set(doc(a, "playlists/selected"), {owner_id: "owner", is_public: false,
      access_version: 1, friends_only: false});
    initial.set(doc(a, "playlist_members/selected__friend"), {...role("listener"), playlist_id:"selected"});
    initial.set(doc(a, "playlist_songs/selected__one"), {playlist_id:"selected", song_id:"one"});
    await assertSucceeds(initial.commit());
    await assertSucceeds(getDoc(doc(b,"playlist_songs/selected__one")));
    await assertFails(getDoc(doc(c,"playlists/selected")));
    const invalid = writeBatch(a);
    invalid.set(doc(a,"playlists/reject"), {owner_id:"owner",is_public:false});
    invalid.set(doc(a,"playlist_members/reject__friend"), {...role("owner"),playlist_id:"reject"});
    await assertFails(invalid.commit());
    await env.withSecurityRulesDisabled(async ctx => {
      if ((await getDoc(doc(ctx.firestore(),"playlists/reject"))).exists()) throw Error("Partial creation");
    });
    console.log("PASS atomic limited creation and invalid role rollback");
    const group = ["g1", "g2", "g3", "g4", "g5"];
    for (const id of group) {
      const add = writeBatch(a);
      add.set(doc(a, "playlists", id), { owner_id: "owner", is_public: false });
      add.set(doc(a, "playlist_members", id + "__friend"), { ...role("editor"), playlist_id: id });
      add.set(doc(a, "playlist_songs", id + "__one"), { playlist_id: id, song_id: "one" });
      await assertSucceeds(add.commit());
    }
    const tracks = db => getDocs(query(collection(db, "playlist_songs"), where("playlist_id", "in", group)));
    if ((await assertSucceeds(tracks(b))).size !== 5) throw Error("Missing authorized playlist tracks");
    await assertFails(tracks(c));
    console.log("PASS five private playlists in player picker");
    await assertSucceeds(updateDoc(member(a), { member_role: "editor" }));
    await assertSucceeds(updateDoc(song(b), { position: 2 }));
    await assertSucceeds(updateDoc(pl(b), { updated_at: 200, last_edited_by: "friend" }));
    await assertFails(updateDoc(pl(b), { name: "renamed" }));
    await assertFails(updateDoc(pl(b), { is_public: true }));
    await assertFails(updateDoc(pl(b), { cover_url: "other" }));
    await assertFails(updateDoc(song(b), { playlist_id: "another" }));
    await assertFails(deleteDoc(pl(b)));
    await assertSucceeds(updateDoc(member(a), { member_role: "listener" }));
    await assertFails(updateDoc(song(b), { position: 3 }));
    const revoke = writeBatch(a);
    revoke.update(pl(a), { is_public: false, access_version: 2, last_edited_by: "owner" });
    revoke.delete(member(a));
    await assertSucceeds(revoke.commit());
    if (!(await assertSucceeds(myRole(b))).empty) throw Error("Revoked role still visible");
    await assertFails(getDoc(pl(b)));
    await assertFails(getDoc(song(b)));
    console.log("PASS editor, downgrade and revocation");
    await assertSucceeds(updateDoc(pl(a), { member_roles: { friend: "editor" }, collaborator_ids: ["friend"] }));
    await assertFails(getDoc(pl(b)));
    await assertFails(getDoc(song(b)));
    await assertFails(updateDoc(pl(a), { owner_id: "other" }));
    const cleanup = writeBatch(a);
    cleanup.delete(song(a));
    cleanup.delete(doc(a, "playlist_members/p__owner"));
    cleanup.delete(pl(a));
    await assertSucceeds(cleanup.commit());
    console.log("PASS revoked legacy access and owner cleanup");
    await assertSucceeds(getDoc(doc(guest, "weekly_charts/global")));
    await assertFails(getDoc(doc(a, "weekly_charts/global/internal/hourly")));
    await assertSucceeds(getDocs(query(collection(a, "user_following_publishers"), where("user_id","==","owner"))));
    console.log("PASS weekly charts and publisher reads");
  } finally {
    await env.cleanup();
  }
}
main().catch(error => { console.error(error); process.exitCode = 1; });
