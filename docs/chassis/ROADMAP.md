# Roadmap: from Mochy to the full vision

Chassis is a fork of Mochy Music by realidkroo (GPL-3.0). The goal is in
[VISION.md](VISION.md): **change the module, not the app.** The app never names a service.
Every job is a block. You pick the module for each block.

Each step ends with an app that builds and plays music, a test list in
[TEST-CHECKLIST.md](TEST-CHECKLIST.md), and updated docs (dev notes here, builder guide in
`docs/wiki/`).

**The order (decided 2026-12-01 with the owner): finish customisability first, then Spotify.**
Why this is the right order:
- Wrapping YouTube is the rest of the customisability work. It is also the hardest test of the
  shapes: YouTube has every kind of page, edits and radio. A wrong shape shows up there.
- Spotify needs no new plumbing. Mochy already signs in to Spotify with no developer key (it
  opens the Spotify website in the app and reuses its requests). So Spotify comes quickly at
  the end, on blocks that are already proven.

---

## Where we are today

**Already customisable:**
- **How the app looks.** This is Mochy's work: players, pages, nav bar, mini player, fonts,
  glass, sheets and menus are JSON looks. A look can take over Home.
- **What fills these screens:** Home, Search, Library, Radio, pages and playing.
  Any module can fill them (JSON files, a server, a script or code). A JSON page can show any
  module's shelves.
- **Song jobs from Mochy:** audio sources (hi-res too), lyrics, song info, module settings.

**Not customisable yet:** about **300 places in about 60 files** still call YouTube directly.
They are grouped by job here:

| Job | YouTube calls (count) | Where you see it |
|---|---|---|
| Pages: artist, album, playlist | `artist` 22, `playlist` 21, `album` 11, `albumSongs`, `artistItems` | artist, album and playlist screens |
| Search | `search` 23, `searchSuggestions`, `searchSummary`, `searchContinuation` | Search, suggestions while typing |
| Up next and related | `next` 23, `related` 10, `queue` 4 | the queue, "related" in the player, radio |
| Library and edits | `library` 11, `toggleSongLibrary` 7, `likeVideo` 5, playlist create/add/remove/rename/delete (about 15) | the heart, "add to playlist", account library |
| Home and browse | `home` 5, `explore`, `moodAndGenres`, `getChartsPage` 4, `browse` 4 | Home feed, charts, moods |
| Account | `accountInfo` 4, login screen, sync (17 in `SyncUtils`) | sign-in, profile, sync |
| Playing | `player` 7, stream helpers (`YTPlayerUtils` 12), play reports 3 | the player itself |
| Lyrics from captions | `captions`, `transcript`, `videoCaptions` | lyrics fallback |

The deepest one: **the app knows a song by its YouTube id.** The song table in the database
uses it as the key, and the player does too. That's why every module song needs "matching"
today (finding it on YouTube before it plays).

---

## The steps

| # | Step | What it means for you | Done when |
|---|---|---|---|
| 1 | Contract | the shapes every module speaks | **Done** |
| 2 | Block layer | the app asks "who fills this?" | **Done** |
| 3 | Main screens are blocks | Home, Search, Library, Radio, pages, playing | **Done** |
| 4 | Script source | a module can be one JavaScript file, no server | **Done** |
| **5** | **Finish the jobs** | every job YouTube does has a module shape | see 5a–5f |
| **6** | **Wrap YouTube** | YouTube becomes a module, block by block. The app looks the same | no screen calls YouTube directly |
| **7** | **Neutral songs** | the app knows a song by "module + ticket", not a YouTube id | a module song plays with no matching when its module has audio |
| **8** | **YouTube removable** | the app works with YouTube switched off or deleted | builds and runs without the YouTube module |
| **9** | **Spotify module** | Spotify alone gives a full Spotify app (audio from your sources) | the first target in VISION.md |
| 10 | Later | blending, recommendation mixer, video, podcasts, books, new design | — |

### Step 5: finish the jobs (the shapes YouTube and Spotify both need)

Each one is a small optional job (one interface, the api stays 3), with JSON for web and
script modules, a bridge test, a sample, and a wiki page.

