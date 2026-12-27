// node edit.js <cutlist.json> <out base>   cut: {title, segs:[{dir, from, to, slow, label, sheet}]}
const {execFile,execFileSync}=require('child_process'),fs=require('fs'),path=require('path'),os=require('os');
const ff='C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [,,cl,out]=process.argv,c=JSON.parse(fs.readFileSync(cl,'utf8')),T=out+'_tmp';fs.mkdirSync(T,{recursive:true});fs.mkdirSync(path.dirname(out),{recursive:true});
fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf',T+'/f.ttf');
const run=a=>new Promise((r,j)=>execFile(ff,['-nostdin','-y','-v','error',...a],{cwd:T,maxBuffer:1e8},(e,o,s)=>e?j(new Error(s||e)):r()));
const frames=d=>{const p=fs.existsSync(d+'/screenshots')?d+'/screenshots':d;return p};
const txt=(f,s,x,y)=>`drawtext=fontfile=f.ttf:textfile=${f}:fontsize=${s}:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=8:x=${x}:y=${y}`;
(async()=>{
 const jobs=[];const rows=[];
 c.segs.forEach((s,i)=>{const p=frames(s.dir),n=fs.readdirSync(p).filter(f=>f.endsWith('.png')).length,a=s.from||0,b=Math.min(s.to||n,n),k=s.slow||1;
  fs.writeFileSync(`${T}/l${i}.txt`,s.label);
  const cr=s.crop?'crop='+s.crop+',':'';
  jobs.push(()=>run(['-framerate',String(60/k),'-start_number',String(a),'-t',String((b-a)*k/60),'-i',p+'/f%04d.png','-vf',`${cr}scale=854:480:force_original_aspect_ratio=decrease:flags=lanczos,pad=854:480:-1:-1,${txt('l'+i+'.txt',20,14,14)},fps=60,setsar=1`,'-c:v','libx264','-preset','medium','-crf','21','-pix_fmt','yuv420p','-threads','4',`s${i}.mp4`]));
  if(s.sheet!==false){rows.push(i);const N=8,step=Math.max(1,Math.floor((b-a-1)/(N-1)));
   jobs.push(()=>run(['-start_number',String(a),'-i',p+'/f%04d.png','-vf',`select='not(mod(n,${step}))*lt(n,${b-a})',${cr}scale=300:-2,tile=${N}x1:padding=3,${txt('l'+i+'.txt',15,6,5)}`,'-frames:v','1',`r${i}.png`]));}
 });
 const q=jobs.slice();await Promise.all([0,1,2,3].map(async()=>{while(q.length)await q.shift()()}));
 fs.writeFileSync(T+'/list.txt',c.segs.map((_,i)=>`file s${i}.mp4`).join('\n'));
 await run(['-f','concat','-i','list.txt','-c','copy','-movflags','+faststart',path.resolve(out+'.mp4')]);
 if(rows.length===1){fs.writeFileSync(T+"/x","");await run(["-i",`r${rows[0]}.png`,"-q:v","3","-frames:v","1",path.resolve(out+"_sheet.jpg")]);}else await run([...rows.flatMap(i=>['-i',`r${i}.png`]),'-filter_complex',`${rows.map((_,k)=>`[${k}]`).join('')}vstack=inputs=${rows.length}`,'-q:v','3','-frames:v','1',path.resolve(out+'_sheet.jpg')]);
 fs.rmSync(T,{recursive:true,force:true});console.log(out,fs.statSync(out+'.mp4').size/1e6,'MB',(c.segs.reduce((t,s)=>{const n=fs.readdirSync(frames(s.dir)).length;return t+(Math.min(s.to||n,n)-(s.from||0))*(s.slow||1)/60},0)).toFixed(0)+'s');
})().catch(e=>{console.error(e.message);process.exit(1)});
