// Ground suit-up. Order of today's one: boots and leg frames slam down behind him, leg plates, belt, the back on its own thrusters, he is lifted in,
// belly, chest, shoulders, arms, fists, helmet, face last. state(t), t in ticks (20 a second)
const A=require('./anim.js'),{P,M,K,D,cl,E,key,knock,mid,flight,flap,link,block,pilot}=A,{pt,mA,T,ID,about,turn,rot,axisRot,addv,sub,mulv,len,lerp,nrm}=K,{PIECE,BONE}=M;
const Z0=21,FEET=25.5,PZ=-.6,Q=['_r','_l'];
const B={bootR:17,bootL:22,un:24,frR:28.5,frL:30,shinB:37,shinF:39.5,shinO:42,knee:45,thB:47.5,thF:51,thO:53.5,belt:58.5,back:69,clamp:80,seated:98,b3:102,b2:104.5,b1:107,beltF:110,chR:116.5,chL:119.5,reac:125,towR:129,towL:131,armR:137,armL:141,pTR:143,pTL:146,foR:149,foL:153,plates:154,cuff:161,fistR:164.5,fistL:167.5,down:172,helmB:172,helmS:175.5,crown:179,face:186,eyes:190,lamps:192,clench:198,stepR:205,stamp:212,end:222},LEN=226,RATE=1.05;
const X=[1,0,0],Y=[0,1,0],Z=[0,0,1],HITS=[],hit=(t,n,k,kind='clank')=>HITS.push({t,n,k,kind});
// piece -> [ticks it lands, flight, flap]
const TB={},put=(names,o)=>{for(const n of names)TB[n]={...o,c:o.c||mid(names)}};
Q.forEach((q,i)=>{const s=i?-1:1,g=a=>a+i*1.7,foot=i?B.bootL:B.bootR,fr=i?B.frL:B.frR;
 const boot={t:foot,from:[s*50,330,110],hov:[s*2.2,15,5],fly:13,hang:0,go:.9};
 put(['footC'+q,'footT'+q,'sole'+q,'shinC'+q],{f:boot});put(['toeO'+q],{f:boot,fl:{t:B.un+i*1.5,p:[s*9.6,4,0],ax:Z,deg:s*95}});put(['toeI'+q],{f:boot,fl:{t:B.un+1+i*1.5,p:[s*4.7,4,0],ax:Z,deg:-s*48}});put(['heel'+q],{f:boot});
 put(['thighC'+q],{f:boot,fl:{t:fr,p:[s*6,16.4,3.6],ax:X,deg:158,d:5}});hit(foot,'footC'+q,1,'slam');hit(B.un+i*1.5,'toeO'+q,.25);hit(fr,'thighC'+q,.35);
 const pl=(n,t,hov,from,spin,cock,fl)=>{put([n+q],{f:{t,from:[s*from[0],from[1],from[2]],hov:[s*hov[0],hov[1],hov[2]],spin,cock,fly:11,hang:2.6,go:2},fl});hit(t,n+q,.25)};
 pl('shinB',g(B.shinB),[1,0,8],[90,150,120],[X,-320],[X,14]);pl('shinF',g(B.shinF),[1.5,0,-8],[140,120,-40],[X,300],[X,-16]);pl('shinO',g(B.shinO),[8,0,0],[170,90,30],[Y,s*300],[Z,-s*16]);
 pl('knee',g(B.knee)-3,[4,1,-6.5],[180,110,-10],[X,360],[X,0],{t:g(B.knee),p:[0,19,-4.4],ax:X,deg:100});
 pl('thighB',g(B.thB),[1,0,8],[90,150,120],[X,-300],[X,14]);pl('thighF',g(B.thF),[1.5,0,-8],[150,130,-30],[X,300],[X,-14]);pl('thighO',g(B.thO),[8,0,0],[170,110,40],[Y,s*300],[Z,-s*14]);
 // shoulder with upper arm: from the side, turned in like a screw
 const arm={t:i?B.armL:B.armR,from:[s*240,110,70],hov:[s*13,0,0],spin:[X,420],cock:[X,90],fly:20,hang:6,go:3.5};put(['armC','armI','armO','paulO'].map(n=>n+q),{f:arm});hit(arm.t,'armC'+q,.8);
 put(['paulT'+q],{f:{t:i?B.pTL:B.pTR,from:[s*50,260,60],hov:[s*1.5,11,0],spin:[Y,s*300],cock:[Z,-s*12],fly:13,hang:4,go:2.5}});hit(i?B.pTL:B.pTR,'paulT'+q,.5);
 // forearm: rammed up over the elbow, its plates open like petals, then clapped shut
 const fo={t:i?B.foL:B.foR,from:[s*220,-10,-60],hov:[s*4.5,-14.5,-3],spin:[Z,s*200],cock:[Y,s*80],fly:16,hang:4.5,go:3},tp=B.plates+i*3,fx=18.2;put(['foreC'+q],{f:fo});hit(fo.t,'foreC'+q,.7);
 const c=TB['foreC'+q].c;TB['foreI'+q]={f:fo,c,fl:{t:tp,p:[s*(fx-4.3),26.7,0],ax:Z,deg:s*24}};TB['foreF'+q]={f:fo,c,fl:{t:tp+1.3,p:[0,26.7,-4.9],ax:X,deg:-44}};TB['foreO'+q]={f:fo,c,fl:{t:tp+2.6,p:[s*(fx+4.3),26.7,0],ax:Z,deg:-s*50}};hit(tp,'foreI'+q,.25);hit(tp+1.3,'foreF'+q,.3);hit(tp+2.6,'foreO'+q,.35);
 put(['cuff'+q],{f:{t:B.cuff+i*2,from:[s*90,-20,-120],hov:[0,-8,0],spin:[Y,500],cock:[Y,45],fly:11,hang:2.5,go:2}});hit(B.cuff+i*2,'cuff'+q,.25);
 const ft=i?B.fistL:B.fistR;put(['fist'+q],{f:{t:ft,from:[s*160,-10,-90],hov:[0,-10,0],spin:[X,500],cock:[Y,s*90],fly:13,hang:3.5,go:2.5}});hit(ft,'fist'+q,.6);
 const tw=i?B.towL:B.towR;put(['tower'+q],{f:{t:tw,from:[s*70,220,-60],hov:[s*1,11,0],spin:[X,300],cock:[X,10],fly:13,hang:3.5,go:2.5}});hit(tw,'tower'+q,.45);
 const ch=i?B.chL:B.chR;put(['chest'+q],{f:{t:ch-5,from:[s*150,120,-130],hov:[s*5,0,-6],spin:[Y,s*330],cock:[Y,0],fly:14,hang:2.5,go:2.5},fl:{t:ch,p:[s*9.9,0,-4.9],ax:Y,deg:-s*112,d:4.5}});hit(ch,'chest'+q,.6);
 put(['helmS'+q],{f:{t:B.helmS,from:[s*160,110,-20],hov:[s*1.2,10,0],spin:[Z,s*300],cock:[Z,-s*10],fly:12,hang:3.5,go:2.5}})});hit(B.helmS,'helmS_r',.25);hit(B.helmS,'helmS_l',.25);
