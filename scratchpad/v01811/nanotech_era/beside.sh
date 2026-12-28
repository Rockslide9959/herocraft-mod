#!/bin/bash
# The game's suit-up next to its approved preview, at real speed and then four times slower:
#   FFMPEG=<ffmpeg.exe> bash beside.sh <harness out>/<run> <previews_v2 dir> <work dir> <target dir> [marks]
R="$1"; P="$2"; W="$3"; O="$4"; M="${5:-16 17 18 19 20}"; mkdir -p "$W" "$O"
declare -A L=([16]=3.5 [17]=2.5 [18]=2.0 [19]=1.5 [20]=1.0) NAME=([16]="Mk XVI" [17]="Mk XVII" [18]="Mk XVIII" [19]="Mk XIX" [20]="Mk XX")
V="${VCODEC:--c:v h264_mf -b:v 5M}"
for m in $M; do d=${L[$m]}
  # both: .3 s before, on, .6 s worn, off, .4 s after (the game's pause is .1 s longer than the preview's)
  a=$(node -p "0.1"); on=$(node -p "$d+.9"); of=$(node -p "$d+.4"); g2=$(node -p "$d+1.0"); p2=$(node -p "$d+1.0")
  half="trim=0:$on,setpts=PTS-STARTPTS"
  "$FFMPEG" -y -v error -framerate 60 -i "$R/mark_${m}_front/screenshots/f%04d.png" -i "$P/mark_$m.mp4" -filter_complex "
    [0:v]scale=-2:720,crop=640:720,setsar=1,split[g1][g2];[1:v]trim=$a:$(node -p "$a+2*$d+1.4"),setpts=PTS-STARTPTS,crop=640:720,setsar=1,fps=60,split[q1][q2];
    [g1]trim=0:$on,setpts=PTS-STARTPTS[ga];[g2]trim=$g2,setpts=PTS-STARTPTS[gb];[ga][gb]concat[g];
    [q1]trim=0:$on,setpts=PTS-STARTPTS[qa];[q2]trim=$on,setpts=PTS-STARTPTS[qb];[qa][qb]concat[q];
    [q][g]hstack=shortest=1,split[x][y];[y]setpts=4*PTS[z];[x][z]concat,fps=60[v]" -map "[v]" $V -pix_fmt yuv420p "$W/b$m.mp4" || exit 1
  cp "$W/b$m.mp4" "$O/mark_${m}_beside.mp4"
  "$FFMPEG" -y -v error -i "$W/b$m.mp4" -vf "trim=0.3:$(node -p "2*$d+1.2"),fps=$(node -p "Math.min(30,16/(2*$d+.9))"),scale=426:-2,tile=4x4:padding=4" -frames:v 1 "$O/mark_${m}_beside_sheet.png"
  echo "mark $m done"
done
