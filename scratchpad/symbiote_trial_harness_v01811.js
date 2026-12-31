// Self-driving film client for the Symbiote mind trial (v0.18.11), built on the v0.18.8 Viltrumite one.
// node scratchpad/symbiote_trial_harness_v01811.js on <out dir> [segments] | off     (segments: body,trial,lost)
const fs=require('fs');const root=__dirname+'/..';
const dst=root+'/src/client/java/com/projecthero/mod/client/SymbioteTrialHarness.java',fm=root+'/src/main/resources/fabric.mod.json';
let m=fs.readFileSync(fm,'utf8');const eol=m.includes('\r\n')?'\r\n':'\n';
const ent=','+eol+'\t\t\t"com.projecthero.mod.client.SymbioteTrialHarness"';
m=m.replace(ent,'');
if(process.argv[2]==='on'){
 let s=fs.readFileSync(__dirname+'/viltrumite_v0188/ViltrumiteFilmHarness.v0188.java.txt','utf8').replace(/\r\n/g,'\n').replace(/ViltrumiteFilmHarness/g,'SymbioteTrialHarness');
 s=s.replace('1_200_000L','780_000L').replace('renderDistance().set(10)','renderDistance().set(6)').replace('ticks % 2 == 0','ticks % every == 0').replace('private static int frame;','private static int frame;\n\tprivate static int every = 1;\n\tprivate static volatile Runnable bot;').replace('ticks++;','ticks++;\n\t\t\tRunnable b = bot;\n\t\t\tif (b != null && mc.player != null) {\n\t\t\t\tb.run();\n\t\t\t}').replace("RocketLanding.good(l, b, 0, true)",'true').replaceAll('viltrumite.flag','symbiotetrial.flag');
 // its own limits: no flag = close at once; no world 2 minutes after the title screen = say so and close; 13 minutes for everything
 s=s.replace(/(if \(!Files\.exists\(flag\)\) \{\n)\t\t\treturn;/,'$1\t\t\tSystem.out.println("[HARNESS] FAILED no flag file");\n\t\t\tRuntime.getRuntime().halt(4);');
 s=s.replace('\t\tlog("watchdog")','\t\tlog("watchdog: 13 minutes are over")');
 s=s.replace('\t\tclient(() -> {\n\t\t\tMC.getWindow()','\t\tThread noWorld = new Thread(() -> {\n\t\t\tsleep(120_000L);\n\t\t\tif (MC.level == null) {\n\t\t\t\tlog("FAILED no world 2 minutes after the title screen, screen " + MC.screen);\n\t\t\t\tRuntime.getRuntime().halt(5);\n\t\t\t}\n\t\t}, "no-world");\n\t\tnoWorld.setDaemon(true);\n\t\tnoWorld.start();\n\t\tclient(() -> {\n\t\t\tMC.getWindow()');
 for(const need of ['symbiotetrial.flag")','halt(4)','halt(5)','bot;'])if(!s.includes(need))throw new Error('harness is missing '+need);
 const [calls,body]=fs.readFileSync(__dirname+'/symbiote_trial_v01811_segments.java.txt','utf8').replace(/\r\n/g,'\n').split('//====BODY');
 const a=s.indexOf('\t\tsegment("lineup"'),b=s.indexOf('\t}\n\n\t// ------',a);
 s=s.slice(0,a)+calls+s.slice(b);
 s=s.slice(0,s.indexOf('\t// ------',a))+body+'\n}\n';
 fs.writeFileSync(dst,s);
 m=m.replace('"com.projecthero.mod.client.ProjectHeroModClient"','"com.projecthero.mod.client.ProjectHeroModClient"'+ent);
 fs.mkdirSync(root+'/run',{recursive:true});fs.writeFileSync(root+'/run/symbiotetrial.flag',process.argv[3]+(process.argv[4]?'\n'+process.argv[4]:'')+'\n');
}else fs.rmSync(dst,{force:true});
fs.writeFileSync(fm,m);console.log('harness',process.argv[2]);
