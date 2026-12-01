# Blocks

A **block** is a job in the app that modules fill. The app asks the block a question. A
module gives the answer.

## Terms

| Term | Meaning |
|---|---|
| **block** | A slot in the app that modules fill, for example Home or Lyrics. |
| **piece** | One thing that a module gives to a block, for example one shelf or one lyrics text. |
| **shelf** | A row or group on a screen with a title and items, for example "Recently played". |
| **blending** | More than one module fills the same block, and the app mixes the pieces. |
| **screen** | What you see. A screen shows the answers from one or more blocks. |

## Screens and blocks are not the same thing

Home, Search, Library and an album page are all **screens**, and they all look alike: a
list of shelves. So all of them use the same shape (see [contract/HOME.md](contract/HOME.md)).

They are different **blocks** because the app asks a different question with different
input:

| Block | The question | Input |
|---|---|---|
| Home | "What do I show now?" | nothing |
| Search | "What matches this text?" | the text, and later filters |
| Pages | "Show this one thing." | one item (an album, artist, playlist) |
| Library | the user's saved items | **Block**: `LibraryModule`, shown under the phone's own library; saving through `LibraryEditModule` |

So you can pick YouTube for Home, Spotify for Search and only your phone for Library.
If these were one block, you could not do that.

**Recommendations** is not a screen. It feeds other blocks: Home shelves, radio and the
queue that plays after a song.

## The block list

| Block | What the module gives | Mochy today |
|---|---|---|
| Home | shelves for the start screen | **Block**: `HomeModule`. YouTube's feed comes from the built-in YouTube module (`YouTubeModule`), which can be switched off |
| Search | shelves for a search text | **Block**: `SearchModule`; YouTube's search is the YouTube module |
| Pages | the shelves of one album, artist or playlist | **Block**: `PageModule`; YouTube's pages come through the YouTube module |
| Play | the songs a ticket plays | **Block**: `PlayModule` |
| Library | the user's saved items | **Block**: `LibraryModule` shows them, `LibraryEditModule` saves and changes playlists ([LIBRARY-EDITS.md](contract/LIBRARY-EDITS.md)). YouTube's library goes through the YouTube module |
| Recommendations | "more like this" items, radio | **Block**: `RadioModule` continues a module's queue. YouTube's up next is the YouTube module |
| Audio source | a stream for a song, hi-res too (codec, sample rate) | **Module**: `SourceModule` (`AudioSource`) |
| Matching | finds the song the player knows | **Block** in the app (`MatchingBlock`), not a module job yet |
| Lyrics | lyrics text | **Module**: `LyricsModule` |
| Info | details: credits, album, year | **Module**: `MetadataModule` |
| Settings | the module's own settings | **Module**: `ModuleFields` |
| Look | theme, player style, colours | **Module**: `LookModule` |
| Menus | the actions in a long-press menu | Fixed |

| Account | a sign-in for the module's service | **Module**: `SignInSpec`; web and script modules ask with a `signIn` block ([ACCOUNT.md](contract/ACCOUNT.md)) |

**Who fills each block.** Settings → Modules → "Who fills each block" picks the modules for Home,
Search, Library and Radio, one switch each.

Bold "Module" means the block was already in Mochy's contract. Bold "Block" means Chassis
added it as an optional job (module api stays 3). The rest is new work.

**Hi-res audio** is the Audio source block's job. A source module can already send lossless
streams with their codec and sample rate, and the person orders the sources. Every other
block hands songs to it, so a hi-res module plays everything.
