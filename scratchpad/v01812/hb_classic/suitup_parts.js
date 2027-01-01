// The suit cut into real hollow pieces, the workshop pod round it, the pilot. Units and axes as in model.js (right = +x, he faces -z, 1 unit = 0.9/16 block)
const R=require('./render.js'),M=R.M,{rot,mul,ap,dot,hash,inBox,B,PAL}=M,AT=R.atlas();
const Q_TILT=+(process.env.TILT||20),SPLIT=1,PS=.9375/.9;// where front and back part; a skin pixel of the pilot in units
// ---- rigid moves
const I=[[1,0,0],[0,1,0],[0,0,1]],T=p=>({R:I,t:p}),mA=(...a)=>a.reduce((p,q)=>({R:mul(p.R,q.R),t:ap(p.R,q.t).map((v,i)=>v+p.t[i])})),pt=(a,p)=>ap(a.R,p).map((v,i)=>v+a.t[i]);
const about=(piv,m,off=[0,0,0])=>{const q=ap(m,piv);return{R:m,t:piv.map((v,i)=>v+off[i]-q[i])}},turn=(piv,r,off)=>about(piv,rot(...r),off);
const nz=R.nrm,cr=R.cross,cols=(x,y,z)=>[0,1,2].map(i=>[x[i],y[i],z[i]]);
// a frame whose -y looks along d, its front (-z) as near to f as it goes
const down=(d,f=[0,0,-1])=>{const y=nz(d).map(v=>-v);let z=nz(f).map(v=>-v);const x=nz(cr(y,z));return cols(x,y,cr(x,y))};
// ---- the pilot: limbs in their own space, feet at 0
const LIMB={head:[[-4,24,-4],[4,32,4],[0,24,0]],body:[[-4,12,-2],[4,24,2],[0,24,0]],arm_r:[[4,12,-2],[8,24,2],[5,22,0]],arm_l:[[-8,12,-2],[-4,24,2],[-5,22,0]],leg_r:[[0,0,-2],[4,12,2],[2,12,0]],leg_l:[[-4,0,-2],[0,12,2],[-2,12,0]]};
for(const k in LIMB)LIMB[k]=LIMB[k].map(v=>v.map(q=>q*PS));
// seated in the hanging suit: feet LIFT above the soles, arms out into the sleeves, legs apart into the thighs
const LIFT=18.2,PZ=-1.5,seatArm=s=>{const p=[s*5.21,LIFT+22.9,PZ],to=[s*12.5,33.7,-1.1];return down([0,1,2].map(i=>to[i]-p[i]))};
const SEAT={};for(const k in LIMB){const s=k.endsWith('_r')?1:-1,m=k.startsWith('arm')?seatArm(s):k.startsWith('leg')?rot(0,0,s*Q_TILT):I;SEAT[k]=mA(T([0,LIFT,PZ]),about(LIMB[k][2],m))}
const inLimb=(k,a,p,g=0)=>{const d=p.map((v,i)=>v-a.t[i]),[lo,hi]=LIMB[k];for(let j=0;j<3;j++){const v=d[0]*a.R[0][j]+d[1]*a.R[1][j]+d[2]*a.R[2][j];if(v<lo[j]-g||v>hi[j]+g)return false}return true};
// the pilot has to get in from the front: walls that stand in the way have an opening as wide as the limb. They are whole again once the front is shut
const inWay=w=>{const o=[];if(w[2]>3.6)return null;for(const k in LIMB){if(w[2]>SPLIT&&k!='head')continue;for(let z=w[2]-.5;z>-7;z-=.7)if(inLimb(k,SEAT[k],[w[0],w[1],z],.45)){o.push(k);break}}return o.length?o:null};
// ---- which piece a spot of the suit belongs to
const LINE=[[0,47.35],[12.5,48.9],[25,50.5],[35,51.9],[47,52.9],[64,53.4],[84,53.2],[104,52.4]],lineAz=y=>{if(y>=53.4)return 999;for(let i=1;i<6;i++)if(y<=LINE[i][1])return LINE[i-1][0]+(LINE[i][0]-LINE[i-1][0])*(y-LINE[i-1][1])/(LINE[i][1]-LINE[i-1][1]);return 999};
// the dome's lowest edge, up to here, stays on the breast as a collar: its folded sides can then swing free of the shoulders
const LOW=(process.env.HEAD||'low')=='low',RING=LOW?43.99:45.3;
function pieceOf(b,w){const k=b.bone.replace(/_[rl]$/,''),s=w[0]>0?'r':'l',n=b.name.replace(/^(right|left)_/,''),bs=b.bone.slice(-1);
 if(k=='head'){if(n=='dome_neck')return null;if(LOW){if(b.low&&b.low.i==1)return w[2]>SPLIT?'back':'torso_'+s;if(n=='brow_ridge')return 'face';if(/^ear/.test(n))return 'cheek_'+s;const {i,k:q}=b.low;return (q<2||q>6)&&i<7?'face':(q==2||q==6)&&i<6?'cheek_'+(q==2?'r':'l'):'helmB'}if(w[1]<RING&&n!='chin'&&!/^crest/.test(n)&&!(Math.abs(Math.atan2(w[0],-2-w[2]))*Math.hypot(w[0],w[2]+2)<3.3))return w[2]>SPLIT?'back':'torso_'+s;if(n=='chin'||/^crest/.test(n))return 'face';const az=Math.abs(Math.atan2(w[0],-2-w[2]))*180/Math.PI,rad=Math.hypot(w[0],w[2]+2),fx=az*Math.PI/180*rad;
  if(w[1]<47.35?fx<3.3:w[1]<50.3&&fx<3.3||az<lineAz(w[1])&&az<104)return 'face';if(az>104||w[1]>54.6)return w[1]>53&&az<104?'face':'helmB';return 'cheek_'+s}
 if(k=='pod')return 'pod_'+bs;if(k=='forearm'||k=='hand')return 'fore_'+bs;
 const back=w[2]>SPLIT;if(k=='backpack')return 'back';
 if(!back){if(/^knee_(plate|lower|core|lower_core|out|in)$/.test(n))return 'knee_'+bs;if(/^strap|buckle/.test(n))return 'strap_'+bs;if(/^abs|^oblique/.test(n))return 'abs';if(/pec$/.test(n))return 'pec_'+(b.sx>0?'r':'l');if(n=='v_point')return 'vpoint'}
 const x=Math.abs(w[0]);
 if(/thigh|shin|foot/.test(k))return back||x<(k=='thigh'?2.5:3.3)&&w[2]>-3.4?'back':'legF_'+bs;
 if(k=='arm')return back||x<10.2&&w[2]>-3?'back':'armF_'+bs;
 return back?'back':'torso_'+s}
