#!/usr/bin/env bash
# Compiles sim/ and its tests with Android Studio's own Kotlin compiler and runs them on the JVM: seconds, no Gradle, no
# shared lock, and nothing else in the app has to compile. Gradle's :app:testDebugUnitTest stays the official result.
#   bash tools/studio/simtest.sh            all tests
#   bash tools/studio/simtest.sh RopeTest   one class
set -u
export MSYS2_ARG_CONV_EXCL='*'  # Git Bash rewrote the class path: JUnit was not found and no test ran
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="$AS/jbr/bin/java"; K="$AS/plugins/Kotlin/kotlinc/lib"
M=$(cygpath -m ~/.gradle/caches/modules-2/files-2.1)
JU=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/junit/junit -name 'junit-4.13.2.jar' | head -1)")
HA=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core -name 'hamcrest-core-1.3.jar' | head -1)")
OUT=build/simtest${SIM_OUT:+-$SIM_OUT};  # SIM_OUT=<name>: your own folder, when two run at once
 mkdir -p $OUT/classes
SRC=$(find app/src/main/java/com/jamesashley/expedition/sim app/src/test/java/com/jamesashley/expedition/sim -name '*.kt')
find $OUT/classes -name '*.class' -delete
"$J" -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -cp "$K/kotlin-stdlib.jar;$JU;$HA" -d $OUT/classes $SRC || { echo "SIM: DOES NOT COMPILE"; exit 1; }
if [ $# -gt 0 ]; then T="com.jamesashley.expedition.sim.$1"
else T=$(cd app/src/test/java && find com/jamesashley/expedition/sim -name '*Test.kt' | sed 's/\.kt$//; s#/#.#g'); fi
[ -z "$T" ] && { echo "SIM: compiles; NO TESTS FOUND"; exit 0; }
"$J" -Xmx512m -cp "$OUT/classes;$K/kotlin-stdlib.jar;$JU;$HA" org.junit.runner.JUnitCore $T > $OUT/result.txt 2>&1; RC=$?
grep -vE "^\s+at (org.junit|java.base|jdk.internal)" $OUT/result.txt | head -${LINES_MAX:-80}
exit $RC
