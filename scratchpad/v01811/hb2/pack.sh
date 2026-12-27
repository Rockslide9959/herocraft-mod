#!/bin/bash
# The Hulkbuster films in the finished jar with the modpack's mods ("herocraft test" is only read; harness.js install first).
#   bash <gradle_own.sh> <session> bash scratchpad/v01811/hb2/pack.sh <flag file: out dir, then jobs>
R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"
rm -rf $R; mkdir -p $R/mods $R/seed
cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/seed/
cp "$1" $R/seed/hb2film.flag
printf 'version:3955\nonboardAccessibility:false\npauseOnLostFocus:false\ntutorialStep:none\nskipMultiplayerWarning:true\n' > $R/seed/options.txt
[ -n "$ESSENTIAL" ] || rm -f $R/mods/Essential*.jar # (its pop-ups cover the HUD)
[ -z "$GECKO" ] || { rm -f $R/mods/geckolib-fabric*.jar; cp "$GECKO" $R/mods/; } # (another GeckoLib: GECKO=<jar>)
node scratchpad/low_graphics_options.js $R/seed/options.txt
free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)" | tr -d '\r'); [ "$free" -ge 8 ] || { echo "only $free GB free"; exit 4; }
./gradlew -I scratchpad/v01811_laser_pack.gradle realGame --console=plain > $R/out.txt 2>&1
grep -E "\[HARNESS\]|error:|BUILD|What went wrong|Mixin apply|InvalidInjection|GL error" $R/out.txt | cut -c1-260 | tail -120
