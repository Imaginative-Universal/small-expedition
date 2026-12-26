#!/usr/bin/env bash
# Listens with instruments: compiles the plain-Kotlin half of audio/ with Android Studio's own compiler (no Gradle, seconds), runs its
# tests, renders every sound and the music with the app's code to shots/audio/, then measures and draws them (audio_report.py).
#   bash tools/studio/audio.sh          all of it
#   bash tools/studio/audio.sh test     only the tests
#   bash tools/studio/audio.sh check [expeditions]   the film's bot plays them; is every event heard? (needs film.sh's classes: it compiles them)
#   bash tools/studio/audio.sh game     the whole game in one go, twice: how often each sound, what asks to be noticed too often, how long without anything new
#   bash tools/studio/audio.sh free     a mountain of Free Climb for each story of figure/Larks.kt: what is heard of it
#   bash tools/studio/audio.sh film     the sound to a run's film, from its log: call tools/studio/soundtrack.sh, which knows what to give it
#   bash tools/studio/audio.sh ear [run]   what an ear would complain about, over the whole game by the bot, or over an emulator run with `mix:` lines (audio_ear.py)
#   bash tools/studio/audio.sh score    production/contest/video-score.m4a and .md: the music and sounds of the contest video, from its shot list (audio_score.kt)
#   bash tools/studio/audio.sh score room   the same with shots A and B in front: video-score-room
#   bash tools/studio/audio.sh listen   production/listen/: a first expedition and a storm as they sound, and the table of loudness
set -u
export MSYS2_ARG_CONV_EXCL='*'
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J=$(git rev-parse --show-toplevel)/tools/studio/java.sh; K="$AS/plugins/Kotlin/kotlinc/lib"
JU=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/junit/junit -name 'junit-4.13.2.jar' | head -1)")
HA=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/org.hamcrest/hamcrest-core -name 'hamcrest-core-1.3.jar' | head -1)")
MODE=${1:-}
if [ "$MODE" = check ] || [ "$MODE" = listen ] || [ "$MODE" = game ] || [ "$MODE" = free ] || [ "$MODE" = film ] || [ "$MODE" = ear ] || [ "$MODE" = score ]; then
  mkdir -p build/music/pcm; for F in app/src/main/assets/music/*.ogg; do N=build/music/pcm/$(basename "$F" .ogg).s16; [ "$N" -nt "$F" ] || ffmpeg -v error -y -i "$F" -f s16le -c:a pcm_s16le "$N" & done; wait # for audio_listen.kt's Crate
  P=com/jamesashley/expedition; OUT=build/audiolisten; mkdir -p $OUT/classes; find $OUT/classes -name '*.class' -delete
  bash tools/studio/film.sh compile || exit 1
  GAME=$(ls -dt build/film/game-* | head -1); FILM=$(ls -dt build/film/film-* | head -1)
  "$J" -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name expedition "-Xfriend-paths=$GAME,$FILM" -cp "$K/kotlin-stdlib.jar;$GAME;$FILM" -d $OUT/classes \
    $(grep -LE '^import (android|com.pico|com.jamesashley.expedition.kit)' app/src/main/java/$P/audio/*.kt) tools/studio/audio_listen.kt tools/studio/audio_film.kt tools/studio/audio_score.kt || { echo "AUDIO: DOES NOT COMPILE"; exit 1; }
  RUN() { "$J" -Xmx1500m ${JOPT:-} -Djava.awt.headless=true -cp "$OUT/classes;$FILM;$GAME;$K/kotlin-stdlib.jar" com.jamesashley.expedition.audio.Audio_listenKt "$@"; }
  shift; [ "$MODE" = check ] && { RUN check "$@"; exit $?; }; [ "$MODE" = game ] || [ "$MODE" = free ] && { RUN "$MODE" "$@"; exit $?; }
  [ "$MODE" = film ] && { RUN film "$@"; exit $?; }
  if [ "$MODE" = score ]; then # as loud as other videos, -16 LUFS, by one gain for all of it: its silences stay silent
    V=production/contest; W=shots/audio/score; N=video-score${1:+-$1}; RUN score $W $V/$N.md || exit 1
    I=$(ffmpeg -hide_banner -i $W/$N.wav -af ebur128 -f null - 2>&1 | grep "I:" | tail -1 | awk '{print $2}'); G=$(awk "BEGIN{print -16-($I)}"); echo "score: $I LUFS, raised by $G dB"
    ffmpeg -v error -y -i $W/$N.wav -af "volume=${G}dB,alimiter=limit=0.84:level=false" -ar 48000 -c:a aac -b:a 192k $V/$N.m4a; exit $?
  fi
  if [ "$MODE" = ear ]; then # the sounds one by one are shots/audio/sfx, made by audio.sh without a mode, or by listen
    E=shots/audio/ear; mkdir -p $E; N=${1:-whole}; export JOPT=-Dstrips=1
    if [ -n "${1:-}" ]; then L=shots/$1/game.txt; [ -f "$L" ] || { echo "AUDIO: first bash tools/studio/soundtrack.sh $1"; exit 1; }; REC=$(grep -a -m1 "ScreenRecorder.*connect" "shots/$1/logcat.txt"); T0=${REC:6:12}; S=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "shots/$1/raw.mp4" | tr -d '\r')
    else L=$E/whole.log; T0=12:00:00.000; S=$(RUN whole "$L" | sed -n 's/^whole: \([0-9.]*\).*/\1/p'); fi
    RUN film "$L" "$T0" "$S" "$E/$N.wav" && python tools/studio/audio_ear.py "$E/$N" "$L" shots/audio/sfx.csv "$T0" | tee "$E/$N.txt"; exit $?
  fi
  RUN mix shots/audio/listen && python tools/studio/audio_table.py shots/audio production/listen; exit $?
fi
OUT=build/audiotest; mkdir -p $OUT/classes shots/audio; find $OUT/classes -name '*.class' -delete
P=com/jamesashley/expedition; A=app/src/main/java/$P/audio
SRC="$(grep -LE '^import (android|com.pico|com.jamesashley.expedition.(kit|figure))' $A/*.kt) app/src/main/java/$P/sim/Api.kt app/src/main/java/$P/sim/Level.kt app/src/main/java/$P/sim/Tuning.kt"
TESTS=$(find app/src/test/java/$P/audio -name '*.kt' 2>/dev/null)
"$J" -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -cp "$K/kotlin-stdlib.jar;$JU;$HA" -d $OUT/classes $SRC $TESTS tools/studio/audio_render.kt || { echo "AUDIO: DOES NOT COMPILE"; exit 1; }
if [ -n "$TESTS" ]; then
  T=$(cd app/src/test/java && find $P/audio -name '*Test.kt' | sed 's/\.kt$//; s#/#.#g')
  "$J" -Xmx768m -cp "$OUT/classes;$K/kotlin-stdlib.jar;$JU;$HA" org.junit.runner.JUnitCore $T > $OUT/result.txt 2>&1; RC=$?
  grep -vE "^\s+at (org.junit|java.base|jdk.internal)" $OUT/result.txt | head -60; [ $RC -ne 0 ] && exit $RC
fi
[ "${1:-}" = test ] && exit 0
"$J" -Xmx1500m -cp "$OUT/classes;$K/kotlin-stdlib.jar" com.jamesashley.expedition.audio.Audio_renderKt shots/audio && python tools/studio/audio_report.py shots/audio
