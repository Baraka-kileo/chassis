# Chassis: the vision

Chassis is a music app that you build from modules. It started as a fork of
[Mochy Music](https://github.com/realidkroo/mochy-music) by realidkroo (GPL-3.0).

## The goal in one line

**Change the module, not the app.**

## What this means

- The app is a frame (a "chassis"). It draws screens, plays audio and keeps your settings.
- The app does not know any service. App code never says "YouTube", "Spotify" or
  "Jump back in".
- Modules do all the service work. A module fills one or more **blocks** (see
  [BLOCKS.md](BLOCKS.md)).
- You pick the module for each block. Example: recommendations from YouTube, audio from
  Spotify.
- The settings are modular too. Each module brings its own settings.

## First target

The Spotify module alone must give a full Spotify app: Home, Search, pages, Library,
radio and settings.

## Later

- **Blending**: more than one module fills the same block, and the app mixes the results.
- A recommendation mixer.
- Other media: video, podcasts, audiobooks.
- The new design and theme. Customisability comes first, the look comes later.

## What we leave for later

Rust, WebAssembly, iOS and audiophile ideas from the research stay on the shelf until the
blocks work.
