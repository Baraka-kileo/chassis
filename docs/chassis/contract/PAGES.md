# The Pages, Play and Matching blocks

Status: **built** on branch `proof/home-block`. Optional jobs, so the module api stays 3. The code is in
`modules/api/.../module/Pages.kt` (shapes) and `app/.../blocks/PageBlock.kt` and
`MatchingBlock.kt` (the app side).

## What each block answers

| Block | The question | The module gives |
|---|---|---|
| Pages | "Show this one thing." | `PageResult`: a `PageHeader` and shelves |
| Play | "What does this ticket play?" | a list of `PlayableTrack`: an `Item` to show plus a `TrackQuery` to find the sound |
| Matching | "Which song in the player is this?" | (not a module job yet, see below) |

All three work on **tickets** (`ItemRef`). The app never reads a ticket's id. It hands the
ticket back to the module that made it.

## The tap rule (the same everywhere)

When someone taps an item on Home or on a page:

1. A **song** whose module can play it → the Play block gets its songs, and they play.
2. Anything else whose module can open it → the Pages block opens it as a page.
3. A thing that can only be played (for example a mix with no page) → it plays.

"See all" on a shelf opens the shelf's `more` ticket as a page.

## How a ticket becomes sound

```
ticket → Play block (module lists songs as TrackQuery)
       → Matching block (finds the song the player knows)
       → Audio source block (plays it from the sources the person put first: a hi-res module, YouTube…)
```

So a module that only knows titles and artists still plays in the best quality the person
has. **Hi-res audio is the Audio source block's job**, and Mochy already has it:
`SourceModule` returns lossless streams with codec and sample rate.

## The page

The app draws a module's page in Mochy's own page layout (`GeneratedPlaylistPage`): cover,
title, play, shuffle, search and the shelves. `list`, `list-grid` and `chart` shelves are
song lines; every other style is a row of cards. Play and shuffle play the page's own
ticket (the Play block), so the module decides what "play all" means.

## Safety

- A module that is off, fails or takes too long (15 s) gives no page and no songs. The app
  shows "This page isn't available" or "Couldn't find these songs to play". It never
  crashes.
- A queue is cut at 100 songs, and at most 4 songs are matched at once, so a huge playlist
  can't freeze the phone.

## Full pages (roadmap 5c, row 3)

- `PageHeader` gains `year`, `stats` (one short line of numbers) and `banner` (a wide
  picture). Web, script and bridge carry them; `BlockPageScreen` shows year and stats with the count.
- `PageShelfIds`: the ids an artist page shares (`top-songs`, `albums`, `singles`, `videos`,
  `playlists`, `related`), so a look can place them. Any other id still works.
- **YouTube:** the built-in YouTube module answers `page(ref)` for artists (UC…), albums
  (MPRE…) and playlists, with `cursor` for long playlists. The app's own artist, album and
  playlist screens get YouTube's raw pages through the module (TEMPORARY, like LegacyItems), so
  with the module off they show their "couldn't load" state.

## Not done yet

- **Matching as a module job.** Today the player keys every song by an id from Mochy's own
  catalog, so the Matching block uses Mochy's existing matcher (the one that imports
  playlists from other services). Next: a module can fill Matching itself, so a catalog
  matches against its own songs.
- Song menus (long-press) for module items.
- "Load more" (`cursor`) on `BlockPageScreen` (the YouTube module already sends one).
