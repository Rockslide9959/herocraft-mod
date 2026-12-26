#!/bin/bash
# Starts the FINISHED jar the way players do, with their GeckoLib (our dev setup is stuck on 4.9.2: 4.9.4+ needs Loom 1.19, Java 25, Gradle 9.8),
# makes a world, shows Sentry suits and the Hulk, takes pictures, closes itself.   From a worktree, nothing else uncommitted in fabric.mod.json:
#   bash scratchpad/v01811/gecko_check/go.sh <session name for gradle_own.sh> <path to gradle_own.sh> [pack]
# "pack" = with every mod and the config of the "herocraft test" instance (copied, the instance itself is never touched).
D=scratchpad/v01811/gecko_check; R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"
H=src/client/java/com/projecthero/mod/client/GeckoCheckHarness.java
rm -rf $R; mkdir -p $R/mods $R/run
if [ "$3" = pack ]; then cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/projecthero-*.jar; cp -r "$M/config" $R/run/; else cp "$M"/mods/{fabric-api,geckolib}*.jar $R/mods/; fi
node scratchpad/low_graphics_options.js $R/run/options.txt
cp $D/GeckoCheckHarness.java.txt $H; cp src/main/resources/fabric.mod.json $R/fabric.mod.json.was
trap 'rm -f $H; cp $R/fabric.mod.json.was src/main/resources/fabric.mod.json' EXIT
sed -i 's/"com.projecthero.mod.client.ProjectHeroModClient"/&,\n\t\t\t"com.projecthero.mod.client.GeckoCheckHarness"/' src/main/resources/fabric.mod.json
bash "$2" "$1" ./gradlew -I $D/prod.gradle realGame --console=plain > $R/out.txt 2>&1
grep -E "GECKO|error:|Mixin apply|InvalidInjection" $R/out.txt | cut -c1-240 | tail -25
if grep -q "\[GECKO\] done" $R/out.txt && ! grep -qE "Mixin apply .*failed|InvalidInjection|\[GECKO\] error" $R/out.txt; then echo "OK: pictures in $R/run/screenshots"; else echo "FAILED: see $R/out.txt"; exit 1; fi
