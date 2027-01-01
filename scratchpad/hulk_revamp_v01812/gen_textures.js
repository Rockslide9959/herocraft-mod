// v0.18.12: node gen_textures.js -> textures/entity/hulk_skin.png (64x64 player layout in the new greens: Banner's skin turning green)
// and hulk_world_breaker_veins.png (512x512, the hand-laid veins on the new body; the same field in space the preview's glow uses)
const fs=require('fs'),path=require('path');const M=require('./preview/model.js'),R=require('./preview/render.js'),G=require('./preview/glow.js');const E=path.join(__dirname,'../../src/main/resources/assets/projecthero/textures/entity/');
const lum=(p,i)=>p[i]*.3+p[i+1]*.59+p[i+2]*.11;const A=R.atlas();
// ---- the 64x64 skin: every colour of the old one swapped for the new body's colour at the same place in the light-to-dark order
const pool={flesh:[],cloth:[]};for(const g of A.faces){if(!g.solid)continue;const k=g.q.mat=='flesh'?'flesh':/trouser|cloth|pants|shorts/.test(g.q.mat)?'cloth':0;if(!k||g.q.bone=='head')continue;for(let j=0;j<g.h;j+=2)for(let i=0;i<g.w;i+=2){const o=((g.y+j)*A.W+g.x+i)*4;if(A.px[o+3])pool[k].push([A.px[o],A.px[o+1],A.px[o+2]])}}
console.log('materials',[...new Set(A.faces.map(f=>f.q.mat))].join(' '),pool.flesh.length,pool.cloth.length);
for(const k in pool)pool[k].sort((a,b)=>lum(a,0)-lum(b,0));
const old=R.unpng(__dirname+'/body/hulk_before_v01812.png'),out=new Uint8Array(old.px);const grp={flesh:[],cloth:[]};
for(let i=0;i<old.px.length;i+=4){if(!old.px[i+3])continue;const [r,g,b]=old.px.slice(i,i+3);if(g>50&&g>=r*1.02&&g>b*1.3)grp.flesh.push(i);else if(b>g*1.15&&b>40)grp.cloth.push(i)}
for(const k in grp){const P=pool[k],L=grp[k].sort((a,b)=>lum(old.px,a)-lum(old.px,b));if(!P.length)continue;L.forEach((i,n)=>{const c=P[Math.floor((.34+.64*n/L.length)*P.length)];out.set(c,i)})}
fs.writeFileSync(E+'hulk_skin.png',R.png(out,64,64,4));
// ---- World Breaker's veins
const legs=[["shin","f",[[9,19],[10.4,15.6],[9,12],[10.2,8],[9.2,4]],.5],["shin","f",[[10.4,15.6],[12.4,13.4]],.4],["shin","b",[[9,19],[7.6,15],[10,11],[9,6]],.5],["shin","s",[[1,18],[3,14],[0,10],[1.6,5]],.5],["foot","u",[[9.4,5],[10.4,1],[8.6,-3],[9.6,-7]],.5],["foot","u",[[10.4,1],[13,-3]],.4]];
const leg=(m,n,bone)=>{const g=/shin/.test(bone)?'shin':/foot/.test(bone)?'foot':0;if(!g)return 9;const s=n[1]>.6?'u':n[2]<-.5?'f':n[2]>.5?'b':'s';const p=s=='u'?[m[0]+(M.vn(m[2]*.5,3,4)-.5)*1.4,m[2]]:[(s=='s'?m[2]:m[0])+(M.vn(m[1]*.55,3,7)-.5)*1.5,m[1]];let r=9;for(const [b,f,P,w] of legs)if(b==g&&f==s)for(let i=1;i<P.length;i++)r=Math.min(r,G.seg(p,P[i-1],P[i])/w);return r};
const v=new Uint8Array(A.W*A.H*4);let lit=0;for(const g of A.faces){const {q:b,f,w,h,x,y}=g;if(b.mat!='flesh'||!g.solid||(b.bone=='head'))continue;const [,ax,sg,ua,us,va,vs]=f;const n=[b.R[0][ax]*sg*b.sx,b.R[1][ax]*sg,b.R[2][ax]*sg];
 for(let j=0;j<h;j++)for(let i=0;i<w;i++){const o=((y+j)*A.W+x+i)*4;if(!A.px[o+3])continue;const l=[0,0,0];l[ax]=sg*b.h[ax];l[ua]=us*((i+.5)/w*2-1)*b.h[ua];l[va]=vs*((j+.5)/h*2-1)*b.h[va];const p=M.ap(b.R,l).map((q,k)=>q+b.c[k]),m=[p[0]*b.sx,p[1],p[2]];const d=Math.min(G.vein(m,n,b.bone),leg(m,n,b.bone));
  const c=d<.8?[150,255,90]:d<1.25?[90,230,50]:d<2.2?[10,48,6]:0;if(c){v.set([...c,255],o);lit++}}}
fs.writeFileSync(E+'hulk_world_breaker_veins.png',R.png(v,A.W,A.H,4));console.log('vein pixels',lit);
// ---- look at both
const V=require('./geo_view.js'),im=R.image(1500,560);const skin=V.all({},false);const sheet={px:new Uint8Array(A.px),W:A.W,H:A.H};for(let i=0;i<v.length;i+=4)for(let k=0;k<3;k++)sheet.px[i+k]=Math.min(255,A.px[i+k]*.75+v[i+k]);
[20,110,200].forEach((yaw,i)=>R.blit(im,R.shot(330,560,{yaw,pitch:6,scale:6.4,at:[0,32,0]},V.faces(V.GEO,sheet,n=>!/^glad/.test(n))),i*330,0));
for(const [k,p] of [[0,old.px],[1,out]])for(let y=0;y<256;y++)for(let x=0;x<256;x++){const s=((y>>2)*64+(x>>2))*4,o=((y+(k?290:10))*1500+1100+x)*3;if(p[s+3])for(let c=0;c<3;c++)im.px[o+c]=p[s+c]}
R.save(process.argv[2],im);
