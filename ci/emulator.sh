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
}
sleep 9
capture today
adb shell input swipe 390 880 390 382 500
capture expanded
adb shell input tap 313 1540
capture week
adb shell input tap 348 570
capture day
adb shell input keyevent 4
adb shell input tap 489 1540
capture places
adb shell input tap 680 1540
sleep 2
adb shell input text Zurich
sleep 3
capture search
adb shell input keyevent 4
sleep 1
adb shell input keyevent 4
sleep 1
adb shell input tap 684 122
capture settings
adb shell input tap 478 330
sleep 1
adb shell input keyevent 4
sleep 1
adb shell input tap 135 1540
capture dusk
adb logcat -b crash -d > checks/crash.txt
! grep -q 'Process: dev.luma.weather' checks/crash.txt
