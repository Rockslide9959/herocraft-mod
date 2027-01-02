// The mod's own suit: its geo, its texture baked in the Classic colours, cut into half-pixel cells on the body; and a host skin under it.
const fs=require('fs'),path=require('path'),P=require('./pix.js'),{hash}=P;
const ROOT=path.resolve(__dirname,'../../../../..'),AS=ROOT+'/src/main/resources/assets/projecthero/';
const geo=JSON.parse(fs.readFileSync(AS+'geo/symbiote_host_lethal.geo.json'))['minecraft:geometry'][0];
const tint=P.unpng(AS+'textures/armor/symbiote_host_lethal_tint.png'),base=P.unpng(AS+'textures/armor/symbiote_host_lethal.png');
const COL=[[0x14,0x16,0x1f],[0xf2,0xf4,0xf8],[0xf4,0xf6,0xfa]];// Classic body, emblem, eyes
// SymbioteTintMath.bake
function bake(i){const s8=tint.px[i*4],g8=tint.px[i*4+1],b=tint.px[i*4+2],a=tint.px[i*4+3];if(!a||(b>=16&&b<64))return base.px[i*4+3]<128?null:[...base.px.subarray(i*4,i*4+3)];
 const kind=b>=192?2:b>=64?1:0,c=COL[kind].map(v=>v/255),s=s8/255,g=g8/255,M=128/255,m=Math.max(...c),ex=kind>0,hue=m<.03?[.82,.86,1]:c.map(v=>v/m);
 return c.map((v,k)=>{let o=s<=M?v*s/M:ex?v:v+(Math.max((.5+.5*hue[k])*.86,v)-v)*(s-M)/(1-M);const sp=ex?v+(1-v)*.3*m:.72+.28*hue[k];o+=(Math.max(sp,o)-o)*g;return Math.round(Math.min(1,Math.max(0,o))*255)})}
const TEX=[];for(let i=0;i<128*128;i++)TEX.push(bake(i));
const isEye=i=>tint.px[i*4+3]>0&&tint.px[i*4+2]>=192,isEmb=i=>tint.px[i*4+3]>0&&tint.px[i*4+2]>=64&&tint.px[i*4+2]<192;
const LID=[0x12,0x14,0x1c];
// parts: box corner and size, base uv, shell uv, pivot
const PARTS=[{n:'head',o:[-4,24,-4],s:[8,8,8],uv:[0,0],sh:[32,0],pv:[0,24,0]},{n:'body',o:[-4,12,-2],s:[8,12,4],uv:[16,16],sh:[16,32],pv:[0,24,0]},{n:'ra',o:[-8,12,-2],s:[4,12,4],uv:[40,16],sh:[40,32],pv:[-5,22,0]},{n:'la',o:[4,12,-2],s:[4,12,4],uv:[32,48],sh:[48,48],pv:[5,22,0]},{n:'rl',o:[-4,0,-2],s:[4,12,4],uv:[0,16],sh:[0,32],pv:[-2,12,0]},{n:'ll',o:[0,0,-2],s:[4,12,4],uv:[16,48],sh:[0,48],pv:[2,12,0]}];
// ---- the host: a plain player skin drawn here, short sleeves so there is skin for veins to show on
const SK=['#9a6a4c','#b98260','#cb9672','#dba883','#e6b892'],HR=['#1d130d','#2b1c12','#38261a','#463022'],SH=['#4a4f58','#5b616b','#6a717c','#7b838f'],JN=['#232c44','#2c3753','#364363','#415075'],SO=['#2a2422','#3b3330','#d9d6cd'];
const hx=s=>[1,3,5].map(i=>parseInt(s.substr(i,2),16)),pk=(l,v)=>hx(l[P.cl(Math.round(v),0,l.length-1)]);
const FACE=['hhhhhhhh','hhhhhhhh','hsssssSh','sbbssbbs','swesseWs','sssNNsss','sssmmSss','sSSSSSSs'];
function skin(part,face,i,j){const n=hash(i+face*17,j+part*31,7),s=t=>pk(SK,t+(n-.5)*1.1);if(part==0){if(face==0)return pk(HR,n*3);if(face==1)return s(1);if(face==5)return j<6?pk(HR,n*3):s(1.6);if(face==3){const c=FACE[j][i];return c=='h'?pk(HR,n*3):c=='b'?hx(HR[1]):c=='w'||c=='W'?[240,240,236]:c=='e'?[58,92,120]:c=='m'?hx('#8d5646'):c=='N'?s(3.6):c=='S'?s(1.9):s(2.8)}const k=face==2?7-i:i;return j<3||k>3&&j<6||k>5?pk(HR,n*3):s(2.3)}
 if(part==1){if(face==0)return pk(SH,2);if(face==1)return pk(JN,1);if(j>10)return j==11?hx('#1f1a17'):pk(SH,n*2);if(face==3&&(j==0&&i>1&&i<6||j==1&&i>2&&i<5))return s(2.4);return pk(SH,.9+n*1.5+(face==3&&j>2&&j<5?.5:0))}
 if(part<4){if(face==0)return pk(SH,2);if(face==1)return s(1.5);return j<4?pk(SH,.9+n*1.5):j==4?hx(SH[0]):s(2.6)}
 if(face==0)return pk(JN,1);if(face==1)return hx(SO[0]);return j>10?hx(SO[2]):j>8?pk(SO,n*1.2):pk(JN,.7+n*1.8)}
