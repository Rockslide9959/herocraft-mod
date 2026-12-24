#!/bin/bash
# the cloth gametests without Minecraft (needs the stubs in build/clothtest/stub)
D=build/clothtest; javac -nowarn -d $D/out $(find $D/stub -name '*.java') src/main/java/com/projecthero/mod/cloth/*.java src/gametest/java/com/projecthero/mod/gametest/ClothCapeGameTests.java 2>&1 | grep error -A2
timeout 60 java -cp $D/out Run 2>&1 | grep "^ok\|^FAIL"
