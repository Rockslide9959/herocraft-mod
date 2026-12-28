#!/bin/bash
# FFMPEG=<ffmpeg.exe> bash unit_sheet.sh <work> <out dir> <the user's reference.png>     the chest units: old and new, front and side, and the Mk XVII next to the reference
W="$1"; O="$2"; U="$W/units"; mkdir -p "$O"; cp -n C:/Windows/Fonts/segoeuib.ttf "$W/f.ttf"
java -XX:ActiveProcessorCount=2 -Djava.awt.headless=true -cp "$W/out" UnitSheet src/main/resources/assets/projecthero/textures/armor "$W/wearer.png" "$U" || exit 1
T="fontfile=../f.ttf:fontcolor=white:box=1:boxcolor=black@0.5:boxborderw=6"; n=0; i=""; f=""
name() { case $1 in 12) echo "Mk XII Wraith";; 16) echo "Mk XVI Extremis";; 17) echo "Mk XVII Bleeding Edge";; 18) echo "Mk XVIII Endo-Sym";; 19) echo "Mk XIX Model Prime";; 20) echo "Mk XX Godkiller";; esac; }
cd "$U"; rows=""; for r in "old:OLD" "new:NEW" "oldside:OLD, side" "newside:NEW, side" "suit:NEW as the suit's reactor"; do k=${r%%:*}; line=""; printf '%s' "${r#*:}" > r_$k.txt
  for m in 12 16 17 18 19 20; do printf '%s' "$(name $m)" > n_$m.txt; i="$i -i ${k}_$m.png"; f="$f[$n]drawtext=$T:textfile=n_$m.txt:fontsize=22:x=10:y=10,drawtext=$T:textfile=r_$k.txt:fontsize=22:x=10:y=h-th-12,pad=iw+4:ih+4[c$n];"; line="$line[c$n]"; n=$((n+1)); done; f="$f${line}hstack=6[$k];"; rows="$rows[$k]"; done
"$FFMPEG" -y -v error $i -filter_complex "$f${rows}vstack=5" -frames:v 1 units.png
"$FFMPEG" -y -v error -i "$3" -i close_17.png -filter_complex "[0]crop=44:44:66:90,scale=720:720:flags=lanczos,drawtext=$T:text='Your picture (zoomed in)':fontsize=26:x=14:y=14[a];[1]drawtext=$T:text='Mk XVII, new':fontsize=26:x=14:y=14[b];[a][b]hstack" -frames:v 1 close.png
cd - > /dev/null; cp "$U/units.png" "$O/units_old_and_new.png"; cp "$U/close.png" "$O/mark_17_next_to_reference.png"
