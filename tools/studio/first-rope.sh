#!/usr/bin/env bash
# Clumsy hands at their first rope on the PC (app/src/pc/.../play/FirstRope.kt), through the pinch code, Grabber and simulation that
# ship. Compiles these over the last Gradle build, so a change to them counts at once; build first if other files have changed.
# Every group (expedition, kind of people, way) is a process of its own, one after the other (JOBS=4: four at a time, only when the PC is free). Exit code 0 only if every one of them finished and passed.
#   SIM=<folder>: the simulation from there, when somebody is changing it.
#   NOLESSON=1: nothing is learned.   LEARNED=44: what the hands before this player taught, mm.   KINDER=1: with the rule for lost hands that is proposed.
#   BREAKS=0: the system's pinch never breaks off by itself.   SHUT="25 35": how near the tips come as the tracker sees them, mm
#   WHO="near" WAYS="Lap Both": only these.   WHO=owner: the owner's hands as the headset logged them.   POKE=take: a fingertip in a ball takes what is there, as before 2026-12-24.
#   RAISED=1: everybody pinches at the raised end of the rope, nobody at the ring.
#   BUILD=<folder with app and kit>: the classes from there instead of the last Gradle build's.
#   EACH=<file>: one line for every person, to compare two runs with diff.
#   LEVELS=1 bash tools/studio/first-rope.sh   before a commit (about a minute)      ROPES=100 LEVELS="1 2"   fewer      STORY="1 Fingers 17 near"   one, line by line
#   WHAT=Outcrop: how often a room has a place for an outcrop (no part of the game)
#   WHAT=PalmThird: hands of many kinds (small, stiff, shaking, tilted) on expedition 3
#   WHAT=LookStart: people at the guided look round the room, with and without wanting the six
#   WHAT=PalmStart: the people at the start instead (tools/studio/palm-start.sh)
set -u; export MSYS2_ARG_CONV_EXCL='*'
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="bash tools/studio/java.sh"; K="$AS/plugins/Kotlin/kotlinc/lib"; G=~/.gradle/caches/modules-2/files-2.1
WHAT=${WHAT:-FirstRopeTest}; W=build/first-rope; mkdir -p $W/lib
# A folder for this run alone, so that two lanes can play at the same time; what is left of runs older than a day goes.
T0=$SECONDS; RUN=$W/run-$$; mkdir -p $RUN/classes; find $W -maxdepth 1 \( -name 'run-*' -o -name 'build-*' -o -name 'classes-*' \) -mmin +1440 -exec rm -rf {} + 2>/dev/null
jobs_end() { local p; p=$(jobs -p); [ -n "$p" ] && kill $p 2>/dev/null; rm -rf $RUN/classes; }
trap jobs_end EXIT; trap 'exit 130' INT TERM
jar() { cygpath -m "$(find $G/$1 -name "$2" 2>/dev/null | sort | tail -1)"; }
aar() { [ -s $W/lib/$1.jar ] || { unzip -p "$(find $G/$2 -name "$3" | sort | tail -1)" classes.jar > $RUN/$1.jar && mv -f $RUN/$1.jar $W/lib/$1.jar; }; }
V=$(sed -nE 's/^spatialBom *= *"([^"]+)".*/\1/p' gradle/libs.versions.toml)
for m in core sense tracking foundation; do aar $m com.pico.spatial.$m "$m-$V.aar"; done
aar compose androidx.compose.runtime/runtime-android "runtime.aar"
JU=$(jar junit/junit junit-4.13.2.jar); HA=$(jar org.hamcrest hamcrest-core-1.3.jar); CO=$(jar androidx.collection "collection-jvm-*[0-9].jar")
# A copy of the build's classes, kept under the time of the build and taken only while they are whole: somebody else's Gradle empties the folder as it begins.
mark() { stat -c %Y app/build/tmp/kotlin-classes/debug/com/jamesashley/expedition/App.class kit/build/tmp/kotlin-classes/debug/com/jamesashley/expedition/kit/Kit.class 2>/dev/null | tr '\n' '-'; }
M=$(mark); D=$W/build-$M
if [ "$(tr -cd - <<<"$M" | wc -c)" = 2 ] && [ ! -d $D ]; then
  mkdir -p $RUN/copy; cp -rp app/build/tmp/kotlin-classes/debug $RUN/copy/app && cp -rp kit/build/tmp/kotlin-classes/debug $RUN/copy/kit
  [ "$(mark)" = "$M" ] && { mv -T $RUN/copy $D 2>/dev/null || true; }
