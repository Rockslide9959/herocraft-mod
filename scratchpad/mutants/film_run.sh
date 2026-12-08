#!/bin/sh
# sh scratchpad/mutants/film_run.sh "<parts>" -- waits until no other test client runs, stays away from the user's Minecraft, then films.
while powershell -NoProfile -Command "if (Get-CimInstance Win32_Process | ? { \$_.Name -like 'java*' -and \$_.CommandLine -match 'DevLaunch' -and \$_.CommandLine -match 'dli.env=client' }) { exit 0 } else { exit 1 }"; do sleep 10; done
if tasklist | grep -qi javaw.exe; then echo "MINECRAFT OPEN"; exit 9; fi
node scratchpad/low_graphics_options.js run/options.txt
rm -f run/screenshots/mu_*; printf '%s' "$1" > run/mutantshots.flag
./gradlew runClient > run/mutants.log 2>&1; echo "exit $?"
grep -E 'HARNESS|Mixin apply.*failed|Reported exception|Caused by' run/mutants.log | head -${2:-90}
