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
# The API 34 emulator process has crashed during cold starts with both
# direct and indirect SwiftShader GLES. Use ANGLE and a smaller framebuffer.
graphics=(-gpu swiftshader_indirect)
if [[ "$api" == 34 ]]; then
    graphics=(-gpu swangle)
    sed -i -E '/^hw\.lcd\.(width|height|density)[[:space:]]*=/d' "$avd/config.ini"
    printf '\nhw.lcd.width=720\nhw.lcd.height=1280\nhw.lcd.density=280\n' >> "$avd/config.ini"
fi
emulator -avd hisab-start -port 5554 -no-window -no-audio -no-boot-anim -no-snapshot \
    "${graphics[@]}" -camera-back none -accel on > "$work/emulator.log" 2>&1 &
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

# Observe the animated cyan and green book on navy on the clean test device without saving screen images.
sample_loader() {
    python3 - <<'PYTHON'
import os, re, select, struct, subprocess, time, zlib

blue = re.compile(rb'[\x00-\x3c][\x68-\xcf][\x92-\xe0]\xff')
green = re.compile(rb'[\x00-\x50][\x85-\xf5][\x36-\x76]\xff')
navy = re.compile(rb'[\x07-\x1c][\x14-\x30][\x26-\x56]\xff')
# Capture a burst on-device over one adb connection. Separate adb startup costs
# can otherwise hide most of the short launch animation on a loaded runner.
def frames():
    cmd = "for n in " + " ".join(map(str, range(16))) + "; do screencap | gzip -1 || break; done"
    with subprocess.Popen(["adb", "exec-out", cmd], stdout=subprocess.PIPE) as proc:
        end = time.monotonic() + 3.0
        decoder = zlib.decompressobj(31)
        frame = bytearray()
        try:
            while time.monotonic() < end:
                if not select.select([proc.stdout], [], [], max(0, end - time.monotonic()))[0]:
                    break
                data = os.read(proc.stdout.fileno(), 65536)
                if not data:
                    break
                while data:
                    frame.extend(decoder.decompress(data))
                    data = decoder.unused_data
                    if decoder.eof:
                        yield frame
                        decoder = zlib.decompressobj(31)
                        frame = bytearray()
        finally:
            if proc.poll() is None:
                proc.terminate()

def pixels(pattern, area):
    return {p.start() for p in pattern.finditer(area) if p.start() % 4 == 0}


def book_sample(center, w, h):
    tile = pixels(navy, center)
    if len(tile) < w * h // 190:
        return None
    # Keep the three colour classes distinct even when the same pixel
    # changes from one to another. The original 10% threshold applies.
    cyan = pixels(blue, center)
    lime = pixels(green, center)
    return (tile, cyan, lime)


def movement(before, after):
    return sum(len(a ^ b) for a, b in zip(before, after))


def colored(sample, w, h):
    return min(len(sample[1]), len(sample[2])) > w * h // 2100


def animated(before, after, w, h):
    return ((colored(before, w, h) or colored(after, w, h)) and
            movement(before, after) > sum(map(len, before)) // 10)


first = None
samples = 0
for frame in frames():
    if len(frame) < 16:
        continue
    w, h, fmt = struct.unpack_from("<III", frame)
    if fmt not in (1, 2) or len(frame) < w * h * 4:
        continue
    # Raw screencap has a version-specific header followed by RGBA pixels.
    center = frame[-w*h*4:][(h//3)*w*4:(2*h//3)*w*4]
    sample = book_sample(center, w, h)
    if sample is None:
        continue
    samples += 1
    print("Book pixels (navy, cyan, green)", tuple(map(len, sample)),
          "changed", movement(first, sample) if first else 0)
    if first is None:
        first = sample
    elif animated(first, sample, w, h):
        print("Loading animation verified on screen: coloured book and distinct frames.")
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
    # Sample on compact displays only. At native resolution check the app's
    # actual login UI and crash buffer without a burst of full-screen readbacks.
    if [[ ${1:-} == capture ]]; then
        sample_loader | tee -a "$work/loader-checks"
    fi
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
    if ! timeout 8 adb get-state 2>/dev/null | grep -qx device; then
        echo "::error::Emulator disconnected during the startup check."
        tail -n 30 "$work/emulator.log"
        return 1
    fi
    echo "::error::App failed to display the login screen or closed during startup."
    adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' || true
    timeout 10 adb logcat -b crash -d | tail -n 100 || true
    timeout 10 adb logcat -b events -d -s am_kill am_crash am_proc_died am_anr | grep -F "$package" | tail -n 20 || true
    return 1
}
echo "Testing first launch"
check_start
echo "Testing cold restart at compact resolution"
adb shell wm size 540x960
adb shell wm density 210
sleep 1
check_start capture
# Retry a short capture on a smaller surface with the original motion threshold.
if ! grep -q "Loading animation verified" "$work/loader-checks"; then
    # Repeat on a compact display with the APK precompiled on this test emulator.
    adb shell cmd package compile -f -m speed "$package" || echo "ART precompilation unavailable"
    adb shell wm size 432x768
    adb shell wm density 180
    sleep 1
    for retry in 1 2 3; do
        echo "Retrying animation capture ($retry)"
        check_start capture
        if grep -q "Loading animation verified" "$work/loader-checks"; then break; fi
    done
fi
adb shell wm size reset
adb shell wm density reset
grep -q "Loading animation verified" "$work/loader-checks" || {
    echo "::error::Could not verify two distinct animation frames during startup."
    exit 1
}
# Check an upgrade from the first published PackageInstaller build on this disposable AVD.
# The APK is public. Pin the bytes before installing it, and compare the actual signers.
if [[ "${GITHUB_REPOSITORY:-}" == "parvezkhan206mr-cell/Hisab_khata" ]]; then
    old="$work/previous.apk"
    curl --fail --silent --show-error --location --retry 3 --max-time 90 \
        'https://github.com/parvezkhan206mr-cell/Hisab_khata/releases/download/v1.1.2-build/app-debug.apk' -o "$old"
    echo 'adfbc1b086be3496f3758ea3c0499213bbb81dd27c42fa611ad4c0bdc11131ed'"  $old" | sha256sum -c -
    # Also exercise the last shipped APK. Check both known fingerprints before installing.
    current="$work/current.apk"
    curl --fail --silent --show-error --location --retry 3 --max-time 90 \
        'https://github.com/parvezkhan206mr-cell/Hisab_khata/releases/download/v1.2.6-build/app-debug.apk' -o "$current"
    echo '5e7b5e2cc034764e7d51a7e89d83a6dfd9f6b3a982e912e48f945f01610d1ced'"  $current" | sha256sum -c -
    tools=$(find "$ANDROID_HOME/build-tools" -name apksigner | sort -V | tail -n 1 | xargs dirname)
    # SDK versions vary in how they label the signer. Require a nonempty
    # SHA-256 fingerprint and compare the complete signer sets before installing.
    for source in "$old" "$current" "$apk"; do
        echo "Verifying $source"
        "$tools/apksigner" verify --verbose --print-certs "$source" > "$source.certs"
        if ! awk 'tolower($0) ~ /^(v[0-9.]+ )?signer[: ]+.*certificate sha-256 digest:/ {
            gsub(/:/, "", $NF)
            if (length($NF) != 64 || $NF !~ /^[[:xdigit:]]+$/) exit 1
            print tolower($NF)
            n++
        } END { if (!n) exit 1 }' "$source.certs" | sort -u > "$source.signer"; then
            echo "::error::Could not validate APK signer SHA-256"
            grep -i 'certificate SHA-256' "$source.certs" || true
            exit 1
        fi
        test -s "$source.signer"
    done
    cmp "$old.signer" "$apk.signer"
    cmp "$current.signer" "$apk.signer"
    echo "APK signer SHA-256 matches the published 1.1.2 APK"
    adb shell dumpsys package "$package" > "$work/installed.txt"
    version=$(awk -F= '/^[[:space:]]*versionName=/{print $2; exit}' "$work/installed.txt" | tr -d '\r')
    [[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && "$version" != 1.1.2 && "$version" != 1.2.6 ]] || {
        echo "::error::Could not identify a newer installed version"
        exit 1
    }
    echo "Testing 1.1.2 through 1.2.6 to $version"
    sha256sum "$apk"

    # Reset only the disposable clean-install test, then preserve app files across the upgrade.
    [[ $ANDROID_SERIAL == emulator-* ]]
    adb uninstall "$package"
    adb install "$old"
    adb shell "run-as $package sh -c 'mkdir -p files && echo keep > files/upgrade-check'"
    adb install -r "$current"
    adb shell dumpsys package "$package" | grep -F "versionName=1.2.6"
    adb shell "run-as $package cat files/upgrade-check" | grep -F keep
    if [[ $api == 34 ]]; then
        # Resume a completed download inside the real 1.2.6 updater, using the unmodified new APK.
        adb shell cmd appops set "$package" REQUEST_INSTALL_PACKAGES allow
        adb shell -T "run-as $package sh -c 'mkdir -p cache shared_prefs && cat > cache/hisabkhata-update.apk'" < "$apk"
        adb shell -T "run-as $package sh -c 'cat > shared_prefs/app_updates.xml'" <<XML
<map><string name="approved_version">$version</string></map>
XML
        adb shell am start -W -n "$package/com.example.MainActivity"
        for attempt in {1..60}; do
            if adb shell dumpsys package "$package" | grep -F "versionName=$version"; then break; fi
            sleep 1
        done
    else
        # The separate installer test below checks the system confirmation on Android 11.
        adb install -r "$apk"
    fi
    adb shell dumpsys package "$package" | grep -F "versionName=$version"
    # The package table changes before PackageInstaller finishes stopping the
    # replaced process. Let Android finish the replacement before launching again.
    if [[ $api == 34 ]]; then
        sleep 10
        timeout 45 adb shell am wait-for-broadcast-idle
    fi
    adb shell "run-as $package cat files/upgrade-check" | grep -F keep
    if adb logcat -b crash -d | grep -F "Process: $package,"; then
        echo "::error::Crash during upgrade"
        exit 1
    fi
    check_start
    echo "Verified 1.1.2 -> 1.2.6 -> $version upgrade, retained app file and relaunched on API $api"

    # Some launchers expose only an icon in Overview. Check which activity
    # owns the recent task and the label packaged for it on the device.
    adb shell dumpsys activity recents > "$work/tasks.txt"
    grep -F "$package/com.example.MainActivity" "$work/tasks.txt" || {
        echo "::error::MainActivity missing from Android's recent tasks"
        grep -F 'Recent #' "$work/tasks.txt" || true
        exit 1
    }
    installed=$(adb shell pm path "$package" | tr -d '\r' | sed -n 's/^package:\(.*\/base.apk\)$/\1/p')
    adb pull "$installed" "$work/installed.apk"
    "$tools/aapt" dump badging "$work/installed.apk" > "$work/badging.txt"
    grep -F "launchable-activity: name='com.example.MainActivity'" "$work/badging.txt" | grep -F "label='Khata 2X'" || {
        echo "::error::Incorrect installed activity label"
        grep -E '^(application:|launchable-activity:)' "$work/badging.txt" || true
        exit 1
    }
    echo "Verified the Recents activity and installed label on API $api"

    # Reject the previous title if the launcher also exposes it to accessibility.
    adb shell input keyevent KEYCODE_APP_SWITCH
    sleep 2
    if adb shell uiautomator dump /sdcard/recents.xml >/dev/null 2>&1 &&
        adb exec-out cat /sdcard/recents.xml > "$work/recents.xml"; then
        grep -oE '(text|content-desc)="[^"]*Khata[^"]*"' "$work/recents.xml" || true
        if grep -Fq 'Khata 2X - Personal' "$work/recents.xml"; then
            echo "::error::The Recents card still includes the full title."
            exit 1
        fi
    fi
fi

echo "Testing a staged update after process restart"
bash scripts/test_android_update.sh "$apk"
