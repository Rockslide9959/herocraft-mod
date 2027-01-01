// node icons.js [preview.png] : the four armour icons of the new Hulkbuster V2, 16x16, from its own model seen from the front, with a dark edge
const fs=require('fs'),path=require('path'),{D,M}=require('./anim.js'),OUT=path.join(__dirname,'../../../src/main/resources/assets/projecthero/textures/item');
const SETS={helmet:[/^(helm|crown|face)/,0],chestplate:[/^(arm|fore|cuff|fist|paul|collar|chest|side|reactor|back|tower|socket|belly|waist)/,0],leggings:[/^(thigh|knee|belt|hipcap)/,0],boots:[/^(shin|foot|toe|heel)/,0]},Z=20,prev=[];
for(const k in SETS){const fc=[];let lo=[99,99],hi=[-99,-99];for(const n in M.PIECE)if(SETS[k][0].test(n)&&!/^sole/.test(n))for(const f of M.PIECE[n]){fc.push(f);for(const v of f.v)for(let i=0;i<2;i++){lo[i]=Math.min(lo[i],v[i]);hi[i]=Math.max(hi[i],v[i])}}
 const w=hi[0]-lo[0],h=hi[1]-lo[1],big=Math.max(w,h),S=16*Z,shot=sky=>D.render({faces:fc,cam:D.camera({yaw:0,pitch:2,fov:6,w:big*16/14,at:[(lo[0]+hi[0])/2,(lo[1]+hi[1])/2,-6]}),W:S,H:S,sky});
 const A=shot(()=>[255,0,255]),B=shot(()=>[0,255,0]),pa=A.px||A,pb=B.px||B,ch=pa.length/(S*S),out=Buffer.alloc(1024),on=[];
 for(let y=0;y<16;y++)for(let x=0;x<16;x++){const c=[];for(let j=0;j<Z;j++)for(let i=0;i<Z;i++){const o=((y*Z+j)*S+x*Z+i)*ch;if(Math.abs(pa[o]-pb[o])+Math.abs(pa[o+1]-pb[o+1])+Math.abs(pa[o+2]-pb[o+2])<60)c.push([pa[o],pa[o+1],pa[o+2]])}
  if(c.length<Z*Z*.42)continue;on.push(y*16+x);c.sort((a,b)=>a[0]+a[1]+a[2]-b[0]-b[1]-b[2]);const m=c.slice(c.length*.45|0,(c.length*.8|0)+1),q=[0,1,2].map(i=>m.reduce((s,v)=>s+v[i],0)/m.length);out.set([...q.map(v=>Math.min(255,Math.round(v*1.12))),255],(y*16+x)*4)}
 const has=new Set(on);for(const p of on){const x=p%16,y=p>>4;if(y==15||!has.has(p+16)||x==15||!has.has(p+1))for(let i=0;i<3;i++)out[p*4+i]=out[p*4+i]*.62|0}
 if(k=='chestplate')for(const [x,y,c] of [[7,6,[150,240,255]],[8,6,[150,240,255]],[7,7,[70,190,235]],[8,7,[70,190,235]]])out.set([...c,255],(y*16+x)*4);// the reactor
 fs.writeFileSync(path.join(OUT,'iron_man_hulkbuster_2_'+k+'.png'),D.png(out,16,16,4));prev.push(out)}
if(process.argv[2]){const s=16,im=Buffer.alloc(64*s*16*s*4,90);prev.forEach((b,n)=>{for(let y=0;y<16*s;y++)for(let x=0;x<16*s;x++){const o=((y/s|0)*16+(x/s|0))*4,q=(y*64*s+n*16*s+x)*4;if(b[o+3])for(let i=0;i<4;i++)im[q+i]=b[o+i];else im[q+3]=255}});fs.writeFileSync(process.argv[2],D.png(im,64*s,16*s,4))}
