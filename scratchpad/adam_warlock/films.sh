#!/bin/sh
# AdamWarlockHarness output -> docs/screenshots/v0.18.2/adam_warlock/: stills, four-side sheets, and an MP4 + frame sheet per film.
# Run from the worktree root after the harness run (frames in run/screenshots/aw_*).
FF="/c/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"
OUT="$PWD/docs/screenshots/v0.18.2/adam_warlock"
mkdir -p "$OUT"
cd run/screenshots || exit 1
[ -f arial.ttf ] || cp /c/Windows/Fonts/arial.ttf arial.ttf
for f in aw_still_*.png; do cp "$f" "$OUT/${f#aw_still_}"; done
for who in steve_wide alex_slim; do
	[ -f "aw_still_${who}_front.png" ] || continue
	"$FF" -hide_banner -loglevel error -y -i "aw_still_${who}_front.png" -i "aw_still_${who}_right.png" -i "aw_still_${who}_back.png" -i "aw_still_${who}_left.png" \
		-filter_complex "[0]crop=300:400:277:40[a];[1]crop=300:400:277:40[b];[2]crop=300:400:277:40[c];[3]crop=300:400:277:40[d];[a][b][c][d]hstack=inputs=4,scale=1600:-1:flags=neighbor" "$OUT/sheet_${who}.png"
done
for n in cocoon blast nova judgement portal quantum_step flight; do
	[ -f "aw_${n}_000.png" ] || continue
	"$FF" -hide_banner -loglevel error -y -framerate 20 -start_number 0 -i "aw_${n}_%03d.png" -c:v libx264 -pix_fmt yuv420p -crf 20 "$OUT/$n.mp4"
	count=$(ls aw_${n}_[0-9]*.png | wc -l)
	every=$(( (count + 19) / 20 ))
	"$FF" -hide_banner -loglevel error -y -start_number 0 -i "aw_${n}_%03d.png" -vf "select='not(mod(n\,$every))',scale=384:216,drawtext=fontfile=arial.ttf:text='%{n}':x=4:y=4:fontsize=16:fontcolor=yellow:box=1:boxcolor=black@0.5,tile=5x4" -frames:v 1 "$OUT/${n}_sheet.png"
	echo "$n ($count frames)"
done
