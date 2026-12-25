#!/bin/sh
# runs the film client and takes thread dumps when "Saving worlds" is not followed by "All dimensions are saved" within 30 s
JB="/c/Program Files/Eclipse Adoptium/jdk-21.0.12.8-hotspot/bin"; L=run/film2.log; rm -f run/js_*.txt
timeout 1500 ./gradlew runClient --console=plain > $L 2>&1 &
G=$!; stuck=0; n=0
while kill -0 $G 2>/dev/null; do sleep 5
 a=$(grep -ac "Saving worlds" $L); b=$(grep -ac "All dimensions are saved" $L)
 if [ "$a" -gt "$b" ]; then stuck=$((stuck+5)); else stuck=0; fi
 if [ $stuck -ge 30 ] && [ $n -lt 3 ]; then P=$("$JB/jps.exe" -v | grep "dli.env=client" | grep "ironman-suit-flight" | cut -d' ' -f1 | head -1); [ -n "$P" ] && "$JB/jstack.exe" $P > run/js_$n.txt; n=$((n+1)); fi
done
grep -a "\[SF\]" $L | grep "RESULT\|pack\|closed\|FAILED\|DONE" | cut -c1-400; ls run/js_*.txt 2>/dev/null