const MEMB={};// piece -> boxes that have a spot in it
// ---- cut every painted side into the pieces, leaving out what lies inside the same piece
const PW={};{const list=new Map();
 const near=new Map(B.map(b=>[b,B.filter(q=>q!==b&&Math.hypot(...q.c.map((v,i)=>v-b.c[i]))<q.rad+b.rad)]));
 for(const g of AT.faces){if(!g.solid)continue;const b=g.q,[,ax,sg,ua,us,va,vs]=g.f,hu=b.h[ua],hv=b.h[va];const by={},dcs={},clear=[];
  for(let j=0;j<g.h;j++)for(let i=0;i<g.w;i++){const o=((g.y+j)*AT.W+g.x+i)*4;if(AT.px[o+3]<128){clear.push(j*g.w+i);continue}const l=[0,0,0];l[ax]=sg*b.h[ax];l[ua]=us*((i+.5)/g.w*2-1)*hu;l[va]=vs*(1-(j+.5)/g.h*2)*hv*-1;const w=ap(b.R,l).map((v,k)=>v+b.c[k]),n=pieceOf(b,w);if(!n)continue;
   if(near.get(b).some(q=>{if(!inBox(q,w,-.3)||pieceOf(q,w)!=n||b.fr&&q.fr&&q.lid||q.lid||/^knee(low)?$/.test(q.mat))return false;const c=Math.min(1.7,q.rd??1.2);if(c<=.3)return !q.shell;const d=[0,1,2].map(k=>q.h[k]-Math.abs((w[0]-q.c[0])*q.R[0][k]+(w[1]-q.c[1])*q.R[1][k]+(w[2]-q.c[2])*q.R[2][k])).sort((a,b)=>a-b);return d[1]>c})){(dcs[n]=dcs[n]||[]).push(j*g.w+i);continue}
   const way=/^(back|torso|legF|armF|pec)/.test(n)?inWay(w):null;const t=by[n]=by[n]||{px:new Uint8Array(g.w*g.h*4),glow:new Uint8Array(g.w*g.h*4),way:null,c:0};
   if(way){t.way=t.way||[];t.way.push([(j*g.w+i)*4+3,way])}t.px.set(AT.px.subarray(o,o+4),(j*g.w+i)*4);t.glow.set(AT.glow.subarray(o,o+4),(j*g.w+i)*4);t.c++;(MEMB[n]=MEMB[n]||new Set()).add(b)}
  const col=j=>[b.R[0][j],b.R[1][j],b.R[2][j]],N=col(ax).map(v=>v*sg);
  for(const n in by){const t=by[n],mk=px=>({c:b.c.map((v,i)=>v+N[i]*b.h[ax]),n:N,U:col(ua).map(v=>v*us),V:col(va).map(v=>v*vs),hu,hv,tex:{W:g.w,H:g.h,px,glow:t.glow},x:0,y:0,w:g.w,h:g.h,b,lin:!/fore|pod_|knee|pec|vpoint|strap|abs/.test(n)});
   const whole=mk(t.px);whole.way=t.way;whole.g=g;whole.free=new Uint8Array(g.w*g.h);for(const q of dcs[n]||[])whole.free[q]=2;for(const q of clear)whole.free[q]=1;// g, free: for the mod's exporter (the side it is cut from, and pixels that may be covered: clear ones or hidden inside the same piece)
   (PW[n]=PW[n]||[]).push(whole)}}}
