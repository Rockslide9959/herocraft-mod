// The repairs on the new body: today's own pod, arms, beats and flow (scratchpad/v01811/hb2/repair.js and limb.js), with the new body's plates, joints and sizes put in.
// node repair.js bake                          -> hulkbuster_2/repair_*.json
// node repair.js sheet out.png chest|head|arm_r|arm_l|leg_r|leg_l yaw width cols t,t,...
// The old choreography stays in its own units ("rig"); suit = S * rig + o, so the whole pod is S times its old size on this bigger body.
'use strict';
const fs=require('fs'),path=require('path'),Module=require('module'),OLD=path.join(__dirname,'../../v01811/hb2'),S=1.2;
const RES=path.join(__dirname,'../../../src/main/resources/assets/projecthero/hulkbuster_2'),MESH=JSON.parse(fs.readFileSync(path.join(RES,'mesh.json')));
function load(file,env,swaps,tail){let s=fs.readFileSync(path.join(OLD,file),'utf8').replace(/\r\n/g,'\n');for(const [a,b] of swaps){if(s.split(a).length<2)throw new Error(file+': '+a);s=s.split(a).join(b)}const m=new Module(path.join(OLD,file+'#new'),module);m.filename=path.join(OLD,file);m.paths=module.paths;const was=process.env.HB2_PART;process.env.HB2_PART=env;try{m._compile(s.replace('if (require.main === module)','if (false)')+'\n'+tail,m.filename)}finally{if(was===undefined)delete process.env.HB2_PART;else process.env.HB2_PART=was}return m.exports}
const J=JSON.stringify,ap=(m,v)=>m.map(r=>r[0]*v[0]+r[1]*v[1]+r[2]*v[2]),mm=(a,b)=>a.map(r=>[0,1,2].map(j=>r[0]*b[0][j]+r[1]*b[1][j]+r[2]*b[2][j])),FL=[[-1,0,0],[0,1,0],[0,0,-1]];
const cut=(s,a,b)=>{const i=s.indexOf(a),j=s.indexOf(b,i);if(i<0||j<0)throw new Error(a);return s.slice(i,j)};
const SRC=fs.readFileSync(path.join(OLD,'repair.js'),'utf8').replace(/\r\n/g,'\n');
const ix=re=>MESH.pieces.map((p,i)=>re.test(p.n)?i:-1).filter(i=>i>=0);
// ------------------------------------------------------------------ chest and helmet
function plated(head){
 const o=head?[0,-5.85,-.2]:[0,-2.4,-2.08],ow=head?ap(FL,o):o,IN=p=>(head?ap(FL,p):p).map((v,i)=>+((v-ow[i])/S).toFixed(3)),floor=-o[1]/S;
 const P=head?{v:['face',[0,27.4,-2.05]],t:['crown',[0,29.55,-.3]],r:['helmS_l',[2.2,26.9,-.3]],l:['helmS_r',[-2.2,26.9,-.3]],b:['helmB',[0,26.9,1.5]]}:{r:['chest_r',[-3.35,22.35,-3.5]],l:['chest_l',[3.35,22.35,-3.5]],b:['belly\\d',[0,17,-1.95]],c:['reactor',[0,22.15,-5]]};
 const H=head?null:{r:[-3.6,22.6,-5.25],l:[3.6,22.6,-5.25],b:[0,17,-2.6],c:[0,22.1,-5.5]},half=head?{v:.8,t:.6,r:.7,l:.7,b:.85}:{r:1.46,l:1.46,b:.5,c:.42};
 const B2=head?[[-1.9,28.2,2.3],[1.9,28.2,2.3],[1.9,25.8,2.3],[-1.9,25.8,2.3]]:[[-5,25.2,-4.5],[-5,20.4,-4.7],[5,25.2,-4.5],[5,20.4,-4.7],[2.4,16.8,-2.6],[-2.4,16.8,-2.6]],b2=B2.map(IN),un=head?['B.un_b','B.un_b + 2','B.un_b + 4','B.un_b + 6']:['B.un_r','B.un_r + 2','B.un_l','B.un_l + 2','B.un_b','B.un_b + 2'],bk=head?'bbbb':'rrllbb';
 const sm=head?[[-2.2,25.7],[-2.2,28.4],[2.2,28.4],[2.2,25.7]]:[[-4.6,20],[-1.95,20],[-1.95,24.1],[1.95,24.1],[1.95,20],[4.6,20]],sz=head?2.6:-5.5,se=sm.slice(1).map((p,i)=>[IN([...sm[i],sz]),IN([...p,sz])]),SZ=se[0][0][2];
 const ex=load('repair.js',head?'head':'',[
  [cut(SRC,'const PLATES = ','\nfunction innerHelmet'),'const PLATES = '+J(Object.fromEntries(Object.entries(P).map(([k,v])=>[k,{bones:v[0],c:IN(v[1]),h:H&&IN(H[k])}])))+', FLAT = '+J(Object.fromEntries(Object.entries(half).map(([k,v])=>[k,floor+v])))+';'],
  [cut(SRC,'RACK = HEAD ? ',';\nconst SIDE'),'RACK = '+(head?'{ r: [[-5.5, 2.9, -2.6], [0, 0, 0]], l: [[5.5, 2.9, -2.6], [0, 0, 0]], b: [[0, 1.2, -4.9], [0, 180, 0]], t: [[0, 1.9, -6.5], [-90, 0, 0]], v: [[0, 1.6, -8], [0, 0, 0]] }':'{ r: [[-5, 5.6, -2.5], [0, 90, 0]], l: [[5, 5.6, -2.5], [0, -90, 0]], b: [[0, 3.8, -2.2], [0, 180, 0]], c: [[0, 4, -3.9], [0, 180, 0]] }')],
  ['const POD = HEAD ? [0, 31, -11.5] : [0, 7.2, -15.5]','const POD = HEAD ? [0, 31, -11.5] : [0, 7.2, -16.6]'],
  [cut(SRC,'HAND = { v:',';\nfunction heldHead'),'HAND = { v: [[-0.8, 28.6, 2.3], [0, -0.6, -0.8]], t: [[0.9, 30.25, 0], [0, -1, 0]], r: [[-2, 28.8, 0.1], [0.25, -1, 0]], l: [[2, 28.8, 0.1], [-0.25, -1, 0]], b: [[-0.5, 27.8, -2.3], [0, -0.45, 0.9]] }'],
  [cut(SRC,'const OUT = ',', HAND = '),'const OUT = { v: [0, 0, 1], t: [0, 1, 0], r: [-0.12, 1, 0], l: [0.12, 1, 0], b: [0, 0.8, -0.6] }, FAR = { v: [-12.6, 3, 2], t: [14, 3.2, 1], r: [-13.5, 3.4, -4.5], l: [13.5, 3.4, -4.5], b: [-14.5, 3.2, 1] }'],
  ["r: [[f - 2.8, [-3.4, 1.2, 0], 'io']], l: [[f - 2.8, [3.4, 1.2, 0], 'io']], b: [[f - 2.6, [0, 0.4, -2.9], 'io']]","r: [[f - 2.8, [-0.5, 5, 0], 'io']], l: [[f - 2.8, [0.5, 5, 0], 'io']], b: [[f - 2.6, [0, 4, -3], 'io']]"],
  ["[pry + 5, add(q(k === 'v' ? 1.4 : 2.6)","[pry + 5, add(q(k === 'v' ? 1.4 : 4.4)"],
  ['flat = 0.55, fall','flat = FLAT[k], fall'],
  ['p: L.affApply(a, PLATES[k].c), d: L.mv3(a.m, [0, 0, 1])','p: L.affApply(a, PLATES[k].h), d: L.mv3(a.m, [0, 0, 1])'],
  [cut(SRC,'const BOLTS = ',';\nconst STRAY'),'const BOLTS = ['+b2.map((b,i)=>`['${bk[i]}', ${J(b)}, ${un[i]}]`).join(', ')+'], BZ = 0'],
  ['p: [p[0], p[1], BZ - 0.4','p: [p[0], p[1], p[2] - 0.4'],['W3([b[0], b[1], BZ])','W3(b)'],['if (p[1] < 0.3) return;',`if (p[1] < ${floor+.3}) return;`],
  [cut(SRC,'const SEAMS = ',', SL ='),'const SEAMS = '+J(se.map(s=>s.map(p=>p.slice(0,2))))],['HEAD ? -4.6 : -2.42',String(SZ)],
  ['p: HEAD ? [0, 28.4, -3.7] : [0, 20, -1.45]','p: '+J(IN(head?[0,28,1.9]:[0,22.1,-3.4]))],
  ['HEAD ? [m * 3.1, 22.6, -2.25] : [m * 3.1, 13.4, -2.25]','HEAD ? [m * 4, 28.5, -3.1] : [m * 2.2, '+IN([0,14.4,-3.3])[1]+', '+IN([0,14.4,-3.3])[2]+']'],
 ],'Object.assign(module.exports, { DROPS, FIT, PLATES, BOLTS, STRAY });');
 const names=[...ex.R.bones.map(b=>b.name).filter(n=>!['bay','gear','seam','bolt'].includes(n)&&!(head&&n=='core')&&ex.R.quads.some(q=>q.b==n)),...ex.BOLTS.map((_,i)=>'bolt'+i)],keys=Object.keys(P),sp=p=>(head?ap(FL,p):p).map((v,i)=>S*v+o[i]);
 const at=t=>{const rec=new Map(),out=new Map();ex.scene(t,rec);for(const [n,a] of rec){if(/^(old|new)_/.test(n)){const m=head?mm(a.m,FL):a.m;out.set(n,{m,t:ap(m,o).map((v,i)=>S*a.t[i]+o[i]-v)})}else if(n=='core')out.set(n,{m:a.m,t:ap(a.m,o).map((v,i)=>S*a.t[i]+o[i]-v)});else out.set(n,{m:a.m,t:a.t.map((v,i)=>S*v+o[i])})}return out};
 return{id:head?'head':'chest',B:ex.B,at,names,rig:n=>ex.R.quads.filter(q=>q.b==n.replace(/^bolt\d$/,'bolt')).map(q=>({...q,p:q.p.map(p=>n=='core'?sp(p):p.map(v=>v*S))})),M:ex.R,plates:Object.fromEntries(keys.map(k=>[k,ix(new RegExp('^'+P[k][0]+'$'))])),olds:keys,news:keys,drops:ex.DROPS,
  seams:sm.slice(1).map((p,i)=>[...sm[i],sz,...p,sz]),out:[0,0,head?1:-1],core:head?'core_head':'core_torso',
  bursts:[...ex.BOLTS.map(([,p,t])=>[t,...sp(p),9,0]),...keys.flatMap(k=>[[ex.DROPS[k][0]+5,...P[k][1],30,0],[ex.FIT[k][1],...P[k][1],24,0]]),...ex.STRAY.map(([t,x,y])=>[t,...sp([x,y,head?-2.4:-1.8]),t>30?12:16,t>30?1:0])]}}
