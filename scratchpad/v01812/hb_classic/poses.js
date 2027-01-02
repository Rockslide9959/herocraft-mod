// Poses: V1's own clips out of the game's animation file, put on the new body by bone name, plus the small changes the wider body needs
// landing: neck, waist, chest, then the front leg's thigh, shin, thigh turn and tilt, on top of V1's clip
const E=[30,16,4,-30,30,45,0];
const fs=require('fs'),path=require('path'),M=require('./model.js');
const A=JSON.parse(fs.readFileSync(path.join(__dirname,'v1_clips.json'))).animations;// V1's clips as they were up to 0.18.11: what export_clips.js starts from
const LEG=26.2/18;// this body's legs next to V1's: the ups and downs of the clips grow by as much
const S=x=>x,EZ={linear:x=>x,easeinquad:x=>x*x,easeoutcubic:x=>1-(1-x)**3,easeinoutsine:x=>.5-.5*Math.cos(Math.PI*x),easeincubic:x=>x*x*x,easeoutquad:x=>1-(1-x)**2,easeoutback:x=>1+2.70158*(x-1)**3+1.70158*(x-1)**2};
const vec=v=>Array.isArray(v)?v:v.vector||v.post?.vector||v.post;
function track(tr,t){if(Array.isArray(tr))return tr;const k=Object.keys(tr).map(Number).map((n,i)=>[n,Object.values(tr)[i]]).sort((a,b)=>a[0]-b[0]);if(t<=k[0][0])return vec(k[0][1]);for(let i=1;i<k.length;i++)if(t<=k[i][0]){const u=(t-k[i-1][0])/(k[i][0]-k[i-1][0]),e=(EZ[k[i][1].easing]||S)(u),a=vec(k[i-1][1]),b=vec(k[i][1]);return a.map((v,j)=>v+(b[j]-v)*e)}return vec(k[k.length-1][1])}
// bedrock turns -> this space: x and y change sign
function clip(name,t){const c=A['animation.hulkbuster_body.'+name],p={};for(const n in c.bones){const b=c.bones[n],o={};if(b.rotation){const r=track(b.rotation,t);o.r=[-r[0],-r[1],r[2]]}if(b.position){const q=track(b.position,t);o.p=[-q[0]*LEG,q[1]*LEG,q[2]*LEG]}p[n]=o}return p}
const mix=(a,b,k)=>{const o={};for(const n of new Set([...Object.keys(a),...Object.keys(b)])){const x=a[n]||{},y=b[n]||{},f=c=>[0,1,2].map(i=>(x[c]?.[i]||0)*(1-k)+(y[c]?.[i]||0)*k);o[n]={r:f('r'),p:f('p')}}return o};
// add: turns on top, by bone ("arm" = both, mirrored). The pod rides with its arm a third of the way
function add(p,o,pod=.35){p=JSON.parse(JSON.stringify(p));for(const n in o){const v=o[n],both=!M.BONES[n];for(const [b,s] of both?[[n+'_r',1],[n+'_l',-1]]:[[n,1]]){const r=(p[b]=p[b]||{}).r||[0,0,0];p[b].r=[r[0]+v[0],r[1]+s*v[1],r[2]+s*v[2]]}}
 for(const q of ['r','l']){const a=p['arm_'+q]?.r||[0,0,0],d=p['pod_'+q]?.r||[0,0,0];p['pod_'+q]={r:[d[0]+a[0]*pod,d[1]+a[1]*pod*.5,d[2]+a[2]*pod*.6]}}return p}
