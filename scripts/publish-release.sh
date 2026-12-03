#!/usr/bin/env bash
# Usage: scripts/publish-release.sh v<major>.<minor>.<patch> <folder with PlainTube.apk and update.json>
# Needs gh with a token, GH_REPO and GITHUB_SHA. Safe to run again after a failure: drafts left for the tag are
# replaced, and a published release is never changed.
set -euo pipefail
# shellcheck source=scripts/release-lib.sh
. "$(dirname "$0")/release-lib.sh"

[ $# = 2 ] || die "Usage: scripts/publish-release.sh <tag> <folder>"
tag=$1
apk=$2/PlainTube.apk
manifest=$2/update.json
[ -f "$apk" ] && [ -f "$manifest" ] || die "$2 needs PlainTube.apk and update.json."
[ "$(jq -r .versionName "$manifest")" = "${tag#v}" ] || die "update.json is not for $tag."
[ "$(jq -r .apk.sha256 "$manifest")" = "$(sha256_of "$apk")" ] || die "update.json does not describe this PlainTube.apk."

releases() {
  TAG=$tag STATE=$1 gh api --paginate 'repos/{owner}/{repo}/releases?per_page=100' \
    --jq '.[] | select(.tag_name == env.TAG and .draft == (env.STATE == "draft")) | .id'
}

assets() {
  gh api "repos/{owner}/{repo}/releases/$1" --jq '.assets | sort_by(.name)[] | "\(.name) \(.digest)"'
}

# GitHub's lists can trail a change by a moment.
eventually() {
  local attempt
  for attempt in 1 2 3 4 5; do
    if "$@"; then return 0; fi
    [ "$attempt" = 5 ] || sleep "${RETRY_SECONDS:-3}"
  done
  return 1
}

one_complete_draft() {
  local id
  id=$(releases draft) || return 1
  [ "$(printf '%s\n' "$id" | grep -c .)" = 1 ] || return 1
  [ "$(assets "$id")" = "$expected" ]
}

is_latest() {
  [ "$(gh api 'repos/{owner}/{repo}/releases/latest' --jq .tag_name)" = "$tag" ]
}

expected="PlainTube.apk sha256:$(sha256_of "$apk")
update.json sha256:$(sha256_of "$manifest")"

published=$(releases published)
if [ -n "$published" ]; then
  [ "$(assets "$published")" = "$expected" ] ||
    die "$tag is already published with other files. Release a higher version instead."
  echo "$tag is already published with these files."
  exit 0
fi

tagged=$(gh api "repos/{owner}/{repo}/commits/tags/$tag" --jq .sha) || die "The tag $tag is not on GitHub."
[ "$tagged" = "${GITHUB_SHA:?}" ] || die "$tag now points at $tagged, but these files were built from $GITHUB_SHA."

# Running an old release again must not take "latest" back from a newer one.
latest=$(latest_version_code)
[ "$(jq -r .versionCode "$manifest")" -gt "$latest" ] || die "The latest release already has versionCode $latest."

notes=$(changelog_notes "${tag#v}")
drafts=$(releases draft)
for draft in $drafts; do
  gh api --method DELETE "repos/{owner}/{repo}/releases/$draft"
done
printf '%s\n' "$notes" |
  gh release create "$tag" --draft --verify-tag --title "PlainTube ${tag#v}" --notes-file - "$apk" "$manifest"
eventually one_complete_draft || die "The draft for $tag does not hold exactly these two files. Run this job again."

# One request publishes it and marks it latest, so there is no moment in between.
gh release edit "$tag" --draft=false --latest
eventually is_latest || die "$tag is published, but GitHub does not show it as the latest release."
echo "Published $tag"