// ------------------------------------------------------------------ arms and legs
const LS=fs.readFileSync(path.join(OLD,'limb.js'),'utf8').replace(/\r\n/g,'\n'),OPEN={arm:{paulT:[0,5,[.5,1.9,0]],paulO:[1,5,[1.3,.2,0]],foreF:[3,4,[0,0,-1.2]],cuff:[4,4,[0,-.5,0]]},leg:{knee:[0,5,[0,.5,-1.7]],thighF:[2,5,[0,0,-1.5]],thighB:[3,5,[0,0,1.5]],shinB:[5,5,[0,0,1.5]]}};
function limbed(what){const [kind,q]=what.split('_'),arm=kind=='arm',sd=q=='r'?-1:1,O=arm?[0,-2.4,-1.74]:[0,-13.2,1.26],floor=-O[1]/S,C=arm?[0,17.5,-7.2]:[0,17.25,-4.13],HL=arm?7.4:6.25,th=arm?3.5:3.9;
 const ex=load('limb.js','',[
  [cut(LS,'const c = arm ? ',';\n'),`const c = ${J(C)}, jt = [0, 22, -4.3], HA = ${arm?'[0, 17.4, -10.6]':'[0, 19.8, -6.5]'}, HB = ${arm?'[0, 14.7, -10.6]':'[0, 16, -6.85]'}, POD = ${arm?'[0, 10.6, -19]':'[0, 17.6, -15.6]'}, BOLTS = ${arm?'[[-1.3, 23], [1.3, 23], [0, 21.4]]':'[[-1.3, 22.4], [1.3, 22.4], [0, 21.5]]'}, BZ = ${arm?-10:-6.5}, axis = 2`],
  ['arm = kind === \'arm\'','arm = true, ARM = '+arm],
  [cut(LS,'const NAMES = ',';\n'),'const NAMES = []'],
  ["[B.hook, [0, -0.6, -5]], [B.plug - 5, [0, 0, -3.2], 'io'], [B.plug - 3, [0, 0, -3.2]]",arm?"[B.hook, [0, -0.6, -3.6]], [B.plug - 5, [0, 0, -2.6], 'io'], [B.plug - 3, [0, 0, -2.6]]":"[B.hook, [0, 0.5, -3.8]], [B.plug - 5, [0, 0.4, -2.6], 'io'], [B.plug - 3, [0, 0.4, -2.6]]"],
  ['turnBy = arm ? 38 : 30','turnBy = '+(arm?'m * 38':'m * 24')],
  ["[0, -0.15 * t, 0]); const y0 = c[1] - 0.45, G0 = 0.105, flat = 2.1",arm?`[0, -0.15 * t, 0]); const y0 = c[1] - 0.45, G0 = 0.105, flat = ${floor+th}`:`[0, 0, 0]); const y0 = c[1], G0 = 0.105, flat = ${floor+th}`],
  ['if (!arm) y = Math.max(y, flat + 3.9 * Math.cos(tilt * Math.PI / 180) * (bb > 0 ? 1 : 1));',`{ const a = tilt * Math.PI / 180; y = Math.max(y, ${floor} + ${HL} * Math.cos(a) + ${th} * Math.sin(a)); }`],
  ['(arm ? 0.55 : 0.95) * go, 0, -(arm ? 0.35 : 0.55) * go','-m * (ARM ? 0.55 : 1.25) * go, 0, -(ARM ? 0.35 * go : 0.2 * go + 6.25 * Math.sin(tilt * Math.PI / 180))'],
  ["a === 'c' ? [0.1, 1, -0.5] : [sd, 0.55, -0.4]",arm?"a === 'c' ? [0.1, 1, -0.5] : [sd, 0.55, -0.4]":"a === 'c' ? [0.1, 0.6, -1] : [sd, 0.05, -0.7]"],
  ['const on = key(t, [[B.in, 0], [B.hook, 1, \'io\'], [B.off - 1, 1], [B.off + 2, 0, \'io\']]);',arm?"const on = key(t, [[B.in, 0], [B.hook, 1, 'io'], [B.off - 1, 1], [B.off + 2, 0, 'io']]);":'const on = 0;'],
  ['[[0, [-30, 60, -85]], [B.in - 3, [-0.8, 1.6, -7], \'out\']','[[0, [-30, 60, -85]], [8, [-20, 30, -46]], [B.in, [-0.8, 2.4, -6], \'out\']'],['[B.in + 1, [0, 0.3, -5.5], \'io\']','[B.in + 2, [0, 0.3, -4.5], \'io\']'],
  ['return { frame, bake, bones };','return { frame, bake, bones, ORDER, quadsOf };'],
  ['[k * (arm ? 2.9 : 1.6), 13.5, -4.25]','[k * 1.5, 8.9, -4.5]'],
 ],'');
 const k=ex.make(what),B=ex.B,F=sd<0?[[0,0,1],[0,1,0],[-1,0,0]]:[[0,0,-1],[0,1,0],[1,0,0]],o=ap(F,O),re=arm?new RegExp('^(arm[COI]|paul|fore|cuff|fist).*_'+q+'$'):new RegExp('^(thigh|shin|knee|foot|toe|heel|sole).*_'+q+'$'),mine=ix(re),op=OPEN[kind],RP=require(path.join(OLD,'repair.js')),{key}=require(path.join(OLD,'rig.js')),{knock}=require(path.join(OLD,'up.js'));
 const plates={limb:mine,main:mine.filter(i=>!Object.keys(op).some(n=>MESH.pieces[i].n==n+'_'+q))};for(const n in op)plates[n]=ix(new RegExp('^'+n+'_'+q+'$'));
 const conj=a=>({m:a.m,t:ap(a.m,o).map((v,i)=>S*a.t[i]+o[i]-v)}),abs=new Set(['bay','core','plug']);
 const at=t=>{const rec=k.bones(t),out=new Map();for(const [n,a] of rec)out.set(n,n=='old_limb'||abs.has(n)?conj(a):{m:a.m,t:a.t.map((v,i)=>S*v+o[i])});const l=out.get('plug');if(l){out.set('new_main',l);for(const n in op){const [i,d,v]=op[n],u=1-key(t,[[B.close+i,0],[B.close+i+d,1,'io']])-.12*Math.max(0,knock(t,B.close+i+d,5,.7)),w=[sd*v[0]*u,v[1]*u,v[2]*u];out.set('new_'+n,{m:l.m,t:ap(l.m,w).map((x,j)=>x+l.t[j])})}}return out};
 const Jn=ap(F,[0,22,-4.3]).map((v,i)=>S*v+o[i]),bz=i=>ap(F,[...(arm?[[-1.3,23],[1.3,23],[0,21.4]]:[[-1.3,22.4],[1.3,22.4],[0,21.5]])[i],arm?-10:-6.5]).map((v,j)=>S*v+o[j]);
 return{id:what,B,at,names:k.ORDER.filter(n=>!/^(old|new)_/.test(n)),rig:n=>k.quadsOf(n).map(f=>({...f,p:f.p.map(p=>abs.has(n)?p.map((v,i)=>S*v+o[i]):p.map(v=>v*S))})),M:RP.R,plates,olds:['limb'],news:['main',...Object.keys(op)],drops:{limb:[0,B.go]},seams:[],out:[sd,0,0],arm,q,
  bursts:[[1,...Jn,20,0],[B.go,...Jn,30,0],[9,...Jn,12,1],[16,...Jn,10,1],[24,...Jn,12,1],[29,...Jn,8,1],[B.plug,...Jn,30,0],[B.home,...Jn,22,0],...[0,1,2].map(i=>[B.bolt+1.6+i*3.4,...bz(i),12,0])]}}
