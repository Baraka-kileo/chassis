# The Search block and the shelves page block

Status: **built** on branch `proof/home-block`. Optional jobs, so the module api stays 3.

## Search

| Part | Where | What |
|---|---|---|
| Shape | `modules/api/.../module/Search.kt` | `SearchRequest(query, chip, cursor)`, `SearchModule.search(request): HomeResult` |
| App side | `app/.../blocks/SearchBlock.kt` | asks every active module that adds `Search`, all at once, 8 s each |
| Screen | `ui/screens/search/OnlineSearchResult.kt` | module shelves first, then YouTube's results (from the YouTube module). Under a filter tab, the modules' items of that kind, with load more |
| Filters | `SearchRequest.chip` | the app's filters are kinds of item (`song`, `album`, `artist`, `playlist`, `video`). A module that can't filter ignores it; the app keeps only items of that kind |
| Load more | `SearchBlock.page(query, chip, cursors)` | asks only the modules whose last answer had a `cursor` |
| Suggestions | `SearchSuggestModule.suggestions(query)` | its own optional job; `SearchBlock.suggestions` asks every module at once, 2.5 s each, 10 at most, no repeats. Web: `GET suggest?q=` → `{"suggestions": [...]}`; script: `suggest(request)`; bridge: `"suggestions"` |
| YouTube | `modules/builtin/YouTubeModule.kt` | YouTube's results and suggestions come from its module (row 2). Its setting "Fill Search" turns only its Search off. The screen still draws them with YouTube's own rows (TEMPORARY, like LegacyItems) |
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

**Why filters are kinds of item.** Every service can say "this is a song" or "this is an
artist", but each names its filters differently. With kinds, one row of filter tabs works for
every module, and a module that can't filter still fits.

## Not done yet

- `cursor` ("load more") in the shelves page block.
- Shelves in a page are drawn with chassis's covers and song lines, not with the page's glass.
