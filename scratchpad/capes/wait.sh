#!/bin/bash
# wait.sh <clips> [out dir] [mp4 dir] : waits (run it in the background, after live.sh open) for a NEW client log to report that many clips, or "done", then makes the videos
sleep 15
for i in $(seq 500); do
	grep -aq "HARNESS\] done\|FAILED" run/film.log 2>/dev/null && break
	[ "$1" -gt 0 ] && [ "$(grep -ac 'HARNESS\] clip ' run/film.log)" -ge "$1" ] && break
	sleep 1
done
grep -a "clip \|FAILED\|error:\|Exception" run/film.log | cut -c1-140
[ -n "$2" ] && node scratchpad/capes/films.js $2 $3