put(['beltB','hipcap_r','hipcap_l'],{f:{t:B.belt,from:[20,210,140],hov:[0,10,3],spin:[Y,300],cock:[X,8],fly:13,hang:3,go:2.5}});hit(B.belt,'beltB',.5);
const BACK=['back','side_r','side_l','waist','pack','jet_r','jet_l','socket_r','socket_l'];
{const f={t:B.back,path:e=>[0,170*(1-e)**1.3+11*e,230*(1-e)+15*e],hov:[0,11,15],spin:[X,0],cock:[X,-16],fly:26,hang:6,go:4},c=mid(['back','waist']);for(const n of BACK)TB[n]={f,c};
 for(const [i,q] of Q.entries())TB['lid'+q]={f,c,fl:{t:B.back+5+i,p:[0,45.6,10],ax:X,deg:-58}};hit(B.back,'back',1,'dock')}
const fr=(n,t,from,hov,spin,cock,k=.3)=>{put([n],{f:{t,from,hov,spin,cock,fly:12,hang:3,go:2.2}});hit(t,n,k)};
fr('belly3',B.b3,[60,50,-170],[0,-1,-10],[X,320],[X,14]);fr('belly2',B.b2,[-70,60,-170],[0,-1,-10],[X,-320],[X,14]);fr('belly1',B.b1,[60,80,-170],[0,-1,-10],[X,320],[X,14]);fr('beltF',B.beltF,[-60,40,-170],[0,-2,-10],[X,-320],[X,-12]);
fr('collar',112,[40,120,-150],[0,2,-9],[X,300],[X,-10],.2);fr('reactor',B.reac,[0,50,-200],[0,0,-9],[Z,720],[Z,120],.45);
put(['helmB'],{f:{t:B.helmB,from:[30,170,150],hov:[0,6,9],spin:[X,-300],cock:[X,-12],fly:12,hang:3.5,go:2.5}});hit(B.helmB,'helmB',.3);put(['crown'],{f:{t:B.crown,from:[-20,230,60],hov:[0,10,0],spin:[X,320],cock:[X,-14],fly:12,hang:3.5,go:2.5}});hit(B.crown,'crown',.35);
put(['face'],{f:{t:B.face-4.5,from:[30,130,-180],hov:[0,5,-7],spin:[X,360],cock:[X,0],fly:13,hang:2.5,go:2.5},fl:{t:B.face,p:[0,54.4,-5],ax:X,deg:84,d:4}});hit(B.face,'face',.6);hit(B.stepR,'footC_r',.6,'step');hit(B.stamp,'footC_l',1,'slam');
HITS.sort((a,b)=>a.t-b.t);
const L1=11,L2=11.7;// hip-knee, knee-ankle
function legs(p,hip,ank,out=0){ // hip and ankle heights and z; p gets thigh, shin, foot turns
 for(const [q,s] of [['r',1],['l',-1]]){const F=hip[1]-ank[q][1],Dn=hip[0]-ank[q][0],d=cl(Math.hypot(F,Dn),5,L1+L2-.01),k=Math.acos(cl((d*d-L1*L1-L2*L2)/(2*L1*L2),-1,1)),a=Math.atan2(F,Dn)+Math.atan2(L2*Math.sin(k),L1+L2*Math.cos(k)),g=180/Math.PI;p['thigh_'+q]={r:[a*g,-4*s*out,3*s*out]};p['shin_'+q]={r:[-k*g,0,0]};p['foot_'+q]={r:[-(a-k)*g-(ank[q][2]||0),0,-3*s*out]}}}
