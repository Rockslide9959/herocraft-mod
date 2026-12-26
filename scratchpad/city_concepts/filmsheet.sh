#!/bin/bash
# bash filmsheet.sh film.mp4 seconds-between-frames cols [rows]   -> film_sheet.jpg next to it
FF="${FFMPEG:-C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe}"
"$FF" -nostdin -y -loglevel error -ss "${5:-0.8}" -i "$1" -vf "fps=1/$2,scale=640:-1,tile=$3x${4:-4}" -frames:v 1 -q:v 3 "${1%.mp4}_sheet.jpg"
