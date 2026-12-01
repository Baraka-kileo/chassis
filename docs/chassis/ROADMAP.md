# Roadmap: wrap first, unplug later

Each step ends with an app that builds and plays music, and with updated docs: the plan
here and the builder guide in `docs/wiki/` (see rule 9 in [RULES.md](RULES.md)).

| Step | What | Done when |
|---|---|---|
| 1 | **Contract first.** Grow Mochy's `modules/api` and the bridge with the new block shapes, as optional jobs (the version stays 3). | The shapes compile, and the bridge test passes. **Done.** |
| 2 | **Block layer.** A part of the app that asks the modules for each block and collects the answers. | Home can ask "who fills Home?" and get a list. **Done** (Home, Search, Pages, Play). |
| 3 | **Every screen becomes a block:** Library and Radio join Home, Search and Pages. Page blocks read module data. | Each main screen can be filled by a module. **Done.** |
| 4 | **The script source:** a JS engine in the app (quickjs-kt) with a guarded `fetch`, for services that need a login. | A script module can log in and fill Home; its token never leaves the phone. |
| 5 | **Spotify module.** It fills every block alone. | The Spotify module alone gives a full Spotify app. |
| 6 | **Wrap YouTube.** Move the existing YouTube code into a module, block by block. No rewrite. | Home looks the same as before, but its shelves come from the YouTube module. |
| 7 | **YouTube becomes removable.** | The app builds and runs with the YouTube module switched off or removed. |
| 8 | **Later:** blending, a recommendation mixer, other media (video, podcasts, books), the new design. | — |

**Why Spotify comes before wrapping YouTube** (changed 2026-12-01, agreed with the owner):
wrapping YouTube only moves code that already works, and nobody sees a change. Spotify alone
filling the app is the real test of the shapes. If a shape is wrong, Spotify shows it, and it's
cheaper to fix before 23 YouTube places depend on it.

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
- **Fix batch done (tested on a phone):** covers for module items with no picture, found
  songs remembered (a second tap plays at once), Mochy's store card hidden in this fork.
- **Step 3 done:** Library and Radio blocks (contract/LIBRARY-RADIO.md). Page blocks reading
  module data was dropped: the `shelves` block already does it (ENGINEERING.md, section 4).
- **Step 4, first half done:** the script source (`modules/script`, wiki "Script modules",
  `docs/modules/sample-script`). A module with `"script": "main.js"` answers every block on the
  phone with the same JSON. The login part comes with step 5, where a real service needs it.
- **Next:** step 5 (Spotify): the sign-in flow, then the module.
- Every built thing waits in [TEST-CHECKLIST.md](TEST-CHECKLIST.md) for a phone test.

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

**Version (checked 2026-12-01): quickjs-kt 1.0.19.** 1.0.4 (built for our Kotlin 2.3) can't
stop a script stuck in an endless loop: a test proved the call hangs. Interrupts came in July
2026 and were fixed on 2026-11-06 (1.0.17). 1.0.17+ is built with Kotlin 2.4; our 2.3 compiler
reads it (Kotlin reads one version ahead), and the app build passes. 1.1.0 has a breaking change,
so not yet. Each call: fresh engine, 32 MB memory, 512 KB stack, 20 s timeout, and the caller's
cancel stops it at once (tests in `modules/script`).

Sources: developer.android.com/jetpack/androidx/releases/javascriptengine,
github.com/dokar3/quickjs-kt.

## About the design

The Figma copy misses many pages, so it does not decide the blocks or the shelf styles.
The contract decides them. Figma helps later, for the look only.
