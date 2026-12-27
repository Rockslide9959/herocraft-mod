#!/bin/bash
# The film harness in the FINISHED jar with the mods and config of the "herocraft test" instance (copied; the instance is not touched).
#   bash scratchpad/v01811/mk12_nanotech/pack_film.sh <notes folder with the queue scripts> <session name> <jar from perf/build.sh ... film> <absolute out dir> <take,take>
# The game's folder is run/pack, NOT under build/: Gradle clears unknown files there before a task runs (flag, config and options were lost).
D=scratchpad/v01811/mk12_nanotech; R=run/pack; M="$HOME/curseforge/minecraft/Instances/herocraft test"
mkdir -p $R/run/essential; rm -rf $R/mods $R/run/config; mkdir -p $R/mods; cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/run/
sed -e 's/essential_screenshots = true/essential_screenshots = false/' -e 's/screenshot_sounds = true/screenshot_sounds = false/' "$M/essential/config.toml" > $R/run/essential/config.toml
node scratchpad/low_graphics_options.js $R/run/options.txt
if [ -n "$PACK" ]; then mkdir -p $R/run/resourcepacks/hd; cp -r "$PACK"/* $R/run/resourcepacks/hd/; sed -i "/^resourcePacks/d;/^incompatibleRes/d" $R/run/options.txt; echo 'resourcePacks:["vanilla","fabric","file/hd"]' >> $R/run/options.txt; fi # PACK=run/hdpack (hd_skins.sh)
bash "$1/quiet_game.sh" "$2" bash "$1/gradle_own.sh" "$2" bash $D/when_free.sh 6 ./gradlew -I $D/pack.gradle packGame "-Pmk12film=$4|$5" "-Pnanojar=$3" --console=plain > $R/film.txt 2>&1
grep -aE "HARNESS|error:|Mixin apply|InvalidInjection|BUILD|nanotech could|under-armour picture" $R/film.txt | cut -c1-220 | tail -30
rm -rf $R/run/saves/MK12N_*
