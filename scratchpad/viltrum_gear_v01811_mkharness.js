// Builds the self-driving film harness for the Viltrumite gear (v0.18.11) from the v0.18.8 one: node scratchpad/viltrum_gear_v01811_mkharness.js on|off
// on: writes src/client/.../ViltrumGearHarness.java, adds the entrypoint, writes run/viltrumite.flag (argv[3] = out dir, argv[4] = segments)
const fs=require('fs');const root=__dirname+'/..';
const dst=root+'/src/client/java/com/projecthero/mod/client/ViltrumGearHarness.java',fm=root+'/src/main/resources/fabric.mod.json';
let m=fs.readFileSync(fm,'utf8');const eol=m.includes('\r\n')?'\r\n':'\n';
const ent=','+eol+'\t\t\t"com.projecthero.mod.client.ViltrumGearHarness"';
m=m.replace(ent,'');
// CAM=1: also the camera mixin (segments that set camRel/camOff)
const cam=root+'/src/client/java/com/projecthero/mod/client/mixin/ViltrumGearCamMixin.java',mj=root+'/src/client/resources/projecthero.client.mixins.json';
let j=fs.readFileSync(mj,'utf8').replace(/\t\t"ViltrumGearCamMixin",\r?\n/,'');
fs.rmSync(cam,{force:true});
if(process.argv[2]==='on'&&process.env.CAM){fs.writeFileSync(cam,fs.readFileSync(__dirname+'/viltrum_turns_v01811_CamMixin.java.txt','utf8'));j=j.replace(/"mixins": \[(\r?\n)/,(a,e)=>a+'\t\t"ViltrumGearCamMixin",'+e);}
if(j!==fs.readFileSync(mj,'utf8'))fs.writeFileSync(mj,j);
if(process.argv[2]==='on'){
 let s=fs.readFileSync(__dirname+'/viltrumite_v0188/ViltrumiteFilmHarness.v0188.java.txt','utf8').replace(/\r\n/g,'\n').replace(/ViltrumiteFilmHarness/g,'ViltrumGearHarness');
 s=s.replace('vs[0].rushForTest()','{}');s=s.replace('1_200_000L',(process.env.LIMIT||'600_000')+'L').replace('renderDistance().set(10)','renderDistance().set(6)');
 const extra=fs.readFileSync(__dirname+'/'+(process.env.SEG||'viltrum_gear_v01811')+'_segments.java.txt','utf8').replace(/\r\n/g,'\n');
 const [calls,body]=extra.split('//====BODY');
 const a=s.indexOf('\t\tsegment("lineup"'),b=s.indexOf('\t}\n\n\t// ------',a);
 s=s.slice(0,a)+calls+s.slice(b);
 s=s.slice(0,s.lastIndexOf('}'))+body+'\n}\n';
 fs.writeFileSync(dst,s);
 m=m.replace('"com.projecthero.mod.client.ProjectHeroModClient"','"com.projecthero.mod.client.ProjectHeroModClient"'+ent);
 fs.mkdirSync(root+'/run',{recursive:true});fs.writeFileSync(root+'/run/viltrumite.flag',process.argv[3]+(process.argv[4]?'\n'+process.argv[4]:'')+'\n');
}else fs.rmSync(dst,{force:true});
fs.writeFileSync(fm,m);console.log('harness',process.argv[2]);
