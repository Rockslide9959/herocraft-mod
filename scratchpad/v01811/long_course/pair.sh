# pair.sh <out dir> <A|B> "SEED pair 24"   a call with a real second player watching (background; compile first: clientClasses configureClientLaunch)
W="$(pwd -W)"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin/java.exe"; O="$1"; mkdir -p "$O" run/w; rm -f "$O"/cue_*
FF="C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe"; CFG="$(echo "$W/.gradle/loom-cache/launch.cfg" | sed 's/ /@@0020/g')"
printf '%s\n' "$O" "$FF" "$2" ${RATE:-5} film "$3" > run/longcourse.flag; printf '%s\n' "$O" "$FF" W ${RATE:-5} film "$3" > run/w/longcourse.flag
[ -f run/w/options.txt ] || cp run/options.txt run/w/options.txt; node scratchpad/low_graphics_options.js run/options.txt; node scratchpad/low_graphics_options.js run/w/options.txt
go(){ d=$1; n=$2; shift 2; (cd "$W/$d" && "$J" "-Dfabric.dli.config=$CFG" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "@$W/build/loom-cache/argFiles/runClient" -Xmx3G -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main "$@") > "$O/$n.txt" 2>&1; }
go run host --username Pilot & A=$!
until grep -q "open=" "$O/host.txt" 2>/dev/null || ! kill -0 $A 2>/dev/null; do sleep 1; done
go run/w guest --username Watcher --quickPlayMultiplayer 127.0.0.1:25641 &
wait; rm -f run/longcourse.flag run/w/longcourse.flag; rm -rf run/saves/LONGCOURSE_*
grep -ah "\[LONG\]" "$O/host.txt" "$O/guest.txt" | grep -v "\] D " | cut -c1-220 | tail -60
