#!/usr/bin/env bash
# Tests of the scan and the crossing (play/Furniture.kt, Tour.kt, Crossing.kt) on the PC, compiled over the last Gradle build's classes that
# tools/studio/first-rope.sh keeps in build/first-rope. No Gradle, no emulator. One process at a time.
#   bash tools/studio/across.sh                     all, and after them where the cards stand (tools/studio/cards.sh, some minutes)
#   bash tools/studio/across.sh FurnitureTest       one class of play/, or ContoursTest of view/ (the map lines)
#   BUILD=<folder with app and kit>: the classes from there. ONLY=1: compile, play nothing
#   OUT=<folder>: compiled there and not in build/across; a folder in which another run is at work is never taken
#   JAVA=-Xint: the tests without the compiler, as slow as a slow machine (DenseSearch)
#   LIB="a.jar;b.jar" more libraries
#   ALSO="app/src/main/java/.../X.kt" adds changed files that the build does not have yet
set -u; export MSYS2_ARG_CONV_EXCL='*'
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="bash tools/studio/java.sh"; K="$AS/plugins/Kotlin/kotlinc/lib"; G=~/.gradle/caches/modules-2/files-2.1; W=build/first-rope; OUT=${OUT:-build/across}
D=${BUILD:-$(ls -dt $W/build-*- 2>/dev/null | head -1)}; [ -n "$D" ] && [ -d "$D/app" ] || { echo "ACROSS: no classes; run tools/studio/build.sh, then first-rope.sh once"; exit 1; }
jar() { cygpath -m "$(find $G/$1 -name "$2" 2>/dev/null | sort | tail -1)"; }
L="$(ls $W/lib/*.jar | tr '\n' ';')$(jar androidx.collection 'collection-jvm-*[0-9].jar');$(cygpath -m ~/AppData/Local/Android/Sdk/platforms/android-35/android.jar);$K/kotlin-stdlib.jar;$K/kotlinx-coroutines-core-jvm.jar;$(jar junit/junit junit-4.13.2.jar);$(jar org.hamcrest hamcrest-core-1.3.jar)"
[ -n "${LIB:-}" ] && L="$L;$LIB"
S=app/src/main/java/com/jamesashley/expedition/play; T=app/src/test/java/com/jamesashley/expedition/play; Q=app/src/pc/java/com/jamesashley/expedition/play
# A folder of its own for each run: another run in this one, and it takes a new one. It clears only the files that a run of this script has written there (.wrote), by name.
mkdir -p $OUT; mkdir $OUT/.runs 2>/dev/null || { OUT=$OUT-$$; mkdir -p $OUT/.runs; }; trap 'rmdir "$OUT/.runs" 2>/dev/null' EXIT; echo "ACROSS: in $OUT"
[ -f $OUT/.wrote ] && (cd $OUT && while IFS= read -r f; do rm -f -- "$f"; done < .wrote; rm -f .wrote)
B=$(cd $OUT && find . -type f | sort)
SRC=; for f in $S/{Furniture,Tour,Lead,Tracks,Crossing,Trail,Walk,Lift}.kt $S/../figure/Scouts.kt $S/../view/TourView.kt $T/{Furniture,Tour,Lead,Crossing,Trail,Walk,Lift}Test.kt $T/../view/ContoursTest.kt $Q/DenseRoom.kt $Q/DenseSearch.kt $(for f in ${ALSO:-}; do case $f in */Dense*) ;; *) echo $f;; esac; done); do [ -f $f ] && SRC="$SRC $f"; done
$J -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name app_debug "-Xfriend-paths=$D/app,$D/kit" -cp "$D/app;$D/kit;$L" -d $OUT $SRC app/src/pc/java/stubs ; C=$?
(cd $OUT && find . -type f ! -name .wrote | sort | comm -13 <(echo "$B") - > .wrote); [ $C = 0 ] || { echo "ACROSS: DOES NOT COMPILE"; exit 1; }
[ -n "${ONLY:-}" ] && { echo "ACROSS: compiles ($SECONDS s)"; exit 0; }
EVERY=$#
if [ $# = 0 ]; then set -- $(cd $T && ls {Furniture,Tour,Lead,Crossing,Trail,Walk,Lift}Test.kt 2>/dev/null | sed 's/\.kt//') ContoursTest DenseSearch; fi # the last in the real room of the emulator, as dense as rooms are
RC=0; for c in "$@"; do $J -Xmx700m ${JAVA:-} -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationRemote -cp "$OUT;$D/app;$D/kit;$L" org.junit.runner.JUnitCore com.jamesashley.expedition.$(case $c in Contours*) echo view;; *) echo play;; esac).$c 2>&1 | grep -vE "^\s+at (org.junit|java.base|jdk.internal)"; [ ${PIPESTATUS[0]} = 0 ] || RC=1; done
[ $EVERY = 0 ] && { OUT= bash tools/studio/cards.sh || RC=1; }
[ $RC = 0 ] && echo "ACROSS: OK ($SECONDS s)" || echo "ACROSS: FAILED ($SECONDS s)"; exit $RC
