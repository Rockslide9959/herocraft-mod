#!/bin/bash
# The game of the last galactus_v01811_run.sh once more (same jar), without Gradle:
#   bash <notes>/quiet_game.sh galactus-model bash scratchpad/galactus_v01811_again.sh <studio|win|death> <frames dir> <every N ticks>
R=build/realgame; [ -s $R/cmd.txt ] || { echo "no $R/cmd.txt"; exit 2; }
cp -r $R/seed/. $R/run/; printf '%s\n%s\n%s\n' "$1" "$2" "$3" > $R/run/galraid.flag
node scratchpad/low_graphics_options.js $R/run/options.txt
D=6; [ "$1" = studio ] && D=10; sed -i "s/^renderDistance:.*/renderDistance:$D/" $R/run/options.txt
grep -q 'soundCategory_master:0.05' $R/run/options.txt || { echo "not at 5% volume"; exit 3; }
{ printf '@echo off\r\n'; tr -d '\r\n' < $R/cmd.txt | sed 's/%/%%/g'; printf '\r\n'; } > $R/again.bat
(cd $R/run && cmd //c '..\again.bat') > $R/out.txt 2>&1
grep -E "\[HARNESS\]|Mixin apply|InvalidInjection|GL error|Exception" $R/out.txt | cut -c1-240 | tail -150
