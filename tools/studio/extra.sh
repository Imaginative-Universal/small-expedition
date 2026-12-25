#!/usr/bin/env bash
# Checks that the autoplay pictures cannot make, in one emulator session (one boot): the memory over 40 restarts, and
# leaving the app. Takes and frees the shared lock as tools/emu/check_app.sh does. Start it in the BACKGROUND.
#   bash tools/studio/extra.sh <name> soak:<apk> [soak:<apk> ...] [leave:<apk>] [idle:<apk>] [cards:<apk>] [survey:<apk>]
# Writes shots/<name>/: <n>-soak.txt (memory at rounds 0, 20, 40), <n>-leave.txt, their logs and pictures.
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
  $A shell "mkdir -p $FILES; rm -f $FILES/soak $FILES/cards $FILES/leave $FILES/start3 $FILES/dusk $FILES/survey $FILES/offers; touch $FILES/autoplay $FILES/$2"
  $A logcat -G 16M; $A logcat -c; front; }
memory() { echo "== round $1"; $A shell dumpsys meminfo $PKG | grep -E "^ *(Native Heap|Dalvik Heap|Gfx dev|EGL mtrack|GL mtrack|Unknown|TOTAL)  |TOTAL PSS|Graphics:|Native Heap:"
  $A shell "ps -A -o RSS,NAME --sort=-RSS" | head -9
  echo "runtime process: $($A shell dumpsys meminfo com.pico.spatial.runtime | grep -E 'TOTAL PSS' | tr -s ' ')"; }
# The control: the same build left alone in its climb for as long as a soak takes. What grows here is not the restarts.
idle() {
  begin "$1" none; $A shell rm -f $FILES/autoplay; wait_for "title: ready" 60; sleep 10; local r
  for r in 0 20 40; do memory "$r (nothing restarted)"; [ $r = 40 ] || sleep 45; done
  $A logcat -d > "$OUT/$N-idle.log"; }
soak() {
  begin "$1" soak; local r
  for r in 0 20 40; do wait_for "soak: round $r\$" 100 || break; sleep 4; memory $r; done
  $A logcat -d > "$OUT/$N-soak.log"; echo "== log"; grep -E "FATAL EXCEPTION|signal [0-9]+ \(|soak: round (0|20|40)$|frame failed|view: [0-9]+ meshes closed|SmallExpedition: .*failed" "$OUT/$N-soak.log" | cut -c1-170 | sort | uniq -c | sort -rn | head -14; }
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
# Every card in every state, one picture each: shots/<name>/card-<nn>-<card>.png.
cards() {
  begin "$1" cards; local n=0 c
  while c=$($A logcat -d | grep -F "SmallExpedition" | grep -oE "cards: ($n [a-z0-9-]+|done)" | tail -1); do
    [ "$c" = "cards: done" ] && break
    if [ -n "$c" ]; then sleep 1.5; $A exec-out screencap -p > "$OUT/card-$(printf %02d $n)-${c##* }.png"; n=$((n + 1)); W=0; else W=$((${W:-0} + 1)); [ $W -gt 160 ] && { echo "TIMED OUT at card $n"; break; }; sleep 0.5; fi; done
  $A shell rm -f $FILES/cards; $A logcat -d > "$OUT/$N-cards.log"; echo "$n cards"; grep -E "FATAL EXCEPTION|SmallExpedition: .*failed" "$OUT/$N-cards.log" | head; }
