#!/bin/bash
# bash scratchpad/capes/view.sh <out dir> [scenario ...]
javac -d build/clothview src/main/java/com/projecthero/mod/cloth/*.java scratchpad/capes/ClothViewer.java && java -cp build/clothview ClothViewer "$@"
