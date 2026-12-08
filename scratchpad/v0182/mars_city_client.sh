#!/bin/bash
# bash scratchpad/v0182/mars_city_client.sh <stills|flight|street|trade|law> : waits until no Minecraft runs, then one self-closing client.
# The harness (scratchpad/MarsCityHarness.v0182.java.txt) is only in the tree while it runs.
H=src/client/java/com/projecthero/mod/space/mars/city; J=src/main/resources/fabric.mod.json
busy() { powershell -NoProfile -Command "@(Get-CimInstance Win32_Process -Filter \"name='java.exe' or name='javaw.exe'\" | Where-Object { \$_.Name -eq 'javaw.exe' -or \$_.CommandLine -match 'KnotClient|devlaunchinjector|DevLaunchInjector|runClient' }).Count" | tr -d '\r'; }
mkdir -p "$H" run/config; cp scratchpad/MarsCityHarness.v0182.java.txt "$H/MarsCityHarness.java"
sed -i 's/"com.projecthero.mod.client.ProjectHeroModClient"/"com.projecthero.mod.client.ProjectHeroModClient", "com.projecthero.mod.space.mars.city.MarsCityHarness"/' $J
./gradlew compileClientJava --console=plain 2>&1 | grep -E "error:|BUILD" 
for mode in "$@"; do
  i=0; until [ "$(busy)" = "0" ]; do i=$((i + 1)); [ $((i % 40)) = 1 ] && echo "waiting"; sleep 10; done
  rm -rf run/saves/MARSCITY_*; echo "$mode" > run/marscity.flag
  node scratchpad/low_graphics_options.js run/options.txt > /dev/null
  ./gradlew runClient --console=plain > "run/marscity_$mode.log" 2>&1
  grep -E "HARNESS|error:|Caused by|BUILD" "run/marscity_$mode.log" | head -120
done
rm -rf run/marscity.flag run/saves/MARSCITY_* "src/client/java/com/projecthero/mod/space"
sed -i 's/, "com.projecthero.mod.space.mars.city.MarsCityHarness"//' $J