// the piece with openings for the limbs that are still drawn
const VAR={};function cut(n,limbs){const k=n+limbs.join();return VAR[k]||(VAR[k]=PW[n].map(f=>{if(!f.way||!limbs.length)return f;const px=f.tex.px.slice();for(const [o,w] of f.way)if(w.some(q=>limbs.includes(q)||q.startsWith('leg')&&!/^(thigh|shin|foot)/.test(f.b.bone)&&limbs.includes('in_'+q)))px[o]=0;return{...f,tex:{...f.tex,px}}}))}
// ---- the thick edges where a piece was parted: a steel flange round the hollow
{const edge=(n,ax,at,sg,lo,hi,re)=>{const u=ax==2?0:2,v=1,w=Math.ceil((hi[0]-lo[0])*2),h=Math.ceil((hi[1]-lo[1])*2),bx=[...B].filter(b=>re.test(b.bone)&&!b.lid&&b.mat!='knee');const inn=(a,y)=>{const p=[0,0,0];p[ax]=at;p[u]=a;p[v]=y;return bx.some(b=>inBox(b,p,-.05))};
  const px=new Uint8Array(w*h*4),way=[];for(let j=0;j<h;j++)for(let i=0;i<w;i++){const a=lo[0]+(i+.5)/2,y=lo[1]+(j+.5)/2;if(!inn(a,y))continue;let e=0;for(let k=0;k<12&&!e;k++)if(!inn(a+Math.cos(k*.5236)*1.15,y+Math.sin(k*.5236)*1.15))e=1;if(!e)continue;let o=0;for(let k=0;k<8&&!o;k++)if(!inn(a+Math.cos(k*.785)*.5,y+Math.sin(k*.785)*.5))o=1;
   const p=[0,0,0];p[ax]=at-.01*sg;p[u]=a;p[v]=y;const c=(i*3+j*5)%17==0?[214,168,40]:o?[150,20,18]:[118+hash(i,j,3)*26|0,120+hash(i,j,3)*26|0,130+hash(i,j,3)*26|0],q=(j*w+i)*4;px.set([...c,255],q);const wy=inWay([p[0],p[1],Math.min(p[2],SPLIT-.01)]);if(wy&&!(ax==2&&n=='back'))way.push([q+3,wy])}
  const c=[0,0,0];c[ax]=at;c[u]=(lo[0]+lo[0]+w/2)/2;c[v]=(lo[1]+lo[1]+h/2)/2;const e=k=>[0,1,2].map(i=>i==k?1:0),f=px=>({way,c,n:e(ax).map(x=>x*sg),U:e(u),V:e(v),hu:w/4,hv:h/4,tex:{W:w,H:h,px},x:0,y:0,w,h,b:{name:'edge',bone:n}});PW[n].push(f(px))};
 const body=/^(chest|waist|hips|arm|thigh|shin|foot)/;edge('back',2,SPLIT,-1,[-18,0],[18,48],body);
 for(const [q,s] of [['r',1],['l',-1]]){const X=(a,b)=>s>0?[a,b]:[-b,-a],E=(n,a,b,y0,y1,re)=>{const [l,h]=X(a,b);edge(n+q,2,SPLIT-.02,1,[l,y0],[h,y1],re)};
  E('torso_',0,11,20,48,/^(chest|waist|hips)/);E('legF_',q&&2.5,12,0,30,new RegExp('^(thigh|shin|foot)_'+q));E('armF_',10.2,18,28,46,new RegExp('^arm_'+q));
  edge('torso_'+q,0,.02*s,-s,[-9,20],[SPLIT,48],/^(chest|waist|hips)/)}}