// stand on the ground: move him up or down until the lowest point of his feet is at 0
function ground(p,to=0){const bn=require('./render.js').bonesAt(p);let lo=1e9;for(const b of M.B){if(!/foot|shin|hand/.test(b.bone))continue;const T=bn[b.bone],c=M.ap(T.R,b.c),R=M.mul(T.R,b.R);lo=Math.min(lo,c[1]+T.t[1]-[0,1,2].reduce((a,k)=>a+Math.abs(R[1][k])*b.h[k],0))}p=JSON.parse(JSON.stringify(p));const r=(p.root=p.root||{}).p||[0,0,0];p.root.p=[r[0],r[1]-lo+to,r[2]];return p}
module.exports={clip,mix,add,ground,A,LEG};
// lowest point of some bones
function low(p,re){const bn=require('./render.js').bonesAt(p);let lo=1e9;for(const b of M.B){if(!re.test(b.bone))continue;const T=bn[b.bone],c=M.ap(T.R,b.c),R=M.mul(T.R,b.R);lo=Math.min(lo,c[1]+T.t[1]-[0,1,2].reduce((a,k)=>a+Math.abs(R[1][k])*b.h[k],0))}return lo}
// both soles on the floor: the longer leg bends its knee until they are level
function level(p){p=JSON.parse(JSON.stringify(p));const a=low(p,/^foot_r/),b=low(p,/^foot_l/),q=a<b?'r':'l',want=Math.max(a,b),th=p['thigh_'+q].r[0],sh=p['shin_'+q].r[0],ft=p['foot_'+q].r[0];let lo=0,hi=45;for(let i=0;i<16;i++){const k=(lo+hi)/2;p['thigh_'+q].r[0]=th+k;p['shin_'+q].r[0]=sh-2*k;p['foot_'+q].r[0]=ft+k;low(p,new RegExp('^foot_'+q))<want?lo=k:hi=k}return ground(p)}
// ---- the poses shown
const feet=p=>{for(const q of ['r','l']){const a=p['thigh_'+q]?.r||[0,0,0],b=p['shin_'+q]?.r||[0,0,0];p['foot_'+q]={r:[-(a[0]+b[0])-(p.root?.r?.[0]||0)-(p.hips?.r?.[0]||0),0,-a[2]]}}return p};
const LR=(o,m)=>{const p={};for(const n in o)p[n]={r:o[n]};for(const n in m){p[n+'_r']={r:m[n][0]};const l=m[n][1]||[m[n][0][0],-m[n][0][1],-m[n][0][2]];p[n+'_l']={r:l}}return p};
// like the comic: leaning forward, arms out and bent, feet apart
const HERO=feet(LR({waist:[-5,0,0],chest:[-7,0,0],neck:[10,0,0]},{arm:[[8,0,9]],forearm:[[20,0,-7]],hand:[[6,0,0]],thigh:[[10,-6,6],[-2,6,-6]],shin:[[-14,0,0],[-6,0,0]]}));
const WIND=feet(LR({hips:[0,-8,0],waist:[-3,-10,0],chest:[-4,-20,0],neck:[6,34,0]},{arm:[[-30,0,26],[62,-14,-8]],forearm:[[90,0,-6],[70,0,0]],thigh:[[-16,0,6],[24,0,-5]],shin:[[-16,0,0],[-30,0,0]]}));
const HIT=feet(LR({hips:[0,12,0],waist:[-9,12,0],chest:[-10,20,0],neck:[16,-40,0]},{arm:[[104,6,0],[-24,0,-18]],forearm:[[4,0,0],[84,0,0]],hand:[[0,0,0]],thigh:[[-30,0,6],[36,0,-5]],shin:[[-16,0,0],[-44,0,0]]}));
const BLOCK=feet(LR({waist:[-5,0,0],chest:[-8,0,0],neck:[10,0,0]},{arm:[[62,20,4],[58,-20,-4]],forearm:[[84,0,-4],[88,0,4]],thigh:[[-14,0,7],[26,0,-6]],shin:[[-20,0,0],[-36,0,0]]}));
const FLY=LR({root:[-64,0,0],waist:[4,0,0],chest:[6,0,0],neck:[34,0,0]},{arm:[[-14,0,20]],forearm:[[14,0,-6]],thigh:[[-4,0,4],[6,0,-4]],shin:[[-10,0,0],[-18,0,0]],foot:[[-34,0,0]]});
const stand=(t=0)=>{const b=Math.sin(t*2.1);return level(add(HERO,{chest:[b*.8,0,0],neck:[-b*.6,0,0],arm:[b*1.2,0,b*1]}))};
const walk=t=>ground(add(clip('walk',t%1.6),{waist:[-3,0,0],chest:[-4,0,0],neck:[6,0,0],arm:[0,0,6],forearm:[10,0,-5]}));
const fly=()=>{const p=add(FLY,{},.15);p.root.p=[0,12,6];return p};
// V1's landing; the longer arm is drawn in until the fist rests on the floor, and he looks up
const landE=(E,t=.3)=>{let p=add(clip('superhero_land',t),{neck:[+E[0],0,0],waist:[+E[1],0,0],chest:[+E[2],0,0],arm_l:[0,0,-6],thigh_l:[+E[3],+E[5],+E[6]],shin_l:[+E[4],0,0]},.2);const q=low(p,/^(foot|shin)/);p.root.p[1]-=q;{const s=p.shin_r.r[0];let lo=0,hi=-s;for(let i=0;i<14;i++){const k=(lo+hi)/2;p.shin_r.r[0]=s+k;low(p,/^(foot|shin)_r/)>0?lo=k:hi=k}}{const f=p.foot_r.r[0];for(let k=0;k<=80&&low(p,/^foot_r/)>.05;k++)p.foot_r.r[0]=f-k}const a=p.arm_r.r[0],f=p.forearm_r.r[0],h=p.hand_r?.r?.[0]||0;let lo=0,hi=80;for(let i=0;i<16;i++){const k=(lo+hi)/2;p.arm_r.r[0]=a-k;p.forearm_r.r[0]=f+2*k;p.hand_r={r:[h-k,0,0]};low(p,/^(hand|forearm)_r/)<0?lo=k:hi=k}return p};
const K3=(t,...k)=>{if(t<=k[0][0])return k[0][1];for(let i=1;i<k.length;i++)if(t<=k[i][0])return mix(k[i-1][1],k[i][1],(x=>x*x*(3-2*x))((t-k[i-1][0])/(k[i][0]-k[i-1][0])));return k[k.length-1][1]};
// wind up, drive the right fist out, hold, come back
const punch=t=>level(add(K3(t,[0,HERO],[.45,WIND],[.55,WIND],[.7,HIT],[1.05,HIT],[1.6,HERO]),{}));
const land=()=>landE(E);
module.exports={...module.exports,landE,stand,walk,punch,fly,land,block:()=>level(add(BLOCK,{})),low,HERO};
