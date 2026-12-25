#!/bin/bash
# hood_sheet.sh <version a shots> <version b shots> <dest.jpg> <view>... : rows Shazam a, Shazam b, Moon Knight, each on a light slim and a dark wide skin
a=$1/screenshots/hoodpair; b=$2/screenshots/hoodpair; o=$3; shift 3; F=""
for w in ${a}_shazam ${b}_shazam ${a}_moonknight; do for v in "$@"; do F="$F ${w}_$v.png"; done; done
bash scratchpad/capes/tiles.sh $o $# 640 "iw*0.64:ih*0.56:iw*0.18:ih*0.18" $F
