#!/bin/bash
# shoot.sh <regex> <out dir> : installs the harness, films or photographs what matches, removes it again. Refuses while the user's game runs.
[ "$(powershell -NoProfile -Command "@(Get-CimInstance Win32_Process -Filter \"Name like 'java%'\" | ? { \$_.CommandLine -match 'herocraft test' }).Count" | tr -d '\r')" = 0 ] || { echo "the user is playing"; exit 5; }
node scratchpad/capes/harness.js install
printf '%s\n%s\n' "$2" "$1" > run/capefilm.flag
node scratchpad/low_graphics_options.js run/options.txt
./gradlew runClient > run/film.log 2>&1
grep -a "HARNESS\|Exception\|error:\|FAILED" run/film.log | cut -c1-220 | tail -${3:-12}
node scratchpad/capes/harness.js remove
