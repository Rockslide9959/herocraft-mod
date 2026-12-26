#!/bin/bash
# bash sheet.sh out.jpg cols width file...   (contact sheet)
FF="${FFMPEG:-C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe}"; out=$1; cols=$2; w=$3; shift 3; n=$#; rows=$(( (n+cols-1)/cols )); in=(); fc=""; l=""; i=0
for f in "$@"; do in+=(-i "$f"); fc+="[$i:v]scale=$w:-1,setsar=1[v$i];"; l+="[v$i]"; x=$((i%cols)); y=$((i/cols)); lay+="${lay:+|}$((x*w))_$((y*w*9/16))"; i=$((i+1)); done
if [ $n = 1 ]; then "$FF" -nostdin -y -loglevel error "${in[@]}" -vf scale=$w:-1 -q:v 3 "$out"; else "$FF" -nostdin -y -loglevel error "${in[@]}" -filter_complex "$fc${l}xstack=inputs=$n:layout=$lay:fill=black" -frames:v 1 -q:v 3 "$out"; fi
