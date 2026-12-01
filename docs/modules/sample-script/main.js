// Sample script module for Chassis (a fork of Mochy Music by realidkroo).
// Each function answers one job with the same JSON a server would send.
// A real module would get its songs with fetch(); this one keeps them in a list so it works offline,
// and keeps what you save, and your playlists, in storage (on the phone, for this module only).

const songs = [
  { id: "s1", title: "Blinding Lights", artist: "The Weeknd", duration: 200 },
  { id: "s2", title: "Levitating", artist: "Dua Lipa", duration: 203 },
  { id: "s3", title: "Bohemian Rhapsody", artist: "Queen", duration: 354 },
  { id: "s4", title: "Clocks", artist: "Coldplay", duration: 307 },
  { id: "s5", title: "Bad Guy", artist: "Billie Eilish", duration: 194 },
  { id: "s6", title: "Dancing Queen", artist: "ABBA", duration: 231 },
  { id: "s7", title: "Mr. Brightside", artist: "The Killers", duration: 222 },
  { id: "s8", title: "Shape of You", artist: "Ed Sheeran", duration: 234 },
];

// ---- what you saved: a list of ids, and your playlists, kept in storage ----

function load(key, empty) {
  try { return JSON.parse(storage.get(key)) || empty; } catch (e) { return empty; }
}
const savedIds = () => load("saved", []);
const myPlaylists = () => load("playlists", []);
const keep = (key, value) => storage.set(key, JSON.stringify(value));

// a song as an item on a shelf; "saved" fills its heart
function item(song) {
  return { id: song.id, kind: "song", title: song.title, subtitle: song.artist, playable: true, saved: savedIds().includes(song.id) };
}
const mix = () => ({ id: "all", kind: "playlist", title: "Everything", subtitle: songs.length + " songs", playable: true, saved: savedIds().includes("all") });
const playlistItem = (p) => ({ id: p.id, kind: "playlist", title: p.title, subtitle: p.songs.length + " songs", playable: p.songs.length > 0, saved: true });

// ---- the blocks ----

// Home: two shelves, and the last thing searched for (kept with storage)
function home(request) {
  const last = storage.get("lastSearch");
  const shelves = [
    { id: "picks", title: "Script picks", style: "list-grid", more: "all", items: songs.slice(0, 5).map(item) },
    { id: "mixes", title: "Script mixes", style: "row", items: [mix()] },
  ];
  if (last) shelves.push({ id: "again", title: "You searched for “" + last + "”", style: "list", items: matching(last).map(item) });
  return { shelves };
}

// Search: a static JSON file can't read the words, a script can
function find(request) {
  const found = matching(request.q);
  if (found.length === 0) return { shelves: [] };
  storage.set("lastSearch", request.q);
  return { shelves: [{ id: "found", title: "From the script", style: "list", items: found.map(item) }] };
}

function matching(words) {
  const q = String(words || "").toLowerCase().trim();
  return q ? songs.filter((s) => (s.title + " " + s.artist).toLowerCase().includes(q)) : [];
}

// Library: what you saved here, and your playlists
function library(request) {
  const liked = songs.filter((s) => savedIds().includes(s.id));
  const lists = myPlaylists().map(playlistItem);
  if (savedIds().includes("all")) lists.unshift(mix());
  const shelves = [];
  if (liked.length) shelves.push({ id: "liked", title: "Liked in the script", style: "list", items: liked.map(item) });
  if (lists.length) shelves.push({ id: "lists", title: "Playlists in the script", style: "row", items: lists });
  return { shelves };
}

// A page: the "Everything" mix, or one of your playlists
function page(request) {
  if (request.id === "all") {
    return {
      header: { title: "Everything", subtitle: songs.length + " songs", kind: "playlist", description: "From the sample script", playable: true, saved: savedIds().includes("all") },
      shelves: [{ id: "songs", title: "Everything", style: "list", items: songs.map(item) }],
    };
  }
  const mine = myPlaylists().find((p) => p.id === request.id);
  if (!mine) return null;
  return {
    header: { title: mine.title, subtitle: mine.songs.length + " songs", kind: "playlist", playable: mine.songs.length > 0, editable: true },
    shelves: [{ id: "songs", title: mine.title, style: "list", items: songsOf(mine).map(item) }],
  };
}

const songsOf = (p) => p.songs.map((id) => songs.find((s) => s.id === id)).filter(Boolean);

// The songs a ticket plays
function tracks(request) {
  if (request.id === "all") return songs;
  const mine = myPlaylists().find((p) => p.id === request.id);
  if (mine) return songsOf(mine);
  return songs.filter((s) => s.id === request.id);
}

// Radio: songs not by the artist that just played, three at a time, then stop
function radio(request) {
  const start = Number(request.cursor || 0);
  const others = songs.filter((s) => s.artist !== request.artist);
  const next = others.slice(start, start + 3);
  return { tracks: next, cursor: start + 3 < others.length ? String(start + 3) : null };
}

// Saving and playlists: one function, the action says what to do
function edit(request) {
  const saved = savedIds();
  const lists = myPlaylists();
  const list = lists.find((p) => p.id === request.playlist);
  switch (request.action) {
    case "save":
      if (!saved.includes(request.id)) keep("saved", saved.concat(request.id));
      return { ok: true };
    case "unsave":
      keep("saved", saved.filter((id) => id !== request.id));
      return { ok: true };
    case "playlists":
      return { items: lists.map(playlistItem) };
    case "create": {
      const id = "pl-" + Date.now();
      keep("playlists", lists.concat({ id, title: request.title, songs: request.ids || [] }));
      return { ok: true, id };
    }
    case "add":
      if (!list) return { ok: false };
      list.songs = list.songs.concat(request.ids.filter((id) => !list.songs.includes(id)));
      keep("playlists", lists);
      return { ok: true };
    case "remove":
      if (!list) return { ok: false };
      list.songs = list.songs.filter((id) => !request.ids.includes(id));
      keep("playlists", lists);
      return { ok: true };
    case "rename":
      if (!list) return { ok: false };
      list.title = request.title;
      keep("playlists", lists);
      return { ok: true };
    case "delete":
      keep("playlists", lists.filter((p) => p.id !== request.playlist));
      return { ok: true };
  }
  return { ok: false };
}
