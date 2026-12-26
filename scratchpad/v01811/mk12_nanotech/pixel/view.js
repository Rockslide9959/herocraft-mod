// Offline look at 64x64 skins on the player model, with the game's own entity light. view.render(layers, opts) -> {W,H,px}
const P=require('../../../pnglib.js');
const BOX=(slim)=>{const a=slim?3:4;return[ // name, x0,y0,z0 (px, y down), w,h,d, u,v, outer u,v, inflate of the outer layer
['head',-4,-8,-4,8,8,8,0,0,32,0,.5],['body',-4,0,-2,8,12,4,16,16,16,32,.25],
['rarm',-4-a,0,-2,a,12,4,40,16,40,32,.25],['larm',4,0,-2,a,12,4,32,48,48,48,.25],
['rleg',-4,12,-2,4,12,4,0,16,0,32,.25],['lleg',0,12,-2,4,12,4,16,48,0,48,.25]];};
const n3=v=>{const l=Math.hypot(...v);return v.map(x=>x/l);},L0=n3([.2,-1,-.7]),L1=n3([-.2,-1,.7]);
const load=f=>typeof f==='string'?P.read(f):f;
/** layers: [{tex, grow (px over the body), outer:bool, slimTex:bool, glow}] ; opts {yaw,pitch,scale,slim,light} */
function render(layers,o){const S=o.scale||10,W=o.W||20*S,H=o.H||36*S,px=Buffer.alloc(W*H*4),yaw=(o.yaw||0)*Math.PI/180,pit=(o.pitch||0)*Math.PI/180;
 const cy=Math.cos(yaw),sy=Math.sin(yaw),cp=Math.cos(pit),sp=Math.sin(pit);
 const inv=(x,y,z)=>{const y1=y*cp-z*sp,z1=y*sp+z*cp;return[x*cy+z1*sy,y1,-x*sy+z1*cy];};
 const dir=inv(0,0,1),boxes=[];
 for(const l of layers){const t=load(l.tex);for(const b of BOX(o.slim)){const[nm,x,y,z,w,h,d,u,v,ou,ov,inf]=b;const g=l.grow||0,tw=(nm[1]==='a')?(l.wideTex?4:w):w;
  if(l.base!==false)boxes.push({x,y,z,w,h,d,g,u,v,t,tw,glow:l.glow});if(l.outer!==false)boxes.push({x,y,z,w,h,d,g:g+(l.outerGrow&&nm!=='head'?l.outerGrow:inf),u:ou,v:ov,t,tw,glow:l.glow});}}
 for(let j=0;j<H;j++)for(let i=0;i<W;i++){const org=inv((i+.5-W/2)/S,(j+.5-H/2)/S+8+(o.dy||0),-60),hits=[];
  for(const b of boxes){const lo=[b.x-b.g,b.y-b.g,b.z-b.g],hi=[b.x+b.w+b.g,b.y+b.h+b.g,b.z+b.d+b.g];let t0=-1e9,t1=1e9,a0=0,a1=0;
   for(let k=0;k<3;k++){if(Math.abs(dir[k])<1e-9){if(org[k]<lo[k]||org[k]>hi[k]){t0=1e9;break;}continue;}let p=(lo[k]-org[k])/dir[k],q=(hi[k]-org[k])/dir[k];if(p>q)[p,q]=[q,p];if(p>t0){t0=p;a0=k;}if(q<t1){t1=q;a1=k;}}
   if(t0<t1){hits.push([t0,a0,b]);hits.push([t1,a1,b]);}}
  hits.sort((a,b)=>a[0]-b[0]);
  for(const[t,ax,b]of hits){const p=org.map((c,k)=>c+dir[k]*t),f=p.map((c,k)=>Math.min(.99999,Math.max(0,(c-[b.x,b.y,b.z][k]+b.g)/([b.w,b.h,b.d][k]+2*b.g))));let U,V,N=[0,0,0];const pos=f[ax]>.5;N[ax]=pos?1:-1;
   if(ax===2){U=pos?b.u+2*b.d+b.tw+(1-f[0])*b.tw:b.u+b.d+f[0]*b.tw;V=b.v+b.d+f[1]*b.h;}
   else if(ax===0){U=pos?b.u+b.d+b.tw+f[2]*b.d:b.u+(1-f[2])*b.d;V=b.v+b.d+f[1]*b.h;}
   else{U=b.u+b.d+(pos?b.tw:0)+f[0]*b.tw;V=b.v+(1-f[2])*b.d;}
   const k=((V|0)*b.t.W+(U|0))*4;if(b.t.px[k+3]<26)continue;
   if(N[0]*dir[0]+N[1]*dir[1]+N[2]*dir[2]>0)N=N.map(c=>-c);
   const d=(q)=>Math.max(0,N[0]*q[0]+N[1]*q[1]+N[2]*q[2]);let s=b.glow?1:Math.min(1,.4+.6*(d(L0)+d(L1)))*(o.light||1);const m=(j*W+i)*4;for(let c=0;c<3;c++)px[m+c]=b.t.px[k+c]*s;px[m+3]=255;break;}}
 return{W,H,px};}
function sheet(imgs,bg=[58,62,70],gap=8){const W=imgs.reduce((a,i)=>a+i.W+gap,gap),H=Math.max(...imgs.map(i=>i.H))+2*gap,px=Buffer.alloc(W*H*4);for(let i=0;i<W*H;i++)px.set([...bg,255],i*4);let x=gap;for(const m of imgs){for(let j=0;j<m.H;j++)for(let i=0;i<m.W;i++){const k=(j*m.W+i)*4;if(m.px[k+3])m.px.copy(px,((j+gap)*W+x+i)*4,k,k+4);}x+=m.W+gap;}return{W,H,px};}
function stack(rows,bg=[58,62,70]){const W=Math.max(...rows.map(r=>r.W)),H=rows.reduce((a,r)=>a+r.H,0),px=Buffer.alloc(W*H*4);for(let i=0;i<W*H;i++)px.set([...bg,255],i*4);let y=0;for(const r of rows){for(let j=0;j<r.H;j++)r.px.copy(px,(y+j)*W*4,j*r.W*4,(j+1)*r.W*4);y+=r.H;}return{W,H,px};}
function flat(t,s=8){t=load(t);const W=t.W*s,H=t.H*s,px=Buffer.alloc(W*H*4);for(let j=0;j<H;j++)for(let i=0;i<W;i++){const k=((j/s|0)*t.W+(i/s|0))*4,m=(j*W+i)*4;if(t.px[k+3]>25)t.px.copy(px,m,k,k+4);else{const c=((i/s|0)+(j/s|0))&1?70:78;px.set([c,c,c+4,255],m);}}return{W,H,px};}
module.exports={render,sheet,stack,flat,load,P,save:(f,i)=>P.write(f,i.W,i.H,i.px),four:(l,o={})=>sheet([0,-35,90,180,145].map(y=>render(l,{...o,yaw:y,pitch:y%90?14:0})))};
