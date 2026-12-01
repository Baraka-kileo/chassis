# How we build Chassis

This is the way of working for every person and every AI on Chassis. It comes from reading all of
Mochy's docs and code, and Mochy 9's module contract (github.com/realidkroo/mochypck). It keeps
what Mochy does well and fixes what Mochy does badly. Read it before you design anything.

Chassis is a fork of Mochy Music by realidkroo (GPL-3.0). AGENTS.md is still the law; this page
adds to it.

---

## 1. How Mochy's developer thinks (keep all of this)

| Habit | What it looks like in Mochy | Do the same |
|---|---|---|
| **Describe, don't run** | A look, a player, a page is JSON. The app draws it with its own parts. Nothing from a module runs as code. | A new feature starts as a **shape** that the app draws, not as code a module runs. |
| **Forgiving input** | `"12"` and `12` both work. Unknown fields are ignored. Every number is clamped. An unknown block is skipped. | Every new field has a default and a range. Old phones skip what they don't know. Nothing a module sends can crash the app. |
| **One manifest grows** | "Every page of this wiki just adds one more thing to the same manifest." | Never a second file format for the same module. Add a key to `manifest.json`. |
| **Ladder of power** | JSON (anyone) → server (anyone) → JS script (anyone, sandboxed) → Kotlin pack (anyone, the user says yes) → signed code (only Mochy). | Use the lowest rung that can do the job. |
| **The person stays in charge** | One switch per module. A look gives your settings back when it goes off. Your manual change wins. | Every module choice can be undone. The person's pick beats the module's pick. |
| **Safe by allowlist** | Routes, settings and screens that a module can touch are listed one by one. Login, backup and Modules can never be taken over. | New callers and settings go through an allowlist. Never a denylist. |
| **Smooth on a slow phone** | Tested on a Redmi Note 11 Pro. Per-frame values are read in `graphicsLayer`, never in composition. Loops rest when hidden. | Same rules. Measure on a mid phone before you say it is fast. |
| **Docs ship with the code** | "Update the wiki in the same change." | Rule 9 of RULES.md: each step ends with docs. |

## 2. Where Mochy goes wrong (do better)

| Problem in Mochy | Why it hurts the vision | What Chassis does |
|---|---|---|
| **Mochy 9's `CatalogModule` is YouTube-shaped.** It uses `BrowseEndpoint.pageType`, `WatchEndpoint`, `videoId`, `visitorData` and YouTube's search filter codes. | A Spotify pack must fake YouTube ideas. The app still thinks in YouTube. | Neutral shapes: `Item`, `ItemRef` (a ticket that only its module reads), `Shelf`, `PageResult`, `PlayableTrack`. The app never reads an id. |
| **One giant interface.** `CatalogModule` has about 50 methods: search, home, artist, streams and sync together. | You can't take Home from one service and Search from another. | One small job per block: `HomeModule`, `PageModule`, `PlayModule`, then Search, Library, Radio. A module implements only what it has. |
| **Layout can't show module data.** Page blocks (`songs`, `albums`) read fixed sources: library, liked, subject. Static rows take YouTube ids. | A JSON Home page can't show a Spotify shelf. | Page blocks get a module source (see section 4). Layout and data meet in one place. |
| **The same number means two things.** Mochy 9 calls its contract "api 4" (Catalog, Cover, Canvas). Chassis also used 4 (Home, Pages, Play). | Two meanings for one version breaks trust and future merges. | Fixed: Chassis jobs are optional interfaces, which by Mochy's own rules need no bump, so the api stays 3. |
| **Docs mix levels.** A beginner page sits next to dev notes. Rules are spread over 5 pages. | Hard to follow. AI tools get only part of it. | Each block has one page with a fixed order (section 5). One rules table. |

## 3. The architecture: three layers

```
LAYOUT   where things go and how they look      JSON pages, players, looks (Mochy's system)
   │        reads ↓
SHAPES   what the things are                     Item, Shelf, Page, PlayableTrack (modules/api)
   │        filled by ↓
SOURCES  who gives the things, and how           JSON files · server · JS script · Kotlin pack
```

- **Layout** is always JSON. Mochy already built this layer well: pages, takeovers (`replaces`),
  live blocks, callers, safe settings. We reuse it. We don't build a second layout system.
- **Shapes** are the one contract. They are the same in every transport. `BlockJson` reads them
  from JSON for web modules and zips; the bridge sends them for code.
- **Sources** use the lowest rung that works:

| The module needs… | Use | Why |
|---|---|---|
| fixed lists (curated shelves, a mix) | **static JSON files** | free to host on GitHub, no code at all |
| data from a public API, no login | **a server**, or a **JS script** | same shapes; the script needs no host |
| a login (Spotify, Tidal, Apple) | **a JS script** | the token stays on the phone; a server would see it |
| heavy work (YouTube cipher, web views) | **a Kotlin pack** | only code can do it; the person approves it |

### The customisability rule (decided 2026-12-01 with the owner)

**Everything people see is designable, not only arrangeable.** The player is the bar: it is made of
pieces (cover, title, text, button, row, column, stack, shape, image) and every piece is styled
(size, colour, corners, glass, shadow, animation, shaders). Pages must reach the same bar, so no
two modules' apps have to look alike: not every Home, Search, album or artist page the same.

