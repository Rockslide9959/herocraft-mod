// Four ways to replace a damaged part of the classic Hulkbuster, to choose from (preview only).
// node ways.js still <way 1-4> out.png W H cols t,t,.. [yaw]  |  node ways.js film <way>  (frames by JOBS helpers)
// 1 the workshop pod of the suit-up   2 rams out of the ground   3 a carrier drone   4 parts that fly in on their own jets
const fs=require('fs'),path=require('path'),cp=require('child_process'),S=require('./suitup.js'),SF=require('./suitup_film.js'),PO=require('./poses.js'),{Q,key,E,cl,strutW,stretchY,knock,lerp,blend}=S,{R,M,PW,G,T,I,mA,pt,about,turn,nz,cr,cols,down,place,box}=Q,{rot,ap,dot,hash}=M;
require('os').setPriority(10);const OUT=process.env.OUT||path.join(__dirname,'..'),TMP=process.env.HBC_TMP||require('os').tmpdir();
const add=(a,b)=>a.map((v,i)=>v+b[i]),sub=(a,b)=>a.map((v,i)=>v-b[i]),mul=(a,k)=>a.map(v=>v*k);
// vectors over time, like key()
const kv=(t,ks)=>[0,1,2].map(i=>key(t,ks.map(([a,v,e])=>[a,v[i],e])));
// ---- the suit in parts, whole and damaged (the game's own battle damage, 10 % integrity)
const DT=8,dmg=(()=>{const d=path.join(__dirname,'../../../src/main/resources/assets/projecthero/textures/armor/damage'),p=R.unpng(path.join(d,'hulkbuster_body.png')),g=R.unpng(path.join(d,'hulkbuster_body_glow.png'));return{W:p.W,px:p.px,glow:g.px,o:(DT-1)*p.W*p.W*4}})();
const AH=R.atlas().H;dmg.o=(DT-1)*dmg.W*AH*4;
function hurt(f){if(!f.g)return f;const {W,H,px}=f.tex,a=px.slice(),l=new Uint8Array(W*H*4);for(let j=0;j<H;j++)for(let i=0;i<W;i++){const o=(j*W+i)*4;if(a[o+3]<128)continue;const s=dmg.o+((f.g.y+j)*dmg.W+f.g.x+i)*4;for(let c=0;c<4;c++){a[o+c]=c<3?dmg.px[s+c]:255;l[o+c]=dmg.glow[s+c]}}return{...f,tex:{W,H,px:a,glow:l}}}
const pick=(ns,re)=>ns.flatMap(n=>PW[n].filter(f=>f.g&&(!re||re.test(f.b.bone))));
const P={};{const def=(n,list,c)=>{P[n]={f:list,old:list.map(hurt),c}};
 for(const [q,s] of [['r',1],['l',-1]]){def('arm_'+q,[...pick(['armF_'+q,'fore_'+q,'pod_'+q]),...pick(['back'],new RegExp('^arm_'+q))],[s*14,31,0]);def('legF_'+q,pick(['legF_'+q,'knee_'+q,'strap_'+q]),[s*6,14,-4]);def('legB_'+q,pick(['back'],new RegExp('^(thigh|shin|foot)_'+q)),[s*6,14,2])}
 def('chest',pick(['pec_r','pec_l','vpoint','abs']),[0,36.5,-6]);def('head',pick(['face','helmB','cheek_r','cheek_l']),[0,49.5,-2]);def('body',[...pick(['torso_r','torso_l']),...pick(['back'],/^(chest|backpack|waist|hips|head)$/)],[0,34,0])}
// ---- what is under a part: closed machinery, never the pilot. [bone, faces]
const IN=[],inn=(bone,part,...b)=>IN.push({bone,part,f:box(...b)}),seam=(n,p,e,i,j)=>e?[24,26,32]:(i+j*2)%9==0?[120,124,135]:j%4==3?[38,40,48]:undefined;
for(const [q,s] of [['r',1],['l',-1]]){const X=(a,b)=>s>0?[a,b]:[-b,-a],B=(bone,part,x0,x1,y0,y1,z0,z1,m,p)=>{const [a,b]=X(x0,x1);inn(bone,part,a,y0,z0,b,y1,z1,m,p)};
 B('chest','arm_'+q,8.4,9.9,35,44.4,-4.2,4.6,'dark',seam);B('chest','arm_'+q,9.9,10.7,36.2,43.2,-3.1,3.9,'gold',(n,p,e)=>Math.hypot(p[1]-39.7,p[2]-.4)>3.6?[92,94,104]:undefined);B('chest','arm_'+q,10.7,13.4,38.1,41.3,-1.2,2,'steel');for(const z of [-2.2,2.4])B('chest','arm_'+q,10.7,12,36.9,37.9,z,z+1,'lamp');
 B('thigh_'+q,'leg_'+q,4.4,7.6,16.6,27.4,-1,2.4,'dark',seam);B('thigh_'+q,'leg_'+q,3.6,4.4,17,26,-.2,1.5,'rail');B('thigh_'+q,'leg_'+q,7.6,8.4,17,26,-.2,1.5,'rail');B('shin_'+q,'leg_'+q,3.9,8.1,13.9,17.2,-1.6,2.6,'gold');B('shin_'+q,'leg_'+q,4.9,7.1,5,13.9,-.6,1.8,'rail');B('shin_'+q,'leg_'+q,4.3,7.7,8,11,-1.2,2.3,'dark',seam);B('foot_'+q,'leg_'+q,3.9,8.1,.3,2.4,-5.6,3.6,'steel');B('foot_'+q,'leg_'+q,4.6,7.4,2.4,5.4,-1.3,2.3,'dark',seam);
 B('chest','chest',1.1,7.6,35.4,42.4,-5.7,-3.4,'dark',seam);B('chest','chest',2.2,3.2,35.6,42,-6.3,-5.6,'rail');B('chest','chest',5.6,6.6,35.6,42,-6.3,-5.6,'rail');B('waist','chest',1,4.4,29.2,34.6,-3.4,-1.6,'dark',seam);B('waist','chest',2,3,29.2,34.4,-3.9,-3.3,'rail')}
