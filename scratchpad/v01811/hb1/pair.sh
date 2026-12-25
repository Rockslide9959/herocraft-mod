#!/bin/bash
# bash scratchpad/v01811/hb1/pair.sh <NEW out dir (drive path)> : pilot and watcher, two small clients (see Hb1Pair)
W="$(pwd -W)"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin/java.exe"; O="$1"; mkdir -p "$O" run/w
CFG="$(echo "$W/.gradle/loom-cache/launch.cfg" | sed 's/ /@@0020/g')"; [ -f run/w/options.txt ] || cp run/options.txt run/w/options.txt
node scratchpad/low_graphics_options.js run/options.txt; node scratchpad/low_graphics_options.js run/w/options.txt
go(){ d=$1; w=$2; shift 2; (cd "$W/$d" && "$J" "-Dfabric.dli.config=$CFG" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "-Dhb1.pair=$w" "-Dhb1.out=$O" "@$W/build/loom-cache/argFiles/runClient" -Xmx2G -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main "$@") > "$O/$w.log" 2>&1; }
go run pilot --username Pilot & A=$!
until grep -q "open=" "$O/pilot.log" 2>/dev/null || ! kill -0 $A 2>/dev/null; do sleep 1; done
go run/w watcher --username Watcher --quickPlayMultiplayer 127.0.0.1:25637 &
wait; grep -ah "HARNESS\|Exception" "$O/pilot.log" "$O/watcher.log" | sed 's/.*HARNESS\]//' | cut -c1-260 | head -40