const moveOf=(n,t)=>{const e=TB[n],f=flight(t,{...e.f,c:e.c});if(!f)return null;return e.fl?mA(f,flap(t,e.fl.t,e.fl.p,e.fl.ax,e.fl.deg,e.fl.d)):f};
const LAMP={};// when each lamp lights up: from the reactor outwards
for(const n in PIECE){const c=mid([n]);LAMP[n]=n=='face'?B.eyes:n=='reactor'?B.lamps:/^jet/.test(n)?-1:B.lamps+1+Math.min(6,len(sub(c,[0,41,-8]))*.22)}
function pose(t){const p={root:{},hips:{},torso:{},head:{}};let sink=0,pit=0,rol=0;const add=(t0,a,b=0,c=0,per)=>{const k=knock(t,t0,per);sink+=a*Math.max(0,k);pit+=b*k;rol+=c*k};
 add(B.belt,.4);add(B.back,1.9,2.6,0,13);add(B.seated,.8,-2);add(B.b3,.1,.8);add(B.b1,.1,.8);add(B.chR,.4,1.4,-1);add(B.chL,.4,1.4,1);add(B.reac,.2,1.4);add(B.towR,.3,0,-.8);add(B.towL,.3,0,.8);add(B.armR,1.1,0,3.2,12);add(B.armL,1.1,0,-3.2,12);add(B.pTR,.5,0,-1.4);add(B.pTL,.5,0,1.4);add(B.foR,.4,0,-1.2);add(B.foL,.4,0,1.2);add(B.crown,.3,.6);add(B.face,.3,1.6);add(B.stepR,.9,-2);add(B.stamp,2,-3.5,0,14);
 sink+=key(t,[[B.clench-7,0],[B.clench,.8],[B.stepR-3,.5],[B.stepR,1.3],[B.stamp-4,.5],[B.stamp,1.2,'in'],[B.end,.15]]);
 const z=Z0*(1-key(t,[[B.stepR-6,0],[B.stepR,.52],[B.stamp-2,.84],[B.stamp,1,'in']]));
 const go={r:E.io(cl((t-B.stepR+7)/5.4)),l:E.io(cl((t-B.stamp+7)/5.4))},li={r:key(t,[[B.stepR-7,0],[B.stepR-2.4,3.6,'out'],[B.stepR,0,'in3']]),l:key(t,[[B.stamp-7,0],[B.stamp-2.4,5,'out'],[B.stamp,0,'in3']])};
 const out=key(t,[[B.stepR-6,0],[B.stamp,1]]),hy=27.6-sink,ank={};for(const q of ['r','l'])ank[q]=[4.9+li[q],Z0*(1-go[q]),li[q]>.1?8*Math.min(1,li[q]/2.5):0];legs(p,[hy,z],ank,0);
 p.hips={p:[0,-sink,0],r:[0,0,rol*.3]};for(const [q,s] of [['r',1],['l',-1]])p['thigh_'+q].r[2]=-rol*.3;
 const nod=key(t,[[B.face,0],[B.face+1.5,-10],[B.eyes-1,-10],[B.eyes+1.4,4,'out'],[B.stepR-4,0]]),lean=key(t,[[B.clench-6,0],[B.clench,-5],[B.stepR-3,-3],[B.stepR,-8],[B.stamp-4,-3],[B.stamp,-11,'in'],[B.end,-3]]);
 p.torso={r:[pit+lean,key(t,[[B.stepR-8,0],[B.stepR-1,-7],[B.stamp-1,8],[B.end,0]]),rol*.7]};p.head={r:[nod-lean-pit*.5,key(t,[[B.stepR-8,0],[B.stepR-1,7],[B.stamp-1,-8],[B.end,0]]),0]};
 const raise=key(t,[[B.clench-7,0],[B.clench-1,1],[B.stepR-3,1],[B.stepR+2,.1]]),sw=key(t,[[B.stepR-7,0],[B.stepR-1,1],[B.stamp-1,-1],[B.end,0]]);
 for(const [q,s] of [['r',1],['l',-1]]){const a=s>0?B.armR:B.armL,f=s>0?B.foR:B.foL,held=key(t,[[a+1,0],[a+5,1],[B.down-3,1],[B.down+4,0]]),pl=4*knock(t,f,10,.25),on=E.io(cl((t-a-1)/4));
  p['arm_'+q]={r:[30*raise+16*sw*-s+3*on,0,s*(17*held+5*on+pl*.5+6*knock(t,B.stamp,10,.25)+6*raise)]};p['fore_'+q]={r:[62*raise+10*on+14*Math.abs(sw),0,s*(-4*(1-held)-10*held)*on]};p['pauld_'+q]={r:[10*raise+5*sw*-s,0,s*(6*held+on)]};
  const c=knock(t,B.clench,8,.4);p['fist_'+q]={r:[6*raise+3*c,0,0]}}
 const rest=E.io(cl((t-B.stamp-3)/(B.end-B.stamp-3)));if(rest>0){const e=P.STAND;for(const n in p){if(/thigh|shin|foot|root|hips/.test(n))continue;const r=e[n]?.r||[0,0,0];p[n].r=p[n].r.map((v,i)=>v+(r[i]-v)*rest)}}
 return{p,root:T([0,0,z]),sink,z}}
