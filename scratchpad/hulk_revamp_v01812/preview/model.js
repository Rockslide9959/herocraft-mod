// New Hulk, built the way the Endo-Sym Hulkbuster Form is: big overlapping rounded masses, a real joint everywhere.
// Space: Blockbench's own (right-handed, he faces -z, his RIGHT is +x). 64 units tall here, halved on export to the mod's 32.
// Texture: 2 pixels to a unit here (4 to an exported unit), the same pixel size in the world as the Endo-Sym form.
const hx=s=>[1,3,5].map(i=>parseInt(s.substr(i,2),16));
const G=['#062a18','#0a3b1f','#115127','#1a6a2d','#268431','#379d34','#50b437','#74c83c','#9bd846','#bfe65a'].map(hx);
const P=['#170c2c','#231440','#322056','#432d6c','#553a82','#684b98','#7d5fae','#9377c2'].map(hx);
const K=['#050807','#0b100e','#141c18','#202b25','#2f3d35'].map(hx);
const hash=(a,b,c)=>{const h=Math.sin(a*127.1+b*311.7+c*74.7)*43758.5453;return h-Math.floor(h)};
const vn=(x,y,z)=>{const X=Math.floor(x),Y=Math.floor(y),Z=Math.floor(z),f=v=>v*v*(3-2*v),u=f(x-X),v=f(y-Y),w=f(z-Z);let r=0;for(let i=0;i<8;i++){const a=i&1,b=i>>1&1,c=i>>2;r+=hash(X+a,Y+b,Z+c)*(a?u:1-u)*(b?v:1-v)*(c?w:1-w)}return r};
const mul=(A,C)=>A.map(r=>[0,1,2].map(j=>r[0]*C[0][j]+r[1]*C[1][j]+r[2]*C[2][j])),ap=(A,v)=>A.map(r=>r[0]*v[0]+r[1]*v[1]+r[2]*v[2]);
// Blockbench turns a box Z*Y*X
const rot=(x,y,z)=>{const r=Math.PI/180,[a,b,c]=[x*r,y*r,z*r],s=Math.sin,C=Math.cos;return mul([[C(c),-s(c),0],[s(c),C(c),0],[0,0,1]],mul([[C(b),0,s(b)],[0,1,0],[-s(b),0,C(b)]],[[1,0,0],[0,C(a),-s(a)],[0,s(a),C(a)]]))};
const BONES={root:[null,[0,0,0]],body:['root',[0,33,1]],head:['body',[0,56,-4.5]]};
for(const [p,x] of [['right',1],['left',-1]]){BONES[p+'_arm']=['body',[x*14.6,51,1]];BONES[p+'_forearm']=[p+'_arm',[x*18.6,37.4,1.8]];BONES[p+'_hand']=[p+'_forearm',[x*18.4,27,-2.2]];
 BONES[p+'_leg']=['root',[x*6.4,30.5,.8]];BONES[p+'_shin']=[p+'_leg',[x*9.3,19.4,-.2]];BONES[p+'_foot']=[p+'_shin',[x*9.9,5.2,1.6]]}
const B=[];
function one(bone,name,mat,c,s,r=[0,0,0],o={}){B.push({bone,name,mat,c,h:s.map(v=>v/2),r,R:rot(...r),id:B.length,sx:1,...o})}
function two(bone,name,mat,c,s,r=[0,0,0],o={}){const j=/^(arm|forearm|hand|leg|shin|foot)$/.test(bone),b=q=>j?q+'_'+bone:bone;
 one(b('right'),'right_'+name,mat,c,s,r,o);one(b('left'),'left_'+name,mat,[-c[0],c[1],c[2]],s,[r[0],-r[1],-r[2]],{...o,sx:-1,pair:B.length-1})}
