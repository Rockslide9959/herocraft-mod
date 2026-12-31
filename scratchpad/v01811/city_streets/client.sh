#!/bin/bash
# client.sh install | remove | run <log> <seed> <jobs...> : the big City harness plus this folder's jobs
D=scratchpad/v01811; H=src/client/java/com/projecthero/mod/city/big; J=src/main/resources/fabric.mod.json
N="C:/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997"
case "$1" in
install) mkdir -p $H; cp $D/city_streets/StreetsHarness.java.txt $H/StreetsHarness.java
  sed -E 's/default -> log\("unknown job " \+ j\[0\]\);/default -> { if (!StreetsHarness.job(j)) log("unknown job " + j[0]); }/; /WorkHarness|AttackHarness|LairHarness|WayHarness/s/^(\s*case "[a-z]+" ->).*$/\1 log("not in this one");/; s/^(\s*)com\.projecthero\.mod\.city\.jobs\.WorkHarness.*$/\1;/' $D/bigcity/BigCityHarness.java.txt > $H/BigCityHarness.java
  grep -q BigCityHarness $J || sed -i 's/"com.projecthero.mod.client.ProjectHeroModClient"/"com.projecthero.mod.client.ProjectHeroModClient", "com.projecthero.mod.city.big.BigCityHarness"/' $J;;
remove) rm -rf $H; rmdir -p src/client/java/com/projecthero/mod/city 2>/dev/null; sed -i 's/, "com.projecthero.mod.city.big.BigCityHarness"//' $J; rm -rf run/bigcity.flag run/saves/BIGCITY_*;;
run) log="$2"; shift 2; mkdir -p run; echo "$*" > run/bigcity.flag
  node scratchpad/low_graphics_options.js run/options.txt
  bash "$N/quiet_game.sh" city-streets bash "$N/gradle_own.sh" city-streets ./gradlew runClient --console=plain > "$log" 2>&1; echo "exit $?"
  rm -rf run/bigcity.flag run/saves/BIGCITY_*; grep -E "HARNESS|error:|Caused by|BUILD|Exception" "$log" | cut -c1-900 | head -${MAX:-60};;
esac
