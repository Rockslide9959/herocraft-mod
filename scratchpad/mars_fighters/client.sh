#!/bin/bash
# bash scratchpad/mars_fighters/client.sh <modes, e.g. looks,m1,g5>   one self-driving client once no Minecraft runs; the harness is in the tree only meanwhile
modes=$1; dir=mf_out; J=src/client/java/com/projecthero/mod/client/MatchHarness.java; C=src/client/java/com/projecthero/mod/client/mixin/MatchHarnessCamMixin.java
busy() { powershell -NoProfile -Command "@(Get-CimInstance Win32_Process -Filter \"name='java.exe' or name='javaw.exe'\" | Where-Object { \$_.Name -eq 'javaw.exe' -or \$_.CommandLine -match 'KnotClient|devlaunchinjector|DevLaunchInjector|runClient' }).Count" | tr -d '\r'; }
i=0; until [ "$(busy)" = "0" ]; do i=$((i + 1)); [ $((i % 200)) = 1 ] && echo waiting; sleep 2; done
rm -rf run/$dir run/saves/TRIALS_* ; mkdir -p run; echo "$dir|$modes" > run/trials.flag
node scratchpad/low_graphics_options.js run/options.txt
node -e "
const fs=require('fs');let s=fs.readFileSync('scratchpad/TrialsFilmHarness.v0182.java.txt','utf8').replace(/\r\n/g,'\n').replace(/TrialsFilmHarness/g,'MatchHarness');
const a=s.indexOf('\tprivate static void stills()'),b=s.indexOf('\tprivate static void createWorld()');
s=s.slice(0,a)+fs.readFileSync('scratchpad/mars_fighters/harness_body.java.txt','utf8').replace(/\r\n/g,'\n')+'\n'+s.slice(b);
const c=s.indexOf('\t\t\tswitch (m) {'),d=s.indexOf('\t\tsay(\"DONE\");');
s=s.slice(0,c)+'\t\t\tif (m.equals(\"looks\")) {\n\t\t\t\tlooks();\n\t\t\t} else if (m.equals(\"edge\")) {\n\t\t\t\tedge();\n\t\t\t} else {\n\t\t\t\tfight(m);\n\t\t\t}\n\t\t}\n'+s.slice(d);
s=s.replace('\t\tticks++;\n','\t\tticks++;\n\t\tbotTick();\n').replace('1_100_000L','2_400_000L');
fs.writeFileSync('$J',s);fs.copyFileSync('scratchpad/mars_fighters/CamMixin.java.txt','$C');const mp='src/client/resources/projecthero.client.mixins.json',mj=fs.readFileSync(mp,'utf8'),mi=mj.indexOf('[')+1;fs.writeFileSync(mp,mj.slice(0,mi)+' \"MatchHarnessCamMixin\",'+mj.slice(mi));const p='src/main/resources/fabric.mod.json',j=fs.readFileSync(p,'utf8');fs.writeFileSync(p,j.replace(/(\"client\"\s*:\s*\[\s*)/,'\$1\"com.projecthero.mod.client.MatchHarness\", '));"
rm -f run/mf.log; ./gradlew runClient --console=plain > run/mf.log 2>&1
rm -f run/trials.flag $J $C; git checkout -q src/client/resources/projecthero.client.mixins.json src/main/resources/fabric.mod.json
grep -E "\[TRIALS\]|error:|Exception|Caused|at com.projecthero" run/mf.log | head -${2:-120}