require('./shape.js')({one,two});
const clampI=(v,n)=>Math.max(0,Math.min(n,v));
// which neighbours a box can touch
for(const b of B){b.rad=Math.hypot(...b.h);b.near=B.filter(q=>q!==b&&!q.noao&&Math.hypot(q.c[0]-b.c[0],q.c[1]-b.c[1],q.c[2]-b.c[2])<Math.hypot(...b.h)+Math.hypot(...q.h)+2)}
const inBox=(b,p,g=0)=>{const d=[p[0]-b.c[0],p[1]-b.c[1],p[2]-b.c[2]];for(let j=0;j<3;j++)if(Math.abs(d[0]*b.R[0][j]+d[1]*b.R[1][j]+d[2]*b.R[2][j])>b.h[j]+g)return false;return true};
const {FACE}=require('./face.js');
// colour of one texel: l = place in the box (units), ax/sg = which side. null = see-through
function paint(b,ax,sg,l){
 const ua=ax==0?2:0,va=ax==1?2:1,hu=b.h[ua],hv=b.h[va],u=l[ua],v=l[va],s=u/hu,t=v/hv,X=u*(ua==0?b.sx:1);
 const W=q=>{const r=ap(b.R,q);return[r[0]+b.c[0],r[1]+b.c[1],r[2]+b.c[2]]},w=W(l),iu=Math.floor((u+hu)*2),iv=Math.floor((v+hv)*2);
 const id=b.pair??b.id,mx=b.sx>0?iu:(ua==0?Math.round(hu*4)-1-iu:iu),n=hash(mx,iv,id*7+ax*3+sg); // both sides of him match
 const mw=[w[0]*b.sx,w[1],w[2]];
 // ---- cut-outs
 if(b.cut){const c=b.cut({ax,sg,u:X,v,hu,hv,w,mx,iv,hash,b,s,t});if(c===0)return null;if(c&&c!==1)return c}
 const cu=hu-Math.abs(u),cv=hv-Math.abs(v),rd=b.rd??Math.min(2.2,Math.min(hu,hv)*.62);
 if(rd>.3&&!(b.keep&&X<0&&v>0)&&!(b.inner&&ua==0&&X<0)&&cu<rd&&cv<rd&&Math.hypot(rd-cu,rd-cv)>rd+.05)return null;
 // ---- creases: how much flesh stands round this spot
 const nrm=[0,1,2].map(i=>b.R[i][ax]*sg),U=[0,1,2].map(i=>b.R[i][ua]),V=[0,1,2].map(i=>b.R[i][va]);let ao=0;
 for(const [d,k] of [[.7,1],[1.5,.6]])for(let a=0;a<8;a++){const q=a*Math.PI/4,e=d*1.15,p=[0,1,2].map(i=>w[i]+nrm[i]*.45*d+(U[i]*Math.cos(q)+V[i]*Math.sin(q))*e);for(const z of b.near)if(inBox(z,p)){ao+=k;break}}
 ao/=12.8;
 const e=Math.max(Math.abs(s),Math.abs(t));
 if(b.mat=='hair'){let q=1.2+n*1.7+(ax==1&&sg>0?.8:0)+(mx%3==0?.7:0)-(e>.8?.5:0);return K[clampI(Math.round(q),4)]}
 if(b.face){const c=FACE(b.face,{ax,sg,x:u,y:v,hu,hv,n,G,K,hx});if(c)return c}
 // ---- a rounded mass lit from above
 const k=b.flat?.35:1,N=[0,1,2].map(i=>nrm[i]+(U[i]*s*Math.abs(s)*.85+V[i]*t*Math.abs(t)*.85)*k),L=Math.hypot(...N);for(let i=0;i<3;i++)N[i]/=L;
 if(b.mat=='cloth'){const f=Math.sin(mw[0]*.85+mw[2]*.7+Math.sin(mw[1]*.33+id)*2.3+mw[1]*.28*(id%2?1:-1)),f2=Math.sin(mw[1]*.9+mw[0]*.45+id*2);
  let q=3.5+N[1]*1.5+(Math.abs(N[2])-.5)*.7-ao*3.2+f*.75+(f2>.75?-.9:0)+(n-.5)*.7-(e>.93?.35:0)+(b.tone||0);if(b.shade)q+=b.shade({ax,sg,u:X,v,w,mw,s,t,iv,mx,n});return P[clampI(Math.round(q),7)]}
 const spot=Math.hypot(s*.95,t-.3);let q=5.15+N[1]*2.1+(Math.abs(N[2])*.9+Math.abs(N[0])*.5-.55)+Math.max(0,.8-spot)*2.6-Math.pow(e,6)*1.25-ao*(b.noself?0:3.9)+(b.line&&e>.72?-1.5:0)+(n-.5)*.55+(vn(mw[0]*.5,mw[1]*.5,mw[2]*.5+id)-.5)*.9+(b.tone||0);if(hu>1.2&&hv>1.2&&!b.flat){const c=cu<rd&&cv<rd&&!(b.keep&&X<0&&v>0)&&!(b.inner&&ua==0&&X<0)?rd-Math.hypot(rd-cu,rd-cv):Math.min(cu,cv);if(c<.5)q-=1;else if(c<1)q-=.25}
 if(b.fib){const a=b.fib*Math.PI/180,z=(u*(ua==0?b.sx:1)*Math.cos(a)+v*Math.sin(a)),f=Math.sin(z*2.1+Math.sin((v*Math.cos(a)-u*Math.sin(a))*.35)*.8);if(f<-.55)q-=1}
 if(b.shade)q+=b.shade({ax,sg,u:X,v,w,mw,s,t,iv,mx,n});
 if(b.nail&&ax==1&&sg>0&&v<-hv+1.1&&Math.abs(s)<.7)return hx(n>.5?'#b9dd7c':'#a6cf6b');
 return G[clampI(Math.round(q),9)]}
