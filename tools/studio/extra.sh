#!/usr/bin/env bash
# Checks that the autoplay pictures cannot make, in one emulator session (one boot): the memory over 20 restarts, and
# leaving the app. Takes and frees the shared lock as tools/emu/check_app.sh does. Start it in the BACKGROUND.
#   bash tools/studio/extra.sh <name> soak:<apk> [soak:<apk> ...] [leave:<apk>]
# Writes shots/<name>/: <n>-soak.txt (memory at rounds 0, 10, 20), <n>-leave.txt, their logs and pictures.
set -u; export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/../.."
OUT=$PWD/shots/$1; shift; mkdir -p "$OUT"
PKG=com.jamesashley.expedition; FILES=/sdcard/Android/data/$PKG/files; A="adb -s emulator-5554"
L=/d/Source/Repos/.emu-lock; TAG="expedition-pico: extra $(date '+%F %H:%M')"
W0=$(date +%s); until [ -z "$(cat $L)" ]; do sleep 2; done; echo "lock waited: $(( $(date +%s) - W0 )) s"
printf '%s\n' "$TAG" > $L; sleep 1; [ "$(cat $L)" = "$TAG" ] || { echo "lost the lock race"; exit 1; }
release() { $A shell am force-stop $PKG >/dev/null 2>&1; pico-cli emulator stop >/dev/null 2>&1; [ "$(cat $L)" = "$TAG" ] && : > $L; echo "released"; }
trap release EXIT
pico-cli emulator stop >/dev/null 2>&1; sleep 3
(timeout 280 pico-cli emulator start --avd eyrie_62 --yes > "$OUT/emu_start.log" 2>&1 &)
for i in $(seq 1 60); do [ "$($A shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 5; done
sleep 20
[ "$($A shell dumpsys power | grep -oE 'mWakefulness=[A-Za-z]+')" = "mWakefulness=Awake" ] || echo "WARNING: the emulator sleeps; nothing will be drawn"
says() { $A logcat -d | grep -F "SmallExpedition" | grep -q -- "$1"; }
wait_for() { for i in $(seq 1 $(( $2 * 2 ))); do says "$1" && return 0; sleep 0.5; done; echo "TIMED OUT waiting for: $1"; return 1; }
front() { $A shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
begin() { # <apk> <flag>
  $A shell am force-stop $PKG; $A install -r -g "$(cygpath -w "$1")" | tail -1
  $A shell "mkdir -p $FILES; rm -f $FILES/soak $FILES/leave $FILES/start3 $FILES/dusk; touch $FILES/autoplay $FILES/$2"
  $A logcat -G 16M; $A logcat -c; front; }
memory() { echo "== round $1"; $A shell dumpsys meminfo $PKG | grep -E "^ *(Native Heap|Dalvik Heap|Gfx dev|EGL mtrack|GL mtrack|Unknown|TOTAL)  |TOTAL PSS|Graphics:|Native Heap:"
  $A shell "ps -A -o RSS,NAME --sort=-RSS" | head -9; }
soak() {
  begin "$1" soak; local r
  for r in 0 10 20; do wait_for "soak: round $r\$" 100 || break; sleep 4; memory $r; done
  $A logcat -d > "$OUT/$N-soak.log"; echo "== log"; grep -E "FATAL EXCEPTION|signal [0-9]+ \(|soak: round (0|10|20)$|frame failed|view: [0-9]+ meshes closed|SmallExpedition: .*failed" "$OUT/$N-soak.log" | cut -c1-170 | sort | uniq -c | sort -rn | head -14; }
# 1 "other": another app comes to the front and the game is called back: it must have held, and stand in its menu.
# 2 "home": the Home button; the system asks "Back to Home", Confirm is pressed as an accessibility action.
# Not the sleep button: the emulator does not wake again (seen 2026-12-24), and all later runs play to a dark screen.
leave() {
  begin "$1" leave; wait_for "leave: ready" 90 || { $A logcat -d > "$OUT/$N-leave.log"; return; }
  local how
  for how in home sleep; do   # the app's own names for rounds 1 and 2
    echo "== $how"; sleep 3
    if [ $how = home ]; then $A shell am start -a android.settings.SETTINGS | tail -1
    else $A shell input keyevent 3; sleep 3; pico-cli interact act --package com.picoxr.systemui --text Confirm --action click --format json 2>&1 | head -c 600; echo; fi
    sleep 6; $A exec-out screencap -p > "$OUT/$N-$how-away.png"; $A shell dumpsys activity activities | grep -E "ResumedActivity" | head -3
    front; sleep 3; $A exec-out screencap -p > "$OUT/$N-$how-back.png"
    wait_for "leave: round $how" 25; done
  $A logcat -d > "$OUT/$N-leave.log"; grep -E " [IWE] SmallExpedition: (app:|menu:|held|leave:|quit|built|.*failed)|FATAL EXCEPTION|signal [0-9]+ \(" "$OUT/$N-leave.log" | cut -c1-230; }
N=0
for job in "$@"; do N=$((N + 1)); K=${job%%:*}; echo "--- $N $job"; $K "${job#*:}" 2>&1 | tee "$OUT/$N-$K.txt"; done
