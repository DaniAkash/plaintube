# shellcheck shell=bash
# Shared by the release scripts. They all run from the repository root.

CHANGELOG=CHANGELOG.md
CERTIFICATE_FILE=config/release/signing-cert.sha256

die() {
  if [ "${GITHUB_ACTIONS:-}" = true ]; then
    printf '::error::%s\n' "$*" >&2
  else
    printf 'error: %s\n' "$*" >&2
  fi
  exit 1
}

# The newest stable build tools in the Android SDK.
android_tool() {
  local sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}} version
  [ -d "$sdk/build-tools" ] || die "ANDROID_HOME is not an Android SDK with build tools."
  version=$(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -exec basename {} \; |
    grep -E '^[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -n 1) || die "No build tools in $sdk/build-tools."
  [ -x "$sdk/build-tools/$version/$1" ] || die "Build tools $version have no $1."
  printf '%s\n' "$sdk/build-tools/$version/$1"
}

sha256_of() {
  if command -v sha256sum >/dev/null; then sha256sum <"$1"; else shasum -a 256 <"$1"; fi | cut -d ' ' -f 1
}

# The expected certificate fingerprint, or a failure while the owner has not added it.
expected_certificate() {
  [ -f "$CERTIFICATE_FILE" ] ||
    die "$CERTIFICATE_FILE is missing. Add the release certificate's SHA-256 first."
  # jq reads the whole file, so a second line or a stray character is caught too.
  jq -Rse 'test("\\A[0-9a-f]{64}\\n?\\z")' "$CERTIFICATE_FILE" >/dev/null ||
    die "$CERTIFICATE_FILE must hold 64 lowercase hexadecimal characters on one line and nothing else."
  tr -d '\n' <"$CERTIFICATE_FILE"
}

# Fails unless GitHub has no release at all. It redirects the latest release to its tag, or to the list without one.
no_release_yet() {
  local releases=$1 page
  page=$(curl --silent --show-error --proto '=https' --retry 3 --max-time 30 \
    --output /dev/null --write-out '%{redirect_url}' "$releases/latest") || die "Could not read $releases/latest."
  case $page in
    "$releases") ;;
    "$releases/tag/"*) die "The latest release, ${page##*/}, has no update.json." ;;
    *) die "Could not tell whether there is a release: GitHub pointed to \"$page\"." ;;
  esac
}

# The versionCode in the latest release's update.json, or 0 when there is no release.
latest_version_code() {
  local releases="https://github.com/${GITHUB_REPOSITORY:-DaniAkash/plaintube}/releases"
  local url="$releases/latest/download/update.json"
  local file status code
  file=$(mktemp)
  status=$(curl --silent --show-error --location --proto '=https' --retry 3 --max-time 30 \
    --output "$file" --write-out '%{http_code}' "$url") || { rm -f "$file"; die "Could not read $url."; }
  case $status in
    200) code=$(jq -er '.versionCode | select(type == "number" and . > 0 and . == floor)' "$file" 2>/dev/null) || code= ;;
    404) rm -f "$file"; no_release_yet "$releases"; code=0 ;;
    *) rm -f "$file"; die "GitHub answered $status for $url." ;;
  esac
  rm -f "$file"
  [ -n "$code" ] || die "The latest release's update.json has no usable versionCode."
  printf '%s\n' "$code"
}

# The version's whole changelog section, its heading included.
changelog_section() {
  local count
  count=$(awk -v heading="## [$1]" 'index($0, heading) == 1 { count++ } END { print count + 0 }' "$CHANGELOG")
  [ "$count" = 1 ] || die "$CHANGELOG needs exactly one section for $1 and has $count."
  awk -v heading="## [$1]" '/^## / { inside = index($0, heading) == 1 } inside' "$CHANGELOG"
}

# The day in the section's heading, as YYYY-MM-DD.
changelog_date() {
  local section day
  section=$(changelog_section "$1") || exit 1
  day=$(printf '%s\n' "$section" | sed -nE '1s/^## \[[0-9.]+\] - ([0-9]{4}-[0-9]{2}-[0-9]{2})$/\1/p')
  # The round trip catches days that do not exist, such as 31 February.
  if [ -z "$day" ] ||
    ! jq -ne --arg day "$day" '($day | strptime("%Y-%m-%d") | mktime | strftime("%Y-%m-%d")) == $day' >/dev/null 2>&1; then
    die "The heading for $1 in $CHANGELOG must be \"## [$1] - YYYY-MM-DD\" with a real date."
  fi
  printf '%s\n' "$day"
}

# The section without its heading, for the release page.
changelog_notes() {
  local section
  section=$(changelog_section "$1") || exit 1
  printf '%s\n' "$section" | sed 1d
}

# Whether the section says the update matters more than usual, as JSON.
changelog_important() {
  local section
  section=$(changelog_section "$1") || exit 1
  if printf '%s\n' "$section" | grep -qxF 'Important update.'; then echo true; else echo false; fi
}

# The items under "### Highlights" as a JSON array. The app shows them as plain text.
changelog_highlights() {
  local section
  section=$(changelog_section "$1") || exit 1
  # Length is counted in UTF-16 units, as the app does when it cuts a note.
  printf '%s\n' "$section" |
    awk '/^#+ / { inside = $0 == "### Highlights"; next } inside && NF && $0 != "Important update."' |
    jq -Rsc --arg version "$1" '
      def units: [explode[] | if . > 65535 then 2 else 1 end] | add // 0;
      def fail(text): "Highlights for \($version): \(text)" | halt_error(1);
      split("\n")[:-1]
      | if length < 1 or length > 5 then fail("there must be 1 to 5 items under \"### Highlights\", not \(length).\n") else . end
      | map(
          if startswith("- ") | not then fail("every line must start with \"- \": \(.)\n") else .[2:] end
          | if test("\\A\\s|\\s\\z|\\A\\z") then fail("an item is empty or has spaces around it: \(.)\n") else . end
          | if test("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]") then fail("an item has an invisible character: \(.)\n") else . end
          | if units > 140 then fail("an item is longer than 140 characters: \(.)\n") else . end
        )' || die "$CHANGELOG has no usable \"### Highlights\" for $1."
}