// ---- skin: every side of every box on one sheet. [name, axis, sign, uAxis, uSign, vAxis, vSign] as Blockbench reads them
const F=[['north',2,-1,0,-1,1,-1],['south',2,1,0,1,1,-1],['east',0,1,2,-1,1,-1],['west',0,-1,2,1,1,-1],['up',1,1,0,1,2,1],['down',1,-1,0,1,2,-1]];
function atlas(){const faces=[];for(const q of B)for(const f of F)faces.push({q,f,w:Math.max(1,Math.round(q.h[f[3]]*4)),h:Math.max(1,Math.round(q.h[f[5]]*4))});
 const W=512;let x=0,y=0,row=0;for(const f of [...faces].sort((a,b)=>b.h-a.h||b.w-a.w)){if(x+f.w>W){x=0;y+=row+1;row=0}f.x=x;f.y=y;x+=f.w+1;row=Math.max(row,f.h)}const H=Math.max(512,Math.ceil((y+row)/256)*256),px=new Uint8Array(W*H*4);
 for(const g of faces){const {q,f,w,h,x,y}=g,[,ax,sg,ua,us,va,vs]=f;let solid=0;for(let j=0;j<h;j++)for(let i=0;i<w;i++){const l=[0,0,0];l[ax]=sg*q.h[ax];l[ua]=us*((i+.5)/w*2-1)*q.h[ua];l[va]=vs*((j+.5)/h*2-1)*q.h[va];const c=paint(q,ax,sg,l);if(!c)continue;const a=((y+j)*W+x+i)*4;px[a]=c[0];px[a+1]=c[1];px[a+2]=c[2];px[a+3]=255;solid++}g.solid=solid}
 return{faces,W,H,px,used:y+row}}
// two faces lying in the same plane, both seen from the same side: they would flicker
function flicker(){const out=[];for(let i=0;i<B.length;i++)for(let j=i+1;j<B.length;j++){const a=B[i],b=B[j];if(a.bone!=b.bone)continue;for(let x=0;x<3;x++)for(const s of [1,-1])for(let y=0;y<3;y++)for(const q of [1,-1]){
 const n=[0,1,2].map(k=>a.R[k][x]*s),m=[0,1,2].map(k=>b.R[k][y]*q);if(n[0]*m[0]+n[1]*m[1]+n[2]*m[2]<.9995)continue;const pa=a.c.map((c,k)=>c+n[k]*a.h[x]),pb=b.c.map((c,k)=>c+m[k]*b.h[y]),d=n[0]*(pa[0]-pb[0])+n[1]*(pa[1]-pb[1])+n[2]*(pa[2]-pb[2]);if(Math.abs(d)>.045)continue;
 let hit=0;for(let g=0;g<400&&!hit;g++){const l=[0,0,0];l[x]=s*a.h[x];l[(x+1)%3]=(hash(g,1,2)*2-1)*a.h[(x+1)%3]*.98;l[(x+2)%3]=(hash(g,3,4)*2-1)*a.h[(x+2)%3]*.98;const w=ap(a.R,l).map((v,k)=>v+a.c[k]);if(inBox(b,w,.06)&&!B.some(z=>z!==a&&z!==b&&inBox(z,w,-.05)))hit=1}
 if(hit)out.push(a.name+' / '+b.name)}}return out}
module.exports={B,BONES,F,G,atlas,flicker,rot,mul,ap,hash,vn,hx,inBox};
