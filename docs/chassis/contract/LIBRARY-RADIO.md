# The Library and Radio blocks

Status: **built** on branch `proof/home-block`. Optional jobs, so the module api stays 3.

## Library

| Part | Where | What |
|---|---|---|
| Shape | `modules/api/.../module/Library.kt` | `LibraryRequest(kind, cursor)`, `LibraryModule.library(request): HomeResult` |
| App side | `app/.../blocks/LibraryBlock.kt` | asks every active module that adds `Library`, all at once, 10 s each; keeps the last answer to draw at once |
| Screen | `ui/blocks/ModuleLibraryShelves.kt` in `LibraryHomeScreen` (All tab) | under the person's own music; also shown when the phone's library is empty |
| Layout | `{ "type": "shelves", "from": "library" }` | any JSON page |
| Web modules | `WebModule.library` | `GET library?kind=&cursor` → the same JSON as `home` |
| Bridge | `"libraryShelves"` | module apps too |

**Why shelves again.** A library is lists of saved things, the same as Home. One shape, one
view, one set of styles. `kind` lets a tab ask for one kind later without a new shape.

**Saving and playlists** are their own job: [LIBRARY-EDITS.md](LIBRARY-EDITS.md).
**Not yet:** the Songs / Albums / Playlists tabs asking by `kind`.

## Radio

| Part | Where | What |
|---|---|---|
| Shape | `modules/api/.../module/Radio.kt` | `RadioRequest(seed: TrackQuery, seedRef, cursor)`, `RadioResult(tracks, cursor)`, `RadioModule` |
| App side | `app/.../blocks/RadioBlock.kt` | the seed's own module first, then the person's other radio modules in order; 15 s |
| Queue | `playback/queues/BlockRadioQueue.kt` | a module's songs, then its radio, through Mochy's own `continuesAsRadio` hook |
| Start | `PageBlock.queue(ref, title, shuffled)` | every module play goes through here (Home, pages, Search, shelves blocks) |
| Web modules | `WebModule.radio` | `GET radio?title&artist&album&isrc&duration&id&cursor` → `{"tracks":[...],"cursor"}` |
| Bridge | `"radio"` | module apps too |

**Why it plugs into the queue.** Mochy's player already asks a queue with `continuesAsRadio`
for more when it runs out, only with autoplay on, and falls back to its own radio when the
queue has nothing. So a module radio needs no new player code, follows the person's autoplay
switch, and can't leave the person in silence.

**When it stops:** no songs, no cursor, or the same cursor twice (a static file can't move
on). Songs already queued are skipped by the player, so a radio never loops.

**YouTube (row 4):** the built-in YouTube module is a radio module too: `radio(seed)` follows
YouTube's own radio for the seed's video id, a part at a time. The player's own queues (a song's
up next, album and playlist radio, "related") reach YouTube only through the module
(`YouTubeModule.current`, TEMPORARY, because queues aren't built by injection), so with the
module off they stop asking YouTube.

**Not yet:** "Start radio" from a song's menu.
