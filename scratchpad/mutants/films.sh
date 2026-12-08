#!/bin/sh
# MutantsHarness frames (run/screenshots/mu_*) -> docs/screenshots/v0.18.2/mutants/: stills, and an MP4 + frame sheet per film.
FF="/c/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"
OUT="$PWD/docs/screenshots/v0.18.2/mutants"; mkdir -p "$OUT"
cd run/screenshots || exit 1
[ -f arial.ttf ] || cp /c/Windows/Fonts/arial.ttf arial.ttf
for f in mu_still_*.png; do [ -f "$f" ] && cp "$f" "$OUT/${f#mu_still_}"; done
[ -f mu_still_rogue_front.png ] && "$FF" -hide_banner -loglevel error -y -i mu_still_rogue_front.png -i mu_still_rogue_right.png -i mu_still_rogue_back.png -i mu_still_rogue_left.png \
	-filter_complex "[0]crop=300:400:277:40[a];[1]crop=300:400:277:40[b];[2]crop=300:400:277:40[c];[3]crop=300:400:277:40[d];[a][b][c][d]hstack=inputs=4,scale=1600:-1:flags=neighbor" "$OUT/rogue_suit.png" \
	&& rm -f "$OUT"/rogue_front.png "$OUT"/rogue_right.png "$OUT"/rogue_back.png "$OUT"/rogue_left.png
for n in $(ls mu_*_000.png | sed 's/^mu_//; s/_000.png$//'); do
	"$FF" -hide_banner -loglevel error -y -framerate 20 -start_number 0 -i "mu_${n}_%03d.png" -c:v libx264 -pix_fmt yuv420p -crf 27 "$OUT/$n.mp4"
	count=$(ls mu_${n}_[0-9][0-9][0-9].png | wc -l); every=$(( (count + 19) / 20 ))
	"$FF" -hide_banner -loglevel error -y -start_number 0 -i "mu_${n}_%03d.png" -vf "select='not(mod(n\,$every))',scale=384:216,drawtext=fontfile=arial.ttf:text='%{n}':x=4:y=4:fontsize=16:fontcolor=yellow:box=1:boxcolor=black@0.5,tile=5x4" -frames:v 1 "$OUT/${n}_sheet.png"
	echo "$n ($count frames)"
done
