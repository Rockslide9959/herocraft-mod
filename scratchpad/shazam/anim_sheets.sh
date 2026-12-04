#!/bin/sh
# Close-up frame sheets (centre crop, every Nth frame up to 24 tiles) from run/screenshots/<dir>/sza_*. Usage: sh anim_sheets.sh <dir> <tag>
FF="/c/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"
SRC="$PWD/run/screenshots/$1"; OUT="$PWD/docs/screenshots/v0177/shazam_anim_audit/$2"
mkdir -p "$OUT"; cd "$SRC" || exit 1
[ -f arial.ttf ] || cp /c/Windows/Fonts/arial.ttf arial.ttf
for f in sza_*_000.png; do
	n=${f%_000.png}; n=${n#sza_}
	count=$(ls sza_${n}_[0-9]*.png | wc -l); every=$(( (count + 23) / 24 ))
	case $n in fp_*) crop="iw:ih:0:0";; *) crop="iw*0.46:ih*0.62:iw*0.27:ih*0.14";; esac
	"$FF" -hide_banner -loglevel error -y -start_number 0 -i "sza_${n}_%03d.png" -vf "select='not(mod(n\,$every))',crop=$crop,scale=320:-2,drawtext=fontfile=arial.ttf:text='%{n}':x=4:y=4:fontsize=16:fontcolor=yellow:box=1:boxcolor=black@0.5,tile=6x4" -frames:v 1 "$OUT/${n}_closeup.png"
done