inn('chest','chest',-2.1,33.7,-6.4,2.1,37.9,-3.4,'gold',(n,p)=>{const r=Math.hypot(p[0],p[1]-35.8);return n=='north'&&r<1.3?[255,232,90,1]:r<1.9&&n=='north'?[60,40,10]:undefined});
inn('head','head',-4.3,44.6,-6.2,4.3,53.2,2.6,'dark',(n,p,e)=>{const x=Math.abs(p[0]),y=p[1];if(n=='north'){if(y>49.2&&y<50.1&&x>.8&&x<3.3)return [200,240,255,1];if(x<.35)return [22,23,28];if(Math.abs(y-47.4)<.3)return [120,124,135];return [52,55,65]}return e?[24,26,32]:Math.abs(y-49.6)<.4?[214,168,40]:undefined});inn('head','head',-5.1,48.2,-2.6,5.1,51,-.2,'gold');inn('head','head',-1.1,53.2,-5,1.1,54,1.6,'rail');
// ---- machines built out of boxes, origin in the middle
const K={},kit=(n,...a)=>{const f=box(...a);(K[n]=K[n]||[]).push(...f)};
const stripe=(n,p,e)=>(Math.floor((p[0]+p[1]+p[2]+200)/1.8)%2?[232,178,24]:[34,34,40]);
// the drone: a flat red body, gold nose, four fans on arms, a lamp eye; two hooks hang under it on rods (drawn to fit the load)
kit('drone',-5,-1.6,-4.2,5,1.8,4.2,'red',(n,p,e)=>n=='up'&&Math.abs(p[0])<1?[238,186,18]:undefined);kit('drone',-3.4,1.8,-3,3.4,3,3,'dred');kit('drone',-3,-1.2,-5.6,3,1.2,-4.2,'gold');kit('drone',-1.1,-.6,-6,1.1,.6,-5.6,'lamp');kit('drone',-3,-2.6,-2.4,3,-1.6,2.4,'dark');
for(const x of [-1,1])for(const z of [-1,1]){kit('drone',x*4,-.3,z*3,x*8,.9,z*4.2,'steel');kit('drone',x*9-2.8,-1,z*5-2.8,x*9+2.8,1.3,z*5+2.8,'steel',(n,p,e)=>n=='up'||n=='down'?Math.hypot(p[0]-x*9,p[2]-z*5)<2.3?[30,32,38]:[186,20,24]:undefined)}
for(const k of [0,1])kit('fan'+k,-2.3,1.3,-.35,2.3,1.5,.35,'rail');
// the ground ram: a collar that breaks out of the floor, two lids, a column in three sleeves, a cross bar with two pads
kit('lid',0,0,-1,1,.5,1,'red',(n,p,e)=>n=='up'?stripe(n,[p[0]*6,0,p[2]*6],e):undefined);
const GR=['legF','legB'];
// ---- the order of play
const WAYS={1:{name:'WAY 1: THE WORKSHOP POD',in:34,step:58,dur:66,out:30},2:{name:'WAY 2: RAMS OUT OF THE GROUND',in:8,step:58,dur:74,out:4},3:{name:'WAY 3: THE CARRIER DRONE',in:8,step:56,dur:84,out:2},4:{name:'WAY 4: PARTS THAT FLY IN',in:8,step:42,dur:62,out:4}};
const ORDER=[['arm_r','RIGHT ARM'],['arm_l','LEFT ARM'],['chest','CHEST'],['legs','LEGS'],['head','HELMET']],SUBS={legs:['legF_r','legF_l','legB_r','legB_l']};
const start=(w,i)=>WAYS[w].in+i*WAYS[w].step,LEN=w=>start(w,4)+WAYS[w].dur+WAYS[w].out+24;
// moments inside one swap: o = old one comes loose, h = the new one is home
const MO={1:{o:12,h:55},2:{o:15,h:60},3:{o:7,h:38},4:{o:6,h:36}};
const sideOf=n=>n.endsWith('_l')?-1:1,outDir=n=>/^arm/.test(n)?[sideOf(n),0,0]:n=='chest'||/^legF/.test(n)?[0,0,-1]:[0,0,1];
// a move given as: the middle goes by p and the part turns by r about it
const mv=(n,p,r=[0,0,0])=>about(P[n].c,rot(...r),p);
function falls(n){// where a part that is thrown off ends up: [offset, turn]
 const s=sideOf(n);if(/^arm/.test(n))return [[s*21,-31+6.6,-4],[8,0,s*-88]];if(n=='chest')return [[5,-36.5+2.6,-27],[-88,14,0]];if(/^legF/.test(n))return [[s*3,-14+5,-40],[-86,s*12,0]];if(/^legB/.test(n))return [[s*3,-14+4,40],[86,s*-10,0]];return [[33,-49.5+5.4,-11],[0,-50,-96]]}
function thrown(n,d){const [p,r]=falls(n),y0=-p[1],F=7+y0*.16,u=cl(d/F),out=outDir(n),b=d-F;let y=p[1]+y0*(1-u*u)+Math.sin(Math.min(1,u*1.0)*Math.PI)*4;if(b>0&&b<5)y+=1.5*Math.sin(b/5*Math.PI);const k=E.out(u);return{m:mv(n,[p[0]*k,y,p[2]*k],r.map(v=>v*E.io(u))),land:F}}
// every swap at local time u -> {old, neu} (rigid moves or null), its machines and effects
const robot=(out,pod,q,s,h)=>{const z=nz(h.f),x0=h.g,y=nz(cr(z,x0)),x=cr(y,z),Pm={R:cols(x,y,z),t:h.p},neck=h.neck||0,wr=h.p.map((v,j)=>v-z[j]*(3.3+neck)),sh=pt(pod,[s*23,81,-15]),v=sub(wr,sh),l=Math.hypot(...v),A1=24,A2=Math.max(15,l-20),dl=Math.min(l,A1+A2-.02),ca=cl((A1*A1+dl*dl-A2*A2)/(2*A1*dl),-1,1),n=nz(v),po=nz(h.pole.map((c,i)=>c-n[i]*dot(h.pole,n))),sa=Math.sqrt(1-ca*ca),el=sh.map((c,j)=>c+(n[j]*ca+po[j]*sa)*A1),bk=po.map(c=>-c),put=(fs,a)=>out.push(...place(fs,a));
 put(G['sho_'+q],pod);put(G.up,{R:down(sub(el,sh),bk),t:sh});const lo=down(sub(wr,el),bk),len=Math.hypot(...sub(wr,el));put(G.lo,{R:lo,t:el});for(const f of place(G.rod,{R:lo,t:el}))out.push(stretchY(f,el,lo,len/20));put(G.palm,Pm);if(neck>.3)strutW(pt(Pm,[0,0,-3]),pt(Pm,[0,0,-3.6-neck]),2,2,out);
 for(const g of [1,-1]){const e=mA(Pm,T([g*(h.gap+.55),0,0]));put(G.fin,e);put(g>0?G.tipA:G.tipB,e);strutW(pt(Pm,[0,0,-1.1]),pt(Pm,[g*(h.gap+.55),0,-1.1]),1.8,1.4,out)}};