// ---- plain boxes for the pod, one painted pixel a unit
const mats={red:(y,h,e)=>e?[92,10,14]:[186,20,24],dred:(y,h,e)=>e?[62,8,12]:[118,14,20],gold:(y,h,e)=>e?[168,112,10]:[238,186,18],steel:(y,h,e)=>e?[86,90,100]:[134,139,150],dark:(y,h,e)=>e?[26,28,34]:[44,47,56],rail:(y,h)=>y%4==0?[80,84,95]:[146,151,163],link:(y,h)=>y%5==0?[50,52,60]:[116,120,131],lamp:()=>[196,240,255],tip:()=>[30,32,38]};
function box(x0,y0,z0,x1,y1,z1,mat,paint){const a=[Math.min(x0,x1),Math.min(y0,y1),Math.min(z0,z1)],b=[Math.max(x0,x1),Math.max(y0,y1),Math.max(z0,z1)],h=a.map((v,i)=>(b[i]-v)/2),c=a.map((v,i)=>(b[i]+v)/2),out=[];
 for(const [n,ax,sg,ua,us,va,vs] of M.F){const w=Math.max(1,Math.round(h[ua]*2)),H=Math.max(1,Math.round(h[va]*2)),px=new Uint8Array(w*H*4),glow=new Uint8Array(w*H*4);
  for(let j=0;j<H;j++)for(let i=0;i<w;i++){const l=[0,0,0];l[ax]=sg*h[ax];l[ua]=us*((i+.5)/w*2-1)*h[ua];l[va]=vs*((j+.5)/H*2-1)*h[va];const p=l.map((v,k)=>v+c[k]),e=w>5&&H>5&&(!i||!j||i==w-1||j==H-1),q=paint&&paint(n,p,e,i,j)||mats[mat](Math.floor(p[1]+200),0,e),k=.93+.12*hash(Math.round(p[0]*2)+50,Math.round(p[1]*2),Math.round(p[2]*2)+ax*9);px.set([...q.slice(0,3).map(v=>Math.min(255,v*k)),255],(j*w+i)*4);if(mat=='lamp'||q[3])glow.set([255,255,255,255],(j*w+i)*4)}
  const E=k=>[0,1,2].map(i=>i==k?1:0),N=E(ax).map(v=>v*sg);out.push({c:c.map((v,i)=>v+N[i]*h[ax]),n:N,U:E(ua).map(v=>v*us),V:E(va).map(v=>v*vs),hu:h[ua],hv:h[va],tex:{W:w,H,px,glow},x:0,y:0,w,h:H,b:{name:mat,pod:1}})}
 out.box={c,h};return out}
