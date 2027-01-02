// Bakes the approved suit-up for the mod: assets/projecthero/hulkbuster_1/workshop.bin + textures/armor/hulkbuster_1_build(.png|_glowmask.png), read by WorkshopClip.
// node export_workshop.js      Preview: right = +x, units of .9/16 block. Clip: right = -x, 1/16 block, origin = the pilot's feet.
const fs=require('fs'),path=require('path'),S=require('./suitup.js'),BA=require('./bare.js'),{Q,C,LEN,HITS,PLATE,ZS,HANG,key,E,cl}=S,{R,M,PW,cut,G,LIMB,pt,mA,T,PZ,LIFT}=Q,K=.9;require('os').setPriority(10);
const AT=R.atlas(),RES=path.join(__dirname,'../../../src/main/resources/assets/projecthero');
const W=require('./clipfile.js').make({suit:AT,AW:512,AH:512,name:'hulkbuster_1_build'});
// ---- shapes, made the first time they are needed
const NAME=n=>n.replace(/^pod_/,'shoulder_').replace('cheek','helmS').replace('face','visor');// (in the game "pod_" = the workshop's; helm*, visor = not drawn round the lens)
const variant=(n,open)=>{const ways=new Set();for(const f of PW[n])for(const [,w] of f.way||[])for(const q of w){if(open.includes(q))ways.add(q);if(q.startsWith('leg')&&open.includes('in_'+q)&&!/^(thigh|shin|foot)/.test(f.b.bone))ways.add('in_'+q)}return[...ways].sort()};
function pieceShape(n,open,off){const v=variant(n,open),glows=PW[n].some(f=>f.tex.glow&&f.tex.glow.some((x,i)=>i%4==3&&x>128)),name=NAME(n)+(v.length?'@'+v.join('+'):'')+(glows&&!off?'@on':'');
 return W.shape(name,()=>W.masked(cut(n,v),n,glows&&!off?3:n=='face'?0:1))}
const podShape=n=>W.shape('pod_'+n,()=>W.plain(G[n]));
const bones={};for(const g of AT.faces)if(g.solid)(bones[g.q.bone]=bones[g.q.bone]||[]).push(g);
const suitShape=b=>W.shape('suit_'+b,()=>W.sides(bones[b],b=='head'?0:1));
for(const b in bones)suitShape(b);
// ---- one moment
const I=[[1,0,0],[0,1,0],[0,0,1]],inv=a=>({R:[0,1,2].map(i=>[0,1,2].map(j=>a.R[j][i])),t:[0,1,2].map(i=>-[0,1,2].reduce((s,j)=>s+a.R[j][i]*a.t[j],0))}),sc=(R,s)=>R.map(r=>r.map((v,j)=>v*s[j]));
const EYE=25.9/K,WORN=1.62*1.45*16/K;
function sample(s,t,visor,end,lights){const o=new Map(),put=(k,sh,a)=>{if(o.has(k))throw new Error('twice '+k+' at '+t);o.set(k,[sh,W.flat(a)])};
 for(const i of s.inst){if(i[0]=='pod')put('pod_'+i[1],podShape(i[3]),i[2]);else{const sh=pieceShape(i[1],i[3],i[4]);put(sh,sh,i[2])}}
 let eye;
 if(s.closed){const bn=R.bonesAt(s.pose);for(const b in bones)put('suit_'+b,'suit_'+b,mA(s.root,bn[b]));const u=E.io(cl((t-visor)/(end-visor)));eye=pt(mA(s.root,bn.chest),[0,(LIFT+EYE)*(1-u)+WORN*u,PZ*(1-u)])}
 else{const L=s.limb,b=inv(L.body);put('~pilot','~',L.body);eye=pt(L.body,[0,EYE,0]);if(!s.gone.body)put('~body','~',{R:I,t:[0,0,0]});
  for(const k of ['head','arm_r','arm_l','leg_r','leg_l'])if(!s.gone[k]){const m=mA(b,L[k]),q=k.slice(-1);// a leg shut in its armour: only the top of it still shows
   put('~'+k,'~',{R:sc(m.R,k=='head'?[s.headScale,s.headScale,s.headScale]:k.startsWith('leg')&&s.shutLeg[q]?[1,.55,1]:[1,1,1]),t:m.t})}}
 put('~eye','~',{R:I,t:eye});o.lights=lights(s,t);return o}
