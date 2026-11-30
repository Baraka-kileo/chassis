# Roadmap: wrap first, unplug later

Each step ends with an app that builds and plays music, and with updated docs: the plan
here and the builder guide in `docs/wiki/` (see rule 9 in [RULES.md](RULES.md)).

| Step | What | Done when |
|---|---|---|
| 1 | **Contract first.** Grow Mochy's `modules/api` and the bridge with the new block shapes, as optional jobs (the version stays 3). | The shapes compile, and the bridge test passes. |
| 2 | **Block layer.** A part of the app that asks the modules for each block and collects the answers. | Home can ask "who fills Home?" and get a list. |
| 3 | **Wrap YouTube.** Put the existing YouTube code inside a module. No rewrite. | Home looks the same as before, but its shelves come from the YouTube module. |
| 4 | **Move screens one at a time:** Home, Search, pages, Library, radio, settings. | Each screen draws only from blocks. |
| 5 | **Spotify module.** It fills every block alone. | The Spotify module alone gives a full Spotify app. |
| 6 | **YouTube becomes removable.** | The app builds and runs with the YouTube module switched off or removed. |
| 7 | **Later:** blending, a recommendation mixer, other media (video, podcasts, books), the new design. | — |

## Where we are

- **Step 1 started, step 2 done for Home:** the Home contract and the block layer are
  built. The first module is the built-in "On this phone" module with one shelf, "Most
  played" (see section 8 of [contract/HOME.md](contract/HOME.md)).
- **Second batch done:** the bridge carries shelves, the Pages and Play blocks work, Home
  shelves settings (hide, move, "Show as"), looks can restyle shelves, and an outside test
  module (`modules/sample-home`) proves a module from outside fills Home with no app change.
  Docs: [contract/PAGES.md](contract/PAGES.md), the builder wiki, and
  [BUILD-A-MODULE-WITH-AI.md](BUILD-A-MODULE-WITH-AI.md).
- **Third batch done:** web modules fill Home, Pages and Play with plain JSON (a GitHub folder
  is enough, `docs/modules/sample-shelves`). The **Search block** works (`find`), and the
  **`shelves` page block** lets a look rebuild Home in JSON. The api went back to 3 (no clash
  with Mochy 9). Docs: [contract/SEARCH.md](contract/SEARCH.md), [ENGINEERING.md](ENGINEERING.md),
  and the builder wiki pages.
- **Next, in this order:**
  1. Page blocks take a module source (`"source": "module:<id>/<ticket>"` on `songs`,
     `albums`, `playlists`, `artists`).
  2. Library and Radio blocks, with the same shapes.
  3. Step 3: wrap YouTube's Home feed as a module (23 places, its own plan first), then its
     Search and pages.
  4. Matching as a module job.
  5. The script source (below), then the Spotify module.

## Decision: the script source (for login services)

A Spotify or Tidal module needs a login, and the token must stay on the phone. A server
would see it, so these modules run a **script on the phone**. Two real options (checked
2026-12-01):

| | `androidx.javascriptengine` (JavaScriptSandbox) | `quickjs-kt` (QuickJS, in the app) |
|---|---|---|
| Isolation | separate process, strong | same process; QuickJS has no file, network or Android access unless we give it |
| Works on | phones whose WebView supports it (check at run time) | every phone, the same everywhere |
| Speed and size | starts a process; small | fast start; adds a few MB per ABI |
| Async and network | promises; we pass data in and out | promises and Kotlin `suspend` bindings |

**Chosen: `quickjs-kt`**, with one door to the outside: a `fetch` that goes through the
app's own HTTP client and the same address guard web modules use (no local or private
addresses). Why: it works on every phone the same way, which Mochy's "smooth on a slow
phone" habit needs, and the script only gets what we bind. The script returns the same JSON
shapes as a web module, so `BlockJson` reads it and nothing else changes. JavaScriptSandbox
stays a later option for extra isolation where the phone supports it.

Sources: developer.android.com/jetpack/androidx/releases/javascriptengine,
github.com/dokar3/quickjs-kt.

## About the design

The Figma copy misses many pages, so it does not decide the blocks or the shelf styles.
The contract decides them. Figma helps later, for the look only.
