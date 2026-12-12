#!/bin/sh
# Read-only diagnostics for an explicitly selected adb test device.
# Usage: ANDROID_SERIAL=emulator-5554 ./tests/device-check.sh
set -eu
: "${ANDROID_SERIAL:?Set ANDROID_SERIAL to the test device from adb devices}"
adb -s "$ANDROID_SERIAL" get-state
printf 'API level '
adb -s "$ANDROID_SERIAL" shell getprop ro.build.version.sdk
for package in dev.nothingscroll com.google.android.youtube com.instagram.android \
               com.facebook.katana com.snapchat.android com.reddit.frontpage \
               com.zhiliaoapp.musically com.android.chrome com.google.android.apps.youtube.music
do
    printf '%s ' "$package"
    version=$(adb -s "$ANDROID_SERIAL" shell dumpsys package "$package" | grep -m 1 'versionName=' || true)
    printf '%s\n' "${version:-no version available}"
done
if adb -s "$ANDROID_SERIAL" shell pidof dev.nothingscroll >/dev/null; then
    adb -s "$ANDROID_SERIAL" shell dumpsys meminfo dev.nothingscroll | grep -E 'TOTAL|Java Heap|Native Heap' || true
    adb -s "$ANDROID_SERIAL" shell dumpsys cpuinfo | grep 'dev.nothingscroll' || true
fi
