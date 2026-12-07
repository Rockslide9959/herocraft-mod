#!/bin/sh
# v0.18.2 Shazam touch-ups: films, frame sheets and stills from a ShazamTouchHarness run. Run from the worktree root.
FF="/c/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"
OUT="$PWD/docs/screenshots/v0.18.2/shazam"
mkdir -p "$OUT"; cd run/screenshots || exit 1
Q="-hide_banner -loglevel error -y"
for n in tp_child tp_back fp_child fp_back tp_night; do
	"$FF" $Q -framerate 20 -i "szt_${n}_%03d.png" -c:v libx264 -pix_fmt yuv420p -crf 20 "$OUT/$n.mp4"
	"$FF" $Q -i "szt_${n}_%03d.png" -vf "select='gte(n,8)*lt(n,48)*not(mod(n,2))',scale=480:-2,tile=5x4" -frames:v 1 "$OUT/${n}_sheet.png"
done
for k in steve alex; do "$FF" $Q -i "szt_neck_${k}_%d.png" -vf "scale=640:-2,tile=4x2" -frames:v 1 "$OUT/neck_$k.png"; done
"$FF" $Q -i szt_size_regular.png -i szt_size_child.png -i szt_full_steve.png -i szt_full_alex.png -filter_complex "[0]crop=340:ih[a];[1]crop=340:ih[b];[2]crop=340:ih[c];[3]crop=340:ih[d];[a][b][c][d]hstack=4" "$OUT/sizes.png"
cp szt_hud_child.png "$OUT/hud_child.png"
