#!/bin/bash
# v0.18.11 laser visions with the modpack's mods (Sodium, ImmediatelyFast, ...): the finished jar in a real game. LaserVisionsFilmHarness must
# be installed. The "herocraft test" instance is only read.   bash <gradle_own.sh> <session> bash scratchpad/v01811_laser_pack.sh <absolute out dir> [regex | perf]
D=scratchpad/v01811/gecko_check; R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"
rm -rf $R; mkdir -p $R/mods $R/run
cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/run/
printf '%s\n%s\n' "$1" "$2" > $R/run/lvfilm.flag
node scratchpad/low_graphics_options.js $R/run/options.txt
for i in $(seq 60); do
  free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)" | tr -d '\r')
  [ "$free" -ge 8 ] && break; echo "only $free GB free, waiting"; sleep 10
done
[ "$free" -ge 8 ] || exit 4
./gradlew -I $D/prod.gradle realGame --console=plain > $R/out.txt 2>&1
grep -E "\[HARNESS\]|error:|BUILD|Mixin apply|InvalidInjection|GL error" $R/out.txt | cut -c1-220 | tail -60
grep -q "\[HARNESS\] done" $R/out.txt && ! grep -qE "Mixin apply .*failed|InvalidInjection" $R/out.txt
