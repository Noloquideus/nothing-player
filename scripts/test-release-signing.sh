#!/usr/bin/env bash
# Regression tests using a disposable JKS only. Never read production secrets.
set -euo pipefail
script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
scratch=$(mktemp -d)
trap 'rm -rf -- "$scratch"' EXIT
cd "$scratch"

export ANDROID_KEYSTORE_PASSWORD=fixture-store
export ANDROID_KEY_PASSWORD=fixture-key
export ANDROID_KEY_ALIAS=fixture
keytool -genkeypair -alias fixture -keyalg RSA -keysize 2048 -validity 1 \
  -dname 'CN=CI fixture' -storetype JKS -keystore fixture.jks \
  -storepass:env ANDROID_KEYSTORE_PASSWORD -keypass:env ANDROID_KEY_PASSWORD >/dev/null 2>&1

export ANDROID_KEYSTORE_BASE64="$(base64 -w 0 fixture.jks)"
bash "$script_dir/prepare-release-signing.sh" plain.jks
cmp fixture.jks plain.jks
export ANDROID_KEYSTORE_BASE64="$(base64 -w 64 fixture.jks | sed 's/$/\r/')"
bash "$script_dir/prepare-release-signing.sh" wrapped.jks
cmp fixture.jks wrapped.jks
[[ $(stat -c %a wrapped.jks) == 600 ]]

for scenario in invalid empty missing wrong_password wrong_key wrong_alias; do
  (
    case "$scenario" in
      invalid) export ANDROID_KEYSTORE_BASE64='not valid!' ;;
      empty) export ANDROID_KEYSTORE_BASE64='  ' ;;
      missing) unset ANDROID_KEYSTORE_BASE64 ;;
      wrong_password) export ANDROID_KEYSTORE_PASSWORD=wrong-pass ;;
      wrong_key) export ANDROID_KEY_PASSWORD=wrong-key ;;
      wrong_alias) export ANDROID_KEY_ALIAS=missing ;;
    esac
    if bash "$script_dir/prepare-release-signing.sh" "$scenario.jks"; then
      echo "Unexpected acceptance: $scenario" >&2
      exit 1
    fi
    [[ ! -e "$scenario.jks" ]]
    [[ -z $(find . -name "$scenario.jks.*") ]]
    echo "$scenario rejected and cleaned"
  )
done

echo 'Release signing regression tests passed.'
