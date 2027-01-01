// The first comic Hulkbuster (Iron Man #304) for the Mk 8 slot: V1's own bone names, real boxes, two skins (env SKIN=A|B)
const hx=s=>[1,3,5].map(i=>parseInt(s.substr(i,2),16));
const SKIN=process.env.SKIN||'A';
const PAL={A:{ // dark .. light
 red:['#1c0206','#45050d','#740a14','#a50f1a','#cb151c','#e6211f','#f2392a','#fb5c3a','#ff8f63'],
 rim:['#2a0a04','#5f1c08','#96330b','#c44d0d','#e36710','#f27d16','#fa9526','#ffb045','#ffd27e'],
 gold:['#2e1a02','#6b4304','#a86d06','#d39409','#eeb90c','#f9d612','#ffe92a','#fff463','#fffbb0'],
 dark:['#060507','#0d0b0f','#17141a','#232028','#322d38','#433d4a','#5a5362','#766e7e','#979099'],glow:['#ffffff','#e8fbff','#bfeeff']},
B:{red:['#15040a','#330812','#520f19','#701920','#8e2622','#a83524','#c04a2a','#d66a3c','#eb9a63'],
 rim:['#1d060a','#420d13','#681a1b','#8a2b20','#a63e24','#bd532b','#d16d37','#e28d51','#f2b680'],
 gold:['#1f1506','#49320f','#74541b','#987329','#b68f38','#cca94c','#dec268','#ecd991','#f9f0c6'],
 dark:['#050406','#0b0a0d','#131116','#1d1a21','#2a262f','#3a3540','#4e4855','#69616f','#8a828d'],glow:['#ffffff','#fff3c8','#ffe08a']}}[SKIN];
for(const k in PAL)PAL[k]=PAL[k].map(hx);
const hash=(a,b,c)=>{const h=Math.sin(a*127.1+b*311.7+c*74.7)*43758.5453;return h-Math.floor(h)};
const vn=(x,y,z)=>{const X=Math.floor(x),Y=Math.floor(y),Z=Math.floor(z),f=v=>v*v*(3-2*v),u=f(x-X),v=f(y-Y),w=f(z-Z);let r=0;for(let i=0;i<8;i++){const a=i&1,b=i>>1&1,c=i>>2;r+=hash(X+a,Y+b,Z+c)*(a?u:1-u)*(b?v:1-v)*(c?w:1-w)}return r};
const mul=(A,C)=>A.map(r=>[0,1,2].map(j=>r[0]*C[0][j]+r[1]*C[1][j]+r[2]*C[2][j])),ap=(A,v)=>A.map(r=>r[0]*v[0]+r[1]*v[1]+r[2]*v[2]);
const rot=(x,y,z)=>{const r=Math.PI/180,[a,b,c]=[x*r,y*r,z*r],s=Math.sin,C=Math.cos;return mul([[C(c),-s(c),0],[s(c),C(c),0],[0,0,1]],mul([[C(b),0,s(b)],[0,1,0],[-s(b),0,C(b)]],[[1,0,0],[0,C(a),-s(a)],[0,s(a),C(a)]]))};
const eul=m=>{const d=180/Math.PI,b=Math.asin(Math.max(-1,Math.min(1,-m[2][0])));return Math.abs(m[2][0])>.99999?[0,b*d,Math.atan2(-m[0][1],m[1][1])*d]:[Math.atan2(m[2][1],m[2][2])*d,b*d,Math.atan2(m[1][0],m[0][0])*d]};
const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],nz=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)},cr=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
// ---- V1's bones, same names and parents; the joints moved to where this body has them
const BONES={root:[null,[0,0,0]],hips:['root',[0,26.5,0]],waist:['hips',[0,28.6,0]],flinch:['waist',[0,34.5,0]],chest:['flinch',[0,34.5,0]],neck:['chest',[0,43.4,-2]],head:['neck',[0,47.6,-2]],backpack:['chest',[0,33.2,5.6]],jet_back:['backpack',[0,34,8]],beam_fx:['chest',[0,34.9,-7.4]]};
for(const [q,x] of [['r',1],['l',-1]]){const b=(n,p,v)=>BONES[n+'_'+q]=[p=='chest'||p=='hips'?p:p+'_'+q,[x*v[0],v[1],v[2]]];
 b('shoulder','chest',[12.3,42.2,0]);b('pod','shoulder',[12.3,43.9,0]);b('arm','shoulder',[12.3,42.2,0]);b('forearm','arm',[12.7,31.5,.2]);b('hand','forearm',[13,20.4,-.2]);
 b('thigh','hips',[5,26.2,0]);b('shin','thigh',[5.8,15.2,.2]);b('foot','shin',[6.2,3.8,.5]);b('jet','foot',[6.3,0,0])}
