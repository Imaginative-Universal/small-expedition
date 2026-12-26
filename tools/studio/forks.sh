#!/usr/bin/env bash
# How often a mountain with a fork is found, 500 seeds a stage (or MANY), four stages at once. After: SIM_OUT=<x> bash tools/studio/simtest.sh <any class>
#   OUT=build/simtest-<x> bash tools/studio/forks.sh
set -u; export MSYS2_ARG_CONV_EXCL='*'; cd "$(dirname "$0")/../.."
K="C:/Program Files/Android/Android Studio/plugins/Kotlin/kotlinc/lib"
for s in ${STAGES:-1 3 5 8}; do bash tools/studio/java.sh -Xmx512m -cp "$OUT/classes;$K/kotlin-stdlib.jar" com.jamesashley.expedition.levels.ForksKt $s ${FROM:-5000} ${MANY:-500} & done; wait
