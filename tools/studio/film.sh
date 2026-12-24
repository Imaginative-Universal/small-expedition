#!/usr/bin/env bash
# Films a climb on the PC: a bot plays a level against the real simulation, drawn from the player's eye. No Gradle, no emulator.
#   bash tools/studio/film.sh <level id> [hands|gaze] [careful|average|clumsy] [seed]
#   ... dry                              plays and prints the notes, draws nothing (seconds)
#   bash tools/studio/film.sh trial [levels]   every kind of player on them, a line each, no pictures
#   bash tools/studio/film.sh ways        no film: every hop of every level against the rock as it is now
# Writes shots/film/<level>[-gaze][-skill][-s<seed>]/: frames/, film.mp4, sheet.png (one picture every 3 s) and notes.txt.
# Only what changed is compiled. If the game's sources do not compile just now (others are at work in them), the last
# classes that did are used, and it says so. Several may run at once, when nothing needs compiling.
set -u
export MSYS2_ARG_CONV_EXCL='*'
cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="$AS/jbr/bin/java"; K="$AS/plugins/Kotlin/kotlinc/lib"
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
until mkdir $OUT/lock 2>/dev/null; do sleep 0.5; [ -n "$(find $OUT/lock -maxdepth 0 -mmin +3 2>/dev/null)" ] && rmdir $OUT/lock; done; trap 'rmdir $OUT/lock 2>/dev/null' EXIT
if ! compile game "" $(find $P/sim $P/levels $P/terrain -name '*.kt'); then
  MADE=$(ls -dt $OUT/game-* 2>/dev/null | head -1); [ -n "$MADE" ] || { echo "FILM: THE GAME DOES NOT COMPILE"; exit 1; }
  echo "FILM: THE GAME DOES NOT COMPILE JUST NOW; using its classes of $(date -r $MADE '+%F %H:%M')"
fi
GAME=$MADE
compile film $GAME $(find app/src/pc/java/com/jamesashley/expedition/film -name '*.kt') || { echo "FILM: THE FILM TOOL DOES NOT COMPILE"; exit 1; }
FILM=$MADE; rmdir $OUT/lock; trap - EXIT
[ "${1:-}" = compile ] && { echo "compiled ($SECONDS s)"; exit 0; }
LOG=$OUT/log-$$.txt; "$J" -Xmx1800m -Djava.awt.headless=true -cp "$FILM;$GAME;$K/kotlin-stdlib.jar" com.jamesashley.expedition.film.Film "$@" 2>&1 | tee $LOG
case " $* " in *" ways "*|*" trial "*|*" dry "*) DRY=1;; *) DRY=;; esac
[ -n "$DRY" ] && { rm -f $LOG; echo "($SECONDS s)"; exit 0; }
DIR=$(sed -n 's/^FILM \([^:]*\):.*/\1/p' $LOG); rm -f $LOG
[ -z "$DIR" ] && { echo "FILM: FAILED"; exit 1; }
ffmpeg -v error -y -framerate 15 -i "$DIR/frames/%05d.jpg" -c:v libx264 -preset veryfast -crf 21 -pix_fmt yuv420p "$DIR/film.mp4" || { echo "FILM: ffmpeg failed"; exit 1; }
echo "sheet: $DIR/sheet.png   film: $DIR/film.mp4   ($SECONDS s in all)"
