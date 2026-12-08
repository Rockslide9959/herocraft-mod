#!/bin/bash
# bash scratchpad/mars_client.sh <mode> : waits until no Minecraft runs (the user's or another session's), then one film client.
# The harness is only in the tree while the client runs.
mode=$1
busy() { powershell -NoProfile -Command "@(Get-CimInstance Win32_Process -Filter \"name='java.exe' or name='javaw.exe'\" | Where-Object { \$_.Name -eq 'javaw.exe' -or \$_.CommandLine -match 'KnotClient|devlaunchinjector|DevLaunchInjector|runClient' }).Count" | tr -d '\r'; }
[ -n "$NOWAIT" ] && [ "$(busy)" != "0" ] && { echo "a Minecraft is open: skipped"; exit 1; }
i=0
until [ "$(busy)" = "0" ]; do i=$((i + 1)); [ $((i % 40)) = 1 ] && echo "waiting"; sleep 15; done
rm -rf "run/mars_out_$mode" run/saves/MARS_*
echo "mars_out_$mode|$mode" > run/mars.flag
node scratchpad/low_graphics_options.js run/options.txt
node scratchpad/mk_mars_harness.js on
./gradlew runClient --console=plain > "run/mars_$mode.log" 2>&1
rm -f run/mars.flag
node scratchpad/mk_mars_harness.js off
grep -E "HARNESS|error:|Exception|Caused" "run/mars_$mode.log" | grep -v "bump at" | head -80
