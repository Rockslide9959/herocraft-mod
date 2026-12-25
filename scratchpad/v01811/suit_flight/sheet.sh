#!/bin/bash
# sheet.sh NAME [fps] [step] [cols] [first] : frames run/screenshots/sf/NAME_NNNN.png -> MP4 + frame sheet in run/screenshots/sf_out
FF="C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"; n=$1; fps=${2:-20}; step=${3:-4}; cols=${4:-6}; first=${5:-0}
mkdir -p run/screenshots/sf_out; o=run/screenshots/sf_out/$n
"$FF" -y -loglevel error -framerate $fps -i "run/screenshots/sf/${n}_%04d.png" -vf "pad=ceil(iw/2)*2:ceil(ih/2)*2" -c:v libx264 -pix_fmt yuv420p -crf 27 -preset slow "$o.mp4"
"$FF" -y -loglevel error -i "run/screenshots/sf/${n}_%04d.png" -vf "select='gte(n,$first)*not(mod(n-$first,$step))',scale=300:-1,tile=${cols}x6" -frames:v 1 "$o.png"
