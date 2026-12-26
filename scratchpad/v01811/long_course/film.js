// node film.js <run dir> <A|B> <out base> <title> uncut|cut|show|stats     films and numbers of one run of the long course
// A raw film frame is a third of a tick, so 60 frames a second is normal speed. Labels come from the run's own log.
const {execFile}=require('child_process'),fs=require('fs'),path=require('path');
const FF='C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const NAMES=['Broken walls','Pillar forest','Zigzag','Shafts, up and down','U-turns and dead ends','Under water','Cave','City street','Lava hall','Moving doors'];
const run=(a,cwd)=>new Promise((r,j)=>execFile(FF,['-nostdin','-y','-v','error',...a],{cwd,maxBuffer:1e8},(e,o,s)=>e?j(new Error((s||e.message).slice(-1500))):r()));
function read(dir,job,plain){
 const L=fs.readFileSync(path.join(dir,job+(plain?'_plain':'')+'.log'),'utf8').split(/\r?\n/),T=[],E=[],first={};let H=null,ev={};
 for(const l of L){
  if(l.startsWith('P ')){const m=l.match(/^P (\d+) (\d+) ms (\d+) w (\d) (.*)/);if(!m)continue;
   T.push({n:+m[1],t:+m[2],us:+m[3],w:+m[4],p:m[5].trim().split(' ').map(s=>{const k=/^[hL]/.test(s)?s[0]:'';return{k,v:s.slice(k?1:0).split(',').map(Number)}})})}
  else if(l.startsWith('E ')){E.push(l.slice(2));let m;if(m=l.match(/H pressed n (\d+) t (\d+)/))H=+m[2];
   for(const [k,re] of [['called',/^E called n (\d+)/],['first',/^E (?:first part on|opens up) n (\d+)/],['suited',/^E suited n (\d+)/],['door',/^E last door opens n (\d+)/],['wait',/^E waiting outside n (\d+)/],['end',/^E end n (\d+)/]])if((m=l.match(re))&&!ev[k])ev[k]=+m[1]}
  else if(l.startsWith('F ')){const m=l.match(/^F \w_(\w+) first (\d+)/)||l.match(/^F (\w+) first (\d+)/);if(m)first[m[1]]=+m[2]}
 }
 const off=T.length?T[0].t-T[0].n:0;                      // game time = n + off
 for(const x of T){const f=x.p.filter(p=>p.k!=='L');x.front=f.length?Math.max(...f.map(p=>p.v[0])):2000;x.back=f.length?Math.min(...f.map(p=>p.v[0])):2000}
 const sec=[];let best=-1,s=-1;for(const x of T){best=Math.max(best,x.front);const k=Math.max(0,Math.min(9,Math.floor((best+4)/200)));while(s<k)sec[++s]=x.t}
 let stuck=null;if(!ev.suited){let b=-1;for(const x of T)if(x.front>b+1){b=x.front;stuck=x.t}}
 // whom the slanted camera stays with (as LongCourseFilm.slant picks them), two ticks late: the section and distance on the film are theirs
 const csec=[];let lead=-1,want=0;const cx=[];
 for(const x of T){const v=x.p.map(p=>p.k==='L'?null:p.v),near=i=>v[i]?v.filter(q=>q&&(q[0]-v[i][0])**2+(q[1]-v[i][1])**2+(q[2]-v[i][2])**2<144).length:0;let b=-1,most=0,mine=0;
  for(let i=0;i<v.length;i++){const k=near(i);if(k>most||k===most&&b>=0&&v[i]&&v[i][0]>v[b][0]+14){most=k;b=i}if(i===lead)mine=k}
  want=most>=mine+3?want+1:0;if(lead<0||!v[lead]||want>24){lead=b;want=0}cx.push(b<0?null:v[lead][0])}
 T.forEach((x,i)=>{const c=cx[Math.max(0,i-2)];x.cam=c==null?x.front:c});
 {let m=-1,k0=-1;for(const x of T){m=Math.max(m,x.cam);const k=Math.max(0,Math.min(9,Math.floor((m+4)/200)));while(k0<k)csec[++k0]=x.t}}
 return{csec,T,E,ev,H,stuck,first,off,sec,at:n=>n==null?null:n+off};
}
const mmss=s=>{const m=Math.floor(s/60);return m+':'+String(Math.floor(s-m*60)).padStart(2,'0')};
function stats(r){
 const o=[],end=r.at(r.ev.first)||r.T[r.T.length-1].t;
 for(let i=0;i<10;i++){if(r.sec[i]==null){o.push(`${i+1}. ${NAMES[i]}: not reached`);continue}
  const a=r.sec[i],b=r.sec[i+1]||end,X=r.T.filter(x=>x.t>=a&&x.t<b);let back=0,still=0,long=0,cur=0,was=null,top=-1e9;
  const far=[];for(const x of X){const c=x.p.find(p=>p.k!=='L')||x.p[0];if(was){const d=Math.hypot(...c.v.map((v,q)=>v-was[q]));if(d<0.12){still++;cur++}else cur=0;long=Math.max(long,cur)}was=c.v;top=Math.max(top,x.front);back=Math.max(back,top-x.front)}
  const us=X.map(x=>x.us).sort((p,q)=>p-q);
  o.push(`${i+1}. ${NAMES[i]}: ${((b-a)/20).toFixed(1)} s, hardly moving ${(still/20).toFixed(1)} s (longest ${(long/20).toFixed(1)} s), furthest back ${back.toFixed(0)} blocks, stragglers up to ${X.length?Math.max(...X.map(x=>x.front-x.back)).toFixed(0):0} blocks behind, server tick median ${(us[us.length>>1]/1000||0).toFixed(1)} ms, 99% ${(us[Math.floor(us.length*.99)]/1000||0).toFixed(1)} ms, worst ${(us[us.length-1]/1000||0).toFixed(1)} ms`)}
 return o;
}
// speed plan: [game time from, to, speed]
function plan(r,cut){
 const a=r.H-20,z=(r.stuck?Math.min(r.stuck+360,r.T[r.T.length-1].t-52):r.at(r.ev.suited)||r.T[r.T.length-1].t)+50;if(!cut)return[[a,z,1]];
 const slow=new Set((process.env.SLOW||'0').split(',').map(Number)),fast=+(process.env.FAST||6),arr=(r.stuck?r.stuck:r.at(r.ev.first)||z)-+(process.env.ARRIVE||160),out=[];
 for(let i=0;i<r.sec.length;i++){const s=i?r.sec[i]:a,e=Math.min(r.sec[i+1]||z,z);if(s>=arr){break}
  out.push([s,Math.min(e,arr),slow.has(i)?1:fast])}
 out.push([arr,z,1]);
 return out.filter(q=>q[1]-q[0]>1).reduce((o,q)=>{const l=o[o.length-1];if(l&&l[2]===q[2])l[1]=q[1];else o.push(q.slice());return o},[]);
}
// show: normal speed where the pieces turn, climb, dodge or queue, fast where they fly straight; as much at normal speed as LEN seconds allow
function show(r){
 const a=r.H-20,z=(r.at(r.ev.suited)||r.T[r.T.length-1].t)+50,arr=(r.at(r.ev.first)||z)-+(process.env.ARRIVE||100),fast=+(process.env.FAST||6),LEN=+(process.env.LEN||110);
 const X=r.T.filter(x=>x.t>=a&&x.t<arr),n=X.length,W=10,turn=new Float64Array(n);
 for(let i=0;i<n;i++){const p=X[Math.max(0,i-W)].p,q=X[Math.min(n-1,i+W)].p,m=X[i].p;let c=0;
  for(let k=0;k<m.length;k++){if(!p[k]||!q[k]||m[k].k||p[k].k||q[k].k)continue;const u=m[k].v.map((v,d)=>v-p[k].v[d]),w=q[k].v.map((v,d)=>v-m[k].v[d]),U=Math.hypot(...u),V=Math.hypot(...w);
   turn[i]+=U<1||V<1?1:Math.acos(Math.max(-1,Math.min(1,u.reduce((o,v,d)=>o+v*w[d],0)/U/V)));c++}
  if(c)turn[i]/=c}
 const at=X.map((x,i)=>{const p=X[Math.max(0,i-W)].p.map(k=>k.v),q=X[Math.min(n-1,i+W)].p.map(k=>k.v);return Math.max(...p.map((v,k)=>q[k]?Math.hypot(...v.map((c,d)=>c-q[k][d])):0))});
 for(let i=0;i<n;i++)if(at[i]<3)turn[i]=0;                                    // hanging in front of a shut door is no obstacle flying
 const sum=[0];for(let i=0;i<n;i++)sum.push(sum[i]+turn[i]);
 // each section gets one stretch at normal speed, as long as the others', where its pieces turn most
 const make=Q=>{const f=new Array(n).fill(true),want=Math.round(Q*20);for(let i=0;i<n&&X[i].t<r.H+70;i++)f[i]=false;
  for(let k=0;k<r.csec.length;k++){let i0=X.findIndex(x=>x.t>=r.csec[k]),i1=r.csec[k+1]?X.findIndex(x=>x.t>=r.csec[k+1]):n;if(i0<0)continue;if(i1<0)i1=n;
   let top=-1,from=i0;for(let i=i0;i+want<=i1;i++)if(sum[i+want]-sum[i]>top+1e-9){top=sum[i+want]-sum[i];from=i}
   for(let i=top<0?i0:from;i<Math.min(i1,(top<0?i1:from+want));i++)f[i]=false}
  const runs=()=>{const o=[];for(let i=0;i<n;i++){const l=o[o.length-1];if(l&&l[2]===f[i])l[1]=i;else o.push([i,i,f[i]])}return o};
  for(const [i,j,q] of runs())if(q&&j-i<13*fast)f.fill(false,i,j+1);          // fast lasts two thirds of a second on the screen or more
  const o=runs().map(([i,j,q])=>[i?X[i].t:a,j===n-1?arr:X[j+1].t,q?fast:1]);const l=o[o.length-1];if(l&&l[2]===1)l[1]=z;else o.push([arr,z,1]);return o};
 let lo=2,hi=60,best=make(2);const len=o=>o.reduce((q,[i,j,v])=>q+(j-i)/20/v,0);
 for(let q=0;q<24;q++){const m=(lo+hi)/2,o=make(m);if(len(o)>LEN)hi=m;else{lo=m;best=o}}
 return best;
}
function label(r,job,t){
 if(!r.by)r.by=new Map(r.T.map(x=>[x.t,x]));let x=null;for(let q=0;q<12&&!x;q++)x=r.by.get(Math.floor(t)-q);
 const fin=r.at(r.ev.suited),best=x?Math.max(0,Math.min(9,Math.floor((x.cam+4)/200))):Math.max(0,r.csec.filter(s=>s<=t).length-1);
 return{time:mmss(Math.max(0,(Math.min(t,fin||t)-r.H)/20)),left:t>=fin&&fin?0:x?Math.max(0,Math.round(2000-x.cam)):2000,
  name:r.stuck&&t>r.stuck+20?'Stuck here: being fixed':fin&&t>=fin?'Suited':r.ev.first&&t>=r.at(r.ev.first)?(job==='A'?'Going on, one at a time':'It opens and closes round the player'):x&&x.w&&x.cam>1808&&r.ev.door&&t<r.at(r.ev.door)?x.cam>1970?'Waiting: the last door is still shut':'Waiting for a moving door':`${best+1} of 10  ${NAMES[best]}`};
}
async function main(){
 const [,,dir,job,out,title,mode]=process.argv,r=read(dir,job,mode==='plainstats');
 if(/stats/.test(mode)){console.log(r.E.join('\n'));console.log(stats(r).join('\n'));console.log('H -> suited',r.ev.suited?((r.at(r.ev.suited)-r.H)/20).toFixed(1)+' s':'never');return}
 const T=out+'_tmp';fs.mkdirSync(T,{recursive:true});fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf',T+'/f.ttf');
 const segs=mode==='show'?show(r):plan(r,mode==='cut'),raw=path.resolve(dir,job+'_'+(process.env.VIEW||'main')+'_raw.mp4'),f0=r.first[process.env.VIEW||'main'];
 if(process.env.EYES){const [p,q]=process.env.EYES.split(',').map(v=>r.H+v*20),o=[];for(const [a,b,sp] of segs.splice(0)){for(const [i,j,e] of [[a,Math.min(b,p),0],[Math.max(a,p),Math.min(b,q),1],[Math.max(a,q),b,0]])if(j-i>1)o.push([i,j,sp,e])}segs.push(...o)}
 const fin=r.at(r.ev.suited),parts=[],lx=r.T.find(x=>x.front>1962),lit=process.env.DARK&&lx?lx.t:null,litEnd=fin||1e9; // the player's room has a roof and few lamps: brighter on the film
 let last=null,dur=0;
 const jobs=segs.map(([a,b,sp,ey],k)=>async()=>{
  const cmd=[],esc=s=>s.replace(/\\/g,'').replace(/'/g,'').replace(/:/g,'\\:').replace(/%/g,'');const stepT=Math.max(2,Math.round(2*sp));let state=null;
  for(let t=a;t<b;t+=stepT){const l=label(r,job,t),s1=l.name,s2=`${l.left} blocks left     ${l.time}`;const at=((t-a)/20/sp).toFixed(3);if(state!==s1+s2){cmd.push(`${at} drawtext@a reinit 'text=${esc(s1)}', drawtext@b reinit 'text=${esc(s2)}';`);state=s1+s2}}
  fs.writeFileSync(`${T}/c${k}.txt`,cmd.join('\n'));
  const d=(id,x,y,s,txt)=>`drawtext@${id}=fontfile=f.ttf:fontsize=${s}:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=14:x=${x}:y=${y}:text='${esc(txt)}'`;
  const vf=[`setpts=(PTS-STARTPTS)/${sp}`,'fps=60','scale=out_color_matrix=bt709',...(lit!=null&&lit<b?[`eq=gamma=1.8:contrast=1.35:brightness=0.06:saturation=1.3:enable='between(t,${Math.max(0,(lit-a)/20/sp).toFixed(3)},${((litEnd-a)/20/sp).toFixed(3)})'`]:[]),`sendcmd=f=c${k}.txt`,d('t',30,28,34,title),d('a',30,96,44,' '),d('b',30,176,44,' '),...(sp>1?[d('s','w-tw-30',28,44,sp+' x speed')]:mode!=='uncut'?[d('s','w-tw-30',28,34,'normal speed')]:[])].join(',');
  const from=(a*3-(ey?r.first.eyes:f0))/60,len=(b-a)*3/60;dur+=len/sp;
  await run(['-ss',Math.max(0,from).toFixed(4),'-t',len.toFixed(4),'-i',ey?path.resolve(dir,job+'_eyes_raw.mp4'):raw,'-vf',vf,'-an','-c:v','h264_nvenc','-preset','p6','-rc','vbr','-cq',process.env.CQ||'24','-b:v','0','-maxrate',process.env.MAX||'9M','-bufsize','18M','-pix_fmt','yuv420p','-video_track_timescale','60000',`p${k}.mp4`],T);
 });
 for(let i=0;i<jobs.length;i+=2)await Promise.all(jobs.slice(i,i+2).map(f=>f()));
 fs.writeFileSync(T+'/l.txt',segs.map((s,k)=>`file 'p${k}.mp4'`).concat((process.env.TAIL||'').split(';').filter(Boolean).map(f=>`file '${path.resolve(f).replace(/\\/g,'/')}'`)).join('\n'));
 await run(['-f','concat','-safe','0','-i','l.txt','-c','copy','-movflags','+faststart',path.resolve(out+'.mp4')],T);
 await run(['-i',path.resolve(out+'.mp4'),'-vf',`fps=${(20/dur).toFixed(5)},scale=640:-2,tile=4x5:padding=4`,'-frames:v','1','-q:v','3',path.resolve(out+'_sheet.jpg')]);
 fs.rmSync(T,{recursive:true,force:true});console.log(out,(fs.statSync(out+'.mp4').size/1e6).toFixed(1)+' MB',dur.toFixed(1)+' s',JSON.stringify(segs.map(s=>[(s[0]-r.H)/20,(s[1]-r.H)/20,s[2]])));
}
module.exports={read,stats,plan,show,label,NAMES,mmss,run};
if(require.main===module)main().catch(e=>{console.error(e.message);process.exit(1)});