const B=[];
const one=(bone,name,mat,c,s,r=[0,0,0],o={})=>{const b={bone,name,mat,c,h:s.map(v=>v/2),r,R:rot(...r),id:B.length,sx:1,...o};B.push(b);return b};
const two=(bone,name,mat,c,s,r=[0,0,0],o={})=>{const j=/^(pod|arm|forearm|hand|thigh|shin|foot)$/.test(bone),b=q=>j?bone+'_'+q:bone;const a=one(b('r'),'right_'+name,mat,c,s,r,o);one(b('l'),'left_'+name,mat,[-c[0],c[1],c[2]],s,[r[0],-r[1],-r[2]],{...o,sx:-1,pair:a.id})};
// a round thing made of boxes laid crosswise; its flat ends are round lids. ax = way it points
function drum(bone,name,mat,c,ax,{r,t0,t1,n,cap0,cap1,sx=1,side}){const a=nz(ax);let u=nz(Math.abs(a[2])>.9?[1,0,0]:cr([0,0,-1],a)),v=cr(a,u); // u,v,a right-handed
 if(sx<0&&Math.abs(a[2])<=.9){u=u.map(q=>-q);v=cr(a,u)}
 if(side){ // a little lamp on the side that looks forward
  const f=nz([0,1,2].map(i=>[sx*.25,-.25,-1][i]-a[i]*dot([sx*.25,-.25,-1],a)));const c2=c.map((q,i)=>q+f[i]*side);return drum(bone,name,mat,c2,f,{r,t0:0,t1:t1*.9,n,cap1,sx})}
 const fr={c,a,u,v,r,t0,t1},seg=Math.PI/(2*n)*1,wid=n>1?2*r*Math.tan(seg):r*2,T1=t1-(cap1?.12:0),T0=t0+(cap0?.12:0);
 for(let k=0;k<n;k++){const q=k*Math.PI/n,X=[0,1,2].map(i=>u[i]*Math.cos(q)+v[i]*Math.sin(q)),Y=cr(a,X),m=[0,1,2].map(i=>[X[i],Y[i],a[i]]),e=.05*k;one(bone,name+(n>1?'_'+(k+1):''),mat,c.map((z,i)=>z+a[i]*(T0+T1)/2),[r*2,wid,T1-T0-e*2],eul(m),{fr,strip:1,sx,rd:0})}
 const R2=r;for(const [cm,t,s] of [[cap0,t0,1],[cap1,t1,-1]])if(cm&&n>1)one(bone,name+(s>0?'_under':'_lid'),cm,c.map((z,i)=>z+a[i]*(t+s*.25)),[R2*2,R2*2,.5],eul([0,1,2].map(i=>[u[i],v[i],a[i]])),{fr:{...fr,r:R2},lid:1,sx,rd:0})}
const drum2=(bone,name,mat,c,ax,o)=>{const j=/^(pod|arm|forearm|hand|thigh|shin|foot)$/.test(bone);drum(j?bone+'_r':bone,'right_'+name,mat,c,ax,{...o,sx:1});drum(j?bone+'_l':bone,'left_'+name,mat,[-c[0],c[1],c[2]],[-ax[0],ax[1],ax[2]],{...o,sx:-1})};
// a ring of boxes round the z axis
function ring(bone,name,mat,c,{r,w,z0,z1,n,skip=[]}){for(let k=0;k<n;k++){if(skip.includes(k))continue;const q=k/n*360,a=q*Math.PI/180,m=r-w/2;one(bone,name+'_'+(k+1),mat,[c[0]-Math.sin(a)*m,c[1]+Math.cos(a)*m,c[2]+(z0+z1)/2],[2*r*Math.tan(Math.PI/n)+.02,w,z1-z0-(k%2)*.1],[0,0,q],{rd:0,fr:{c,a:[0,0,1],u:[1,0,0],v:[0,1,0],r,t0:z0,t1:z1},strip:1})}}
// ---- the dome: rows of flat panels lying on a smooth egg shape, [half width, height]; each panel is trimmed to its own slanted sides
const DZ=-2,ROW=[[4.3,41.4],[5.75,43.5],[6.45,45.6],[6.6,47.6],[6.37,49.5],[5.72,51.3],[4.67,52.83],[3.3,54],[1.71,54.72],[.8,54.95]];
// where the thin line of the V runs: [degrees round from the front, height]
const LINE=[[0,47.35],[12.5,48.9],[25,50.5],[35,51.9],[47,52.9],[64,53.4],[84,53.2],[104,52.4]];
const lineAz=y=>{for(let i=1;i<5;i++)if(y<=LINE[i][1])return LINE[i-1][0]+(LINE[i][0]-LINE[i-1][0])*(y-LINE[i-1][1])/(LINE[i][1]-LINE[i-1][1]);return 999};
const domeR=y=>{for(let i=1;i<ROW.length;i++)if(y<=ROW[i][1]||i==ROW.length-1){const [a,p]=ROW[i-1],[b,q]=ROW[i];return a+(b-a)*(y-p)/(q-p)}};
function dome(bone){for(let i=1;i<ROW.length;i++){const [r0,y0]=ROW[i-1],[r1,y1]=ROW[i],n=i>6?8:16,L=Math.hypot(r1-r0,y1-y0),up=[(r1-r0)/L,(y1-y0)/L],tn=Math.tan(Math.PI/n),TH=.8;
 for(let k=0;k<n;k++){const a=k/n*2*Math.PI,S=Math.sin(a),C=Math.cos(a),o=[S,0,-C],X=[C,0,S],Y=[o[0]*up[0],up[1],o[2]*up[0]],Z=cr(X,Y),m=(r0+r1)/2,c=[o[0]*m+Z[0]*TH/2,(y0+y1)/2+Z[1]*TH/2,DZ+o[2]*m+Z[2]*TH/2];
  one(bone,'dome_'+i+'_'+(k+1),'dome',c,[2*Math.max(r0,r1)*tn+(i>6?.7:.24),L,TH],eul([0,1,2].map(q=>[X[q],Y[q],Z[q]])),{rd:0,shell:{r0,r1,L,tn,g:i>6?.3:.13},den:i>6||i<6&&(k<3||k>n-3)?2:1})}}
 const t=ROW[ROW.length-1];one(bone,'dome_top','dome',[0,t[1]-.25,DZ],[t[0]*2.16,.6,t[0]*2.16],[0,0,0],{rd:0,shell:{top:t[0]*1.08}})}
