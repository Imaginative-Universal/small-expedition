#!/usr/bin/env bash
# Frame rate of chosen chapters' autoplay on the headset, about 25 s each:
#   bash tools/emu/headset_perf.sh [chapter ...]     (default 3 5, the heavy ones: You, Dojo)
# SECS=55 measures longer, to follow the autoplay into the next chapter.
# Starts each chapter by writing the saved chapter (debug build, run-as). Takes the headset lock and stops if someone
# is wearing the headset. Puts the player's own save back at the end. Results: shots/perf/ch<N>.txt and ch<N>_log.txt.
H=${HEADSET:?set HEADSET to the adb address of your headset}; export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/../.." || exit 1
P=com.jamesashley.expedition; F=/sdcard/Android/data/$P/files; X=shared_prefs/save.xml
LOCK=../.headset-lock; TAG="expedition-pico: perf $(date '+%F %H:%M')"; mkdir -p shots/perf
sh_() { adb -s "$H" shell "$@"; }
worn() { [ "$(sh_ getprop sys.pxr.hmd.wear_status | tr -d '\r')" = "near" ]; }
[ "$(adb -s "$H" get-state 2>/dev/null | tr -d '\r')" = "device" ] || { echo "headset not connected"; exit 1; }
worn && { echo "someone is wearing the headset: not started"; exit 2; }
mkdir "$LOCK" 2>/dev/null || { echo "headset locked by: $(cat $LOCK/owner.txt)"; exit 1; }
echo "$TAG" > $LOCK/owner.txt
OLD=$(sh_ "run-as $P cat $X 2>/dev/null" | base64 -w0)
put() { sh_ "run-as $P sh -c 'mkdir -p shared_prefs; echo $1 | base64 -d > $X'"; }
finish() {
  sh_ "am force-stop $P; rm -f $F/autoplay"
  if [ -n "$OLD" ]; then put "$OLD"; else sh_ "run-as $P rm -f $X"; fi
  [ "$(cat $LOCK/owner.txt)" = "$TAG" ] && rm -f $LOCK/owner.txt && rmdir $LOCK && echo "headset lock released"
}
trap finish EXIT
for c in ${@:-3 5}; do
  worn && { echo "someone is wearing the headset: stopped before chapter $c"; exit 2; }
  sh_ "am force-stop $P"
  put "$(printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><int name="chapter" value="%s" /></map>\n' "$c" | base64 -w0)"
  sh_ "mkdir -p $F; touch $F/autoplay; logcat -c; monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1"
  ok=0; for i in $(seq 1 24); do adb -s "$H" logcat -d 2>/dev/null | grep -q "chapter $c .* built in" && { ok=1; break; }; sleep 0.5; done
  echo "=== chapter $c"
  if [ $ok = 1 ]; then timeout $((${SECS:-20} + 20)) pico-cli perf live run --device "$H" --package "$P" -t ${SECS:-20} > "shots/perf/ch$c.txt" 2>&1; else echo "never built"; fi
  adb -s "$H" logcat -d > "shots/perf/ch${c}_log.txt" 2>/dev/null
  [ $ok = 1 ] || continue
  grep -oE "SPR FPS: [0-9.]+ " "shots/perf/ch$c.txt" | awk '{v=$3; n++; t+=v; if(min==""||v<min)min=v} END{if(n)printf "display fps: mean %.1f, lowest %s, %d samples\n",t/n,min,n; else print "no display fps read"}'
  grep -oE "GPU: [0-9.]+%  *\|" "shots/perf/ch$c.txt" | tr -d '%|' | awk '{n++; t+=$2; if($2>max)max=$2} END{if(n)printf "gpu: mean %.0f%%, highest %.0f%%\n",t/n,max}'
  grep -E "built in|frames: worst|FATAL|failed|dyn:|Timed out waiting" "shots/perf/ch${c}_log.txt" | grep -E "SmallExpedition|Timed out" | cut -c7-190
done
