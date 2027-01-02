// the bodies to stand next to: V1 (Hulkbuster I), V2 and a plain player, read from the game's own files. 1 unit = 1/16 block, he faces -z, right = +x
const fs=require('fs'),path=require('path'),R=require('./render.js'),M=require('./model.js');
const AS=path.join(process.env.PH_ROOT||path.join(__dirname,'../../../../../.claude/worktrees/hulkbuster-classic-preview-30bb16'),'src/main/resources/assets/projecthero');
const tex=(f,g)=>{const t=R.unpng(path.join(AS,'textures/armor',f)),o={W:t.W,H:t.H,px:t.px};if(g)o.glow=R.unpng(path.join(AS,'textures/armor',g)).px;return o};
const face=(c,n,U,V,hu,hv,T,x,y,w,h)=>{if(w<0){x+=w;w=-w;U=U.map(v=>-v)}if(h<0){y+=h;h=-h;V=V.map(v=>-v)}return{c,n,U,V,hu,hv,tex:T,x,y,w,h,fl:1,b:{}}};
const G=[['north',2,-1,0,-1,1,-1],['south',2,1,0,1,1,-1],['east',0,1,2,-1,1,-1],['west',0,-1,2,1,1,-1],['up',1,1,0,-1,2,-1],['down',1,-1,0,-1,2,1]];
function v1(t=[0,0,0],spread=3){const g=JSON.parse(fs.readFileSync(path.join(AS,'geo/ironman/hulkbuster_body.geo.json')))['minecraft:geometry'][0],T=tex('hulkbuster_body.png','hulkbuster_body_glowmask.png'),k=T.W/g.description.texture_width,out=[];
 for(const b of g.bones)for(const c of b.cubes||[]){const i=c.inflate||0,h=c.size.map(v=>v/2+i),m=[-(c.origin[0]+c.size[0]/2),c.origin[1]+c.size[1]/2,c.origin[2]+c.size[2]/2];
  for(const [n,ax,sg,ua,us,va,vs] of G){const u=c.uv[n];if(!u)continue;const e=q=>[0,1,2].map(z=>z==q?1:0),N=e(ax).map(v=>v*sg);out.push(face(m.map((v,j)=>v+N[j]*h[ax]+t[j]),N,e(ua).map(v=>v*us),e(va).map(v=>v*vs),h[ua],h[va],T,u.uv[0]*k,u.uv[1]*k,u.uv_size[0]*k,u.uv_size[1]*k))}}return out}
function v2(t=[0,0,0]){const Z=2*.9375;const j=JSON.parse(fs.readFileSync(path.join(AS,'hulkbuster_2/mesh.json'))),T=tex('hulkbuster_2_build.png','hulkbuster_2_build_glowmask.png'),out=[];const body=i=>{while(j.bones[i].p>=0)i=j.bones[i].p;return j.bones[i].n=='root'};
 for(const q of j.quads){if(!(q[1]&3)||!body(q[0]))continue;const p=[0,1,2,3].map(i=>[-q[2+i*3]*Z+t[0],q[3+i*3]*Z+t[1],q[4+i*3]*Z+t[2]]),uv=[0,1,2,3].map(i=>[q[17+i*2]*T.W,q[18+i*2]*T.H]),d=(a,b)=>b.map((v,i)=>v-a[i]),U=d(p[0],p[1]),V=d(p[0],p[3]),lu=Math.hypot(...U),lv=Math.hypot(...V);if(lu<1e-4||lv<1e-4)continue;
  out.push(face(p[0].map((v,i)=>(v+p[2][i])/2),[-q[14],q[15],q[16]],U.map(v=>v/lu),V.map(v=>v/lv),lu/2,lv/2,T,uv[0][0],uv[0][1],uv[1][0]-uv[0][0]||1e-3,uv[3][1]-uv[0][1]||1e-3))}return out}
function player(t=[0,0,0]){const C={skin:[206,158,124],top:[58,110,150],leg:[52,58,92],foot:[70,66,66],hair:[66,42,28]},out=[],BX=[['head',0,28,0,8,8,8],['body',0,18,0,8,12,4],['arm',6,18,0,4,12,4],['arm',-6,18,0,4,12,4],['leg',2,6,0,4,12,4],['leg',-2,6,0,4,12,4]];
 for(const [k,x,y,z,w,h,d] of BX)for(const [n,ax,sg,ua,us,va,vs] of G){const H=[w/2,h/2,d/2],W=H[ua]*2,L=H[va]*2,px=new Uint8Array(W*L*4);for(let j=0;j<L;j++)for(let i=0;i<W;i++){let c=C.top;if(k=='head'){c=C.skin;if(n=='north'){if(j==4&&[1,2,5,6].includes(i))c=i==1||i==6?[240,240,240]:[60,96,150];if(j<2)c=C.hair}else if(n!='down'&&(n=='south'||n=='up'||j<4))c=C.hair}else if(k=='arm')c=n=='up'||j<4&&n!='down'?C.top:C.skin;else if(k=='leg')c=j>9||n=='down'?C.foot:C.leg;const s=.92+M.hash(i,j,x+ax*7)*.16;px.set([...c.map(v=>v*s),255],(j*W+i)*4)}
  const e=q=>[0,1,2].map(a=>a==q?1:0),N=e(ax).map(v=>v*sg);out.push({c:[x+t[0],y+t[1],z+t[2]].map((v,i)=>v+N[i]*H[ax]*.9375),n:N,U:e(ua).map(v=>v*us),V:e(va).map(v=>v*vs),hu:H[ua],hv:H[va],tex:{W,H:L,px},x:0,y:0,w:W,h:L,b:{}})}
 for(const f of out){f.c[1]=(f.c[1]-t[1])*.9375+t[1]}return out}
// a plain floor to see whether anything sinks or floats
const FL={W:64,H:64,px:new Uint8Array(64*64*4)};for(let j=0;j<64;j++)for(let i=0;i<64;i++){const e=i%4==0||j%4==0;FL.px.set(e?[150,156,166,255]:[168,174,184,255],(j*64+i)*4)}
const floor=(s=128)=>[{c:[0,-.02,0],n:[0,1,0],U:[1,0,0],V:[0,0,1],hu:s,hv:s,tex:FL,x:0,y:0,w:64,h:64,b:{}}];
module.exports={v1,v2,player,floor};