const G={},put=(n,...a)=>{const f=box(...a);(G[n]=G[n]||[]).push(...f);(G[n].boxes=G[n].boxes||[]).push(f.box)};
// origin: on the ground under the hanging suit's middle. Walls at 25..28, front at -10, back at 14, open floor in the middle
const WI=25,WO=28,FR=-10,BK=14,TOP=78,ROOF=96;
const wall=(n,p,e)=>{if(n!='east'&&n!='west')return;const y=Math.floor(p[1]);if(Math.abs(p[0])<WO-.5&&Math.abs(p[0])>WI-1&&Math.abs(Math.abs(p[0])-WI)<.1){const x=Math.floor(p[2]+40);return y%9==0||x%8==0?[32,34,41]:y%9==1&&x%8==1?[130,134,145]:[56,59,69]}if(e)return;return y%18==0?[92,10,14]:y%18==1?[238,186,18]:undefined};
for(const s of [1,-1]){for(const z of [-6,10])put('pod',s*24-2.5,0,z-2.5,s*24+2.5,2,z+2.5,'steel');put('pod',s*23,2,FR,s*WO,7,BK,'dark');put('pod',s*WI,7,FR,s*WO,TOP,BK,'red',wall);put('pod',s*(WI-1),7,FR-.4,s*(WO+.5),TOP,FR+2,'steel');put('pod',s*(WI-1.2),10,10,s*WI,70,11,'lamp');put('pod',s*(WI-1.2),10,-6,s*WI,70,-5,'lamp')}
put('pod',-23,2,8,23,7,BK,'dark');for(const y of [43,68])put('pod',-WI,y,11.8,WI,y+3.5,13.6,'steel');
// the roof box with its hood: every later part comes down out of it
put('pod',-WO,TOP,BK-1.5,WO,ROOF,BK,'red');for(const s of [1,-1])put('pod',s*(WO-1.5),TOP,-20,s*WO,ROOF,BK-1.5,'red');put('pod',-WO+1.5,TOP,-20,WO-1.5,ROOF,-18.5,'red',(n,p,e)=>n=='north'?(p[1]<TOP+2||p[1]>ROOF-2?[238,186,18]:Math.hypot(p[0],p[1]-87)<5?Math.hypot(p[0],p[1]-87)<3.4?[255,232,80,1]:[92,10,14]:undefined):undefined);put('pod',-WO+1.5,ROOF-1.5,-18.5,WO-1.5,ROOF,BK-1.5,'dred');put('pod',-20,ROOF,-14,20,ROOF+3,9,'dred');
const door=(n,p,e,F)=>{if(n!=F){const y=Math.floor(p[1]),x=Math.floor(Math.abs(p[0]));return y%9==0||x%8==0?[32,34,41]:y%9==1&&x%8==1?[130,134,145]:[56,59,69]}const x=Math.abs(p[0]),y=p[1],r=Math.hypot(x,y-44);if(r<9)return r>7.4?[255,146,30]:r>5.8?[92,10,14]:[255,226,50,1];if(x<1.1)return [40,42,50];if(e)return [92,10,14];if(Math.abs(x-18)<.6||Math.abs((y-44)%15)<.6)return [238,186,18];return [186,20,24]};
const HX=WO-1;
for(const [q,s] of [['r',1],['l',-1]]){put('door_'+q,s*.1,2,FR-2.4,s*HX,TOP-.5,FR-.4,'red',(n,p,e)=>door(n,p,e,'north'));for(const y of [26,38,52,64])put('door_'+q,s*3,y,FR-.4,s*24,y+1.3,FR+.5,'steel');put('door_'+q,s*3,70,FR-.4,s*24,72,FR+.3,'lamp');put('bdoor_'+q,s*.1,7,BK,s*HX,TOP-.5,BK+2,'red',(n,p,e)=>door(n,p,e,'south'));
 put('post_'+q,s*21-.8,12,-15.8,s*21+.8,TOP+8,-14.2,'rail');put('post_'+q,s*21-1.3,11,-16.3,s*21+1.3,13,-13.7,'gold');put('drop_'+q,s*14-.8,50,8.6,s*14+.8,ROOF-2,10.2,'rail');put('drop_'+q,s*14-1.5,48.6,7.8,s*14+1.5,51,10.8,'gold');
 put('sho_'+q,s*23-2.8,79,-17.6,s*23+2.8,84,-12,'gold')}
