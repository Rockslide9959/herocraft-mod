// v0.18.11: writes Master Mold's geo, texture and glowmask from rig.js, then its clips from clips.js.
//   node scratchpad/master_mold_v01811/gen.js        (from the repo root)
const fs=require('fs'),path=require('path'),{encode}=require('../pngkit');
const {BX,BONES,GL,H,cl,ap,add,rot,paint,box}=require('./rig.js');
const A=path.join(__dirname,'../../src/main/resources/assets/projecthero');
const S=32/121,TW=512,r3=v=>Math.round(v*1000)/1000;
const bone=Object.fromEntries(BONES.map(b=>[b.name,b])),of={};BX.forEach(b=>(of[b.bone]=of[b.bone]||[]).push(b));
const rigid=n=>/^(a[23]_(?!arm)|b[23]_|grin|light_r|e\d)/.test(n);
const inside=(b,p,g=0)=>{const e=p.map((v,i)=>v-b.c[i]),R=b.R;for(let j=0;j<3;j++)if(Math.abs(R[j]*e[0]+R[3+j]*e[1]+R[6+j]*e[2])>b.h[j]+g)return false;return true};
// ---- how closed-in every spot is, on a 1-unit grid of the standing body (baked as soft shade)
const G0=[-52,-2,-34],GN=[104,130,70],grid=new Uint8Array(GN[0]*GN[1]*GN[2]);
const soft=n=>/^(b[23]_|unit|maw|e\d|grin)/.test(n);
for(const b of BX){if(soft(b.bone))continue;const e=[0,1,2].map(i=>Math.abs(b.R[i*3])*b.h[0]+Math.abs(b.R[i*3+1])*b.h[1]+Math.abs(b.R[i*3+2])*b.h[2]);const lo=e.map((v,i)=>Math.max(0,Math.floor(b.c[i]-v-G0[i]))),hi=e.map((v,i)=>Math.min(GN[i]-1,Math.ceil(b.c[i]+v-G0[i])));
 for(let x=lo[0];x<=hi[0];x++)for(let y=lo[1];y<=hi[1];y++)for(let z=lo[2];z<=hi[2];z++)if(inside(b,[G0[0]+x+.5,G0[1]+y+.5,G0[2]+z+.5]))grid[(z*GN[1]+y)*GN[0]+x]=1}
const solid=p=>{const x=Math.floor(p[0]-G0[0]),y=Math.floor(p[1]-G0[1]),z=Math.floor(p[2]-G0[2]);return x>=0&&y>=0&&z>=0&&x<GN[0]&&y<GN[1]&&z<GN[2]&&grid[(z*GN[1]+y)*GN[0]+x]};
const DIR=[];for(let i=0;i<40;i++){const y=1-2*(i+.5)/40,r=Math.sqrt(1-y*y),a=i*2.39996;DIR.push([Math.cos(a)*r,y,Math.sin(a)*r])}
function shade(p,n){let o=0,w=0;for(const d of DIR){const k=d[0]*n[0]+d[1]*n[1]+d[2]*n[2];if(k<.15)continue;w+=k;for(let t=1.6;t<9;t+=1.2)if(solid(p.map((v,i)=>v+n[i]*.5+d[i]*t))){o+=k*(1-t/11);break}}return 1-.62*o/w}
// ---- faces: name, axis, side, texel -> local spot (as GeckoLib lays its UVs)
const FACE=[['north',2,-1,(a,b)=>[a,-b]],['south',2,1,(a,b)=>[-a,-b]],['west',0,1,(a,b)=>[a,-b]],['east',0,-1,(a,b)=>[-a,-b]],['up',1,1,(a,b)=>[a,-b]],['down',1,-1,(a,b)=>[a,b]]];
const spotOn=(b,f,a,c)=>{const[,ax,sg,m]=f,[u,v]=m(a,c),l=[0,0,0];l[ax]=sg*b.h[ax];if(ax==2){l[0]=u*b.h[0];l[1]=v*b.h[1]}else if(ax==0){l[2]=u*b.h[2];l[1]=v*b.h[1]}else{l[0]=u*b.h[0];l[2]=v*b.h[2]}return l};
const rects=[];let dropped=0;
for(const b of BX){b.f=[];const occ=[];for(let n=b.bone;;n=bone[n].parent){for(const q of of[n]||[])if(q!==b)occ.push(q);if(!rigid(n))break}
 for(const f of FACE){const[nm,ax,sg]=f,w=2*b.h[ax==0?2:0],h=2*b.h[ax==1?2:1],nx=Math.max(1,Math.ceil(w-.25)),ny=Math.max(1,Math.ceil(h-.25)),n=[b.R[ax]*sg,b.R[3+ax]*sg,b.R[6+ax]*sg];
  let seen=false;const kx=Math.min(nx,7),ky=Math.min(ny,7);
  for(let y=0;y<ky&&!seen;y++)for(let x=0;x<kx&&!seen;x++){const p=add(add(b.c,ap(b.R,spotOn(b,f,(x+.5)/kx*2-1,(y+.5)/ky*2-1))),n.map(v=>v*.06));if(occ.some(q=>inside(q,p)))continue;
   for(const d of DIR){if(d[0]*n[0]+d[1]*n[1]+d[2]*n[2]<.12)continue;if(!occ.some(q=>box(q,p,d))){seen=true;break}}}
  if(!seen){dropped++;continue}const r={b,f,nm,n,w:nx,h:ny};b.f.push(r);rects.push(r)}}
