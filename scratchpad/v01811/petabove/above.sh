#!/bin/bash
# from the repo root: bash scratchpad/v01811/petabove/above.sh <build dir> <args of AbovePreview after the fur...>  (NOBUILD=1: as built). No Gradle, no client.
B="$1"; shift; mkdir -p "$B/src" "$B/out"; D=scratchpad/v01811/petabove; C=src/client/java/com/projecthero/mod/client/ironman; J="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"; G=~/.gradle/caches
LIB="$(git rev-parse --git-common-dir)/../.gradle/loom-cache/minecraftMaven/net/minecraft"
[ -f "$B/mc.jar" ] || cp "$(ls "$LIB"/minecraft-clientOnly*/*/*loom*.jar | head -1)" "$B/mc.jar"; [ -f "$B/joml.jar" ] || cp $G/modules-2/files-2.1/org.joml/joml/1.10.5/*/joml-1.10.5.jar "$B/joml.jar"
CP="$(cygpath -m "$B/mc.jar");$(cygpath -m "$B/joml.jar")"
if [ -z "$NOBUILD" ]; then cp $D/PetAbove.java.txt "$B/src/PetAbove.java"; cp $D/AbovePreview.java.txt "$B/src/AbovePreview.java"
"$J/javac" -nowarn -proc:none -encoding UTF-8 -d "$B/out" -cp "$CP" "$B/src/PetAbove.java" "$B/src/AbovePreview.java" $C/WolfArmorPlates.java $C/IronManBoxes.java 2>&1 | grep -v "^warning\|class file\|reason:" | head -40; fi
[ -f "$B/wolf.png" ] || (cd "$B" && "$J/jar" xf $(cygpath -m $G/fabric-loom/1.21.1/minecraft-client.jar) assets/minecraft/textures/entity/wolf/wolf.png && cp assets/minecraft/textures/entity/wolf/wolf.png wolf.png)
"$J/java" $JOPT -Djava.awt.headless=true -Djava.util.concurrent.ForkJoinPool.common.parallelism=${THREADS:-8} -cp "$(cygpath -m "$B/out");$CP" com.projecthero.mod.client.ironman.AbovePreview ${SUIT:-mark_11} "$(cygpath -m "$B/wolf.png")" "$@"
