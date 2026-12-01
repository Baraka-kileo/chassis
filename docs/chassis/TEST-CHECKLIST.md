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
- Showcase (everything at once):
  `https://raw.githubusercontent.com/Baraka-kileo/chassis/proof/home-block/docs/modules/showcase/manifest.json`
- Design tour (cards, space, colours, lists; JSON only):
  `https://raw.githubusercontent.com/Baraka-kileo/chassis/proof/home-block/docs/modules/design-tour/manifest.json`
- Only in Chassis (only what original Mochy can't do):
  `https://raw.githubusercontent.com/Baraka-kileo/chassis/proof/home-block/docs/modules/chassis-only/manifest.json`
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

## 11. The showcase module (everything a module can change, at once)
Turn off the other samples and looks. Add the showcase (link at the top) and turn it on.
- ⬜ Its module page lists Look, Home, Search, Library, Radio, Pages, Play and Saving
- ⬜ The accent turns pink; the nav bar has 5 tabs: Home, Search, Showcase, Library, Settings
- ⬜ Tapping a tab squishes it, and the lit one hops
- ⬜ Home is the showcase Home: "Showcase", a glass search bar, now playing, then "Sunset mix of the day",
  "Sunset picks", "Mixes" and round "Artists"
- ⬜ Under "A page inside Home": the Rock mix's songs
- ⬜ Play a Coldplay song: "More from Coldplay" fills in; the background follows the cover
- ⬜ The player is the showcase player (big cover, lyrics, pill progress, a row of buttons); ⋮ opens a grid menu
- ⬜ Showcase tab → Theme "Ocean": the accent turns blue and Home says "Ocean picks"
- ⬜ Mood "Rock": Home's picks are only the 4 rock songs and say "· Rock"
- ⬜ Player "Mochy's player": the normal player comes back; "Showcase player" brings this one back
- ⬜ "Lyrics in the player" off: a wave visualizer shows instead of lyrics
- ⬜ "Rounder covers" on: covers get rounder everywhere
- ⬜ "Use the showcase Home" off: the normal Home comes back
- ⬜ Search "queen": Songs and Artists shelves; tap Queen: an artist page with Top songs and More artists
- ⬜ On the artist page, ⋮ → Follow. Library → All shows "Artists you follow"
- ⬜ Long-press a song → Add to a playlist → New playlist works (as in section 10)
- ⬜ Play a rock song from a mix with autoplay on: more rock songs follow first
- ⬜ Settings → the "Showcase" page is in Mochy's settings too
- ⬜ Turn the module off: the colours, bar, player and Home all go back to yours

## 12. YouTube as a module, and who fills each block (rows 1–7)

- ⬜ Settings → Modules: "YouTube Music" is a module, on
- ⬜ Home looks like before: the YouTube feed, chips, load more, charts
- ⬜ Search "abba": YouTube results, filter tabs, load more, suggestions while typing
- ⬜ Open an artist, an album and a playlist: they load as before
- ⬜ Play a song: up next and radio fill as before
- ⬜ Like a song and add it to a playlist (signed in to YouTube): it shows in Library
- ⬜ Profile shows your YouTube account name
- ⬜ With the showcase module on: type "b" in Search: "Blinding Lights", "Bohemian Rhapsody" are suggested
- ⬜ Modules → "Who fills each block" → Home: switch YouTube Music off. Home has no YouTube feed;
  the showcase shelves stay. Switch it on: the feed comes back
- ⬜ Same screen → Search: YouTube Music off. Search shows only the showcase results
- ⬜ Turn the YouTube Music module off: Home, Search and YouTube pages show nothing from YouTube,
  and nothing crashes. Turn it on again: all come back

## 13. Designable pages (row 3b, with the showcase module on)

- ⬜ Home → "Sunset picks": each song is a rounded line with a cover, title, artist, length, a heart and ⋮
- ⬜ Tap the heart on a song: it fills; Library → All shows it under "Liked in the showcase"
- ⬜ "Mixes" is a row of wide cards with the title over the picture and a play button
- ⬜ "Moods" is a row of small buttons (chips); tap "Rock": the Rock mix opens
- ⬜ "Artists" are round
- ⬜ Open the Rock mix: the top is the showcase header (big cover, title, heart, play, ⋮), not Mochy's
- ⬜ "Speed test" → "2,000 songs": fling up and down fast. It stays smooth and doesn't crash
- ⬜ Turn the showcase module off: rows, cards and page tops are Mochy's own again
- ⬜ Showcase tab → "Recently played": the songs use the showcase's song line (cover, heart, ⋮);
  "Your playlists" are the showcase's cards. Tap a heart: the song is liked in your library

## 14. The design tour (turn off the showcase first)
- ⬜ A "Tour" tab is in the nav bar. It opens "Design tour"
- ⬜ 1. Cards: plain, glass, gradient with a border; the last card opens "Card lab"
- ⬜ Card lab: corners 0/12/40, padding 4/20/40, three borders, three glass strengths
- ⬜ 2. Space: the gaps between the lines grow (8, 32, 64); the two rows of A B C have different gaps
- ⬜ 3. Buttons: filled, outline, glass, gradient and square; each one does something
- ⬜ 4. A stack: text on top of a blur
- ⬜ 5. The List / Row / Grid / Compact tabs change how your recent songs show, in round-cover rows and cards
- ⬜ 6. "Show the secret card" shows a yellow card; leave the page and come back: it is hidden again
- ⬜ Now playing, stats and pinned songs show; "Show the live blocks" off hides them
- ⬜ 7. Accent colour and cover corners change the whole app

## 15. Only in Chassis (turn off the showcase and the Design tour first)
- ⬜ A "Chassis" tab is in the nav bar. It opens "Only in Chassis"
- ⬜ 1. Shelves from the module: a big card with a play button, a grid, mood chips, round artists; Home has them too
- ⬜ 2. A tap on a mix opens its page with a big cover, title and three round buttons (the module's header)
- ⬜ 3. Mood → Rock: the shelves change
- ⬜ 4. "queen" search results show; Search with "b" suggests songs
- ⬜ 5. Long-press a song → Save: it shows under 5
- ⬜ 6. Your recent songs and playlists use yellow rows and round cards
- ⬜ 7. "Show the hidden card", go to Home, come back: the card is hidden again
- ⬜ 8. "Who fills each block" and "Arrange Home shelves" open (no "screen missing" note)
- ⬜ 9. Home → Speed test → "2,000 songs" scrolls smoothly

