#!/bin/bash
# bash scratchpad/mars_client.sh <mode> : waits until no Minecraft runs (the user's or another session's), then one film client.
mode=$1
busy() { powershell -NoProfile -Command "@(Get-CimInstance Win32_Process -Filter \"name='java.exe' or name='javaw.exe'\" | Where-Object { \$_.Name -eq 'javaw.exe' -or \$_.CommandLine -match 'KnotClient|devlaunchinjector|DevLaunchInjector|runClient' }).Count" | tr -d '\r'; }
for i in $(seq 1 200); do n=$(busy); [ "$n" = "0" ] && break; [ $((i % 10)) = 1 ] && echo "waiting, $n running"; sleep 15; done
rm -rf "run/mars_out_$mode" run/saves/MARS_*
echo "mars_out_$mode|$mode" > run/mars.flag
node scratchpad/low_graphics_options.js run/options.txt
./gradlew runClient --console=plain > "run/mars_$mode.log" 2>&1
rm -f run/mars.flag
grep -E "HARNESS|error:|Exception|Caused" "run/mars_$mode.log" | head -80
