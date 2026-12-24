#!/usr/bin/env bash
# One foreground Gradle run, logged. Waits while any other java.exe Gradle runs on this PC; never stops one.
#   bash tools/studio/build.sh "<why>" [gradle tasks, default :app:assembleDebug]
# Run it in the FOREGROUND with a 600000 ms timeout. Adds one line to production/experiment-log.md.
set -u
cd "$(dirname "$0")/../.."
WHY=$1; shift; TASKS=${*:-:app:assembleDebug}
LOG=production/experiment-log.md
others() { powershell.exe -NoProfile -Command "(Get-CimInstance Win32_Process -Filter \"name='java.exe'\" | Where-Object { \$_.CommandLine -match 'gradle' }).Count" | tr -d '\r'; }
W0=$(date +%s)
while n=$(others); [ -n "$n" ] && [ "$n" != "0" ]; do
  [ $(( $(date +%s) - W0 )) -gt 420 ] && { echo "still waiting for another Gradle after 7 min: run again"; echo "- $(date +%H:%M) Waited $(( $(date +%s) - W0 )) s for another Gradle, gave up this try ($WHY)" >> $LOG; exit 75; }
  sleep 5; done
WAIT=$(( $(date +%s) - W0 ))
pwsh -NoProfile -File tools/gradle/unsuspend.ps1 -Seconds 600 >/dev/null 2>&1 & UN=$!
T0=$(date +%s); mkdir -p build
JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew.bat --no-daemon --no-watch-fs "-Pkotlin.compiler.execution.strategy=in-process" $TASKS > build/last-gradle.log 2>&1; RC=$?
kill $UN 2>/dev/null
R=OK; [ $RC -ne 0 ] && R=FAILED
echo "- $(date +%H:%M) Gradle $TASKS: $R, $(( $(date +%s) - T0 )) s (waited $WAIT s for other builds) - $WHY" >> $LOG
grep -E "^e: |error:|FAILED|BUILD|tests completed|What went wrong" build/last-gradle.log | head -60
exit $RC
