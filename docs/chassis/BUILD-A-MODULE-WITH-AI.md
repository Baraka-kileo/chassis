# Build a Chassis module with an AI

Copy this whole page into an AI tool (Claude, ChatGPT, Gemini, Cursor…). Then add one
sentence about your idea, for example: *"Make a module that puts my favourite albums on
Home."* The page tells the AI everything it needs.

---

## For the AI: what you are building

You are making a **module** for **Chassis**, an Android music app. Chassis is a fork of
Mochy Music by realidkroo (GPL-3.0). The app never knows any music service by name.
Modules add everything: shelves on the Home screen, pages, songs to play, lyrics and more.

A module is **plain JSON files** served from a web address. No code runs inside the app.
The app reads the JSON and draws everything with its own parts.

There are two ways to serve the files. Pick the one that fits the idea:

| Way | When to use it | Example |
|---|---|---|
| **Static files** | the shelves don't change often | a folder on GitHub, read through `raw.githubusercontent.com` |
| **A small server** | the shelves change, or depend on settings or an account | any web host that answers `GET` requests with JSON |

## The files

Every module is a folder. The app adds it from the link to its `manifest.json`.

```
my-module/
├── manifest.json     what the module is and what it answers
├── home              GET: the shelves for Home
├── find              GET find?q=…: the shelves for a search (a server only)
├── library           GET: what the person saved, as shelves
├── radio             GET radio?title=&artist=: more songs like a seed
├── page/
│   └── <id>          GET: the page for one ticket (an album, a playlist, a "see all")
└── tracks/
    └── <id>          GET: the songs one ticket plays
```

`<id>` is a **ticket id** that you choose, for example `mix` or `s1`. When someone taps an
item, the app asks for `page/<id>` or `tracks/<id>`. A server can make these answers on the
fly. Static files are just files with these names, with no `.json` at the end.

### manifest.json

```json
{
  "id": "my-module",
  "name": "My module",
  "version": "1.0",
  "description": "One line about what it adds",
  "author": "your name",
  "icon": "icon.png",
  "resources": ["home", "page", "tracks"]
}
```

`resources` lists what the module answers: any of `home`, `find`, `library`, `radio`, `page`, `tracks`. Leave
out what you don't have: a module with only shelves lists `["home"]`.

### home

```json
{
  "shelves": [
    {
      "id": "picks",
      "title": "My picks",
      "style": "list-grid",
      "more": "all-picks",
      "items": [
        { "id": "s1", "kind": "song", "title": "Blinding Lights", "subtitle": "The Weeknd", "playable": true }
      ]
    }
  ]
}
```

**Shelf fields:**

| field | what it is | needed? |
|---|---|---|
| `id` | a short name that never changes, like `"picks"`. People hide, move and restyle shelves by it | yes |
| `title` | what people read above the shelf | yes |
| `items` | the things on the shelf (see below). A shelf with no items is left out | yes |
| `style` | how the shelf is drawn (see below). Default `"row"` | no |
| `subtitle` | a small line under the title | no |
| `more` | a ticket id for "See all". Tapping the title opens `page/<more>` | no |

**Item fields:**

| field | what it is | needed? |
|---|---|---|
| `id` | the ticket id. The app sends it back in `page/<id>` or `tracks/<id>` | yes |
| `title` | the main text | yes |
| `kind` | `"song"`, `"album"`, `"artist"` or `"playlist"`. Default `"song"`. An artist gets a round picture | no |
| `subtitle` | the second line, for example the artists | no |
| `art` | a picture link. It must start with `https://` | no |
| `durationMs` | the length in milliseconds | no |
| `explicit` | `true` for explicit songs | no |
| `playable` | `true` when a tap can play it | no |

**Styles:**

| style | looks like | good for |
|---|---|---|
| `row` | squares in a row that scrolls sideways | albums, playlists |
| `round-row` | circles in a row | artists |
| `list-grid` | song lines in short columns that scroll sideways | songs |
| `chart` | the same, with a number in front of each line | top lists |
| `list`, `big-card`, `grid`, `chips` | for now `list` is drawn as `list-grid`, the others as `row` | |

An unknown style is drawn as `row`, so newer styles never break older phones.

### page/\<id\>

```json
{
  "header": { "title": "My mix", "subtitle": "5 songs", "kind": "playlist", "description": "Made by me", "playable": true },
  "shelves": [
    { "id": "songs", "title": "My mix", "style": "list", "items": [ { "id": "s1", "title": "Blinding Lights", "subtitle": "The Weeknd", "playable": true } ] }
  ]
}
```

