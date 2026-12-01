// "Only in Chassis" script, a copy of the showcase script. Chassis is a fork of Mochy Music by realidkroo (GPL-3.0).
// One small JavaScript file answers every block: Home, Search, Library, pages, play, radio,
// and saving and playlists. It reads the module's own settings (theme and mood), so changing a
// setting on the module's page changes what Home shows.
// A real module would get its songs with fetch(); this one keeps them in a list, so it works offline.

const songs = [
  { id: "s1", title: "Blinding Lights", artist: "The Weeknd", album: "After Hours", genre: "pop", duration: 200 },
  { id: "s2", title: "Levitating", artist: "Dua Lipa", album: "Future Nostalgia", genre: "pop", duration: 203 },
  { id: "s3", title: "Bohemian Rhapsody", artist: "Queen", album: "A Night at the Opera", genre: "rock", duration: 354 },
  { id: "s4", title: "Clocks", artist: "Coldplay", album: "A Rush of Blood to the Head", genre: "chill", duration: 307 },
  { id: "s5", title: "Bad Guy", artist: "Billie Eilish", album: "When We All Fall Asleep", genre: "pop", duration: 194 },
  { id: "s6", title: "Dancing Queen", artist: "ABBA", album: "Arrival", genre: "pop", duration: 231 },
  { id: "s7", title: "Mr. Brightside", artist: "The Killers", album: "Hot Fuss", genre: "rock", duration: 222 },
  { id: "s8", title: "Shape of You", artist: "Ed Sheeran", album: "Divide", genre: "pop", duration: 234 },
  { id: "s9", title: "Don't Stop Me Now", artist: "Queen", album: "Jazz", genre: "rock", duration: 209 },
  { id: "s10", title: "Yellow", artist: "Coldplay", album: "Parachutes", genre: "chill", duration: 269 },
  { id: "s11", title: "Ocean Eyes", artist: "Billie Eilish", album: "Don't Smile at Me", genre: "chill", duration: 200 },
  { id: "s12", title: "Smells Like Teen Spirit", artist: "Nirvana", album: "Nevermind", genre: "rock", duration: 301 },
];

const genres = { pop: "Pop", rock: "Rock", chill: "Chill" };
const themes = { sunset: "Sunset", ocean: "Ocean", forest: "Forest" };

// ---- the module's settings (from the manifest), with safe defaults ----

const theme = () => themes[settings.theme] ? settings.theme : "sunset";
const mood = () => genres[settings.mood] ? settings.mood : "all";
const moodSongs = () => mood() === "all" ? songs : songs.filter((s) => s.genre === mood());

// ---- what you saved, and your playlists, kept in storage (on the phone, for this module only) ----

function load(key, empty) {
  try { return JSON.parse(storage.get(key)) || empty; } catch (e) { return empty; }
}
const savedIds = () => load("saved", []);
const myPlaylists = () => load("playlists", []);
const keep = (key, value) => storage.set(key, JSON.stringify(value));
const isSaved = (id) => savedIds().includes(id);

// ---- items: what goes on a shelf ----

const songItem = (s) => ({ id: s.id, kind: "song", title: s.title, subtitle: s.artist, playable: true, saved: isSaved(s.id) });
const artists = () => [...new Set(songs.map((s) => s.artist))];
const artistId = (name) => "artist-" + name.toLowerCase().replace(/[^a-z0-9]+/g, "-");
const artistItem = (name) => ({ id: artistId(name), kind: "artist", title: name, subtitle: songs.filter((s) => s.artist === name).length + " songs", playable: true, saved: isSaved(artistId(name)) });
const mixItem = (g) => ({ id: "mix-" + g, kind: "playlist", title: genres[g] + " mix", subtitle: songs.filter((s) => s.genre === g).length + " songs", playable: true, saved: isSaved("mix-" + g) });
const allItem = () => ({ id: "all", kind: "playlist", title: "Everything", subtitle: songs.length + " songs", playable: true, saved: isSaved("all") });
// a page of 2,000 songs, to check that a long designed list scrolls smoothly
const BigListSize = 2000;
const bigListItem = () => ({ id: "two-thousand", kind: "playlist", title: "2,000 songs", subtitle: "Speed test", playable: true });
const bigList = () => Array.from({ length: BigListSize }, (_, i) => songs[i % songs.length]);
const playlistItem = (p) => ({ id: p.id, kind: "playlist", title: p.title, subtitle: p.songs.length + " songs", playable: p.songs.length > 0, saved: true });

