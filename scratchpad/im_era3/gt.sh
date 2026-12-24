# bash gt.sh '<regex>'  -- filtered local gametests, short report
timeout 590 ./gradlew runGameTest -PtestFilter="$1" > $TEMP/gt.txt 2>&1; grep -E "error:|GameTestAssert|required tests|BUILD|failed" $TEMP/gt.txt | cut -c1-260 | sort -u | head -30
