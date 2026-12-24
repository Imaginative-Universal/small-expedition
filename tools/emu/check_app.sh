#!/usr/bin/env bash
# Emulator check of one app: takes the shared lock, starts a fresh eyrie_62, installs, launches with autoplay,
# saves screenshots and a clip under shots/<app>/, then stops the emulator and empties the lock.
#   bash tools/emu/check_app.sh <name for shots/> [record seconds, default 30]
set -u
export MSYS_NO_PATHCONV=1
APP=$1; SECS=${2:-30}
cd "$(dirname "$0")/../.."
ROOT=$PWD; OUT=$ROOT/shots/$APP; mkdir -p "$OUT"; WOUT=$(cygpath -w "$OUT")
PKG=com.jamesashley.expedition
APK=$ROOT/app/build/outputs/apk/debug/app-debug.apk
L=/d/Source/Repos/.emu-lock
TAG="expedition-pico: check $(date '+%F %H:%M')"
until [ -z "$(cat $L)" ]; do echo "lock held: $(cat $L)"; sleep 20; done
printf '%s\n' "$TAG" > $L; sleep 1
[ "$(cat $L)" = "$TAG" ] || { echo "lost the lock race"; exit 1; }
release() { adb -s emulator-5554 shell am force-stop $PKG >/dev/null 2>&1; pico-cli emulator stop >/dev/null 2>&1; [ "$(cat $L)" = "$TAG" ] && : > $L; echo "released"; }
trap release EXIT
A="adb -s emulator-5554"
pico-cli emulator stop >/dev/null 2>&1; sleep 3
(timeout 280 pico-cli emulator start --avd eyrie_62 --yes > "$OUT/emu_start.log" 2>&1 &)
for i in $(seq 1 60); do [ "$($A shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 5; done
sleep 20
$A uninstall $PKG >/dev/null 2>&1  # a fresh start: the game resumes at its saved chapter
$A install -r -g "$(cygpath -w "$APK")" | tail -1
$A shell mkdir -p /sdcard/Android/data/$PKG/files
$A shell touch /sdcard/Android/data/$PKG/files/autoplay
$A logcat -G 16M; $A logcat -c
$A shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 2
pico-cli capture record -d emulator-5554 -o "$(cygpath -w "$OUT/raw.mp4")" --replace -t $SECS 2>&1 | tail -3
[ -f "$OUT/raw.mp4" ] || { sleep 3; pico-cli capture record -d emulator-5554 -o "$(cygpath -w "$OUT/raw.mp4")" --replace -t $SECS 2>&1 | tail -3; }
$A logcat -d > "$OUT/logcat.txt"
PID=$($A shell pidof $PKG | tr -d '\r')
grep -E "^[0-9-]+ [0-9:.]+ +${PID:-x} +${PID:-x} I " "$OUT/logcat.txt" | grep -E "built|frames|autoplay: step [0-9]+$|did not|failed" | cut -c1-160 | head -30
grep -E "FATAL EXCEPTION|AndroidRuntime: (java|Caused|	at com.jamesashley)" "$OUT/logcat.txt" | head -20
bash tools/emu/clip.sh "$APP"
echo "clip: $OUT/$APP.mp4"
