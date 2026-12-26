#!/bin/bash
# Compiles, then films with VisionHarness in one go (one turn in the shared build queue). Usage: compile_and_film.sh look moves
set -o pipefail
./gradlew compileJava compileClientJava --console=plain 2>&1 | grep -E "error|BUILD|^\s+(symbol|location)" | tail -60 || exit 1
free=$(powershell.exe -NoProfile -Command "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)" | tr -d '\r')
busy=$(powershell.exe -NoProfile -Command "@(Get-Process javaw -ea 0).Count + @(Get-CimInstance Win32_Process -Filter \"Name like 'java%'\" | ? { \$_.CommandLine -match 'devlaunchinjector' }).Count" | tr -d '\r\n ')
echo "free $free GB, other clients $busy"
[ "$free" -ge 8 ] && [ "$busy" = 0 ] || { echo "no client now"; exit 4; }
mkdir -p run; echo "eula=true" > run/eula.txt; rm -f run/screenshots/vis_*.png
for m in "$@"; do
echo "$m" > run/visionshots.flag
node scratchpad/low_graphics_options.js run/options.txt
timeout 560 ./gradlew runClient --console=plain > run/film_$m.log 2>&1
echo "client exit $?"
grep -E "HARNESS|Exception|Mixin.*(fail|error)" run/film_$m.log | tail -80
done
