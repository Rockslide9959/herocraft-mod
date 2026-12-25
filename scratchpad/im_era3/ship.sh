# bash ship.sh <subfolder> <next suit still unregistered numbers, space separated> <message>: trims shared clips, commits, pushes, copies to the modpack
D=docs/screenshots/v0.18.11/iron_man_sentry_age; (cd $D/$1 && rm -f arm_rocket* repulsor* reactor_overload* unibeam* energy_shield* sentry_dome.png c_call_far* c_call_near* after_far_call.png call_far_message.png platform.png inventory.png suit_info_4.png suit_info_5.png)
R=src/main/resources/assets/projecthero; X=(); for n in $2; do X+=(":!$R/models/item/*mark_$n*" ":!$R/textures/item/*mark_$n*"); done
ls src/client/java/com/projecthero/mod/client | grep -i EraThreeFilm && { echo "harness still in"; exit 1; }
git add -A -- src scratchpad docs/IRONMAN_ERA3_PLAN.md docs/IRONMAN_REFERENCE.md "${X[@]}" 2>&1 | grep -v "LF will\|CRLF"; git add --sparse $D
git commit -qm "$3

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>"
git fetch -q origin; if [ -n "$(git log --oneline HEAD..origin/master)" ]; then git merge -q origin/master -m "Merge remote-tracking branch 'origin/master' into claude/iron-man-sentry-age-0e4370" || exit 1; timeout 400 ./gradlew compileJava compileClientJava compileGametestJava -q 2>&1 | grep -A4 "error:" && exit 1; fi
git push -q origin HEAD:master; git log --oneline -2; git status --short | grep -v "mark_1" | head
timeout 590 ./gradlew copyToModpack 2>&1 | grep -iE "copied|BUILD|refus|close|warn|running" | cut -c1-250 | head
