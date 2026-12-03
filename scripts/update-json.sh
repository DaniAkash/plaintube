#!/usr/bin/env bash
# Usage: scripts/update-json.sh <signed.apk> v<major>.<minor>.<patch>
# Prints the update.json that the app reads, made from the APK and the changelog.
set -euo pipefail
# shellcheck source=scripts/release-lib.sh
. "$(dirname "$0")/release-lib.sh"

[ $# = 2 ] || die "Usage: scripts/update-json.sh <signed.apk> <tag>"
apk=$1
tag=$2
[ -f "$apk" ] || die "$apk does not exist."
aapt2=$(android_tool aapt2)
badging=$("$aapt2" dump badging "$apk") || die "aapt2 could not read $apk."

package=$(printf '%s\n' "$badging" | sed -nE "s/^package: name='([^']*)'.*/\1/p")
code=$(printf '%s\n' "$badging" | sed -nE "s/^package: .* versionCode='([0-9]+)'.*/\1/p")
name=$(printf '%s\n' "$badging" | sed -nE "s/^package: .* versionName='([^']*)'.*/\1/p")
min_sdk=$(printf '%s\n' "$badging" | sed -nE "s/^(minSdkVersion|sdkVersion):'([0-9]+)'.*/\2/p")

[ "$package" = com.daniakash.plaintube ] || die "$apk is \"$package\", not PlainTube."
[[ $name =~ ^[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}$ ]] || die "The app cannot read versionName \"$name\"."
[ "$tag" = "v$name" ] || die "The tag is $tag but the APK is version $name."
[[ $code =~ ^[1-9][0-9]*$ ]] || die "The APK has no usable versionCode."
[[ $min_sdk =~ ^[1-9][0-9]*$ ]] || die "The APK has no usable minSdk."

published=$(changelog_date "$name")
important=$(changelog_important "$name")
notes=$(changelog_highlights "$name")
size=$(wc -c <"$apk" | tr -d ' ')
sha256=$(sha256_of "$apk")

jq -n \
  --argjson versionCode "$code" --arg versionName "$name" --argjson minSdk "$min_sdk" \
  --arg published "$published" --argjson important "$important" --argjson notes "$notes" \
  --argjson size "$size" --arg sha256 "$sha256" \
  '{schema: 1, versionCode: $versionCode, versionName: $versionName, minSdk: $minSdk, published: $published,
    important: $important, notes: $notes, apk: {size: $size, sha256: $sha256}}'
