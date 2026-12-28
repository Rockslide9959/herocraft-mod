#!/bin/bash
# A resource pack with every default skin at 256 x 256 and a fine check in it, so lost detail shows. FFMPEG=<ffmpeg.exe> bash hd_skins.sh <client jar> <pack folder>
T="$(mktemp -d)"; unzip -q -o "$1" 'assets/minecraft/textures/entity/player/wide/*' 'assets/minecraft/textures/entity/player/slim/*' -d "$T"
mkdir -p "$2"; printf '{"pack":{"pack_format":34,"description":"HD skin test"}}' > "$2/pack.mcmeta"
for f in $(cd "$T" && find assets -name '*.png'); do mkdir -p "$2/$(dirname $f)"
"$FFMPEG" -nostdin -y -v error -i "$(cygpath -m "$T/$f")" -vf "format=gbrap,scale=256:256:flags=neighbor,geq=r='r(X,Y)*(1-0.3*mod(X+Y,2))':g='g(X,Y)*(1-0.3*mod(X+Y,2))':b='b(X,Y)*(1-0.3*mod(X+Y,2))':a='alpha(X,Y)',format=rgba" -update 1 "$2/$f"; done
rm -rf "$T"; find "$2" -name '*.png' | wc -l
