#!/usr/bin/env bash
set -euo pipefail

apk=${1:?usage: verify_android_apk.sh <apk> <aapt2>}
aapt2=${2:?usage: verify_android_apk.sh <apk> <aapt2>}
[[ -f "$apk" ]] || { echo "APK not found: $apk" >&2; exit 1; }
[[ -x "$aapt2" ]] || { echo "aapt2 not executable: $aapt2" >&2; exit 1; }

badging=$("$aapt2" dump badging "$apk")
grep -F "package: name='com.custom.teldrive.nativeapp'" <<<"$badging" >/dev/null || {
  echo "Unexpected or missing applicationId in $apk" >&2
  exit 1
}

entries=$(unzip -Z1 "$apk")
if grep -E '^lib/(armeabi-v7a|x86|x86_64)/' <<<"$entries"; then
  echo "Non-arm64 native library found in $apk" >&2
  exit 1
fi
while IFS= read -r entry; do
  [[ "$entry" == lib/arm64-v8a/* ]] || continue
  unzip -p "$apk" "$entry" > "${TMPDIR:-/tmp}/apk-native-check.so"
  readelf -h "${TMPDIR:-/tmp}/apk-native-check.so" | grep -q 'Machine:.*AArch64' || {
    echo "Not an AArch64 ELF: $entry" >&2
    exit 1
  }
done <<<"$entries"
rm -f "${TMPDIR:-/tmp}/apk-native-check.so"

echo "Verified $apk: applicationId=com.custom.teldrive.nativeapp; no unsupported ABI entries"
