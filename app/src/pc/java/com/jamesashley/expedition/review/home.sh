#!/usr/bin/env bash
# The rope home as a sheet of twelve pictures from the player's eye: review.sh's own way, in a folder of its own, with home.part behind Review.kt.
#   home.sh sheet            shots/view/c5-home.png and c5-home-01.jpg ...
#   home.sh looks            the same by look and pinch, with the carved hand: shots/view/c5-home-looks.png
#   home.sh hides            the summit with PeakView.homeward off and on: shots/view/c5-home-hides.png
#   home.sh scout <to>       a small picture every 0.6 s, to choose from
# KEEP=1 does not compile again. TO=<folder>.
set -eu; export MSYS2_ARG_CONV_EXCL='*'; H="$(cd "$(dirname "$0")" && pwd)"; cd "$H/../../../../../../../.."
B=build/review-home; O=$B/over; mkdir -p $O $B/src; R=com/jamesashley/expedition; P=app/src/main/java/$R/play
cat $H/Review.kt $H/home.part > $O/Review.kt; cp $P/{Homeward,HomewardView,Lift,Lives}.kt app/src/main/java/$R/ui/Portraits.kt $O/; printf 'package com.jamesashley.expedition.film\nfun main(a: Array<String>) = homeSheet(a)\n' > $O/HomeMain.kt
# review.sh copies OVER into src/more, where Review.kt would be there twice: it goes over the copy in src instead.
sed -e "s|B=build/review; |B=$B; |" -e "s|^cd .*||" -e "s|cd \"\$(dirname \"\$0\")/../../../../../../../..\"|cd $(pwd)|" -e "s|cp \$H/review/\*.kt \$B/src/|& ; mv -f \$B/over/Review.kt \$B/src/Review.kt|" $H/review.sh > $B/review.sh
export OVER=$O MAIN=com.jamesashley.expedition.film.HomeMainKt; T=${TO:-shots/view}
sed -i -e 's|^case ${1:-} in|case ${1:-} in home) run "$2" "$3" ;;|' $B/review.sh; bash -n $B/review.sh
case ${1:-} in
  sheet) bash $B/review.sh home $T/c5-home "${AT:-0.8,2.4,4.0,5.2,6.2,7.0,7.8,8.6,9.6,10.6,11.6,14.0}" ;;
  looks) LOOKS=1 bash $B/review.sh home $T/c5-home-looks "${AT:-0.8,2.4,3.4,5.2,6.2,7.0,7.8,8.6,9.6,10.6,11.6,14.0}" ;;
  hides) HIDES=$T/c5-home-hides bash $B/review.sh home $B/none 0.1 ;;
  scout) bash $B/review.sh home "$2" every0.6 ;;
  *) echo "home.sh sheet | looks | hides | scout <to>"; exit 2 ;; esac
