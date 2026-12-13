#!/usr/bin/env bash
set -euo pipefail
umask 077

fail() { printf '%s\n' "$1" >&2; exit 1; }
[[ $# == 1 ]] || fail 'Usage: prepare-release-signing.sh DESTINATION'
destination=$1
for name in ANDROID_KEYSTORE_BASE64 ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_PASSWORD ANDROID_KEY_ALIAS; do
  [[ -n ${!name:-} ]] || fail "Missing required signing secret: $name"
done

# Decode only the original key; tolerate whitespace from wrapped Base64/CRLF.
# Never ignore arbitrary invalid characters or substitute a new signing key.
[[ ! -e "$destination" ]] || fail 'Signing destination already exists'
tmp=$(mktemp "${destination}.XXXXXX")
trap 'rm -f -- "$tmp"' EXIT
if ! printf '%s' "$ANDROID_KEYSTORE_BASE64" | LC_ALL=C tr -d '[:space:]' | base64 --decode > "$tmp" 2>/dev/null || [[ ! -s "$tmp" ]]; then
  fail 'Invalid ANDROID_KEYSTORE_BASE64: encode the original binary release keystore as Base64, without quotes or a data URI prefix.'
fi
if ! keytool -list -keystore "$tmp" -storepass:env ANDROID_KEYSTORE_PASSWORD -alias "$ANDROID_KEY_ALIAS" >/dev/null 2>&1; then
  fail 'Release keystore validation failed: verify the original keystore, store password and alias.'
fi
# Signing a CSR checks that the alias refers to an accessible private key.
if ! keytool -certreq -keystore "$tmp" -storepass:env ANDROID_KEYSTORE_PASSWORD -keypass:env ANDROID_KEY_PASSWORD -alias "$ANDROID_KEY_ALIAS" -file /dev/null >/dev/null 2>&1; then
  fail 'Release private key validation failed: verify the key password and alias.'
fi
mv -- "$tmp" "$destination"
printf '%s\n' 'Release signing material validated.'
