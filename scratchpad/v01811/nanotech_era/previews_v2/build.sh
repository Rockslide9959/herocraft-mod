#!/bin/bash
# Compiles the preview into <work>/out from copies of the Mk XII's offline renderer (nothing in src is used).   bash build.sh <work>
H="$(dirname "$0")"; W="$1"; mkdir -p "$W/src" "$W/out"; cp "$H"/../../mk12_nanotech/Nano{Rig,Undersuit}.java "$H"/{EraPreview,NanoUnits,UnitSheet}.java "$W/src/"
sed -e 's/public final class NanoFilm/public class NanoFilm/' -e 's/static final int W = 1280, H = 720, SS = 2;/static final int W = Integer.getInteger("w", 1280), H = 720, SS = 2;/' "$H/../../mk12_nanotech/NanoFilm.java" > "$W/src/NanoFilm.java"
javac -encoding UTF-8 -d "$W/out" "$W"/src/*.java