`header.playable: true` shows the play and shuffle buttons. They play `tracks/<id>` of the
same ticket.

### tracks/\<id\>

```json
[
  { "id": "s1", "title": "Blinding Lights", "artist": "The Weeknd", "duration": 200 }
]
```

One entry for a song, many for an album or a mix. `duration` is in seconds (or give
`durationMs`). `album` and `isrc` help the app find the exact song. The app finds the song
and plays it from the audio sources the person put first, including hi-res sources.

### find (search)

`GET find?q=<what the person typed>` answers with **the same JSON as `home`**:
`{"shelves": [...]}`. The shelves show at the top of the search results, with the module's
name under each title. No results: `{"shelves": []}`. Search needs a server, because a
static file can't read the words. (The name is `find` because `search` is already the call a
song source answers.)

### library

Answers with **the same JSON as `home`**: what the person saved (liked songs, their
playlists). It shows in Library under their own music. `?kind=song|album|artist|playlist`
asks for one kind. Nothing saved or nobody signed in: `{"shelves": []}`.

### radio

When songs from this module run out, the app asks for more like the last one:
`GET radio?title=…&artist=…` (plus `album`, `isrc`, `duration` in seconds, `id` when the
song was this module's, and `cursor`). Answer `{"tracks": [ … ], "cursor": "…"}` with songs
shaped like `tracks/<id>`. Leave the cursor out on the last part. A static `radio` file is
a fixed "after these, play these" list.

## With a server: settings, more and filters

A server gets extra information as query parameters on every request:

- every setting from the manifest's `"settings"` list, for example `?region=jp`
- `cursor`: on `home` and `page`, when the app asks for more (send `"cursor": "…"` in your
  answer to say there is more, and leave it out when there is no more)
- `chip`: on `home`, the filter the person tapped

Settings in the manifest:

```json
"settings": [
  { "key": "region", "label": "Region", "type": "select", "default": "us",
    "options": [ { "value": "us", "label": "United States" }, { "value": "jp", "label": "Japan" } ] },
  { "key": "mix", "label": "Show the mix shelf", "type": "toggle", "default": "true" }
]
```

## Rules the app checks

| rule | what happens |
|---|---|
| answer `home` and `find` within 8 seconds, `library` within 10, `page`, `tracks` and `radio` within 15 | a slow answer is left out this time, and the other modules' shelves still show |
| answer with valid JSON | anything else counts as "no shelves", never a crash |
| tickets belong to the module that sent them | the app stamps every ticket with your module, so you can't open another module's tickets |
| pictures must be `https://` links | other links are dropped |
| a queue holds up to 100 songs | longer lists are cut |
| `"explicit": true` items | hidden on Home and in Search when the person hides explicit songs |

And three rules from the project:

- **No paywalls and no ads.** Modules stay free.
- **No secrets in ticket ids or titles.** They can end up in logs.
- **Keep the credit** to Mochy Music and Chassis in anything you copy.

## How to test

1. Put the folder online. For GitHub: push it to a public repository. The link to paste is
   `https://raw.githubusercontent.com/<you>/<repo>/<branch>/<folder>/manifest.json`.
2. In Chassis: **Settings → Modules → Add a module → paste the link**.
3. Turn the module on. Its shelves show on Home.
4. **Settings → Modules → Arrange Home shelves** lists them. Hide, move or restyle them
   there.

## Done when

- [ ] Pasting the manifest link adds the module, and it says what it adds.
- [ ] The shelves show on Home after you turn it on, and leave when you turn it off.
- [ ] A tap on a song plays it. A tap on an album or playlist opens its page.
- [ ] "See all" opens the `more` page.
- [ ] With `find`: a search shows the module's shelves at the top of the results.
- [ ] With `library`: the shelves show in Library, on the All tab.
- [ ] With `radio` and autoplay on: after the module's songs end, the radio's songs play.

---

### Extra: a module in Kotlin (only for people who build Chassis themselves)

The app only runs Kotlin modules that are signed with the same key as the app. So this is
for people who build Chassis from its code. Implement `HomeModule`, `SearchModule`,
`LibraryModule`, `RadioModule`, `PageModule` and `PlayModule` from `com.mochyy.mochymusic.module` (module api 3, the jobs are optional). The full example is
`modules/sample-home` in the Chassis repository.