const flick=(t,t0)=>t<t0?0:t<t0+1?.9:t<t0+1.8?.2:1;
const main=(s,t)=>[t<C.eyes?0:t<C.eyes+1?1:t<C.eyes+2?0:1,flick(t,C.face),t>C.door+3&&(t<C.door+4||t>C.door+5)&&t<C.go+8?1:0],small=(s,t)=>[s.eyes,flick(t,BA.B.light),0];
const pod=o=>t=>{const s=S.state(t,o);s.shutLeg={r:t>=C.legR-1,l:t>=C.legL-1};return s};
// ---- what is heard, and where
const Z=ZS,H=HANG,cues=air=>[[3,'pod_in',[0,70,45],1],[C.slam,air?'dock':'slam',[0,0,Z],1],[C.door,'servo',[0,45,20],.8],[C.reach-1,'servo',[0,40,12],.6],[C.grip,'clamp',[0,24,2],.9],[C.grip+2,'lift',[0,30,14],.8],[C.seat,'lock',[0,36,Z],1],[C.legR,'clank',[6,24,Z-4],.8],[C.legL,'clank',[-6,24,Z-4],.8],[C.chest,'heavy',[0,46,Z-5],1],[C.armR,'clank',[13,46,Z-4],.7],[C.armL,'clank',[-13,46,Z-4],.7],[C.ram-5,'servo',[0,36,14],.7],[C.ram,'ratchet',[0,38,14],.9],[C.lock,'lock',[0,38,18],.9],
 ...PLATE.map(([n,t,y,x])=>[t,'plate',[x*(n.endsWith('_l')?-2:2),y+H,Z-7],/pec/.test(n)?.9:.6]),[C.helmB-9,'helmet',[0,60,Z+4],.8],[C.cheek,'plate',[0,54,Z],.7],[C.podR-9,'servo',[13,70,Z],.6],[C.podR,'heavy',[13,52,Z],.9],[C.podL,'heavy',[-13,52,Z],.9],[C.face,'faceplate',[0,54,Z-9],1],[C.eyes,'power',[0,44,Z-8],1],[C.free,'release',[0,50,Z+5],.8],...(air?[[C.free+2,'jet',[0,24,18],.7]]:[[C.land,'step',[0,0,Z],1],[C.s1,'step',[6,0,Z/2],.8],[C.s2,'step',[-6,0,0],.8],[C.s3,'step',[6,0,0],.6]]),[C.go,'servo',[0,50,Z+5],.7],[C.go+5,'pod_out',[0,40,60],1]];
const bare=[[1,'lift',[0,22,8],.5],...BA.HITS.map(([t,p,k])=>[t,k>.4?'heavy':k>.3?'lock':'plate',p,k>.4?.7:.6]),[46,'helmet',[0,58,5],.7],[BA.B.visor,'faceplate',[0,46,-9],1],[BA.B.light,'power',[0,36,-7],1]];
const airHits=HITS.filter(h=>h[3]!='step').map(h=>h[3]=='slam'?[h[0],[0,24,Z+6],.3,'clank']:h),beat={visor:C.face,light:C.face+1,eyes:C.eyes,end:C.end};
W.clip('ground',t=>sample(pod({})(t),t,C.face,C.end,main),LEN,beat,HITS,cues(0));
W.clip('air',t=>sample(pod({air:1})(t),t,C.face,C.end,main),LEN,beat,airHits,cues(1));
W.clip('hover',t=>sample(pod({hover:1})(t),t,C.face,C.end,main),LEN,beat,airHits,cues(1));
W.clip('bare',t=>sample(BA.state(t),t,BA.B.visor,BA.B.end,small),BA.B.end,BA.B,BA.HITS,bare);
W.write(path.join(RES,'hulkbuster_1/workshop.bin'),path.join(RES,'textures/armor/hulkbuster_1_build'));
module.exports={W};
