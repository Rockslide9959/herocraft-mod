// v0.18.12: installs / removes the Sentry mindscape film harness (and the bots it lets play).  node scratchpad/sentry_mind_harness_v01812.js install|remove
const fs=require('fs'),D='src/client/java/com/projecthero/mod/client/',J='src/main/resources/fabric.mod.json',E='"com.projecthero.mod.client.SentryMindHarness"',C='"com.projecthero.mod.client.ProjectHeroModClient"';
let j=fs.readFileSync(J,'utf8');
if(process.argv[2]==='remove'){for(const n of ['SentryMindHarness','MindBots'])fs.rmSync(D+n+'.java',{force:true});j=j.replace(/,\r?\n\t*"com\.projecthero\.mod\.client\.SentryMindHarness"/,'');}
else{const t=fs.readFileSync('scratchpad/SentryMindHarness.v01812.java.txt','utf8');fs.writeFileSync(D+'SentryMindHarness.java',t.slice(t.indexOf('package ')));
fs.writeFileSync(D+'MindBots.java',fs.readFileSync('src/gametest/java/com/projecthero/mod/gametest/MindBots.java','utf8').replace('package com.projecthero.mod.gametest;','package com.projecthero.mod.client;'));
if(!j.includes(E))j=j.replace(C,C+','+(j.includes('\r\n')?'\r\n':'\n')+'\t\t\t'+E);}
fs.writeFileSync(J,j);console.log(process.argv[2]);
