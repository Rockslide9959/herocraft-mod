#!/bin/bash
# The finished jar with the harness in it, in a real game with the modpack's mods (Sodium, ImmediatelyFast, Entity Culling, ...).
# The "herocraft test" instance is only read.   pack.sh <log> <seed> <jobs...>   (BIG=false: today's City)
[ -n "$GAME_SLOT_HELD" ] || exec bash "C:/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997/quiet_game.sh" city-generator bash "$0" "$@"
R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"; log="$1"; shift
rm -rf $R; mkdir -p $R/mods $R/seed
cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/seed/
echo "$*" > $R/seed/bigcity.flag
printf 'version:3955\nonboardAccessibility:false\npauseOnLostFocus:false\ntutorialStep:none\nskipMultiplayerWarning:true\n' > $R/seed/options.txt
node scratchpad/low_graphics_options.js $R/seed/options.txt
grep -q "^soundCategory_master:0.05" $R/seed/options.txt || { echo "volume not set, not starting"; exit 5; }
free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)" | tr -d '\r'); echo "free $free GB"
[ "$free" -ge 8 ] || exit 4
JAVA_TOOL_OPTIONS="-Dprojecthero.bigcity=${BIG:-true} ${CORES:+-XX:ActiveProcessorCount=$CORES}" ./gradlew --priority ${PRIO:-low} -I scratchpad/v01811_laser_pack.gradle realGame --console=plain > "$log" 2>&1; echo "exit $?"
mkdir -p run/bigcity_pack; cp -r $R/run/bigcity_out/* run/bigcity_pack/ 2>/dev/null
grep -E "HARNESS|PACK|error:|BUILD|What went wrong|Mixin apply|InvalidInjection" "$log" | cut -c1-240 | tail -70
rm -rf $R/run/saves
