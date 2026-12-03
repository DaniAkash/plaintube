#!/usr/bin/env bash
# Tests for the release scripts. Needs bash, git, jq, a JDK and ANDROID_HOME; touches neither GitHub nor the real key.
# --update also rewrites the sample manifest that the app's own tests read.
set -euo pipefail
cd "$(dirname "$0")/../.."
repo=$PWD
fixtures=$repo/scripts/tests/fixtures
sample=$repo/app/src/test/resources/release/update.json
# shellcheck source=scripts/release-lib.sh
. scripts/release-lib.sh
# Keeps failures that the scripts are meant to report from showing up as annotations on GitHub.
unset GITHUB_ACTIONS GITHUB_REPOSITORY
# The commits made here must not run anyone's own hooks or signing.
export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null

work=$(mktemp -d "${TMPDIR:-/tmp}/release-tests.XXXXXX")
work=$(cd "$work" && pwd -P)
trap 'rm -rf "$work"' EXIT
export RUNNER_TEMP=$work/runner RETRY_SECONDS=0 GH_STATE=$work/github.json
export PATH=$repo/scripts/tests/bin:$PATH
mkdir "$RUNNER_TEMP"
failures=0
output=

pass() { printf 'ok    %s\n' "$1"; }
fail() {
  printf 'FAIL  %s\n%s\n' "$1" "${2:-}"
  failures=$((failures + 1))
}
same() { if [ "$2" = "$3" ]; then pass "$1"; else fail "$1" "expected: $2
actual:   $3"; fi; }

succeeds() {
  local name=$1
  shift
  if output=$("$@" 2>&1); then pass "$name"; else fail "$name" "$output"; fi
}

# The command must fail and say why.
refuses() {
  local name=$1 reason=$2
  shift 2
  if output=$("$@" 2>&1); then
    fail "$name" "it succeeded: $output"
  elif [[ $output == *"$reason"* ]]; then
    pass "$name"
  else
    fail "$name" "expected \"$reason\" in: $output"
  fi
}

# Changes a file in place: edit <file> <sed expression>
edit() {
  sed -E "$2" "$1" >"$1.new"
  mv "$1.new" "$1"
}

commit() {
  git add -A
  git -c user.name=Test -c user.email=test@example.com commit --quiet --allow-empty -m "$1"
}

# A repository with the files a release reads, where v0.2.0 is tagged on main. Becomes the current directory.
new_repo() {
  rm -rf "$work/repo"
  mkdir -p "$work/repo/app" "$work/repo/config/release"
  cd "$work/repo"
  git init --quiet --initial-branch=main
  printf 'android {\n  defaultConfig {\n    versionCode = 2\n    versionName = "0.2.0"\n  }\n}\n' >app/build.gradle.kts
  cp "$fixtures/CHANGELOG.md" CHANGELOG.md
  printf '%064d\n' 0 >config/release/signing-cert.sha256
  release_commit
}

# Commits what changed and moves v0.2.0 and the pushed main there.
release_commit() {
  commit "release"
  git tag -f v0.2.0 >/dev/null
  git update-ref refs/remotes/origin/main HEAD
}

check() { "$repo/scripts/check-release.sh" "${1-v0.2.0}"; }

echo "check-release.sh"
export LATEST_STATUS=200 LATEST_BODY='{"versionCode": 1}'
new_repo
succeeds "accepts a good release" check
LATEST_STATUS=404 succeeds "accepts the first release" check
LATEST_STATUS=404 LATEST_PAGE=https://github.com/DaniAkash/plaintube/releases/tag/v0.1.0 \
  refuses "refuses when the latest release has no update.json" "has no update.json" check
for page in "" https://example.com/; do
  LATEST_STATUS=404 LATEST_PAGE=$page refuses "stops when GitHub points to '$page'" "Could not tell" check
done
LATEST_STATUS=404 LATEST_PAGE=offline refuses "stops when that cannot be read" "Could not read" check
git -c user.name=Test -c user.email=test@example.com tag -f -a -m "0.2.0" v0.2.0 >/dev/null
succeeds "accepts an annotated tag" check
commit "later" && git update-ref refs/remotes/origin/main HEAD && git checkout --quiet v0.2.0
succeeds "accepts a tag behind the end of main" check

for tag in "" 0.2.0 v0.2 v0.2.0-beta 'v0.2.0;id' $'v0.2.0\nv0.2.1'; do
  refuses "refuses the tag $(printf '%q' "$tag")" "must look like" check "$tag"
done
refuses "refuses a tag that is not versionName" "versionName is 0.2.0" check v0.2.1
LATEST_STATUS=200 LATEST_BODY='{"versionCode": 2}' refuses "refuses a used versionCode" "already has 2" check
LATEST_BODY='{"versionCode": 10}' refuses "compares versionCode as a number" "already has 10" check
for body in '' 'null' '{}' '{"versionCode": "1"}' '<html>'; do
  LATEST_BODY=$body refuses "refuses when the latest update.json is '$body'" "no usable versionCode" check
done
for status in 403 429 500 503; do
  LATEST_STATUS=$status refuses "stops when GitHub answers $status" "answered $status" check
done
LATEST_STATUS=offline refuses "stops when GitHub cannot be reached" "Could not read" check

new_repo
git tag -d v0.2.0 >/dev/null
refuses "refuses a tag that does not exist" "no tag v0.2.0" check
new_repo
git checkout --quiet -b side && commit "side" && git tag -f v0.2.0 >/dev/null
refuses "refuses a commit that is not on main" "not on main" check
new_repo
commit "later" && git update-ref refs/remotes/origin/main HEAD
refuses "refuses when another commit is checked out" "not the one tagged" check
new_repo
git update-ref -d refs/remotes/origin/main
refuses "refuses without main's history" "origin/main is missing" check
new_repo
edit app/build.gradle.kts 's/versionCode = 2/versionCode = base + 2/' && release_commit
refuses "refuses a versionCode it cannot read" "versionCode exactly once" check

new_repo
edit CHANGELOG.md 's/2027-01-12/Unreleased/' && release_commit
refuses "refuses an undated section" "with a real date" check
edit CHANGELOG.md 's/^(## .0\.2\.0. - ).*/\12027-02-31/' && release_commit
refuses "refuses a day that does not exist" "with a real date" check
edit CHANGELOG.md 's/^## .0\.2\.0./## [0.2.9]/' && release_commit
refuses "refuses a missing section" "exactly one section" check
edit CHANGELOG.md 's/^## .0\.(2\.9|1\.0). - .*/## [0.2.0] - 2027-01-12/' && release_commit
refuses "refuses two sections for one version" "has 2" check
new_repo
edit CHANGELOG.md 's/^### Highlights$/### Changed/' && release_commit
refuses "refuses a section without highlights" "Highlights" check

new_repo
rm config/release/signing-cert.sha256 && release_commit
refuses "refuses without a certificate fingerprint" "signing-cert.sha256 is missing" check
for text in '' 'TODO' "$(printf '%063d' 0)" "$(printf '%065d' 0)" "$(printf '%064d' 0 | tr 0 A)" \
  "$(printf '%064d' 0 | sed 's/00/00:/g')" "$(printf '%064d\n%064d' 0 1)" "$(printf '%064d ' 0)"; do
  printf '%s\n' "$text" >config/release/signing-cert.sha256 && release_commit
  refuses "refuses the fingerprint '${text:0:12}' (${#text} characters)" "64 lowercase" check
done

echo "sign-apk.sh"
platform=$(find "$ANDROID_HOME/platforms" -name android.jar | grep -E '/android-[0-9.]+/android.jar$' | sort -V | head -n 1)
build_apk() {
  "$(android_tool aapt2)" link -o "$work/unsigned.apk" --manifest "$1" -I "$platform" --warn-manifest-validation
}
keytool=keytool
[ -z "${JAVA_HOME:-}" ] || keytool=$JAVA_HOME/bin/keytool
make_key() {
  "$keytool" -genkeypair -storetype PKCS12 -keystore "$work/$1.p12" -alias "$2" -keyalg RSA -keysize 2048 \
    -validity 2 -dname CN=Test -storepass "$password" 2>/dev/null
}
build_apk "$fixtures/AndroidManifest.xml"
password=throwaway-$RANDOM-$RANDOM
make_key release plaintube
make_key other plaintube
make_key alias someone
new_repo
"$keytool" -exportcert -alias plaintube -keystore "$work/release.p12" -storepass "$password" 2>/dev/null >"$work/cert.der"
sha256_of "$work/cert.der" >config/release/signing-cert.sha256

signed=$work/out/PlainTube.apk
# sign <keystore> <password>
sign() {
  RELEASE_KEYSTORE_BASE64=$(base64 <"$work/$1.p12") RELEASE_KEYSTORE_PASSWORD=$2 \
    "$repo/scripts/sign-apk.sh" "$work/unsigned.apk" "$signed"
}
# Neither the secrets nor the keystore may be left behind, whatever happened.
leaves_no_secret() {
  local encoded
  encoded=$(base64 <"$work/release.p12" | tr -d '\n')
  if [[ $output == *"$password"* || $output == *"${encoded:0:40}"* ]]; then
    fail "$1: prints no secret"
  else
    pass "$1: prints no secret"
  fi
  same "$1: leaves no keystore behind" "" "$(ls -A "$RUNNER_TEMP")"
}
refuses_to_sign() {
  rm -f "$signed"
  refuses "$@"
  leaves_no_secret "$1"
  same "$1: writes no APK" no "$([ -e "$signed" ] && echo yes || echo no)"
}

succeeds "signs with the release key" sign release "$password"
leaves_no_secret "a good signature"
for line in 'v1 scheme (JAR signing): false' 'v2 scheme (APK Signature Scheme v2): true' \
  'v3 scheme (APK Signature Scheme v3): true'; do
  if [[ $output == *"Verified using $line"* ]]; then pass "$line"; else fail "$line" "$output"; fi
done
refuses_to_sign "a wrong password" "could not sign" sign release "wrong-password"
refuses_to_sign "a wrong alias" "could not sign" sign alias "$password"
refuses_to_sign "another key" "signing-cert.sha256 says" sign other "$password"
cp config/release/signing-cert.sha256 "$work/test-cert.sha256"
cp "$repo/config/release/signing-cert.sha256" config/release/
refuses_to_sign "a throwaway key against the real fingerprint" "says $(cat "$repo/config/release/signing-cert.sha256")" sign release "$password"
mv "$work/test-cert.sha256" config/release/signing-cert.sha256
refuses_to_sign "a broken keystore secret" "valid base64" \
  env RELEASE_KEYSTORE_BASE64='%%%' RELEASE_KEYSTORE_PASSWORD="$password" \
  "$repo/scripts/sign-apk.sh" "$work/unsigned.apk" "$signed"
refuses_to_sign "missing secrets" "RELEASE_KEYSTORE_BASE64 is empty" \
  "$repo/scripts/sign-apk.sh" "$work/unsigned.apk" "$signed"
sign release "$password" >/dev/null

echo "update-json.sh"
manifest() { "$repo/scripts/update-json.sh" "$signed" "${1:-v0.2.0}"; }
succeeds "describes the signed APK" manifest
same "has the APK's size" "$(wc -c <"$signed" | tr -d ' ')" "$(jq .apk.size <<<"$output")"
same "has the APK's SHA-256" "$(sha256_of "$signed")" "$(jq -r .apk.sha256 <<<"$output")"
# The test key changes with every run, so the sample has a fixed size and hash.
fixed=$(jq '.apk = {size: 4300000, sha256: ("0" * 64)}' <<<"$output")
if [ "${1:-}" = --update ]; then printf '%s\n' "$fixed" >"$sample"; fi
same "matches the sample the app's tests read" "$(cat "$sample")" "$fixed"
refuses "refuses another version's tag" "APK is version 0.2.0" manifest v0.3.0
refuses "refuses a file that is not an APK" "could not read" "$repo/scripts/update-json.sh" CHANGELOG.md v0.2.0

# Replaces the highlights of 0.2.0 with the given lines.
highlights() {
  {
    printf '# Changelog\n\n## [0.2.0] - 2027-01-12\n\n### Highlights\n\n'
    printf '%s\n' "$@"
    printf '\n### Added\n\n- Something else\n'
  } >CHANGELOG.md
}
long=$(printf '%0140d' 0)
highlights "- one" "- two" "- three" "- four" "- $long"
succeeds "takes five items of up to 140 characters" manifest
same "keeps every item whole" "[\"one\",\"two\",\"three\",\"four\",\"$long\"]" "$(jq -c .notes <<<"$output")"
same "is not important by itself" false "$(jq .important <<<"$output")"
for line in "Important update" "important update." "Important update. " "- Important update."; do
  highlights "- one" && printf '\n%s\n' "$line" >>CHANGELOG.md
  succeeds "reads '$line'" manifest
  same "'$line' does not make it important" false "$(jq .important <<<"$output")"
done
highlights "- one" "" "Important update."
succeeds "reads the exact line" manifest
same "the exact line makes it important" true "$(jq .important <<<"$output")"
highlights "- 1" "- 2" "- 3" "- 4" "- 5" "- 6"
refuses "refuses six items" "1 to 5 items" manifest
highlights
refuses "refuses no items" "1 to 5 items" manifest
highlights "- ${long}0"
refuses "refuses 141 characters" "longer than 140" manifest
highlights "- ${long:2}😀😀"
refuses "counts as the app does" "longer than 140" manifest
highlights "- "
refuses "refuses an empty item" "an item is empty" manifest
highlights "- one" "  goes on here"
refuses "refuses an item on two lines" "must start with" manifest
highlights "* one"
refuses "refuses another kind of list" "must start with" manifest
highlights "- one$(printf '\342\200\256')two"
refuses "refuses invisible characters" "invisible character" manifest

sed -E 's/package="[^"]+"/package="com.example.other"/' "$fixtures/AndroidManifest.xml" >"$work/AndroidManifest.xml"
build_apk "$work/AndroidManifest.xml"
refuses "refuses another app" "not PlainTube" "$repo/scripts/update-json.sh" "$work/unsigned.apk" v0.2.0

echo "publish-release.sh"
cp "$fixtures/CHANGELOG.md" CHANGELOG.md
export GH_REPO=example/example GITHUB_SHA=abc LATEST_STATUS=200 LATEST_BODY='{"versionCode": 1}'
manifest >"$work/out/update.json"
publish() { "$repo/scripts/publish-release.sh" v0.2.0 "$work/out"; }
# github [releases]: what GitHub holds, after 0.1.0 and with the tag pushed
github() {
  jq -n --argjson more "${1:-[]}" '{tag: "v0.2.0", sha: "abc", next: 10, releases: (
    [{id: 1, tag_name: "v0.1.0", draft: false, latest: true, body: "", assets: []}] + $more)}' >"$GH_STATE"
}
state() { jq -c '[.releases[] | [.tag_name, .draft, .latest, (.assets | length)]]' "$GH_STATE"; }
done_state='[["v0.1.0",false,false,0],["v0.2.0",false,true,2]]'

