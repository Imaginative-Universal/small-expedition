#!/usr/bin/env bash
# Films a climb on the PC: a bot plays a level against the real simulation, drawn from the player's eye. No Gradle, no emulator.
#   bash tools/studio/film.sh <level id> [hands|gaze] [careful|average|clumsy] [cloud] [seed]
#   ... dry      plays and prints the notes, draws nothing (seconds)
#   ... judge    shots/film/judge/<level>.png: the 8 most telling moments, no text, for a fresh eye (<level>.txt says which);
#                on a table and, as <level>-cloud.png, on the bank of cloud; add table or cloud for one of them
#   ... clip     shots/film/clip/<level>.mp4: 20 to 30 s, 1920 x 1080, 30 a second, a moving camera, no text
#   bash tools/studio/film.sh trial [levels] [skills]   every kind of player on them, a line each, no pictures
#   bash tools/studio/film.sh night       all of that into production/qa/film-table.md; prints which verdicts CHANGED
#   bash tools/studio/film.sh first [players]   somebody who has never seen the game, all levels in order: production/qa/first-timer.md
#   bash tools/studio/film.sh first <level> [gaze] [player] dry   the notes of one of them
#   bash tools/studio/film.sh ways        no film: every hop of every level against the rock as it is now
# A film goes to shots/film/<level>[-gaze][-skill][-cloud][-s<seed>]/: frames/, film.mp4, sheet.png (one picture every 3 s), notes.txt.
# KEEP=game-<name> before it uses that build of the game (a folder in build/film), whatever others have saved since.
# Only what changed is compiled. If the game's sources do not compile just now (others are at work in them), the last
# classes that did are used, and it says so. Several may run at once, when nothing needs compiling.
set -u
export MSYS2_ARG_CONV_EXCL='*'
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="$(pwd)/tools/studio/java.sh"; K="$AS/plugins/Kotlin/kotlinc/lib"
OUT=build/film; mkdir -p $OUT; P=app/src/main/java/com/jamesashley/expedition
# compile <name> <friend folder or ""> <sources...>: leaves the folder in $MADE. Folders are named after what is in them, so that
# a film that runs keeps its classes while others compile newer ones; the newest four stay.
compile() {
  local name=$1 friend=$2; shift 2; local sum; sum=$({ cat "$@"; echo "$friend"; } | sha1sum | cut -c1-12); MADE=$OUT/$name-$sum
  [ -d $MADE ] && { touch $MADE; return 0; }
  local new=$OUT/new-$name-$$ src=$OUT/src-$name-$$; mkdir -p $new $src; for f in "$@"; do cp "$f" "$src/$(basename $(dirname $f))-$(basename $f)"; done
  sum=$({ cat $(for f in "$@"; do echo "$src/$(basename $(dirname $f))-$(basename $f)"; done); echo "$friend"; } | sha1sum | cut -c1-12); MADE=$OUT/$name-$sum
  "$J" -Xmx768m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name expedition ${friend:+-Xfriend-paths=$friend} -cp "$K/kotlin-stdlib.jar${friend:+;$friend}" -d $new $src 2> $new.txt
  local ok=$?; [ $ok = 0 ] && { rm -rf ${MADE:?}; mv $new $MADE; } || grep -E 'error:' $new.txt | head -12
  rm -rf $new $new.txt $src; ls -dt $OUT/$name-* | tail -n +5 | xargs -r rm -rf; return $ok
}
# One compiles, the others wait. The lock is one file with its owner's number; that of a run that was cut off is taken away.
L=$OUT/lock.pid; unlock() { [ "$(cat $L 2>/dev/null)" = $$ ] && rm -f $L; }
while :; do
  if (set -C; echo $$ > $L) 2>/dev/null; then sleep 0.2; [ "$(cat $L 2>/dev/null)" = $$ ] && break; fi
  W=$(cat $L 2>/dev/null); [ -n "$W" ] && ! kill -0 $W 2>/dev/null && [ "$(cat $L 2>/dev/null)" = "$W" ] && rm -f $L; sleep 0.5
done
trap unlock EXIT; rm -rf $OUT/new-* $OUT/src-*
if [ -n "${KEEP:-}" ]; then MADE=$OUT/$KEEP; [ -d $MADE ] || { echo "FILM: no $MADE"; exit 1; }; touch $MADE
elif ! compile game "" $(find $P/sim $P/levels $P/terrain $P/figure -name '*.kt' -not -path '*/sdk/*'); then
  MADE=$(ls -dt $OUT/game-* 2>/dev/null | head -1); [ -n "$MADE" ] || { echo "FILM: THE GAME DOES NOT COMPILE"; exit 1; }
  echo "FILM: THE GAME DOES NOT COMPILE JUST NOW; using its classes of $(date -r $MADE '+%F %H:%M')"
fi
GAME=$MADE
compile film $GAME $(find app/src/pc/java/com/jamesashley/expedition/film -name '*.kt') || { echo "FILM: THE FILM TOOL DOES NOT COMPILE"; exit 1; }
FILM=$MADE; unlock; trap - EXIT
echo "game: $(basename $GAME)"
[ "${1:-}" = compile ] && { echo "compiled ($SECONDS s)"; exit 0; }
LOG=$OUT/log-$$.txt; "$J" -Xmx1800m -Djava.awt.headless=true "-Dgame=$(basename $GAME)" -cp "$FILM;$GAME;$K/kotlin-stdlib.jar" com.jamesashley.expedition.film.Film "$@" 2>&1 | tee $LOG
case " $* " in *" ways "*|*" trial "*|*" night "*|*" first "*|*" props "*|*" judge "*|*" dry "*) DRY=1;; *) DRY=;; esac
[ -n "$DRY" ] && { rm -f $LOG; echo "($SECONDS s)"; exit 0; }
CLIP=$(sed -n 's/^CLIP \([^:]*\):.*/\1/p' $LOG)
if [ -n "$CLIP" ]; then
  rm -f $LOG; nice -n 10 ffmpeg -v error -y -threads 2 -framerate 30 -i "$CLIP/%05d.jpg" -c:v libx264 -preset fast -crf 17 -vf scale=out_range=tv -pix_fmt yuv420p -color_range tv -movflags +faststart "$CLIP.mp4" || { echo "FILM: ffmpeg failed"; exit 1; }
  rm -f "${CLIP:?}"/[0-9][0-9][0-9][0-9][0-9].jpg; rmdir "${CLIP:?}"; echo "clip: $CLIP.mp4   ($SECONDS s in all)"; exit 0
fi
DIR=$(sed -n 's/^FILM \([^:]*\):.*/\1/p' $LOG); rm -f $LOG
[ -z "$DIR" ] && { echo "FILM: FAILED"; exit 1; }
nice -n 10 ffmpeg -v error -y -threads 2 -framerate 15 -i "$DIR/frames/%05d.jpg" -c:v libx264 -preset veryfast -crf 21 -vf scale=out_range=tv -pix_fmt yuv420p -color_range tv "$DIR/film.mp4" || { echo "FILM: ffmpeg failed"; exit 1; }
echo "sheet: $DIR/sheet.png   film: $DIR/film.mp4   ($SECONDS s in all)"
