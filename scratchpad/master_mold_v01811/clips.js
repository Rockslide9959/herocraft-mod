// Master Mold's clips. Poses are keyed by hand, legs are solved from where the feet stand, loose parts (heads, claws, cables)
// trail behind on springs, and everything is sampled once a tick. Angles as in a geo file: +x bows / swings a limb back,
// +y turns to his right, z tips to his left. The tick numbers mirror MasterMoldEntity.
const fs=require('fs'),path=require('path');
const HIP=50,KNEE=29.4,ANK=8.4,L1=HIP-KNEE,L2=KNEE-ANK,D=57.29578;
const ease=(t,k)=>k=='in'?t*t*t:k=='slam'?t*t*t*t:k=='out'?1-Math.pow(1-t,3):k=='lin'?t:t*t*t*(t*(t*6-15)+10);
const Z=[0,0,0],v3=v=>typeof v=='number'?[v,0,0]:v;
/** keys: [tick, {channel: value}, ease into it]; a key keeps everything the one before had ('*':0 = back to rest first). */
function track(keys){let prev={};const K=keys.map(([t,o,e])=>{const n=o['*']===0?{}:{...prev};for(const k in o)if(k!='*')n[k]=v3(o[k]);prev=n;return[t,n,e]});return t=>{let i=0;while(i<K.length-1&&K[i+1][0]<=t)i++;const[a,A]=K[i],nx=K[i+1];if(!nx)return A;const[b,B,e]=nx,f=ease((t-a)/(b-a),e),o={};for(const k of new Set([...Object.keys(A),...Object.keys(B)])){const d=k.endsWith('.s')?[1,1,1]:Z,p=A[k]||d,q=B[k]||d;o[k]=p.map((v,j)=>v+(q[j]-v)*f)}return o}}
/** Feet stay where the pose says: rf / lf = [forward, up, toe pitch], hips.p = [side, up, back]. */
function legs(o){const h=o['hips.p']||Z;for(const n of['r','l']){const f=o[n+'f']||Z;delete o[n+'f'];const dz=-f[0]-h[2],dy=(ANK+f[1])-(HIP+h[1]),d=Math.min(L1+L2-.02,Math.hypot(dz,dy)),phi=Math.atan2(dz,-dy),a=Math.acos((L1*L1+d*d-L2*L2)/(2*L1*d)),b=Math.acos((L2*L2+d*d-L1*L1)/(2*L2*d));const side=Math.atan2(h[0],-dy)*D;o[n+'_leg']=[(phi-a)*D,0,side];o[n+'_shin']=[(a+b)*D,0,0];o[n+'_foot']=[-(phi+b)*D+(f[2]||0),0,-side]}return o}
// springs: [bone, what it follows, how much, stiffness, damping, how hard the body's jolts throw it]
const SPR=[['heap_r','chest',0,.10,.34,.55],['heap_l','chest',0,.12,.36,.5],['heap_t','chest',0,.075,.28,.8],['cab_r','torso',-.4,.09,.24,1],['cab_l','torso',-.4,.08,.22,1],['l_drape','chest',-.6,.10,.26,1],
 ['c1_hand',0,0,.16,.36,.5],['c2_hand',0,0,.14,.34,.5],['c3_fore','chest',-.2,.10,.24,.7],['c3_hand',0,0,.12,.24,.6],['l_hand',0,0,.15,.34,.5],['l_wires','l_arm',-.5,.09,.2,.9],['b2_guts','torso',-.8,.07,.18,1.2]];
