# go.sh <out dir> <over|A|B> <ticks a second> <film|plain>   run in the background: a filmed run takes many minutes
FF="C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"; mkdir -p "$1" run
printf '%s\n' "$1" "$FF" "$2" "$3" "$4" > run/longcourse.flag
node scratchpad/low_graphics_options.js run/options.txt
./gradlew runClient --console=plain > "$1/$2_$4_client.txt" 2>&1; echo "exit $?"; rm -f run/longcourse.flag
rm -rf run/saves/LONGCOURSE_*
grep "\[LONG\]" "$1/$2_$4_client.txt" | grep -v "\] D " | cut -c1-240 | tail -60
