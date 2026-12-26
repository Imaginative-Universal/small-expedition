#!/usr/bin/env bash
# The REAL view/ (PeakView, TitleView, ...) on the PC: stand/ takes the place of the SDK, Android and the kit's scene helpers;
# the film's bot plays and its Raster paints every entity's mesh. No Gradle, no emulator, no lock.
#   view.sh strips 5 [Top|Wall|Cloud]   shots/view/5.png: the moments of an expedition, by name and second
#   view.sh title                       shots/view/title.png
#   view.sh ends [5,7]                  shots/view/ends.png: the last scenes from the chair, and who is hidden
#   view.sh sky 8 4                     shots/view/sky-8-4.png: the change of sky at the start of that leg, 0.5 s apart
#   view.sh hand                        shots/view/hand.png: the hand that films show
#   view.sh pull                        shots/view/pull.png: the ledges marked while a rope is pulled
#   view.sh camp                        shots/view/camp.png: the place for the tent, and what stays between two mountains
#   view.sh leave 8 [Wall]              shots/view/leave-8-Top.png: a mountain rising, and sinking after its end
#   view.sh gust 4                      shots/view/gust-4.png: calm, warning and blow
#   view.sh edge 1 [near|long|room]     shots/view/edge-1-near.png: a table that ends under the foot, rising, done and sinking
#   view.sh over 1                      shots/view/over-1.png: from the camp to its mountain, across the change of chapter
#   view.sh seat                        shots/view/seat.png: all eight from the chair, just risen
#   view.sh load                        bytes given to mesh updates a frame, every expedition
#   view.sh opening                     shots/view/opening.png: the first ten seconds, two pictures a second
#   view.sh signs                       shots/view/signs.png: look here, a rope back to the coil, the lit handle, home
#   view.sh points                      shots/view/points.png: the marked ledge and the dimmed flag, the star of 5, a rope to take back
#   view.sh finds                       shots/view/finds.png: the light on what each expedition found
#   view.sh contrast [3,6]              every rope against what is beside it, in numbers
#   view.sh joins [2,8,1]               shots/view/joins.png: the foot on a dark cloth: no lip, lip, lip and a painted shadow
#   view.sh waits                       shots/view/waits.png: the six at their tent until the mountain comes
#   view.sh hero [hand-4 rope-4 ...]    shots/view/hero/: takes.png, or the named ones at 1920 x 1080; cameras in Hero.kt
#   view.sh best [all]                  shots/view/best.png and best/<n>.png: a store frame per expedition, or the candidates
#   view.sh ropes                       which ropes of the planned ways run inside the rock or out of sight
#   view.sh long | quick                PeakLong (all expeditions) or PeakTest (one)
# KEEP=1 does not compile again; VIEWOUT=<folder> compiles elsewhere, for two runs at a time. VIEW=<folder> takes another copy of view/, LAND=<folder> of sim, terrain, levels and figure. It cannot show what only the device does: transparency, clipping, speed.
set -u; export MSYS2_ARG_CONV_EXCL='*'; cd "$(dirname "$0")/../../../../../../../.."
AS="C:/Program Files/Android/Android Studio"; J="$AS/jbr/bin/java"; K="$AS/plugins/Kotlin/kotlinc/lib"; G=~/.gradle/caches/modules-2/files-2.1
R=com/jamesashley/expedition; P=app/src/main/java/$R; H=app/src/pc/java/$R; T=app/src/test/java/$R/view; X=kit/src/main/java/$R/kit/scene; OUT=${VIEWOUT:-build/viewpc}
jar() { cygpath -m "$(find $G/$1 -name "$2" ! -name '*sources*' | sort | tail -1)"; }
CP="$K/kotlin-stdlib.jar;$(jar org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm 'kotlinx-coroutines-core-jvm-*.jar');$(jar junit/junit 'junit-4.13.2.jar');$(jar org.hamcrest/hamcrest-core 'hamcrest-core-1.3.jar')"
mkdir -p $OUT shots/view
[ -n "${KEEP:-}" ] || { rm -rf $OUT; mkdir -p $OUT
bash tools/studio/java.sh -Xmx1400m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name expedition -cp "$CP" -d $OUT $X/Dyn.kt $X/BakeMesh.kt $X/Solids.kt \
  $(find ${VIEW:-$P/view} ${LAND:-$P}/sim ${LAND:-$P}/terrain ${LAND:-$P}/levels ${LAND:-$P}/figure ${PCVIEW:-$H/view} ${FILM:-$H/film} -name '*.kt' ! -name Snapshot.kt ! -name Bench.kt ! -name TourPic.kt) ${TESTS:-$T/PeakChecks.kt $T/PeakTest.kt} || { echo "VIEW: DOES NOT COMPILE"; exit 1; }; }
