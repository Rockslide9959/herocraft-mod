#!/bin/bash
# v0.18.11 laser visions with the modpack's mods (Sodium, ImmediatelyFast, ...): the finished jar in a real game. LaserVisionsFilmHarness must
# be installed. The "herocraft test" instance is only read.   bash <gradle_own.sh> <session> bash scratchpad/v01811_laser_pack.sh <absolute out dir> [regex | perf]
# Closes its own client when the world isn't loaded 3 minutes after the game starts; the harness closes it after 8 minutes at the latest.
R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"
rm -rf $R; mkdir -p $R/mods $R/seed
cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/seed/
printf '%s\n%s\n' "$1" "$2" > $R/seed/lvfilm.flag
printf 'version:3955\nonboardAccessibility:false\npauseOnLostFocus:false\ntutorialStep:none\nskipMultiplayerWarning:true\n' > $R/seed/options.txt
node scratchpad/low_graphics_options.js $R/seed/options.txt
grep -q "^soundCategory_master:0.05" $R/seed/options.txt || { echo "volume not set, not starting"; exit 5; }
for i in $(seq 60); do
  free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)" | tr -d '\r')
  [ "$free" -ge 8 ] && break; echo "only $free GB free, waiting"; sleep 10
done
[ "$free" -ge 8 ] || exit 4
: > $R/out.txt
export LV_RUN="$(cygpath -w "$PWD/$R/run")"
(
  until grep -q "Loading Minecraft 1.21.1" $R/out.txt; do sleep 2; done
  for i in $(seq 90); do grep -q "\[HARNESS\] world loaded" $R/out.txt && exit 0; sleep 2; done
  echo "[PACK] world not loaded after 3 minutes, closing the client" | tee -a $R/out.txt
  powershell -NoProfile -c 'Get-CimInstance Win32_Process -Filter "Name=''java.exe''" | ? { $_.CommandLine -and $_.CommandLine.Contains("-Dgecko.out=" + $env:LV_RUN) } | % { Stop-Process -Id $_.ProcessId -Force }'
) & watch=$!
./gradlew -I scratchpad/v01811_laser_pack.gradle realGame --console=plain >> $R/out.txt 2>&1
kill $watch 2>/dev/null
grep -E "\[HARNESS\]|\[PACK\]|error:|BUILD|What went wrong|Mixin apply|InvalidInjection|GL error" $R/out.txt | cut -c1-220 | tail -60
grep -q "\[HARNESS\] done" $R/out.txt && ! grep -qE "Mixin apply .*failed|InvalidInjection" $R/out.txt
