#!/bin/bash
# FFMPEG=<ffmpeg.exe> bash film.sh <work> <out dir> [marks]     each suit's film + sheet; with no marks also all five (marks "none": only that) side by side
# <work> holds out/ (build.sh) and wearer.png (mk12_nanotech/make_skin.js). Run it with low priority; it stops when a game of the user's opens.
W="$1"; O="$2"; M="${3:-16 17 18 19 20}"; TEX=src/main/resources/assets/projecthero/textures/armor; TH=${THREADS:-6}; mkdir -p "$O"; cp -n C:/Windows/Fonts/segoeuib.ttf "$W/f.ttf"
free() { ! tasklist.exe 2>/dev/null | grep -qi '^javaw.exe\|^Minecraft.exe'; }
name() { case $1 in 16) echo "Mk XVI Extremis";; 17) echo "Mk XVII Bleeding Edge";; 18) echo "Mk XVIII Endo-Sym";; 19) echo "Mk XIX Model Prime";; 20) echo "Mk XX Godkiller";; esac; }
J() { java -XX:ActiveProcessorCount=8 -Djava.awt.headless=true -Dthreads=$TH "$@"; }
[ "$M" = none ] && M=""; for m in $M; do free || { echo "a game is open: stopped before mark $m"; exit 77; }
  vf=""; n=0; pt=""; px=""
  while IFS='|' read -r at tx; do tx="${tx%$'\r'}"; if [ -n "$px" ]; then printf '%s: %s' "$(name $m)" "$px" > "$W/c${m}_$n.txt"; vf="$vf,drawtext=fontfile=f.ttf:textfile=c${m}_$n.txt:fontsize=26:fontcolor=white:box=1:boxcolor=black@0.45:boxborderw=9:x=24:y=24:enable='gte(t,$pt)*lt(t,$at)'"; n=$((n+1)); fi; pt=$at; px="$tx"; done < <(java -cp "$W/out" EraPreview plan x x $m)
  J -cp "$W/out" EraPreview film $TEX "$W/wearer.png" $m - | (cd "$W" && "$FFMPEG" -y -v error -f rawvideo -pix_fmt rgb24 -s 1280x720 -r 60 -i - -vf "${vf#,}" -c:v libx264 -threads 4 -preset medium -crf 19 -pix_fmt yuv420p -movflags +faststart m$m.mp4) || exit 1
  cp "$W/m$m.mp4" "$O/mark_${m}.mp4"; bash "$(dirname "$0")/sheet.sh" "$W" "$O" $m; echo "mark $m done"
done
[ -n "$3" ] && [ "$3" != none ] && exit 0
for m in 16 17 18 19 20; do free || { echo "a game is open: stopped at the five"; exit 77; }; J -Dw=384 -cp "$W/out" EraPreview side $TEX "$W/wearer.png" $m - | "$FFMPEG" -y -v error -f rawvideo -pix_fmt rgb24 -s 384x720 -r 60 -i - -c:v libx264 -threads 4 -crf 12 -pix_fmt yuv420p "$W/s$m.mp4" || exit 1; printf '%s' "$(name $m)" > "$W/n$m.txt"; done
fc=""; for i in 0 1 2 3 4; do fc="$fc[$i]drawtext=fontfile=f.ttf:textfile=n$((16+i)).txt:fontsize=24:fontcolor=white:box=1:boxcolor=black@0.45:boxborderw=8:x=(w-tw)/2:y=24[v$i];"; done
(cd "$W" && "$FFMPEG" -y -v error -i s16.mp4 -i s17.mp4 -i s18.mp4 -i s19.mp4 -i s20.mp4 -filter_complex "$fc[v0][v1][v2][v3][v4]hstack=5" -c:v libx264 -threads 4 -preset medium -crf 19 -pix_fmt yuv420p -movflags +faststart all.mp4 && "$FFMPEG" -y -v error -i all.mp4 -vf "trim=0:8.6,fps=2,scale=900:-2,tile=3x6:padding=4" -frames:v 1 all.png)
cp "$W/all.mp4" "$O/all_five.mp4"; cp "$W/all.png" "$O/all_five_sheet.png"; ls -la "$O"
