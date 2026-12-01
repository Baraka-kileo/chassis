# The Library edits block (for devs)

Chassis is a fork of Mochy Music by realidkroo (GPL-3.0). Builder guide: wiki page
"Saving & playlists". Status: **built** on `proof/home-block` (roadmap step 5a). Optional job,
so the module api stays 3.

## The shape

| Part | Where | What |
|---|---|---|
| Job | `modules/api/.../LibraryEdits.kt` | `LibraryEditModule`: `save(ref, kind, saved)`, `playlists()`, `addToPlaylist`, `removeFromPlaylist`, `createPlaylist`, `renamePlaylist`, `deletePlaylist`. Every method has a safe default (false / empty / null), so a module writes only what its service has |
| Marks | `Item.saved: Boolean?`, `PageHeader.saved: Boolean?`, `PageHeader.editable` | null = the module doesn't say; `editable` = the person's own playlist |
| Feature | `ModuleFeature.LibraryEdits` | shown as "Saving" on the module's page |

**Why one verb, `save`.** YouTube "likes" a song and "saves" an album, Spotify "saves" both,
everyone "follows" artists. To the person it's one idea: keep this. The module maps it to its
service's words; the app shows "Follow" for an artist and "Save" for the rest.

## Where it runs

| Part | Where |
|---|---|
| App side | `blocks/LibraryEditBlock.kt`: only the ticket's own module, 15 s, off the main thread; `marks` (what the person just did, wins over old shelves); `version` (goes up after a change, Library and open pages ask again); its own `scope`, so an edit keeps going after its menu closes |
| Menus | `ui/blocks/ModuleItemMenu.kt`: `rememberItemMenu` (long-press), `ModulePlaylistPicker`, `ModulePageMenu` (a page's ⋮). Mochy's sheet, menu and dialog parts |
| Screens | `BlockShelfView`, `BlockPageScreen` (menus, hearts on songs, ⋮), `HomeScreen` (long-press on module items) |
| Web and script | `WebModule`: one call, `edit`, with `action`. A script's `edit(request)`, or `POST <base>/edit` with the same JSON. `{"ok": true}`, `{"ok": true, "id"}` for create, `{"items": [...]}` for playlists |
| Bridge | `"save"`, `"myPlaylists"`, `"addToPlaylist"`, `"removeFromPlaylist"`, `"createPlaylist"`, `"renamePlaylist"`, `"deletePlaylist"`; `CodeSkinModule` passes them through |
| List reader | `BlockJson.items(text, moduleId)`: `{"items": [...]}`, stamped with the module |

**Why one `edit` call for web and script modules.** One function (or one POST endpoint) with an
`action` is easier to write than seven, and a module answers only the actions it has.

## YouTube (row 5)

The built-in YouTube module is a `LibraryEditModule`: save maps to YouTube's like (songs),
subscribe (artists) and save-to-library (albums, playlists); playlists are the account's
editable ones. Every YouTube library read and edit in the app (library sync, menus, swipe
actions, playlist screens, import mirrors, the account page) goes through the module
(`YouTubeModule.current`, TEMPORARY), so with the module off nothing is sent to YouTube.
Removing a song from a YouTube playlist needs YouTube's own "set video id", so the plain
`removeFromPlaylist` says no; the app's own playlist screen still does it.

## Tests

- `modules/bridge`: every edit crosses the bridge and back (`BridgeTest`).
- `modules/script`: the docs sample saves, unsaves, makes, fills, renames and deletes a playlist,
  read with `BlockJson` (`SampleScriptTest.savesAndKeepsPlaylists`).

## Not yet

- The heart in the player for the playing song: the player knows the song by its matched
  YouTube id, not by the module's ticket. That's step 7 (neutral songs).
- Picking many songs and saving them at once.
- Moving songs inside a playlist.
