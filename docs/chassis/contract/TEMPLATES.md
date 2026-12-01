# Item templates and designable pages (for devs)

Chassis is a fork of Mochy Music by realidkroo (GPL-3.0). Status: **built** on `proof/home-block`
(row 3b). No new job: templates are part of a look, like the player.

## One design model

A template is written with **the player's own blocks** and read by **the player's own parser**
(`SkinPlayerParser.templates`). There is nothing new to learn: `cover`, `title`, `artist`, `text`,
`image`, `shape`, `box`, `row`, `column`, `stack`, `space`, `button`, styles and `when` all work.

```json
"templates": {
  "song":   { "blocks": [ ... ] },
  "card":   { "width": 156, "blocks": [ ... ] },
  "artist": { "width": 120, "blocks": [ ... ] },
  "big":    { "width": 300, "hero": true, "blocks": [ ... ] },
  "header": { "hero": true, "blocks": [ ... ] }
}
```

| Kind | Where it draws |
|---|---|
| `song` | every song line: list, list-grid and chart shelves, and the songs on module pages |
| `card` | cards in rows and grids |
| `artist` | artists and round rows |
| `big` | big-card shelves (falls back to `card`, made wider) |
| `header` | the top of an album, artist or playlist page; buttons: play plays the page, like saves it, menu opens its menu |

**What a block reads.** `title` is the item's title, `artist` and `album` its second line, `cover`
its picture, `time` its length. `text` fills `{title}`, `{subtitle}`, `{duration}`, `{kind}`,
`{number}` and the look's `{$setting}` values. A button is one of the player's kinds: `like` saves
the item, `menu` opens its menu, anything else opens or plays it.

**Default.** With no template, the app draws its own rows and cards, exactly as before.

## Light lists

A template is drawn by a light painter (`ui/blocks/ItemTemplateView.kt`), not the player's (which
needs the playing song, a clock and the queue for every block). In lists: glass becomes a soft
see-through fill, and blur, shadows and moving blocks are left out, so 2,000 rows stay smooth.
`"hero": true` keeps blur and shadows, for a template drawn a few times (big cards, a page header).
Live player blocks (progress, lyrics, controls, queue, visualizer, shaders) are left out of templates.

## Shelf styles the app draws now

`big-card` (wide cards), `grid` (two columns) and `chips` (small buttons with text) were in the
contract but drawn as plain rows. They are drawn now, and can be picked in "Arrange Home shelves".

## Page state

A tap can set a value for **this page only**: `{ "set": { "key": "view", "value": "grid" }, "scope": "page" }`
(or `"toggle": "view", "scope": "page"`). It is gone when the person leaves the page, and a page's
`when` conditions read it over the saved settings. Without `"scope": "page"` a tap sets a saved
setting, as before. Two modules can both use `filter` on their pages without clashing.
On the player a page-scoped tap acts like a setting for now (the player has no page of its own).

## Where it runs

| Part | Where |
|---|---|
| Model | `SkinTemplate` and `ModuleSkin.templates` in `modules/skin/ModuleSkin.kt` |
| Which look | the highest look that has templates (`ActiveSkin.templates`), like its nav bar |
| Shelves | `BlockShelfView` → `ShelfItems` in `ui/blocks/BlockShelves.kt` |
| Pages | `BlockPageScreen` (song rows, cards, `header` → `TemplatePage`) |
| The app's own lists on pages | the `songs` (liked, downloaded, recent, queue, top, library, the page's songs), `playlists`, `albums` and `artists` page blocks: lines use `song`, rows and grids use `card`, artists use `artist` (`ModulePageMediaBlocks.kt`). A takeover of Library, Liked or Downloads can now change the rows, not only the layout. A template's heart likes the song in the app's library |
| Page state | `PageContext.pageState` and `PageContext.values` in `ModulePageScreen.kt` |

## Proof

The showcase module (`docs/modules/showcase`) has all five templates, a big-card "Mixes" shelf, a
"Moods" chips shelf, and a "2,000 songs" page. `ShowcaseManifestTest.itDesignsEveryKindOfItem`.

## Not done yet

Mochy's own screens that no module took over (its Library tabs, local albums) still use Mochy's
rows; a look changes them by taking the screen over with a page that uses the blocks above.
Search's filter chips are still the app's own.

## Words, in plain English

| Word | What it means |
|---|---|
| Screen | a page in the app |
| Takeover | a module replaces one of the app's screens with its own |
| Bricks | the pieces you design with (cover, title, text, button, box, row…), the same as the player's |
| Template | how one row or card looks, made from bricks |
| Shelf | a row of items with a title |
| Slot | a job a module can fill (Home, Search, lyrics, audio…) |
