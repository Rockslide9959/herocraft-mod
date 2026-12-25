#!/bin/bash
# bash scratchpad/v01811/dogclimb/preview.sh <build dir> <args of Preview.java.txt...> : draws DogClimbRig without a client (seconds)
B="$1"; shift; mkdir -p "$B/src" "$B/out"; C=src/client/java/com/projecthero/mod/client/ironman; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"
G=/c/Users/ethan/.gradle/caches/modules-2/files-2.1; cp scratchpad/v01811/dogclimb/Preview.java.txt "$B/src/Preview.java"
CP=$(cygpath -m $(ls $G/org.joml/joml/1.10.5/*/joml-1.10.5.jar $G/com.google.code.gson/gson/2.10.1/*/gson-2.10.1.jar .gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly*/*/*loom*.jar .gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-common*/*/*loom*.jar | grep -v sources) | tr '\n' ';')
"$J/javac" -nowarn -proc:none -d "$B/out" -cp "$CP" "$B/src/Preview.java" $C/DogClimbRig.java $C/WolfArmorPlates.java $C/IronManBoxes.java src/main/java/com/projecthero/mod/ironman/entity/PetClimb.java 2>&1 | grep -v "^warning\|class file\|reason:" | head -30
"$J/java" -cp "$(cygpath -m "$B/out");$CP" com.projecthero.mod.client.ironman.Preview "$@"
