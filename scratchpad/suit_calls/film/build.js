// builds CallFilmHarness from the committed SuitUp harness; install|remove
const fs=require('fs'),path=require('path');const mode=process.argv[2],S=__dirname;
const C='src/client/java/com/projecthero/mod/client/';
const files={H:C+'CallFilmHarness.java',M:C+'mixin/CallFilmCamMixin.java',F:C+'mixin/CallFilmFrameMixin.java',K:C+'mixin/CallFilmCardMixin.java'};
const MJ='src/client/resources/projecthero.client.mixins.json',FM='src/main/resources/fabric.mod.json';
const edit=(f,fn)=>{let t=fs.readFileSync(f,'utf8');const cr=t.includes('\r\n');t=fn(t.replace(/\r\n/g,'\n'));fs.writeFileSync(f,cr?t.replace(/\n/g,'\r\n'):t)};
const rd=f=>fs.readFileSync('scratchpad/'+f,'utf8').replace(/\r\n/g,'\n');
if(mode==='remove'){for(const f of Object.values(files))fs.rmSync(f,{force:true});
 edit(MJ,t=>t.replace(/\t\t"CallFilm\w+",\n/g,''));edit(FM,t=>t.replace(',\n\t\t\t"com.projecthero.mod.client.CallFilmHarness"',''));}
else{
 let h=rd('SuitUpFilmHarness.v01811.java.txt');h=h.slice(h.indexOf('package '));
 const rep=(a,b)=>{if(!h.includes(a))throw 'missing '+a;h=h.split(a).join(b)};
 rep('SuitUpFilmHarness','CallFilmHarness');rep('suitup.flag','callfilm.flag');rep('"SUITUP_"','"CALLFILM_"');rep('1_200_000L','1_500_000L');
 rep('p.setYRot(180f);\n\t\tp.yRotO = 180f;','p.setYRot(lockYaw);\n\t\tp.yRotO = lockYaw;');
 for(const k of ['yBodyRot','yBodyRotO','yHeadRot','yHeadRotO'])rep('p.'+k+' = 180f;','p.'+k+' = lockYaw;');
 rep('private static float lockPitch = 0f;','private static float lockPitch = 0f, lockYaw = 180f;\n\tprivate static float baseRate = 20f;');
 rep('j[0].equals("case") ?','j[0].equals("box") ? box(mc, t, j[1], v) : j[0].equals("cross") ? cross(mc, t, j[1], v) : j[0].equals("swap") ? change(mc, t, j[1], v) : j[0].equals("rescue") ? change(mc, t, "rescue", j[1]) : j[0].equals("down") ? down(mc, t, j[1], v) : j[0].equals("sorter") ? sorter(mc, t, j[1], v) : j[0].equals("drain") ? drain(mc, t, j[1], v) : j[0].equals("errand") ? errand(mc, t, j[1], v) : j[0].equals("jobs") ? jobs(mc, t, j[1], v) : j[0].equals("menu") ? menu(mc, t, j[1]) : j[0].equals("home") ? goHome(mc, t, j[1]) : j[0].equals("legion") ? legion(mc, t, j[1], v) : j[0].equals("call") ? call(mc, t, j[1], v) : j[0].equals("case") ?');
 rep('server(mc, p -> p.server.tickRateManager().setTickRate(rate));','mc.options.renderDistance().set(10);\n\t\t\t\tmc.options.simulationDistance().set(6);\n\t\t\t\tmc.options.entityDistanceScaling().set(1.0);');
 rep('subLast = at;\n','if (subLast < 0) {\n\t\t\tsubFirst = at;\n\t\t}\n\t\tsubLast = at;\n\t\trecN = (int) (at - subFirst);\n');rep('private static long subLast = -1;','private static long subLast = -1, subFirst;');
 const i=h.lastIndexOf('\tprivate static void createWorld()');
 h=h.slice(0,i)+fs.readFileSync(S+'/call.java.txt','utf8').replace(/\r\n/g,'\n')+(process.argv[3]==='nocross'?'':fs.readFileSync(S+'/cross.java.txt','utf8'))+fs.readFileSync(S+'/round2.java.txt','utf8')+fs.readFileSync(S+'/box.java.txt','utf8')+fs.readFileSync(S+'/fall.java.txt','utf8').replace(/\r\n/g,'\n')+'\n'+h.slice(i);
 fs.writeFileSync(files.H,h);
 fs.writeFileSync(files.M,rd('SuitUpFilmCamMixin.v01811.java.txt').replace(/SuitUpFilm/g,'CallFilm').replace(/suitUpFilm/g,'callFilm'));
 fs.writeFileSync(files.F,rd('SuitUpFilmFrameMixin.v01811.java.txt').replace(/SuitUpFilm/g,'CallFilm').replace(/suitUpFilm/g,'callFilm'));
 fs.writeFileSync(files.K,rd('EraThreeFilmCardMixin.v01811.java.txt').replace(/EraThreeFilm/g,'CallFilm').replace('eraThreeNoCard','callFilmNoCard'));
 edit(MJ,t=>t.includes('CallFilmCam')?t:t.replace('"mixins": [\n','"mixins": [\n\t\t"CallFilmCamMixin",\n\t\t"CallFilmFrameMixin",\n\t\t"CallFilmCardMixin",\n'));
 edit(FM,t=>t.includes('CallFilmHarness')?t:t.replace('"com.projecthero.mod.client.ProjectHeroModClient"','"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.CallFilmHarness"'));
}
console.log(mode,'ok');