// ---- the head of the new V2 (the user's pick, 2027-01-02), a fifth larger: eight flat sides, low and broad, its front corners and front are the gold face.
// HEAD=round brings the first dome back. Rows: [width, depth, corner cut, height]; the lowest row is a collar that stays on the breast
const HEAD=process.env.HEAD||'low',LB=43.9,LK=1.2,LR=[[9.4,10.2,2,41.4],[10.4,11.2,2.2,43.95],...[[6.8,7.6,1.5,50.1],[8.8,9.2,1.9,51.5],[9.9,10.2,2.15,54.2],[9.7,9.9,2.2,56.9],[8,8.3,2.1,58.7],[5.6,5.9,1.7,59.7],[4.2,4.5,1.3,59.95]].map(([w,d,c,y])=>[w*LK,d*LK,c*LK,LB+(y-50.1)*LK])];
function lowDome(bone){const at=([w,d,c,y],k)=>k%2?{x:w/2-c/2,z:d/2-c/2,h:c*Math.SQRT1_2}:k%4?{x:w/2,z:0,h:d/2-c}:{x:0,z:d/2,h:w/2-c},sgn=[[0,-1],[1,-1],[1,0],[1,1],[0,1],[-1,1],[-1,0],[-1,-1]];
 for(let i=1;i<LR.length;i++){if(i==2)continue;for(let k=0;k<8;k++){const a=k*Math.PI/4,X=[Math.cos(a),0,Math.sin(a)],g=sgn[k],p=at(LR[i-1],k),q=at(LR[i],k),b=[p.x*g[0],LR[i-1][3],DZ+p.z*g[1]],e=[q.x*g[0],LR[i][3],DZ+q.z*g[1]];let d=b.map((v,j)=>e[j]-v);const off=dot(d,X);d=d.map((v,j)=>v-X[j]*off);const L=Math.hypot(...d),Y=d.map(v=>v/L),Z=cr(X,Y),TH=.8,c=b.map((v,j)=>(v+e[j])/2+Z[j]*TH/2),n=i-1;
  one(bone,(i==1?'collar_':'dome_'+n+'_')+(k+1),'dome',c,[2*Math.max(p.h,q.h)+.6,L+.08,TH],eul([0,1,2].map(j=>[X[j],Y[j],Z[j]])),{rd:0,low:{i,k},shell:{r0:p.h,r1:q.h,L,tn:1,g:i>5?.3:.16},den:i>2&&i<7&&(k<2||k>6)?2:1})}}
 const t=LR[LR.length-1];one(bone,'dome_top','dome',[0,t[3]-.25,DZ],[t[0]+.1,.5,t[1]+.1],[0,0,0],{rd:0,low:{i:9,k:0},shell:{top:9,oct:[t[0]/2,t[1]/2,t[2]]}})}
// the gold face, seen from straight ahead: x from the middle, y up from the chin (V2's drawing), in this suit's own paint and with its comic eyes
function lowFace(x,y,lit,P){const g=e=>P.gold[cl(lit+e)];if(y>8.1)return null;
 const top=x<1.9?6.35-x*.08:x<2.5?6.3+(x-1.9)*2.6:x<3.6?7.85-(x-2.5)*.5:x<4.4?7.3-(x-3.6)*3.4:4.6-(x-4.4)*1.2;if(y>top)return y<top+.3?P.red[1]:null;if(y>top-.25)return g(1.3);if(x<1.9&&y>top-.6)return g(-1.3);
 const ey=4.75+(x-1)*.4,h=.2+Math.min(.22,(x-.8)*.2);if(x>.8&&x<3.1){const e=y-ey;if(Math.abs(e)<h){const q=P.glow[x<1.15?2:x>2.75?1:0].slice();q.glow=1;return q}if(e>0&&e<h+.5)return P.dark[1];if(e<0&&-e<h+.24)return P.dark[1]}
 if(x>.9&&x<3.2&&y>ey&&y<ey+1.2)return g(1);
 if(x>2.3&&x<3.95){const v=(y-2.45)-(x-2.4)*.62;if(Math.abs(v)<.5)return P.dark[Math.abs(v)<.2?0:2];if(v>=.5&&v<.78)return g(1.1);if(v<=-.5&&v>-.75)return g(-1.4)}
 if(y<.55)return P.red[2];if(y<.95)return g(-2);if(x<2.2&&Math.abs(y-3.45+x*.18)<.13)return g(-1.8);if(Math.abs(x-1.75-(y-2)*.1)<.13&&y<3.1)return g(-1.5);if(x<.13&&y<3.2)return g(-1);if(y>3.6&&y<4.3&&x>.35&&x<.62)return g(-1.3);return g(x<.5?.7:0)}
// a thin raised strip between two spots on the dome
const onDome=(bone,name,mat,p,q,s,k)=>{const at=([d,y])=>{const a=d*s*Math.PI/180,r=domeR(y)+.02;return[Math.sin(a)*r,y,DZ-Math.cos(a)*r]},a=at(p),b=at(q),c=a.map((v,i)=>(v+b[i])/2),Y=nz(b.map((v,i)=>v-a[i])),n=nz([c[0]/6.6,(c[1]-47.6)/8,(c[2]-DZ)/6.6]),Z=nz([0,1,2].map(i=>-n[i]+Y[i]*dot(n,Y))),X=cr(Y,Z);
 one(bone,name,mat,c.map((v,i)=>v+Z[i]*(.12-k%2*.05)),[.5,Math.hypot(...b.map((v,i)=>v-a[i]))+.25,.55],eul([0,1,2].map(i=>[X[i],Y[i],Z[i]])),{rd:0,sx:s})};