function sample(fn,len,loop){const pre=loop?len*3:0,out=[],st={},SUB=4;let last=null,lv={};const get=t=>legs({...fn(loop?((t%len)+len)%len:Math.max(0,Math.min(len,t)))});
 const body=o=>['chest','torso'].reduce((a,k)=>a.map((v,i)=>v+((o[k]||Z)[i])),[(o['hips.p']||Z)[1]*1.6,0,(o['hips.p']||Z)[0]*1.6]);
 for(let t=-pre;t<=len+1e-6;t+=1/SUB){const o=get(t),b=body(o),v=last?b.map((x,i)=>(x-last[i])*SUB):[0,0,0],ac=lv.v?v.map((x,i)=>(x-lv.v[i])*SUB):[0,0,0];last=b;lv.v=v;
  for(const[n,f,am,k,c,j]of SPR){const s=st[n]=st[n]||{x:null,v:[0,0,0]},base=o[n]||Z,fl=f&&o[f]||Z,tg=base.map((x,i)=>x+fl[i]*am);if(!s.x)s.x=[...tg];for(let i=0;i<3;i++){s.v[i]+=(k*(tg[i]-s.x[i])-c*s.v[i]-j*Math.max(-6,Math.min(6,ac[i]))*.55)/SUB;s.x[i]+=s.v[i]/SUB}o[n]=[...s.x]}
  if(t>-1e-6&&Math.abs(t-Math.round(t))<1e-6)out.push(o)}
 if(loop)out[out.length-1]=out[0];return out}
const CLIPS={},EXTRA={};
function clip(name,len,loop,keys,add){const f=typeof keys=='function'?keys:track(keys);CLIPS[name]={len,loop,s:sample(t=>{const o=f(t);return add?add({...o},t):o},len,loop===true)}}
const plus=(o,k,v)=>{const a=o[k]||Z;o[k]=a.map((x,i)=>x+v[i])};
// how he stands when nothing happens: a little sunk and bent, the claw arms forward (every clip starts and ends here)
const REST={'hips.p':[0,-1.6,0],rf:[3,0],lf:[-3,0],torso:[4,0,0],chest:[4,0,0],neck:[-7,0,0],r_arm:[-8,0,2],l_arm:[-4,0,0],c1:[-6,0,0],c2:[-9,0,0],l_fore:[-6,0,0],c1_fa:[4,0,0],c2_fb:[4,0,0]};
const S=Math.sin,TAU=Math.PI*2;
clip('idle',160,true,()=>({...REST}),(o,t)=>{const a=t/160*TAU,br=S(a*3),sw=S(a);
 o['hips.p']=[sw*1.3,-1.9-br*.5,0];plus(o,'torso',[br*.8,sw*1.6,-sw*1.2]);plus(o,'chest',[br*1.5,S(a+.6)*3,-sw*.8]);plus(o,'neck',[-br*1.4,-S(a+.6)*2,0]);
 plus(o,'r_arm',[S(a*3-.7)*2,0,-1.4+S(a*2)*1.4]);plus(o,'l_arm',[S(a*3-1)*2.4,0,1.5+S(a*2+1)*1.6]);plus(o,'l_fore',[S(a*3-1.7)*3.4,0,0]);
 plus(o,'c1',[S(a*2+1)*4,0,S(a+2)*2.4]);plus(o,'c2',[S(a*2+3.4)*4,0,-S(a+.4)*2.4]);plus(o,'a3_arm',[S(a*4)*6,S(a*3+1)*7,0]);
 const tw=(p,w)=>Math.pow(Math.max(0,S(a*w+p)),6);for(const[n,p]of[['c1',0],['c2',2.2],['c3',4]]){plus(o,n+'_fa',[tw(p,3)*24+S(a*2+p)*3,0,0]);plus(o,n+'_fb',[tw(p-.35,3)*22-S(a*2+p)*3,0,0])}
 plus(o,'l_fa',[S(a*4)*5+tw(1,2)*16,0,0]);plus(o,'l_fb',[S(a*4+1.3)*5+tw(.6,2)*18,0,0]);return o});
