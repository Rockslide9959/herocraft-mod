// v0.18.12: the new Hulk body in the game. Run from anywhere: node scratchpad/hulk_revamp_v01812/gen_body.js
// body/hulk_v3.bbmodel (boxes exactly as they are) -> geo/hulk.geo.json + textures/entity/hulk.png (512x512, UV space 512);
// the gladiator gear bones are taken from body/hulk_geo_before_v01812.json and fitted to this body (their texture stays as it is).
// Space here: his right = +x, like the preview; the geo file has x mirrored.
const fs=require('fs'),path=require('path'),P='./preview/';const M=require(P+'model.js'),R=require(P+'render.js');
const RES=path.join(__dirname,'../../src/main/resources/assets/projecthero/');const r4=v=>{const q=Math.round(v*1e4)/1e4;return q===0?0:q};
const bb=JSON.parse(fs.readFileSync(__dirname+'/body/hulk_v3.bbmodel')),old=JSON.parse(fs.readFileSync(__dirname+'/body/hulk_geo_before_v01812.json'))['minecraft:geometry'][0];
const T=512,GS=T/64;// old UV units -> new ones
const cubes={},order=[],info={};const el=Object.fromEntries(bb.elements.map(e=>[e.uuid,e]));
(function walk(n,par){info[n.name]={par,piv:n.origin};order.push(n.name);cubes[n.name]=[];for(const c of n.children){if(typeof c!='string'){walk(c,n.name);continue}const e=el[c],uv={};
  for(const [f,q] of Object.entries(e.faces)){if(q.texture===null)continue;const [x0,y0,x1,y1]=q.uv;uv[f]=f=='up'||f=='down'?{uv:[x1,y1],uv_size:[x0-x1,y0-y1]}:{uv:[x0,y0],uv_size:[x1-x0,y1-y0]}}
  cubes[n.name].push({from:e.from,to:e.to,piv:e.origin,rot:e.rotation,uv})}})(bb.outliner[0],null);
// ---- the gear
const gear=old.bones.filter(b=>/^gladiator/.test(b.name)),G=Object.fromEntries(gear.map(b=>[b.name,b.cubes.map(c=>({from:[-(c.origin[0]+c.size[0])-(c.inflate||0),c.origin[1]-(c.inflate||0),c.origin[2]-(c.inflate||0)],to:[-c.origin[0]+(c.inflate||0),c.origin[1]+c.size[1]+(c.inflate||0),c.origin[2]+c.size[2]+(c.inflate||0)],piv:null,rot:[0,0,0],
 uv:Object.fromEntries(Object.entries(c.uv).map(([f,q])=>[f,{uv:q.uv.map(v=>v*GS),uv_size:q.uv_size.map(v=>v*GS)}]))}))]));
const mid=c=>c.from.map((v,i)=>(v+c.to[i])/2);
const euler=m=>{const y=Math.asin(Math.max(-1,Math.min(1,-m[2][0])));return[Math.atan2(m[2][1],m[2][2]),y,Math.atan2(m[1][0],m[0][0])].map(v=>v*180/Math.PI)};
const box=(c,ctr,size,rot=[0,0,0])=>({...c,from:ctr.map((v,i)=>v-size[i]/2),to:ctr.map((v,i)=>v+size[i]/2),piv:ctr,rot});
// old box -> new box, straight (each corner moves by the same rule)
const fit=(list,o,n,rot,about)=>list.map(c=>{const f=(p,i)=>n[0][i]+(p[i]-o[0][i])/(o[1][i]-o[0][i])*(n[1][i]-n[0][i]);const from=[0,1,2].map(i=>f(c.from,i)),to=[0,1,2].map(i=>f(c.to,i));
 const k={...c,from,to};if(!rot)return{...k,piv:mid(k)};const m=mid(k),d=M.ap(M.rot(...rot),m.map((v,i)=>v-about[i])).map((v,i)=>v+about[i]);return box(c,d,to.map((v,i)=>v-from[i]),rot)});