// ---- cells. face: 0 top 1 bottom 2 -x 3 front(-z) 4 +x 5 back
const cells=[],at=new Map();
const par=(f,a,b)=>f==0?[a,1,b]:f==1?[a,0,b]:f==2?[0,1-b,a]:f==3?[a,1-b,0]:f==4?[1,1-b,1-a]:[1-a,1-b,1];
const NN=[[0,1,0],[0,-1,0],[-1,0,0],[0,0,-1],[1,0,0],[0,0,1]];
PARTS.forEach((q,p)=>{const [sx,sy,sz]=q.s,F=(u,v)=>[[u+sz,v,sx,sz],[u+sz+sx,v,sx,sz],[u,v+sz,sz,sy],[u+sz,v+sz,sx,sy],[u+sz+sx,v+sz,sz,sy],[u+2*sz+sx,v+sz,sx,sy]];const A=F(...q.uv),B=F(...q.sh);
 for(let f=0;f<6;f++){const [u0,v0,w,h]=A[f],W=w*2,H=h*2;for(let j=0;j<H;j++)for(let i=0;i<W;i++){const t=(v0*2+j)*128+u0*2+i,t2=(B[f][1]*2+j)*128+B[f][0]*2+i,pr=par(f,(i+.5)/W,(j+.5)/H),c=pr.map((v,k)=>q.o[k]+v*q.s[k]);
  const a0=i/W,a1=(i+1)/W,b0=j/H,b1=(j+1)/H;let bc=TEX[t]||LID,sc=TEX[t2],hh=sc?(p?.55:.62):.3,col=sc||bc;
  if(p==1&&f==3&&Math.abs(c[0])<3.87&&c[1]>18.38&&c[1]<22.52){hh=.74;col=bc}if(p>3&&f==3&&c[1]>6.9&&c[1]<10.7&&Math.abs(c[0])>.15&&Math.abs(c[0])<3.65){hh=.65;col=bc}
  const k=cells.length;cells.push({k,p,f,i,j,W,H,c,n:NN[f],cr:[par(f,a0,b0),par(f,a1,b0),par(f,a1,b1),par(f,a0,b1)],col,hh,eye:(sc?isEye(t2):isEye(t))&&p==0,emb:p>0&&(sc&&hh<.6?isEmb(t2):isEmb(t)),skin:skin(p,f,i>>1,j>>1),hide:0,nb:[-1,-1,-1,-1]});at.set(p+','+f+','+i+','+j,k)}}});