// one step a second and a bit: 24 ticks a foot. The right foot lands at 0, the left at 24.
const STRIDE=13.8,WL=48;
clip('walk',WL,true,()=>({...REST}),(o,t)=>{const foot=q=>{q=((q%1)+1)%1;if(q<.62){const k=q/.62;return[STRIDE*(1-2*k),0,k<.1?-(1-k/.1)*9:0]}const k=(q-.62)/.38,e=k*k*(3-2*k);return[STRIDE*(-1+2*e),Math.pow(S(Math.PI*k),.85)*10,k<.45?S(k/.45*Math.PI)*24:-S((k-.45)/.55*Math.PI)*12-(k>.9?(k-.9)/.1*9:0)]};
 const p=t/WL;o.rf=foot(p);o.lf=foot(p+.5);const st=((p*2)%1+1)%1,dip=Math.exp(-st*7)*S(Math.min(1,st*9)*Math.PI/2),a=p*TAU;
 o['hips.p']=[-S(a+.35)*2.6,-4.4+Math.sin((st-.18)*TAU)*1.1-dip*1.7,0];o.torso=[7+dip*3,S(a+1.2)*-4,S(a+.35)*2.2];o.chest=[5+dip*4,Math.cos(a)*9,S(a+.1)*2];o.neck=[-11-dip*4,-Math.cos(a)*6,0];
 o.r_arm=[-6+Math.cos(a-.35)*17,0,1];o.l_arm=[-6-Math.cos(a-.35)*20,0,0];o.c1=[-8+Math.cos(a-.9)*9,0,0];o.c2=[-12+Math.cos(a-1.1)*9,0,0];o.l_fore=[-13-Math.cos(a-1)*11,0,0];o.a3_arm=[Math.cos(a-1.2)*9,0,0];
 for(const n of['c1','c2','l'])o[n+'_fa']=[6+Math.cos(a-1.6)*7,0,0],o[n+'_fb']=[4+Math.cos(a-2)*7,0,0];return o});
// falling out of the sky, and the landing
clip('fall',40,true,()=>({...REST,'hips.p':[0,0,0],rf:[6,5,16],lf:[-9,8,30],torso:[-6,0,0],chest:[-10,0,0],neck:[26,0,0],r_arm:[-16,0,34],l_arm:[-24,0,-46],l_fore:[-34,0,0],c1:[-14,0,16],c2:[-20,0,-6],a3_arm:[-30,0,24]}),(o,t)=>{const a=t/40*TAU;plus(o,'r_arm',[S(a*2)*4,0,S(a)*4]);plus(o,'l_arm',[S(a*2+1)*4,0,-S(a+1)*5]);plus(o,'chest',[S(a*3)*1.2,S(a)*2,0]);for(const n of['c1','c2','l','c3'])o[n+'_fa']=[-14+S(a*3)*5,0,0],o[n+'_fb']=[-10+S(a*3+1)*5,0,0];return o});
clip('land',30,false,[[0,{...REST,'hips.p':[0,-3,0],rf:[6,0],lf:[-7,0],r_arm:[-16,0,30],l_arm:[-20,0,-40],neck:[20,0,0]}],[4,{'hips.p':[0,-15,2],rf:[9,0],lf:[-9,0],torso:[20,0,0],chest:[24,0,0],neck:[-16,0,0],r_arm:[-44,0,14],l_arm:[-50,0,-14],l_fore:[-26,0,0],c1:[10,0,0],c2:[4,0,0]},'out'],[9,{'hips.p':[0,-13.5,2],torso:[17,0,0],chest:[20,0,0]}],[30,{'*':0,...REST}]]);
// STOMP: 34 ticks, the foot hits at 20
clip('stomp',34,false,[[0,REST],[5,{'hips.p':[2.6,-4,0],torso:[8,0,3],chest:[6,-8,2],rf:[1,1.5,10]}],
 [13,{'hips.p':[4.6,1.2,2],rf:[15,31,-10],lf:[-3,0],torso:[-7,0,6],chest:[-9,-14,4],neck:[2,8,0],r_arm:[26,0,10],l_arm:[-62,0,-20],l_fore:[-34,0,0],c1:[8,0,6],c2:[14,0,0]},'out'],[16,{'hips.p':[4.6,2,2],rf:[16,34,-14],chest:[-12,-15,4]}],
 [20,{'hips.p':[-1,-9.5,-3],rf:[11,0,0],lf:[-6,0,8],torso:[17,0,-2],chest:[20,8,-2],neck:[-14,-4,0],r_arm:[-34,0,8],l_arm:[14,0,-16],l_fore:[-6,0,0],c1:[-12,0,0],c2:[-16,0,0]},'slam'],
 [22,{'hips.p':[-1,-11.5,-3],torso:[20,0,-2],chest:[25,9,-2]},'out'],[26,{'hips.p':[-1,-9.8,-2.6],torso:[17,0,-1],chest:[19,7,-1]}],[34,{'*':0,...REST}]]);
