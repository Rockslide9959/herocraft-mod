// V1's 37 clips fitted to the classic body -> animations/ironman/hulkbuster_body.animation.json.   node export_clips.js [clip,clip,...: only report]
// Same names, lengths, loops and timing. What changes: ups and downs grow with the longer legs, the pods ride with the arms, feet / knees / fists end at V1's own height over the floor,
// arms keep clear of the wider chest, dome and legs. Standing and walking use the approved stance.
require('os').setPriority(10);const fs=require('fs'),path=require('path'),R=require('./render.js'),P=require('./poses.js'),M=R.M,{ap,mul}=M,cp=require('child_process');
const OUT=path.join(__dirname,'../../../src/main/resources/assets/projecthero/animations/ironman/hulkbuster_body.animation.json'),K=.9,STEP=.05,only=process.argv[2]&&process.argv[2].split(',');
// ---- V1's own boxes, to know how high its lowest point was
const V1=JSON.parse(fs.readFileSync(path.join(__dirname,'v1_bones.json')));
const nfk={};function v1low(p,re){const W={};const get=n=>{if(W[n])return W[n];const b=V1[n],q=p[n]||{},r=M.rot(...(q.r||[0,0,0])),o=(q.p||[0,0,0]).map(v=>v/P.LEG),l={R:r,t:b.pivot.map((v,i)=>v+o[i]-R.dot(r[i],b.pivot))};if(!b.parent)return W[n]=l;const a=get(b.parent);return W[n]={R:mul(a.R,l.R),t:ap(a.R,l.t).map((v,i)=>v+a.t[i])}};let lo=1e9;for(const n in V1){if(!re.test(n)||!V1[n].box)continue;const T=get(n),[a,b]=V1[n].box;for(let k=0;k<8;k++)lo=Math.min(lo,ap(T.R,[k&1?a[0]:b[0],k&2?a[1]:b[1],k&4?a[2]:b[2]])[1]+T.t[1])}return lo}
const placed=(p,re)=>{const bn=R.bonesAt(p);return M.B.filter(b=>re.test(b.bone)).map(b=>{const T=bn[b.bone];return{b,c:ap(T.R,b.c).map((v,i)=>v+T.t[i]),R:mul(T.R,b.R)}})};
// how deep this side's forearm and fist go into the rest of him, in units
function deep(p,q){const arm=placed(p,new RegExp('^(forearm|hand)_'+q)),body=placed(p,new RegExp('^(chest|waist|hips|head|thigh|shin|(forearm|hand)_'+(q=='r'?'l':'r')+')'));let d=0,who='';for(const a of arm)for(const z of body){if(Math.hypot(...a.c.map((v,i)=>v-z.c[i]))>a.b.rad+z.b.rad)continue;for(let i=0;i<27;i++){const l=[i%3-1,(i/3|0)%3-1,(i/9|0)-1].map((v,j)=>v*a.b.h[j]*.97),w=ap(a.R,l).map((v,j)=>v+a.c[j]-z.c[j]),m=Math.min(...[0,1,2].map(j=>z.b.h[j]-Math.abs(w[0]*z.R[0][j]+w[1]*z.R[1][j]+w[2]*z.R[2][j])));if(m>d){d=m;who=z.b.bone}}}return[d,who]}
const add3=(p,b,r)=>{const o=(p[b]=p[b]||{}).r||[0,0,0];p[b].r=o.map((v,i)=>v+r[i])},copy=p=>JSON.parse(JSON.stringify(p));
const AIR=/^(jet_hover|jump|thruster_rise|thruster_dive)$/;// not standing on anything
function fit(name,t,o){let p=P.clip(name,t);const raw=copy(p);if(name=='idle')return P.stand(t*2*Math.PI/3/2.1);
 if(name=='walk')p=P.add(p,{waist:[-3,0,0],chest:[-4,0,0],neck:[6,0,0],arm:[0,0,6],forearm:[10,0,-5]});else if(/^(run|limp_[rl])$/.test(name))p=P.add(p,{arm:[0,0,5],forearm:[6,0,-4]});else p=P.add(p,{});
 // arms out of the way
 for(const [q,s] of [['r',1],['l',-1]]){const a=o.out[q](t);if(a)for(const [b,v] of o.way[q])add3(p,b+q,[v[0]*a,s*v[1]*a,s*v[2]*a])}
 if(!AIR.test(name)){
  const want=v1low(raw,/^(foot|shin)/)*P.LEG;let low=P.low(p,/^(foot|shin)/);(p.root=p.root||{}).p=(p.root.p||[0,0,0]).slice();p.root.p[1]+=Math.max(0,want<.9?Math.max(want,0):want)-low;
  // the second foot: where V1 had both on the floor, both are on the floor
  const fr=v1low(raw,/^(foot|shin)_r/),fl=v1low(raw,/^(foot|shin)_l/);for(const [q,v] of [['r',fr],['l',fl]]){const mine=P.low(p,new RegExp('^(foot|shin)_'+q));const goal=Math.max(0,v*P.LEG);if(Math.abs(mine-goal)<.15)continue;const re=new RegExp('^(foot|shin)_'+q),th=p['thigh_'+q].r[0],sh=p['shin_'+q].r[0],ft=(p['foot_'+q]=p['foot_'+q]||{r:[0,0,0]}).r[0];let best=[1e9,0];for(let k=-26;k<=26;k+=.5){p['thigh_'+q].r[0]=th+k;p['shin_'+q].r[0]=Math.min(0,sh-2*k);p['foot_'+q].r[0]=ft+k;const e=Math.abs(P.low(p,re)-goal)+.012*Math.abs(k);if(e<best[0])best=[e,k]}const k=best[1];p['thigh_'+q].r[0]=th+k;p['shin_'+q].r[0]=Math.min(0,sh-2*k);p['foot_'+q].r[0]=ft+k}
  // fists: no deeper than V1's, by bending the elbow
  for(const q of ['r','l']){const re=new RegExp('^(hand|forearm)_'+q),goal=Math.max(0,v1low(raw,new RegExp('^hand_'+q))*P.LEG),mine=P.low(p,re);if(mine>=Math.min(goal,0)-.05)continue;const a=p['arm_'+q].r[0],f=p['forearm_'+q].r[0],h=(p['hand_'+q]=p['hand_'+q]||{r:[0,0,0]}).r[0];let lo=0,hi=80;for(let i=0;i<14;i++){const k=(lo+hi)/2;p['arm_'+q].r[0]=a-k;p['forearm_'+q].r[0]=f+2*k;p['hand_'+q].r[0]=h-k;P.low(p,re)<0?lo=k:hi=k}}}
 return p}
