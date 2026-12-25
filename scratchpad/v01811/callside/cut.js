// node cut.js <frames root> <out dir> : every take as an MP4 (whole at normal speed, then from the opening on 3x slower) + a sheet
const {execFile}=require('child_process'),fs=require('fs'),path=require('path');
const ff='C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe',[,,R,O]=process.argv;fs.mkdirSync(O,{recursive:true});
const log=fs.readFileSync(R+'.log','utf8');
const go=a=>new Promise((r,j)=>execFile(ff,['-nostdin','-y','-v','error',...a],(e,o,s)=>e?j(new Error(s||e)):r()));
const takes=fs.readdirSync(R).filter(d=>/^(front|behind|side)_/.test(d));
(async()=>{for(const k of takes){let d=path.join(R,k);if(fs.existsSync(d+'/screenshots'))d+='/screenshots';
 const has=fs.readdirSync(d).filter(f=>/^f\d+\.png$/.test(f)).map(f=>+f.slice(1,-4)).sort((a,b)=>a-b);const nm=i=>d+'/f'+String(i).padStart(4,'0')+'.png';
 const N=has[has.length-1]+1;let last=has[0],gaps=0;for(let i=0;i<N;i++){if(fs.existsSync(nm(i)))last=i;else{fs.copyFileSync(nm(last),nm(i));gaps++}}
 const o=+(log.match(new RegExp(k+' opens its \\w+ at \\d+, frame (\\d+)'))||[0,60])[1],e=Math.min(N,+(log.match(new RegExp('SUITED '+k+' at \\d+, frame (\\d+)'))||[0,N-30])[1]+30),s=Math.max(0,o-30);
 const out=path.join(O,k);
 await go(['-framerate','60','-i',d+'/f%04d.png','-filter_complex',`[0]split[a][b];[a]trim=end_frame=${e},setpts=PTS-STARTPTS[x];[b]trim=start_frame=${s}:end_frame=${e},setpts=3*(PTS-STARTPTS)[y];[x][y]concat=n=2:v=1,fps=60[v]`,'-map','[v]','-c:v','libx264','-preset','fast','-crf','20','-threads','4','-pix_fmt','yuv420p','-movflags','+faststart',out+'.mp4']);
 const step=Math.max(1,Math.floor((e-s)/20));
 await go(['-framerate','60','-start_number',String(s),'-i',d+'/f%04d.png','-vf',`select='not(mod(n,${step}))*lt(n,${e-s})',crop=ih:ih,scale=360:360,tile=5x4:padding=4`,'-frames:v','1','-q:v','3',out+'_sheet.jpg']);
 console.log(k,N,'gaps',gaps,'open',o,'on',e-30)}})().catch(e=>{console.error(e.message);process.exit(1)});
