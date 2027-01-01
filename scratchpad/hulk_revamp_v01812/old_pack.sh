#!/bin/bash
# the old body as a resource pack for the frame-time test (run from the checkout root): bash scratchpad/hulk_revamp_v01812/old_pack.sh
P=run/resourcepacks/oldhulk; A=$P/assets/projecthero; B=scratchpad/hulk_revamp_v01812/body; O=bb36269f2
mkdir -p $A/geo $A/animations $A/textures/entity
echo '{"pack":{"pack_format":34,"description":"old Hulk"}}' > $P/pack.mcmeta
cp $B/hulk_geo_before_v01812.json $A/geo/hulk.geo.json; cp $B/hulk_before_v01812.png $A/textures/entity/hulk.png
git show $O:src/main/resources/assets/projecthero/animations/hulk.animation.json > $A/animations/hulk.animation.json