const BONES=['root','hips','waist','chest','neck','shoulder_r','shoulder_l','arm_r','arm_l','pod_r','pod_l','forearm_r','forearm_l','hand_r','hand_l','thigh_r','thigh_l','shin_r','shin_l','foot_r','foot_l','backpack'];
const r2=v=>Math.round(v*100)/100||0,out={},rep=[];let keys=0;
for(const k in P.A){const name=k.split('.').pop(),T=P.A[k].animation_length,loop=P.A[k].loop,N=Math.round(T/STEP);if(only&&!only.includes(name))continue;
 // how far out each arm has to go at each moment: searched, then spread over its neighbours so nothing jerks
 const WAYS=[[['arm_',[0,0,1]]],[['arm_',[0,1,0]]],[['arm_',[0,-1,0]]],[['arm_',[1,0,0]]],[['arm_',[-1,0,0]]],[['forearm_',[0,0,1]]],[['arm_',[0,0,1]],['forearm_',[0,0,-1]]],[['forearm_',[-1,0,0]]],[['arm_',[0,.7,.7]],['forearm_',[-1,0,0]]]],way={r:WAYS[0],l:WAYS[0]},MAXA=32;
 if(name!='idle')for(const q of ['r','l']){let best=1e9;for(const w of WAYS){way[q]=w;let sum=0;for(let i=0;i<=8&&sum<best;i++){const t=i/8*T;let a=0;for(;a<=MAXA;a+=8){const x=a,d=deep(fit(name,t,{way,out:{r:()=>0,l:()=>0,[q]:()=>x}}),q);if(d[0]<1.05||(/forearm|hand/.test(d[1])&&d[0]<2.2))break}sum+=a>MAXA?200:a}if(sum<best){best=sum;way['b'+q]=w}}way[q]=way['b'+q]}
 const need={r:[],l:[]},bare={r:()=>0,l:()=>0};for(let i=0;i<=N;i++)for(const q of ['r','l']){let a=0;if(name!='idle'){for(;a<=MAXA;a+=4){const x=a,p=fit(name,i/N*T,{way,out:{...bare,[q]:()=>x}});const d=deep(p,q);if(d[0]<1.05||/forearm|hand/.test(d[1]))break}a=Math.min(a,MAXA)}need[q].push(a)}
 const sm={};for(const q of ['r','l']){const n=need[q],W=5,at=i=>loop===true?n[((i%N)+N)%N]:n[Math.max(0,Math.min(N,i))],mx=i=>{let m=0;for(let j=-2;j<=2;j++)m=Math.max(m,at(i+j));return m},s=n.map((_,i)=>{let a=0,w=0;for(let j=-W;j<=W;j++){const g=Math.cos(j/(W+1)*Math.PI/2)**2;a+=mx(i+j)*g;w+=g}return a/w});sm[q]=t=>{const x=t/T*N,i=Math.min(N-1,Math.floor(x));return N?s[i]+(s[i+1]-s[i])*(x-i):0}}
 const S=[];for(let i=0;i<=N;i++)S.push(fit(name,i/N*T,{way,out:sm}));if(loop===true)S[N]=copy(S[0]);
 const bones={},tr=(i,b,c)=>{const v=S[i][b]?.[c]||[0,0,0];return c=='r'?[-v[0],-v[1],v[2]]:[-v[0]*K,v[1]*K,v[2]*K]};
 for(const b of BONES)for(const [c,n,tol] of [['r','rotation',.35],['p','position',.05]]){if(c=='p'&&!S.some(p=>p[b]?.p?.some(v=>Math.abs(v)>1e-3)))continue;if(c=='r'&&!S.some(p=>p[b]?.r?.some(v=>Math.abs(v)>1e-3))&&!/^(arm|forearm|thigh|shin|foot|pod)/.test(b))continue;
  // turns may run past 180 degrees from one sample to the next only if the clip itself did: keep them continuous
  const v=S.map((_,i)=>tr(i,b,c)),ks=[0];let i=0;while(i<N){let j=i+1;for(let e=i+2;e<=N;e++){let ok=1;for(let q=i+1;q<e&&ok;q++){const u=(q-i)/(e-i);for(let x=0;x<3;x++)if(Math.abs(v[i][x]+(v[e][x]-v[i][x])*u-v[q][x])>tol)ok=0}if(!ok)break;j=e}ks.push(j);i=j}
  if(ks.length==2&&v[0].every((x,q)=>Math.abs(x-v[N][q])<tol/2))ks.pop();const o={};for(const q of ks)o[(q/N*T).toFixed(4)]=v[q].map(r2);keys+=ks.length;(bones[b]=bones[b]||{})[n]=o}
 const a={animation_length:T};if(loop!==undefined)a.loop=loop;a.bones=bones;out[k]=a;
 let sink=0,dp=0,who='';for(let i=0;i<=N;i++){sink=Math.min(sink,P.low(S[i],/foot|hand|shin|forearm/));for(const q of ['r','l']){const d=deep(S[i],q);if(d[0]>dp){dp=d[0];who=q+' in '+d[1]}}}rep.push([name,(-sink*K).toFixed(1),(dp*K).toFixed(1)+' '+who,Math.max(...need.r)+'/'+Math.max(...need.l)])}
for(const r of rep)console.log(r[0].padEnd(20),'sinks',r[1],'| arm',r[2].padEnd(16),'| out',r[3]);
if(!only){const txt=JSON.stringify({format_version:'1.8.0',animations:out},null,1).replace(/\[\s*(-?[\d.]+),\s*(-?[\d.]+),\s*(-?[\d.]+)\s*\]/g,'[$1, $2, $3]');fs.writeFileSync(OUT,txt+'\n');console.log('keys',keys,'KB',txt.length>>10)}
module.exports={out};
