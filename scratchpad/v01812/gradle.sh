# one Gradle build at below-normal priority, after everyone else's is done
bash scratchpad/v01812/wait_free.sh ${WAIT:-50} || exit 9
powershell -NoProfile -Command "(Get-Process -Id \$PID).PriorityClass='BelowNormal'; & ./gradlew.bat --priority low $* ; exit \$LASTEXITCODE"
