# The Search block and the shelves page block

Status: **built** on branch `proof/home-block`. Optional jobs, so the module api stays 3.

## Search

| Part | Where | What |
|---|---|---|
| Shape | `modules/api/.../module/Search.kt` | `SearchRequest(query, chip, cursor)`, `SearchModule.search(request): HomeResult` |
| App side | `app/.../blocks/SearchBlock.kt` | asks every active module that adds `Search`, all at once, 8 s each |
| Screen | `ui/screens/search/OnlineSearchResult.kt` | module shelves first, then the built-in (YouTube) results |
| Web modules | `WebModule.search` | `GET find?q=&cursor&chip` → the same JSON as `home` |
| Bridge | `Wire.searchRequestToJson`, `ModuleSide "searchShelves"` | so a module app (APK) can search too |

**Why the answer is `HomeResult`.** A search answer is shelves (songs, albums, artists,
playlists), the same as Home. One shape means one parser, one view and one set of styles. A
module that fills Home already knows how to fill Search.

**Why `find` and not `search`.** A web module's `search` resource already exists in Mochy:
an audio source answers it to find one song to play. Reusing the name would make an old
source module look like a search module.

**Safety and the person's settings.** Same helper as Home (`blocks/AskModules.kt`): a slow or
failing module only loses its own shelves; every ticket is stamped with its module; explicit
items go when the person hides explicit songs; a look's `shelfStyles` apply.

## The shelves page block

`{ "type": "shelves", "from": "home" | "page" | "search", ... }` in any module page
(`modules/skin/ModuleSkin.kt` → `PageBlock.Shelves`, drawn by
`ui/screens/settings/modules/ModulePageShelves.kt`).

This is where **layout meets data** (ENGINEERING.md, section 4, step 1). A look takes over
`home` with Mochy's existing `"replaces": ["home"]` and puts module shelves where it wants.
The look says where and how; the modules the person turned on say what.

| Field | Range | Default |
|---|---|---|
| `from` | `home`, `page`, `search` | `home` |
| `module`, `id` | needed for `page` | — |
| `query` | needed for `search`; placeholders like `{nowArtist}` | — |
| `modules`, `shelves` | up to 20 ids, 80 chars each | all |
| `limit` | 1–30 | 12 |
| `lines` | 1–30 | 6 |
| `captions` | true/false | false |
| `empty` | text | none |

A block that misses what it needs is skipped, like every other unknown or broken block.

## Not done yet

- `cursor` ("load more") and `chips` in Search and in the shelves block.
- Module results under the song/album/artist filter tabs (they only show in the summary).
- Shelves in a page are drawn with chassis's covers and song lines, not with the page's glass.
