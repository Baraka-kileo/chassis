# The Home block contract (draft)

Status: **draft**, nothing is built yet. The code below is a sketch in Kotlin. It shows
the shapes. The names can still change.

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

- This changes the contract, so `MODULE_API_VERSION` goes from 3 to 4.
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