// where a claw holds each part: [part, place, direction, finger line, gap]
const GRIP={arm_r:{r:['arm_r',[19.6,29,-.3],[-1,0,0],[0,0,1],5.2]},arm_l:{l:['arm_l',[-19.6,29,-.3],[1,0,0],[0,0,1],5.2]},chest:{r:['chest',[8.6,39,-7],[-1,0,.35],[0,1,0],2.6],l:['chest',[-8.6,39,-7],[1,0,.35],[0,1,0],2.6]},legs:{r:['legF_r',[6.4,15,-8],[0,0,1],[1,0,0],4.3],l:['legF_l',[-6.4,15,-8],[0,0,1],[1,0,0],4.3]},head:{r:['head',[7.2,50,-1.6],[-1,0,0],[0,0,1],3],l:['head',[-7.2,50,-1.6],[1,0,0],[0,0,1],3]}};
// the way of each part from the suit into the pod: offsets with a share of the time, and where the spares wait
const Z1=30,ROUTE=n=>{const s=sideOf(n);if(/^arm/.test(n))return [[0,[0,0,0]],[.2,[s*5,1,0]],[.6,[s*4,1,16]],[1,[s*2,2,Z1]]];if(/^legF/.test(n))return [[0,[0,0,0]],[.18,[s*2,2,-10]],[.48,[s*22,8,-6]],[.72,[s*21,9,10]],[1,[s*10,11,Z1]]];if(/^legB/.test(n))return [[0,[0,0,0]],[.3,[s*1,3,7]],[1,[s*2,10,Z1+4]]];if(n=='chest')return [[0,[0,0,0]],[.2,[0,1,-10]],[.58,[0,33,-10]],[1,[0,31,Z1]]];return [[0,[0,0,0]],[.3,[0,15,0]],[1,[0,18,Z1]]]},along=(n,u)=>{const r=ROUTE(n);return kv(cl(u),r.map(([a,v])=>[a,v,'io']))};
const smooth=(n,u)=>{let o=[0,0,0];for(let k=-2;k<=2;k++)o=add(o,mul(along(n,cl(u+k*.035*Math.min(1,u*14,(1-u)*14))),.2));return o};
const SPARE={arm_r:[3,45,Z1+4],arm_l:[-3,45,Z1+4],chest:[0,31,Z1],legF_r:[3,52,Z1+3],legF_l:[-3,52,Z1+3],legB_r:[1,54,Z1+9],legB_l:[-1,54,Z1+9],head:[0,43,Z1]};
function state(w,t){const W=WAYS[w],mo=MO[w],out=[],fx=[],sp=[],X={out,fx,sp,hits:[]},gone={},jolt=[0,0,0],shake=[];
 const sw=ORDER.map(([n,label],i)=>({n,label,u:t-start(w,i),subs:SUBS[n]||[n]}));
 // ---- how he moves: looks at it, holds the part out, rocks when it comes off and when the new one is pressed home
 let look=[0,0,0],lift={r:0,l:0},guard=0,root=0;for(const s of sw){const a=key(s.u,[[-6,0],[3,1],[mo.h+1,1],[mo.h+12,0]]),q=s.n=='arm_r'?1:s.n=='arm_l'?-1:0;if(q){look[1]+=-q*34*a;look[0]+=-10*a;lift[q>0?'r':'l']+=key(s.u,[[0,0],[7,1],[mo.h+4,1],[mo.h+18,0]])}if(s.n=='chest'||s.n=='legs')look[0]+=(s.n=='legs'?-20:-15)*a;if(s.n=='chest'||s.n=='legs')guard+=key(s.u,[[-4,0],[7,1],[mo.h+3,1],[mo.h+15,0]]);
  const k1=knock(s.u,mo.o,9,.3),k2=knock(s.u,mo.h,9,.28);if(q){jolt[2]+=q*(1.6*k1-3*k2);jolt[1]+=q*-3*k2}else if(s.n=='chest'){jolt[0]+=-2*k1+4*k2}else if(s.n=='head')jolt[0]+=1.2*k1-1.4*k2;else{root-=.25*Math.abs(k2)}
  for(const [d,k] of [[s.u-mo.h,1],[s.u-mo.o,.35]])if(d>=0&&d<9)shake.push([d,k])}
 if(w==1){const d=t-22;if(d>=0&&d<9)shake.push([d,1.8])}
 const pose=PO.stand(t/20),plus=(b,r)=>{const o=pose[b]?.r||[0,0,0];pose[b]={...pose[b],r:add(o,r)}};plus('waist',jolt);plus('neck',look);for(const [q,s] of [['r',1],['l',-1]]){plus('arm_'+q,[4*lift[q]-6*guard,0,s*(5*lift[q]+12*guard)]);plus('forearm_'+q,[-14*lift[q]-8*guard,0,0])}pose.root={...pose.root,p:add(pose.root?.p||[0,0,0],[0,root,0])};
 const bn=R.bonesAt(pose),draw=(fs,D,x)=>{const c={};for(const f of fs){const a=c[f.b.bone]||(c[f.b.bone]=D?mA(D,bn[f.b.bone]):bn[f.b.bone]);out.push(...place([f],a,x))}};
 const inner=part=>{for(const k of IN)if(k.part==part)out.push(...place(k.f,bn[k.bone]))};
 const pod={on:false};let POD=null;
 // ---- way 1: the pod itself
 if(w==1){const go=start(1,4)+W.dur-2,py=t<22?key(t,[[3,330],[12,95,'lin'],[19,9,'out3'],[22,0,'in']]):key(t,[[go+6,0],[go+11,7],[go+15,16,'lin'],[go+30,420,'in']]),pr=.9*knock(t,22,7,.4);POD=mA(T([0,py,Z1]),turn([0,0,Q.BK],[pr,0,0]));pod.on=t>3&&t<go+30;
  if(pod.on){const shut=E.io(cl((t-go)/7)),dop=150*E.back(cl((t-25)/9))*(1-shut);out.push(...place(G.pod.filter(f=>!(Math.abs(f.c[1]-44.75)<2&&f.c[2]>11&&f.c[2]<14&&f.hu+f.hv<60&&f.b.name=='steel')),POD));for(const [q,s] of [['r',1],['l',-1]]){out.push(...place(G['door_'+q],mA(POD,turn([s*Q.HX,0,Q.FR-1.4],[0,-s*dop,0]))),...place(G['bdoor_'+q],mA(POD,turn([s*Q.HX,0,Q.BK+1],[0,s*dop*.84,0]))))}
   X.jet=key(t,[[3,.7],[12,.9],[14,2],[19,1.7],[21,.2],[22,0],[go+4,0],[go+7,1],[go+17,1.9]]);X.py=py;X.POD=POD;X.seen=dop>2;if(t>=22&&t<42)fx.push(['dust',t-22,[0,0,Z1],30,1]);for(const s of [1,-1])sp.push([s*26,POD.t[2]+2,3,12,.5*Math.max(0,1-py/70)]);sp.push([0,POD.t[2]+4,22,10,.35*Math.max(0,1-py/70)])}}
 const hands={r:null,l:null};
 for(const s of sw){const u=s.u;for(const n of s.subs){const c=P[n].c,S0=sideOf(n),o=outDir(n);let old=null,neu=null,held=0;
   if(u<mo.o-1e-6)old=I4;else if(u>=mo.h)neu=I4;
   if(w==1){const late=/^legB/.test(n)?0:0;
    if(u>=12&&u<31){old=mv(n,smooth(n,E.io(cl((u-12)/18))),/^arm/.test(n)?[0,0,S0*-6*Math.sin(cl((u-12)/18)*Math.PI)]:[0,0,0])}else if(u>=31&&u<46){const d=u-31;old=mv(n,add(ROUTE(n)[ROUTE(n).length-1][1],[0,1.2*d-.32*d*d,2.3*d]),[-7*d,0,0]);if(c[1]+ROUTE(n)[ROUTE(n).length-1][1][1]+1.2*d-.32*d*d<4)old=null}
    const e=ROUTE(n)[ROUTE(n).length-1][1],wait=SPARE[n];if(u<mo.h&&X.seen){const a=E.io(cl((u-30)/8));neu=u<38?mv(n,lerp(wait,e,a)):u<mo.h?mv(n,u<50?lerp(e,mul(ROUTE(n)[1][1],.8),0)&&smooth(n,Math.max(.12,1-E.io((u-38)/14))):mul(smooth(n,.12),1-E.in(cl((u-51)/4)))):I4;
      if(u>=50&&u<51)neu=mv(n,smooth(n,.12));
      // the rail it hangs on
      const top=add(c,add(u<38?lerp(wait,e,a):e,[0,/^arm/.test(n)?17:/^leg/.test(n)?13:5,2])),rl=u<39?0:E.io(cl((u-39)/6));if(rl<1)for(const dx of [-1.6,1.6])strutW([top[0]+dx,94,top[2]],[top[0]+dx,Math.min(93,top[1]+(94-top[1])*rl),top[2]],1,1,out)}
   }
   if(w==2){const L={arm_r:15,arm_l:15,chest:15,head:19}[n]||13,up=n=='head'?13:/^leg/.test(n)?1.2:0,sink=-(c[1]+(/^arm/.test(n)?24:n=='head'?10:17)),pth=(a,d,l)=>mv(n,add(mul(o,L*a),[0,up*l+sink*d,0]));
    const A=key(u,[[15,0],[24,1,'io'],[50,1],[57,.16],[mo.h,0,'in']]),Lf=key(u,[[15,0],[20,1],[54,1],[mo.h,0,'in']]),D=key(u,[[24,0],[34,1,'in'],[38,1],[49,0,'out']]);if(u>=mo.o&&u<36)old=pth(n=='head'?E.io(cl((u-18)/7)):A,D,Lf);if(u>=36&&u<mo.h)neu=pth(n=='head'?1-E.io(cl((u-49)/7)):A,D,n=='head'?key(u,[[55,1],[mo.h,0,'in']]):Lf);
    X.ram=X.ram||[];X.ram.push({n,u,o,L,c,A:n=='head'?(u<36?E.io(cl((u-18)/7)):1-E.io(cl((u-49)/7))):A,y:n=='head'?(u<36?up*Lf:up*key(u,[[55,1],[mo.h,0,'in']])):up*Lf,D,sink})}
   if(w==3){if(u>=mo.o&&u<56){old=thrown(n,u-mo.o).m;const ld=thrown(n,0).land;if(u>=mo.o+ld&&u<mo.o+ld+14)fx.push(['dust',u-mo.o-ld,[c[0]+falls(n)[0][0],0,c[2]+falls(n)[0][2]],6,.5])}}
   if(w==4){if(u>=mo.o&&u<34){const d=u-mo.o,a=E.out(cl(d/7)),sh=(d<10?1:0)*Math.sin(d*2.6)*.7,y=key(d,[[0,0],[6,5],[10,3],[14,8],[27,150,'in']]),ou=n=='head'?[17,9,7]:n=='chest'?[21,2,-15]:/^arm/.test(n)?[S0*17,2,15]:add(mul(o,14),[S0*14,2,0]);old=mv(n,add(mul(ou,a),[sh,y,0]),[key(d,[[0,0],[9,o[2]*-12],[20,0]]),key(d,[[9,0],[27,200,'in']]),key(d,[[0,0],[8,S0*-10],[14,4],[20,0]])]);if(!(y>140))X.fly=(X.fly||[]).concat({n,m:old,k:d>12?1:.35+.3*hash(Math.floor(d),3,1),bad:1});else old=null}
    if(u>=10&&u<mo.h){const d=u-10,ou=n=='head'?[0,13,0]:add(mul(o,16),[0,1.5,0]),far=add(mul(o,40),[/^arm/.test(n)?S0*26:n=='chest'?-20:0,120,/^arm/.test(n)?-30:0]),p=kv(d,[[0,far],[13,add(ou,[0,5,0]),'out'],[19,ou],[22.5,mul(ou,.92)],[26,[0,0,0],'in']]);neu=mv(n,p,[key(d,[[0,-50*(o[2]||1)],[13,6],[19,0]]),key(d,[[0,-S0*300],[17,0,'out']]),key(d,[[0,S0*30],[14,0]])]);X.fly=(X.fly||[]).concat({n,m:neu,k:d<13?1.25:d<20?.8:1,push:d>21?o:null})}}
   s[n]={old,neu};if(old)P[n].last=old;
   const puff=u-mo.o;if(puff>=0&&puff<16)fx.push(['spark',puff,add(c,mul(o,-4)),.8,n]);if(u>=mo.h&&u<mo.h+12)fx.push(['spark',u-mo.h,add(c,mul(o,-3)),1,n+'h']);if(u<mo.o&&u>-900&&t<start(w,ORDER.findIndex(k=>k[0]==s.n))+mo.o)fx.push(['smoke',t,add(c,[0,3,-3]),.5,n])}
  // the drones of way 3: in with the new part, then off with the old one
  if(w==3&&u>=0&&u<W.dur){const ds=s.n=='legs'?[['legF_r','legF_l',-1],['legB_r','legB_l',1]]:[[s.n]];for(const [n,n2,zs] of ds){const c=n2?[0,14,P[n].c[2]]:P[n].c,S0=sideOf(n),o=outDir(n),hang=/^arm/.test(n)?[0,24,0]:n=='chest'?[0,17.5,-13]:n=='head'?[0,15,0]:[0,10,zs*15],far=add([S0*30,90,0],mul(o,60)),st=add(mul(o,n=='head'?0:n2?12:17),[0,n=='head'?15:1.5,0]);
    const a=kv(u,[[0,far],[19,add(st,[0,n2?4:15,0]),'out'],[28,st],[mo.h-5,mul(st,.3)],[mo.h,[0,0,0],'in'],[mo.h+2,[0,0,0]]]),bob=u<mo.h-6?[.5*Math.sin(u*.5),.5*Math.sin(u*.37),0]:[0,0,0];let pos=add(c,add(hang,add(a,bob))),tilt=[key(u,[[0,o[2]*20],[16,o[2]*-8],[25,0]]),0,key(u,[[0,-S0*20*Math.abs(o[0])],[16,S0*8*Math.abs(o[0])],[25,0]])];
    const [fp,fr]=falls(n),lie=n2?[0,5,c[2]+fp[2]]:add(c,fp),over=add(lie,[0,/^arm/.test(n)?12:n=='head'?13:9.5,0]),up=add(over,n2?[-120,75,zs*45]:[S0*50,120,o[2]*40-20]);
    if(u<mo.h)for(const m of s.subs)if(!n2||m==n||m==n2)s[m].neu=mv(m,add(a,bob));
    if(u>=mo.h+2){const home=add(c,hang),hi=add(home,add([0,8,0],mul(o,8)));pos=kv(u,[[mo.h+2,home],[mo.h+6,hi],[mo.h+15,over,'io'],[mo.h+19,over],[W.dur,up,'in']]);tilt=[key(u,[[mo.h+5,0],[mo.h+10,o[2]*12],[mo.h+15,0],[mo.h+20,0],[W.dur,16]]),0,key(u,[[mo.h+5,0],[mo.h+10,-S0*12*Math.abs(o[0])],[mo.h+15,0]])];
     if(u>=mo.h+17)for(const m of s.subs)if(!n2||m==n||m==n2)s[m].old=mA(T(sub(pos,over)),mv(m,...falls(m)));}
    const A=mA(T(pos),turn([0,0,0],[...tilt])),hook=u<mo.h+1.5?n:u>mo.h+15?'old':null,tgt=hook=='old'?[[lie[0]-3.2,lie[1]+(/^arm/.test(n)?4:n=='head'?4:1.5),lie[2]],[lie[0]+3.2,lie[1]+(/^arm/.test(n)?4:n=='head'?4:1.5),lie[2]]].map(p=>add(p,sub(pos,over))):(/^arm/.test(n)?[[c[0]-2.6,48,0],[c[0]+2.6,48,0]]:n=='chest'?[[-5,41.5,-7.3],[5,41.5,-7.3]]:n=='head'?[[-3,54,-2],[3,54,-2]]:[[-6,17,c[2]+zs*3.5],[6,17,c[2]+zs*3.5]]).map(p=>add(p,add(a,bob)));
    out.push(...place(K.drone,A));for(const x of [-1,1])for(const z of [-1,1])out.push(...place(K['fan'+(x*z>0?0:1)],mA(A,T([x*9,.6,z*5]),turn([0,0,0],[0,(u*97*x+40*z)%360,0]))));
    for(const k of [0,1]){const base=pt(A,[k?2.4:-2.4,-2.2,0]);if(hook){const e=tgt[k];if(n=='chest'&&hook!='old'||n2&&hook!='old'){const m=[e[0],e[1]>base[1]?e[1]:base[1],base[2]],top=[e[0],base[1],base[2]];strutW(base,top,1.3,1.3,out);strutW(top,e,1.3,1.3,out)}else strutW(base,e,1.3,1.3,out);out.push(...place(G.car,mA(T(e))))}else{const e=pt(A,[k?3.2:-3.2,-6,0]);strutW(base,e,1.3,1.3,out);out.push(...place(G.car,mA(T(e))))}}
    X.fans=(X.fans||[]).concat({A,u});sp.push([pos[0],pos[2],7,5,.4*Math.max(0,1-pos[1]/90)])}}
  let open=s.subs.some(n=>{const z=s[n];return!(z.old===I4||z.neu===I4)||u>=mo.o&&u<mo.h});
  for(const n of s.subs){const z=s[n];if(z.old&&z.old!=='gone')draw(P[n].old,z.old===I4?null:z.old);if(z.neu)draw(P[n].f,z.neu===I4?null:z.neu);for(const m of [z.old,z.neu])if(m&&m!==I4){const p=pt(m,P[n].c);sp.push([p[0],p[2],3.5,3.5,.4*Math.max(0,1-p[1]/50)])}}
  if(open)(s.n=='legs'?['leg_r','leg_l']:[s.n]).forEach(inner);
  // ---- way 1: what the two claws do
  if(w==1)for(const q in GRIP[s.n]){const [n,g,f,x,gap]=GRIP[s.n][q],sg=q=='r'?1:-1;if(u<-3||u>=mo.h+9)continue;const on=m=>{const a=m===I4||!m?T([0,0,0]):m;return{p:pt(a,g),f:ap(a.R,f),g:ap(a.R,x),gap,pole:[sg*1,.2,-.5]}},home={p:pt(POD,[sg*15,82,-16]),f:[0,-1,.01],g:[0,0,1],gap:1.5,pole:[sg,.5,-.2]},e=ROUTE(n)[ROUTE(n).length-1][1],blendH=(a,b,k,wide)=>({p:lerp(a.p,b.p,k).map((v,i)=>v+(i==0?sg*wide*Math.sin(k*Math.PI):0)),f:nz(lerp(a.f,b.f,k).map((v,i)=>v+.01*(i+1))),g:nz(lerp(a.g,b.g,k).map((v,i)=>v+.006*(i+1))),gap:a.gap+(b.gap-a.gap)*k+2*Math.sin(k*Math.PI),pole:lerp(a.pole,b.pole,k)});
    let h;if(u<12)h=blendH(home,on(null),E.io(cl((u+3)/14)),9);else if(u<31)h=on(s[n].old);else if(u<38){const a=on(mv(n,e));a.p=add(a.p,[sg*1.5,0,0]);a.gap+=1.6*Math.sin((u-31)/7*Math.PI);h=a;if(u<33)h.p=add(h.p,[0,1.5*Math.sin((u-31)*1.5),2*Math.sin((u-31)/2*Math.PI)])}else if(u<mo.h+1)h=on(s[n].neu);else h=blendH(on(null),home,E.io(cl((u-mo.h-1)/8)),6);hands[q]=h}
 }
 if(w==1&&X.seen)for(const [q,s] of [['r',1],['l',-1]])robot(out,POD,q,s,hands[q]||{p:pt(POD,[s*15,82,-16]),f:[0,-1,.01],g:[0,0,1],gap:1.5,pole:[s,.5,-.2]});
 // ---- way 2: the rams
 if(X.ram){const by={};for(const r of X.ram){const k=/^leg/.test(r.n)?r.n.slice(0,4):r.n;if(r.u>=0&&r.u<W.dur&&!by[k])by[k]=r}for(const k in by){const r=by[k],{u,o,L,n}=r,legs=/^leg/.test(k),c=legs?[0,r.c[1],r.c[2]]:r.c,reach=/^arm/.test(k)?6.5:k=='chest'?3:k=='head'?6.5:4.4,bx=add(c,mul(o,L+reach+3.5)),mid=add(c,mul(o,L+2)),hx=Math.abs(o[0])?10.5:k=='chest'?10.5:legs?13.5:8.5,hz=Math.abs(o[0])?8:k=='head'?9.5:legs?8.5:8.5;
   const pop=key(u,[[0,0],[3,1,'out'],[mo.h+6,1],[W.dur,0]]),op=key(u,[[3,0],[8,1,'io'],[mo.h+5,1],[mo.h+10,0]]),y=2.2*pop;if(pop<=.01)continue;
   // the hole: black inside, a striped collar round it
   const q=box(mid[0]-hx,-.1,mid[2]-hz,mid[0]+hx,.12,mid[2]+hz,'dark',()=>[10,10,13]);out.push(...q);for(const sx of [-1,1])out.push(...box(mid[0]+sx*hx-1.4,0,mid[2]-hz-1.4,mid[0]+sx*hx+1.4,y+.15,mid[2]+hz+1.4,'red',stripe));for(const sz of [-1,1])out.push(...box(mid[0]-hx,0,mid[2]+sz*hz-1.4,mid[0]+hx,y+.15,mid[2]+sz*hz+1.4,'red'));
   for(const sx of [-1,1]){const pv=[mid[0]+sx*hx,y,mid[2]],lid=box(Math.min(pv[0],mid[0]),y-.1,mid[2]-hz,Math.max(pv[0],mid[0]),y+.7,mid[2]+hz,'red',(n,p,e)=>e?[92,10,14]:Math.abs(p[2]-mid[2])<1.2?[238,186,18]:undefined);out.push(...place(lid,turn(pv,[0,0,-sx*(sx*o[0]<0?84:172)*op])))}
   fx.push(['dust',u,[mid[0],0,mid[2]],10,.55]);
   // column, boom, pads
   const empty=u<15||u>=mo.h,rise=u<15?E.out(cl((u-6)/7)):u>=mo.h?1-E.in(cl((u-mo.h-3)/8)):1,hgt=u<15||u>=mo.h?(c[1]+2)*rise-2:c[1]+r.y+r.D*r.sink,near=u<15?1-E.io(cl((u-11)/4)):u>=mo.h?E.io(cl((u-mo.h-.5)/4)):r.A,tip=add(add(c,mul(o,reach+L*near)),[0,hgt-c[1],0]),foot=[bx[0],-6,bx[2]],head=[bx[0],hgt+1.5,bx[2]];
   if(hgt>-5){for(const [wd,fr] of [[5.2,.4],[4,.72],[2.8,1]])strutW(foot,[bx[0],-6+(head[1]+6)*fr,bx[2]],wd,wd,out);out.push(...box(bx[0]-3,hgt-2,bx[2]-3,bx[0]+3,hgt+2.4,bx[2]+3,'gold'));strutW([bx[0],hgt,bx[2]],tip,2.6,2.6,out);
    const side=Math.abs(o[0])?[0,0,1]:[1,0,0],hw=legs?6:k=='chest'?8.6:3.6,dir=mul(o,-1);strutW(add(tip,mul(side,-hw)),add(tip,mul(side,hw)),2,2,out);for(const g of [-1,1]){const a=add(tip,mul(side,g*hw)),ext=k=='chest'?4.5:legs?1.4:k=='head'?3:3.4;strutW(a,add(a,mul(dir,ext)),1.7,2.6,out);out.push(...place(G.car,T(a)))}}}}
 // ---- the fixed body
 {const hurtBody=t<start(w,2)+mo.h;draw(hurtBody?P.body.old:P.body.f,null)}
 for(const q of ['r','l']){const f=bn['foot_'+q],p=pt(f,[q=='r'?6:-6,0,-2]);sp.push([p[0],p[2],3,6,.55])}
 X.shake=shake;X.bn=bn;X.label=(sw.filter(s=>s.u>=-4&&s.u<(WAYS[w].step)).pop()||{label:t<20?'':''}).label;X.cur=sw.findIndex(s=>s.u<W.step-6);return X}
