<div align="center">

<img src="assets/melody_logo.png" width="140" alt="Melody Logo" style="display: block; margin: 0 auto"/>
<h1>Melody</h1>
<p>A Spotify-styled Android music client that fuses Spotify personalization and YouTube Music streaming</p>

[![Latest release](https://img.shields.io/github/v/release/amorish/Melody?style=for-the-badge)](https://github.com/amorish/Melody/releases/latest)
[![GitHub license](https://img.shields.io/github/license/amorish/Melody?style=for-the-badge)](https://github.com/amorish/Melody/blob/main/LICENSE)
[![Downloads](https://img.shields.io/github/downloads/amorish/Melody/total?style=for-the-badge)](https://github.com/amorish/Melody/releases)

</div>

<img src="assets/git_banner.webp" width="100%" alt="Melody Banner" style="border-radius: 12px; margin-bottom: 16px"/>

## What is Melody?

**Melody** is a customized Android music client fork of [Meld](https://github.com/FrancescoGrazioso/Meld) and [Metrolist](https://github.com/MetrolistGroup/Metrolist), redesigned from the ground up with a **Spotify Mobile-inspired UI & UX**. It connects to your Spotify account for personalized recommendations, search, and home content — while streaming audio through YouTube Music (with optional lossless Qobuz playback).

### Why Melody?

- **Spotify-like mobile look & feel** — Deep `#121212` true dark canvas, `#181818`/`#242424` elevated cards, `#1ED760` accents, pill chips, compact Home SpeedDial tiles, white Search bar + Browse All category cards, and a floating artwork-tinted MiniPlayer
- **Spotify's personalization** — Your top tracks, favorite artists, and curated playlists from Spotify drive the recommendations
- **YouTube Music's catalog** — Access YouTube Music's vast library for streaming, including rare tracks, live performances, and remixes
- **No developer setup required** — Just log in with your Spotify account directly in the app. No developer dashboard, no Client ID, no extra steps
- **No Spotify Premium required** — Uses Spotify's data APIs (not streaming), so a free Spotify account is all you need
- **Full feature parity** — Keeps 100% of upstream playback, integration, equalizer, sync, lyrics, offline caching, and Android Auto capabilities

## Features

### Spotify-Inspired UI & UX
- **True dark Spotify palette & monochrome branding** — Crisp white-on-charcoal gradient logo (`#0E0E0E` -> `#383838`), deep `#121212` background, `#1ED760` / `#1DB954` highlights, `#B3B3B3` metadata, and pill action buttons
- **Redesigned Home, Search & Library** — Top-row **Shuffle** quick action pill, compact 2-column SpeedDial tiles, horizontal carousels (**Throwback**, **Today's biggest hits**, **Best of artists**, **Albums featuring songs you like**, **Charts**), white Search bar with green-circle mic recognizer, **Spotify Charts** browse category, 3-column Library grid, and inline **Search Your Library**
- **Unified Playlist Pull-Down Search & Sort** — Artwork-tinted gradient headers, single circular back button, pull-down `"Find in playlist"` search bar, and Spotify-style `"Sort by"` bottom sheet across Liked Songs and all playlists
- **Floating MiniPlayer & Now Playing** — Artwork-tinted floating MiniPlayer, full-bleed Now Playing layout with `"Playing from"` header, smooth synchronized lyrics transitions, white circular Play/Pause button, and bottom lyrics preview card
- **Profile Drawer, Last.fm Reports & Adjustable Widget** — Profile sidebar drawer with Recents, Stats (**Last.fm Reports & Charts** tab with scrobbles, top artists, tracks & albums), Settings, Share Profile, and View Profile in Spotify, plus an adjustable dark Spotify-style home widget (compact bar or 2x2 quick shortcuts) & clean offline/retry states

### Spotify Integration
- **Spotify as search source** — Search results powered by Spotify, with automatic YouTube Music matching for playback
- **Spotify as home source** — Home screen populated with your Spotify top tracks, top artists, playlists, and new releases
- **Spotify-only mode** — Option to hide all YouTube-based content and show exclusively Spotify-powered sections on the home screen
- **Smart queue generation** — Recommendation engine that builds radio-like queues from your Spotify taste profile (top tracks/artists across 3 time ranges, genre similarity, popularity matching)
- **Spotify library sync** — Access your Spotify playlists and liked songs directly in the app
- **Spotify-to-YouTube matching** — Fuzzy matching algorithm with local caching for fast, accurate track resolution
- **Manual match override** — Fix any mismatched Spotify track by pasting the exact YouTube / YouTube Music link
- **Spotify album browsing** — Dedicated album screen for Spotify albums with full tracklist, metadata, and one-tap playback
- **Hybrid profile cache** — 3-tier data strategy (GraphQL -> REST API -> local DB) with persistent caching for instant startup loading

### Lossless Audio (Experimental)
- **Qobuz backend** — Optional FLAC and Hi-Res (up to 24-bit / 192 kHz) streaming via Qobuz
- **Deterministic ISRC matching** — Matches Spotify-sourced tracks accurately using ISRC, with fuzzy metadata fallback for YouTube tracks
- **Multi-backend fallback** — Cycles across independent Qobuz resolvers (Monokenny, Jumo, Squid) and falls back silently to YouTube Music if unavailable
- **Configurable quality tiers** — AAC 320 kbps, CD quality (16-bit / 44.1 kHz), or Hi-Res (up to 24-bit / 192 kHz)

### Core Music Features
- Play any song or video from YouTube Music with background playback and caching
- Offline downloads and local audio library management
- Listen Together rooms with synchronized playback and friend requests
- Synced word-by-word and line-by-line lyrics, AI translation, and romanization
- Music recognition with history and Quick Settings tile
- YouTube Music account login & library sync
- Parametric Equalizer with AutoEQ device wizard
- Android Auto support, home screen widgets, Sleep Timer with scheduling, Music Alarms, and Discord Rich Presence
- Playlist CSV / M3U import & export and local backup/restore

## Download

<div align="center">
  <a href="https://github.com/amorish/Melody/releases/latest"><img src="https://github.com/machiav3lli/oandbackupx/blob/034b226cea5c1b30eb4f6a6f313e4dadcbb0ece4/badge_github.png" alt="Get it on GitHub" height="82" align="center"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fadd%2Fhttps%3A%2F%2Fgithub.com%2Famorish%2FMelody"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/refs/heads/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="82" align="center"></a>
</div>

> **First time here?** Open the [Releases page](https://github.com/amorish/Melody/releases/latest), download the latest **`Melody.apk`** (or **`Melody-with-Google-Cast.apk`** if you need Cast support), and install it on your Android device — or tap **Get it on Obtainium** to track and auto-update directly in [Obtainium](https://obtainium.imranr.dev/).

## How the Integrations Work

### Spotify Integration
1. **Authentication** — Log in with your Spotify account directly inside **Settings -> Integrations -> Spotify** (email, Google, Facebook, or Apple) using the built-in WebView. No Client ID or developer app is required.
2. **Data layer** — Uses Spotify GraphQL endpoints with REST fallbacks and a local 6-hour profile cache so Home and Library load immediately on startup.
3. **Playback** — Spotify tracks are resolved to YouTube Music (or Qobuz FLAC when enabled) via ISRC and fuzzy title/artist/duration matching. Incorrect matches can be overridden anytime from the player menu (**Change YouTube version**).

### Qobuz Lossless (Optional)
1. Enable **Use Qobuz for lossless playback** under **Settings -> Integrations -> Spotify -> Audio quality (experimental)**.
2. Choose your preferred quality tier (**AAC 320**, **CD**, or **Hi-Res**), resolver backend (**Monokenny**, **Jumo**, or **Squid**), and regional country code.
3. Settings hot-reload immediately without restarting the app, and any unavailable track falls back silently to YouTube Music.

> **Important — battery optimization:** For reliable background playback and fast song starts, disable battery optimization for the app in Android system settings (**Battery -> Unrestricted**).

## Building from Source

```bash
# Build local debug APK (FOSS flavor)
./gradlew :app:assembleFossDebug
```

Optional secrets in `local.properties` (see [`local.properties.sample`](local.properties.sample)) or GitHub Actions secrets:
- `LASTFM_API_KEY` / `LASTFM_SECRET` — from [last.fm/api/account/create](https://www.last.fm/api/account/create) for Last.fm scrobbling
- `KEYSTORE`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD` — Android release signing credentials for CI builds

## Credits

**Melody** ([amorish/Melody](https://github.com/amorish/Melody)) is a Spotify-UI fork built on top of:

- [**Meld**](https://github.com/FrancescoGrazioso/Meld) by [Francesco Grazioso](https://github.com/FrancescoGrazioso) — Spotify & Qobuz integrations and upstream base
- [**Metrolist**](https://github.com/MetrolistGroup/Metrolist) by [Mo Agamy](https://github.com/mostafaalagamy) — Core YouTube Music client architecture

### Upstream Projects & Libraries
- **InnerTube** — [Zion Huang](https://github.com/z-huang) · [Malopieds](https://github.com/Malopieds)
- **OuterTune** — [Davide Garberi](https://github.com/DD3Boh) · [Michael Zh](https://github.com/mikooomich)
- [**Kizzy**](https://github.com/dead8309/Kizzy) — Discord Rich Presence
- [**Better Lyrics**](https://better-lyrics.boidu.dev) & [**SimpMusic Lyrics**](https://github.com/maxrave-dev/SimpMusic) — Time-synced lyrics providers
- [**metroserver**](https://github.com/MetrolistGroup/metroserver) — Listen Together backend
- [**MusicRecognizer**](https://github.com/aleksey-saenko/MusicRecognizer) — Music recognition integration

## Disclaimer

This project and its contents are not affiliated with, funded, authorized, endorsed by, or in any way associated with YouTube, Google LLC, Spotify AB, or Qobuz. All trademarks and copyrights belong to their respective owners.
