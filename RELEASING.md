# Releasing PlainTube

For the maintainer. `.github/workflows/release.yml` does the work when a version tag is pushed: it checks the tag, builds an unsigned APK, waits for an approval, signs, and publishes `PlainTube.apk` and `update.json` as the latest release. The app reads `update.json` to tell people about the new version.

## One-time setup

### 1. The signing key (done)

Android only installs an update that is signed with the same key as the installed app. A lost key means nobody can update any more: everyone has to uninstall and lose their library. A leaked key lets others sign as PlainTube. So it was made once, and these steps are kept as a record. Don't run them again: a new key can't update the installed app.

The key was made in a folder outside any repository:

```sh
keytool -genkeypair -storetype PKCS12 -keystore plaintube-release.p12 -alias plaintube \
  -keyalg RSA -keysize 4096 -validity 18250 -dname "CN=PlainTube"
```

`keytool` asks for a password, which belongs in a password manager. The alias has to be `plaintube`, and the key has no password of its own, because PKCS12 uses the keystore's.

Keep two offline copies of the keystore, such as two USB sticks stored apart, and open each with `keytool -list -keystore <copy>` to see that it works. Check this before the first release.

### 2. The certificate fingerprint (done)

The fingerprint is public, and this is the only certificate PlainTube is released with:

```
0F:90:5D:E7:0A:F2:FC:5B:36:AC:BC:EB:B2:D5:CB:A8:AB:E7:6C:9A:16:17:D3:39:E0:BD:D3:4C:8C:4D:FE:5F
```

`config/release/signing-cert.sha256` holds it as 64 lowercase hexadecimal characters and nothing else, which is how `apksigner verify --print-certs PlainTube.apk` shows it. `keytool -list -v` shows the form above. The workflow refuses any other key, a release stops in the first job without the file, and the website's install page is built from it. The file was made from the certificate's SHA256 line:

```sh
echo "<SHA256 line from keytool>" | tr -d ':' | tr 'A-F' 'a-f' > config/release/signing-cert.sha256
```

### 3. The `release` environment

In the repository's settings, under Environments, add `release`:

- Required reviewers: yourself. Leave "Prevent self-review" off if you are the only maintainer.
- Turn off "Allow administrators to bypass configured protection rules".
- Deployment branches and tags: Selected branches and tags, with one tag rule `v*` and no branch rule.

Then add its two secrets to the environment, not to the repository, so that only an approved job can read them. Run this in the keystore's folder:

```sh
base64 < plaintube-release.p12 | gh secret set RELEASE_KEYSTORE_BASE64 --env release -R DaniAkash/plaintube
gh secret set RELEASE_KEYSTORE_PASSWORD --env release -R DaniAkash/plaintube
```

The second command asks for the password, so it does not end up in the shell's history.

### 4. Tags and releases

- Under Rules, Rulesets, add a tag ruleset for `v*`, set it to active, and turn on "Restrict updates", "Restrict deletions" and "Block force pushes". Leave "Restrict creations" off.
- Under General, Releases, turn on "Enable release immutability". It only applies to releases published afterwards, so do this before the first one.

## Each release

1. In a pull request, set `versionName` in `app/build.gradle.kts` and raise `versionCode`. The first release keeps versionCode 1. Date the version's section in `CHANGELOG.md` and add its highlights:

   ```md
   ## [1.2.3] - 2027-01-12

   Important update.

   ### Highlights

   - Folders can be shared as a file
   - Faster start on older phones
   ```

   The app shows the highlights as plain text: 1 to 5 items, one line each, at most 140 characters. Leave out the line `Important update.` unless people should not put the update off, such as for a security fix. With it, an update put off with Later comes back after a day instead of a week. The whole section becomes the text on the release page.
2. Merge it, then check the merged commit before tagging. A pushed version tag can't be moved or deleted, so a mistake found after the push costs a version number.

   ```sh
   git switch main && git pull
   git tag v1.2.3
   scripts/check-release.sh v1.2.3
   ```

   If it complains, delete the local tag with `git tag -d v1.2.3`, fix the problem in a pull request and start again.
3. Push the tag: `git push origin v1.2.3`.
4. When the Sign job waits, look at the Check and Build jobs and the tagged commit, then approve.
5. When the release is out, check the public file. Use an empty folder:

   ```sh
   gh release download v1.2.3 -R DaniAkash/plaintube
   gh attestation verify PlainTube.apk -R DaniAkash/plaintube
   gh attestation verify update.json -R DaniAkash/plaintube
   "$ANDROID_HOME"/build-tools/<version>/apksigner verify --print-certs PlainTube.apk
   ```

   The certificate's SHA-256 has to be the one in `config/release/signing-cert.sha256`, character for character. Install the APK over the version before it and open the app.

After the first release only, switch `RELEASE_STATE` in `website/src/data/release.ts` from `'coming-soon'` to `'released'` in a pull request, so the website offers the download.

## When something goes wrong

- **A job failed.** Choose "Re-run failed jobs" on the same run. That is safe at any point: an unfinished draft for the tag is replaced, and a published release is never touched. Don't re-run all jobs of a run that has published, because the version is taken by then and the first job says so.
- **The tagged commit is wrong.** Leave the tag, raise the version and release again.
- **A published release is bad.** Fix it with a higher `versionName` and `versionCode`. Android does not install a lower version code over a higher one, and the app only offers a higher one.
- **Drafts.** The workflow deletes drafts for the tag it is publishing, so don't write release notes into one by hand. The text of a published release can still be edited.

## The scripts

`scripts/tests/run.sh` tests all of them with a throwaway key and a stand-in for GitHub. It needs a JDK, `jq` and `ANDROID_HOME`. When the form of `update.json` changes on purpose, `scripts/tests/run.sh --update` rewrites the sample that the app's unit tests read.

| Script | What it does |
| --- | --- |
| `scripts/check-release.sh` | Refuses a tag that should not be released |
| `scripts/sign-apk.sh` | Aligns and signs the APK, and checks its certificate |
| `scripts/update-json.sh` | Writes `update.json` from the signed APK and the changelog |
| `scripts/publish-release.sh` | Creates the draft, checks its files and publishes it as latest |