const I4={home:1};
// ---- sparks, smoke, flames, dust: small square pixels
const FI=[[255,236,150],[255,176,52],[236,104,28],[150,56,24]];
function effects(w,t,X,cam){const out=[],rn=hash,put=(p,s,c)=>{if(s>.05&&p[1]>-.3)out.push({c:p,n:cam.f.map(v=>-v),U:cam.r,V:cam.u,hu:s/2,hv:s/2,tex:SF.dot1(c),x:0,y:0,w:1,h:1,b:{fx:1},flat:1})},seed=s=>[...String(s)].reduce((a,c)=>a*31+c.charCodeAt(0)|0,7)%997;
 const flame=(p,dir,k,z,sd)=>{for(let j=0;j<10;j++){const a=((j+t*2.3)%10)/10,e=7*a*k;put([0,1,2].map(i=>p[i]+dir[i]*e+(rn(j+sd,i,Math.floor(t*2))-.5)*1.4*(.4+a)),z*(1-a*.6),FI[Math.min(3,Math.floor(a*4))])}};
 for(const [k,d,c,s,id] of X.fx){const h=seed(id||c.join());
  if(k=='spark')for(let i=0;i<14*s;i++){const life=4+6*rn(i,h,1);if(d>life)continue;const an=rn(i,h,2)*6.283,v=.5+1.4*rn(i,h,3),e=d/life,o=/^arm/.test(id)?[sideOf(id.replace(/h$/,'')),0,0]:/^head/.test(id)?[0,1,0]:/^legB/.test(id)?[0,0,1]:[0,0,-1];const a=Math.cos(an)*v*d*.7,b=Math.sin(an)*v*d*.7;put([c[0]+o[0]*(7+v*d*.5)+(o[0]?0:a),c[1]+(o[1]?-5+v*d*.2:b)+.3*d-.09*d*d,c[2]+o[2]*(5+v*d*.5)+(o[2]?0:o[0]?a:b)],.8*(1-e*.6),FI[Math.min(2,Math.floor(e*3))])}
  if(k=='smoke')for(let i=0;i<5;i++){const a=((t/26+i/5+h*.13)%1);put([c[0]+(rn(i,h,4)-.5)*6+a*2,c[1]+a*16,c[2]+(rn(i,h,5)-.5)*4+a*3],2*(.35+a)*(1-a)*1.5,a<.4?[62,62,68]:[104,104,112])}
  if(k=='dust'){const m=s>20?70:30;for(let i=0;i<m;i++){const life=8+9*rn(i,h,6);if(d<0||d>life)continue;const an=(i+rn(i,h,7))/m*6.283,e=d/life,q=s+(s>20?28:9)*(1-(1-e)**3)*(.5+.5*rn(i,h,8));put([c[0]+Math.cos(an)*q,.8+rn(i,h,9)*4*(1-(1-e)**2),c[2]+Math.sin(an)*q*.8],(s>20?2.8:1.8)*(1-e)*(.6+.6*rn(i,h,10)),rn(i,h,11)>.5?[182,184,190]:[156,158,164])}}}
 if(X.jet>.02)for(const x of [-24,24])for(const z of [-6,10])for(let j=0;j<16;j++){const a=((j+t*2.3)%16)/16,e=pt(X.POD,[x,0,z]),y=e[1]-a*13*X.jet;put([e[0]+(rn(j,x,Math.floor(t*2))-.5)*3*(.5+a),Math.max(.5,y),e[2]+(rn(j,z,Math.floor(t*2))-.5)*3*(.5+a)],2.6*(1-a*.6),FI[Math.min(3,Math.floor(a*4))])}
 for(const f of X.fly||[]){const c=P[f.n].c,low=/^arm/.test(f.n)?-17:/^leg/.test(f.n)?-13:-6,dn=ap(f.m.R,[0,-1,0]);for(const x of [-2.6,2.6])flame(pt(f.m,add(c,[x,low,0])),dn,f.k,1.7,f.n.length*7+x*3);if(f.push)for(const x of [-2,2])flame(pt(f.m,add(c,add(mul(f.push,/^arm/.test(f.n)?6:5),Math.abs(f.push[0])?[0,0,x]:[x,0,0]))),f.push,1.1,1.5,x+9);if(f.bad)for(let i=0;i<6;i++){const a=((t/12+i/6)%1),p=pt(f.m,c);put([p[0]+(rn(i,3,4)-.5)*5,p[1]-a*9,p[2]+a*4],2.4*(1-a)*(.5+a),[70,70,76])}}
 return out}
