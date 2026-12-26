#!/usr/bin/env bash
# The scan and the rope across the room as the REAL view/TourView.kt and CrossingView.kt draw them, on the PC (view/view.sh's way, through java.sh).
#   bash tools/studio/across-pic.sh           shots/view/across.png: the lines, the flags and the long rope
#   bash tools/studio/across-pic.sh tour      shots/view/tour.png: the opening with the six (TourPic.kt)
#   bash tools/studio/across-pic.sh cross     shots/view/cross.png: from one mountain to the next, with KB a frame (CrossPic.kt; play/ files with it)
#   bash tools/studio/across-pic.sh base      shots/view/base.png: mountains lifted over low furniture on their rock (BasePic.kt)
#   bash tools/studio/across-pic.sh six       when the party of a mountain that rises is seen, and whether whole (SixCome.kt)
# OVER=<folder with app/src/...>: files from there take the place of those here, to see a patch before it is applied. URGENT=1: java.sh's two more places.
set -u; export MSYS2_ARG_CONV_EXCL='*'; cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="bash tools/studio/java.sh"; K="$AS/plugins/Kotlin/kotlinc/lib"; G=~/.gradle/caches/modules-2/files-2.1
R=com/jamesashley/expedition; P=app/src/main/java/$R; H=app/src/pc/java/$R; X=kit/src/main/java/$R/kit/scene; OUT=${OUT:-build/acrosspic}
jar() { cygpath -m "$(find $G/$1 -name "$2" ! -name '*sources*' | sort | tail -1)"; }
CP="$K/kotlin-stdlib.jar;$(jar org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm 'kotlinx-coroutines-core-jvm-*.jar');$(jar junit/junit 'junit-4.13.2.jar')"
files() { local f o=${OVER:-/none}; { find $P/view $P/sim $P/terrain $P/levels $P/figure $H/view $H/film -name '*.kt'; [ -d $o ] && (cd $o && find $H/view $P/view $P/figure -name '*.kt' 2>/dev/null); } | sort -u | grep -vE '/(Snapshot|Bench|PeakLong)\.kt$' | while read -r f; do [ -f $o/$f ] && echo $o/$f || echo $f; done; }
# The crossing needs five files of play/ and of CampPlacer.kt only `Camps`, which knows no SDK.
more() { local o=${OVER:-/none} f; [ "${1:-}" = six ] && echo $H/crossing/SixCome.kt; [ "${1:-}" = tour ] && { for f in $P/play/{Furniture,Tour,Lead,Tracks,Crossing,Trail,Walk,Lift,PassageView}.kt; do echo $f; done; set -- tour0; }; [ "${1:-}" = tour0 ] || [ "${1:-}" = cross ] || [ "${1:-}" = base ] || return 0; [ "$1" = tour0 ] || for f in $P/play/{Furniture,Tour,Lead,Tracks,Crossing,Trail,Walk,Lift,PassageView}.kt $H/crossing/$([ $1 = base ] && echo Base || echo Cross)Pic.kt; do [ -f $o/$f ] && echo $o/$f || echo $f; done
  echo kit/src/main/java/$R/kit/platform/Ground.kt; f=$P/play/CampPlacer.kt; mkdir -p $OUT.gen; { sed -n '1,/^\/\*\*/p' $f | sed '$d' | grep -v 'TipLesson'; sed -n "$(($(grep -n '^internal object Camps' $f | cut -d: -f1)))"',$p' $f; echo 'internal object CampPlacer { fun say(s: Stand) = "${s.on}" }'; } > $OUT.gen/Camps.kt; echo $OUT.gen/Camps.kt; }
[ -n "${KEEP:-}" ] || { rm -rf $OUT; mkdir -p $OUT
$J -Xmx1200m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name expedition -cp "$CP" -d $OUT $X/Dyn.kt $X/BakeMesh.kt $X/Solids.kt \
  $(files) $(more ${1:-}) || { echo "ACROSS-PIC: DOES NOT COMPILE"; exit 1; }; }
$J -Xmx1200m -Djava.awt.headless=true -cp "$OUT;$CP" com.jamesashley.expedition.film.$(case ${1:-} in tour) echo TourPicKt shots/view/tour.png;; cross) echo CrossPicKt shots/view/cross.png;; base) echo BasePicKt shots/view/base.png;; six) echo SixComeKt;; *) echo AcrossPicKt shots/view/across.png;; esac)
