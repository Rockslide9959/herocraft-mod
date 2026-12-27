#!/bin/bash
# Paints textures/entity/nano/underarmour(_slim).png again, out of the outlines of the undersuit the game drew until 2026-12-27 (taken from that commit).
#   bash scratchpad/v01811/mk12_nanotech/paint/paint.sh [folder for a preview]     The pictures may also simply be edited by hand.
S=scratchpad/v01811/mk12_nanotech/paint; G=09f663aaa:src/client/java/com/projecthero/mod/client/ironman/nano; T="$(mktemp -d)"; O=src/main/resources/assets/projecthero/textures/entity/nano; mkdir -p $O
for f in NanoRig NanoUndersuit; do git show $G/$f.java | sed 's/private static/static/' > "$T/$f.java"; done; cp $S/PaintUndersuit.java "$T/"
javac -encoding UTF-8 -d "$(cygpath -m "$T")/c" $(cygpath -m "$T")/*.java && java -Djava.awt.headless=true -cp "$(cygpath -m "$T")/c" com.projecthero.mod.client.ironman.nano.PaintUndersuit $O $1
rm -rf "$T"