// SWEEP: 30 ticks, the two claw arms rake across low at 16
const open=n=>({c1_fa:[-n,0,0],c1_fb:[-n*.7,0,0],c2_fa:[-n,0,0],c2_fb:[-n*.7,0,0]});
clip('sweep',30,false,[[0,REST],[4,{'hips.p':[1,-3.5,0],torso:[6,-6,0],chest:[6,-8,0]}],
 [11,{'hips.p':[-3,-5.5,1],rf:[-7,0,6],lf:[9,0],torso:[6,22,-3],chest:[2,42,-4],neck:[-6,-44,0],r_arm:[-34,58,50],c1:[-18,0,10],c2:[-24,0,-4],l_arm:[-26,0,-10],l_fore:[-30,0,0],...open(26)},'out'],[13,{torso:[6,24,-3],chest:[1,46,-5],r_arm:[-32,62,54]}],
 [16,{'hips.p':[1,-9,-5],rf:[-7,0,10],lf:[11,0],torso:[20,-4,2],chest:[25,-10,4],neck:[-26,8,0],r_arm:[-64,-6,16],c1:[-14,0,-4],c2:[-18,0,4],l_arm:[18,0,-20],...open(30)},'in'],
 [19,{'hips.p':[4,-8.6,-4],torso:[17,-26,4],chest:[19,-44,5],neck:[-20,44,0],r_arm:[-58,-52,-8],l_arm:[34,0,-26],...open(-14)},'out'],[22,{torso:[15,-28,4],chest:[16,-47,5],r_arm:[-52,-56,-10],...open(-22)}],[30,{'*':0,...REST}]]);
// PURGE BEAM: 80 ticks; the heads crane in and gather light until 30, it burns until 70
const BR={'hips.p':[0,-7.5,3],rf:[9,0],lf:[-11,0,4],torso:[8,0,0],chest:[3,0,0],neck:[-3,0,0],r_arm:[24,0,20],l_arm:[26,0,-26],l_fore:[-44,0,0],c1:[-26,0,8],c2:[-32,0,-4],a3_arm:[-26,0,10],...open(18),l_fa:[-14,0,0],l_fb:[-14,0,0]};
clip('beam',80,false,[[0,REST],[10,{'hips.p':[0,-5,1],torso:[-2,0,0],chest:[-7,0,0],neck:[4,0,0],r_arm:[-30,0,26],l_arm:[-34,0,-30],l_fore:[-50,0,0],heap_t:[-7,0,0],heap_r:[-3,0,-3],heap_l:[-3,0,3]}],[25,{...BR,chest:[-9,0,0],torso:[-4,0,0],neck:[8,0,0],heap_t:[9,0,0],heap_r:[4,-6,4],heap_l:[4,6,-4]}],
 [30,{...BR,'hips.p':[0,-8.5,-3],torso:[10,0,0],chest:[9,0,0],neck:[-7,0,0]},'slam'],[33,{'hips.p':[0,-7.5,2],torso:[7,0,0],chest:[4,0,0]},'out'],[68,{}],[71,{'hips.p':[0,-9,-2],torso:[15,0,0],chest:[14,0,0],neck:[-6,0,0],r_arm:[6,0,8],l_arm:[4,0,-8]}],[80,{'*':0,...REST}]],
 (o,t)=>{const k=t<30?Math.max(0,(t-8)/22)*.45:t<70?1:0,j=(p)=>(S(t*2.7+p)+S(t*4.3+p*2))*.5*k;if(k){plus(o,'chest',[j(0)*1.1,j(1)*.9,j(2)*.7]);plus(o,'heap_t',[j(3)*2,j(4)*2,0]);plus(o,'r_arm',[j(5)*1.6,0,j(6)]);plus(o,'l_arm',[j(7)*1.8,0,j(8)]);if(t>=30)plus(o,'torso',[0,S((t-30)/40*TAU)*5,0])}return o});