run() { bash tools/studio/java.sh -Xmx1500m -Djava.awt.headless=true -cp "$OUT;$CP" "$@"; }
case ${1:-} in
  strips) run com.jamesashley.expedition.film.StripsKt "shots/view/$2.png" "$2" "${3:-Top}" ;;
  title) run com.jamesashley.expedition.film.TitlePicKt shots/view/title.png ;;
  ends) run com.jamesashley.expedition.film.EndsKt shots/view/ends.png ${2:-} ;;
  sky) run com.jamesashley.expedition.film.ShotsKt "shots/view/sky-$2-$3.png" "$2" "$3" ;;
  hand) run com.jamesashley.expedition.film.ShotsKt shots/view/hand.png hand ;;
  pull) run com.jamesashley.expedition.film.ShotsKt shots/view/pull.png pull ;;
  camp) run com.jamesashley.expedition.film.CampPicKt shots/view/camp.png ;;
  palm) run com.jamesashley.expedition.film.CampPicKt shots/view/palm.png palm ;;
  mood) run com.jamesashley.expedition.film.MoodKt "shots/view/mood-$2.png" "$2" ;;
  ice) run com.jamesashley.expedition.film.IcePicKt "shots/view/ice-${2:-6}.png" "${2:-6}" ;;
  free) run com.jamesashley.expedition.film.FreePicKt shots/view/free.png "${2:-7}" ;;
  leave) run com.jamesashley.expedition.film.ChangeKt "shots/view/leave-$2-${3:-Top}.png" leave "$2" "${3:-Top}" ;;
  gust) run com.jamesashley.expedition.film.ChangeKt "shots/view/gust-$2.png" gust "$2" ;;
  edge) run com.jamesashley.expedition.film.ChangeKt "shots/view/${PRE:-}edge-$2-${3:-near}.png" edge "$2" "${3:-near}" ;;
  over) run com.jamesashley.expedition.film.CampPicKt "shots/view/over-$2.png" "$2" ;;
  seat) run com.jamesashley.expedition.film.ShotsKt shots/view/seat.png seat ;;
  load) run com.jamesashley.expedition.film.ShotsKt - load ;;
  best) run com.jamesashley.expedition.film.BestKt shots/view/best.png "${2:-best}" ;;
  opening) run com.jamesashley.expedition.film.OpeningKt shots/view/opening.png ;;
  signs) run com.jamesashley.expedition.film.SignsPicKt shots/view/signs.png ;;
  points) run com.jamesashley.expedition.film.SignsPicKt shots/view/points.png points ;;
  finds) run com.jamesashley.expedition.film.SignsPicKt "shots/view/${PRE:-}finds.png" find ;;
  contrast) run com.jamesashley.expedition.film.ContrastKt ${2:-} | grep -v '^peak' ;;
  joins) run com.jamesashley.expedition.film.JoinsKt shots/view/joins.png "${2:-2,8,1}" ;;
  waits) run com.jamesashley.expedition.film.WaitsKt shots/view/waits.png ;;
  hero) mkdir -p shots/view/hero; shift; run com.jamesashley.expedition.film.HeroKt shots/view/hero ${@:-small} | grep -v '^peak' ;;
  ropes) run com.jamesashley.expedition.view.RideCheckKt ;;
  long) run org.junit.runner.JUnitCore com.jamesashley.expedition.view.PeakLong ;;
  quick) run org.junit.runner.JUnitCore com.jamesashley.expedition.view.PeakTest ;;
  *) echo "compiles; say strips <n>, title, ropes, long or quick" ;;
esac
