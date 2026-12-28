#!/bin/bash
# The perf harness in the FINISHED jar with the mods and config of the "herocraft test" instance (copied; the instance is not touched).
#   THREADS=<n: the game on so few processor threads> MASK=<which ones, e.g. 60 = threads 2-5; without it the last ones, which builds and other test games use too> QUIET_THREADS=0 bash scratchpad/v01811/mk12_nanotech/perf/run.sh <notes folder with the queue scripts> <session name> <jar from build.sh> <mode[,mode]> <file for the result>
D=scratchpad/v01811/mk12_nanotech/perf; R=run/pack; M="$HOME/curseforge/minecraft/Instances/herocraft test"
mkdir -p $R/run/essential; rm -rf $R/mods $R/run/config; mkdir -p $R/mods; cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/run/
sed -e 's/essential_screenshots = true/essential_screenshots = false/' -e 's/screenshot_sounds = true/screenshot_sounds = false/' "$M/essential/config.toml" > $R/run/essential/config.toml
node scratchpad/low_graphics_options.js $R/run/options.txt
rm -rf $R/run/resourcepacks/hd; sed -i "/^resourcePacks/d" $R/run/options.txt # left by pack_film.sh
# REAL=1 (modes real, realtwo): the instance's own options but 5% volume, its memory, a large window; WORLD=<save>: a copy of that save, removed afterwards; FPS=<n>: another frame limit
[ -e run/perf/STOPPED ] && { echo "a test game was closed by hand (run/perf/STOPPED): not started"; exit 7; }
ARGS=()
if [ -n "$REAL" ]; then
  sed -e 's/^soundCategory_master:.*/soundCategory_master:0.05/' -e 's/^pauseOnLostFocus:.*/pauseOnLostFocus:false/' "$M/options.txt" > $R/run/options.txt
  ARGS+=(-Pnanoheap=10304m -Pnanowide=1920 -Pnanohigh=1009)
  [ -n "$FPS" ] && ARGS+=("-Pnanofps=$FPS")
  if [ -n "$WORLD" ]; then mkdir -p $R/run/saves; rm -rf $R/run/saves/NPF_copy; cp -r "$M/saves/$WORLD" $R/run/saves/NPF_copy; rm -f $R/run/saves/NPF_copy/session.lock; ARGS+=(-Pnanoworld=NPF_copy); fi
fi
# the limit is set from outside too: a jar built before NanoPerf could do it itself would run on all threads
[ "${THREADS:-0}" -gt 0 ] && powershell.exe -NoProfile -Command "for(\$i=0;\$i -lt 2400;\$i++){\$g=Get-CimInstance Win32_Process -Filter \"name='java.exe'\"|?{\$_.CommandLine -match '-Dnanoperf=' -and \$_.CommandLine -match 'Dnanothreads=$THREADS'};if(\$g){\$p=Get-Process -Id \$g[0].ProcessId;\$p.ProcessorAffinity=[IntPtr]${MASK:-$(( ((1<<THREADS)-1) << (16-THREADS) ))};'limited from outside, mask '+\$p.ProcessorAffinity;break};Start-Sleep -Milliseconds 1500}" > "$5.limit" 2>&1 &
bash "$1/quiet_game.sh" "$2" bash "$1/gradle_own.sh" "$2" bash scratchpad/v01811/mk12_nanotech/when_free.sh 6 ./gradlew -I $D/perf.gradle packPerf "-Pnanoperf=$4" "-Pnanothreads=${THREADS:-0}" "-Pnanojar=$3" ${MASK:+"-Pnanomask=$MASK"} "${ARGS[@]}" --console=plain > "$5.log" 2>&1
grep -aE "HARNESS|PERF\]|error:|Mixin apply|InvalidInjection|BUILD|OutOfMemory|has been freed|Crash|doll|nanotech could" "$5.log" | sed 's/^.*\[PERF\]/[PERF]/' | cut -c1-520 > "$5"
rm -rf $R/run/saves/NPF_*
# the game ran but never said it was done: somebody closed it by hand. That means stop, also for the rounds after it
if grep -q "joined the game" "$5.log" && ! grep -q '\[PERF\] done' "$5.log"; then echo "CLOSED BY HAND $(date +%H:%M:%S)" | tee -a "$5"; touch run/perf/STOPPED; exit 7; fi
