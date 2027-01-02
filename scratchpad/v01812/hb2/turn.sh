# waits until no other session's gradle build or client and no game is running, then runs gradlew here:  bash turn.sh <gradle args>
cd "$(dirname "$0")/../../.."
free() { powershell -NoProfile -Command "@(Get-CimInstance Win32_Process | ? { (\$_.Name -like 'java*' -and (\$_.CommandLine -match 'gradle-wrapper.jar|KnotClient|DevLaunchInjector|minecraft')) -or \$_.Name -like 'Warframe*' }).Count" | tr -d '\r'; }
n=0; while [ "$n" -lt 1 ]; do if [ "$(free)" = "0" ]; then n=1; else n=0; sleep 4; fi; done
./gradlew "$@" 2>&1 | tail -${TAIL:-60}