// an upright limb with its four long edges cut off: [width, height, depth], how much is cut. Shaded as one round thing
const tube=(bone,name,mat,c,[w,h,d],cut,o={})=>{const ov={c,w,h,d},r=[0,0,o.rz||0],put=(n,p,s,ry)=>{const q=rot(0,0,r[2]),e=ry?eul(mul(q,rot(0,ry,0))):r,v=ap(q,p);two(bone,name+n,mat,c.map((z,i)=>z+v[i]),s,e,{...o,rd:0,ov:1,tc:c,tw:[w,h,d]})};
 put('',[0,0,0],[w,h,d-2*cut],0);put('_deep',[0,0,0],[w-2*cut,h-.1,d],0);const k=cut/2+.01,W=cut*Math.SQRT2;
 for(const [i,sx,sz] of [[1,1,-1],[2,1,1],[3,-1,1],[4,-1,-1]])put('_edge_'+i,[sx*(w/2-k-W*.354),-.0,sz*(d/2-k-W*.354)],[W+.02,h-.2,W],sx*sz>0?45:-45)};
require('./shape.js')({HEAD,lowDome,LB,LK,dome,onDome,LINE,tube,one,two,drum,drum2,ring});
for(const b of B){b.rad=Math.hypot(...b.h);b.near=B.filter(q=>q!==b&&!(b.fr&&q.fr&&q.fr.c===b.fr.c)&&Math.hypot(q.c[0]-b.c[0],q.c[1]-b.c[1],q.c[2]-b.c[2])<Math.hypot(...b.h)+Math.hypot(...q.h)+1)}
const inBox=(b,p,g=0)=>{const d=[p[0]-b.c[0],p[1]-b.c[1],p[2]-b.c[2]];for(let j=0;j<3;j++)if(Math.abs(d[0]*b.R[0][j]+d[1]*b.R[1][j]+d[2]*b.R[2][j])>b.h[j]+g)return false;return true};
const cl=(v,n=8)=>Math.max(0,Math.min(n,Math.round(v)));
// the mask, drawn straight onto the dome: x sideways along the curve, y up. Nothing outside its outline
const FS=1.2;
function facePx(X,y,out,P){const x=Math.abs(X),wd=y>-.3?2.5:y>-1.5?2.5-(-.3-y)*.62:1.76-Math.max(0,-2.3-y)*.35,yv=.62+x*1.3,ye=-.12+(x-1.3)*.34;
 if(y<-3||y>3||x>wd)return y>-3.25&&y<3&&x<wd+.25?P.red[1]:null;if(y>yv+.25)return null;if(y>yv-.02)return P.red[0];
 if(x>.45&&x<2.15){const d=y-ye,h=.17+(x-.45)*.07;if(Math.abs(d)<h){const q=P.glow[x<.8?2:x>1.8?1:0].slice();q.glow=1;return q}if(d>0&&d<h+.32||d<0&&d>-h-.14)return P.dark[1]}
 if(wd-x<.2)return P.gold[2];if(y<-1.25&&y>-2&&Math.abs(x-.95-(-1.25-y)*.15)<.14)return P.gold[2];if(Math.abs(y+2.05)<.15&&x<.85)return P.dark[2];if(y>-1.3&&y<-.5&&Math.abs(x-.42)<.13)return P.gold[3];
 return out(P.gold,5.3+y*.4+(x<.35?.8:0)-(x>1.7?.9:0)-(y<-2.2?.6:0))}
