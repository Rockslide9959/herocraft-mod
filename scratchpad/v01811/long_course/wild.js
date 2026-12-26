// node wild.js <run dir> <A|B> <out base> <title> [cut|uncut|bumps]    films of one call in a natural world (LongCourseWild)
// env FAST = speed of the middle, HEAD / LAST = seconds at normal speed at the start / before the first part is on
const F=require('./film.js'),fs=require('fs'),path=require('path');
const dist=v=>Math.hypot(...v),clean=s=>String(s).replace(/\\/g,'').replace(/'/g,'').replace(/:/g,'\\:').replace(/%/g,'');
(async()=>{
 const [,,dir,job,out,title,mode='cut']=process.argv,r=F.read(dir,job),by=new Map(r.T.map(x=>[x.t,x]));
 for(const x of r.T){const d=x.p.filter(p=>p.k!=='L').map(p=>dist(p.v));x.near=d.length?Math.min(...d):0}
 const fin=r.at(r.ev.suited),first=r.at(r.ev.first),end=(fin||r.T[r.T.length-1].t-60)+50,far=r.T.length?r.T[0].near:0;
 const left=t=>{if(fin&&t>=fin)return 0;for(let q=0;q<12;q++){const x=by.get(Math.floor(t)-q);if(x)return x.near}return far};
 console.log(r.E.filter(e=>!/bump/.test(e)).join('\n'));console.log('flight',fin?((fin-r.H)/20).toFixed(1)+' s':'never finished','distance',far.toFixed(0));
 const T=out+'_tmp',raw=v=>path.resolve(dir,`${job}_${v}_raw.mp4`);fs.mkdirSync(T,{recursive:true});fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf',T+'/f.ttf');
 const a=r.H-20,segs=[];                                   // [from, to, speed, view, note]
 if(mode==='uncut')segs.push([a,end,1,'main','']);
 else if(mode==='bumps'){const L=r.E.map(e=>e.match(/^bump n (\d+) part (\S+) \d+ hard ([\d.]+)/)).filter(Boolean).map(m=>({t:r.at(+m[1]),p:m[2],h:+m[3]})).sort((x,y)=>y.h-x.h),pick=[];
  for(const b of L)if(pick.length<+(process.env.N||4)&&!pick.some(q=>Math.abs(q.t-b.t)<60))pick.push(b);
  for(const b of pick.sort((x,y)=>x.t-y.t)){const n=b.p.toLowerCase().replace(/_/g,' ');segs.push([b.t-30,b.t+24,1,'main',`the ${n} knocks into something`],[b.t-14,b.t+18,.4,'main',`the same again, slowly: the ${n}`])}
  console.log(L.length,'bumps');if(!segs.length)throw Error('no bumps in this run')}
 else{const h=a+20*+(process.env.HEAD||9),z=Math.max(h,(first||end-120)-20*+(process.env.LAST||8)),fast=+(process.env.FAST||6);
  segs.push([a,z-h>40?h:end,1,'main','']);if(z-h>40)segs.push([h,z,fast,'main',''],[z,end,1,'main','']);
  if(r.first.eyes)segs.push([Math.max(Math.ceil(r.first.eyes/3)+1,(first||end-120)-80),end,1,'eyes','the same moment, through the player\'s eyes'])}
 let dur=0;const jobs=segs.map(([f,t,sp,view,note],k)=>async()=>{
  const cmd=[];let was='';for(let q=f;q<t;q+=2*sp){const s=`${left(q).toFixed(0)} blocks away     ${F.mmss(Math.max(0,(Math.min(q,fin||q)-r.H)/20))}`+(fin&&q>=fin?'     suited':'');if(s!==was){was=s;cmd.push(`${((q-f)/20/sp).toFixed(3)} drawtext@b reinit 'text=${clean(s)}';`)}}
  fs.writeFileSync(`${T}/c${k}.txt`,cmd.join('\n'));
  const d=(id,x,y,s,txt)=>`drawtext@${id}=fontfile=f.ttf:fontsize=${s}:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=14:x=${x}:y=${y}:text='${clean(txt)}'`;
  const vf=[`setpts=(PTS-STARTPTS)/${sp}`,'fps=60','scale=out_color_matrix=bt709',`sendcmd=f=c${k}.txt`,d('t',30,28,36,title),d('b',30,100,44,' '),d('s','w-tw-30',28,44,sp===1?'normal speed':sp<1?'slowed down':sp+' x speed'),...(note?[d('n','(w-tw)/2','h-90',40,note)]:[])].join(',');
  dur+=(t-f)/20/sp;
  await F.run(['-ss',Math.max(0,(f*3-r.first[view])/60).toFixed(4),'-t',((t-f)*3/60).toFixed(4),'-i',raw(view),'-vf',vf,'-an','-c:v','h264_nvenc','-preset','p6','-rc','vbr','-cq',process.env.CQ||'24','-b:v','0','-maxrate',process.env.MAX||'10M','-bufsize','20M','-pix_fmt','yuv420p','-video_track_timescale','60000',`p${k}.mp4`],T)});
 for(let i=0;i<jobs.length;i+=2)await Promise.all(jobs.slice(i,i+2).map(f=>f()));
 fs.writeFileSync(T+'/l.txt',segs.map((s,k)=>`file 'p${k}.mp4'`).join('\n'));
 await F.run(['-f','concat','-safe','0','-i','l.txt','-c','copy','-movflags','+faststart',path.resolve(out+'.mp4')],T);
 await F.run(['-i',path.resolve(out+'.mp4'),'-vf',`fps=${(20/dur).toFixed(5)},scale=640:-2,tile=4x5:padding=4`,'-frames:v','1','-q:v','3',path.resolve(out+'_sheet.jpg')]);
 fs.rmSync(T,{recursive:true,force:true});console.log(out,(fs.statSync(out+'.mp4').size/1e6).toFixed(1)+' MB',dur.toFixed(1)+' s');
})().catch(e=>{console.error(e.message);process.exit(1)});
