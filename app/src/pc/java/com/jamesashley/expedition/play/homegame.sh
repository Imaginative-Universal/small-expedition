#!/usr/bin/env bash
# The rope home as it ships, on the PC: HomeGame.kt over the real TheGame, Climb, Trip, Passage, Homecoming and Autoplay, with across's stand-ins (app/src/pc/.../game) for what
# draws and sounds. Needs the wiring of 2026-12-25 in TheGame, Climb and Autoplay. BUILD=, ALSO=, OUT= as for tools/studio/across.sh. No Gradle, no emulator.
cd "$(dirname "$0")/../../../../../../../.."; X=; B=build/homegame.src; mkdir -p $B
for m in ui ui-unit ui-util ui-geometry ui-graphics ui-text; do j=$(ls -t ~/.gradle/caches/*/transforms/*/transformed/$m/jars/classes.jar 2>/dev/null | head -1); [ -n "$j" ] && X="$X;$(cygpath -m "$j")"; done
# The bot names the climbers by the judge's list; the judge itself needs the whole film.
printf 'package com.jamesashley.expedition.film\ninternal object Judge { val WHO = listOf("Ada", "Bram", "Cora", "Dot", "Evan", "Fitz", "Hob") }\n' > $B/Judge.kt
P=app/src/pc/java/com/jamesashley/expedition
OUT=${OUT:-build/homegame} LIB="${X#;}" ALSO="$(ls $P/game/*.kt | tr '\n' ' ') $B/Judge.kt $P/film/Bot.kt $P/play/HomeGame.kt ${ALSO:-}" bash tools/studio/across.sh ${1:-HomeGame}
