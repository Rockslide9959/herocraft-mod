#!/bin/bash
# tiles.sh <out.jpg> <cols> <width> <crop or -> <images...> : lays pictures out in a grid
FF="C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"; o=$1 c=$2 w=$3 k=$4; shift 4
l=$(mktemp -d); i=0; for f in "$@"; do cp "$f" $l/$(printf %03d $i).png; i=$((i+1)); done
[ "$k" = - ] && k="iw:ih:0:0"
"$FF" -y -v error -i "$(cygpath -m $l)/%03d.png" -vf "crop=$k,scale=$w:-1:flags=lanczos,tile=${c}x$(( (i+c-1)/c )):padding=3" -frames:v 1 -q:v 2 "$o"; rm -r "$l"
