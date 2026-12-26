#!/bin/bash
# The film harness in the FINISHED jar with the mods and config of the "herocraft test" instance (copied; the instance is not touched).
#   bash scratchpad/v01811/mk12_nanotech/pack_film.sh <path to gradle_own.sh> <absolute out dir> <take,take> [a jar built with the harness, to run in place of this code]
# The game's folder is run/pack, NOT under build/: Gradle clears unknown files there before a task runs (flag, config and options were lost).
D=scratchpad/v01811/mk12_nanotech; R=run/pack; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"
rm -rf $R; mkdir -p $R/mods $R/run; cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/run/
mkdir -p $R/run/essential # only its settings, with the screenshot thumbnails and sounds off
sed -e 's/essential_screenshots = true/essential_screenshots = false/' -e 's/screenshot_sounds = true/screenshot_sounds = false/' "$M/essential/config.toml" > $R/run/essential/config.toml
node scratchpad/low_graphics_options.js $R/run/options.txt
trap 'node $D/harness.js remove' EXIT
[ -n "$4" ] || node $D/harness.js install "$2" "$3"; mkdir -p run; printf "%s|%s" "$2" "$3" > run/mk12nano.flag; cp run/mk12nano.flag $R/run/
bash "$1" nanotech-fix bash $D/when_free.sh 8 ./gradlew -I $D/pack.gradle packGame "-Pmk12film=$2|$3" ${4:+"-Pnanojar=$4"} --console=plain > $R/out.txt 2>&1
grep -aE "HARNESS|error:|Mixin apply|InvalidInjection|BUILD" $R/out.txt | cut -c1-220 | tail -30
