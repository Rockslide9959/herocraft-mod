// node scratchpad/v01811/long_course/install.js install|remove   (never commit while installed)
const fs=require('fs'),D=__dirname,mode=process.argv[2],C='src/client/java/com/projecthero/mod/client/';
const MJ='src/client/resources/projecthero.client.mixins.json',FM='src/main/resources/fabric.mod.json';
const edit=(f,fn)=>{let t=fs.readFileSync(f,'utf8');const cr=t.includes('\r\n');t=fn(t.replace(/\r\n/g,'\n'));fs.writeFileSync(f,cr?t.replace(/\n/g,'\r\n'):t)};
const mix=fs.readFileSync(D+'/mixins.txt','utf8').replace(/\r\n/g,'\n').split('//// ').slice(1).map(s=>[s.slice(0,s.indexOf('\n')),s.slice(s.indexOf('\n')+1)]);
const E='"com.projecthero.mod.client.ProjectHeroModClient"',X=',\n\t\t\t"com.projecthero.mod.client.LongCourseFilm"';
if(mode==='remove'){for(const [n] of mix)fs.rmSync(C+'mixin/'+n+'.java',{force:true});for(const n of ['LongCourse','LongCourseFilm','LongCourseWild'])fs.rmSync(C+n+'.java',{force:true});
 edit(MJ,t=>t.replace(/\t\t"LongCourse\w+",\n/g,''));edit(FM,t=>t.replace(X,''));}
else{for(const [n,s] of mix)fs.writeFileSync(C+'mixin/'+n+'.java',s);for(const n of ['LongCourse','LongCourseFilm','LongCourseWild'])fs.copyFileSync(D+'/'+n+'.java.txt',C+n+'.java');
 edit(MJ,t=>t.includes('LongCourse')?t:t.replace('"mixins": [\n','"mixins": [\n'+mix.map(([n])=>`\t\t"${n}",\n`).join('')));
 edit(FM,t=>t.includes('LongCourseFilm')?t:t.replace(E,E+X));}
console.log(mode,'ok');
