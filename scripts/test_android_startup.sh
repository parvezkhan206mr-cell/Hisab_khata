#!/usr/bin/env bash
# Install the actual debug artifact on an isolated GitHub-hosted Android emulator.
set -euo pipefail
apk=${1:?Pass an APK path}
package=com.aistudio.hisabkhata.mrxqkp
api=${API_LEVEL:-30}
image="system-images;android-$api;google_apis;x86_64"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
export ANDROID_SERIAL=emulator-5554
work=$(mktemp -d)
# SDK tools and the emulator can default to different per-user AVD directories.
export ANDROID_USER_HOME="$work/.android"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME"
export ANDROID_AVD_HOME="$ANDROID_EMULATOR_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
avd="$ANDROID_AVD_HOME/hisab-start.avd"

for attempt in 1 2 3; do
    if sdkmanager --install "platform-tools" "emulator" "$image" > "$work/sdk.log"; then break; fi
    if [[ "$attempt" == 3 ]]; then tail -n 20 "$work/sdk.log"; exit 1; fi
    sleep 5
done
avdmanager create avd --force --name hisab-start --package "$image" --device pixel_2 --path "$avd" <<<no
test -s "$avd/config.ini"
# An explicit pointer also supports tools that write their index outside ANDROID_AVD_HOME.
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-%s\n' "$avd" "$api" > "$ANDROID_AVD_HOME/hisab-start.ini"
emulator -list-avds | grep -Fx hisab-start
emulator -avd hisab-start -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot \
    -gpu swiftshader_indirect -camera-back none -accel on > "$work/emulator.log" 2>&1 &
emulator_pid=$!
trap 'kill "$emulator_pid" 2>/dev/null || true' EXIT

for attempt in {1..120}; do
    if ! kill -0 "$emulator_pid" 2>/dev/null; then tail -n 40 "$work/emulator.log"; exit 1; fi
    if [[ $(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; then break; fi
    sleep 2
done
[[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]] || { tail -n 40 "$work/emulator.log"; exit 1; }
adb shell input keyevent 82
adb shell wm dismiss-keyguard || true
adb install -r "$apk"
adb shell pm path "$package"

# A separate instrumentation APK and explicit target are required for settlement QA.
if [[ -n "${2:-}" ]]; then
    [[ "${3:-}" == emulator || "${3:-}" == disposable ]] || exit 1
    adb install -r -t "$2"
    adb logcat -c
    adb shell am instrument -w -r -e class com.example.LiveSettlementTest -e settlementTarget "$3" \
        "$package.test/androidx.test.runner.AndroidJUnitRunner" > "$work/result" 2>&1 || true
    adb logcat -d -v raw -s SettlementQA:I FirestoreError:W > "$work/checkpoints"
    grep -E '^(PASS |FAIL |WAIT |Firestore operation=)' "$work/checkpoints" || true
    grep -q '^PASS server cleanup verified' "$work/checkpoints"
    grep -q '^PASS test identity deleted' "$work/checkpoints"
    grep -q 'OK (1 test)' "$work/result"
    echo "Firebase settlement test passed ($3)"
    exit 0
fi

# Observe the blue/navy animation on the clean test device without saving screen images.
sample_loader() {
    python3 - <<'PYTHON'
import gzip, re, struct, subprocess, time

blue = re.compile(rb'[\x06-\x0a][\x55-\x59][\x9e-\xa2]\xff')
navy = re.compile(rb'[\x15-\x19][\x25-\x29][\x38-\x3c]\xff')
# Compress flat-color frames on the emulator. Transferring a full raw display over
# adb can take longer than a complete cycle of the supplied animation.
first = None
samples = 0
end = time.monotonic() + 2.5
while time.monotonic() < end:
    data = subprocess.check_output(["adb", "exec-out", "screencap | gzip -1"])
    frame = gzip.decompress(data)
    if len(frame) < 16:
        continue
    w, h, fmt = struct.unpack_from("<III", frame)
    if fmt not in (1, 2) or len(frame) < w * h * 4:
        continue
    # Raw screencap has a version-specific header followed by RGBA pixels.
    center = frame[-w*h*4:][(h//3)*w*4:(2*h//3)*w*4]
    positions = {pixel.start() for pixel in blue.finditer(center)}
    if min(len(positions), len(navy.findall(center))) < w * h // 1700:
        continue
    samples += 1
    print("Loader pixels", len(positions), "changed", len(first ^ positions) if first else 0)
    if first is None:
        first = positions
    elif len(first ^ positions) > len(first) // 10:
        print("Loading animation verified on screen: both colors and changing frames.")
        break
else:
    print("Loading frame samples captured:", samples)
PYTHON
}

# Check for rendered Compose content, not just a successful activity start.
check_start() {
    adb shell am force-stop "$package"
    adb logcat -b crash -c
    adb shell am start -W -n "$package/com.example.MainActivity"
    sample_loader | tee -a "$work/loader-checks"
    for attempt in {1..12}; do
        sleep 2
        if ! adb shell pidof "$package" > /dev/null; then break; fi
        if adb shell uiautomator dump /sdcard/start.xml >/dev/null 2>&1 &&
            adb exec-out cat /sdcard/start.xml > "$work/start.xml" &&
            grep -q 'Personal and business accounts' "$work/start.xml" &&
            grep -q "package=\"$package\"" "$work/start.xml"; then
            sleep 3
            if adb shell pidof "$package" > /dev/null && ! adb logcat -b crash -d | grep -F "Process: $package,"; then
                echo "Login screen visible and app process alive."
                return 0
            fi
        fi
    done
    echo "::error::App failed to display the login screen or closed during startup."
    adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' || true
    adb logcat -b crash -d | tail -n 100
    return 1
}
echo "Testing first launch"
check_start
echo "Testing cold restart at compact resolution"
adb shell wm size 540x960
adb shell wm density 210
sleep 1
check_start
adb shell wm size reset
adb shell wm density reset
grep -q "Loading animation verified" "$work/loader-checks" || {
    echo "::error::Could not verify two distinct animation frames across both launches."
    exit 1
}
echo "Testing a staged update after process restart"
bash scripts/test_android_update.sh "$apk"
