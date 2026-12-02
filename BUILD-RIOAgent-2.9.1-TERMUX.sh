#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
[ -f local.properties ] || printf 'sdk.dir=%s/android-sdk\n' "$HOME" > local.properties
gradle --no-daemon assembleDebug
mkdir -p /storage/emulated/0/Download
cp app/build/outputs/apk/debug/app-debug.apk /storage/emulated/0/Download/RIOAgent-2.9.1.apk
echo 'APK: /storage/emulated/0/Download/RIOAgent-2.9.1.apk'
