<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="brand/github/readme-header-dark.png">
    <img src="brand/github/readme-header-light.png" alt="PlainTube" width="560">
  </picture>
</p>

PlainTube is an Android app for watching the YouTube channels you already follow, and nothing else. You bring your subscriptions over from a Google Takeout export, sort the channels into folders, and watch their latest videos newest first.

PlainTube works with YouTube. It uses YouTube API Services and is not affiliated with or endorsed by YouTube or Google.

## What it does

- **Newest first.** Videos are listed by upload date. PlainTube shows no recommendations or trending videos.
- **No Shorts.** Videos YouTube serves as Shorts are left out of every feed.
- **Your folders.** Channels live in folders you name, such as Kitchen, Code or Wind down, in the order you drag them into. Play a folder, or browse its newest videos. A channel can be hidden and brought back, and a new one added from its channel link.
- **YouTube's own player.** Videos play in the official embedded player, with its controls and its ads, never smaller than YouTube allows inside the app. It docks while you browse and pauses when it is out of sight. On Android 12 and later, leaving the app moves the video to picture-in-picture. You can turn this off in settings.
- **A queue that stays.** Add videos from the channel's and folder's lists under the player, or from any video's menu with Play next and Play last. Drag them into order. Tapping another video adds it to the end, closing the app keeps the queue, and only Clear empties it. One tap saves it as a playlist. It moves on only while the player is on screen.
- **Back up and restore.** Save your channels, folders, pinned videos and playlists to one file, wherever the file picker can save. On a new phone, "Restore a backup" on the first screen brings them back without a Takeout import. A review page shows what is new and what is already there before anything is written, and nothing is removed or overwritten. Hidden channels stay hidden.
- **The YouTube app is one tap away.** A video, the queue or a playlist opens in the YouTube app in the same order, up to 50 videos at a time. Premium features such as background play work there. The list is not saved to your YouTube account.

These limits are PlainTube's choice, not YouTube's. The YouTube app has the full experience.

## How videos are fetched

PlainTube has no server and no API key. To find new videos it reads each followed channel's public channel feed (`youtube.com/feeds/videos.xml`) on the phone, and only while the app is open. Each channel has its own next check: every 6 hours when their newest upload is under 2 days old, daily under 14 days, every 3 days under 90 days, and weekly for quiet channels. Opening the app checks the channels that are due, oldest first; pulling to refresh also checks the selected tab's channels, except any checked in the last 15 minutes and ones quiet for 14 days or more that were checked in the last day. Leaving the app pauses checking, and the next open carries on with what is still due instead of starting over. It never refreshes in the background. Thumbnails load from YouTube's image server.

Checking is kept light: 3 channels at a time with short random pauses and a longer rest every 50, at most 300 channels each time the app opens and 2,500 requests a day. A channel that fails waits longer after each failure, up to a day. If YouTube answers 403 or 429, checking stops and waits at least an hour, doubling with each refusal in a row up to a day, or as long as YouTube's Retry-After asks; that pause is saved, so restarting the app does not lift it. While the phone is offline, checking waits for the connection instead of counting failures. A feed that lists exactly what it did last time writes nothing to the library.

This feed is public but not documented as part of YouTube API Services.

## Backup files

A backup is a plain JSON file named `plaintube-backup-<date>.json`. It holds the channels you follow with their names, your folders, and the IDs of pinned and playlist videos. Video titles are not in it, so some older videos may show no title after a restore; they still play. History, watch positions, the queue and settings are not in it either. PlainTube reads its own version of the format and every older one, and refuses a newer one instead of restoring part of it. The file is not encrypted, so anyone who gets it can read your channel list.

When a folder or playlist of the same name is already on the phone, the review page offers Combine, the default, or Keep both. Restoring the same file again with Combine adds nothing.

## Privacy

Everything PlainTube keeps (your library, folders, playlists, queue, history and settings) stays on your phone. PlainTube has no account, analytics, crash reporting or ads SDK. Cookies are off in the player, and every video is treated as made for kids for tracking purposes. At most once a day, while the app is open, PlainTube reads a small file from its latest release on GitHub to see whether there is a newer version. You can turn this off in About and settings. PlainTube never downloads or installs an update itself. Read [PRIVACY.md](PRIVACY.md) and [TERMS.md](TERMS.md) for the details.

## Building

You need JDK 21 and the Android SDK (compile SDK 37). Then:

```sh
./gradlew check assembleDebug
```

`check` runs ktfmt, detekt, Android Lint with warnings as errors, and the unit and Robolectric tests. The debug APK lands in `app/build/outputs/apk/debug/`. The app runs on Android 8.0 (API 26) and later.

## Releases

PlainTube is released on this repository's [GitHub Releases page](https://github.com/DaniAkash/plaintube/releases). When that page is empty, there is no release yet. Each release has two files: `PlainTube.apk`, and `update.json`, the small file the app reads to see whether there is a newer version.

Releases are made by [`release.yml`](.github/workflows/release.yml) when a version tag is pushed. GitHub runs the checks and builds an unsigned APK from the tagged commit without access to the signing key. A separate job then waits for the maintainer's approval, signs the APK, compares its certificate with the one this repository expects, and records on GitHub where both files came from.

To check a downloaded release with [GitHub's command line tool](https://cli.github.com/):

```sh
gh attestation verify PlainTube.apk -R DaniAkash/plaintube
```

Releases are signed with the certificate that has this SHA-256 fingerprint:

```
0F:90:5D:E7:0A:F2:FC:5B:36:AC:BC:EB:B2:D5:CB:A8:AB:E7:6C:9A:16:17:D3:39:E0:BD:D3:4C:8C:4D:FE:5F
```

Compare it with your download's, using `apksigner` from the Android SDK's build tools. It shows the same characters in lowercase, without colons, as "certificate SHA-256 digest":

```sh
apksigner verify --print-certs PlainTube.apk
```

The workflow reads the fingerprint from [`config/release/signing-cert.sha256`](config/release/signing-cert.sha256) and publishes nothing that is signed with another certificate.

Changes are listed in [CHANGELOG.md](CHANGELOG.md). The mark, wordmark, lockups and store images are in [`brand/`](brand/README.md), and the launcher icon itself is three vector drawables in `app/src/main/res/`.

## Contributing

Issues and pull requests are welcome at [github.com/DaniAkash/plaintube](https://github.com/DaniAkash/plaintube). The source of [plaintube.app](https://plaintube.app) is in `website/`; `bun install` and `bun run check` there run its checks.

## License

PlainTube is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

Bundled fonts (Bricolage Grotesque, Instrument Sans, DM Mono) are under the SIL Open Font License 1.1 and the Lucide icons under the ISC license; their license texts ship in `app/src/main/assets/licenses/`.
