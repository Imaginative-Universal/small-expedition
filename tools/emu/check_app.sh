#!/usr/bin/env bash
# Emulator check of one app: takes the shared lock, starts a fresh eyrie_62, installs, launches with autoplay,
# saves screenshots and a clip under shots/<app>/, then stops the emulator and empties the lock.
#   bash tools/emu/check_app.sh <name for shots/> [record seconds, default 30]
#   ALSO="<name>:<seconds>:<flag file>" ... runs the app a second time in the same emulator session (one boot, not two),
#   with one more flag file set, into shots/<name>/. FLAG=<flag file> sets one for the first run.
#   PLACE="-0.5 2.0 0.20 0" walks there before the launch: metres right, forward, down, degrees turned right (this one: seated
#   before the bed, which then carries the mountain; tools/studio/extra.sh survey finds such places). The film begins before the launch.
#   WIDE="0.5 0.1" steps the camera back (m) and up (m) once the climb has started; ALSO_WIDE does so for the second run.
set -u
export MSYS_NO_PATHCONV=1
APP=$1; SECS=${2:-30}
cd "$(dirname "$0")/../.."
ROOT=$PWD; [ -f "shots/.skip-$APP" ] && { rm -f "shots/.skip-$APP"; echo "skipped: shots/.skip-$APP was there"; exit 0; }  # to take a queued run back
OUT=$ROOT/shots/$APP; mkdir -p "$OUT"; WOUT=$(cygpath -w "$OUT")
PKG=com.jamesashley.expedition
APK=${APK:-$ROOT/app/build/outputs/apk/debug/app-debug.apk}
L=/d/Source/Repos/.emu-lock
TAG="expedition-pico: check $(date '+%F %H:%M')"
W0=$(date +%s); H=""; until [ -z "$(cat $L)" ]; do [ "$(cat $L)" = "$H" ] || { H=$(cat $L); echo "lock held: $H"; }; sleep 2; done
echo "lock waited: $(( $(date +%s) - W0 )) s"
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
$A logcat -G 64M
play() { # <name> <seconds> <flag file or nothing> <WIDE or nothing>
  local APP=$1 SECS=$2 OUT=$ROOT/shots/$1 WIDE=${4:-}; mkdir -p "$OUT"
  [ -n "${3:-}" ] && $A shell touch /sdcard/Android/data/$PKG/files/$3
  # On a busy PC the emulator's Home hangs at boot, is killed and opened again over the game: then launch once more.
  $A logcat -c; rm -f "$OUT/rec.txt"
  if [ -n "${PLACE:-}" ]; then
    for i in 1 2; do pico-cli capture camera move --ttl 3600 -d emulator-5554 --intent-json "$(python -I -c '
import json,sys
r,f,d,t=map(float,sys.argv[1:5]); tilt=float(sys.argv[5]); s=[]
for a,b,v in(("right","left",r),("forward","backward",f),("down","up",d)):
    if abs(v)>.005: s.append({"kind":"move","direction":a if v>0 else b,"distanceMeters":round(abs(v),2)})
s.append({"kind":"in-place","horizontalDegrees":int(t),"verticalDegrees":-int(tilt),"durationMs":300})
print(json.dumps({"version":1,"steps":s}))' $PLACE ${TILT:-12})" --format json > "$OUT/camera.json" 2>&1 && break; sleep 3; done
  fi
  ( sleep 4; for try in 1 2 3; do
    $A logcat -d | grep ScreenRecorder >> "$OUT/rec.txt"; $A logcat -c
    $A shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
    sleep ${try/1/3}
    $A logcat -d | grep -q "START u0 .*category.HOME" || break
    echo "Home opened over the game (launch $try)"; $A shell am force-stop $PKG; sleep 12
  done ) & local LAUNCH=$!
  # WIDE="<metres back> <metres up>": once the mountain stands, step the camera back so that the camp is in the picture
  # (after arcana-lab's film_wide.sh). The layout is placed round the head where the climb began, so it stays put.
  if [ -n "${WIDE:-}" ]; then (
    read -r BACK UP <<< "$WIDE"
    for i in $(seq 1 60); do $A logcat -d | grep -q "climb: expedition" && break; sleep 0.5; done
    PLAN="{\"version\":1,\"steps\":[{\"kind\":\"move\",\"direction\":\"backward\",\"distanceMeters\":$BACK},{\"kind\":\"move\",\"direction\":\"up\",\"distanceMeters\":$UP}]}"
    pico-cli capture camera move --ttl 3600 -d emulator-5554 --intent-json "$PLAN" --format json > "$OUT/camera.json" 2>&1
  ) & elif [ -z "${PLACE:-}" ] && [ -n "${TILT:-12}" ] && [ "${TILT:-12}" != 0 ]; then (
    # As a player would: the head bent down a little, so that the camp is in the picture too. TILT=0: level.
    sleep 6; pico-cli capture camera move --ttl 3600 -d emulator-5554 --intent-json "{\"version\":1,\"steps\":[{\"kind\":\"in-place\",\"horizontalDegrees\":0,\"verticalDegrees\":-${TILT:-12}}]}" --format json > "$OUT/camera.json" 2>&1
  ) & fi
  # The film ends when the player's hands are through, not when its time is up.
  ( E=$(( $(date +%s) + SECS )); while [ $(date +%s) -lt $E ]; do sleep 6
      $A logcat -d | grep -qE "autoplay: step 32 |autoplay: done|soak: done" && { sleep 3; $A shell pkill -INT screenrecord; break; }; done ) & local WATCH=$!
  pico-cli capture record -d emulator-5554 -o "$(cygpath -w "$OUT/raw.mp4")" --replace -t $SECS 2>&1 | tail -3
  kill $WATCH 2>/dev/null
  # A long recording that ends a little early is kept beside its place, as .raw.mp4.*.partial: it is good enough, do not play again.
  if [ ! -f "$OUT/raw.mp4" ]; then PART=$(ls -S "$OUT"/.raw.mp4.*.partial 2>/dev/null | head -1); [ -n "$PART" ] && [ "$(stat -c %s "$PART")" -gt 5000000 ] && mv "$PART" "$OUT/raw.mp4"; fi
  [ -f "$OUT/raw.mp4" ] || { sleep 3; pico-cli capture record -d emulator-5554 -o "$(cygpath -w "$OUT/raw.mp4")" --replace -t $SECS 2>&1 | tail -3; }
  wait $LAUNCH 2>/dev/null
  { cat "$OUT/rec.txt" 2>/dev/null; $A logcat -d; } > "$OUT/logcat.txt"
  pico-cli capture camera reset -d emulator-5554 >/dev/null 2>&1
  local PID=$($A shell pidof $PKG | tr -d '\r')
  grep -E "^[0-9-]+ [0-9:.]+ +${PID:-x} +${PID:-x} I " "$OUT/logcat.txt" | grep -E "built|frames|autoplay|did not|failed" | cut -c1-160 | head -60
  grep -E "FATAL EXCEPTION|AndroidRuntime: (java|Caused|	at com.jamesashley)" "$OUT/logcat.txt" | head -20
  $A shell am force-stop $PKG >/dev/null 2>&1
  [ -n "${3:-}" ] && $A shell rm -f /sdcard/Android/data/$PKG/files/$3
}
play "$APP" "$SECS" "${FLAG:-}" "${WIDE:-}"
for more in ${ALSO:-}; do IFS=: read -r N2 S2 F2 <<< "$more"; play "$N2" "$S2" "$F2" "${ALSO_WIDE:-}" < /dev/null; done
trap - EXIT; release  # the emulator and the lock go free before the clips are cut
bash tools/emu/clip.sh "$APP"; echo "clip: $OUT/$APP.mp4"
for more in ${ALSO:-}; do N2=${more%%:*}; bash tools/emu/clip.sh "$N2"; echo "clip: $ROOT/shots/$N2/$N2.mp4"; done
exit 0
