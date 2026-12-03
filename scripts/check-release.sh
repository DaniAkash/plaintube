#!/usr/bin/env bash
# Usage: scripts/check-release.sh v<major>.<minor>.<patch>
# Fails unless the checked out commit may be released under this tag.
set -euo pipefail
# shellcheck source=scripts/release-lib.sh
. "$(dirname "$0")/release-lib.sh"

gradle_value() {
  local value
  value=$(sed -nE "s/^ *$1 = \"?([0-9.]+)\"?\$/\1/p" app/build.gradle.kts)
  [ "$(printf '%s\n' "$value" | grep -c .)" = 1 ] || die "app/build.gradle.kts must set $1 exactly once."
  printf '%s\n' "$value"
}

tag=${1:-}
[[ $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "The tag must look like v1.2.3, not \"$tag\"."

name=$(gradle_value versionName)
code=$(gradle_value versionCode)
[ "$tag" = "v$name" ] || die "The tag is $tag but versionName is $name."

commit=$(git rev-parse --verify --quiet "refs/tags/$tag^{commit}") || die "There is no tag $tag here."
[ "$commit" = "$(git rev-parse HEAD)" ] || die "The checked out commit is not the one tagged $tag."
git rev-parse --verify --quiet refs/remotes/origin/main >/dev/null || die "origin/main is missing. Fetch the full history."
git merge-base --is-ancestor "$commit" refs/remotes/origin/main || die "The commit tagged $tag is not on main."

changelog_date "$name" >/dev/null
changelog_highlights "$name" >/dev/null
expected_certificate >/dev/null

latest=$(latest_version_code)
[ "$code" -gt "$latest" ] || die "versionCode is $code, but the latest release already has $latest."

echo "$tag can be released: versionCode $code, after $latest."
