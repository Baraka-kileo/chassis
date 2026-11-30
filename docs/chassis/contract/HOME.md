# The Home block contract (draft)

Status: **first proof built** (branch `proof/home-block`). The shapes below are now real
code in `modules/api/.../module/Home.kt`, an optional job, so the module api stays 3. See "What the proof
built" at the end. The names can still change until the Spotify module uses them.

The same shapes (item, shelf, style) also serve Search, Pages and Library. Only the
question is different (see [../BLOCKS.md](../BLOCKS.md)).

## 1. The item: one neutral shape for every thing

An **item** is one thing on a shelf: a song, an album, an artist or a playlist. The app
does not know where it came from.

```kotlin
data class Item(
    val ref: ItemRef,           // how to find it again: the module id plus the module's own id
    val kind: String,           // "song", "album", "artist", "playlist"; later "video", "episode", "book"
    val title: String,
    val subtitle: String? = null,   // for example the artist names
    val art: String? = null,        // a picture link
    val durationMs: Long? = null,
    val explicit: Boolean = false,
    val playable: Boolean = false,  // true when a tap can start audio
)

data class ItemRef(val moduleId: String, val id: String)
```

- `kind` is text, not a fixed list. A new kind ("episode") does not break an old app.
  The app draws a kind it does not know as a plain item.
- `ref` is a **ticket**. Only the module that made it can read the `id`. The app gives the
  ticket back to the module: "open this" (Pages block) or "play this" (Audio source block).

## 2. The shelf

```kotlin
data class Shelf(
    val id: String,             // stable, for example "recent"; the app saves "hide" and "order" with it
    val title: String,          // the module writes it, in the user's language
    val subtitle: String? = null,
    val items: List<Item>,
    val style: String,          // see section 3
    val more: ItemRef? = null,  // a "See all" link: the app opens it as a page
)
```

## 3. Shelf styles

A **style** says how to draw a shelf. It never says what is inside.

| Style | Looks like | Good for |
|---|---|---|
| `row` | a row of squares that scrolls sideways | albums, playlists |
| `round-row` | a row of circles | artists |
| `list` | a list of lines with a small picture | songs |
| `list-grid` | lines in short columns that scroll sideways | many songs ("quick picks") |
| `big-card` | one big card or a row of big cards | a hero item, a mix |
| `grid` | squares in a grid | speed dial, moods |
| `chips` | small buttons with text | filters, moods |

- Style is text, not a fixed list. If the app does not know a style, it draws `row`.
- The Figma copy misses many pages, so this list comes from the shelves that Mochy has
  today. A **Look** module can change how each style looks, later.

## 4. How a module says that it fills Home

Mochy modules already list their jobs in `adds`. We add one job:

```kotlin
enum class ModuleFeature { AudioSource, Lyrics, Look, Metadata, AudioProcessor, Home /* new */ }

interface HomeModule : MochyModule {
    suspend fun home(request: HomeRequest): HomeResult
}

data class HomeRequest(
    val chip: String? = null,     // the filter the user tapped, if any
    val cursor: String? = null,   // null for the first part, else "give me more"
)

data class HomeResult(
    val shelves: List<Shelf>,
    val chips: List<Item> = emptyList(),  // filters at the top of Home
    val cursor: String? = null,           // null when there is no more
)
```

- ~~This changes the contract, so `MODULE_API_VERSION` goes from 3 to 4.~~ Changed: by Mochy's
  own rules an optional interface needs no bump, and Mochy 9 already uses "4" for its catalog
  packs. The api stays 3 (see ENGINEERING.md, section 2).
- The bridge (`modules/bridge/Wire.kt`) must learn to send `Item`, `Shelf` and
  `HomeResult`, so that a module in its own app can fill Home too.

## 5. Settings

- **The module's own settings** use `ModuleFields`, which Mochy already has. Example: a
  toggle "Show podcasts on Home". The module reads the value and changes its shelves.
- **The app's own settings** for Home work for every module: hide a shelf and move a
  shelf up or down. The app saves them with `moduleId + shelf id`, never with the title.
- **Which module fills Home** is a choice in Settings, like the audio source order today.

## 6. How the app draws Home