function paint(b,ax,sg,l){
 const P=PAL,ua=ax==0?2:0,va=ax==1?2:1,hu=b.h[ua],hv=b.h[va],g=v=>Math.floor(v*2+1e-6)/2+.25,u=l[ua],v=l[va],s=u/hu,t=v/hv,X=u*(ua==0?b.sx:1);
 const r=ap(b.R,l),w=[r[0]+b.c[0],r[1]+b.c[1],r[2]+b.c[2]],mw=[w[0]*b.sx,w[1],w[2]],iu=Math.floor((X+hu)*2),iv=Math.floor((v+hv)*2),n=hash(iu,iv,(b.pair??b.id)*7+ax*3+sg);
 const nrm=[0,1,2].map(i=>b.R[i][ax]*sg),U=[0,1,2].map(i=>b.R[i][ua]),V=[0,1,2].map(i=>b.R[i][va]);
 let ao=0;for(const [d,k] of [[.5,1],[1.1,.6]])for(let a=0;a<8;a++){const q=a*Math.PI/4,e=d*1.1,p=[0,1,2].map(i=>w[i]+nrm[i]*.45*d+(U[i]*Math.cos(q)+V[i]*Math.sin(q))*e);for(const z of b.near)if(inBox(z,p)){ao+=k;break}}ao/=12.8;
 const out=(p,q,gl)=>{const c=p[cl(q)].slice();if(gl)c.glow=1;return c};
 if(b.shell){const S=b.shell;if(S.oct){const [A,C,c]=S.oct,x=Math.abs(w[0]),z=Math.abs(w[2]-DZ);if(ax!=1||sg<0||x+z>A+C-c+.1)return null}else if(S.top){if(ax!=1||sg<0||Math.hypot(u,v)>S.top+.1)return null}else{if(ax!=2||sg>0)return null;if(Math.abs(u)>(S.r0+(S.r1-S.r0)*(v/S.L+.5))*S.tn+S.g)return null}
  if(b.low){const {i,k}=b.low,N=nz([w[0]/6,(w[1]-48.5)/7,(w[2]-DZ)/6.1].map((v,j)=>v*.6+nrm[j]*.7)),front=k<2||k>6,x=Math.abs(w[0])/LK,y=(w[1]-LB)/LK;let e=3.9+N[1]*2+(N[2]<0?.9:.45)*Math.abs(N[2])-ao*2.2+(n-.5)*.4+(vn(mw[0]*.45,mw[1]*.45,mw[2]*.45)-.5)*.5;
   if(i==1)return out(P.dark,4.2+N[1]*1.5+(v>hv-.55?2.2:0)-ao*1.5);
   if(front&&i>2&&i<7){const f=lowFace(x,y,5.1+N[1]*1.1-ao*2-(k?.7:0)+(n-.5)*.3,P);if(f)return f}
   if((k==2||k==6)&&i<6&&w[2]<DZ-1.2&&y>2.6&&y<5-(w[2]-DZ+5.9)*.1)return out(P.gold,4.6+N[1]-(w[2]>DZ-1.75?1.8:0));
   const hw=(S.r0+(S.r1-S.r0)*(v/S.L+.5))-Math.abs(u),plate=k==2||k==6?hw:front?(k?((k==1)==(u>0)?hw:9):9):(k==4?9:((k==3)==(u<0)?hw:9));if(i<6&&plate<.55)e-=1.6;if(i==6&&v<-hv+.5||i==5&&v>hv-.5&&!front)e-=1.5;if(k==4&&i<6&&Math.abs(w[0])<.27)e-=1.4;
   const hi=dot(N,nz([-.32,.8,-.5]));if(hi>.985)e+=1.4;else if(hi>.955)e+=.6;return out(P.red,e)}
  const an=Math.atan2(w[0],DZ-w[2]),R=domeR(w[1]),fc=S.top||Math.abs(an)>.75?null:facePx(an*R/FS,(w[1]-46.45)/FS,out,P);if(fc)return fc;
  const N=nz([w[0]/6.6,(w[1]-47.6)/(w[1]>47.6?7.4:11),(w[2]-DZ)/6.6]),az=Math.abs(an)*180/Math.PI;
  let e=3.7+N[1]*2.3+(N[2]<0?1:.5)*Math.abs(N[2])-ao*2.2+(n-.5)*.4+(vn(mw[0]*.45,mw[1]*.45,mw[2]*.45)-.5)*.6;
  const hi=dot(N,nz([-.32,.8,-.5]));if(hi>.985)e+=1.5;else if(hi>.955)e+=.7;
  if(Math.abs(az-104)<2.4&&w[1]<53)e-=1.7;if(az>104&&Math.abs(w[1]-47.3)<.26)e-=1.5;if(az>40&&az<102&&Math.abs(w[1]-(44.6+(az-40)*.02))<.26)e-=1.5;
  if(w[1]>47.3&&w[1]<52.9&&az<104){const d=(az-lineAz(w[1]))*Math.PI/180*domeR(w[1]);if(d>.2&&d<.75)e-=1.5;else if(d>0)e-=.55}else if(az<104&&w[1]<=47.3)e-=.45;
  return out(P.red,e)}
 // ------ round things: shaded as one smooth ball, whatever box the spot lies on
 if(b.fr){const f=b.fr,d=[0,1,2].map(i=>w[i]-f.c[i]),T=dot(d,f.a),x=dot(d,f.u),y=dot(d,f.v),q=Math.hypot(x,y),th=Math.atan2(y,x),end=Math.abs(dot(nrm,f.a))>.9,rad=nz([0,1,2].map(i=>f.u[i]*x+f.v[i]*y+1e-6));
  if(b.lid&&end&&q>f.r-.25)return null;if(b.lid&&!end)return null;
  const k=b.mat,dome=/^dome|^rim|cavity/.test(k),podk=/^pod/.test(k);
  // distance from a joint line every `deg` degrees, in units
  const line=(deg,off=0)=>{const a=deg*Math.PI/180;let z=((th-off*Math.PI/180)%a+a)%a;z=Math.min(z,a-z);return z*q};
  let N=dome?nz([w[0]/6.9,(w[1]-48.1)/6.9,(w[2]+1.4)/7]):podk?nz([0,1,2].map(i=>rad[i]*Math.min(1,q/5.6)+f.a[i]*(T+1.6)*.3)):end?nrm:rad;if(k=='podunder')N=nrm;
  const lit=3.9+N[1]*2.1+Math.abs(N[2])*.7*(N[2]<0?1:.5)-ao*2.6+(n-.5)*.45;
  if(k=='rim'){const fwd=end&&nrm[2]<0;if(fwd)return out(P.rim,(q>6.1?3.2:5.2)+N[1]*1.7-ao*2+(n-.5)*.4);if(dot(nrm,rad)<-.5)return out(P.red,1.6+N[1]*.6-ao);return T<-.9?out(P.rim,lit+.4):T<-.4?P.red[1]:out(P.red,lit)}
  if(k=='cavity'){const h=Math.floor(w[1]*2)%3==0;return out(P.red,(q>4.6?1.2:q>3.9?2.2:1.2)+(h&&q>3.4?.9:0)+N[1]*.5)}
  if(k=='dome'){let e=lit+.2;if(Math.abs(Math.abs(w[0])-3.4)<.26&&w[1]>48)e-=1.8;const hi=dot(N,nz([-.35*Math.sign(w[0]||1),.85,-.4]));if(hi>.985)e+=1.4;return out(P.red,e)}
  if(k=='podskirt'){let e=lit+.3;if(T-f.t0<.45)e-=1.6;if(line(60,30)<.28)e-=2;return out(P.rim,e)}
  if(k=='podunder')return q>f.r-.9?out(P.rim,2):out(P.dark,Math.floor(q*1.1)%2?1:2);
  if(k=='pod'){let e=lit+.1;if(line(60,0)<.3)e-=2;if(T-f.t0<.5)e-=1.8;const a=((th*180/Math.PI)%60+60)%60;if(a>12&&a<34&&Math.abs(T-.5)<.28)e-=1.6;return out(P.red,e)}
  if(k=='podtop'){if(end&&q<3.9)return P.dark[1];let e=lit+.5;if(line(60,0)<.3)e-=2;if(!end&&T-f.t0<.4)e-=1.3;if(end&&f.r-q<.5)e-=.9;const hi=dot(N,nz([-.3*b.sx,.9,-.3]));if(hi>.985)e+=1;if(end&&q<4.7)e-=.9;return out(T>1.7?P.rim:P.red,e)}
  if(k=='podlip'){if(end&&q<2.9)return P.dark[1];return out(P.rim,lit+.9-(end&&f.r-q<.5?1:0)-(line(90,45)<.3?1.5:0))}
  if(k=='disc'){if(!end)return out(P.gold,2.5);const z=dot(d,nz([f.u[0]*.6+f.v[0],f.u[1]*.6+f.v[1],f.u[2]*.6+f.v[2]]));let e=q>f.r-.55?3:5.2+z*.45;if(Math.abs(z+.55)<.28)e=2.6;if(z<-.8&&Math.floor(z*2+40)%2)e-=1;const c=P.gold[cl(e)].slice();if(q<=f.r-.55&&e>4.5)c.glow=1;return c}
  if(k=='lamp'){if(!end&&!b.strip)return null;if(!end)return P.red[1];const c=P.gold[7].slice();c.glow=1;return c}
  if(k=='joint'){let e=lit+.4;if(f.t1-T<.5)e-=1.3;return out(P.red,e)}
  if(k=='hub'){if(q>f.r-.65)return out(P.red,lit+.8);if(q>f.r-1.15)return P.dark[1];return out(P.gold,4.6+w[1]*0+(dot(d,f.v)*Math.sign(f.v[1]||1))*.9+(q<.5?-2:0))}
  if(k=='thruster'){return out(P.red,lit-(f.t1-T<.5?-.6:0)-(f.t1-T>.5&&f.t1-T<1?2:0))}
  if(k=='jet'){if(q>f.r-.6)return out(P.rim,4.6);return q>f.r-1.1?P.dark[1]:out(P.dark,Math.floor(w[1]*2)%2?5:2)}
  return [255,0,255]}
 if(b.ov){const c=[b.tc[0]*b.sx,b.tc[1],b.tc[2]],[W,H,D]=b.tw,d=[w[0]-c[0],w[1]-c[1],w[2]-c[2]],rz=(b.rz||0)*b.sx*Math.PI/180,X=(d[0]*Math.cos(rz)+d[1]*Math.sin(rz))*b.sx,Y=d[1]*Math.cos(rz)-d[0]*Math.sin(rz),top=Math.abs(nrm[1])>.9,e=H/2-Math.abs(Y),y=Y/(H/2),N=top?nrm:nz([X/W*b.sx*1.1,y*Math.abs(y)*.55+.12,d[2]/D*1.1]);
  let q=3.95+N[1]*2.1+(N[2]<0?.95:.4)*Math.abs(N[2])-ao*2.7+(n-.5)*.35+(vn(mw[0]*.4,mw[1]*.4,mw[2]*.4)-.5)*.5+(b.tone||0);
  if(!top){if(e<.5&&H>1.5)q+=Y>0?.9:-1.3;if(b.ln==1&&(Math.abs(Y+H*.2)<.26&&d[2]>-D*.2||Math.abs(d[2]+D*.2)<.26&&Y<-H*.2))q-=1.7;if(b.ln==2&&Math.abs(Y-H*.28)<.26)q-=1.6;if(b.mat=='sleeve'&&Math.abs(Y+.3)<.26)q-=1.8}else{const r=Math.max(Math.abs(X)/W,Math.abs(d[2])/D)*2;if(r>.88)q+=.4}
  return out(b.mat=='sleeve'?P.gold:P.red,q+(b.mat=='sleeve'?.7:0))}
 // ------ plates
 const cu=hu-Math.abs(u),cv=hv-Math.abs(v),rd=b.rd??Math.min(1.2,Math.min(hu,hv)*.6),c0=cu<rd&&cv<rd?rd-Math.hypot(rd-cu,rd-cv):Math.min(cu,cv);if(rd>.3&&c0<-.05)return null;
 const bend=b.mat=='vpoint'||b.mat=='knee'||b.mat=='crest'?.25:.8,N=nz([0,1,2].map(i=>nrm[i]+(U[i]*s*Math.abs(s)+V[i]*t*Math.abs(t))*bend));
 const m=b.mat,K={red:P.red,skull:P.red,pec:P.red,finger:P.red,band:P.red,trunk:P.red,bootrib:P.red,crest:P.red,ribs:P.dark,dark:P.dark}[m]||P.gold;
 let q=3.9+N[1]*2+(N[2]<0?.7:.35)*Math.abs(N[2])-ao*2.9+(n-.5)*.45+(vn(mw[0]*.45,mw[1]*.45,mw[2]*.45+b.id)-.5)*.5+(b.tone||0);
 const small=Math.min(hu,hv)<.75;if(!small){if(c0<.5)q-=v>hv*.5?.2:1.1;else if(c0<1&&v>0)q+=.7}else if(c0<.3)q-=.5;
 const near=(a,b,w=.26)=>Math.abs(a-b)<w;
 if(m=='red'&&!small&&hu>1.8&&hv>1.8){ // joint lines on the big plates
  const k=(b.pair??b.id)%3;if(k==0&&near(v,-hv*.35)&&X>-hu*.5)q-=1.7;if(k==1&&near(X,hu*.35)&&v<hv*.3)q-=1.7;if(k==2&&(near(v,hv*.3)&&X<hu*.2||near(X,hu*.2)&&v>hv*.3))q-=1.7}
 if(m=='pec'&&ax==2&&sg<0){const lip=-hv+1.1+Math.abs(X+.5)*.1;if(v<lip+.9&&v>lip-.15)return out(P.rim,5.6-(lip+.9-v)*.5+(n-.5)*.6+(Math.abs(X)<1.6?1.6:0)-(X<-hu+1?2:0));if(v<=lip-.15)q=1.2;if(near(X,-hu+.75)&&v<1)q-=1.6;if(near(v,hv*.42+X*.12)&&X>.4)q-=1.8;if(near(X,2.9)&&v>hv*.42)q-=1.4}
 if(m=='band'){q-=.9;if(Math.floor(v*2+20)%2==0&&ax!=1)q-=1}
 if(m=='trunk'){if(near(v,-hv*.1))q-=1.8;if(near(Math.abs(X),hu*.55)&&v<hv*.3)q-=1}
 if(m=='bootrib'){if(v<-.1&&ax!=1)q-=1.8;else q+=.5}
 if(m=='finger'){q+=.4;if(ax!=2&&hv-Math.abs(ax==1?v:0)<.0)q-=0;if((ax==0?cu:ax==1?cv:9)<.5)q-=1.7}
 if(m=='crest')q=5.6+t*.4-(ax!=2?1.6:0);
 if(m=='skull'){if(near(v,1.2)&&ax!=1)q-=1;q-=.3}
 if(m=='dark'){q=q*.42+.5;if(Math.floor(v*2+40)%3==0&&ax!=1)q-=1}
 if(m=='ribs'){q=q*.5+.8;if(iv%2==0&&ax!=1)q-=1.4;if(iv%2&&n>.2&&ax==2)q+=.7}
 if(m=='muscle'){q+=.9;if(c0<.5&&v<0)q-=1.4;if(ax==2&&near(X+v*.5,hu*.35)&&v<0)q-=.9}
 if(m=='vpoint'&&ax==2&&sg<0){const a=X*b.sx,d=Math.min(hu+u,hv+v,hu-u,hv-v);/*turned 45: lower corner = both -*/if(hu+u<1||hv+v<1)return out(P.red,d<.5?3.4:5.6);if(hu+u<1.5||hv+v<1.5)return P.red[1];const y=w[1]-b.c[1];if(y>1.55)return P.red[1];return out(P.gold,5.2+y*.7)}
 if(m=='vpoint')return out(P.red,2.6+N[1]*1.5);
 if(m=='strap'){if(ax!=1){const a=Math.floor((u+40)*1)%2;q=(c0<.45?2.2:4.9)+(a&&c0>.45?-1.9:0)+N[1]-ao}else q-=.8}
 if(m=='strapv'){q=(Math.min(cu)<.4?2.4:5)+(iv%2&&cu>.4?-2:0)-ao}
 if(m=='buckle'&&ax==2&&sg<0){const d=Math.hypot(u,v);if(d<.62)return P.dark[1];if(d<1)return P.gold[2];q=5.6-(c0<.4?2:0)+t}
 if(m=='sleeve'){q+=.9;if(near(v,-.6)&&ax!=1)q-=1.8}
 if(m=='knee'){q+=.7;if(ax==2){const z=hu-Math.max(0,v-hv+2.6)*.75;if(Math.abs(X)>z)return null;if(z-Math.abs(X)<.5)q-=1}else if(ax==0&&v>hv-2.6)return null;else if(ax==1&&sg>0)return null;if(ax==2&&sg<0){if(near(v,.3)&&X>-.6)q-=2.2;if(near(X,-.6)&&v<.3&&v>-1.4)q-=2.2;if(v>1.4&&Math.abs(X)<2)q+=.6}}
 if(m=='kneelow'){if(ax==2&&sg<0){const taper=hu-.05-Math.max(0,hv-.8-v)*.27;if(Math.abs(X)>taper)return null;const c=P.rim;return out(c,7+t*.8-(iv%3==0?3.6:0)-(taper-Math.abs(X)<.5?2:0)-ao)}if(ax==0)return out(P.rim,iv%3==0?1.6:3.4);if(ax==1)return sg>0&&Math.abs(X)>hu-1?null:out(P.rim,2.4)}
 if(m=='kneecore')q-=1.2;
 if(m=='kneeside'){q-=.5;if(ax==0&&iv%3==0)q-=1}
 if(m=='vent'&&ax==0){q=4.7+t*.8+(c0<.5?-2.2:c0<1?.9:0)-ao*1.2}
 if(m=='slat'){q=ax==1?(nrm[1]>0?6.6:2):5.6+t*1.2-ao*1.6;if(ax==2)q-=1.2}
 return out(K,q)}