github
succeeds "publishes one release as latest" publish
same "with both files" "$done_state" "$(state)"
notes=$(jq -r '.releases[1].body' "$GH_STATE")
same "with that version's changelog" "Important update. yes no" \
  "$(grep -x 'Important update.' <<<"$notes") $(grep -q 'longer description' <<<"$notes" && echo yes) $(grep -q 'first release' <<<"$notes" || echo no)"
LATEST_BODY='{"versionCode": 2}' succeeds "does nothing when run again" publish
same "and changes nothing" "$done_state" "$(state)"
jq '(.releases[] | select(.id == 10) | .assets[0].digest) = "sha256:00"' "$GH_STATE" >"$work/s" && mv "$work/s" "$GH_STATE"
refuses "never replaces published files" "already published with other files" publish

github
GH_FAIL=upload refuses "stops when an upload fails" "upload failed" publish
same "leaving only a draft" '[["v0.1.0",false,true,0],["v0.2.0",true,false,1]]' "$(state)"
succeeds "recovers when run again" publish
same "with one complete release" "$done_state" "$(state)"
github
GH_FAIL=edit refuses "stops when publishing fails" "HTTP 502" publish
same "leaving only a full draft" '[["v0.1.0",false,true,0],["v0.2.0",true,false,2]]' "$(state)"
succeeds "recovers from that too" publish
same "with one complete release again" "$done_state" "$(state)"
github '[{"id": 5, "tag_name": "v0.3.0", "draft": true, "latest": false, "body": "", "assets": []}]'
succeeds "publishes beside another version's draft" publish
same "and leaves that draft alone" '[["v0.1.0",false,false,0],["v0.3.0",true,false,0],["v0.2.0",false,true,2]]' "$(state)"

github
GITHUB_SHA=def refuses "refuses a tag that moved" "now points at abc" publish
LATEST_BODY='{"versionCode": 3}' refuses "never takes latest back from a newer release" "already has versionCode 3" publish
LATEST_STATUS=500 refuses "stops when the latest release cannot be read" "answered 500" publish
echo changed >>"$work/out/PlainTube.apk"
refuses "refuses an APK that update.json does not describe" "does not describe" publish
same "none of these created a release" '[["v0.1.0",false,true,0]]' "$(state)"

if [ "$failures" -gt 0 ]; then
  echo "$failures failed"
  exit 1
fi
echo "All passed"
