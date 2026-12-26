#!/bin/bash
# v0.18.11 laser visions: one film run (LaserVisionsFilmHarness must be installed), inside gradle_own.sh:
#   bash <gradle_own.sh> <session> bash scratchpad/v01811_laser_film.sh <absolute out dir> [regex of beams | perf] [file to wait for]
if [ -n "$3" ]; then
  until grep -q "\[own\].*done" "$3"; do sleep 1; done
  grep -q "exit 0" "$3" || { echo "the compile before this failed"; exit 1; }
fi
mkdir -p run; printf '%s\n%s\n' "$1" "$2" > run/lvfilm.flag
node scratchpad/low_graphics_options.js run/options.txt
for i in $(seq 60); do
  free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)" | tr -d '\r')
  [ "$free" -ge 8 ] && break; echo "only $free GB free, waiting"; sleep 10
done
[ "$free" -ge 8 ] || exit 4
./gradlew runClient --console=plain > run/lvfilm.log 2>&1
rm -f run/lvfilm.flag
grep -E "\[HARNESS\]|error:|BUILD|Exception" run/lvfilm.log | cut -c1-220 | tail -60
grep -q "\[HARNESS\] done" run/lvfilm.log
