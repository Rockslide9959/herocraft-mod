// node scratchpad/v01811/easy_suits/harness.js install|remove   (the play-and-film harness of the raw-material Workbench)
const fs=require('fs');const C='src/client/java/com/projecthero/mod/client/',H=C+'EasySuitHarness.java',M=C+'mixin/EasySuitFrameMixin.java';
const MJ='src/client/resources/projecthero.client.mixins.json',FM='src/main/resources/fabric.mod.json';
const edit=(f,fn)=>{let t=fs.readFileSync(f,'utf8');const cr=t.includes('\r\n');const n=fn(t.replace(/\r\n/g,'\n'));fs.writeFileSync(f,cr?n.replace(/\n/g,'\r\n'):n)};
if(process.argv[2]==='remove'){fs.rmSync(H,{force:true});fs.rmSync(M,{force:true});
 edit(MJ,t=>t.replace(/\t\t"EasySuitFrameMixin",\n/,''));edit(FM,t=>t.replace(',\n\t\t\t"com.projecthero.mod.client.EasySuitHarness::init"',''));}
else{fs.copyFileSync(__dirname+'/EasySuitHarness.java.txt',H);
 fs.writeFileSync(M,fs.readFileSync('scratchpad/SuitUpFilmFrameMixin.v01811.java.txt','utf8').replace(/SuitUpFilmHarness/g,'EasySuitHarness').replace(/SuitUpFilm/g,'EasySuit').replace(/suitUpFilm/g,'easySuit'));
 edit(MJ,t=>t.includes('EasySuitFrame')?t:t.replace('"mixins": [\n','"mixins": [\n\t\t"EasySuitFrameMixin",\n'));
 edit(FM,t=>t.includes('EasySuitHarness')?t:t.replace('"com.projecthero.mod.client.ProjectHeroModClient"','"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.EasySuitHarness::init"'));}
const ok=fs.readFileSync(MJ,'utf8').includes('EasySuit')&&fs.readFileSync(FM,'utf8').includes('EasySuit');console.log(process.argv[2],'installed:',ok);
