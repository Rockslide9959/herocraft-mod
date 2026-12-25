// node cut.js cut.json out   cut: {fps, dir, segs:[[from,to,speed,label]]} -> out.mp4 + out_sheet.jpg (frames f%05d.png recorded at fps)
const {execFileSync}=require('child_process'),fs=require('fs'),path=require('path');
const ff='C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';const [,,cl,out]=process.argv,c=JSON.parse(fs.readFileSync(cl,'utf8')),T=out+'_tmp';
fs.mkdirSync(T,{recursive:true});fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf',T+'/f.ttf');
{const n=fs.readdirSync(c.dir+(fs.existsSync(c.dir+'/screenshots')?'/screenshots':''));if(fs.existsSync(c.dir+'/screenshots'))c.dir+='/screenshots';let k=null,miss=0;const top=Math.max(...n.filter(f=>/^f\d+\.png$/.test(f)).map(f=>+f.slice(1,-4)));
for(let i=0;i<=top;i++){const p=`${c.dir}/f${String(i).padStart(5,'0')}.png`;if(fs.existsSync(p))k=p;else if(k){fs.copyFileSync(k,p);miss++}}console.log('frames',top+1,'filled',miss);}
const run=a=>execFileSync(ff,['-nostdin','-y','-v','error',...a],{cwd:T,maxBuffer:1e8});
c.segs.forEach(([a,b,sp,label],i)=>{fs.writeFileSync(`${T}/l${i}.txt`,label);
 const t=`drawtext=fontfile=f.ttf:textfile=l${i}.txt:fontsize=22:fontcolor=white:box=1:boxcolor=black@0.65:boxborderw=9:x=(w-tw)/2:y=8`;
 run(['-framerate',''+c.fps*sp,'-start_number',''+a,'-t',''+(b-a)/(c.fps*sp),'-i',c.dir+'/f%05d.png','-vf',`pad=iw:ih+44:0:44:black,${t},fps=${c.fps},setsar=1`,'-c:v','libx264','-preset','veryfast','-crf','22','-pix_fmt','yuv420p','-threads','4',`s${i}.mp4`]);
 const N=6,st=Math.max(1,Math.floor((b-a-1)/(N-1)));
 run(['-start_number',''+a,'-i',c.dir+'/f%05d.png','-vf',`select='not(mod(n,${st}))*lt(n,${b-a})',scale=426:-2,tile=${N}x1:padding=3,${t.replace('(w-tw)/2','8').replace('y=8','y=6')}`,'-frames:v','1',`r${i}.png`]);});
fs.writeFileSync(T+'/list.txt',c.segs.map((_,i)=>`file s${i}.mp4`).join('\n'));
run(['-f','concat','-i','list.txt','-c','copy','-movflags','+faststart',path.resolve(out+'.mp4')]);
run([...c.segs.flatMap((_,i)=>['-i',`r${i}.png`]),'-filter_complex',c.segs.length>1?c.segs.map((_,k)=>`[${k}]`).join('')+`vstack=inputs=${c.segs.length}`:'null','-q:v','4','-frames:v','1',path.resolve(out+'_sheet.jpg')]);
fs.rmSync(T,{recursive:true,force:true});console.log(out,(fs.statSync(out+'.mp4').size/1e6).toFixed(1),'MB',c.segs.reduce((t,[a,b,s])=>t+(b-a)/(c.fps*s),0).toFixed(0)+' s');