const kept=BX.filter(b=>b.f.length);
rects.sort((a,b)=>b.h-a.h||b.w-a.w);let X=0,Y=0,rh=0;for(const r of rects){if(X+r.w>TW){X=0;Y+=rh;rh=0}r.u=X;r.v=Y;X+=r.w;rh=Math.max(rh,r.h)}const TH=Math.ceil((Y+rh)/16)*16;
const tex=Buffer.alloc(TW*TH*4),glow=Buffer.alloc(TW*TH*4);
for(const r of rects){const b=r.b;for(let y=0;y<r.h;y++)for(let x=0;x<r.w;x++){const l=spotOn(b,r.f,(x+.5)/r.w*2-1,(y+.5)/r.h*2-1);let c=paint(b,l.map((v,i)=>cl(v,-b.h[i]+1e-3,b.h[i]-1e-3)),r.f[1],r.f[2]);const i=((r.v+y)*TW+r.u+x)*4,g=GL[b.m];
 if(!g){let k=1.38;if(!/^(unit|maw)/.test(b.bone))k*=shade(add(b.c,ap(b.R,l)),r.n);c=c.map(v=>v*k)}
 for(let j=0;j<3;j++){tex[i+j]=cl(Math.round(c[j]),0,255);if(g)glow[i+j]=tex[i+j]}tex[i+3]=255;if(g)glow[i+3]=255}}
const eul=R=>{const d=57.29578,b=Math.asin(cl(-R[6],-1,1));return Math.abs(R[6])>.99999?[0,b*d,Math.atan2(-R[1],R[4])*d]:[Math.atan2(R[7],R[8])*d,b*d,Math.atan2(R[3],R[0])*d]};
const bones=BONES.map(b=>{const o={name:b.name};if(b.parent)o.parent=b.parent;o.pivot=b.pivot.map(v=>r3(v*S));const cs=(of[b.name]||[]).filter(c=>c.f.length);
 if(cs.length)o.cubes=cs.map(c=>{const[a,y,z]=eul(c.R),uv={};for(const r of c.f)uv[r.nm]={uv:[r.u,r.v],uv_size:[r.w,r.h]};const q={origin:c.c.map((v,i)=>r3((v-c.h[i])*S)),size:c.h.map(v=>r3(v*2*S))};if(Math.abs(a)+Math.abs(y)+Math.abs(z)>.01){q.pivot=c.c.map(v=>r3(v*S));q.rotation=[r3(-a),r3(y),r3(-z)]}q.uv=uv;return q});return o});
const nl=JSON.stringify({format_version:'1.12.0','minecraft:geometry':[{description:{identifier:'geometry.master_mold',texture_width:TW,texture_height:TH,visible_bounds_width:4,visible_bounds_height:3,visible_bounds_offset:[0,1.5,0]},bones}]}).replace(/\{"name"/g,'\n{"name"').replace(/\{"origin"/g,'\n\t{"origin"');
fs.writeFileSync(path.join(A,'geo/master_mold.geo.json'),nl+'\n');
fs.writeFileSync(path.join(A,'textures/entity/master_mold.png'),encode(TW,TH,tex));fs.writeFileSync(path.join(A,'textures/entity/master_mold_glowmask.png'),encode(TW,TH,glow));
const glowBones=new Set(kept.filter(b=>GL[b.m]).map(b=>b.bone));
console.log(`${kept.length} boxes (${BX.length} made), ${rects.length} faces (${dropped} never seen, left out), ${BONES.length} bones, texture ${TW}x${TH}`);
console.log('glow boxes',kept.filter(b=>GL[b.m]).length,'phase 1 boxes',kept.filter(b=>!/^(b[23]_|unit|maw)/.test(b.bone)).length);
if(fs.existsSync(path.join(__dirname,'clips.js')))require('./clips.js').write(A,S);
console.log('glow bones: '+[...glowBones].map(n=>'"'+n+'"').join(', '));
