#!/usr/bin/env bash
# One emulator run through tools/emu/check_app.sh, logged. Start it as a BACKGROUND command, after a build.
#   bash tools/studio/run.sh <name> <record seconds> "<why>"
set -u
cd "$(dirname "$0")/../.."
N=$1; S=$2; WHY=$3; LOG=production/experiment-log.md
T0=$(date +%s); mkdir -p shots/$N
bash tools/emu/check_app.sh "$N" "$S" > shots/$N/run.log 2>&1; RC=$?
HELD=$(grep -c "lock held" shots/$N/run.log)
STEPS=$(grep -oE "autoplay: step [0-9]+" shots/$N/logcat.txt 2>/dev/null | grep -oE "[0-9]+$" | sort -nu | tr '\n' ' ')
CRASH=$(grep -A3 "FATAL EXCEPTION" shots/$N/logcat.txt 2>/dev/null | grep -c "Process: com.jamesashley.expedition")
echo "- $(date +%H:%M) Emulator run '$N' (${S} s): exit $RC, $(( $(date +%s) - T0 )) s in all, about $(( HELD * 20 )) s waiting for the lock; autoplay steps [${STEPS}]; crashes $CRASH - $WHY" >> $LOG
tail -25 shots/$N/run.log; echo "STEPS: $STEPS CRASHES: $CRASH"