fi
[ -d $D/app ] && [ "$(tr -cd - <<<"$M" | wc -c)" = 2 ] || D=$(ls -dt $W/build-*- 2>/dev/null | head -1)
D=${BUILD:-$D}
[ -n "$D" ] && [ -d $D/app ] && [ -d $D/kit ] || { echo "FIRST ROPE: no classes of the app; run tools/studio/build.sh first, or wait for the build that is on"; exit 1; }
[ -n "${BUILD:-}" ] || touch $D; B="$D/app;$D/kit"
L="$(ls $W/lib/*.jar | tr '\n' ';')$CO;$(cygpath -m ~/AppData/Local/Android/Sdk/platforms/android-35/android.jar);$K/kotlin-stdlib.jar;$K/kotlinx-coroutines-core-jvm.jar;$JU;$HA"
S=app/src/main/java/com/jamesashley/expedition; P=app/src/pc/java; KP=kit/src/main/java/com/jamesashley/expedition/kit
SRC=($KP/platform/{Hands,HandRig,SystemPinch,TipLesson}.kt $KP/PickTargets.kt ${SIM:-$S/sim} $S/play/Grabber.kt $S/play/{CampPlacer,Lift,Furniture}.kt $S/play/Palms.kt $P/stubs $P/com/jamesashley/expedition/play/{FirstRope,FirstRopeTest,PalmStart,PalmThird,LookStart,Outcrop}.kt)
# Compiled once, and not again while neither these files nor the build has changed (one after the other: palm-start.sh, the same commit once more).
key() { { echo "$D"; stat -c %Y $D/app/com/jamesashley/expedition/App.class; find "${SRC[@]}" -name '*.kt' | sort | xargs cat; } | sha1sum | cut -c1-16; }
X=$W/classes-$(key)
if [ ! -s $X/whole ]; then
  $J -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name app_debug -Xfriend-paths=${B/;/,} -cp "$B;$L" -d $RUN/classes "${SRC[@]}" || { echo "FIRST ROPE: DOES NOT COMPILE"; exit 1; }
  # Kept only if nobody changed a file meanwhile; this run plays its own copy either way.
  [ "$W/classes-$(key)" = "$X" ] && [ ! -d $X ] && { cp -r $RUN/classes $RUN/keep && echo yes > $RUN/keep/whole && mv -T $RUN/keep $X 2>/dev/null; }
  C=$RUN/classes
else C=$X; touch $X; fi
# core.jar names a class only the headset has; nothing here calls it, so the check for it is off. The code is JUnit's own, not that of a pipe.
play() { $J -Xmx768m -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -cp "$C;$B;$L" org.junit.runner.JUnitCore com.jamesashley.expedition.play.$WHAT; }
if [ -n "${STORY:-}" ] || [ $WHAT = Outcrop ] || [ $WHAT = PalmThird ] || [ $WHAT = LookStart ]; then play 2>&1 | grep -vE "^\s+at (org.junit|java.base|jdk.internal)"; exit ${PIPESTATUS[0]}; fi
PARTS=()
if [ $WHAT = PalmStart ]; then for k in ${KINDS:-Newcomer Tremor Both Lost Turned Closed Idle Pinch Moved Table Wall PinchTable Bed Room Stiff Owner}; do PARTS+=("$k"); done
else for l in ${LEVELS:-1 2 3 4 5 6 7 8}; do for n in ${WHO:-$([ $l = 1 ] && echo near far || echo far)}; do for w in ${WAYS:-Fingers System Both Lap}; do PARTS+=("$l $n $w"); done; done; done; fi
one() { local f=$RUN/$1; PART="${PARTS[$1]}" EACH=${EACH:+$f.each} play > $f.txt 2>&1; echo $? > $f.code; }
echo "compiled after $((SECONDS - T0)) s" >&2
for i in "${!PARTS[@]}"; do while [ "$(jobs -rp | wc -l)" -ge ${JOBS:-1} ]; do wait -n; done; one $i & done; wait
# One table, one verdict: a part without its row, without JUnit's OK or with another code than 0 fails the whole.
bad=0; R=$RUN/result.txt
{ [ $WHAT = PalmStart ] || printf '%s\n' "| Expedition, way | People | First pinch takes the rope | Tied at the first attempt | Within two attempts | Within two attempts and 12 s | Median s | 95th s | Never |" "|---|---|---|---|---|---|---|---|---|"
  for i in "${!PARTS[@]}"; do sed 's/^\.\([|A-Z]\)/\1/' $RUN/$i.txt | grep -E "^\| [0-9]|^[A-Z][A-Za-z]+, [0-9]+ people|^  (all|clouds in or[a-z0-9 ,]*|the camp under the eye, all|expedition [0-9]|nothing offered[a-z ]*): "; done
  for q in ", first attempts lost:" ": tent at" ", not wanted," ", within two attempts" "^seeds "; do echo; for i in "${!PARTS[@]}"; do grep -E -- "$q" $RUN/$i.txt; done; done; echo
} > $R
for i in "${!PARTS[@]}"; do
  if [ "$(cat $RUN/$i.code 2>/dev/null)" != 0 ] || ! grep -q "^OK (1 test)" $RUN/$i.txt || ! grep -qE "^\.?(\| [0-9]|[A-Z][A-Za-z]+, [0-9]+ people)" $RUN/$i.txt; then
    bad=1; echo "FAILED ${PARTS[$i]} (code $(cat $RUN/$i.code 2>/dev/null || echo none)): $(grep -m1 -E "Error|Exception|ComparisonFailure" $RUN/$i.txt || echo "did not finish")" >> $R; fi
done
[ $bad = 0 ] && echo "OK: all ${#PARTS[@]} parts in $((SECONDS - T0)) s" >> $R || echo "FAILED" >> $R
cat $R; cp $R $W/result-$WHAT.txt
if [ -n "${EACH:-}" ]; then for i in "${!PARTS[@]}"; do cat $RUN/$i.each; done > "$EACH"; fi
exit $bad