put('mast',-2.4,40.6,8.6,2.4,45.4,11.8,'steel');put('mast',-1.9,46.6,8.1,1.9,49.4,11,'gold');
put('hrail',-.9,56,9,.9,ROOF-2,10.6,'rail');
put('up',-1.9,-24,-1.9,1.9,0,1.9,'link');put('up',-2.4,-26.4,-2.4,2.4,-21.6,2.4,'gold');put('up',-2.5,-16,-2.5,2.5,-7,2.5,'red');put('lo',-1.7,-14,-1.7,1.7,0,1.7,'link');put('lo',-2.1,-12,-2.1,2.1,-5,2.1,'red');put('rod',-.9,-20,-.9,.9,0,.9,'rail');
put('palm',-2.2,-2.2,-2,2.2,2.2,0,'steel');put('palm',-1.5,-1.5,-3.3,1.5,1.5,-2,'gold');put('fin',-.55,-1.4,-.6,.55,1.4,3.6,'steel');put('tipA',-.95,-1.1,1.4,-.55,1.1,3.3,'tip');put('tipB',.55,-1.1,1.4,.95,1.1,3.3,'tip');put('car',-1.6,-1.5,-1.6,1.6,1.5,1.6,'gold');put('brk',-.5,-.5,-.5,.5,.5,.5,'steel');
// ---- the pilot's skin (a plain one)
const PF={},CS={skin:[206,158,124],top:[58,110,150],leg:[52,58,92],foot:[70,66,66],hair:[66,42,28]};
for(const k in LIMB){const [lo,hi]=LIMB[k],h=lo.map((v,i)=>(hi[i]-v)/2),c=lo.map((v,i)=>(hi[i]+v)/2);PF[k]=M.F.map(([n,ax,sg,ua,us,va,vs])=>{const w=Math.round(h[ua]*2/PS),H=Math.round(h[va]*2/PS),px=new Uint8Array(w*H*4);for(let j=0;j<H;j++)for(let i=0;i<w;i++){const J=H-1-j;let c=CS.top;/*J: rows from the top*/const r=vs>0?H-1-j:j;if(k=='head'){c=CS.skin;if(n=='north'){if(r==4&&[1,2,5,6].includes(i))c=i==1||i==6?[240,240,240]:[60,96,150];if(r<2)c=CS.hair;if(r==6&&i>2&&i<5)c=[150,96,80]}else if(n=='up'||n=='south'&&r<7||n!='down'&&r<4)c=CS.hair}else if(k.startsWith('arm'))c=n=='up'||r<4&&n!='down'?CS.top:CS.skin;else if(k.startsWith('leg'))c=r>9||n=='down'?CS.foot:CS.leg;const q=.92+hash(i,j,ax*7+k.length)*.16;px.set([...c.map(v=>v*q),255],(j*w+i)*4)}
 const E=q=>[0,1,2].map(a=>a==q?1:0),N=E(ax).map(v=>v*sg);return{c:c.map((v,i)=>v+N[i]*h[ax]),n:N,U:E(ua).map(v=>v*us),V:E(va).map(v=>v*vs),hu:h[ua],hv:h[va],tex:{W:w,H,px},x:0,y:0,w,h:H,b:{name:k,pilot:k}}})}
const place=(fs,a,o)=>fs.map(f=>({...f,...o,c:pt(a,f.c),n:ap(a.R,f.n),U:ap(a.R,f.U),V:ap(a.R,f.V)}));
// a leg sealed in its armour: only what still sticks out at the top is drawn
for(const k of ['leg_r','leg_l'])PF[k+'_shut']=PF[k].filter(f=>f.n[1]>-.5).map(f=>{if(f.n[1]>.5)return f;const px=f.tex.px.slice(),{W,H}=f.tex;for(let j=0;j<H;j++)if((f.V[1]>0?H-1-j:j)>=7)for(let i=0;i<W;i++)px[(j*W+i)*4+3]=0;return{...f,tex:{W,H,px}}});
module.exports={Q_TILT,R,M,PW,cut,G,PF,LIMB,SEAT,MEMB,LIFT,PZ,SPLIT,WI,WO,FR,BK,HX,TOP,ROOF,PS,I,T,mA,pt,about,turn,nz,cr,cols,down,place,inLimb,PAL,box};
if(require.main===module)for(const n in PW)console.log(n,PW[n].length,MEMB[n].size);
