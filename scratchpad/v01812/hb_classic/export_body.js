// The classic Hulkbuster, skin A, for the mod: geo/ironman/hulkbuster_body.geo.json + textures/armor/hulkbuster_body(.png|_glowmask.png)
// node export_body.js     Preview: right = +x, 1 unit = .9/16 block. Bedrock file: right = -x, 1/16 block. Bone names are the ones the clips and the code use.
const fs=require('fs'),path=require('path'),R=require('./render.js'),M=R.M,A=R.atlas(),K=.9,RES=path.join(__dirname,'../../../src/main/resources/assets/projecthero');
if(M.SKIN!='A')throw new Error('the mod uses skin A');
const r4=v=>Math.round(v*1e4)/1e4||0,bed=v=>[r4(-v[0]*K),r4(v[1]*K),r4(v[2]*K)],faces=new Map();for(const g of A.faces){if(!faces.has(g.q))faces.set(g.q,[]);faces.get(g.q).push(g)}
let quads=0;const cubes=b=>{const uv={};for(const g of faces.get(b)){if(!g.solid)continue;quads++;const turned=g.f[0]=='up'||g.f[0]=='down';uv[g.f[0]]=turned?{uv:[g.x+g.w,g.y+g.h],uv_size:[-g.w,-g.h]}:{uv:[g.x,g.y],uv_size:[g.w,g.h]}}
 if(!Object.keys(uv).length)return null;const s=b.h.map(v=>v*2*K),c=b.c.map(v=>v*K),o={origin:[r4(-c[0]-s[0]/2),r4(c[1]-s[1]/2),r4(c[2]-s[2]/2)],size:s.map(r4)};if(b.r.some(v=>Math.abs(v)>1e-4)){o.pivot=[r4(-c[0]),r4(c[1]),r4(c[2])];o.rotation=[r4(-b.r[0]),r4(-b.r[1]),r4(b.r[2])]}o.uv=uv;return o};
// the plates the repair pod takes off hang on bones of their own, so the game can leave them out (never moved by a clip)
const FRONT={chest_front:['chest',/^(right|left)_pec$|^v_point$/],waist_front:['waist',/_abs_/]},LIST={};for(const n in M.BONES){LIST[n]=M.BONES[n];for(const k in FRONT)if(FRONT[k][0]==n)LIST[k]=[n,M.BONES[n][1]]}
const boneOf=b=>Object.keys(FRONT).find(k=>FRONT[k][0]==b.bone&&FRONT[k][1].test(b.name))||b.bone;
const bones=Object.entries(LIST).map(([name,[parent,pivot]])=>{const o={name};if(parent)o.parent=parent;o.pivot=bed(pivot);const c=M.B.filter(b=>boneOf(b)==name).map(cubes).filter(Boolean);if(c.length)o.cubes=c;return o});
const geo={format_version:'1.12.0','minecraft:geometry':[{description:{identifier:'geometry.hulkbuster_body',texture_width:A.W,texture_height:A.H,visible_bounds_width:7,visible_bounds_height:6,visible_bounds_offset:[0,2,0]},bones}]};
// one box a line: short enough to ship, still readable in a diff
const out=JSON.stringify(geo,null,1).replace(/\{\s*"origin"[\s\S]*?\n {7}\}/g,m=>m.replace(/\s*\n\s*/g,' '));
fs.writeFileSync(path.join(RES,'geo/ironman/hulkbuster_body.geo.json'),out+'\n');fs.writeFileSync(path.join(RES,'textures/armor/hulkbuster_body.png'),R.png(A.px,A.W,A.H,4));fs.writeFileSync(path.join(RES,'textures/armor/hulkbuster_body_glowmask.png'),R.png(A.glow,A.W,A.H,4));
// ---- read it back the way GeckoLib bakes it and compare with the preview's picture
const j=JSON.parse(fs.readFileSync(path.join(RES,'geo/ironman/hulkbuster_body.geo.json')))['minecraft:geometry'][0],fc=[],ROT=(x,y,z)=>M.rot(-x,-y,z);for(const b of j.bones)for(const c of b.cubes||[]){const x0=-(c.origin[0]+c.size[0]),lo=[x0,c.origin[1],c.origin[2]],hi=lo.map((v,i)=>v+c.size[i]),Q=ROT(...(c.rotation||[0,0,0])),p=c.pivot?[-c.pivot[0],c.pivot[1],c.pivot[2]]:[0,0,0];
 for(const n in c.uv){const f=M.F.find(f=>f[0]==n),[,ax,sg,ua,us,va,vs]=f,{uv,uv_size:z}=c.uv[n],h=c.size.map(v=>v/2),m=lo.map((v,i)=>(v+hi[i])/2);// GeckoLib: u runs along -x on north, up, down; +x south; +z west; -z east. v runs along -y, up: -z, down: +z
  const gu={north:-1,south:1,west:1,east:-1,up:-1,down:-1}[n],gv={up:-1,down:1}[n]||-1,col=k=>[Q[0][k],Q[1][k],Q[2][k]],ctr=M.ap(Q,m.map((v,i)=>v-p[i]+(i==ax?sg*h[ax]:0))).map((v,i)=>v+p[i]),su=Math.sign(z[0]),sv=Math.sign(z[1]);
  fc.push({c:ctr.map(v=>v/K),n:col(ax).map(v=>v*sg),U:col(ua).map(v=>v*gu*su),V:col(va).map(v=>v*gv*sv),hu:h[ua]/K,hv:h[va]/K,tex:A,x:Math.min(uv[0],uv[0]+z[0]),y:Math.min(uv[1],uv[1]+z[1]),w:Math.abs(z[0]),h:Math.abs(z[1]),b:{}})}}
let d=0,n=0;for(const yaw of [0,-90,180,35]){const c={yaw,pitch:5,scale:7,at:[0,28,0]},a=R.shot(400,460,c,R.suit()),b=R.shot(400,460,c,fc);for(let i=0;i<a.px.length;i++){n++;if(Math.abs(a.px[i]-b.px[i])>12)d++}}
console.log('boxes',M.B.length,'quads',quads,'sheet',A.W+'x'+A.H,'geo KB',fs.statSync(path.join(RES,'geo/ironman/hulkbuster_body.geo.json')).size>>10,'| read back differs',(d/n*100).toFixed(3)+'%');