const F=[['north',2,-1,0,-1,1,-1],['south',2,1,0,1,1,-1],['east',0,1,2,-1,1,-1],['west',0,-1,2,1,1,-1],['up',1,1,0,1,2,1],['down',1,-1,0,1,2,-1]];
// a side that lies wholly inside other boxes of the same bone is never seen: left out, which saves texture
const buried=(b,ax,sg)=>{const ua=(ax+1)%3,va=(ax+2)%3,nr=b.near.concat(B.filter(q=>q!==b&&b.fr&&q.fr&&q.fr.c===b.fr.c)).filter(q=>q.bone==b.bone&&q.mat!='face'&&q.mat!='rim');for(let i=0;i<=8;i++)for(let j=0;j<=8;j++){const l=[0,0,0];l[ax]=sg*(b.h[ax]+.02);l[ua]=(i/4-1)*b.h[ua]*.99;l[va]=(j/4-1)*b.h[va]*.99;const w=ap(b.R,l).map((v,k)=>v+b.c[k]);
 if(!nr.some(q=>{if(!inBox(q,w,-.03))return false;const c=Math.min(1.7,q.rd??1.2);if(q.lid||q.mat=='knee'||q.mat=='kneelow')return false;if(c<=.3)return true;const d=[0,1,2].map(k=>q.h[k]-Math.abs((w[0]-q.c[0])*q.R[0][k]+(w[1]-q.c[1])*q.R[1][k]+(w[2]-q.c[2])*q.R[2][k])).sort((a,b)=>a-b);return d[1]>c}))return false}return true};
