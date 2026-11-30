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
| Library | "What did the user save?" | the user's account and the phone's own data |

So you can pick YouTube for Home, Spotify for Search and only your phone for Library.
If these were one block, you could not do that.

**Recommendations** is not a screen. It feeds other blocks: Home shelves, radio and the
queue that plays after a song.

## The block list

| Block | What the module gives | Mochy today |
|---|---|---|
| Home | shelves for the start screen | Fixed in `HomeViewModel.kt`, calls YouTube directly |
| Search | shelves for a search text | Fixed, YouTube |
| Pages | the shelves of one album, artist or playlist | Fixed, YouTube |
| Library | the user's saved items | Local database plus YouTube account |
| Recommendations | "more like this" items, radio | Fixed, YouTube |
| Audio source | a stream for a song | **Module**: `SourceModule` (`AudioSource`) |
| Matching | finds the same song on another service | Inside each `SourceModule` (`MatchedTrack`) |
| Lyrics | lyrics text | **Module**: `LyricsModule` |
| Info | details: credits, album, year | **Module**: `MetadataModule` |
| Settings | the module's own settings | **Module**: `ModuleFields` |
| Look | theme, player style, colours | **Module**: `LookModule` |
| Menus | the actions in a long-press menu | Fixed |

Bold "Module" means the block already exists in Mochy's contract
(`modules/api/.../MochyModule.kt`). The other blocks are new work.
