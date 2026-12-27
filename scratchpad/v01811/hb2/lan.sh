#!/bin/bash
# two clients, no Gradle: the pilot opens its world to LAN, the watcher joins and films.  bash lan.sh <log dir>   (run/ and run2/hb2film.flag first)
W="$(pwd -W)"; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin/java.exe"; CFG="$(echo "${DLI:-$W/.gradle/loom-cache/launch.cfg}" | sed 's/ /@@0020/g')"; L="$1"; rm -f "$L/run.log" "$L/run2.log"
go(){ (cd "$W/$1" && "$J" "-Dfabric.dli.config=$CFG" -Dfabric.dli.env=client -Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient "@${ARGS:-$W/build/loom-cache/argFiles/runClient}" -Xmx3G -XX:StackShadowPages=32 -Dfile.encoding=UTF-8 net.fabricmc.devlaunchinjector.Main "${@:2}") > "$L/$1.log" 2>&1; }
go run --username Pilot & A=$!
until grep -q "open=true\|open=false" "$L/run.log" 2>/dev/null || ! kill -0 $A 2>/dev/null; do sleep 3; done
go run2 --username Watcher --quickPlayMultiplayer 127.0.0.1:25611 &
wait