function atlas(){const faces=[];let skipped=0;for(const q of B)for(const f of F){if(buried(q,f[1],f[2])){skipped++;faces.push({q,f,w:1,h:1,x:0,y:0,solid:0,skip:1});continue}faces.push({q,f,w:Math.max(1,Math.round(q.h[f[3]]*4*(q.den||1))),h:Math.max(1,Math.round(q.h[f[5]]*4*(q.den||1)))})}
 // paint first, drop the empty ones, then pack
 for(const g of faces){if(g.skip)continue;const {q,f,w,h}=g,[,ax,sg,ua,us,va,vs]=f;g.solid=0;g.px=new Uint8Array(w*h*4);g.gl=new Uint8Array(w*h);for(let j=0;j<h;j++)for(let i=0;i<w;i++){const l=[0,0,0];l[ax]=sg*q.h[ax];l[ua]=us*((i+.5)/w*2-1)*q.h[ua];l[va]=vs*((j+.5)/h*2-1)*q.h[va];const c=paint(q,ax,sg,l);if(!c)continue;g.px.set([c[0],c[1],c[2],255],(j*w+i)*4);if(c.glow)g.gl[j*w+i]=1;g.solid++}}
 const W=512;let x=0,y=0,row=0;for(const f of faces.filter(f=>f.solid).sort((a,b)=>b.h-a.h||b.w-a.w)){if(x+f.w>W){x=0;y+=row+1;row=0}f.x=x;f.y=y;x+=f.w+1;row=Math.max(row,f.h)}const H=y+row<=256?256:y+row<=512?512:1024,px=new Uint8Array(W*H*4),glow=new Uint8Array(W*H*4);
 for(const g of faces)if(g.solid)for(let j=0;j<g.h;j++)for(let i=0;i<g.w;i++){const a=((g.y+j)*W+g.x+i)*4,o=(j*g.w+i)*4;px.set(g.px.subarray(o,o+4),a);if(g.gl[j*g.w+i])glow.set(g.px.subarray(o,o+4),a)}
 return{faces,W,H,px,glow,used:y+row,skipped}}
