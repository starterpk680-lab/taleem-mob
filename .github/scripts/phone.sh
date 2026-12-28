#!/bin/bash
# phone.sh <android api> <image> <test classes> [settings…] — starts an emulator of that Android
# version, installs the app and its tests (built before with -Pshrunk), runs them and collects what
# they left in out/. Settings: small (320 x 640 dp), dark, large (the phone's text at 200%),
# largest (the same, and "Largest" is chosen when the app asks; without it "Fits the screen").
set -uo pipefail
API=$1 IMAGE=$2 TESTS=$3; shift 3
SDK=${ANDROID_HOME:?}
TOOLS=$SDK/cmdline-tools/latest/bin
ADB=$SDK/platform-tools/adb
PACKAGE="system-images;android-$API;$IMAGE;x86_64"
KEEP=/sdcard/Android/media/store.taleemerp.baselineprofile/results
mkdir -p out
# The tool that makes the phone and the one that starts it must look in the same folder.
export ANDROID_AVD_HOME=$HOME/.android/avd
mkdir -p "$ANDROID_AVD_HOME"

(yes || true) | "$TOOLS/sdkmanager" --install emulator platform-tools "$PACKAGE" > /dev/null || exit 1
echo no | "$TOOLS/avdmanager" create avd --name phone --package "$PACKAGE" --device pixel_6 --force || exit 1
INI=$ANDROID_AVD_HOME/phone.avd/config.ini
printf 'hw.ramSize=8192\nhw.cpu.ncore=3\nhw.keyboard=yes\n' >> "$INI"
"$SDK/emulator/emulator" -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > out/emulator.txt 2>&1 &

timeout 180 "$ADB" wait-for-device || { echo "The phone did not start"; tail -20 out/emulator.txt; exit 1; }
for i in $(seq 1 120); do [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 3; done
[ "$("$ADB" shell getprop sys.boot_completed | tr -d '\r')" = 1 ] || { echo "The phone did not start"; tail -20 out/emulator.txt; exit 1; }
sleep 20
"$ADB" shell input keyevent 82
"$ADB" shell settings put secure show_ime_with_hard_keyboard 1
TEXT=Fit
for s in "$@"; do case $s in
  small) "$ADB" shell wm size 640x1280; "$ADB" shell wm density 320 ;;
  dark) "$ADB" shell cmd uimode night yes ;;
  large) "$ADB" shell settings put system font_scale 2.0 ;;
  largest) "$ADB" shell settings put system font_scale 2.0; TEXT=Largest ;;
esac; done
sleep 5

"$ADB" shell head -1 /proc/meminfo | tee out/memory.txt
"$ADB" install -r "$(find app/build/outputs/apk/benchmark -name '*.apk' | head -1)" || exit 1
"$ADB" install -r "$(find baselineprofile/build/outputs/apk -name '*.apk' | head -1)" || exit 1
"$ADB" shell mkdir -p $KEEP
"$ADB" logcat -c || true
"$ADB" shell am instrument -w \
  -e class "$TESTS" -e text $TEXT -e additionalTestOutputDir $KEEP \
  -e androidx.benchmark.suppressErrors EMULATOR,LOW-BATTERY,UNLOCKED,NOT-SELF-INSTRUMENTING \
  store.taleemerp.baselineprofile/androidx.test.runner.AndroidJUnitRunner | tee out/run.txt
"$ADB" pull $KEEP/. out/ > /dev/null 2>&1
"$ADB" logcat -d 2>/dev/null | grep -E "AndroidRuntime|FATAL|taleemerp|Benchmark" | tail -n 600 > out/logcat.txt
rm -f out/emulator.txt
echo "Android $("$ADB" shell getprop ro.build.version.release | tr -d '\r') (API $API)$(printf ', %s' "$@")" > out/phone.txt
grep -q '^OK (' out/run.txt
