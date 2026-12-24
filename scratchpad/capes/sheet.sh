#!/bin/bash
# sheet.sh <frames dir> <out.jpg> <first> <every> <cols x rows> [crop]
"C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe" -y -v error -start_number $3 -i "$1/screenshots/f%05d.png" -vf "select='not(mod(n,$4))',crop=${6:-300:300:160:80},scale=${7:-300}:-1:flags=neighbor,tile=$5:padding=2" -frames:v 1 -vsync 0 -q:v 3 "$2"
