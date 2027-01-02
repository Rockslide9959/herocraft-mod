# one test client run: bash scratchpad/v01812/film.sh <out folder name> "<sub line>" job...   (worktree root; harness must be installed)
W="$(pwd -W)"; name=$1; line=$2; shift 2
bash scratchpad/v01812/wait_free.sh ${WAIT:-50} || exit 9
mkdir -p run; rm -rf "run/films/$name"
{ echo "$W/run/films/$name"; echo "$line"; for j in "$@"; do echo "$j"; done; } > run/symsuit.flag
touch run/options.txt; grep -q onboardAccessibility run/options.txt || printf "onboardAccessibility:false\nskipMultiplayerWarning:true\n" >> run/options.txt
node scratchpad/low_graphics_options.js run/options.txt
powershell -NoProfile -Command "(Get-Process -Id \$PID).PriorityClass='BelowNormal'; & ./gradlew.bat --priority low runClient; exit \$LASTEXITCODE" > "run/$name.log" 2>&1
echo "exit $?"; rm -f run/symsuit.flag
grep -n "HARNESS\|PERF\|error:\|BUILD\|Exception\|ERROR.*projecthero" "run/$name.log" | head -60
