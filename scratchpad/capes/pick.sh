#!/bin/bash
# pick.sh <clip dir> <out.jpg> <ticks in the clip> <cols> <width> <crop|-> <tick>... : tiles of the frames at those ticks
D=$1; O=$2; T=$3; C=$4; W=$5; K=$6; shift 6; n=$(ls $D/screenshots | wc -l); F=""
for t in "$@"; do F="$F $(printf "$D/screenshots/f%05d.png" $(( t * n / T )))"; done
bash scratchpad/capes/tiles.sh $O $C $W $K $F