// ---- the cameras: one slow round, closer to the part in hand
const VIEW={arm_r:[-38,9,104,[9,34,2]],arm_l:[36,9,104,[-9,34,2]],chest:[-30,10,92,[0,34,-4]],legs:[-46,11,100,[0,24,-2]],head:[-32,9,92,[0,41,0]]},WIDE=[-34,9,132,[0,36,8]];
function cam(w,t){const ks=[[0,WIDE],[WAYS[w].in-4,WIDE]];ORDER.forEach(([n],i)=>{let v=VIEW[n];const a=start(w,i);if(w==1)v=[v[0]*.95,11,v[2]*1.14,add(v[3],[0,7,5])];if(w>1&&/arm/.test(n))v=[v[0],v[1]+3,v[2]*1.12,add(v[3],[n=='arm_r'?6:-6,0,0])];if(w==3)v=[v[0],v[1]+3,v[2]*1.08,add(v[3],[0,5,0])];if(w==2&&n=='head')v=[-62,12,108,[0,38,8]];if(w==3&&n=='head')v=[-24,10,112,[8,38,0]];if(w==3&&n=='legs')v=[-62,13,122,[0,26,0]];if(w==4&&n=='legs')v=[-56,10,110,[0,26,0]];if(w==2&&n=='legs')v=[-60,13,112,[0,20,0]];ks.push([a+10,v],[a+WAYS[w].step-8,[v[0]+(v[0]<0?5:-5),v[1],v[2]*.96,v[3]]])});const e=start(w,4)+WAYS[w].dur;ks.push([e+4,[ -30,9,w==1?132:112,[0,w==1?38:31,0]]]);
 const g=f=>key(t,ks.map(([a,v])=>[a,f(v),'io']));return{yaw:g(v=>v[0]),pitch:g(v=>v[1]),w:g(v=>v[2]),at:[0,1,2].map(i=>g(v=>v[3][i]))}}