// ---- the blocks ----

// Home: the theme names the shelves, the mood picks the songs. Four shelf styles at once.
function home(request) {
  const name = themes[theme()];
  const picks = moodSongs();
  const shelves = [
    { id: "hero", title: name + " mix of the day", style: "big-card", items: [mood() === "all" ? allItem() : mixItem(mood())] },
    { id: "picks", title: name + " picks" + (mood() === "all" ? "" : " · " + genres[mood()]), style: "list-grid", more: mood() === "all" ? "all" : "mix-" + mood(), items: picks.map(songItem) },
    { id: "mixes", title: "Mixes", style: "big-card", items: [allItem()].concat(Object.keys(genres).map(mixItem)) },
    { id: "moods", title: "Moods", style: "chips", items: Object.keys(genres).map(mixItem) },
    { id: "test", title: "Speed test", style: "row", items: [bigListItem()] },
    { id: "artists", title: "Artists", style: "round-row", items: artists().map(artistItem) },
  ];
  const last = storage.get("lastSearch");
  if (last) shelves.push({ id: "again", title: "You searched for “" + last + "”", style: "list", items: matching(last).map(songItem) });
  return { shelves };
}

// Search: songs, artists and mixes that match the words
function find(request) {
  const q = String(request.q || "").toLowerCase().trim();
  if (!q) return { shelves: [] };
  const found = matching(q);
  const foundArtists = artists().filter((a) => a.toLowerCase().includes(q));
  const foundMixes = Object.keys(genres).filter((g) => g.includes(q) || genres[g].toLowerCase().includes(q));
  const shelves = [];
  if (found.length) shelves.push({ id: "songs", title: "Songs", style: "list", items: found.map(songItem) });
  if (foundArtists.length) shelves.push({ id: "artists", title: "Artists", style: "round-row", items: foundArtists.map(artistItem) });
  if (foundMixes.length) shelves.push({ id: "mixes", title: "Mixes", style: "row", items: foundMixes.map(mixItem) });
  if (shelves.length) storage.set("lastSearch", request.q);
  return { shelves };
}

// Suggestions while typing: song and artist names that start with the words
function suggest(request) {
  const q = String(request.q || "").toLowerCase().trim();
  if (!q) return { suggestions: [] };
  const names = songs.map((s) => s.title).concat(artists());
  return { suggestions: names.filter((n) => n.toLowerCase().startsWith(q)).slice(0, 6) };
}

function matching(words) {
  const q = String(words || "").toLowerCase().trim();
  return q ? songs.filter((s) => (s.title + " " + s.artist + " " + s.album + " " + s.genre).toLowerCase().includes(q)) : [];
}

// Library: what you saved here, by kind, and your playlists
function library(request) {
  const saved = savedIds();
  const likedSongs = songs.filter((s) => saved.includes(s.id));
  const followed = artists().filter((a) => saved.includes(artistId(a)));
  const lists = myPlaylists().map(playlistItem)
    .concat([allItem()].concat(Object.keys(genres).map(mixItem)).filter((m) => saved.includes(m.id)));
  const shelves = [];
  if (likedSongs.length) shelves.push({ id: "liked", title: "Liked in the showcase", style: "list", items: likedSongs.map(songItem) });
  if (lists.length) shelves.push({ id: "lists", title: "Playlists in the showcase", style: "row", items: lists });
  if (followed.length) shelves.push({ id: "artists", title: "Artists you follow", style: "round-row", items: followed.map(artistItem) });
  return { shelves };
}

