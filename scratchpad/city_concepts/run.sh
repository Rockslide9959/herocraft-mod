#!/bin/bash
# bash run.sh <scene> [--shots=..] [--only=..] [--out=..]
SP="C:/Users/ethan/AppData/Local/Temp/claude/s/755694561076/scratchpad"
export MC_ASSETS="${MC_ASSETS:-$SP/mc/assets/minecraft}" CONCEPT_TMP="${CONCEPT_TMP:-$SP/tmp}"
node "$(dirname "$0")/server.js" "$@"
