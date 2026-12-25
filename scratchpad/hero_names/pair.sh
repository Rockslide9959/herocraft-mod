#!/bin/bash
# pair.sh <out dir (drive path)> : two small clients one after the other, no Gradle (compile with the harness installed first: ./gradlew clientClasses configureClientLaunch)
W="$(pwd -W)"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin/java.exe"; O="$1"; mkdir -p "$O" run/w
CFG="$(echo "$W/.gradle/loom-cache/launch.cfg" | sed 's/ /@@0020/g')"; rm -f "$O/cues"; [ -f run/w/options.txt ] || cp run/options.txt run/w/options.txt
node scratchpad/low_graphics_options.js run/options.txt; node scratchpad/low_graphics_options.js run/w/options.txt
go(){ d=$1; w=$2; shift 2; (cd "$W/$d" && "$J" "-Dfabric.dli.config=$CFG" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "-Dpair.watch=$w" "-Dpair.cues=$O/cues" "-Dpair.out=$O" ${TAKES:+-Dpair.takes=$TAKES} "@$W/build/loom-cache/argFiles/runClient" -Xmx2G -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main "$@") > "$O/$w.log" 2>&1; }
go run false --username Pilot & A=$!
until grep -q "open=" "$O/false.log" 2>/dev/null || ! kill -0 $A 2>/dev/null; do sleep 1; done
go run/w true --username Watcher --quickPlayMultiplayer 127.0.0.1:25633 &
wait; grep -ah "HARNESS\|Exception" "$O/false.log" "$O/true.log" | cut -c1-200 | head -40
