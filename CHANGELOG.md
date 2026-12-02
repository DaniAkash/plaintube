# Changelog

All notable changes to PlainTube are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow [Semantic Versioning](https://semver.org/).

## [0.1.0] - Unreleased

First release (versionCode 1).

### Added

- First-run consent with the privacy policy, terms of use, YouTube Terms of Service and Google Privacy Policy, all readable offline.
- Google Takeout import: subscriptions, playlists, Watch later and watch history from a zip or a single CSV, JSON or HTML file, with a preview where any creator can be switched off.
- Folders: name a few, sort creators into them with the sort deck, edit, play and delete them.
- Creator pages, with removal from PlainTube.
- Home feed of followed creators' latest videos, newest first, with folder filters and a continue-watching row; Shorts are left out.
- Video lists from each creator's public channel feed, refreshed on app open when older than six hours or on pull to refresh, never in the background.
- YouTube's embedded player in a watch view and a dock, at least 200 x 200 dp, paused when the app is left or the screen turns off, with queues that move on only while the player is on screen.
- Open in the YouTube app for any video, and a setting to open every video there.
- Optional picture-in-picture on Android 12 and later, off by default.
- Playlists, Watch later, a playlist builder and Add to a playlist.
- Library, history with Clear history, and search over titles, creators and folders.
- About and settings: theme, wallpaper colours, how PlainTube plays videos, legal links and the "developed with YouTube" attribution.
- Export folders and playlists as JSON, import a backup, refresh or remove video details older than 30 days, and delete all PlainTube data.
- Folder, shelf, playlist cover and Takeout unpack scenes, with tilt and reduced motion support.

### Privacy

- No account, server, analytics, crash reporting or ads SDK.
- Cookies are off in the player, and every video is treated as made for kids for tracking purposes.
