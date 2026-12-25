#!/usr/bin/env bash
# The scan and the rope across the room as the REAL view/TourView.kt and CrossingView.kt draw them, on the PC (view/view.sh's way, through java.sh).
#   bash tools/studio/across-pic.sh           shots/view/across.png: the lines, the flags and the long rope
#   bash tools/studio/across-pic.sh tour      shots/view/tour.png: the opening with the six (TourPic.kt)
# OVER=<folder with app/src/...>: files from there take the place of those here, to see a patch before it is applied. URGENT=1: java.sh's two more places.
set -u; export MSYS2_ARG_CONV_EXCL='*'; cd "$(dirname "$0")/../.."
AS="C:/Program Files/Android/Android Studio"; J="bash tools/studio/java.sh"; K="$AS/plugins/Kotlin/kotlinc/lib"; G=~/.gradle/caches/modules-2/files-2.1
R=com/jamesashley/expedition; P=app/src/main/java/$R; H=app/src/pc/java/$R; X=kit/src/main/java/$R/kit/scene; OUT=build/acrosspic
jar() { cygpath -m "$(find $G/$1 -name "$2" ! -name '*sources*' | sort | tail -1)"; }
CP="$K/kotlin-stdlib.jar;$(jar org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm 'kotlinx-coroutines-core-jvm-*.jar');$(jar junit/junit 'junit-4.13.2.jar')"
files() { local f o=${OVER:-/none}; { find $P/view $P/sim $P/terrain $P/levels $P/figure $H/view $H/film -name '*.kt'; [ -d $o ] && (cd $o && find app/src/pc $P/view $P/figure -name '*.kt' 2>/dev/null); } | sort -u | grep -vE '/(Snapshot|Bench|PeakLong)\.kt$' | while read -r f; do [ -f $o/$f ] && echo $o/$f || echo $f; done; }
[ -n "${KEEP:-}" ] || { rm -rf $OUT; mkdir -p $OUT
$J -Xmx1200m -cp "$K/kotlin-compiler.jar;$K/kotlin-stdlib.jar;$K/kotlin-script-runtime.jar;$K/kotlin-reflect.jar;$K/kotlinx-coroutines-core-jvm.jar;$K/trove4j.jar;$K/annotations-13.0.jar;$K/kotlin-daemon-client.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 11 -module-name expedition -cp "$CP" -d $OUT $X/Dyn.kt $X/BakeMesh.kt $X/Solids.kt \
  $(files) || { echo "ACROSS-PIC: DOES NOT COMPILE"; exit 1; }; }
$J -Xmx1200m -Djava.awt.headless=true -cp "$OUT;$CP" com.jamesashley.expedition.film.$([ "${1:-}" = tour ] && echo TourPicKt shots/view/tour.png || echo AcrossPicKt shots/view/across.png)
