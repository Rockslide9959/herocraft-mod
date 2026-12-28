#!/bin/bash
# bash pic.sh name,name,...   makes Latveria, renders these views and puts them on sheets of four. SP = working folder (mc/ = the game's assets), FFMPEG.
SP="${SP:-C:/Users/ethan/AppData/Local/Temp/claude/s/413809224440/scratchpad}"; export FFMPEG="${FFMPEG:-/c/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe}"; mkdir -p "$SP/o"
[ -n "$ONLY" ] || MC=$SP/mc timeout 280 node make.js --shots "$1" --out "$SP/o" ${2:-} 2>&1 | grep -vE ' ms$' | tail -60
[ "${PIPESTATUS[0]}" = 0 ] || exit 1
i=1; set -- $(echo "$1" | tr ',' ' '); while [ $# -gt 0 ]; do l=""; for k in 1 2 3 4; do [ $# -gt 0 ] && { f=$(ls "$SP/o/$1"*.png | head -1); l="$l $f"; shift; }; done; n=$(echo $l | wc -w); node sheet.js "$SP/o/s$i.png" $([ $n -gt 1 ] && echo 2 || echo 1) 960 $l & i=$((i+1)); done; wait