// FABRICATE: 44 ticks. The chest drops open under the grin, a Sentinel drags itself out head first and is gone at 24
const HID={'unit.p':[0,1,10],'unit.s':[.94,.94,.94],unit_r:[-34,0,0],unit_l:[-34,0,0]},GONE={'unit.p':[0,7,-26],'unit.s':[.01,.01,.01]};
const crawl=(t0,t1)=>[[t0,HID],[t0+(t1-t0)*.36,{'unit.p':[-1,1.5,-3],unit:[4,0,-7],unit_r:[-6,0,0],unit_l:[-46,0,0]}],[t0+(t1-t0)*.68,{'unit.p':[1,1,-9],unit:[-5,0,7],unit_r:[34,0,0],unit_l:[-4,0,0]}],[t1,{'unit.p':[0,7,-24],unit:[-22,0,0],unit_r:[-30,0,0],unit_l:[-30,0,0]},'in'],[t1+.5,GONE,'lin']];
const merge=(a,b)=>{const f=track(a),g=track(b);return t=>({...f(t),...g(t)})};
const birth=[[0,REST],[5,{'hips.p':[0,-6,0],rf:[8,0],lf:[-8,0],torso:[12,0,0],chest:[12,0,0],neck:[4,0,0],r_arm:[-26,0,-6],l_arm:[-28,0,8],l_fore:[-40,0,0]}],
 [10,{'hips.p':[0,-6.5,2],torso:[-4,0,0],chest:[-10,0,0],neck:[-15,0,0],r_arm:[14,0,30],l_arm:[12,0,-36],l_fore:[-30,0,0],jaw:[108,0,0],c1:[-18,0,8],c2:[-22,0,-6],...open(20)},'in'],[12,{jaw:[96,0,0]}],[14,{jaw:[104,0,0]}]];
clip('deploy',44,false,merge([...birth,[21,{'hips.p':[0,-7.5,3],torso:[-2,0,0],chest:[-15,0,0],neck:[-18,0,0]}],[24,{'hips.p':[0,-8,-4],torso:[11,0,0],chest:[9,0,0],neck:[-20,0,0],r_arm:[34,0,22],l_arm:[34,0,-26],jaw:[116,0,0]},'in'],[28,{'hips.p':[0,-6,1],torso:[5,0,0],chest:[4,0,0],neck:[-12,0,0],jaw:[102,0,0]},'out'],[33,{jaw:[96,0,0]}],[37,{jaw:[0,0,0]},'slam'],[38.5,{jaw:[7,0,0],chest:[8,0,0]}],[40,{jaw:[0,0,0]}],[44,{'*':0,...REST}]],crawl(9,24)),
 (o,t)=>{const k=t>9&&t<24?1:0;if(k){plus(o,'chest',[S(t*2.3)*1.3,S(t*1.7)*1.8,S(t*1.3)*1.6]);plus(o,'jaw',[S(t*2.9)*2.4,0,0])}return o});
// phase 3: two, one right after the other (24 and 36), 56 ticks
clip('deploy_two',56,false,merge([...birth,[21,{'hips.p':[0,-7.5,3],torso:[-2,0,0],chest:[-15,0,0],neck:[-18,0,0]}],[24,{'hips.p':[0,-8,-4],torso:[11,0,0],chest:[9,0,0],neck:[-20,0,0],r_arm:[34,0,22],l_arm:[34,0,-26],jaw:[116,0,0]},'in'],[28,{'hips.p':[0,-7,2],torso:[-1,0,0],chest:[-9,0,0],neck:[-14,0,0],jaw:[100,0,0]},'out'],[33,{chest:[-14,0,0]}],[36,{'hips.p':[0,-8,-4],torso:[15,0,0],chest:[17,0,0],neck:[-22,0,0],jaw:[118,0,0]},'in'],[40,{'hips.p':[0,-6,1],torso:[5,0,0],chest:[4,0,0],neck:[-12,0,0],jaw:[100,0,0]},'out'],[45,{jaw:[96,0,0]}],[49,{jaw:[0,0,0]},'slam'],[50.5,{jaw:[7,0,0],chest:[8,0,0]}],[52,{jaw:[0,0,0]}],[56,{'*':0,...REST}]],[...crawl(9,24),[25,{...GONE,...HID,'unit.s':[.01,.01,.01]},'lin'],[26,HID,'lin'],...crawl(26.5,36)]),
 (o,t)=>{const k=t>9&&t<36?1:0;if(k){plus(o,'chest',[S(t*2.3)*1.3,S(t*1.7)*1.8,S(t*1.3)*1.6]);plus(o,'jaw',[S(t*2.9)*2.4,0,0])}return o});
