# Changelog

All notable changes to Neiro Desktop are documented here.
Format loosely follows [Keep a Changelog](https://keepachangelog.com/).

## [Unreleased]

### Added
- **Browser screen**: iTunes-style artist/album browser — artist list with keyboard typeahead jump, albums grouped by year, inline expandable tracklist with washed-out cover art background
- **Queue panel**: collapsible panel next to the player showing the live queue, current track info (format, bitrate, genre), and connected Neiro Connect mobile clients
- **Custom accent color**: pick a fixed accent color (presets or hex) instead of the dynamic album-art-derived one, in Settings → Appearance
- **Rockbox scrobble import**: parses a device's `.scrobbler.log` and submits offline plays to Last.fm in batches, auto-detecting the log path from your configured device path
- **"Force re-sync all tracks"** option in Device Sync, for immediately re-applying changed conversion settings to everything already on the device
- Collapsible sidebar with an integrated search field (previously a separate field on the Search screen)
- Gradle wrapper (`./gradlew`) — previously required a system-installed Gradle

### Changed
- Device sync now resolves `{albumArtist}` once per album from the album's own artist field, instead of per track — an album can no longer split across multiple artist folders due to inconsistent per-track tags
- Device sync now tracks a per-track sync manifest (format + bitrate actually used), so changing conversion settings correctly re-syncs affected files instead of silently skipping them because a file already exists at the target path
- Device sync's album metadata scan and file downloads now run with bounded concurrency instead of one request at a time — noticeably faster on larger libraries
- Multi-artist tags (e.g. "A & B", "A feat. B") are reduced to a single primary artist for folder naming
- Renamed all `Niero*` symbols to `Neiro*` (`NeiroApp`, `NeiroConnectServer`, `NeiroDesktopTheme`) for consistent branding

### Fixed
- Device cover art file renamed from `folder.jpg` to `cover.jpg` for wider DAP compatibility

### Security
- Removed hardcoded Last.fm API key/secret from source. They're now read from `NEIRO_LASTFM_API_KEY` / `NEIRO_LASTFM_API_SECRET` env vars or `~/.config/neiro/lastfm.properties` at runtime — see README for setup. Last.fm features are simply disabled if neither is configured.

## 2026-06-22

### Added
- QR-code pairing for Neiro Connect from desktop Settings
- Home screen section management, matching the mobile app's configurable sections
- Lyrics display in the Now Playing screen
- Apple Music–style sidebar, plus Starred, Genres, and Radio screens
- Now Playing redesign: two-column layout with tabs and a playlist detail view

### Fixed
- Queue auto-advance, Now Playing navigation, and album-artist sync issues

## 2026-06-13

### Added
- v0.1.0-alpha: full desktop app with device sync, Last.fm integration, and dynamic album-art theming

## 2026-06-12

### Added
- Initial Neiro Desktop scaffold