const make=w=>w=='chest'?plated(false):w=='head'?plated(true):limbed(w);
// ------------------------------------------------------------------ for the game
function bake(w){const c=make(w),RP=require(path.join(OLD,'repair.js')),r5=v=>Math.round(v*1e4)/1e4||0,quads=[],bones=[...c.names,...c.olds.map(n=>'old_'+n),...c.news.map(n=>'new_'+n)],Q=bones.map(()=>[]),ts=[];
 c.names.forEach((n,i)=>{for(const q of c.rig(n))quads.push([i,(q.over?2:0),...q.p.flat().map(r5),...q.n.map(r5),...q.uv.flat().map((v,j)=>r5(v/(j%2?c.M.TH:c.M.TW)))])});
 for(let t=0;t<=c.B.end+1e-6;t+=.5){const rec=c.at(t);ts.push(t);bones.forEach((n,i)=>{const a=rec.get(n),was=Q[i][Q[i].length-1];if(!a){Q[i].push(null);return}let q=RP.quat(a.m);if(was&&q[0]*was[3]+q[1]*was[4]+q[2]*was[5]+q[3]*was[6]<0)q=q.map(v=>-v);Q[i].push([...a.t,...q])})}
 const tracks=Q.map(s=>{const o=[];let a=-1;for(let i=0;i<=s.length;i++){const on=i<s.length&&s[i];if(on&&a<0)a=i;if(!on&&a>=0){const T=ts.slice(a,i);o.push([T[0],T[T.length-1],...[0,1,2,3,4,5,6].map(k=>RP.reduce(T,s.slice(a,i).map(v=>v[k]),k<3?.006:.0008))]);a=-1}}return o});
 const f=path.join(RES,'repair_'+w.replace('chest','chest')+'.json');fs.writeFileSync(f,J({len:c.B.end,beats:c.B,bones,plates:c.plates,tracks,quads,seams:c.seams,out:c.out,bursts:c.bursts.map(b=>b.map(r5)),drops:c.drops}));console.log(w,'bones',bones.length,'quads',quads.length,(fs.statSync(f).size>>10)+' KB')}
