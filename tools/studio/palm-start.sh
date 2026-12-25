#!/usr/bin/env bash
# People at the start, holding out an open palm for the camp (app/src/pc/.../play/PalmStart.kt), 300 of each kind; run as tools/studio/first-rope.sh runs its own.
#   PEOPLE=1000 bash tools/studio/palm-start.sh      STORY="Newcomer 17" bash tools/studio/palm-start.sh   one, line by line
WHAT=PalmStart exec bash "$(dirname "$0")/first-rope.sh"
