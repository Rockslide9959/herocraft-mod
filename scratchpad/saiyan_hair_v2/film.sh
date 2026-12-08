#!/bin/bash
# after a "hairfilm" harness run (scratchpad/saiyan_aura_v2/run.sh): every form's hair in one MP4 and a sheet
O=docs/screenshots/v0.18.2/saiyan_looks; FF="C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe"; D=$(mktemp -d); n=0; L=""
for f in ssj ssj2 ssj3 ssj4 ssg ssb ui_sign mastered_ui; do
	F=run/saiyanlooks_out/screenshots/film_hair_$f
	for p in $F/f*.png; do cp "$p" "$D/$(printf %04d $n).png"; n=$((n+1)); done
	L="$L $(ls $F/f*.png | sed -n '30p;51p;64p;77p')"
done
"$FF" -y -loglevel error -framerate 20 -i "$(cygpath -m $D)/%04d.png" -vf scale=960:-2 -c:v h264_mf -b:v 4M -pix_fmt yuv420p $O/hair_all_forms.mp4
node scratchpad/contact_sheet.js $O/hair_all_forms_sheet.png 4 0.5 $L; rm -rf "$D"
