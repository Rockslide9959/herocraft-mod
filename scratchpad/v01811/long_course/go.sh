# go.sh <out dir> <over|A|B> <ticks a second> <film|chase|plain> ["SEED PLACE DISTANCE"]   run in the background, from the worktree
N="C:/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997"
FF="C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"; mkdir -p "$1" run
printf '%s\n' "$1" "$FF" "$2" "$3" "$4" "$5" > run/longcourse.flag
node scratchpad/low_graphics_options.js run/options.txt
bash "$N/${GRADLE:-gradle_own.sh}" long-course ./gradlew runClient --console=plain > "$1/$2_$4_client.txt" 2>&1; echo "exit $?"; rm -f run/longcourse.flag
rm -rf run/saves/LONGCOURSE_*
grep "\[LONG\]" "$1/$2_$4_client.txt" | grep -v "\] D " | cut -c1-240 | tail -60
