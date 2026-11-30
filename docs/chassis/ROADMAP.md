# Roadmap: wrap first, unplug later

Each step ends with an app that builds and plays music, and with updated docs: the plan
here and the builder guide in `docs/wiki/` (see rule 9 in [RULES.md](RULES.md)).

| Step | What | Done when |
|---|---|---|
| 1 | **Contract first.** Grow Mochy's `modules/api` and the bridge with the new block shapes. Add 1 to the version. | The shapes compile, and the bridge test passes. |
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
- **Next:** step 3, wrap YouTube's Home feed as a module (23 places, its own plan first).
  Then Matching as a module job, then Search.

## About the design

The Figma copy misses many pages, so it does not decide the blocks or the shelf styles.
The contract decides them. Figma helps later, for the look only.
