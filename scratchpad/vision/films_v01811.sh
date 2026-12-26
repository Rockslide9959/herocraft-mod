#!/bin/bash
# VisionHarness v0.18.11 output -> docs/screenshots/v0.18.11/vision_revamp/ and the notes folder ($1). Run from the worktree root after a run.
FF="/c/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"
OUT="$PWD/docs/screenshots/v0.18.11/vision_revamp"; mkdir -p "$OUT"
cd run/screenshots || exit 1
[ -f arial.ttf ] || cp /c/Windows/Fonts/arial.ttf arial.ttf
q() { "$FF" -hide_banner -loglevel error -y "$@"; }
# sheet NAME COLUMNS still...: the middle 520x480 of each still, labelled
sheet() {
  local name=$1 cols=$2; shift 2; local in=() f="" n=0 lay=""
  for s in "$@"; do
    [ -f "vis_still_$s.png" ] || { echo "missing $s"; continue; }
    in+=(-i "vis_still_$s.png")
    f+="[$n]scale=-2:480,crop=min(iw\,520):480,drawtext=fontfile=arial.ttf:text='${s//_/ }':x=6:y=6:fontsize=20:fontcolor=white:box=1:boxcolor=black@0.5[p$n];"
    lay+="${lay:+|}$(( (n % cols) * 520 ))_$(( (n / cols) * 480 ))"; n=$((n+1))
  done
  local l=""; for ((i=0;i<n;i++)); do l+="[p$i]"; done
  q "${in[@]}" -filter_complex "$f${l}xstack=inputs=$n:layout=$lay:fill=black" -frames:v 1 "$OUT/$name.png" && echo "$name ($n)"
}
if [ -f vis_still_wide_front.png ]; then
  for w in wide slim; do
    sheet "look_$w" 4 ${w}_front ${w}_right ${w}_back ${w}_left ${w}_quarter ${w}_quarterback ${w}_top ${w}_crouch
    sheet "head_$w" 5 ${w}_head_{up,down,turned,turned_up,turned_down} ${w}_head_{up,down,turned,turned_up,turned_down}_front
  done
  sheet look_states 4 fly_side fly_behind fly_front hologram_building hologram_on hologram_draining diamond_front diamond_back
fi
rm -f list.txt
for v in tp fp; do for f in $(ls vis_${v}_*_000.png 2>/dev/null); do
  n=${f#vis_}; n=${n%_000.png}; t=${n#??_?_}; t=${t//_/ }; [ $v = fp ] && t="$t (first person)"
  c=$(ls vis_${n}_[0-9]*.png | wc -l)
  q -framerate 20 -start_number 0 -i "vis_${n}_%03d.png" -vf "scale=854:480,drawtext=fontfile=arial.ttf:text='$t':x=10:y=10:fontsize=24:fontcolor=white:box=1:boxcolor=black@0.5" -c:v libx264 -pix_fmt yuv420p -crf 21 "part_$n.mp4"
  echo "file 'part_$n.mp4'" >> list.txt
  q -start_number 0 -i "vis_${n}_%03d.png" -vf "select='not(mod(n\,$(( (c + 7) / 8 ))))',scale=320:180,drawtext=fontfile=arial.ttf:text='$t':x=4:y=4:fontsize=13:fontcolor=yellow:box=1:boxcolor=black@0.5,tile=8x1" -frames:v 1 "row_$n.png"
done; done
if [ -f list.txt ]; then
  q -f concat -safe 0 -i list.txt -c copy "$OUT/vision_moves.mp4"
  for v in tp fp; do
    r=(); n=0; l=""; for f in row_${v}_*.png; do r+=(-i "$f"); l+="[$n]"; n=$((n+1)); done
    [ $n -gt 1 ] && q "${r[@]}" -filter_complex "${l}vstack=inputs=$n" -frames:v 1 "$OUT/moves_$v.png"
  done
fi
for s in hud hud_shift move_list guide_0 guide_1 guide_2 guide_3; do [ -f vis_still_$s.png ] && cp vis_still_$s.png "$OUT/$s.png"; done
if [ -f vis_flight_000.png ]; then
  q -framerate 20 -start_number 0 -i vis_flight_%03d.png -c:v libx264 -pix_fmt yuv420p -crf 21 "$OUT/flight.mp4"
fi
[ -n "$1" ] && mkdir -p "$1/vision_revamp" && cp "$OUT"/* "$1/vision_revamp/"
ls -la "$OUT"
