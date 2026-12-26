#!/bin/bash
# bash scratchpad/v01811/dogclimb/preview.sh <build dir> <args of Preview.java.txt...> : draws DogClimbRig without a client (seconds)
# JARS=<dir with c.jar and m.jar>: copies of the client-only and common Minecraft jars (a new worktree's own paths are too long for javac)
# FURS=<vanilla assets/minecraft/textures/entity>: for -Dpet=...
B="$1"; shift; mkdir -p "$B/src" "$B/out"; C=src/client/java/com/projecthero/mod/client/ironman; E=src/main/java/com/projecthero/mod/ironman; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"
G=/c/Users/ethan/.gradle/caches/modules-2/files-2.1; L=.gradle/loom-cache/minecraftMaven/net/minecraft
if [ -n "$JARS" ]; then M="$JARS/c.jar $JARS/m.jar"; else M=$(ls $L/minecraft-clientOnly*/*/*loom*.jar $L/minecraft-common*/*/*loom*.jar | grep -v sources); fi
CP=$(cygpath -m $(ls $G/org.joml/joml/1.10.5/*/joml-1.10.5.jar $G/com.google.code.gson/gson/2.10.1/*/gson-2.10.1.jar | grep -v sources) $M | tr '\n' ';')
if [ -z "$NOCOMPILE" ]; then
  cp scratchpad/v01811/dogclimb/Preview.java.txt "$B/src/Preview.java"; node scratchpad/v01811/dogclimb/stubs.js "$B/src"
  "$J/javac" -nowarn -proc:none -d "$B/out" -cp "$CP" "$B/src/"{Preview,PetBody,PetArmorLayer}.java $C/{DogClimbRig,WolfArmorPlates,IronManBoxes,PetArmorPlates}.java $E/entity/{PetClimb,PetPlates}.java $E/suit/MicroRepeaterSchedule.java 2>&1 | grep -v "^warning\|class file\|reason:" | head -30
fi
"$J/java" -Dmodels="$B/src/models.json" -Dfurs="$FURS" -cp "$(cygpath -m "$B/out");$CP" com.projecthero.mod.client.ironman.Preview "$@"
