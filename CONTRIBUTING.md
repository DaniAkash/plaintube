# Contributing to PlainTube

Thank you for being here. PlainTube is a small app with a narrow job: the YouTube channels you chose, and nothing else. A clear bug report helps as much as a pull request.

## Ways to help

- **Report a bug.** [Open an issue](https://github.com/DaniAkash/plaintube/issues) with what you did and what happened.
- **Suggest an idea.** Open an issue first and describe the problem you have. It saves you writing code for something that may not fit.
- **Test on your device.** Old and new Android versions, tablets, foldables, large text, dark mode and TalkBack are all useful. Say what breaks.
- **Send code or better words.** Small fixes are welcome without an issue. For anything bigger, please open one first.

Translations can't be added yet, because the app's text still lives in the Kotlin code. Moving it out would be a good thing to discuss in an issue.

## What a good bug report has

- What you did, step by step, what you expected and what happened.
- The PlainTube version, from About and settings, your phone and its Android version.
- Whether it happens every time, and a screenshot if it helps.

Please don't attach your Takeout export or a backup file. Both hold your channel list, and issues are public. Hide channel names in screenshots if you'd rather keep them to yourself.

## Set up the app

You need JDK 21 and the Android SDK (compile SDK 37). This runs every check and builds a debug APK:

```sh
./gradlew check assembleDebug
```

`check` runs ktfmt, detekt, Android Lint and the tests. Warnings count as errors. `./gradlew ktfmtFormat` formats the code.

If you change the scripts in `scripts/`, run `scripts/tests/run.sh` too. It also needs `jq`, and `ANDROID_HOME` set.

## Set up the website

The source of [plaintube.app](https://plaintube.app) is in `website/`. You need [Bun](https://bun.sh) and the Node.js version in `website/.node-version`:

```sh
cd website
bun install
bun run check
```

The site builds pages from `PRIVACY.md`, `TERMS.md`, `CHANGELOG.md` and `LICENSE`, so edit those files and not a copy.

## Where things are

The app's code is in `app/src/main/kotlin/com/daniakash/plaintube/`:

- `app/` holds the shell, navigation and the objects the app shares.
- `screens/` has one folder for each screen or flow.
- `components/` has UI that more than one screen uses, including the player.
- `modules/` has the logic without UI: the database, channel feeds, Takeout import, backups, playback and updates.
- `ui/` has the theme, icons, motion and text formats.

Tests are in `app/src/test/` and run on your computer, without a phone or an emulator.

## What PlainTube won't accept

Some ideas are good and still don't belong here. Knowing them early saves you time.

- **Background play, ad blocking or any change to YouTube's player.** PlainTube shows the official player as it is, with its controls and its ads.
- **Downloading videos.** PlainTube plays them in YouTube's player only.
- **Tracking.** No analytics, crash reporting or ads SDK. The privacy policy promises this.
- **API keys or a server.** An open-source app can't keep a key secret, and PlainTube runs without a server.
- **More or faster requests to YouTube.** The limits on channel checks are there to stay polite.
- **Dependencies it can do without.** Each one is code to trust and update, so say in the pull request why it is needed.
- **Code or designs copied from other projects.** Please send your own work.

## Pull requests

1. Fork the repository and make a branch from `main`.
2. Keep each pull request to one change, and add a test that fails without it when you can.
3. Write commit messages as [Conventional Commits](https://www.conventionalcommits.org/), such as `fix(queue): keep the order after a restart`.
4. Run the checks for what you changed, then open the pull request and say what it does and why.

Checks on pull requests wait until the maintainer approves the run, so it is normal to see them waiting at first. The maintainer reads every pull request, and may ask for changes or say no. Please don't take a no personally.

## License

PlainTube is under the GNU General Public License, version 3 or later. By sending a contribution, you agree that it is under the same license (`GPL-3.0-or-later`), and you confirm that you have the right to give it. See [LICENSE](LICENSE).
