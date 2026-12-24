#!/usr/bin/env bash
# Measures the seams between the pieces PeakView draws (Seams.kt), for every level. No Gradle, no emulator. CUT=<file>: another Cut.kt.
set -u; export MSYS2_ARG_CONV_EXCL='*'; cd "$(dirname "$0")/../../../../../../../../.."
AS="C:/Program Files/Android/Android Studio"; J="$AS/jbr/bin/java"; K="$AS/plugins/Kotlin/kotlinc/lib"; P=app/src/main/java/com/jamesashley/expedition; OUT=build/seams; rm -rf $OUT; mkdir -p $OUT/src
printf 'package com.jamesashley.expedition.kit.scene\nfun smooth(k: Float): Float { val t = k.coerceIn(0f, 1f); return t * t * (3 - 2 * t) }\n' > $OUT/src/Smooth.kt
"$J" -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name expedition -cp "$K/kotlin-stdlib.jar" -d $OUT/classes $OUT/src/Smooth.kt ${CUT:-$P/view/Cut.kt} $P/view/Paint.kt $P/view/Looks.kt $(find $P/sim $P/levels $P/terrain -name '*.kt') app/src/pc/java/com/jamesashley/expedition/terrain/sdk/Seams.kt || exit 1
"$J" -Xmx768m -cp "$OUT/classes;$K/kotlin-stdlib.jar" com.jamesashley.expedition.view.SeamsKt