// the jaw and teeth sit here: shut goo until the mouth splits
for(const c of cells)c.mouth=c.p==0&&c.c[1]<26.4&&(c.f==3||(c.f==2||c.f==4)&&c.c[2]<-.8);
// neighbours: left, up, right, down in the face, and over the box edges
for(const c of cells)[[-1,0],[0,-1],[1,0],[0,1]].forEach(([a,b],e)=>{const g=at.get(c.p+','+c.f+','+(c.i+a)+','+(c.j+b));if(g!==undefined){c.nb[e]=g;return}const m=[0,1].map(z=>c.cr[[[0,3],[0,1],[1,2],[2,3]][e][z]]);const mid=m[0].map((v,z)=>PARTS[c.p].o[z]+(v+m[1][z])/2*PARTS[c.p].s[z]);let bd=.6,bk=-1;for(const o of cells){if(o.p!=c.p||o.f==c.f)continue;const d=Math.hypot(o.c[0]-mid[0],o.c[1]-mid[1],o.c[2]-mid[2]);if(d<bd){bd=d;bk=o.k}}c.nb[e]=bk});
// graph for spreading: neighbours in and across faces, and hops at the shoulders, hips and neck
const G=cells.map(c=>c.nb.filter(k=>k>=0).map(k=>[k,Math.max(.5,Math.hypot(...P.sub(c.c,cells[k].c)))]));
for(const c of cells)if(c.nb.every(k=>k>=0))for(const [a,b] of [[0,1],[1,2],[2,3],[3,0]]){const n=cells[c.nb[a]];if(n.f!=c.f)continue;const k=n.nb[b];if(k>=0&&k!=c.k)G[c.k].push([k,Math.hypot(...P.sub(c.c,cells[k].c))])}
const hop=(a,b,r)=>{for(const x of cells)if(a(x))for(const y of cells)if(b(y)){const d=Math.hypot(...P.sub(x.c,y.c));if(d<r){G[x.k].push([y.k,d+.3]);G[y.k].push([x.k,d+.3])}}};
hop(c=>c.p==1&&c.c[1]>20,c=>(c.p==2||c.p==3)&&c.c[1]>20,1);hop(c=>c.p==1&&c.c[1]<13,c=>c.p>3&&c.c[1]>11,1);hop(c=>c.p==1&&c.f==0,c=>c.p==0&&c.f==1,.9);hop(c=>c.p==1&&c.c[1]>23.4,c=>c.p==0&&c.c[1]<24.6,2.2);
// src: [[cell, start, ?]], step(from, to, dist) -> added time. Returns {t, d (distance from where it came), from}
function spread(src,step){const n=cells.length,t=new Float64Array(n).fill(1e9),d=new Float64Array(n),fr=new Int32Array(n).fill(-1),hp=[];const up=(v,k)=>{let i=hp.length;hp.push([v,k]);while(i){const q=i-1>>1;if(hp[q][0]<=hp[i][0])break;[hp[q],hp[i]]=[hp[i],hp[q]];i=q}},pop=()=>{const r=hp[0],l=hp.pop();if(hp.length){hp[0]=l;let i=0;for(;;){let a=2*i+1;if(a>=hp.length)break;if(a+1<hp.length&&hp[a+1][0]<hp[a][0])a++;if(hp[a][0]>=hp[i][0])break;[hp[a],hp[i]]=[hp[i],hp[a]];i=a}}return r};
 for(const [k,s] of src)if(s<t[k]){t[k]=s;d[k]=0;fr[k]=-1;up(s,k)}while(hp.length){const [v,k]=pop();if(v>t[k])continue;for(const [o,l] of G[k]){const w=v+step(cells[k],cells[o],l);if(w<t[o]){t[o]=w;d[o]=d[k]+l;fr[o]=k;up(w,o)}}}return{t,d,fr}}
// the cubes of the mouth, per bone: faces already cut into flat colours
const mouth={};for(const b of geo.bones){if(!b.name.startsWith('lp_'))continue;mouth[b.name]={pv:b.pivot,q:[]};for(const c of b.cubes||[])for(const [fn,f] of [['up',0],['down',1],['east',2],['north',3],['west',4],['south',5]]){const g=c.uv[fn];if(!g)continue;const big=c.name=='jaw',nx=big?Math.round(Math.abs(g.uv_size[0])*2):1,ny=big?Math.round(Math.abs(g.uv_size[1])*2):Math.max(1,Math.round(g.uv_size[1]*2));
 for(let j=0;j<ny;j++)for(let i=0;i<nx;i++){const u=Math.floor((g.uv[0]+(i+.5)/nx*g.uv_size[0])*2),v=Math.floor((g.uv[1]+(j+.5)/ny*g.uv_size[1])*2),co=TEX[v*128+u];if(!co)continue;mouth[b.name].q.push({v:[[i,j],[i+1,j],[i+1,j+1],[i,j+1]].map(([a,e])=>par(f,a/nx,e/ny).map((z,k)=>c.origin[k]+z*c.size[k])),n:NN[f],col:co})}}}
const nearest=(x,y,z,f)=>{let b=1e9,r=0;for(const c of cells){if(f&&!f(c))continue;const d=(c.c[0]-x)**2+(c.c[1]-y)**2+(c.c[2]-z)**2;if(d<b){b=d;r=c.k}}return r};
module.exports={PARTS,cells,G,spread,mouth,nearest,LID,NN};
