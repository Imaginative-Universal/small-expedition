#!/usr/bin/env bash
# Seconds a player has a hand above the shoulder, per expedition and height of the mountain (app/src/pc/.../play/Arms.kt says what can be set). Compiles what it needs by itself, no Gradle.
#   bash tools/studio/arms.sh        ROOMS=10 LEVELS="6" EACH=1 bash tools/studio/arms.sh
set -u; export MSYS2_ARG_CONV_EXCL='*'; cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="bash tools/studio/java.sh"; K="$AS/plugins/Kotlin/kotlinc/lib"; O=build/arms/run-$$; mkdir -p $O; trap 'rm -rf "$O"' EXIT
A=app/src/main/java/com/jamesashley/expedition; P=app/src/pc/java/com/jamesashley/expedition
SRC=$(find $A/sim $A/levels $A/terrain $A/figure $P/film $P/bots -name '*.kt' -not -path '*/sdk/*' -not -name '*Test.kt')
# The made-up rooms stand among the simulation's tests.
T="$(grep -rlE '(val FOOT\b|fun randomRoom|class Shelf)' app/src/test/java/com/jamesashley/expedition/sim)"; JU=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/junit/junit -name 'junit-4.13.2.jar' | head -1)")
$J -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -cp "$K/kotlin-stdlib.jar;$JU" -d $O $SRC $T $P/play/Arms.kt || { echo "ARMS: DOES NOT COMPILE"; exit 1; }
$J -Xmx768m -cp "$O;$K/kotlin-stdlib.jar" com.jamesashley.expedition.play.ArmsKt
