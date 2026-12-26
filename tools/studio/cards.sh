#!/usr/bin/env bash
# Where the result card, the menu and the hint card stand, on every expedition and on Free Climb mountains
# (app/src/test/.../play/CardSpotTest.kt: four classes, the same ones Gradle's :app:testDebugUnitTest runs). Compiled from the
# sources as they are now (sim, levels, terrain, CardSpot, Grabber, CampPlacer) over the last Gradle build's classes that
# tools/studio/first-rope.sh keeps in build/first-rope. No Gradle, no emulator, nothing deleted. across.sh runs it.
#   bash tools/studio/cards.sh             all four classes, one after the other
#   JOBS=4 bash tools/studio/cards.sh      at once, when the PC is free
#   FREE=200                               so many Free Climb mountains (24)
#   BUILD=<folder with app and kit>        the classes from there
#   OUT=<folder>                           compiled there and not in build/cards-check, which two runs at once would share
set -u; export MSYS2_ARG_CONV_EXCL='*'
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="bash tools/studio/java.sh"; K="$AS/plugins/Kotlin/kotlinc/lib"; G=~/.gradle/caches/modules-2/files-2.1; W=build/first-rope; OUT=${OUT:-build/cards-check}
D=${BUILD:-$(ls -dt $W/build-*- 2>/dev/null | head -1)}; [ -n "$D" ] && [ -d "$D/app" ] || { echo "CARDS: no classes; run tools/studio/build.sh, then first-rope.sh once"; exit 1; }
jar() { cygpath -m "$(find $G/$1 -name "$2" 2>/dev/null | sort | tail -1)"; }
L="$(ls $W/lib/*.jar | tr '\n' ';')$(jar androidx.collection 'collection-jvm-*[0-9].jar');$(cygpath -m ~/AppData/Local/Android/Sdk/platforms/android-35/android.jar);$K/kotlin-stdlib.jar;$K/kotlinx-coroutines-core-jvm.jar;$(jar junit/junit junit-4.13.2.jar);$(jar org.hamcrest hamcrest-core-1.3.jar)"
S=app/src/main/java/com/jamesashley/expedition; T=app/src/test/java/com/jamesashley/expedition/play; mkdir -p $OUT
SRC="$S/play/CardSpot.kt $S/play/Grabber.kt $S/play/CampPlacer.kt $S/play/Lift.kt $S/play/Furniture.kt $(find $S/sim $S/levels $S/terrain -name '*.kt' -not -path '*/sdk/*') $T/CardSpotTest.kt app/src/pc/java/stubs"
# A jar, written anew each time: no folder of old classes to empty.
$J -Xmx900m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name app_debug "-Xfriend-paths=$D/app,$D/kit" -cp "$D/app;$D/kit;$L" -d $OUT/cards.jar $SRC || { echo "CARDS: DOES NOT COMPILE"; exit 1; }
one() { $J -Xmx700m -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -cp "$OUT/cards.jar;$D/app;$D/kit;$L" org.junit.runner.JUnitCore com.jamesashley.expedition.play.$1 > $OUT/$1.txt 2>&1; echo $? > $OUT/$1.code; }
CLASSES="CardSpotTest CardSpotSecondTest CardSpotThirdTest CardSpotFourthTest"
for c in $CLASSES; do : > $OUT/$c.code; while [ "$(jobs -rp | wc -l)" -ge ${JOBS:-1} ]; do wait -n; done; one $c & done; wait
RC=0
for c in $CLASSES; do
  grep -E "^result: |^CardSpot part" $OUT/$c.txt | cut -c1-200
  if [ "$(cat $OUT/$c.code)" != 0 ] || ! grep -q '^OK (1 test)' $OUT/$c.txt; then RC=1; echo "FAILED $c"; grep -E "^   |Error|Exception" $OUT/$c.txt | head -12 | cut -c1-240; fi
done
[ $RC = 0 ] && echo "CARDS: OK ($SECONDS s)" || echo "CARDS: FAILED ($SECONDS s)"; exit $RC
