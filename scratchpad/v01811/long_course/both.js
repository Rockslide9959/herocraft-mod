// node both.js <run dir> <out base>    both runs side by side on one clock that starts at the H press (env FAST: speed of the middle part)
const F=require('./film.js'),fs=require('fs'),path=require('path');
(async()=>{
 const [,,dir,out]=process.argv,runs=['A','B'].map(j=>({j,r:F.read(dir,j)})),FAST=+(process.env.FAST||8),T=out+'_tmp';
 for(const q of runs){const r=q.r;q.end=((r.at(r.ev.suited)||r.T[r.T.length-1].t-60)-r.H)/20;q.first=((r.at(r.ev.first)||r.H+q.end*20)-r.H)/20;q.lag=(r.H*3-r.first.main)/60}
 // one speed for both at any moment: normal at the start and round each arrival
 const all=Math.max(...runs.map(q=>q.end))+2.4,slow=[[-1,12],...runs.map(q=>[q.first-7,q.end+2.4])].sort((a,b)=>a[0]-b[0]),segs=[];let t=-1;
 for(const [a,b] of slow){if(a-t>1){segs.push([t,a,FAST]);t=a}if(b>t){segs.push([t,Math.min(b,all),1]);t=b}}
 // EYES=from,to: that stretch of the Micro-Repeaters from the player's eyes
 const ey=process.env.EYES?process.env.EYES.split(',').map(Number):null;if(ey){const o=[];for(const [a,b,v] of segs.splice(0)){const c=[a,...ey.filter(q=>q>a&&q<b),b];for(let i=1;i<c.length;i++)o.push([c[i-1],c[i],v])}segs.push(...o)}
 fs.mkdirSync(T,{recursive:true});fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf',T+'/f.ttf');
 const esc=s=>String(s).replace(/'/g,'').replace(/:/g,'\\:'),TITLE={A:'Micro-Repeaters, Mark VI in pieces',B:'Sentry Mode, the whole Mark XI'};
 const d=(id,x,y,s,txt)=>`drawtext@${id}=fontfile=f.ttf:fontsize=${s}:fontcolor=white:x=${x}:y=${y}:text='${esc(txt)}'`;
 let dur=0;const jobs=segs.map(([a,b,sp],k)=>async()=>{
  const cmd=[];let was='';for(let q=a;q<b;q+=.1*sp){const o=[];
    for(const {j,r} of runs){const l=F.label(r,j,r.H+q*20);o.push(`drawtext@n${j} reinit 'text=${esc(l.name)}'`,`drawtext@l${j} reinit 'text=${esc(l.left+' blocks left')}'`)}
    o.push(`drawtext@c reinit 'text=${esc(F.mmss(Math.max(0,q)))}'`);if(o.join()!==was){was=o.join();cmd.push(((q-a)/sp).toFixed(3)+' '+o.join(', ')+';')}}
  fs.writeFileSync(`${T}/c${k}.txt`,cmd.join('\n'));
  const len=b-a,pre=runs.map((q,i)=>{const stop=q.end+2.4,s=Math.min(a,stop-.1),e=ey&&q.j==='A'&&a>=ey[0]&&b<=ey[1];return['-ss',Math.max(0,s+(e?(q.r.H*3-q.r.first.eyes)/60:q.lag)).toFixed(4),'-t',Math.max(.1,Math.min(len,stop-s)).toFixed(4),'-i',path.resolve(dir,q.j+(e?'_eyes':'_main')+'_raw.mp4')]}).flat();
  const vf=runs.map((q,i)=>`[${i}:v]setpts=(PTS-STARTPTS)/${sp},fps=60,scale=956:538:out_color_matrix=bt709,tpad=stop_mode=clone:stop_duration=${(len/sp+1).toFixed(2)},setsar=1,pad=960:540:2:1:black[v${i}]`).join(';')
   +`;[v0][v1]hstack,pad=1920:1080:0:270:0x15181d,sendcmd=f=c${k}.txt,`+[...runs.map(({j},i)=>[d('t'+j,i*960+30,200,40,TITLE[j]),d('n'+j,i*960+30,836,44,' '),d('l'+j,i*960+30,900,44,' ')]).flat(),d('c','(w-tw)/2',60,96,' '),d('s','w-tw-30',84,44,sp>1?sp+' x speed':'normal speed')].join(',');
  dur+=len/sp;await F.run([...pre,'-filter_complex',vf,'-t',(len/sp).toFixed(3),'-an','-c:v','h264_nvenc','-preset','p6','-rc','vbr','-cq',process.env.CQ||'24','-b:v','0','-maxrate',process.env.MAX||'9M','-bufsize','18M','-pix_fmt','yuv420p','-video_track_timescale','60000',`p${k}.mp4`],T)});
 for(let i=0;i<jobs.length;i+=2)await Promise.all(jobs.slice(i,i+2).map(f=>f()));
 fs.writeFileSync(T+'/l.txt',segs.map((s,k)=>`file 'p${k}.mp4'`).join('\n'));
 await F.run(['-f','concat','-safe','0','-i','l.txt','-c','copy','-movflags','+faststart',path.resolve(out+'.mp4')],T);
 await F.run(['-i',path.resolve(out+'.mp4'),'-vf',`fps=${(12/dur).toFixed(5)},scale=640:-2,tile=3x4:padding=4`,'-frames:v','1','-q:v','3',path.resolve(out+'_sheet.jpg')]);
 fs.rmSync(T,{recursive:true,force:true});console.log(out,(fs.statSync(out+'.mp4').size/1e6).toFixed(1)+' MB',dur.toFixed(1)+' s',JSON.stringify(segs));
})().catch(e=>{console.error(e.message);process.exit(1)});
