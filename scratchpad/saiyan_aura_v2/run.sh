#!/bin/bash
# one harness run: bash scratchpad/saiyan_aura_v2/run.sh "<scenes>" ; refuses while the user's own game is open (other sessions' test clients are fine)
powershell -NoProfile -ExecutionPolicy Bypass -File scratchpad/saiyan_aura_v2/game_open.ps1 || { echo "the game is open: not starting"; exit 9; }
mkdir -p run; rm -rf run/saiyanlooks_out; echo "$1" > run/saiyanlooks.flag
node scratchpad/low_graphics_options.js run/options.txt; echo 'eula=true' > run/eula.txt
grep -q onboardAccessibility run/options.txt || printf 'onboardAccessibility:false\nskipMultiplayerWarning:true\n' >> run/options.txt
timeout 560 ./gradlew runClient > run/looks.log 2>&1; grep -E "HARNESS|error:|Exception" run/looks.log | head -20; ls run/saiyanlooks_out/screenshots 2>/dev/null | wc -l
