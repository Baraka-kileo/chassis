// Sample script module for Chassis (a fork of Mochy Music by realidkroo).
// Each function answers one job with the same JSON a server would send.
// A real module would get its songs with fetch(); this one keeps them in a list so it works offline.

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

// a song as an item on a shelf
function item(song) {
  return { id: song.id, kind: "song", title: song.title, subtitle: song.artist, playable: true };
}

// Home: two shelves, and the last thing searched for (kept with storage)
function home(request) {
  const last = storage.get("lastSearch");
  const shelves = [
    { id: "picks", title: "Script picks", style: "list-grid", more: "all", items: songs.slice(0, 5).map(item) },
    { id: "mixes", title: "Script mixes", style: "row", items: [{ id: "all", kind: "playlist", title: "Everything", subtitle: songs.length + " songs", playable: true }] },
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

// A page: the "Everything" mix
function page(request) {
  if (request.id !== "all") return null;
  return {
    header: { title: "Everything", subtitle: songs.length + " songs", kind: "playlist", description: "From the sample script", playable: true },
    shelves: [{ id: "songs", title: "Everything", style: "list", items: songs.map(item) }],
  };
}

// The songs a ticket plays
function tracks(request) {
  if (request.id === "all") return songs;
  return songs.filter((s) => s.id === request.id);
}

// Radio: songs not by the artist that just played, three at a time, then stop
function radio(request) {
  const start = Number(request.cursor || 0);
  const others = songs.filter((s) => s.artist !== request.artist);
  const next = others.slice(start, start + 3);
  return { tracks: next, cursor: start + 3 < others.length ? String(start + 3) : null };
}
