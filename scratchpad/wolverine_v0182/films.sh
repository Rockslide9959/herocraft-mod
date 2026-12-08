#!/bin/sh
# WolverineHarness frames -> docs/screenshots/v0.18.2/wolverine/: stills, and an MP4 + frame sheet per film. Run from the worktree root.
FF="/c/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"
OUT="$PWD/docs/screenshots/v0.18.2/wolverine"; mkdir -p "$OUT"; cd run/screenshots || exit 1
[ -f arial.ttf ] || cp /c/Windows/Fonts/arial.ttf arial.ttf
for f in wv_still_*.png; do [ -f "$f" ] && cp "$f" "$OUT/${f#wv_still_}"; done
for f in wv_*_000.png; do
	n=${f#wv_}; n=${n%_000.png}; rate=20; case $n in death_surge|chamber_*) rate=10;; esac
	"$FF" -hide_banner -loglevel error -y -framerate $rate -start_number 0 -i "wv_${n}_%03d.png" -c:v libx264 -pix_fmt yuv420p -crf 22 "$OUT/$n.mp4"
	count=$(ls wv_${n}_[0-9]*.png | wc -l); every=$(( (count + 19) / 20 ))
	"$FF" -hide_banner -loglevel error -y -start_number 0 -i "wv_${n}_%03d.png" -vf "select='not(mod(n\,$every))',scale=384:216,drawtext=fontfile=arial.ttf:text='%{n}':x=4:y=4:fontsize=16:fontcolor=yellow:box=1:boxcolor=black@0.5,tile=5x4" -frames:v 1 "$OUT/${n}_sheet.png"
	echo "$n ($count frames)"
done