// A page: a mix, an artist, or one of your own playlists (those you can rename and delete)
function page(request) {
  const id = String(request.id || "");
  if (id === "all") return mixPage("Everything", "Every song in the showcase", songs, "all");
  if (id === "two-thousand") return mixPage("2,000 songs", "A long list, to test smooth scrolling", bigList(), id);
  if (id.startsWith("mix-") && genres[id.slice(4)]) {
    const g = id.slice(4);
    return mixPage(genres[g] + " mix", "Only " + genres[g].toLowerCase() + " songs", songs.filter((s) => s.genre === g), id);
  }
  const name = artists().find((a) => artistId(a) === id);
  if (name) {
    const theirs = songs.filter((s) => s.artist === name);
    const others = artists().filter((a) => a !== name).slice(0, 4);
    return {
      header: { title: name, subtitle: theirs.length + " songs", kind: "artist", description: "An artist page answered by the script", playable: true, saved: isSaved(id) },
      shelves: [
        { id: "top", title: "Top songs", style: "list", items: theirs.map(songItem) },
        { id: "more", title: "More artists", style: "round-row", items: others.map(artistItem) },
      ],
    };
  }
  const mine = myPlaylists().find((p) => p.id === id);
  if (!mine) return null;
  return {
    header: { title: mine.title, subtitle: mine.songs.length + " songs", kind: "playlist", playable: mine.songs.length > 0, editable: true },
    shelves: [{ id: "songs", title: mine.title, style: "list", items: songsOf(mine).map(songItem) }],
  };
}

function mixPage(title, description, list, id) {
  return {
    header: { title, subtitle: list.length + " songs", kind: "playlist", description, playable: true, saved: isSaved(id) },
    shelves: [{ id: "songs", title, style: "list", items: list.map(songItem) }],
  };
}

const songsOf = (p) => p.songs.map((id) => songs.find((s) => s.id === id)).filter(Boolean);

// The songs a ticket plays
function tracks(request) {
  const id = String(request.id || "");
  if (id === "all") return songs;
  if (id === "two-thousand") return bigList().slice(0, 200);
  if (id.startsWith("mix-")) return songs.filter((s) => "mix-" + s.genre === id);
  const name = artists().find((a) => artistId(a) === id);
  if (name) return songs.filter((s) => s.artist === name);
  const mine = myPlaylists().find((p) => p.id === id);
  if (mine) return songsOf(mine);
  return songs.filter((s) => s.id === id);
}

// Radio: songs of the same kind as the one that played, then the rest, three at a time
function radio(request) {
  const start = Number(request.cursor || 0);
  const seed = songs.find((s) => s.title === request.title || s.id === request.id);
  const others = songs.filter((s) => !seed || s.id !== seed.id);
  const order = seed ? others.filter((s) => s.genre === seed.genre).concat(others.filter((s) => s.genre !== seed.genre)) : others;
  const next = order.slice(start, start + 3);
  return { tracks: next, cursor: start + 3 < order.length ? String(start + 3) : null };
}

// Saving and playlists: one function, the action says what to do
function edit(request) {
  const saved = savedIds();
  const lists = myPlaylists();
  const list = lists.find((p) => p.id === request.playlist);
  const title = String(request.title || "").trim().slice(0, 150);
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
      if (!title) return { ok: false };
      const id = "pl-" + Date.now();
      keep("playlists", lists.concat({ id, title, songs: request.ids || [] }));
      return { ok: true, id };
    }
    case "add":
      if (!list) return { ok: false };
      list.songs = list.songs.concat((request.ids || []).filter((id) => !list.songs.includes(id)));
      keep("playlists", lists);
      return { ok: true };
    case "remove":
      if (!list) return { ok: false };
      list.songs = list.songs.filter((id) => !(request.ids || []).includes(id));
      keep("playlists", lists);
      return { ok: true };
    case "rename":
      if (!list || !title) return { ok: false };
      list.title = title;
      keep("playlists", lists);
      return { ok: true };
    case "delete":
      keep("playlists", lists.filter((p) => p.id !== request.playlist));
      return { ok: true };
  }
  return { ok: false };
}