| | Job | What it adds | Why |
|---|---|---|---|
| 5a | **Library edits** (**done**, [contract](contract/LIBRARY-EDITS.md)) | save and unsave, like, create a playlist, add, remove, rename, delete | the heart and "add to playlist" work for any module |
| 5b | **Load more and filters** | the next part of a long list; search filters (songs, albums…); suggestions while typing | a 300-song playlist shows all of it; search feels complete |
| 5c | **Full pages** | artist pages (top songs, albums, follow), album pages (year, disc), "related" | artist and album screens come from a module |
| 5d | **Up next** | the queue after a song, and "related" in the player | the player stops depending on YouTube for "what's next" |
| 5e | **Account** | a general sign-in (the website opens in the app, the module keeps its login), account name and picture | any module can log in, Spotify included |
| 5f | **Pick a module per block** | one screen: for each block, which modules fill it, in which order, on or off | "you pick the module for each block" (VISION.md) |

Charts, moods and "explore" need no new job: they are Home shelves and pages.

### Step 6: wrap YouTube (no rewrite)

Move the existing YouTube code into a built-in module, one block at a time, in this order:
Home → Search → pages → up next and radio → library and edits → account → lyrics from captions.
After each block, the matching screen reads only the block. The app looks and works the same.
YouTube's audio is already a source module job; it stays that way.

### Step 7: neutral songs

The song table and the player learn "which module, which ticket" next to the id. Old songs
keep working (they are YouTube's). This is the one step that changes the **database schema**,
which AGENTS.md says needs a clear reason and the owner's yes first. The reason: without it,
the app can never stop thinking in YouTube ids. It gets its own plan and a migration test
before any code.

### Step 8: YouTube removable

The app builds and runs with the YouTube module off or removed. Every screen has a clear
empty state ("no module fills Search yet, add one"). First-run setup asks which modules to
use.

### Step 9: Spotify module

A built-in module on Mochy's existing Spotify sign-in (`importer/account/SpotifyAccount.kt`,
`CaptureWebView.kt`). It fills Home, Search, pages, Library (and edits), radio where Spotify
allows, and settings. Songs play from your audio sources through matching; Spotify gives no
audio to other apps. Honest limit: it uses Spotify's own website requests, so a big change on
Spotify's website can need a fix, like Mochy's import today.

### Step 10: later (from VISION.md)

- **Blending:** more than one module fills a block, and the app mixes them.
- **A recommendation mixer.**
- **Other media:** video, podcasts, audiobooks.
- **The new design.** Customisability first, the look later.
- A module list of our own (Mochy's store only answers official builds).

---

## Why not Spotify first (the earlier plan)

The earlier plan put Spotify before wrapping YouTube, to test the shapes early. Two facts
changed it: the owner's priority is a fully customisable app first, and Mochy's Spotify sign-in
already exists, so Spotify needs no new plumbing. Wrapping YouTube tests the shapes just as
hard.

## Decision: the script source (step 4)

A module that can't be plain JSON, and has no server, runs a **script on the phone**:
`quickjs-kt` (QuickJS in the app) with one door to the outside, a `fetch` through the app's own
HTTP client and address guard. It works the same on every phone; the script only gets what we
bind. Android's JavaScriptSandbox stays a later option for extra isolation.

**Version: quickjs-kt 1.0.19.** 1.0.4 can't stop a script stuck in an endless loop (a test
proved the call hangs). Interrupts were fixed on 2026-11-06 (1.0.17). 1.0.17+ is built with
Kotlin 2.4; our 2.3 compiler reads it, and the app build passes. Each call: fresh engine,
32 MB, 512 KB stack, 20 s, and the caller's cancel stops it. Details: [contract/SCRIPT.md](contract/SCRIPT.md).

Sources: developer.android.com/jetpack/androidx/releases/javascriptengine,
github.com/dokar3/quickjs-kt.

## About the design

The Figma copy misses many pages, so it does not decide the blocks or the shelf styles.
The contract decides them. Figma helps later, for the look only.