- **Every component, to the maximum.** Not only pages: every part we build (menus, sheets,
  dialogs, buttons, empty states, settings rows, the module pick screen, anything new) is
  designable as far as it can go. Learn from Mochy's player style; where a better way serves the
  vision, use the better way and say why.
- **One design engine.** Song rows, album and playlist cards, shelf layouts and page headers are
  drawn with the **player's pieces and styles**, never with a second, smaller system. Learn it
  once, design anything.
- **Fixed design is a bug.** A piece of the app that only has one look (a card, a row, a header)
  gets a JSON template with a sensible default that looks like today. A shelf style the app
  can't draw (`big-card`, `grid`, `chips`) is a gap, not a feature.
- **New features arrive as blocks.** Anything new (listen together, social, video) comes as a
  block that modules fill and looks design, never as a hard-coded screen. That is how the app
  stays open to things nobody has thought of yet.
- **One design model: the player's** (owner, 2026-12-01). Pages use the player's bricks, one
  action per tap from the player's own list (`ButtonKind`, `actionTarget`) plus item actions
  (open, play, save, menu), settings as the glue (a filter chip sets a setting; `when` and
  `states` react to it), and the same `on` and styles. If you can design the player, you can
  design any page, with nothing new to learn. The **one new idea is templates for lists**: design
  one song row or card from bricks with fields like `{title}`, `{subtitle}`, `{cover}`,
  `{duration}`, and the app repeats it lazily. Finish line: a Spotify-like library page built
  from bricks, 2,000 songs, smooth on a cheap phone, no crash.
- **Page state is not a setting.** A tap that changes a filter chip, list or grid, or the sort
  sets page state: kept on that page only and cleared when you leave. A tap that changes the
  theme or the sources sets a saved setting. Same actions; each says which kind it sets.
- **Long lists stay light.** Inside a long lazy list, blur, glass, shaders and shadows are made
  simpler on their own; one piece marked "hero" keeps the full effect.
- **Every module says its contract version** (`"contract"` in the manifest). Old versions keep
  working for a while; a version newer than the app is not loaded.
- **A module never crashes the app.** Anything a module asks for (a screen, a route, a value)
  is checked first; what can't work shows a short note, never a crash.
- **Check every step against this rule** before calling it done: "can a module change how this
  looks, and not only what is in it?" If not, say so in the report.

So the answer to "is everything JSON?" is: **the layout is always JSON, the shapes are always the
same, and the source picks its rung.** A module never needs code just to show something.

## 4. What this means for the next steps

1. **Home becomes a page.** Mochy's takeover can already replace `home`. Add one page block:
   `{ "type": "shelves", "from": "home" }` draws every module's Home shelves, in the person's
   order. Then a look can rebuild the whole Home in JSON, and Arrange Home shelves stays the
   simple way.
2. ~~Page blocks take a module source.~~ **Decided against (2026-12-01):** the `shelves` block
   (`from: home | page | search | library`) already brings any module's data into any page.
   A second path on `songs` and `albums` would be two ways to do one thing. Module data enters
   layout through `shelves` only; new looks for it are new shelf styles.
3. **Search, Library and Radio are blocks** (built): Search and Library answer with shelves,
   Radio with songs, through the queue's own radio hook.
4. **Wrap YouTube** as the first built-in source for each block. It is unplugged when every block
   has it as a module.
5. **A script source** for login services, after the blocks exist.

## 5. How every block page in the docs is written

The same order each time, like Mochy's best pages (the player pages):

1. **What it is**: two sentences, plain words.
2. **Where you see it**: the screen and what the person can do.
3. **How it works**: a small flow (`a → b → c`).
4. **Files**: a tree of the module's folder.
5. **The smallest module**: a whole working example to copy.
6. **Fields**: a table with field, what it is, default, range.
7. **Rules the app checks**: a table with rule and what happens.
8. **What the person can change**.
9. **What works today / not yet**.

No links into the code from hosted pages: the reader has no code. Put the example on the page, with
a copy button. "For devs" notes go in `docs/chassis/`, not in the wiki.

## 6. Working rules for an AI on this project

- **Read before you build.** Before a new feature, find what Mochy already has for it (wiki, then
  code). Reuse it. Don't build a parallel system.
- **Decide and say why.** Give one recommendation with the reason. Don't flip because the person
  pushes back; change only when they bring a new fact, and say which fact changed it.
- **Batches, tested together.** Build a whole step, compile it, run its tests, then report once.
- **Every step ends with:** compile, tests, docs, a short plain report, and what is not done.
- **The Kotlin compile doesn't check resources.** A new string in `res/values/` can still break
  the APK (an `'` must be written `\'`). Before you hand over an APK, run
  `:app:assembleArm64FossDebug`, not only `compileArm64FossDebugKotlin`.
- **Prove a safety promise with a test before you trust it.** QuickJS 1.0.4 said nothing about
  stopping a stuck script; a `while(true){}` test showed the app would hang, which led to 1.0.19.
  Every limit a module can hit (time, memory, size) has a test.
