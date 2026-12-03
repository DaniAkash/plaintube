# PlainTube privacy policy

Version 5, 3 December 2026.

PlainTube is an open source Android app for watching the YouTube channels you choose. This policy says what PlainTube keeps, where it keeps it, and what YouTube sees when you watch. The app asks you to agree to it before you can use it.

## PlainTube uses YouTube API Services

Videos play in YouTube's embedded player, which is one of the YouTube API Services. What Google and YouTube collect is covered by the [Google Privacy Policy](http://www.google.com/policies/privacy), not by this one.

## What stays on your phone

There is no PlainTube account and no PlainTube server. Nothing you do in the app is sent to the people who make it.

PlainTube keeps these on your phone only:

- The subscriptions, playlists and watch history in the Google Takeout file you choose to import. The file itself is read once and not kept.
- The folders, playlists and queue you make, what you watch in PlainTube and where you stopped.
- Titles, dates, lengths and thumbnails of your channels' videos.
- Your settings.

If you back up your folders and playlists, PlainTube saves a file in the place you choose. It holds your channels, your folders and playlists, and the IDs of the videos in them. PlainTube does not send it anywhere. Where the file goes after that is up to you.

If you turned on your phone's own backup, Android may include this data in it. That backup is run by your phone's system, not by PlainTube.

## Where the video lists come from

To find new videos, PlainTube reads each followed channel's public channel feed from youtube.com, and only while the app is open. When you open the app it checks the channels that are due, from every 6 hours for channels that uploaded in the last 2 days to once a week for quiet ones; pulling to refresh also checks the selected tab's channels, except any checked in the last 15 minutes and quiet ones checked in the last day. It checks at most 300 channels each time you open the app and makes at most 2,500 requests a day, and it pauses for at least an hour when YouTube asks it to slow down. It never does it in the background. To do this it keeps, for each channel, when its feed was last checked and when it is next due; this stays on your phone with the rest of your library. Adding a channel by its link reads that channel's public feed once, to check it exists and get its name. Thumbnails load from YouTube's image server, i.ytimg.com. These requests carry no account or identifier of yours beyond what every web request carries, such as your IP address.

## Checking for updates

PlainTube can check for a newer version. While the app is open, at most once a day, it reads a small file from PlainTube's latest release on GitHub. GitHub sees your IP address, as with any web request; PlainTube sends no account, identifier or library data. GitHub publicly shows how many times each release file was downloaded, as a total. You can turn this off in About and settings. Getting an update opens GitHub in your browser, and the GitHub Privacy Statement applies there.

## What YouTube sees when you watch

When you play a video, YouTube's player loads from youtube.com inside the app. YouTube may:

- store data in the player, such as local storage, and collect data about what you watch;
- let third parties serve content in the player, including advertisements;
- receive PlainTube's app ID and, on phones with Google Play services, an attestation token from Google Play services.

PlainTube does not block, change or add to what YouTube shows.

When you open a video, your queue or a playlist in YouTube, PlainTube passes a link with those videos' IDs to the YouTube app, or to your browser without it. YouTube then sees which videos you opened. PlainTube sends nothing else, and only does this when you tap it.

## Every video is treated as made for kids

YouTube asks apps that embed its player to check whether each video is made for kids and, for those videos, to turn off tracking. The only documented way to check needs a YouTube Data API key, which an open source app cannot include. So PlainTube treats every video as made for kids: cookies are always off in the player, third-party and partitioned ones included, PlainTube adds nothing to it that tracks you, and nothing about what you watch leaves your phone through PlainTube unless you open videos in YouTube yourself. YouTube's player itself still works as described above.

## No tracking

PlainTube has no analytics, no crash reporting, no advertising and no tracking of any kind. It does not sell or share your data.

## Video details are refreshed within 30 days

PlainTube refreshes the video details it keeps at least every 30 days, and deletes any it cannot refresh unless you saved that video to a folder, a playlist, the queue or your history.

## Deleting your data

In About and settings, Delete all PlainTube data removes everything PlainTube keeps on your phone, including anything the player stored. Uninstalling the app removes it too.

Backup files you saved are not removed. Delete those yourself.

Deleting PlainTube's data does not affect anything stored by YouTube or Google. To delete that, use YouTube or your Google Account.

## Changes

When this policy changes, its version number goes up and the app asks you to agree again before you go on.

## Contact

Questions or concerns: open an issue at [github.com/DaniAkash/plaintube/issues](https://github.com/DaniAkash/plaintube/issues).
