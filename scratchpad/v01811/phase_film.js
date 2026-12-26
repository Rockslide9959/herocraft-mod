// The phase flight films: install | remove | cut <out dir with the takes> <films dir>
const fs=require('fs'),path=require('path'),cp=require('child_process');const mode=process.argv[2];
const C='src/client/java/com/projecthero/mod/client/',H=C+'PhaseFilmHarness.java',M=C+'mixin/PhaseFilmCamMixin.java',F=C+'mixin/PhaseFilmFrameMixin.java';
const MJ='src/client/resources/projecthero.client.mixins.json',FM='src/main/resources/fabric.mod.json';
const edit=(f,fn)=>{let t=fs.readFileSync(f,'utf8');const cr=t.includes('\r\n');t=fn(t.replace(/\r\n/g,'\n'));fs.writeFileSync(f,cr?t.replace(/\n/g,'\r\n'):t)};
const rd=f=>fs.readFileSync('scratchpad/'+f,'utf8').replace(/\r\n/g,'\n').replace(/SuitUpFilm/g,'PhaseFilm').replace(/suitUpFilm/g,'phaseFilm');
if(mode==='install'){
 const h=rd('v01811/PhaseFilmHarness.java.txt');fs.writeFileSync(H,h.slice(h.indexOf('package ')));
 fs.writeFileSync(M,rd('SuitUpFilmCamMixin.v01811.java.txt').replace(/\t\tvar fol[\s\S]*?\n\t\t}\n(?=\t\tif \(pos)/,'').replace('\t\tVec3 pos =','\t\tPhaseFilmHarness.aim();\n\t\tVec3 pos ='));
 fs.writeFileSync(F,rd('SuitUpFilmFrameMixin.v01811.java.txt'));
 edit(MJ,t=>t.includes('PhaseFilmCam')?t:t.replace('"mixins": [\n','"mixins": [\n\t\t"PhaseFilmCamMixin",\n\t\t"PhaseFilmFrameMixin",\n'));
 edit(FM,t=>t.includes('PhaseFilmHarness')?t:t.replace('"com.projecthero.mod.client.ProjectHeroModClient"','"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.PhaseFilmHarness"'));
}else if(mode==='remove'){for(const f of[H,M,F])fs.rmSync(f,{force:true});
 edit(MJ,t=>t.replace(/\t\t"PhaseFilm\w+",\n/g,''));edit(FM,t=>t.replace(',\n\t\t\t"com.projecthero.mod.client.PhaseFilmHarness"',''));
}else if(mode==='cut'){
 const ff='C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe',S=process.argv[3],O=process.argv[4];fs.mkdirSync(O,{recursive:true});
 const N={vision:'Vision',surfer:'Silver Surfer',chill:'Big Chill'},font="fontfile='C\\:/Windows/Fonts/arialbd.ttf'";
 const n=d=>fs.readdirSync(path.join(S,d,'screenshots')).length,run=a=>{const r=cp.spawnSync(ff,['-y','-loglevel','error',...a],{encoding:'utf8'});if(r.status)throw r.stderr;};
 const lab=t=>`drawtext=${font}:text='${t}':x=16:y=14:fontsize=26:fontcolor=white:box=1:boxcolor=black@0.55:boxborderw=8`;
 for(const h of Object.keys(N))for(const v of['out','eyes']){
  const a='ghost_'+v,b=h+'_'+v;if(!fs.existsSync(path.join(S,b)))continue;const len=Math.max(n(a),n(b)),f=path.join(O,`${h}_${v==='out'?'from_outside':'through_his_eyes'}`);
  const pad=(i,d,t)=>`[${i}:v]scale=960:540,${lab(t)},tpad=stop_mode=clone:stop=${len-n(d)}[v${i}]`;
  run(['-framerate','40','-i',path.join(S,a,'screenshots','f%04d.png'),'-framerate','40','-i',path.join(S,b,'screenshots','f%04d.png'),'-filter_complex',pad(0,a,'Ghostfreak')+';'+pad(1,b,N[h])+';[v0][v1]vstack[o]','-map','[o]','-c:v','libx264','-pix_fmt','yuv420p','-crf','19',f+'.mp4']);
  run(['-i',f+'.mp4','-vf',`select='not(mod(n,${Math.ceil(len/12)}))',scale=480:-1,tile=4x3`,'-frames:v','1','-fps_mode','vfr','-q:v','3',f+'_sheet.jpg']);console.log(f,len);
 }
}
console.log(mode,'ok');
