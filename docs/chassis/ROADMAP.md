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

## The next small proof

Step 2 and the start of step 3 together: Home asks the block layer for shelves, and a
wrapped YouTube module answers with one or two of today's shelves. Everything else on
Home stays as it is.

## About the design

The Figma copy misses many pages, so it does not decide the blocks or the shelf styles.
The contract decides them. Figma helps later, for the look only.
