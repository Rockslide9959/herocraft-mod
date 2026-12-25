#!/bin/bash
# bash scratchpad/v01811/fold/view.sh <suit id> <out.png> <f,...> <view,...> [yaw pitch zoom]   (front left right back top backhigh q bq)
O="$TEMP/foldview"; mkdir -p "$O"; M=src/main/java/com/projecthero/mod/ironman
javac -d "$(cygpath -m "$O")" $M/IronManFoldingHelmet.java $M/IronManHelmetFoldMesh.java scratchpad/v01811/fold/FoldView.java && java -cp "$(cygpath -m "$O")" FoldView src/main/resources/assets/projecthero/textures/armor/$1.png "${@:2}"