function state(t){const faces=[],S={t,faces,pieces:{}},{p,root,sink,z}=pose(t),b=P.bonesAt(p),W=n=>mA(root,b[BONE[n]]);S.b=b;S.root=root;
 for(const n in TB){const m=moveOf(n,t);if(!m)continue;const a=mA(W(n),m);S.pieces[n]=a;const on=t>=LAMP[n]&&!(n=='face'&&t>B.eyes+1&&t<B.eyes+2);for(const f of D.move(PIECE[n],a))faces.push(on?f:{...f,off:1})}
 // ---- the pilot
 const walk=key(t,[[B.back+2,0],[B.clamp-1.5,1]]),rise=key(t,[[B.clamp+2,0],[B.clamp+12,1,'io5']]),draw=key(t,[[B.clamp+8.5,0],[B.seated-1,1,'io5']]),ds=B.seated-1.2,seated=t>=B.seated,pz=7.5*walk+(Z0+PZ-7.5)*draw,py=(FEET+2)*rise-2*E.in(cl((t-ds)/1.2));
 const tb=mA(root,b.torso),pa=seated?mA(tb,T([0,FEET,PZ])):T([0,py-sink*(draw>.9?1:0),pz]);S.pilotA=pa;
 const call=key(t,[[0,0],[4,1,'out'],[12,1],[16,0]]),br=key(t,[[B.bootR-2,0],[B.bootR+.5,1,'out'],[B.bootL+3,.8],[34,0]]),st=Math.sin(walk*Math.PI*4)*26*(walk>0&&walk<1?1:0),dang=key(t,[[B.clamp+1,0],[B.clamp+5,1],[B.seated-4,0]]),back=key(t,[[24,0],[29,1],[50,1],[62,.8],[70,0]]);
 const L={head:[key(t,[[0,0],[4,34],[13,26],[18,0],[B.clamp,0],[B.clamp+6,-16],[B.seated-4,0],[B.helmB-3,0]]),58*back+key(t,[[B.chR-6,0],[B.chR-2,-26],[B.chL-3,26],[B.reac,0],[B.armR-8,0],[B.armR-3,-32],[B.armR+1,-32],[B.armL-2,32],[B.armL+2,32],[B.foR-3,-30],[B.foL,26],[B.fistR,-10],[B.helmB-5,0]]),0],arm_r:[165*call+32*br,0,4+22*br+14*dang],arm_l:[32*br,0,-4-22*br-14*dang],leg_r:[st+5*dang*Math.sin(t*.5),0,0],leg_l:[-st-5*dang*Math.sin(t*.5),0,0]};
 if(draw>.3){const k=1-cl((draw-.3)/.3);for(const n in L)if(n!='head')L[n]=L[n].map(v=>v*k)}S.L=L;S.hs=1-.19*E.io(cl((t-B.helmB+12)/12));S.shut=t>=B.face;
 if(!S.shut)faces.push(...pilot(pa,L,{hs:S.hs}));
 // ---- the boom out of the back that lifts him in
 if(t>=B.back&&t<B.b1){const reach=key(t,[[B.back+1,0],[B.clamp,1]]),a=pt(tb,[0,38,4]),hold=pt(pa,[0,13.2,2.1]),tip=t<B.clamp?lerp(pt(tb,[0,37.5,2.2]),addv(hold,[0,0,1.6*(1-cl((t-B.clamp+2)/2))]),reach):hold,d=sub(tip,a),l=len(d);for(let i=0;i<3;i++){const u=i/3,v=(i+1)/3;faces.push(...link(lerp(a,tip,Math.max(0,u-.04)),lerp(a,tip,v),2.9-i*.6,2.5-i*.5,i%2?'dark':'steel',i%2?5:4))}
  const c=addv(tip,[0,0,0]),op=key(t,[[B.back+2,0],[B.back+6,1],[B.clamp-1.6,1],[B.clamp,0,'in']]),R=seated?tb.R:K.I3,o=p=>addv(c,K.ap(R,p));faces.push(...block(o([0,0,.55]),7.4,2.2,.9,'steel',4,R));for(const s of [1,-1]){const w=s*(4.25+2.6*op);faces.push(...link(o([s*3.4,0,.5]),o([w,0,.4]),1.5,1.2,'gold',4),...link(o([w,0,.6]),o([w-s*.0,0,-3.9+1.5*op]),1.5,.7,'gold',5))}}
 // ---- flames, sparks, dust
 S.fx=G=>{for(const n in TB){const e=TB[n],f=e.f;if(t>=f.t-(f.go??2.5)||e.lead)continue;const m0=S.pieces[n];if(!m0||n!=leadOf(n))continue;const w=W(n),u=q=>{const m=flight(q,{...f,c:e.c});return m&&pt(w,pt(m,e.c))};const t1=f.t-(f.go??2.5)-(f.hang??3.5);if(t<t1+1.5&&!/^back/.test(n))for(let j=1;j<16;j++){const q=u(t-j*.32);if(!q)break;const a=j/16;G.put(q.map((v,i)=>v+(A.hash(j,i,Math.floor(t*2))-.5)*1.6*a),(2.5-1.7*a)*(t>t1?1-(t-t1)/1.5:1),A.FIRE[Math.min(4,Math.floor(a*5))])}}
  const th=t>=B.back-38&&t<B.back+6?cl((B.back+6-t)/6):0;if(th>0&&S.pieces.jet_r)for(const s of [1,-1]){const a=S.pieces[s>0?'jet_r':'jet_l'];A.jet(G,pt(a,[s*5.6,36.2,11.1]),nrm(K.ap(a.R,[0,-.9,.42])),15*th,5.2*th,t+s,A.FIRE,16)}
  HITS.forEach((h,i)=>{if(t<h.t||t>h.t+20)return;const a=S.pieces[h.n];if(!a)return;const c=pt(a,TB[h.n].c);if(h.kind=='slam'||h.kind=='step'){const k=h.k;A.puff(G,t,h.t,[c[0],0,c[2]],6,9+15*k,Math.round(26+36*k),i,2.2+k);if(h.kind=='slam')A.sparks(G,t,h.t,[c[0],1,c[2]],.8,i,[0,1,0])}else A.sparks(G,t,h.t,c[2]-root.t[2]<0?addv(c,[0,0,-3.5]):c,h.k,i,[Math.sign(c[0])*.8,.2,-.6])})};
 return S}
