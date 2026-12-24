#!/usr/bin/env bash
# One emulator run through tools/emu/check_app.sh, logged. Start it as a BACKGROUND command, after a build.
#   bash tools/studio/run.sh <name> <record seconds> "<why>"
set -u
cd "$(dirname "$0")/../.."
N=$1; S=$2; WHY=$3; LOG=production/experiment-log.md
T0=$(date +%s); mkdir -p shots/$N
export ALSO=${ALSO:-} FLAG=${FLAG:-}
for d in "$N" ${ALSO%%:*}; do mkdir -p "shots/$d"; : > "shots/$d/logcat.txt"
  echo "$(git log -1 --format=%h -- app kit)$(git diff --quiet HEAD -- app kit || echo " with uncommitted changes")" > "shots/$d/commit.txt"; done  # an old log must not pass for this run's
bash tools/emu/check_app.sh "$N" "$S" > shots/$N/run.log 2>&1; RC=$?
HELD=$(grep -oE "lock waited: [0-9]+" shots/$N/run.log | grep -oE "[0-9]+$")
sum() { # <name>: steps, stuck steps, crashes, exceptions caught by the kit
  local F=shots/$1/logcat.txt; [ -s "$F" ] || { echo "NO LOG"; return; }
  echo "autoplay steps [$(grep -oE "autoplay: step [0-9]+" $F | grep -oE "[0-9]+$" | sort -nu | tr '\n' ' ')]; stuck $(grep -c "autoplay: STUCK" $F); crashes $(grep -A3 "FATAL EXCEPTION" $F | grep -c "Process: com.jamesashley.expedition"); caught $(grep -cE "(frame|build|chapter|paused|tap).* failed" $F)$(grep " I SmallExpedition: menu:" $F | tail -1 | grep -q "menu: open" && echo "; ENDED PAUSED")$(grep -q "autoplay: step 33 " $F && ! grep -q "bar: .restart. pressed .* ignored" $F && echo "; STEP 33 EMPTY: its press never arrived")"; }
echo "- $(date +%H:%M) Emulator run '$N' (${S} s): exit $RC, $(( $(date +%s) - T0 )) s in all, ${HELD:-?} s waiting for the lock; $(sum $N)${ALSO:+; then '${ALSO%%:*}': $(sum ${ALSO%%:*})} - $WHY" >> $LOG
tail -40 shots/$N/run.log; echo "$N: $(sum $N)"; [ -n "${ALSO:-}" ] && echo "${ALSO%%:*}: $(sum ${ALSO%%:*})"
exit $RC
