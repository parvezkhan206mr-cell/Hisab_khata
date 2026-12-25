#!/usr/bin/env bash
# Run only inside the disposable startup emulator. Use an ephemeral test key for
# both sides of the upgrade. Neither the key nor the test payload is uploaded.
set -euo pipefail
apk=${1:?APK required}
package=com.aistudio.hisabkhata.mrxqkp
[[ $ANDROID_SERIAL == emulator-* ]]
tools=$(find "$ANDROID_HOME/build-tools" -name apksigner | sort -V | tail -n 1 | xargs dirname)
android=$(find "$ANDROID_HOME/platforms" -name android.jar | sort -V | tail -n 1)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cat > "$work/AndroidManifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
  package="$package" android:versionCode="1000000" android:versionName="999.0.0">
  <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="36" />
  <application android:hasCode="false" android:label="HisabKhata update test" />
</manifest>
XML
"$tools/aapt2" link -I "$android" --manifest "$work/AndroidManifest.xml" -o "$work/test.apk"
keytool -genkeypair -keystore "$work/test.jks" -alias test -storepass android -keypass android \
    -keyalg RSA -keysize 2048 -validity 2 -dname "CN=Disposable emulator"
sign() {
    "$tools/apksigner" sign --ks "$work/test.jks" --ks-pass pass:android --out "$2" "$1"
}
sign "$work/test.apk" "$work/next.apk"
sign "$apk" "$work/installed.apk"

# Reproduce process death immediately after a completed download was staged.
stage() {
    adb shell am force-stop "$package"
    adb shell -T "run-as $package sh -c 'mkdir -p cache shared_prefs && cat > cache/hisabkhata-update.apk'" < "$work/next.apk"
    adb shell -T "run-as $package sh -c 'cat > shared_prefs/app_updates.xml'" <<XML
<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map><string name="approved_version">999.0.0</string></map>
XML
    adb logcat -c
    adb shell am start -W -n "$package/com.example.MainActivity"
}

# First verify that an APK signed with another key is discarded before installation.
stage
for attempt in {1..20}; do
    if adb logcat -d -s GitHubInAppUpdate:W | grep -q 'verifyUpdate'; then break; fi
    sleep 1
done
adb logcat -d -s GitHubInAppUpdate:W | grep -F 'verifyUpdate'
adb shell "run-as $package test ! -e cache/hisabkhata-update.apk"
echo "Rejected the wrong signing certificate."

adb uninstall "$package"
adb install "$work/installed.apk"
adb shell cmd appops set "$package" REQUEST_INSTALL_PACKAGES allow
stage
for attempt in {1..35}; do
    if adb shell dumpsys package "$package" | grep -F 'versionName=999.0.0'; then
        echo "Android installed the self-update without a confirmation tap."
        exit 0
    fi
    if adb shell uiautomator dump /sdcard/update.xml >/dev/null 2>&1 &&
        adb exec-out cat /sdcard/update.xml > "$work/update.xml" &&
        grep -qi 'packageinstaller' "$work/update.xml" &&
        grep -qi 'update' "$work/update.xml"; then
        echo "Android automatically opened the update confirmation."
        exit 0
    fi
    sleep 1
done
adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' || true
adb logcat -d -s GitHubInAppUpdate:W AndroidRuntime:E | tail -50
exit 1
