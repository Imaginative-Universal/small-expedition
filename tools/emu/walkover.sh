#!/bin/bash
# walkover.sh <run>: runs beside check_app.sh. When the first crossing begins the camera turns to the far flag; when all six are across it
# walks over to the new mountain and stands before it, as a player would. Where to: read from the game's own log.
export MSYS_NO_PATHCONV=1; A="adb -s emulator-5554"; OUT=shots/$1
wait_line() { local i l; for i in $(seq 1 $2); do l=$($A logcat -d 2>/dev/null | grep -a SmallExpedition | grep -aE "$1" | tail -1); [ -n "$l" ] && { echo "$l"; return 0; }; sleep 0.4; done; return 1; }
move() { pico-cli capture camera move -d emulator-5554 --intent-json "{\"version\":1,\"steps\":[$1]}" --format json < /dev/null >> "$OUT/walkover.txt" 2>&1; echo "$(date +%T) moved: $1"; }
sleep 45; mkdir -p "$OUT"
L=$(wait_line "crossing: the rope waits at the summit" 500) || { echo "no crossing"; exit 1; }
read -r FX FZ <<< "$(sed -nE 's/.* at (-?[0-9.]+) -?[0-9.]+ (-?[0-9.]+), .*/\1 \2/p' <<< "$L")"
T=$(awk -v x=$FX -v z=$FZ 'BEGIN{printf "%d", atan2(x,-z)*57.2958*0.8}'); echo "flag at $FX $FZ, turning $T"
move "{\"kind\":\"in-place\",\"horizontalDegrees\":$T,\"verticalDegrees\":0,\"durationMs\":900}"
L=$(wait_line "crossing: expedition [0-9]+ will stand on" 100) || exit 1
read -r X Z Y <<< "$(sed -nE 's/.* at (-?[0-9.]+) -?[0-9.]+ (-?[0-9.]+), turned (-?[0-9]+).*/\1 \2 \3/p' <<< "$L")"
wait_line "crossing: all across" 100 >/dev/null || exit 1
# 0.72 m before the foot, on the side it faces; then facing it; a standing eye is 0.55 m higher than a seated one;
# the camera looks 12 degrees down and moves along its own axes, so walking lowers it
read -r B D R UP <<< "$(awk -v x=$X -v z=$Z -v y=$Y -v t=$T 'BEGIN{r=y/57.2958; ex=x+sin(r)*0.72; ez=z+cos(r)*0.72; b=atan2(ex,-ez)*57.2958; d=sqrt(ex*ex+ez*ez); f=atan2(x-ex,-(z-ez))*57.2958; printf "%d %.2f %d %.2f", b-t, d/0.978, f-b, (0.55+d*0.2126)/0.978}')"
echo "stand $X $Z turned $Y: turn $B, walk $D, turn $R"
move "{\"kind\":\"in-place\",\"horizontalDegrees\":$B,\"verticalDegrees\":0,\"durationMs\":300},{\"kind\":\"move\",\"direction\":\"forward\",\"distanceMeters\":$D},{\"kind\":\"move\",\"direction\":\"up\",\"distanceMeters\":$UP},{\"kind\":\"in-place\",\"horizontalDegrees\":$R,\"verticalDegrees\":0,\"durationMs\":300}"
$A logcat -d | grep -a SmallExpedition | grep -aE "walk:|furniture:|crossing: done" | tail -4 | cut -c1-200