const NO={'unit.s':[.01,.01,.01]};
// ROAR: 40 ticks, loudest at 16; the body breaks there
clip('roar',40,false,[[0,{...REST,...NO}],[7,{'hips.p':[0,-10,1],rf:[8,0],lf:[-8,0],torso:[20,0,0],chest:[22,0,0],neck:[10,0,0],r_arm:[-30,0,-8],l_arm:[-34,0,10],l_fore:[-60,0,0],c1:[-30,0,0],c2:[-36,0,0],...open(-20),heap_t:[8,0,0]}],
 [16,{'hips.p':[0,-3.5,3],torso:[-13,0,0],chest:[-20,0,0],neck:[-20,0,0],r_arm:[-40,0,74],l_arm:[-44,0,-82],l_fore:[-30,0,0],c1:[-10,0,16],c2:[-14,0,-10],...open(34),l_fa:[-22,0,0],l_fb:[-20,0,0],heap_t:[-12,0,0],heap_r:[-6,0,-8],heap_l:[-6,0,8],jaw:[44,0,0],a3_arm:[-50,0,30]},'in'],[29,{'hips.p':[0,-4,3],chest:[-17,0,0]}],[40,{'*':0,...REST,...NO}]],
 (o,t)=>{const k=t<13?0:t<30?1-(t-13)/34:0;if(k){const j=p=>(S(t*2.9+p)+S(t*1.9+p*3))*k;plus(o,'chest',[j(0)*1.4,j(1)*2.2,j(2)*1.3]);plus(o,'neck',[j(3)*2,j(4)*4,0]);plus(o,'r_arm',[j(5)*2,0,j(6)*2.6]);plus(o,'l_arm',[j(7)*2,0,j(8)*2.6]);plus(o,'heap_t',[j(9)*2,j(2)*3,0]);plus(o,'jaw',[j(4)*4,0,0])}return o});