// ------------------------------------------------------------------ to look at
function sheet(out,w,yaw,width,cols,ts){const A=require('./anim.js'),{P,M,K,D}=A,k=8/15,c=make(w),REP=require('./rep.js'),{T,mA,turn}=K;
 const back=p=>[-p[0]/k,p[1]/k,p[2]/k],conv=a=>({R:a.m.map((r,i)=>r.map((v,j)=>(i==0)!=(j==0)?-v:v)),t:back(a.t)}),tx={px:c.M.tex,W:c.M.TW,H:c.M.TH,glow:c.M.glow};
 const face=q=>{const p=q.p.map(back),uv=q.uv,i0=uv.reduce((b,v,i)=>v[0]+v[1]<uv[b][0]+uv[b][1]?i:b,0),pu=[1,3].map(d=>(i0+d)%4),[a,b]=Math.abs(uv[pu[0]][0]-uv[i0][0])>Math.abs(uv[pu[0]][1]-uv[i0][1])?pu:[pu[1],pu[0]],U=K.sub(p[a],p[i0]),V=K.sub(p[b],p[i0]),lu=K.len(U)||1,lv=K.len(V)||1,w1=Math.max(1,Math.round(Math.abs(uv[a][0]-uv[i0][0]))),h1=Math.max(1,Math.round(Math.abs(uv[b][1]-uv[i0][1])));return{v:p,n:[-q.n[0],q.n[1],q.n[2]],o:p[i0],U:U.map(x=>x/lu),V:V.map(x=>x/lv),su:w1/lu,sv:h1/lv,w:w1,h:h1,x:Math.floor(uv[i0][0]),y:Math.floor(uv[i0][1]),tex:tx,c:{mat:'x'}}};
 const gone=new Set(Object.values(c.plates).flat()),W=560,H=460,rows=Math.ceil(ts.length/cols),im=D.image(W*cols,H*rows),RQ={};for(const n of c.names)RQ[n]=c.rig(n).map(face);
 ts.forEach((t,i)=>{const rec=c.at(t),faces=[...D.floor];MESH.pieces.forEach((p,j)=>{if(gone.has(j)||/^(core|boom|cla)/.test(p.n))return;let a=K.ID;if(c.q&&!c.arm&&new RegExp('^(arm|fore|cuff|fist|paul).*_'+c.q+'$').test(p.n)){const s=c.q=='r'?1:-1;a=turn([s*14.8,45.4,0],[0,0,s*(/^paul/.test(p.n)?25:68)])}faces.push(...D.move(M.PIECE[p.n],a))});
  if(c.core)faces.push(...REP.CORE[c.core.slice(5)]);
  for(const n of c.names){const a=rec.get(n);if(a)faces.push(...D.move(RQ[n],conv(a)))}
  const put=(pre,k2)=>{for(const n of k2){const a=rec.get(pre+n);if(a)for(const j of c.plates[n])faces.push(...D.move(M.PIECE[MESH.pieces[j].n],conv(a)))}};put('old_',c.olds);put('new_',c.news);
  D.blit(im,D.render({faces,cam:D.camera({yaw:+yaw,pitch:8,w:+width,at:[c.q?(c.q=='r'?14:-14):0,w=='head'?46:c.arm?34:w=='chest'?28:24,w=='chest'?-10:0]}),W,H,sky:D.SKY,fog:D.FOG,shadow:{c:[0,30,0],R:70}}),i%cols*W,(i/cols|0)*H);D.label(im,String(t),i%cols*W+W/2,(i/cols|0)*H+14,3,1)});D.save(out,im)}
module.exports={make};
if(require.main===module){const [m,...r]=process.argv.slice(2);if(m=='bake')for(const w of ['head','chest','arm_l','arm_r','leg_l','leg_r'])bake(w);else sheet(r[0],r[1],r[2],r[3],+r[4],r[5].split(',').map(Number))}
