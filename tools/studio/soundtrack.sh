#!/usr/bin/env bash
# A film with sound of an emulator run. The emulator records no sound: it is made on the PC from the run's log, with the app's own
# sounds, band and mix, and laid under the picture by the clock (as tools/emu/moments.py does). The film says so.
#   bash tools/studio/soundtrack.sh <run> [from seconds]      shots/<run>/{raw.mp4,logcat.txt} -> shots/<run>/film.mp4 and sound.wav
# A build made after 24 December 2026, 19:00 writes every sound it plays (audio/Wire.kt, "mix:"): then it is the same mix. From an older log the
# events are at their times, steps and creaks are a guess (tools/studio/audio_film.kt).
set -eu
cd "$(dirname "$0")/../.."
R=shots/$1; [ -f "$R/logcat.txt" ] && [ -f "$R/raw.mp4" ] || { echo "SOUNDTRACK: no $R/raw.mp4 or logcat.txt"; exit 1; }
# The first picture: the moment the recorder is given its first buffer.
REC=$(grep -a -m1 "ScreenRecorder.*connect" "$R/logcat.txt" || grep -a -m1 "pkgName:screenrecord" "$R/logcat.txt"); T0=${REC:6:12}
D=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$R/raw.mp4" | tr -d '\r')
grep -a " SmallExpedition: " "$R/logcat.txt" | tr -d '\r' > "$R/game.txt"
bash tools/studio/audio.sh film "$R/game.txt" "$T0" "$D" "$R/sound.wav" | tee "$R/sound.txt"
if grep -q "^exact" "$R/sound.txt"; then SAY="Sound made on the PC from the game's log of every sound it played, not recorded"
else SAY="Sound made on the PC from the game's log of events, not recorded. Steps and creaks are approximate"; fi
echo "$SAY" > "$R/say.txt"
# As loud as a film may be, by the same amount all along: the balance is the game's.
UP=$(ffmpeg -hide_banner -i "$R/sound.wav" -af volumedetect -f null - 2>&1 | sed -n 's/.*max_volume: -\?\([0-9.]*\) dB.*/\1/p' | awk '{print ($1 > 1) ? $1 - 1 : 0}')
# The clip check_app.sh made is the same picture, smaller; without one, cut it the same way (tools/emu/clip.sh).
CLIP=$R/$1.mp4; SRC=$CLIP; CUT=""; [ -f "$CLIP" ] || { SRC=$R/raw.mp4; CUT="crop=1800:1800:180:300,scale=1080:1080:flags=lanczos,fps=30,"; }
cp "C:/Windows/Fonts/segoeui.ttf" "$R/say.ttf"
ffmpeg -hide_banner -loglevel error -y -i "$SRC" -i "$R/sound.wav" -filter_complex "[0:v]${CUT}drawtext=fontfile=$R/say.ttf:textfile=$R/say.txt:fontsize=22:fontcolor=white:box=1:boxcolor=black@0.55:boxborderw=8:x=(w-text_w)/2:y=h-text_h-16[v];[1:a]volume=${UP}dB[a]" \
  -map "[v]" -map "[a]" -c:v libx264 -preset veryfast -crf 23 -pix_fmt yuv420p -c:a aac -b:a 192k -shortest -movflags +faststart "$R/film.mp4"
rm -f "$R/say.ttf" "$R/say.txt"
echo "film: $R/film.mp4, $(ffprobe -v error -show_entries format=duration,size -of csv=p=0 "$R/film.mp4" | tr -d '\r')"
