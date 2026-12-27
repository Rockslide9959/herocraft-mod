#!/bin/bash
# prof.sh <log>: the profile on a server without a window, 4 processor cores, low priority
N=/c/Users/ethan/AppData/Local/Claude-Data/claude_pzs8sxrjxfjjc/side-session-notes/local_75161d48-6694-404b-8196-b8911ecb7997
export JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=4"
bash $N/gradle_own.sh city-generator ./gradlew --priority low runGameTest -PtestFilter=cityprofile --console=plain > $1 2>&1
grep "PROFILE\|error:\|^BUILD\|FAILED\|Can't keep" $1 | sed 's/.*PROFILE\] //' | cut -c1-170 > $1.txt
