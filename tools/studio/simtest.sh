#!/usr/bin/env bash
# Folders named sdk/ are left out: they need the SDK. app/src/pc/java holds what only a PC can compile (java.awt renderers and
# the tests that use them); Gradle does not look there.
# Compiles sim/, levels/ and terrain/ (plain Kotlin all three) and their tests with Android Studio's own Kotlin compiler and runs them on the JVM: seconds, no Gradle, no
# shared lock, and nothing else in the app has to compile. Gradle's :app:testDebugUnitTest stays the official result.
#   bash tools/studio/simtest.sh            all tests
#   bash tools/studio/simtest.sh RopeTest [terrain.MassifTest ...]   only these classes (package sim unless given)
#   ONLY="sim levels" bash tools/studio/simtest.sh   leaves out a folder that does not compile just now
#   SKIP="MarksTest" ONLY="sim figure" ...   leaves out one test file that needs what only Gradle can compile
set -u
export MSYS2_ARG_CONV_EXCL='*'  # Git Bash rewrote the class path: JUnit was not found and no test ran
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J=$(git rev-parse --show-toplevel)/tools/studio/java.sh; K="$AS/plugins/Kotlin/kotlinc/lib"
M=$(cygpath -m ~/.gradle/caches/modules-2/files-2.1)
JU=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/junit/junit -name 'junit-4.13.2.jar' | head -1)")
HA=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core -name 'hamcrest-core-1.3.jar' | head -1)")
OUT=build/simtest${SIM_OUT:+-$SIM_OUT};  # SIM_OUT=<name>: your own folder, when two run at once
 mkdir -p $OUT/classes
DIRS=${ONLY:-sim levels terrain}
SRC=$(for d in $DIRS; do for k in main test pc; do find app/src/$k/java/com/jamesashley/expedition/$d -name '*.kt' -not -path '*/sdk/*' 2>/dev/null; done; done)
for x in ${SKIP:-}; do SRC=$(echo "$SRC" | grep -v "/$x\.kt$"); done
find $OUT/classes -name '*.class' -delete
"$J" -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -cp "$K/kotlin-stdlib.jar;$JU;$HA" -d $OUT/classes $SRC || { echo "SIM: DOES NOT COMPILE"; exit 1; }
if [ $# -gt 0 ]; then T=; for t in "$@"; do case $t in *.*) T="$T com.jamesashley.expedition.$t";; *) T="$T com.jamesashley.expedition.sim.$t";; esac; done
else T=$(for k in test pc; do [ -d app/src/$k/java ] && (cd app/src/$k/java && for d in $DIRS; do find com/jamesashley/expedition/$d -name '*Test.kt' -not -path '*/sdk/*' 2>/dev/null; done); done | sed 's/\.kt$//; s#/#.#g'); fi
[ -z "$T" ] && { echo "SIM: compiles; NO TESTS FOUND"; exit 0; }
# In PARTS processes at once (3 unless given; 1 for one class): each test class runs whole in one of them. All must finish and pass.
N=${PARTS:-3}; set -- $T; [ $# -lt $N ] && N=$#
big() { for c in "$@"; do p=${c//./\/}; echo "$(cat app/src/test/java/$p.kt app/src/pc/java/$p.kt 2>/dev/null | wc -c) $c"; done | sort -rn | cut -d' ' -f2; }
rm -f $OUT/result-*.txt $OUT/rc-*; k=0; for c in $(big "$@"); do L[$k]="${L[$k]:-} $c"; k=$(( (k + 1) % N )); done
for ((k = 0; k < N; k++)); do ( "$J" -Xmx512m -cp "$OUT/classes;$K/kotlin-stdlib.jar;$JU;$HA" org.junit.runner.JUnitCore ${L[$k]} > $OUT/result-$k.txt 2>&1; echo $? > $OUT/rc-$k ) & done; wait
RC=0; for ((k = 0; k < N; k++)); do [ "$(cat $OUT/rc-$k 2>/dev/null)" = 0 ] && grep -q '^OK (' $OUT/result-$k.txt || RC=1; done
cat $OUT/result-*.txt > $OUT/result.txt
grep -vE "^\s+at (org.junit|java.base|jdk.internal)" $OUT/result.txt | grep -vE "^(OK \(|Tests run)" | head -${LINES_MAX:-80}
# Last, so that no list of lines can hide them.
grep -hE "^[0-9]+\) " $OUT/result-*.txt; grep -hE "^(OK \(|Tests run)" $OUT/result-*.txt | sed -E 's/^OK \(([0-9]+) tests?\)/\1 0/; s/^Tests run: ([0-9]+), +Failures: ([0-9]+)/\1 \2/' | awk -v n=$N -v rc=$RC '{t += $1; f += $2; p++} END {print "SIM: " t+0 " tests, " f+0 " failed, " p+0 " of " n " parts finished" (rc == 0 ? ", OK" : ", NOT OK")}'
exit $RC
