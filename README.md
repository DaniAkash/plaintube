<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="brand/github/readme-header-dark.png">
    <img src="brand/github/readme-header-light.png" alt="PlainTube" width="560">
  </picture>
</p>

PlainTube is a free, open-source Android app for watching the YouTube channels you already follow, and nothing else. Bring your subscriptions over from Google Takeout, sort the channels into your own folders, and watch their latest videos newest first.

Open it and you see the channels you chose, with no recommendations and no Shorts. Your folders, playlists and history stay on your phone.

PlainTube works with YouTube. It uses YouTube API Services and is not affiliated with or endorsed by YouTube or Google.

**[Download PlainTube](https://github.com/DaniAkash/plaintube/releases/latest/download/PlainTube.apk)** for Android 8.0 or later, or start at [plaintube.app](https://plaintube.app).

## Download and install

1. On your phone, download `PlainTube.apk` from [plaintube.app](https://plaintube.app) or from the [latest release](https://github.com/DaniAkash/plaintube/releases/latest) on GitHub.
2. Open the file. Android asks you to allow installs from the app you opened it with, such as your browser.
3. Install it, agree to the terms and privacy policy, and pick your Google Takeout file or a PlainTube backup.

The [install page](https://plaintube.app/install) has each step, and what to do when Android says the developer isn't verified. To update, install the new file over the old one. Your library stays.

### Check your download

Releases are built and signed by GitHub Actions after the maintainer's approval, and GitHub records where the files came from. To check that record with [GitHub's command line tool](https://cli.github.com/):

```sh
gh attestation verify PlainTube.apk -R DaniAkash/plaintube
```

Releases are signed with the certificate that has this SHA-256 fingerprint:

```
0F:90:5D:E7:0A:F2:FC:5B:36:AC:BC:EB:B2:D5:CB:A8:AB:E7:6C:9A:16:17:D3:39:E0:BD:D3:4C:8C:4D:FE:5F
```

To compare it with your download's, use `apksigner` from the Android SDK's build tools. It shows the same characters in lowercase, without colons, as "certificate SHA-256 digest":

```sh
apksigner verify --print-certs PlainTube.apk
```

The [release workflow](.github/workflows/release.yml) builds the APK from the tagged commit without access to the signing key. A separate job signs it, and publishes nothing signed with a certificate other than the one in [`config/release/signing-cert.sha256`](config/release/signing-cert.sha256). Each release also has `update.json`, the small file the app reads to see whether there is a newer version.

## What it does

- **Newest first.** Videos are listed by upload date, from the channels you follow.
- **Your folders.** Name them Kitchen, Code or Wind down, and drag them into order. Play a folder, or browse its newest videos. Hide a channel and bring it back, or add a new one from its channel link.
- **A queue that stays.** Add videos from the lists under the player, or with Play next and Play last in any video's menu. Drag them into order. Tapping another video adds it to the end. Closing the app keeps the queue, only Clear empties it, and one tap saves it as a playlist. It moves on only while the player is on screen.
- **YouTube's own player.** Videos play in the official embedded player, with its controls and its ads, never smaller than YouTube allows inside the app. It docks while you browse and pauses when it is out of sight. On Android 12 and later, leaving the app moves a playing video to picture-in-picture. You can turn this off in settings.
- **The YouTube app is one tap away.** A video, the queue or a playlist opens there in the same order, up to 50 videos at a time. Premium features such as background play work there. The list is not saved to your YouTube account.
- **Back up and restore.** Save your channels, folders, pinned videos and playlists to one file, and bring them back on a new phone without a Takeout import. [More about backup files](#backup-files).

## What it leaves out

- **Recommendations.** PlainTube shows no suggested or trending videos.
- **Shorts.** Videos YouTube serves as Shorts are left out of every feed.
- **An account.** There is no PlainTube account and no PlainTube server.
- **Background play, downloads and ad blocking.** PlainTube does not block or change what YouTube's player shows.

These limits are PlainTube's choice, not YouTube's. The YouTube app has the full experience.

## Privacy

Everything PlainTube keeps (your library, folders, playlists, queue, history and settings) stays on your phone. Android's own backup may include it if you turned that on. PlainTube has no analytics, crash reporting or ads SDK.

YouTube's player loads from youtube.com when you watch, and YouTube may collect data there. PlainTube keeps cookies off in the player and treats every video as made for kids for tracking purposes.

At most once a day, while the app is open, PlainTube reads a small file from its latest release on GitHub to see whether there is a newer version. You can turn this off in About and settings. PlainTube never downloads or installs an update itself.

Read [PRIVACY.md](PRIVACY.md) and [TERMS.md](TERMS.md) for the details.

## How videos are fetched

PlainTube has no server and no API key. To find new videos, it reads each followed channel's public channel feed (`youtube.com/feeds/videos.xml`) on the phone, and only while the app is open. It never refreshes in the background. This feed is public but not documented as part of YouTube API Services. Thumbnails load from YouTube's image server.

Each channel has its own next check, set by its newest upload:

| Newest upload | Checked |
|---|---|
| under 2 days old | every 6 hours |
| under 14 days old | daily |
| under 90 days old | every 3 days |
| older | weekly |

Opening the app checks the channels that are due, oldest first. Pulling to refresh also checks the selected tab's channels, except any checked in the last 15 minutes and ones quiet for 14 days or more that were checked in the last day. Leaving the app pauses checking, and the next open carries on with what is still due instead of starting over.

Checking is kept light:

- 3 channels at a time, with short random pauses and a longer rest every 50.
- At most 300 channels each time the app opens or you pull to refresh, and at most 2,500 requests a day.
- A channel that fails waits longer after each failure, up to a day.
- If YouTube answers 403 or 429, checking stops for at least an hour, and the pause doubles with each refusal in a row, up to a day. When YouTube's Retry-After asks for longer, PlainTube waits that long, also up to a day. The pause is saved, so restarting the app does not lift it.
- While the phone is offline, checking waits for the connection instead of counting failures.
- A feed that lists exactly what it did last time writes nothing to the library.

## Backup files

A backup is a plain JSON file named `plaintube-backup-<date>.json`, saved wherever the file picker can save. It holds the channels you follow with their names, your folders, and the IDs of pinned and playlist videos. Hidden channels stay hidden. History, watch positions, the queue and settings are not in it. Video titles are not in it either, so some older videos may show no title after a restore. They still play.

The file is not encrypted, so anyone who gets it can read your channel list.

"Restore a backup" is on the first screen of a new phone and in About and settings. A review page shows what is new and what is already there before anything is written, and nothing is removed or overwritten. When a folder or playlist of the same name is already on the phone, the page offers Combine, the default, or Keep both. Restoring the same file again with Combine adds nothing.

PlainTube reads its own version of the format and every older one, and refuses a newer one instead of restoring part of it.

## Build it yourself

You need JDK 21 and the Android SDK (compile SDK 37). Then:

```sh
./gradlew check assembleDebug
```

`check` runs ktfmt, detekt, Android Lint with warnings as errors, and the unit and Robolectric tests. The debug APK lands in `app/build/outputs/apk/debug/`.

The source of [plaintube.app](https://plaintube.app) is in `website/`. The mark, wordmark, lockups and store images are in [`brand/`](brand/README.md), and the launcher icon is three vector drawables in `app/src/main/res/`. Changes in each version are in [CHANGELOG.md](CHANGELOG.md).

## Contributing

Bug reports, ideas, device testing and pull requests are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) says how to start, how to run the checks and what PlainTube won't accept. [Open an issue](https://github.com/DaniAkash/plaintube/issues) for anything else.

## License

PlainTube is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).

Bundled fonts (Bricolage Grotesque, Instrument Sans, DM Mono) are under the SIL Open Font License 1.1 and the Lucide icons under the ISC license; their license texts ship in `app/src/main/assets/licenses/`.