// a flat strap from a to b: y runs along it, z = out of the body
const strap=(c,a,b,w,t,out)=>{const Y=R.nrm(b.map((v,i)=>v-a[i])),o=R.nrm(out.map((v,i)=>v-Y[i]*R.dot(out,Y))),X=R.cross(Y,o);const m=[0,1,2].map(i=>[X[i],Y[i],o[i]]);return box(c,a.map((v,i)=>(v+b[i])/2),[w,Math.hypot(...b.map((v,i)=>v-a[i])),t],euler(m))};
const B=n=>M.B.find(b=>b.name==n),half=v=>v.map(x=>x/2);const put=(name,par,piv,list)=>{info[name]={par,piv};order.push(name);cubes[name]=list};
const HEADO=[[-4,24,-4],[4,32,4]],HEADN=[[-2,26.75,-5.85],[2,31.85,-1.65]];
put('gladiator_helmet','head',info.head.piv,fit(G.gladiator_helmet,HEADO,HEADN));put('gladiator_paint','head',info.head.piv,fit(G.gladiator_paint,[[-4.56,23.44,-4.56],[4.56,32.56,4.56]],[[-1.98,26.6,-5.64],[1.98,31.2,-1.9]]));
{const s=B('left_shoulder'),c=half(s.c),h=half(s.h);put('gladiator_pauldron','left_arm',info.left_arm.piv,fit(G.gladiator_pauldron,[[-8.3,17.6,-2],[-4,24,2]],[[c[0]-h[0]-.25,c[1]-h[1]-.9,c[2]-h[2]-.55],[c[0]+h[0],c[1]+h[1],c[2]+h[2]+.55]],s.r,c))}
{const h=G.gladiator_harness,o=[];const F=[0,.05,-1],K=[0,.05,1];
 o.push(strap(h[0],[-5,21.3,-5],[5,27,-5.05],1.7,.5,F),strap(h[1],[5,21.3,-5],[-5,27,-5.05],1.7,.5,F),strap(h[2],[-5.2,21,5.05],[5.2,27.5,4.9],1.7,.5,K),strap(h[3],[5.2,21,5.05],[-5.2,27.5,4.9],1.7,.5,K));
 o.push(box(h[4],[0,24.1,-5.45],[3.6,3.6,.8]),box(h[5],[0,24.2,5.4],[3.6,3.6,.8]));
 for(const [q,x] of [[h[6],-1],[h[7],1]])o.push(box(q,[x*3.5,26.1,-5.3],[1.7,1.7,.6],[0,0,x*-30]));
 for(const x of [1,-1]){o.push(strap(h[0],[x*4.7,26.7,-5.05],[x*4.9,29,-1.7],1.7,.5,[0,1,-1]),strap(h[0],[x*4.9,29,-1.7],[x*4.9,28.9,2.4],1.7,.5,[0,1,0]),strap(h[2],[x*4.9,28.9,2.4],[x*4.9,27.1,5],1.7,.5,[0,1,1]),
  strap(h[0],[x*4.8,21.5,-5.05],[x*7.5,21.2,-.6],1.5,.5,[x,0,-1]),strap(h[2],[x*7.5,21.2,-.6],[x*5,21.2,5.05],1.5,.5,[x,0,.6]))}
 o.push(box(h[8],[5.1,28.7,.4],[2.9,1.5,4.6],[0,0,-14]));put('gladiator_harness','body',info.body.piv,o)}
{const k=G.gladiator_kilt;put('gladiator_kilt','body',info.body.piv,[box(k[0],[0,17.45,.6],[11.7,2.3,8.4]),box(k[1],[0,17.45,-3.85],[3,3,.6]),box(k[2],[0,12.4,-4.45],[4,8,.45]),box(k[3],[0,12.4,4.95],[4,8,.45])])}
for(const [s,x] of [['right',1],['left',-1]]){put('gladiator_kilt_'+s,s+'_leg',info[s+'_leg'].piv,G['gladiator_kilt_'+s].map(c=>box(c,[x*4.15,13.15,0],[7.5,6.7,8.7],[0,0,x*3])));
 const f=B(s+'_forearm'),ax=M.rot(...f.r),at=y=>M.ap(ax,[x*-.1,y,-.3]).map((v,i)=>v+f.c[i]/2);put('gladiator_bracer_'+s,s+'_forearm',info[s+'_forearm'].piv,G['gladiator_bracer_'+s].map((c,i)=>box(c,at([0,-2.35,2.35][i]),i?[6.5,1,7.5]:[6.1,5.2,7],f.r)));
 const W=s=='right'?'gladiator_hammer':'gladiator_axe',g=[x*8.75,11.15,-1.7],S=1.1;const ob=gear.find(b=>b.name==W),op=[-ob.pivot[0],ob.pivot[1],ob.pivot[2]];
 put(W,s+'_hand',g,G[W].map(c=>{const m=mid(c).map((v,i)=>(v-op[i])*S+g[i]);return box(c,m,c.to.map((v,i)=>(v-c.from[i])*S))}));info[W].rot=[12,0,0]}
// a bone above everything else, only for gen_lift.js: keeps his feet where each clip had them
info.root.par='lift';info.lift={par:null,piv:[0,0,0]};order.unshift('lift');cubes.lift=[];
// ---- write it
const geo={format_version:'1.12.0','minecraft:geometry':[{description:{identifier:'geometry.hulk',texture_width:T,texture_height:T,visible_bounds_width:4,visible_bounds_height:3,visible_bounds_offset:[0,1,0]},
 bones:order.map(n=>{const b={name:n};if(info[n].par)b.parent=info[n].par;const p=info[n].piv;b.pivot=[r4(-p[0]),r4(p[1]),r4(p[2])];if(info[n].rot)b.rotation=info[n].rot;
  if(cubes[n].length)b.cubes=cubes[n].map(c=>{const size=c.to.map((v,i)=>r4(v-c.from[i])),o={origin:[r4(-c.to[0]),r4(c.from[1]),r4(c.from[2])],size};if(c.rot.some(v=>v)){o.pivot=[r4(-c.piv[0]),r4(c.piv[1]),r4(c.piv[2])];o.rotation=[r4(-c.rot[0]),r4(-c.rot[1]),r4(c.rot[2])]}
   o.uv=Object.fromEntries(Object.entries(c.uv).map(([f,q])=>[f,{uv:q.uv.map(r4),uv_size:q.uv_size.map(r4)}]));return o});return b})}]};
fs.writeFileSync(RES+'geo/hulk.geo.json',JSON.stringify(geo));fs.copyFileSync(__dirname+'/body/hulk_v3.png',RES+'textures/entity/hulk.png');
console.log('geo KB',fs.statSync(RES+'geo/hulk.geo.json').size>>10,'bones',order.length,'body boxes',bb.elements.length,'all boxes',order.reduce((a,n)=>a+cubes[n].length,0));