function flicker(){const out=[];for(let i=0;i<B.length;i++)for(let j=i+1;j<B.length;j++){const a=B[i],b=B[j];if(a.bone!=b.bone||a.shell&&b.shell&&a.name.split('_')[1]==b.name.split('_')[1]||a.lid&&b.fr&&a.fr.c===b.fr.c||b.lid&&a.fr&&a.fr.c===b.fr.c||Math.hypot(...a.c.map((v,k)=>v-b.c[k]))>a.rad+b.rad)continue;for(let x=0;x<3;x++)for(const s of [1,-1])for(let y=0;y<3;y++)for(const q of [1,-1]){
 const n=[0,1,2].map(k=>a.R[k][x]*s),m=[0,1,2].map(k=>b.R[k][y]*q);if(dot(n,m)<.9995)continue;const pa=a.c.map((c,k)=>c+n[k]*a.h[x]),pb=b.c.map((c,k)=>c+m[k]*b.h[y]),d=dot(n,pa.map((v,k)=>v-pb[k]));if(Math.abs(d)>.045)continue;
 let hit=0;for(let g=0;g<400&&!hit;g++){const l=[0,0,0];l[x]=s*a.h[x];l[(x+1)%3]=(hash(g,1,2)*2-1)*a.h[(x+1)%3]*.98;l[(x+2)%3]=(hash(g,3,4)*2-1)*a.h[(x+2)%3]*.98;const w=ap(a.R,l).map((v,k)=>v+a.c[k]);if(inBox(b,w,.06)&&!B.some(z=>z!==a&&z!==b&&inBox(z,w,-.02)))hit=1}
 if(hit)out.push(a.name+' / '+b.name)}}return[...new Set(out)]}
module.exports={HEAD,B,BONES,F,PAL,SKIN,atlas,flicker,rot,eul,mul,ap,dot,hash,inBox};