function shot(w,t,Wd,H0,o={}){const kb=Wd>700?3:Wd>400?2:1,H=o.plain?H0:H0-30*kb;const X=state(w,t),c=cam(w,t);if(o.yaw!=null)c.yaw=+o.yaw;let sx=0,sy=0;if(!o.calm)for(const [d,k] of X.shake){const a=.5*k*Math.exp(-d*.45);sx+=a*Math.sin(d*4.1);sy+=a*Math.cos(d*5.3)}
 const cm=R.camera({yaw:c.yaw,pitch:c.pitch,at:[c.at[0]+sx,c.at[1]+sy,c.at[2]],scale:Wd*2/c.w,dist:c.w*2.5}),im=R.image(Wd*2,H*2);SF.raster(im,cm,[...X.out,...effects(w,t,X,cm),...SF.floor]);SF.shadows(im,cm,X.sp);let h=R.half(im);
 if(!o.plain){const k=kb,g=R.image(Wd,H0);for(let i=0;i<Wd*30*k*3;i++)g.px[i]=i%3==2?242:236;R.blit(g,h,0,30*k);h=g;R.text(h,WAYS[w].name,Wd/2,8*k,k,[24,28,36],1);if(X.label)R.text(h,X.label,Wd/2,19*k,k,[176,20,24],1)}return h}
