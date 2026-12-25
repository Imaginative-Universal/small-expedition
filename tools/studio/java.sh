#!/usr/bin/env bash
# Android Studio's Java for the lanes' PC tools, kept out of the emulator's way: two cores at most, below normal priority.
# At most 4 at once on this PC (12 at once made every one of them ten times slower). The others wait here for a place.
# URGENT=1 bash tools/studio/java.sh ...   may take two more places: only for what the owner is waiting for.
SLOTS="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)/build/slots"; mkdir -p "$SLOTS"
MOST=4; [ -n "$URGENT" ] && MOST=6
mine=""; trap '[ -n "$mine" ] && rm -f "$mine/pid" && rmdir "$mine" 2>/dev/null' EXIT
while [ -z "$mine" ]; do
  for i in $(seq $MOST -1 1); do
    s="$SLOTS/$i"
    if mkdir "$s" 2>/dev/null; then echo $$ > "$s/pid"; mine="$s"; break; fi
    # A place whose holder is gone is free again.
    p=$(cat "$s/pid" 2>/dev/null); [ -n "$p" ] && ! kill -0 "$p" 2>/dev/null && rm -f "$s/pid" && rmdir "$s" 2>/dev/null
  done
  [ -z "$mine" ] && sleep 1
done
nice -n 10 "C:/Program Files/Android/Android Studio/jbr/bin/java" -XX:ActiveProcessorCount=2 "$@"
