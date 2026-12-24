#!/bin/bash
# waits (up to 25 min) until no other test client runs, then films what run/capefilm.flag asks for
for i in $(seq 100); do
	n=$(powershell -NoProfile -Command "@(Get-CimInstance Win32_Process -Filter \"Name='java.exe' or Name='javaw.exe'\" | Where-Object { \$_.CommandLine -match 'KnotClient|devlaunch|runClient' }).Count" | tr -d '\r')
	[ "$n" = 0 ] && break
	sleep 15
done
[ "$n" = 0 ] || { echo "another client is still running"; exit 4; }
node scratchpad/low_graphics_options.js run/options.txt
./gradlew runClient > run/film.log 2>&1
echo exit $?
grep -a "HARNESS\|Exception" run/film.log | cut -c1-200 | tail -40