module.exports={state,shot,LEN,WAYS,MO,start,P,IN,ORDER,GRIP,SPARE,ROUTE,smooth,mv,Z1};
if(require.main===module){const [mode,...a]=process.argv.slice(2),JN=+(process.env.JOBS||1);
 const run=(w,ts,W,H,yaw)=>{const N=Math.min(JN,ts.length),fr=new Array(ts.length);return Promise.all([...Array(N).keys()].map(k=>new Promise((ok,bad)=>{const idx=ts.map((_,i)=>i).filter(i=>i%N==k),f=path.join(TMP,'way_'+process.pid+'_'+k+'.json');fs.writeFileSync(f,JSON.stringify(idx.map(i=>ts[i])));const p=cp.spawn(process.execPath,[__filename,'part',w,f,W,H,yaw??''],{stdio:['ignore','pipe','inherit']}),b=[];p.stdout.on('data',d=>b.push(d));p.on('close',c=>{fs.unlinkSync(f);if(c)return bad(new Error('helper '+c));const all=Buffer.concat(b),z=W*H*3;idx.forEach((i,j)=>fr[i]=all.subarray(j*z,(j+1)*z));ok()})}))).then(()=>fr)};
 const sheet=(fr,ts,W,H,cols,file)=>{const im=R.image(W*cols,H*Math.ceil(ts.length/cols));ts.forEach((t,i)=>{const x=i%cols*W,y=(i/cols|0)*H;R.blit(im,{w:W,h:H,px:fr[i]},x,y);R.text(im,(t/20).toFixed(1)+' S',x+6,y+H-14,1)});R.save(file,im)};
 const shrink=(b,W,H,k)=>{const w=W/k|0,h=H/k|0,o=new Uint8Array(w*h*3);for(let y=0;y<h;y++)for(let x=0;x<w;x++)for(let c=0;c<3;c++){let s=0;for(let j=0;j<k;j++)for(let i=0;i<k;i++)s+=b[((y*k+j)*W+x*k+i)*3+c];o[(y*w+x)*3+c]=s/k/k}return o};
 const enc=(fr,W,H,fps,file)=>new Promise(ok=>{const ff=cp.spawn(R.FF,['-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',W+'x'+H,'-r',String(fps),'-i','-','-pix_fmt','yuv420p','-threads','2','-c:v','libx264','-crf','19','-movflags','+faststart',file],{stdio:['pipe','inherit','inherit']});(async()=>{for(const f of fr)if(!ff.stdin.write(f))await new Promise(k=>ff.stdin.once('drain',k));ff.stdin.end()})();ff.on('exit',c=>{console.log(path.basename(file),c,fr.length,'frames',(fr.length/fps).toFixed(1)+'s',fs.statSync(file).size>>10,'KB');ok()})});
 (async()=>{if(mode=='part'){const [w,f,W,H,yaw]=a;for(const t of JSON.parse(fs.readFileSync(f))){const s=shot(+w,t,+W,+H,yaw?{yaw}:{});if(!process.stdout.write(Buffer.from(s.px)))await new Promise(k=>process.stdout.once('drain',k))}}
  if(mode=='still'){const [w,f,W,H,c,l,yaw]=a,ts=l.split(',').map(Number);sheet(await run(w,ts,+W,+H,yaw),ts,+W,+H,+c,f)}
  if(mode=='film'){const w=+a[0],W=840,H=840,FPS=30,ts=Array.from({length:Math.floor(LEN(w)*FPS/20)},(_,i)=>i*20/FPS),fr=await run(w,ts,W,H),n=['','11_parts_way_1_workshop_pod','12_parts_way_2_ground_rams','13_parts_way_3_carrier_drone','14_parts_way_4_fly_in'][w];await enc(fr,W,H,FPS,path.join(OUT,n+'.mp4'));
   const at=w==1?[0,6,13,24,34,45,54,62]:w==2?[0,9,16,26,40,50,58,68]:w==3?[0,9,16,26,37,48,58,70]:[0,8,14,20,27,31,35,40],pk=ORDER.flatMap((_,i)=>at.map(u=>start(w,i)+u)).map(t=>Math.min(ts.length-1,Math.round(t*FPS/20)));sheet(pk.map(i=>shrink(fr[i],W,H,3)),pk.map(i=>ts[i]),W/3,H/3,8,path.join(OUT,n+'_sheet.png'))}
 })().catch(e=>{console.error(e);process.exit(1)})}
