# What Chassis adds to Mochy, and where it stops

Chassis is a fork of [Mochy Music](https://github.com/realidkroo/mochy-music) by realidkroo
(itself built on ViviMusic and Metrolist). This page says, in plain words, what was already in
Mochy, what Chassis adds, and what nobody can redesign yet. The **Design tour** module
(`docs/modules/design-tour`) shows each part on the phone, marked "from Mochy" or "NEW in Chassis".
The **Only in Chassis** module (`docs/modules/chassis-only`) shows only the new parts, each one
working on its page.

## Already in Mochy (Chassis keeps all of it)

| Part | What it does |
|---|---|
| Looks | A module changes colours, blur, corners, fonts and the app background |
| Player designer | The whole player is JSON blocks: cover, lyrics, controls, buttons, visualizer |
| Pages | Pages made of JSON blocks: cards, glass, buttons, space, rows, stacks, blur, settings |
| Page takeovers | A page can take the place of Home, an album page and other Mochy screens |
| Nav bar | Your own tabs, pill, glass and tap animations |
| Show and hide | A button turns a module setting on or off, and blocks show or hide with it (remembered) |
| Live blocks | Now playing, lyrics, stats, pinned songs, your songs and playlists in Mochy's own rows |

## New in Chassis

| Part | What it does | Row |
|---|---|---|
| Modules bring music | A module fills Home, Search, artist/album/playlist pages, Up next, radio, library and saves | 0–5 |
| Script modules | A small JavaScript file is enough to make a music source | 0 |
| Sign-in for any module | A module signs in the Mochy (WebView) way; the app sends its headers | 6 |
| Who fills each block | One screen: which module fills Home, Search, Library and Radio | 7 |
| Arrange Home shelves | Hide, move and restyle each module's shelves | 1 |
| Designable lists | The module's own song row, card, artist circle, big card and page header ("templates"), also in your own songs and playlists lists | 3b |
| Shelf styles | Big card, grid and chips, on top of Mochy's row and list | 3b |
| Page state | A show/hide button that forgets when you leave the page (`"scope": "page"`) | 3b |
| A module never crashes the app | Bad data is cut to safe limits; a module that fails shows a short note instead of crashing | — |
| Contract version | A module says which rules it was written for; the app refuses rules it doesn't know | — |

## Where the design stops today

- Mochy's own screens that no module replaces (Settings, the Library tabs, Search filter chips)
  keep Mochy's look.
- Song rows and cards in long lists don't animate or blur, so 2,000 songs still scroll smoothly.
  Only a big card or a page header ("hero") can blur and cast shadows.
- A page holds up to 120 blocks, 3 levels deep, 6 blocks in a row. A card can't hold a card.
  Up to 20 pages per module.
- Shaders (moving GPU art) only come in a module zip, not from a link.
- Songs still play from YouTube under the hood. Row 8 (neutral songs) and row 9 (YouTube
  removable, then Spotify) change that.
