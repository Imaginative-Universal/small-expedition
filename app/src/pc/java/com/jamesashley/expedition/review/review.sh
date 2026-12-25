#!/usr/bin/env bash
# The sheets for people who have never seen the game: Review.kt with the tree's own view, rules, cards and crossing, on the PC.
#   review.sh sheet 7        shots/view/c6-7.png and c6-7-01.jpg ... (PRE=<name> for another beginning than c6); also 1 to 8, free, opening, crossing
#   review.sh angles       how high every summit's flag stands for a seated eye, and how the title keeps clear of its card, in degrees
#   review.sh hand 1,2 [to]     every hint of the guide hand: what the rock hides of it, whom it covers; also: hand free 1 50
#   review.sh palm <to.png> [tour]   the opening's open palm on a dark blanket and a white table, second by second
#   review.sh scout <to>    the crossing, one small picture every 0.9 s, to choose from
#   review.sh log 7 1,2      what the simulated newcomer does, second by second (9: Free Climb); choose the moments below from it
# KEEP=1 does not compile again. TO=<folder>: pictures go there. OVER=<folder>: its files take the place of the copied ones, to try a patch. Review.kt needs files of play/ and ui/ that view.sh does not compile, so it works on copies in build/review.
set -eu; export MSYS2_ARG_CONV_EXCL='*'; cd "$(dirname "$0")/../../../../../../../.."
R=com/jamesashley/expedition; P=app/src/main/java/$R; H=app/src/pc/java/$R; B=build/review; M=$B/src/more
TO=${TO:-shots/view}; PRE=${PRE:-c6}; mkdir -p $M $B/cards "$TO"; export CARDDIR=$B/cards VIEWOUT=$B/classes PCVIEW=$B/src
if [ -z "${KEEP:-}" ]; then
  cp -r $H/view/. $B/src/; cp $H/review/*.kt $B/src/
  cp $P/play/{CardSpot,Furniture,Tour,Crossing,PassageView,Trail}.kt $P/ui/{Art,CardData,FindArt,HintArt,Places,Say,Tally}.kt kit/src/main/java/$R/kit/platform/Ground.kt $M/
  # Only the reckoning of the places, as tools/studio/across-pic.sh takes it.
  f=$P/play/CampPlacer.kt; { sed -n '1,/^\/\*\*/p' $f | sed '$d' | grep -v TipLesson; sed -n "$(grep -n '^internal object Camps' $f | cut -d: -f1)"',$p' $f; echo 'internal object CampPlacer { fun say(s: Stand) = "${s.on}" }'; } > $M/Camps.kt
  # The cards' renderer without its test: its pictures go to CARDDIR, and it draws a hint card too.
  python -I - $H/ui/CardsRenderTest.kt $M/Cards.kt <<'PY'
import re, sys
t = open(sys.argv[1], encoding='utf-8').read()
t = re.sub(r'import org\.junit\.[^\n]*\n', '', t); t = re.sub(r'[^\n]*assertTrue\([^\n]*\n', '', t); t = t.replace('@Test ', '')
t = re.sub(r'(?m)^( *)private ', r'\1', t).replace('class CardsRenderTest', 'internal class Cards').replace('File(root, "shots/cards")', 'File(System.getenv("CARDDIR"))').rstrip()
assert t.endswith('}')
t = t[:-1] + '''
    fun hint(h: Hint, f: Int) = Sheet("hint-$h-$f", PanelSize.HINT_W, PanelSize.HINT_H).run {
        g.color = canvas; g.fillRect(0, 0, w, this.h); cuts(HintArt.frames(h, false)[f], HintArt.W, HintArt.H, 6, 6, w - 12, this.h - 12)
        g.color = ink; g.stroke = BasicStroke(2f); g.drawRect(6, 6, w - 12, this.h - 12); save() }
}
'''
open(sys.argv[2], 'w', encoding='utf-8').write(t)
PY
  [ -z "${OVER:-}" ] || cp "$OVER"/*.kt $M/
  bash $H/view/view.sh none
fi
K="C:/Program Files/Android/Android Studio/plugins/Kotlin/kotlinc/lib"
C=$(cygpath -m "$(find ~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-coroutines-core-jvm -name 'kotlinx-coroutines-core-jvm-*.jar' ! -name '*sources*' | sort | tail -1)")
run() { bash tools/studio/java.sh -Xmx1500m -Djava.awt.headless=true -cp "$VIEWOUT;$K/kotlin-stdlib.jar;$C" ${MAIN:-com.jamesashley.expedition.film.ReviewKt} "$@" | grep -v '^peak'; }
exp() { run $TO/$PRE-$1 exp $2 1 $3; }
case ${1:-} in
  angles) MAIN=com.jamesashley.expedition.film.AnglesKt run ;;
  hand) shift; MAIN=com.jamesashley.expedition.film.ReachesKt run "$@" ;;
  palm) shift; MAIN=com.jamesashley.expedition.film.PalmKt run "$@" ;;
  scout) run "$2" cross every0.9 ;;
  log) run log "$2" "${3:-1}" ;;
  sheet) case $2 in
    opening) run $TO/$PRE-opening opening 2.1,6.1,8.3,9.1,11.1,13.1,16.9,18.1,20.1,22.1,23.1,31.1 ;;
    1) exp 1 1 5.0,8.5,10.4,13.3,14.5,22.3,24.5,29.3,34.6,38.6,43.7,47.5 ;;
    2) exp 2 2 5.0,8.0,12.2,18.4,22.0,36.4,39.3,51.4,57.3,69.3,74.3,79.3 ;;
    3) exp 3 3 4.8,7.7,11.2,13.1,16.7,22.1,28.0,29.3,34.7,45.9,50.9,54.5 ;;
    4) exp 4 4 5.0,8.0,13.2,16.2,27.4,30.0,43.8,47.0,48.8,55.8,73.6,77.4 ;;
    5) exp 5 5 5.0,8.0,12.5,18.5,25.0,34.0,44.4,55.5,61.5,72.5,86.3,90.2 ;;
    6) exp 6 6 5.0,8.0,11.6,12.3,17.4,20.2,22.5,29.4,64.3,76.1,102.3,106.4 ;;
    7) exp 7 7 5.0,8.0,12.5,16.6,22.0,26.5,28.2,29.2,33.0,43.5,51.2,55.4 ;;
    8) exp 8 8 5.0,8.0,17.2,25.0,38.9,43.5,48.0,58.5,73.0,78.5,94.0,105.5 ;;
    free) exp free 9 5.0,8.0,12.5,22.0,28.5,43.0,47.5,60.8,77.0,84.2,102.0,106.6 ;;
    crossing) run $TO/$PRE-crossing cross 1.0,1.9,8.2,9.3,10.9,12.7,14.5,17.2,19.0,22.6,26.4,34.0 ;;
    *) echo "sheet: 1 to 8, free, opening or crossing"; exit 2 ;; esac ;;
  *) echo "sheet <name> or log <levels> <players>"; exit 2 ;;
esac
