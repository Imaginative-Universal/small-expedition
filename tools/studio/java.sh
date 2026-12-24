#!/usr/bin/env bash
# Android Studio's Java for the lanes' PC tools, kept out of the emulator's way: two cores at most, below normal priority.
exec nice -n 10 "C:/Program Files/Android/Android Studio/jbr/bin/java" -XX:ActiveProcessorCount=2 "$@"
