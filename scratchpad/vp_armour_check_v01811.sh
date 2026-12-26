#!/bin/bash
# v0.18.11: the Viltrumite power and armour together in a real game with a copy of the modpack's own jar and mods (the instance is only read).
# VpArmourCheck goes in as a tiny extra mod, taken from a build of the same commit.   bash <gradle_own.sh> <session> bash scratchpad/vp_armour_check_v01811.sh
R=build/realgame; M="/c/Users/ethan/curseforge/minecraft/Instances/herocraft test"; H=src/client/java/com/projecthero/mod/client/VpArmourCheck.java
rm -rf $R; mkdir -p $R/mods $R/seed $R/x
cp scratchpad/VpArmourCheck.v01811.java.txt $H
./gradlew remapJar --console=plain > $R/build.txt 2>&1; code=$?; rm -f $H
[ $code = 0 ] || { grep -A3 "error:\|went wrong" $R/build.txt | head -40; exit 2; }
J=$(ls build/libs/projecthero-*.jar | grep -v sources | head -1)
( cd $R/x && unzip -q -o "../../../$J" 'com/projecthero/mod/client/VpArmourCheck*' )
printf '{"schemaVersion":1,"id":"vparmourcheck","version":"1","entrypoints":{"client":["com.projecthero.mod.client.VpArmourCheck"]},"depends":{"projecthero":"*"}}' > $R/x/fabric.mod.json
JAR="$(ls -d "/c/Program Files/Eclipse Adoptium/"jdk-21*/bin/jar.exe | head -1)"
"$JAR" --create --file $R/mods/vparmourcheck.jar -C $R/x . || exit 2
cp "$M"/mods/*.jar $R/mods/; rm -f $R/mods/Essential*.jar; cp -r "$M/config" $R/seed/
echo "[PACK] modpack jar: $(sha1sum "$M"/mods/projecthero-*.jar | cut -c1-12) $(stat -c %s "$M"/mods/projecthero-*.jar), copy: $(sha1sum $R/mods/projecthero-*.jar | cut -c1-12), check classes: $(unzip -l $R/mods/vparmourcheck.jar | grep -c class)"
unzip -l $R/mods/projecthero-*.jar | grep -q VpArmourCheck && { echo "the copy isn't the modpack's jar"; exit 2; }
printf 'version:3955\nonboardAccessibility:false\npauseOnLostFocus:false\ntutorialStep:none\nskipMultiplayerWarning:true\n' > $R/seed/options.txt
node scratchpad/low_graphics_options.js $R/seed/options.txt
grep -q "^soundCategory_master:0.05" $R/seed/options.txt || { echo "volume not set, not starting"; exit 5; }
./gradlew -I scratchpad/vp_armour_check_v01811.gradle realGame --console=plain > $R/out.txt 2>&1
grep -aE "\[HARNESS\]|\[PACK\]|went wrong|InvalidInjection|insufficient" $R/out.txt | cut -c1-330
