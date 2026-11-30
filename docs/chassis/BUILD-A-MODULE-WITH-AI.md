# Build a Chassis module with an AI

**How to use this page:** give this whole file to an AI coding tool (Claude, Codex, Gemini,
Cursor…), plus one sentence about your idea. For example: *"Make a module that puts my
Last.fm top artists on Home."* The AI then has everything it needs.

Chassis is a fork of [Mochy Music](https://github.com/realidkroo/mochy-music) by realidkroo
(GPL-3.0). Modules follow Mochy's module system, version 4.

---

## Instructions for the AI

You are building a **module** for Chassis, an Android music app. The app never names a
service. Modules do all the service work: they fill **blocks**. Follow these rules exactly.

### 1. Start from the sample

Copy the folder `modules/sample-home/` to `modules/<your-module>/`. Then:

- In `build.gradle.kts`, change `namespace` and `applicationId` to your own package, for
  example `com.yourname.lastfmhome`.
- In `src/main/AndroidManifest.xml`, change the two class names to your package. Keep the
  action `com.mochyy.mochymusic.SOURCE_MODULE` and the meta-data name
  `com.mochyy.mochymusic.module.entry` exactly as they are.
- In `settings.gradle.kts`, add `include(":modules:<your-module>")`.
- Keep `compileOnly(project(":modules:api"))`. Don't add the api as `implementation`.

### 2. Pick the jobs (blocks) the module fills

Implement one or more of these interfaces from `com.mochyy.mochymusic.module`. List every
job in `adds`.

| Job | Interface | Function to write |
|---|---|---|
| Home shelves | `HomeModule` | `suspend fun home(request: HomeRequest): HomeResult` |
| Pages | `PageModule` | `suspend fun page(ref: ItemRef, cursor: String?): PageResult?` |
| Play its items | `PlayModule` | `suspend fun tracks(ref: ItemRef): List<PlayableTrack>` |
| Audio (a stream for a song) | `SourceModule` | `resolve(track, picks)` and `diagnose(...)` |
| Lyrics | `LyricsModule` | `suspend fun lyrics(track: TrackQuery): String?` |
| Song info | `MetadataModule` | `suspend fun metadata(track: TrackQuery): TrackMetadata?` |
| Its own settings | `ModuleFields` | `val fields: List<ModuleField>` and `fun onFields(values)` |

Every module also has: `val info: ModuleInfo` (id, name, version, description),
`val adds: Set<ModuleFeature>`, and `fun attach(host: ModuleHost)`.

### 3. The shapes

```kotlin
data class ItemRef(val moduleId: String, val id: String)          // a ticket: only your module reads `id`

data class Item(
    val ref: ItemRef,
    val kind: String,              // ItemKind.SONG, ALBUM, ARTIST, PLAYLIST (VIDEO, EPISODE, BOOK later)
    val title: String,
    val subtitle: String? = null,  // for example the artists
    val art: String? = null,       // a picture link (https)
    val durationMs: Long? = null,
    val explicit: Boolean = false,
    val playable: Boolean = false, // true when a tap can start audio
)

data class Shelf(
    val id: String,                // stable forever, for example "top-artists"
    val title: String,             // in the person's language
    val items: List<Item>,
    val style: String = ShelfStyle.ROW,
    val subtitle: String? = null,
    val more: ItemRef? = null,     // "See all": the app opens it with your page()
)

data class HomeRequest(val chip: String? = null, val cursor: String? = null)
data class HomeResult(val shelves: List<Shelf>, val chips: List<Item> = emptyList(), val cursor: String? = null)

data class PageHeader(val title: String, val subtitle: String? = null, val art: String? = null,
                      val kind: String = ItemKind.PLAYLIST, val description: String? = null, val playable: Boolean = false)
data class PageResult(val header: PageHeader, val shelves: List<Shelf>, val cursor: String? = null)

data class TrackQuery(val title: String, val artists: List<String>, val album: String? = null,
                      val durationMs: Long? = null, val isrc: String? = null, val videoId: String? = null)
data class PlayableTrack(val item: Item, val track: TrackQuery)
```

Shelf styles (`ShelfStyle`): `row` (squares, sideways), `round-row` (circles, for artists),
`list-grid` (song lines in short columns), `chart` (the same with numbers), `list`,
`big-card`, `grid`, `chips`. An unknown style is drawn as `row`.

### 4. Network, storage and settings

- Use `host.http(HttpRequest(url))` for web calls (save `host` in `attach`). It returns
  `HttpResponse` with `.ok`, `.code` and `.text`.
- Use `host.storage.get(key)` and `host.storage.set(key, value)` to keep small values.
- Settings: `ModuleField(id, label, FieldKind.Toggle | Select | Text, default = "…")`. The app
  shows them on your module's page and calls `onFields(values)` with the current values.
  Toggle values are `"true"` or `"false"`.

### 5. Rules (the app enforces some; follow all of them)

1. **Never put a service name in the app.** All code lives in your module folder.
2. **Be quick.** Home waits 8 seconds and a page or song list 15 seconds. After that your
   answer is dropped.
3. **Failing is fine.** Throw or return empty; the app shows the other modules' shelves.
4. **Keep shelf ids stable.** People hide, move and restyle shelves by id.
5. **No secrets in tickets, titles or logs.** A token or password goes in
   `host.storage`, never in an `ItemRef` id.
6. **No paywalls, no ads.** Chassis and its modules stay free.
7. **Keep the credit.** Don't remove Mochy's or Chassis' credits, the LICENSE or
   `AGENTS.md`.

### 6. Build and test

```
./gradlew :modules:<your-module>:assembleDebug
```

Install the APK from `modules/<your-module>/build/outputs/apk/debug/` on the same phone as
a **debug** build of Chassis. Both must be signed with the same key (the debug key on the
same PC). Then, in Chassis: Settings → Modules → your module → turn it on. Your shelves
show on Home. Settings → Modules → **Arrange Home shelves** lists them.

### 7. Done when

- [ ] The module builds with the command above.
- [ ] Its shelves show on Home after you turn it on, and leave when you turn it off.
- [ ] A tap on a song plays it; a tap on an album or playlist opens your page.
- [ ] Its settings show on its page and change what it shows.
- [ ] No service name was added outside the module folder.
