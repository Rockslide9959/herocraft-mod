#!/bin/bash
# The film harness in the FINISHED jar with the mods and config of the "herocraft test" instance (copied; the instance is not touched).
#   bash scratchpad/v01811/mk12_nanotech/pack_film.sh <path to gradle_own.sh> <absolute out dir> <take,take>
D=scratchpad/v01811/mk12_nanotech; R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"
if tasklist | grep -qi "javaw.exe"; then echo "Minecraft is open: not started"; exit 2; fi
rm -rf $R; mkdir -p $R/mods $R/run; cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/run/
node scratchpad/low_graphics_options.js $R/run/options.txt
trap 'node $D/harness.js remove' EXIT
node $D/harness.js install "$2" "$3"; cp run/mk12nano.flag $R/run/
bash "$1" mk12-nanotech ./gradlew -I scratchpad/v01811/gecko_check/prod.gradle realGame --console=plain > $R/out.txt 2>&1
grep -aE "HARNESS|error:|Mixin apply|InvalidInjection|BUILD|sodium|immediatelyfast|entityculling" $R/out.txt | cut -c1-220 | tail -30
