# Changelog

All notable changes to PlainTube are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and versions follow [Semantic Versioning](https://semver.org/).

## [0.1.1] - 2026-12-03

Second release (versionCode 2).

### Highlights

- Large text no longer breaks words on the review pages

### Fixed

- The number tiles on the Takeout preview and the backup review keep each word on one line at large text sizes. They use more rows when there is no room, and look the same at the normal size.

## [0.1.0] - 2026-12-03

First release (versionCode 1).

### Highlights

- Follow YouTube channels in your own folders, newest videos first
- Recommendations and Shorts are left out, and there is no account to create
- Bring your subscriptions over from Google Takeout
- Keep a queue that survives closing the app, and open it in the YouTube app
- Back up your folders and playlists, and restore them on a new phone

### Added

- First-run consent with the privacy policy, terms of use, YouTube Terms of Service and Google Privacy Policy, all readable offline.
- Google Takeout import: subscriptions, playlists, Watch later and watch history from a zip or a single CSV, JSON or HTML file, with a preview where any channel can be switched off.
- Folders: name a few, sort channels into them with the sort deck, edit, play, reorder by drag and drop and delete them.
- Channel pages, with removal from PlainTube, and hiding a channel with a way back from Library.
- Add a channel from a pasted channel-ID link.
- Home feed of followed channels' latest videos, newest first: All for sorted channels, a tab per folder in folder order and an Unsorted tab, all kept on screen while the feed scrolls, a continue-watching row, each tab's place in the feed kept while the app runs, and the last tab kept across launches; Shorts are left out.
- Video lists from each channel's public feed, checked only while the app is open: each channel on its own schedule from every 6 hours to weekly by how recently it uploaded, on pull to refresh for the selected tab's channels, except any checked in the last 15 minutes and quiet ones checked in the last day, and carried on where it stopped after the app is left. At most 300 channels per open and 2,500 requests a day, with backoff per channel and a saved pause when YouTube asks to slow down. Never in the background.
- A thin line on Home shows a check going on, and its text comes and goes by itself without moving the feed, staying only while it explains why nothing is new; new videos that arrive while you are scrolled down show as a pill instead of shifting the list.
- YouTube's embedded player in a watch view and a dock, at least 200 x 200 dp, paused when the app is left or the screen turns off, with queues that move on only while the player is on screen.
- A queue that is kept when the app closes: tapping another video adds it to the end, Play all becomes Queue all, and only Clear, with two taps and Undo, empties it. A slim bar brings it back, and nothing plays until you press play.
- Tabs under the player for the queue, the channel's videos and each folder that holds the channel, so the list stays while you add from it.
- The Queue tab: earlier videos (played, skipped or where they stopped), the one playing and what is up next, reordered by dragging, with Move up and Move down for screen readers.
- Play next, Play last and Remove from queue in every video's menu.
- Save the queue as a playlist in one tap, with a name that can be changed.
- Open in the YouTube app for any video, and a setting to open every video there.
- Open the queue or a playlist in the YouTube app in the same order, in parts of 50 videos. The list is not saved to the YouTube account.
- Picture-in-picture on Android 12 and later, on by default: a playing video moves to a small window when you leave the app.
- A true fullscreen for the player's fullscreen button, sideways for wide videos.
- Playlists, Watch later, a playlist builder and Add to a playlist.
- Library, history with Clear history, and search over titles, channels and folders.
- About and settings: theme, wallpaper colours, how PlainTube plays videos, links to GitHub, legal links and the "developed with YouTube" attribution.
- Update notice: at most once a day while the app is open, PlainTube reads a small file from its latest release on GitHub. A newer version shows as a card on Home and a dot on the gear, with what is new and a way to its download page in the browser. Later, Skip this version, a switch and Check now are there too. Nothing is downloaded or installed by the app.
- Back up channels, folders and playlists to a file, and restore it from About and settings or from the first screen of a new phone, without a Takeout import. A review page shows what a restore adds before anything is written. Nothing already on the phone is removed or overwritten, folders and playlists of the same name can be combined or kept apart, and hidden channels stay hidden. Export files from earlier builds still restore.
- Refresh or remove video details older than 30 days, and delete all PlainTube data.
- Folder, shelf, playlist cover and Takeout unpack scenes, with tilt and reduced motion support.

### Privacy

- No account, server, analytics, crash reporting or ads SDK.
- Cookies are off in the player, and every video is treated as made for kids for tracking purposes.
- Privacy policy version 5 describes the update check and what a backup file holds, so the app asks for consent again.
