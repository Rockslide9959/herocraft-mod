#!/bin/bash
# The perf harness in the FINISHED jar with the mods and config of the "herocraft test" instance (copied; the instance is not touched).
#   bash scratchpad/v01811/mk12_nanotech/perf/run.sh <path to gradle_own.sh> <mode[,mode]> [a jar built with the harness, to run in place of this code]
D=scratchpad/v01811/mk12_nanotech/perf; R=run/pack; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"
rm -rf $R; mkdir -p $R/mods $R/run/essential; cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/run/
sed -e 's/essential_screenshots = true/essential_screenshots = false/' -e 's/screenshot_sounds = true/screenshot_sounds = false/' "$M/essential/config.toml" > $R/run/essential/config.toml
node scratchpad/low_graphics_options.js $R/run/options.txt
trap 'node $D/perf.js remove' EXIT
[ -n "$3" ] || node $D/perf.js install
bash "$1" nanotech-fix bash scratchpad/v01811/mk12_nanotech/when_free.sh 8 ./gradlew -I $D/perf.gradle packPerf "-Pnanoperf=$2" ${3:+"-Pnanojar=$3"} --console=plain > $R/out.txt 2>&1
grep -aE "HARNESS|PERF\]|error:|Mixin apply|InvalidInjection|BUILD|OutOfMemory|has been freed|Crash|doll" $R/out.txt | cut -c1-420 | tail -60
