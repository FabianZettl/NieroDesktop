<p align="center">
  <img src="src/main/resources/icon.png" width="100" alt="Neiro Desktop icon"/>
</p>

<h1 align="center">Neiro Desktop (音色)</h1>

<p align="center">
  A Compose Multiplatform desktop music client for <a href="https://opensubsonic.netlify.app/">OpenSubsonic</a> / <a href="https://www.navidrome.org/">Navidrome</a> — companion to the <a href="https://github.com/FabianZettl/Neiro">Neiro Android app</a>.<br/>
  Dynamic album-art color theming, Last.fm scrobbling, and one-click sync to Rockbox DAPs.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/platform-Linux%20%7C%20macOS%20%7C%20Windows-informational" alt="Platforms"/>
  <img src="https://img.shields.io/badge/built%20with-Compose%20Multiplatform-4285F4" alt="Compose Multiplatform"/>
  <img src="https://img.shields.io/badge/JDK-23-orange" alt="JDK 23"/>
  <img src="https://img.shields.io/badge/Kotlin-2.2-7F52FF" alt="Kotlin 2.2"/>
</p>

---

## ✨ Features

### 🎨 Dynamic Color Theming
- Color palette extracted from the current album art and applied across the whole UI
- Animated transitions between palettes on track change
- Full light / dark mode toggle in settings
- When browsing an album or artist, the sidebar and chrome pick up that artwork's colors

### 🎵 Playback
- Streams directly from your OpenSubsonic/Navidrome server — no downloads, no local library
- VLC-backed player (vlcj) for broad format support
- Seek bar with real-time position, volume control, shuffle, and repeat (one/all)
- Queue panel in the fullscreen Now Playing view
- Auto-advance to next track; previous track restarts within 3 s

### 🪟 Now Playing
- Fullscreen immersive player: blurred album art background + dark/light overlay
- Queue sidebar with currently playing indicator
- Love track directly to Last.fm from the player

### 🏠 Home Screen
- Configurable sections: Recently Added, Random, Highest Rated, Frequent, Most Recently Played
- **Last.fm Top Albums, Top Artists, Top Tracks** — all cross-referenced with your Subsonic library
- Configurable time range (7 days / 1 month / 3 months / 6 months / 1 year / all time)
- Scrobble counts shown on album cards
- Click any Last.fm item to navigate directly to the matching album or artist

### 📊 Last.fm Integration
- Automatic "Now Playing" update on every track start
- Scrobbles at the standard threshold: ≥ 30 s played **and** ≥ 50 % of track length (or 4 min)
- Personal scrobble counts per artist's top tracks (your history, not global charts)
- Love / unlove tracks from the Now Playing screen
- Full OAuth login from the desktop settings screen

### 📚 Library
- Albums, Artists, Playlists — all paginated and searchable
- Artist detail: biography, top tracks with your personal scrobble counts, album grid
- Album detail: full track list, total duration, play count, scrobbles badge

### 📱 QR Sync with Mobile
- Generate a QR code in settings → scan with the Neiro Android app
- Transfers server URL + credentials to the phone in one step; no manual typing

---

## 🎸 Device Sync (Rockbox / DAP)

The desktop app includes a full sync engine for Rockbox DAPs (and any mounted folder).

<p align="center">
  <b>Sidebar → Device Sync</b>
</p>

| Setting | Options |
|---|---|
| Device path | Any mount point, e.g. `/media/user/ROCKBOX` |
| Folder template | Configurable with `{artist}`, `{album}`, `{track:02d}`, `{title}`, `{year}` |
| Format | Original · MP3 · OGG Vorbis · Opus |
| Bitrate | 128 / 192 / 256 / 320 kbps |
| Lossless-only conversion | Convert only FLAC/WAV/ALAC; copy lossy sources as-is |
| Playlists | Sync all Subsonic playlists as M3U files to `{device}/Playlists/` |
| Cover art | Save as `folder.jpg` per album directory |

**How it works:**
1. The engine pages through your entire Subsonic library (all albums → all tracks)
2. Each track's destination path is computed from the folder template and file extension
3. Files already on the device are skipped (safe to re-run after partial sync)
4. Transcoding is handled server-side by Subsonic's `stream?format=mp3&maxBitRate=192` — no local FFmpeg required
5. After music sync, all Subsonic playlists are written as M3U with relative paths (directly playable by Rockbox)
6. A live progress bar shows: `current track · N/total · ✓synced · ⤳skipped · ✗errors`

> **Tip for Rockbox users:** set the folder template to `{artist}/{album}/{track:02d} - {title}` (the default), enable "Save as folder.jpg", and pick MP3 192 kbps or OGG 192 kbps for best device compatibility and storage efficiency.

---

## 🛠 Tech Stack

| | |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose (Compose Multiplatform Desktop 1.8) |
| Audio | vlcj 4.8 (VLC bindings for JVM) |
| HTTP | Ktor Client 3.0 (CIO engine) |
| Serialization | kotlinx.serialization JSON |
| Image loading | Coil 3 + Ktor network backend |
| Color extraction | Coil + Palette (Swing/AWT fallback) |
| Preferences | JSON file at `~/.config/neiro/prefs.json` |
| Build | Gradle 9, `compose.desktop` plugin, AppImage + Deb packaging |

---

## 🚀 Getting Started

### Prerequisites
- JDK 23+
- VLC installed on the system (vlcj requires native VLC libraries)
- A running [Navidrome](https://www.navidrome.org/) or any [OpenSubsonic](https://opensubsonic.netlify.app/)-compatible server

### Run from source
```bash
git clone https://github.com/FabianZettl/NieroDesktop.git
cd NieroDesktop
./gradlew run
```

### Build distributable (Linux AppImage + .deb)
```bash
./gradlew packageAppImage   # → build/compose/binaries/main/app/neiro/
./gradlew packageDeb        # → build/compose/binaries/main/deb/
```

### First launch
On first launch the setup screen prompts for server URL, username, and password. Credentials are stored locally at `~/.config/neiro/prefs.json`. Last.fm login is optional and configured separately in Settings.

---

## 📱 Mobile Companion

The **[Neiro Android app](https://github.com/FabianZettl/Neiro)** is the mobile counterpart — same server, same Last.fm account, same playlists. Use the QR sync feature to pair them instantly.

---

## 🤖 AI Transparency

This project was built with significant assistance from Claude (Anthropic) as a coding collaborator — architecture decisions, UI layout, and feature implementation were developed interactively. All code is reviewed and owned by the maintainer.

---

## 📄 License

MIT
