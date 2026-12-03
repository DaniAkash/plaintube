#!/usr/bin/env bash
# Usage: scripts/sign-apk.sh <unsigned.apk> <signed.apk>
# Needs RELEASE_KEYSTORE_BASE64 (a PKCS12 keystore with the alias plaintube) and RELEASE_KEYSTORE_PASSWORD.
# Writes the signed APK only when its certificate is the committed one.
set -euo pipefail
# shellcheck source=scripts/release-lib.sh
. "$(dirname "$0")/release-lib.sh"

[ $# = 2 ] || die "Usage: scripts/sign-apk.sh <unsigned.apk> <signed.apk>"
unsigned=$1
signed=$2
[ -f "$unsigned" ] || die "$unsigned does not exist."
[ -n "${RELEASE_KEYSTORE_BASE64:-}" ] || die "RELEASE_KEYSTORE_BASE64 is empty."
[ -n "${RELEASE_KEYSTORE_PASSWORD:-}" ] || die "RELEASE_KEYSTORE_PASSWORD is empty."
expected=$(expected_certificate)
zipalign=$(android_tool zipalign)
apksigner=$(android_tool apksigner)

umask 077
work=$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/release-signing.XXXXXX")
trap 'rm -rf "$work"' EXIT

printf '%s' "$RELEASE_KEYSTORE_BASE64" | base64 --decode >"$work/release.p12" 2>/dev/null ||
  die "RELEASE_KEYSTORE_BASE64 is not valid base64."
unset RELEASE_KEYSTORE_BASE64

"$zipalign" -P 16 4 "$unsigned" "$work/aligned.apk" || die "zipalign could not align the APK."

# The lowest Android version comes from the APK itself. Signing for API 26 needs no JAR signature.
"$apksigner" sign \
  --ks "$work/release.p12" --ks-type PKCS12 --ks-key-alias plaintube --ks-pass env:RELEASE_KEYSTORE_PASSWORD \
  --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --out "$work/signed.apk" "$work/aligned.apk" || die "apksigner could not sign. Check the keystore, its alias and its password."
unset RELEASE_KEYSTORE_PASSWORD

"$zipalign" -c -P 16 4 "$work/signed.apk" >/dev/null || die "The signed APK is not aligned."
report=$("$apksigner" verify --verbose --print-certs "$work/signed.apk") || die "The signed APK does not verify."
printf '%s\n' "$report"
for scheme in v2 v3; do
  printf '%s\n' "$report" | grep -qE "^Verified using $scheme scheme .*: true$" || die "The APK has no $scheme signature."
done

actual=$(printf '%s\n' "$report" | sed -nE 's/^.*[Ss]igner.* certificate SHA-256 digest: ([0-9a-f]+)$/\1/p' | sort -u)
[ "$actual" = "$expected" ] || die "The APK is signed with $actual, but $CERTIFICATE_FILE says $expected."

mkdir -p "$(dirname "$signed")"
install -m 644 "$work/signed.apk" "$signed"
echo "Signed $signed"
