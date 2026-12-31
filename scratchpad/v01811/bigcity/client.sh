#!/bin/bash
# client.sh <install|remove|run> ... : run <log> <seed> <jobs...>. The harness is only in the tree while it is installed.
# Test games always start through quiet_game.sh: one at a time, low priority, 6 threads (QUIET_THREADS=0 for speed measurements).
[ "$1" != run ] || [ -n "$GAME_SLOT_HELD" ] || exec bash "C:/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997/quiet_game.sh" city-generator bash "$0" "$@"
H=src/client/java/com/projecthero/mod/city/big; J=src/main/resources/fabric.mod.json
case "$1" in
install) mkdir -p $H src/client/java/com/projecthero/mod/city/lair; cp scratchpad/v01811/bigcity/LairHarness.java.txt src/client/java/com/projecthero/mod/city/lair/LairHarness.java; A=src/client/java/com/projecthero/mod/city/attack; [ -d src/main/java/com/projecthero/mod/city/attack ] && mkdir -p $A && cp scratchpad/v01811/bigcity/AttackHarness.java.txt $A/AttackHarness.java; mkdir -p src/client/java/com/projecthero/mod/city/jobs; cp scratchpad/v01811/bigcity/WorkHarness.java.txt src/client/java/com/projecthero/mod/city/jobs/WorkHarness.java; cp scratchpad/v01811/bigcity/WayHarness.java.txt $H/WayHarness.java; cp scratchpad/v01811/bigcity/BigCityHarness.java.txt $H/BigCityHarness.java
  grep -q BigCityHarness $J || sed -i 's/"com.projecthero.mod.client.ProjectHeroModClient"/"com.projecthero.mod.client.ProjectHeroModClient", "com.projecthero.mod.city.big.BigCityHarness"/' $J;;
remove) rm -rf src/client/java/com/projecthero/mod/city/attack src/client/java/com/projecthero/mod/city/lair src/client/java/com/projecthero/mod/city/big src/client/java/com/projecthero/mod/city/jobs; rmdir src/client/java/com/projecthero/mod/city 2>/dev/null; sed -i 's/, "com.projecthero.mod.city.big.BigCityHarness"//' $J; rm -rf run/bigcity.flag run/saves/BIGCITY_*;;
run) log="$2"; shift 2; mkdir -p run/config; echo "$*" > run/bigcity.flag
  free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)"); echo "free $free GB"; [ "$free" -ge 7 ] || { echo "too little memory"; exit 9; }
  node scratchpad/low_graphics_options.js run/options.txt; grep master run/options.txt
  JAVA_TOOL_OPTIONS="-Dprojecthero.bigcity=${BIG:-true} ${CORES:+-XX:ActiveProcessorCount=$CORES}" ./gradlew --priority low runClient --console=plain > "$log" 2>&1; echo "exit $?"
  rm -rf run/bigcity.flag run/saves/BIGCITY_*; grep -E "HARNESS|error:|Caused by|BUILD|Exception" "$log" | cut -c1-300 | head -90;;
esac
