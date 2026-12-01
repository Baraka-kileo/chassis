# Phone test checklist

Everything built on `proof/home-block`, waiting for a test on a real phone. Tick a box when it
works. When something fails, write what you saw next to it (or send a screenshot).

**Before you start**
- Install the newest test build (the app first, then `chassis-sample-module.apk`).
- JSON sample: Settings → Modules → Add a module → Add from a link →
  `https://raw.githubusercontent.com/Baraka-kileo/chassis/proof/home-block/docs/modules/sample-shelves/manifest.json`
- Script sample:
  `https://raw.githubusercontent.com/Baraka-kileo/chassis/proof/home-block/docs/modules/sample-script/manifest.json`
- JSON Home page:
  `https://raw.githubusercontent.com/Baraka-kileo/chassis/proof/home-block/docs/modules/sample-home-page/manifest.json`
- The JSON sample and the sample app are both called "Sample shelves". Turn on one at a time.

Legend: ✅ passed on a phone · ⬜ not tested yet

## 1. Home block
- ✅ Most Played shows on Home after a few songs played past 30 seconds
- ✅ The JSON sample's "Sample picks" and "Sample mixes" show on Home
- ⬜ Turning the module off takes its shelves off Home
- ⬜ Arrange Home shelves: hide, move up and down, "Show as"
- ⬜ Arrange Home shelves now has a reorder icon and an arrow (no "+")

## 2. Pages and Play blocks
- ✅ A tap on a sample song plays it (1–2 s wait the first time)
- ✅ A tap on "Sample mix" opens its page, with Play and Shuffle
- ⬜ The page's line under the title reads "5 songs · From the sample module" (no "F" circle)
- ⬜ Play and Shuffle on the page play the 5 songs
- ⬜ "Sample picks ›" opens the see-all page
- ⬜ "Most Played ›" opens its list

## 3. Covers
- ⬜ Sample songs show real covers (they used to be grey squares); they can take a second to appear
- ⬜ "Sample mix" shows a cover (the first song's)
- ⬜ A second tap on the same song plays at once (the app remembers the song it found)

## 4. Search block
- ⬜ With the sample **app** on, search "espresso": a "From the sample" shelf shows at the top. (No match: try "lights")
- ⬜ A tap on a song in it plays

## 5. Library block
- ⬜ With the JSON sample on: Library → All shows "Saved in the sample", with "Sample shelves" under the title
- ⬜ A tap on "Sample mix" there opens its page
- ⬜ With the sample **app** on instead: the same shelf shows

## 6. Radio block
- ⬜ Autoplay on. Play "Sample mix" and skip to its last song. After it, the radio's songs follow
  (JSON sample: Dancing Queen, Mr. Brightside, Shape of You)
- ⬜ After the radio's songs, the app's usual radio keeps playing
- ⬜ Autoplay off: the queue ends after the mix

## 7. JSON Home page (the `shelves` page block)
- ✅ The JSON Home page replaces Home ("Listen now", search bar, now playing)
- ⬜ With the JSON sample on, its shelves show inside that page
- ⬜ "More from …" fills when a sample artist plays (needs the sample **app**: play Dua Lipa)
- ⬜ "Open the normal Home" opens the old Home; the "Use this Home" switch brings it back

## 8. Settings
- ⬜ The "Module Store" card is gone from Settings (Mochy's store only answers official builds)
- ⬜ Each module's page lists what it adds: Home shelves, Search, Library, Radio, Pages…

## 9. Script modules (a module's JavaScript, run on the phone)
Add the script sample (link at the top). Turn the other samples off.
- ⬜ Adding it shows "Sample script" with Home shelves, Search, Radio and Pages
- ⬜ Home shows "Script picks" and "Script mixes"
- ⬜ Search "queen": a "From the script" shelf with Bohemian Rhapsody and Dancing Queen
- ⬜ After that search, Home shows a shelf "You searched for “queen”" (the script remembers)
- ⬜ "Everything" opens a page of 8 songs; Play plays them
- ⬜ Autoplay on, play a song from it to the end: the script's radio songs follow
- ⬜ Turn on airplane mode, close and reopen the app: the shelves still show (the script was kept)
- ⬜ The app stays smooth while the script answers (no freeze when Home opens)

## 10. Saving and playlists (with the script sample)
Remove and add the script sample again, so the new version loads (link at the top).
- ⬜ Its module page lists "Saving"
- ⬜ Long-press "Levitating" on Home → "Save to your library". Library → All shows "Liked in the script" with it
- ⬜ Open "Everything": Levitating's heart is filled; tap another song's heart, it fills at once
- ⬜ Long-press a song → "Add to a playlist" → "New playlist" → type "Road" → it says "Added to Road"
- ⬜ Library shows "Playlists in the script" with Road; open it: the song is there
- ⬜ Long-press another song → "Add to a playlist" → Road. Road now has 2 songs
- ⬜ On Road, long-press a song → "Remove from this playlist": it goes
- ⬜ On Road, ⋮ → "Rename playlist" → "Trip": the title changes
- ⬜ On Road, ⋮ → "Delete playlist" asks first; yes takes you back and Trip is gone from Library
- ⬜ On "Everything", ⋮ → "Save to your library": it shows under "Playlists in the script"
- ⬜ Long-press "Levitating" → "Remove from your library": it leaves Library