# Where the mountain would stand, asked of the game itself: one launch with the flag file `survey` tries 90 places in the emulator's room, each
# with the eye as at launch and seated, each facing four ways (play/RoomSurfaces.kt), and names up to four with a real top, each on other furniture, and two walls. Then one launch at the
# launch place and at each of those: the camp put down, with a picture of the climb, one from above, and the checks of play/Checks.kt that the
# flag file `offers` asks for; facing a wall, the flag file `suggest` instead. Writes <n>-survey-map.txt (every place) and stand-<n>-<place>.log, -offer-<on>.png, -climb.png, -down.png.
steps() { # <right> <forward> <down> <turned right> -> the camera's plan
  awk -v r="$1" -v f="$2" -v d="$3" -v t="$4" 'function m(w,v){ if (v<0) { v=-v; w=o[w] } if (v>0.005) s=s (s?",":"") sprintf("{\"kind\":\"move\",\"direction\":\"%s\",\"distanceMeters\":%.2f}",w,v) }
    BEGIN { o["right"]="left"; o["forward"]="backward"; o["down"]="up"; m("right",r); m("forward",f); m("down",d)
      if (t!=0) s=s (s?",":"") sprintf("{\"kind\":\"in-place\",\"horizontalDegrees\":%d,\"verticalDegrees\":0,\"durationMs\":300}",t); print s }'; }
camera() { # <plan> <where to log>; the pose stream is sometimes not up yet: once more, then say so
  local i; for i in 1 2; do pico-cli capture camera move -d emulator-5554 --intent-json "{\"version\":1,\"steps\":[$1]}" --format json > "$2" 2>&1 < /dev/null && return 0; sleep 3; done; echo "CAMERA DID NOT MOVE: $(head -c 200 "$2")"; return 1; }
survey() {
  local n=0 name plan expect map="$OUT/$N-survey-map.txt" i on
  begin "$1" survey; $A shell rm -f $FILES/autoplay
  $A shell am force-stop $PKG; $A logcat -c; front
  wait_for "survey: all done" 600 || { $A logcat -d > "$OUT/$N-survey.log"; $A shell rm -f $FILES/survey; return 1; }
  $A logcat -d > "$OUT/$N-survey.log"; $A pull $FILES/room.f32 "$OUT/$N-room.f32" > /dev/null; $A shell rm -f $FILES/survey $FILES/room.f32
  grep -F SmallExpedition "$OUT/$N-survey.log" | grep -oE "survey: .*" > "$map"; grep -E "done|survey: go" "$map"
  { echo "launch|"; sed -nE 's/^survey: go ([a-z-]+) right (-?[0-9.]+) forward (-?[0-9.]+) down (-?[0-9.]+) turned (-?[0-9]+) expect (.*)$/\1|\2 \3 \4 \5|\6/p' "$map" | tr -d '\r'; } > "$OUT/$N-places.txt"
  while IFS='|' read -r name plan expect <&3; do
    n=$((n + 1)); $A shell am force-stop $PKG; pico-cli capture camera reset -d emulator-5554 >/dev/null 2>&1; sleep 1
    echo "== $n $name ($plan) expected: ${expect:-whatever is there}"
    [ -z "$plan" ] || camera "$(steps $plan)" "$OUT/stand-$n-$name.json" || continue
    $A shell "rm -f $FILES/soak $FILES/cards $FILES/leave $FILES/gaze $FILES/suggest $FILES/survey $FILES/offers; touch $FILES/autoplay $FILES/only1 $FILES/$(case $name in *-wall) echo suggest;; *) echo offers;; esac)"
    $A logcat -c; front
    # The offers stand 2.5 s each: a picture of each as its line comes.
    local shot=""; for i in $(seq 1 240); do
      on=$($A logcat -d | grep -F SmallExpedition | grep -oE "check: offer (Top|Wall)" | tail -1); on=${on##* }
      [ -n "$on" ] && [ "$on" != "$shot" ] && { $A exec-out screencap -p > "$OUT/stand-$n-$name-offer-$on.png"; shot=$on; }
      says "climb: expedition" && break; sleep 0.5; done
    says "climb: expedition" || echo "TIMED OUT waiting for the climb"
    sleep 9; $A exec-out screencap -p > "$OUT/stand-$n-$name-climb.png"
    camera '{"kind":"in-place","horizontalDegrees":0,"verticalDegrees":-25,"durationMs":300}' "$OUT/down.json"; sleep 1
    $A exec-out screencap -p > "$OUT/stand-$n-$name-down.png"
    $A logcat -d > "$OUT/stand-$n-$name.log"; grep -F SmallExpedition "$OUT/stand-$n-$name.log" | grep -E "place: put|climb: expedition|mountain: exp|camp: (suggests|placed)|autoplay: (step|STUCK|4)|room: worst" | cut -c30-330
    grep -F "FATAL EXCEPTION" "$OUT/stand-$n-$name.log"
  done 3< "$OUT/$N-places.txt"
  $A shell rm -f $FILES/only1 $FILES/offers $FILES/suggest $FILES/autoplay; pico-cli capture camera reset -d emulator-5554 >/dev/null 2>&1; }
N=0
for job in "$@"; do N=$((N + 1)); K=${job%%:*}; echo "--- $N $job"; $K "${job#*:}" 2>&1 | tee "$OUT/$N-$K.txt"; done
