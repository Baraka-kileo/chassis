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

## The plan (fixed 2026-12-01 with the owner)

**One block at a time: finish its shape (step 5) and move YouTube's part into the YouTube module
(step 6) together.** Why: a shape is only proven when YouTube's real data uses it; building all
shapes first means building each one twice. Nothing is dropped, only the order changed.
A row is done when it compiles, its tests pass and it is committed.
From row 3b on, a row is also done only when the answer to "can a module change how this looks,
not only what is in it?" is yes (ENGINEERING.md, "The customisability rule").

| Row | Block | Roadmap parts | What you get | Total |
|---|---|---|---|---|
| 0 | Contract, blocks, script modules, saving | 1–4, 5a | **Done** | — |
| 1 | **Home** | 6 (Home) | YouTube's Home feed is a module you can switch off; other modules fill Home | 15% |
| 2 | **Search** | 5b + 6 (Search) | YouTube search is a module; filters, suggestions and load more for every module | 30% |
| 3 | **Artist, album, playlist pages** | 5c + 6 (pages) | every page comes from a module | 45% |
| 3b | **Designable pages** (owner, 2026-12-01) | 5c+ | one design model, the player's: song rows, cards, shelf layouts, page headers, Search and Library built from the player's bricks, plus list templates. Done when a Spotify-like library page with 2,000 songs scrolls smoothly on a cheap phone. **Built** (contract/TEMPLATES.md): song, card, artist, big and header templates; big-card, grid and chips drawn; page state | — |
| 4 | **Up next and radio** | 5d + 6 | what plays next comes from a module | 55% |
| 5 | **Library and saving** | 6 (library, edits) | YouTube's library and likes are a module | 65% |
| 6 | **Account** | 5e + 6 | **Done.** any module can sign in (Mochy's WebView way); YouTube's account name through its module | 70% |
| 7 | **Pick a module per block** | 5f | **Done.** one screen: who fills each block | 80% |
| 7b | **Song recognition as a slot** (owner, 2026-12-01; not started) | — | a button, a listening screen, the song opens in the active module | — |
| 8 | **Neutral songs** (no database change, owner 2026-12-01) | 7 | a module's song plays with no matching; ids `module:id` | 90% |
| 9 | **YouTube removable, then Spotify** | 8, 9 | the full vision | 100% |

### The YouTube module

`modules/builtin/YouTubeModule.kt`, id `youtube-music`, on by default. Its switch is apart from
YouTube audio (`youtube` in the audio sources), so someone who plays from other sources keeps
YouTube's catalog. Each row moves one more job into it. Its own setting "Fill Home" turns only its Home off.
**Row 1 status:** Home's feed (first page, chips, load more), explore and charts are fetched
through the module, and every YouTube shelf on Home (feed, new releases, charts, community,
categories, video rows) follows its switch. A JSON page's `shelves` block shows YouTube's feed as
plain shelves. Home still calls YouTube for artist, album, playlist, up next and account data;
those move in rows 3–6, and the Home shelves made from them are already off with the switch.

**Row 2 status:** Search's results, filter tabs, load more and suggestions come from the YouTube
module, and its "Fill Search" setting turns them off. Every module now gets the filter tabs
(kinds of item), load more under a tab, and suggestions while typing (`SearchSuggestModule`,
web `suggest`, script `suggest`). Still direct, moved with the rows they belong to: the many
"find this one song on YouTube" searches (matching, covers, voice, add-to-playlist), which are
the Matching job (row 8).

**Row 3 status:** artist, album and playlist pages (and an artist's "see all" and similar
artists) come from the YouTube module, which also answers `page(ref)` as plain pages. The page
shape gained `year`, `stats`, `banner` and shared artist shelf ids. Following an artist is
saving, so it moves with row 5.

**Row 4 status:** up next, related, album and playlist radio, and "queue these songs" reach
YouTube only through its module (player queues, the music service, Home's recommendations, the
song menu, links opened in the app). The YouTube module is also a radio module for any seed with
a video id. Lyrics from YouTube stay with the lyrics job.

**Row 5 status:** every YouTube library read and edit (50 places: sync, likes, follows, saves,
playlist create/add/remove/move/rename/delete, swipe actions, menus, the account page, import
mirrors) goes through the module, and the module speaks the plain saving job too.

**Row 6 status:** web and script modules can ask for a sign-in with a `signIn` block in the
manifest (contract: `contract/ACCOUNT.md`). The account's name and picture for Profile, Home and
the sign-in screens come through the YouTube module. Signing in to YouTube stays the app's own
screen until row 9.

**Row 7 status:** Settings → Modules → "Who fills each block" has a switch per module for Home,
Search, Library and Radio (`ModuleEntry.fills(block)`, kept as `block_off_<block>_<id>`). Every
block asks only the modules left in. Pages and saving are not on it: an item always opens and
saves in its own module. YouTube's own "Fill Home" and "Fill Search" settings are gone; this
screen does that job for every module. YouTube songs' own up next stays with YouTube until row 9.

### Step 7: neutral songs (row 8)

**Decided 2026-12-01 with the owner: no database schema change.**

- YouTube songs keep their ids exactly as they are, so nothing in anyone's library moves.
- Another module's song gets a prefixed id: `module:id` (for example `web.showcase:s3`). The
  prefix says which module owns it; a YouTube id never has one.
- What only the module needs about a song goes in that module's own storage, not the song table.
- If matching ever needs to remember "this song is that song", it goes in a **new small table**,
  never a change to `SongEntity`.
- **Before any code:** list every place that treats a song id as a YouTube video id
  (`watch?v=` links, share links, thumbnails built from the id, downloads, the cache, the
  video player) and make each one ask "is this a YouTube id?" first.

### The target for rows 7–9: slots with stacked providers

Decided 2026-12-01 with the owner. The app has slots: **feed, search, song info, audio source,
quality and hi-res, lyrics, library and likes, recommendations, look.** Each slot has a small
fixed contract and several providers in an order the person picks, with a fallback and a time
limit for each.

- A **full** module (YouTube Music, later Spotify) fills every slot it offers when it is added,
  so the app becomes that service.
- A **small** module fills one slot (only lyrics, only a look).
- A slot the person set themself is never taken over by a later install.
- Row 7 ("Who fills each block") is the first step. Order per slot, and the full-module install
  rule, come with rows 8 and 9.
- Build for the big services (YouTube Music, Spotify, Apple Music) and local files first, but
  never hard-code them: every contract stays neutral.

**Row 3b status:** a look's `templates` ("song", "card", "artist", "big", "header") draw every
song line, card and page header on Home, Search, Library shelves and module pages, with the
player's own blocks and parser. Long lists use a light painter (glass simpler, no blur or motion)
unless a template is `hero`. `big-card`, `grid` and `chips` are drawn at last. A tap with
`"scope": "page"` sets page state. The page blocks that list the app's own songs, playlists,
albums and artists (liked, downloads, recent, queue, library) use the same templates, so a
takeover changes the rows too. The showcase has all of it plus a 2,000-song page. Not yet:
Mochy's screens that nothing took over, and Search's filter chips.

### Row 7b: finish song recognition as a slot (owner, 2026-12-01)

**Today:** Mochy has a recognition engine (`recognition/`: `MusicRecognitionService`,
`ShazamSignatureGenerator`) and a button slot (`ui/component/HideOnScrollFAB.kt`,
`onRecognitionClick`), but nothing calls either, so nobody can reach the feature.

**The plan:**
- Recognition becomes a slot. The built-in Shazam-style engine is its first provider; a module
  can add another.
- A button (on Search, for example), a "listening…" screen, and the microphone permission prompt.
- The result opens the song in the active module (its page, or a search for title and artist).

**Honest limit:** the built-in engine uses Shazam's fingerprint service. Like YouTube, that is a
grey area in their terms of use, so this goes in GitHub builds only, never the Play Store.

**Later, the same way:** other built-ins (canvas, lyrics, scrobbling, backup) can become slots.

### Nine more fixes (owner, 2026-12-01), and the row each one goes with

**With row 3b (designable pages):**

1. **Page state or setting.** A tap can set temporary **page state** (kept on one page, cleared
   when you leave: filter chips, list or grid, sort) or a saved **setting** (theme, sources). The
   actions are the same; each one says which kind it sets. So two modules' `filter` can't clash.
2. **Light templates.** A list template may use every brick, but heavy effects (blur, glass,
   shaders, shadows) are made simpler inside long lists. The designer can mark one "hero" piece
   that keeps the full effect.
6. **Contract versions.** Every module says which contract version it was made for (`"contract": 3`
   in the manifest; left out means today's). The app keeps reading older versions for a while
   and doesn't load one newer than it knows. **Built** (the manifest field and the check).

**With row 7 (slots):**

3. **A cache per slot.** Show the last answer at once and refresh in the background; offline,
   Home and the library still show.
4. **Fallback in parallel.** Ask all of a slot's providers at once with a short time limit, then
   pick the best answer in the person's order.
9. **The look is a slot too.** A look part the person picked is never replaced when a module is
   installed.

**Later, with rows 8 and 9:**

5. **Songs whose module is gone.** When a module is removed, its songs stay in the library (the
   database already has title, artist and cover), marked "source missing", and are then matched
   to another audio source by title and artist.
7. **A "module problems" screen.** Errors per module: bad JSON, too slow, a missing screen.
8. **An install warning.** Before a module goes in: which slots it fills and which websites it
   reaches. Plus a time and memory limit for each module call.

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
