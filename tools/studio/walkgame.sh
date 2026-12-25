#!/usr/bin/env bash
# "Walk over to them." and "Bring it here" as they ship, on the PC: the real TheGame, Climb, Place, Trip, Mountain and Passage from Gradle's classes, with stand-ins
# (app/src/pc/.../game) for what draws and sounds. BUILD=<folder with app and kit> as for across.sh. No Gradle, no emulator.
cd "$(dirname "$0")/../.."; X=
for m in ui ui-unit ui-util ui-geometry ui-graphics ui-text; do j=$(ls -t ~/.gradle/caches/*/transforms/*/transformed/$m/jars/classes.jar 2>/dev/null | head -1); [ -n "$j" ] && X="$X;$(cygpath -m "$j")"; done
OUT=${OUT:-build/walkgame} LIB="${X#;}" ALSO="$(ls app/src/pc/java/com/jamesashley/expedition/game/*.kt | tr '\n' ' ')" bash tools/studio/across.sh ${1:-WalkGame}
