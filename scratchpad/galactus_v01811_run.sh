#!/bin/bash
# v0.18.11 Galactus's new look, in the FINISHED jar with the modpack's mods and its GeckoLib ("herocraft test" is only read).
#   bash <notes>/quiet_game.sh galactus-model bash <notes>/gradle_own.sh galactus-model bash scratchpad/galactus_v01811_run.sh <studio|win|death> <frames dir> <every N ticks>
R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"; J=src/client/java/com/projecthero/mod/client
rm -rf $R; mkdir -p $R/mods $R/seed/resourcepacks/oldgal
cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar $R/mods/Essential*.jar $R/mods/fastquit*.jar; cp -r "$M/config" $R/seed/
printf '%s\n%s\n%s\n' "$1" "$2" "$3" > $R/seed/galraid.flag
printf 'version:3955\nonboardAccessibility:false\npauseOnLostFocus:false\ntutorialStep:none\nskipMultiplayerWarning:true\n' > $R/seed/options.txt
node scratchpad/low_graphics_options.js $R/seed/options.txt
D=6; [ "$1" = studio ] && D=10; sed -i "s/^renderDistance:.*/renderDistance:$D/" $R/seed/options.txt
if [ "$1" = studio ]; then # the old look as a resource pack, for the frame rate
  P=$R/seed/resourcepacks/oldgal; echo '{"pack":{"pack_format":34,"description":"old"}}' > $P/pack.mcmeta
  for f in geo/galactus/galactus.geo.json textures/entity/galactus/galactus.png textures/entity/galactus/galactus_glowmask.png; do mkdir -p $P/assets/projecthero/$(dirname $f); git show edb0df459:src/main/resources/assets/projecthero/$f > $P/assets/projecthero/$f; done
fi
cp scratchpad/GalactusRaidHarness.v01811.java.txt $J/GalactusRaidHarness.java; cp scratchpad/GalactusStudio.v01811.java.txt $J/GalactusStudio.java
cp src/main/resources/fabric.mod.json $R/fabric.mod.json.was
trap 'rm -f $J/GalactusRaidHarness.java $J/GalactusStudio.java; cp $R/fabric.mod.json.was src/main/resources/fabric.mod.json' EXIT
sed -i 's/"com.projecthero.mod.client.ProjectHeroModClient"/&,\n\t\t\t"com.projecthero.mod.client.GalactusRaidHarness"/' src/main/resources/fabric.mod.json
# the game's own command line, so a second run with the same jar needs no Gradle (galactus_v01811_again.sh)
( for i in $(seq 1 200); do sleep 3; powershell -NoProfile -c "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | Where-Object { \$_.CommandLine -match 'KnotClient' -and \$_.CommandLine -match 'galactus-model' } | Select-Object -First 1 -ExpandProperty CommandLine" > $R/cmd.txt 2>/dev/null; [ -s $R/cmd.txt ] && break; done ) &
./gradlew -I scratchpad/v01811_laser_pack.gradle realGame --console=plain > $R/out.txt 2>&1
grep -E "\[HARNESS\]|error:|BUILD|What went wrong|Mixin apply|InvalidInjection|GL error" $R/out.txt | cut -c1-240 | tail -150
