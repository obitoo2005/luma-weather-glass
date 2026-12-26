#!/bin/bash
set -euo pipefail
mkdir -p checks
sha256sum -c SHA256SUMS
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
sudo chmod 666 /dev/kvm
image="system-images;android-$API;google_apis;x86_64"
sdkmanager "emulator" "platform-tools" "$image" > checks/install.log
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"
echo no | avdmanager create avd -n luma -k "$image" --device pixel_5 --force
avdmanager list avd
emulator -list-avds
if [ ! -f "$ANDROID_AVD_HOME/luma.ini" ]; then
    find "$HOME" -name luma.ini -print
    exit 1
fi
adb start-server
emulator -avd luma -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -camera-back none -memory 3072 -no-metrics > checks/emulator.log 2>&1 &
pid=$!
trap 'tail -60 checks/emulator.log; timeout 10 adb logcat -d > checks/logcat.txt || true; timeout 5 adb emu kill || true' EXIT
for n in {1..40}; do
    kill -0 "$pid" || exit 1
    if adb devices | grep -q "emulator-"; then break; fi
    sleep 2
done
timeout 45 adb wait-for-device
timeout 240 bash -c 'until adb shell getprop sys.boot_completed | grep -q 1; do sleep 2; done'
adb shell wm size 780x1688
adb shell wm density 320
adb shell input keyevent 82
adb install -r Luma-Weather.apk
adb shell am start -W -n dev.luma.weather/.MainActivity
capture(){
    sleep 2
    adb shell pidof dev.luma.weather
    adb exec-out screencap -p > "checks/$1.png"
    adb shell dumpsys window | grep 'mCurrentFocus' | grep 'dev.luma.weather'
}
sleep 9
capture today
read -r ox oy scale height < <(adb logcat -d -v raw -s LumaLayout:D | tr -d '\r' | grep -E '^[0-9.]+ ' | tail -n 1)
echo "Testing layout $ox $oy $scale $height"
px(){ awk -v x="$1" -v scale="$scale" -v o="$ox" 'BEGIN {print int(o+scale*x)}'; }
py(){ awk -v y="$1" -v scale="$scale" -v h="$height" -v o="$oy" 'BEGIN {print int(o+scale*(y<0?h+y:y))}'; }
tap(){ adb shell input tap "$(px "$1")" "$(py "$2")"; }
adb shell input swipe "$(px 195)" "$(py -349)" "$(px 195)" "$(py 152)" 500
capture expanded
tap 156 -43
capture week
tap 175 280
capture day
adb shell input keyevent 4
sleep 1
tap 244 -43
capture places
tap 339 -43
sleep 2
adb shell input text Zurich
sleep 3
capture search
tap 348 38
sleep 1
tap 347 37
capture settings
tap 238 207
sleep 1
tap 42 37
sleep 1
tap 68 -43
capture dusk
for named in white black gradient; do
    tap 347 37
    sleep 1
    case "$named" in
        white) tap 152 125 ;;
        black) tap 238 125 ;;
        gradient) tap 324 125 ;;
    esac
    sleep 1
    tap 42 37
    capture "$named"
done
adb logcat -b crash -d > checks/crash.txt
! grep -q 'Process: dev.luma.weather' checks/crash.txt