const done=(n,t)=>TB[n]&&t>Math.max(TB[n].f.t,TB[n].fl?TB[n].fl.t:0)+1;
const LEAD={};function leadOf(n){if(LEAD[n])return LEAD[n];for(const m in TB)if(TB[m].f===TB[n].f)return LEAD[n]=m}
const CAM={front:t=>({yaw:key(t,[[0,-34],[60,-38],[100,-30],[135,-20],[170,-24],[190,-20],[222,-34]]),pitch:key(t,[[0,6],[24,9],[80,10],[172,6],[190,5],[222,8]]),w:key(t,[[0,66],[14,88],[40,80],[70,88],[100,84],[116,76],[136,96],[150,92],[170,60],[190,48],[200,76],[222,80]]),at:[0,key(t,[[0,20],[40,20],[72,34],[116,37],[150,34],[172,46],[190,48],[202,33],[222,31]]),key(t,[[0,6],[40,15],[190,17],[204,10],[222,-1]])]}),
 behind:t=>({yaw:key(t,[[0,150],[100,138],[190,150],[222,128]]),pitch:key(t,[[0,10],[222,11]]),w:key(t,[[0,92],[70,104],[120,92],[190,80],[222,92]]),at:[0,key(t,[[0,26],[90,34],[190,36],[222,32]]),key(t,[[0,12],[190,18],[222,4]])]}),
 side:()=>({yaw:-90,pitch:4,w:96,at:[0,33,14]}),straight:()=>({yaw:0,pitch:4,w:84,at:[0,32,18]}),other:()=>({yaw:40,pitch:14,w:90,at:[0,32,16]})};
const shake=t=>{let x=0,y=0;for(const h of HITS){const d=t-h.t;if(d<0||d>9||h.k<.6)continue;const a=.55*h.k*(h.kind=='slam'?1.5:.7)*Math.exp(-d*.45);x+=a*Math.sin(d*4.1+h.t);y+=a*Math.cos(d*5.3)}return[x,y]};
module.exports={pose,moveOf,LAMP,leadOf,PZ,done,state,CAM,B,LEN,RATE,HITS,TB,shake,scene:'ground'};