// DEATH: 100 ticks. Jolts, claws at himself, drops to his knees, folds over; the heads go out one by one (the renderer)
clip('death',100,'hold',[[0,{...REST,...NO}],[4,{'hips.p':[2,-5,2],torso:[-8,10,3],chest:[-14,12,4],neck:[-16,0,0],r_arm:[-30,0,34],l_arm:[-36,0,-40],l_fore:[-40,0,0],jaw:[30,0,0]},'out'],[11,{'hips.p':[-3,-7,0],torso:[14,-10,-3],chest:[16,-14,-4],neck:[6,0,0],jaw:[8,0,0]}],[18,{'hips.p':[2,-5,2],rf:[-6,0,6],torso:[-4,8,3],chest:[-10,14,5],jaw:[52,0,0],r_arm:[-74,-24,4],c1:[-30,0,0],c2:[-36,0,0],l_arm:[-54,20,-6],l_fore:[-74,0,0]}],
 [30,{'hips.p':[0,-11,2],rf:[-10,0,16],lf:[6,0],torso:[14,4,2],chest:[18,6,2],neck:[8,0,0],jaw:[36,0,0]}],[38,{'hips.p':[-1,-15,4],rf:[-20,4,50],lf:[-2,0,10]}],[44,{'hips.p':[-1,-23,3],rf:[-21,-1,78],lf:[-19,-1,76],torso:[8,0,-4],chest:[6,-8,-5],neck:[-10,0,0],r_arm:[-30,0,14],l_arm:[-20,0,-24],l_fore:[-30,0,0]},'in'],[47,{'hips.p':[-1,-24.5,3],torso:[15,0,-4],chest:[14,-8,-5]},'out'],
 [60,{'hips.p':[-1,-23.5,3],torso:[8,2,-2],chest:[2,6,-2],neck:[-18,0,0],r_arm:[-52,0,10],l_arm:[-26,0,-16],jaw:[44,0,0]}],[74,{'hips.p':[0,-24,3],torso:[20,0,0],chest:[22,-2,2],neck:[10,0,0],r_arm:[-22,0,6],l_arm:[-14,0,-10],l_fore:[-14,0,0],jaw:[60,0,0],c1:[-6,0,0],c2:[-8,0,0],...open(-10)},'in'],[82,{torso:[24,0,2],chest:[28,-3,4],neck:[18,0,0]}],
 [92,{'hips.p':[0,-24.5,2],torso:[46,0,3],chest:[42,-3,5],neck:[24,0,0],r_arm:[-52,0,4],l_arm:[-46,0,-6],jaw:[74,0,0]},'in'],[95,{torso:[42,0,3],chest:[39,-3,5]},'out'],[100,{torso:[45,0,3],chest:[41,-3,5]}]],
 (o,t)=>{const k=t<30?1-t/50:t<74?.25:.08,j=p=>(S(t*2.4+p)+S(t*3.7+p*2))*k;plus(o,'chest',[j(0)*1.4,j(1)*1.8,j(2)*1.5]);plus(o,'r_arm',[j(3)*2,0,j(4)*2]);plus(o,'l_arm',[j(5)*2,0,j(6)*2]);return o});
// GeckoLib first blends BLEND ticks into a move's first key and only then starts its clock, so a move's file starts BLEND ticks in: poses and hits line up.
// Keys are always written with two decimals: JavaScript would put a bare "1" first, and GeckoLib plays keys in file order.
const BLEND=4;exports.BLEND=n=>['idle','walk','fall'].includes(n)?0:BLEND;
exports.write=(A,SC)=>{for(const n in CLIPS){const c=CLIPS[n],b=exports.BLEND(n);if(b&&c.s.length!=c.len+1)throw Error(n+' samples '+c.s.length);c.s=c.s.slice(b);c.len-=b}
 const r=v=>Math.round(v*100)/100,anims={};let keys=0;for(const[n,c]of Object.entries(CLIPS)){const names=new Set();c.s.forEach(o=>Object.keys(o).forEach(k=>names.add(k)));const bones={};
  for(const k of names){const[b,ch]=k.split('.'),un=ch=='s'?[1,1,1]:Z,vals=c.s.map(o=>(o[k]||un).map(x=>ch=='p'?x*SC:x)),tol=ch?.004:.06;if(vals.every(v=>v.every((x,i)=>Math.abs(x-un[i])<tol/3)))continue;
   const keep=new Set([0,vals.length-1]);const split=(a,z)=>{let m=0,w=-1;for(let i=a+1;i<z;i++){const f=(i-a)/(z-a);for(let j=0;j<3;j++){const e=Math.abs(vals[i][j]-(vals[a][j]+(vals[z][j]-vals[a][j])*f));if(e>m){m=e;w=i}}}if(m>tol){keep.add(w);split(a,w);split(w,z)}};split(0,vals.length-1);
   const o={};[...keep].sort((a,b)=>a-b).forEach(i=>{o[(i/20).toFixed(2)]=vals[i].map(x=>ch?Math.round(x*1e4)/1e4:r(x));keys++});(bones[b]=bones[b]||{})[ch=='p'?'position':ch=='s'?'scale':'rotation']=o}
  const a={animation_length:c.len/20,bones};if(c.loop===true)a.loop=true;else if(c.loop)a.loop='hold_on_last_frame';anims['animation.master_mold.'+n]=a}
 fs.writeFileSync(path.join(A,'animations/master_mold.animation.json'),JSON.stringify({format_version:'1.8.0',animations:anims}).replace(/("animation\.master_mold)/g,'\n$1')+'\n');console.log(Object.keys(CLIPS).length+' clips, '+keys+' keys')};
