#!/bin/bash
# client.sh <install|remove|run> ... : run <log> <seed> <jobs...>. The harness is only in the tree while it is installed.
H=src/client/java/com/projecthero/mod/city/big; J=src/main/resources/fabric.mod.json
case "$1" in
install) mkdir -p $H; cp scratchpad/v01811/bigcity/BigCityHarness.java.txt $H/BigCityHarness.java
  grep -q BigCityHarness $J || sed -i 's/"com.projecthero.mod.client.ProjectHeroModClient"/"com.projecthero.mod.client.ProjectHeroModClient", "com.projecthero.mod.city.big.BigCityHarness"/' $J;;
remove) rm -rf src/client/java/com/projecthero/mod/city/big; rmdir src/client/java/com/projecthero/mod/city 2>/dev/null; sed -i 's/, "com.projecthero.mod.city.big.BigCityHarness"//' $J; rm -rf run/bigcity.flag run/saves/BIGCITY_*;;
run) log="$2"; shift 2; mkdir -p run/config; echo "$*" > run/bigcity.flag
  free=$(powershell -NoProfile -c "[int]((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory/1MB)"); echo "free $free GB"; [ "$free" -ge 7 ] || { echo "too little memory"; exit 9; }
  node scratchpad/low_graphics_options.js run/options.txt; grep master run/options.txt
  JAVA_TOOL_OPTIONS="-Dprojecthero.bigcity=${BIG:-true} ${CORES:+-XX:ActiveProcessorCount=$CORES}" ./gradlew --priority low runClient --console=plain > "$log" 2>&1; echo "exit $?"
  rm -rf run/bigcity.flag run/saves/BIGCITY_*; grep -E "HARNESS|error:|Caused by|BUILD|Exception" "$log" | cut -c1-300 | head -90;;
esac