1. The block layer asks each module that adds `Home`.
2. It removes the shelves that the user hid, and puts the rest in the user's order.
3. For each shelf, the app picks the drawing from `style`. It writes `title` as text.
4. A tap on an item gives its `ref` back: an album, artist or playlist opens through the
   Pages block. A song plays through the Audio source block.

The app code never contains a shelf name. "Jump back in" is only a `title` that a module
sends.

## 7. Open questions

- Blending: when two modules fill Home, does the app put shelves one after another or mix
  them? (Later. One module first.)
- Do we need a `refresh` signal, so a module can say "my Home changed"?
- Local shelves (from the phone's own data, like "Most played") come from a built-in
  "Local" module, so they follow the same rules.
- Video and episode items need a player that is not music-only. (Later.)

## 8. What the proof built

The first proof moves **one** shelf, "Most played", from fixed app code to a module. It
tests the whole chain with the simplest real case.

| Part | File | What it does |
|---|---|---|
| Contract | `modules/api/.../module/Home.kt` | `Item`, `ItemRef`, `ItemKind`, `Shelf`, `ShelfStyle`, `HomeRequest`, `HomeResult`, `HomeModule`. |
| New job | `MochyModule.kt` | `ModuleFeature.Home`. Version 4. |
| Version rule | `MochyModule.kt`, `ModuleRegistry.kt`, `BridgedModule.kt` | The app loads modules made for version 3 or 4. Before, it loaded only the exact version, so every contract change broke installed modules. |
| Block layer | `app/.../blocks/HomeBlock.kt` | Asks every module that fills Home, all at once. A module that fails or takes more than 8 seconds loses only its own shelves. |
| First module | `app/.../modules/builtin/OnDeviceModule.kt` | Built-in module "On this phone". It gives the "Most played" shelf from the phone's own data. On by default. |
| Its settings | same file | "Most played shelf" (on/off) and "time range" (7 days, 30 days, all time). |
| Drawing | `HomeScreen.kt` | Draws each block shelf from `style` and `title` only. `chart`, `list-grid` and `list` draw as song lines; every other style draws as a row of cards. |
| Module page | `ModuleParts.kt`, `ModuleCards.kt`, `values/modules_strings.xml` | The icon and the words for the new "Home shelves" job. |

What the user can do now: open Settings → Modules → **On this phone**. Turn it off, and
"Most played" leaves Home. Change the time range, and the shelf changes.

### Temporary parts (remove later)

- `app/.../blocks/LegacyItems.kt`: a tap on a shelf item still plays through the old
  app code, and "See all" still opens the old screen. This is for built-in modules only.
  It goes away when the **Pages** block (open a ticket) and the **Audio** block (play a
  ticket) exist.
- The app still keeps its own copy of "Most played" for the other parts of Home that use
  it (the shuffle button and the start cards). Those move with the Local shelves later.

### Second batch (also built)

- **The bridge carries shelves, pages and songs** (`Wire.kt`, `ModuleSide.kt`,
  `BridgedModule.kt`, and the zip wrapper `CodeSkinModule.kt`). Two new tests prove that
  they cross whole, and that a style or kind "from the future" still arrives.
- **Taps work for every module** through the Pages and Play blocks
  ([PAGES.md](PAGES.md)). `LegacyItems` stays only for the built-in "On this phone" module.
- **Home shelves settings** (Settings → Modules → Arrange Home shelves, file
  `app/.../ui/blocks/HomeShelvesScreen.kt`): hide a shelf, move it, pick how it's drawn
  ("Show as"), or reset. Kept by shelf key in `HomeLayout.kt`.
- **Shelves in the Look system:** a look module can send `shelfStyles`
  (`"chart=row, list-grid=list"`). The person's pick for one shelf wins over the look, and
  the look wins over the module (`ShelfLook.kt`).
- **The module order** for Home is the order on the Modules page, which Mochy already lets
  people drag.
- **An outside test module:** `modules/sample-home`, a separate small app with two
  shelves, a page, songs and a setting. It is also the example to copy.

### Not done yet

- Web modules (the JSON kind) cannot send shelves.
- The styles `list`, `big-card`, `grid` and `chips` have no drawing of their own yet.
- "Load more" (`cursor`) is not asked for yet.
- YouTube's feed: the next step. It is used in 23 places (the TV screen, video rows,
  speed dial, chips, cache), so it gets its own plan.
