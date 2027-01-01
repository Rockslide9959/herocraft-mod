#!/bin/bash
# build.sh <path to gradle_own.sh> <session name>   from the worktree root, source tree otherwise clean.
# Compiles the harness with the mod, takes only its classes out of the finished (remapped) jar and makes build/realgame/realcheck.jar.
D=scratchpad/v01811/release_check; H=src/client/java/com/projecthero/mod/client/RealJarHarness.java; O=build/realcheck_jar
trap 'rm -f $H' EXIT
cp $D/RealJarHarness.java.txt $H
bash "$1" "$2" ./gradlew remapJar --console=plain 2>&1 | grep -E "error|warning: \[|BUILD|FAILED|^\S+\.java" | head -40
J=$(ls build/libs/projecthero-*.jar | grep -v sources | head -1); rm -rf $O; mkdir -p $O build/realgame
unzip -q "$J" 'com/projecthero/mod/client/RealJarHarness*.class' -d $O || { echo "no harness in $J"; exit 1; }
echo '{"schemaVersion":1,"id":"realcheck","version":"1","environment":"client","entrypoints":{"client":["com.projecthero.mod.client.RealJarHarness"]}}' > $O/fabric.mod.json
(cd $O && "${JAVA_HOME:+$JAVA_HOME/bin/}jar" cf ../realgame/realcheck.jar .) && ls -l build/realgame/realcheck.jar
rm -rf $O build/libs # this jar holds the harness: never ship it
