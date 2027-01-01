#!/bin/bash
# run.sh <finished jar> <path to gradle_own.sh> <session name> [nojei]   (through quiet_game.sh) the jar as a player runs it: Fabric API, GeckoLib and JEI of the
# test modpack (copied, the instance is not touched), a fresh game folder, no preview files.
D=scratchpad/v01811/release_check; R=build/realgame; M="$HOME/curseforge/minecraft/Instances/herocraft test/mods"
rm -rf $R/run $R/mods; mkdir -p $R/mods $R/run/config
cp "$M"/{fabric-api,geckolib}-*.jar $R/realcheck.jar $R/mods/ || exit 1
[ "$4" = nojei ] || cp "$M"/{jei,mezz_config}-*.jar $R/mods/ || exit 1 # JEI needs mezz_config
bash $D/deps.sh $R/mods "$1" || { echo "NOT STARTED: a mod is missing"; exit 1; }
node scratchpad/low_graphics_options.js $R/run/options.txt; echo "onboardAccessibility:false" >> $R/run/options.txt; echo "skipMultiplayerWarning:true" >> $R/run/options.txt; grep soundCategory_master $R/run/options.txt
bash "$2" "$3" ./gradlew -I $D/real.gradle realGame "-Prealjar=$(cygpath -m "$1")" --console=plain > $R/out.txt 2>&1
ls $R/run/config | grep -i preview && echo "PREVIEW FILE PRESENT"
grep -E "\[HARNESS\]" $R/out.txt | cut -c1-600
echo "--- errors"; grep -nE "/ERROR\]|/FATAL\]|Exception|Mixin apply|InvalidInjection|Couldn't parse|BUILD|went wrong" $R/out.txt | cut -c1-260 | head -40
