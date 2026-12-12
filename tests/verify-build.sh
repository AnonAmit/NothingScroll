#!/usr/bin/env bash
# Run after assembling both variants and a signed bundle, from any directory.
set -euo pipefail
cd "$(dirname "$0")/.."
tools="${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}/build-tools/37.0.0"
for variant in debug release; do
    apk="app/build/outputs/apk/$variant/app-$variant.apk"
    "$tools/apksigner" verify --verbose --print-certs "$apk"
    "$tools/zipalign" -c -P 16 4 "$apk"
    manifest=$("$tools/aapt2" dump xmltree "$apk" --file AndroidManifest.xml)
    for expected in 'minSdkVersion.*=29$' 'targetSdkVersion.*=37$' 'BIND_ACCESSIBILITY_SERVICE' \
                    'BIND_QUICK_SETTINGS_TILE' 'allowBackup.*=false$'; do
        grep -Eq "$expected" <<<"$manifest" || { echo "Missing $expected in $apk" >&2; exit 1; }
    done
    permissions=$("$tools/aapt2" dump badging "$apk" | grep -E '^uses-permission')
    echo "$permissions"
    if grep -Ev "name='(android.permission.USE_BIOMETRIC|android.permission.USE_FINGERPRINT|dev.nothingscroll.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION)'" <<<"$permissions"; then
        echo "Unexpected permission in $apk" >&2
        exit 1
    fi
done
bundle=app/build/outputs/bundle/release/app-release.aab
unzip -tq "$bundle"
jarsigner -verify "$bundle" | grep -F 'jar verified'
