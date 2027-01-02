// Battle damage of the classic Hulkbuster: nine tiers (45 % .. 5 % integrity) stacked top to bottom, as make_im_battle_damage.js does for the box-skinned suits.
// node make_damage.js [sheet.png]   -> textures/armor/damage/hulkbuster_body(.png|_glow.png|_hot.png)
// The body is round and has hundreds of boxes, so every mark is placed on the suit in space (a hit has a middle and a direction) and painted on whatever pixels lie there.
const fs=require('fs'),path=require('path'),R=require('./render.js'),M=R.M,A=R.atlas(),{ap,hash}=M,T=9,W=A.W,H=A.H,OUT=path.join(__dirname,'../../../src/main/resources/assets/projecthero/textures/armor/damage');
const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],sub=(a,b)=>a.map((v,i)=>v-b[i]),nz=R.nrm,cr=R.cross,cl=(v,a=0,b=1)=>Math.max(a,Math.min(b,v)),mix=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k),lum=c=>.3*c[0]+.59*c[1]+.11*c[2];
let sd=20261231;const rnd=()=>{sd=(sd+0x6D2B79F5)>>>0;let t=sd;t=Math.imul(t^(t>>>15),t|1);t^=t+Math.imul(t^(t>>>7),t|61);return((t^(t>>>14))>>>0)/4294967296},RR=(a,b)=>a+rnd()*(b-a);
// what of the same part a mark may run over
const grp=b=>({head:'head',neck:'head',chest:'body',backpack:'body',waist:'body',hips:'body'})[b]||b.replace(/^(arm|forearm|hand)/,'arm').replace(/^(thigh|shin|foot)/,'leg');
const PX=[];for(const g of A.faces){if(!g.solid)continue;const b=g.q,[,ax,sg,ua,us,va,vs]=g.f,n=[0,1,2].map(i=>b.R[i][ax]*sg);for(let j=0;j<g.h;j++)for(let i=0;i<g.w;i++){const o=((g.y+j)*W+g.x+i)*4;if(A.px[o+3]<128)continue;const l=[0,0,0];l[ax]=sg*b.h[ax];l[ua]=us*((i+.5)/g.w*2-1)*b.h[ua];l[va]=vs*((j+.5)/g.h*2-1)*b.h[va];PX.push({rim:b.mat!='finger'&&!b.shell&&!b.fr&&b.h[ua]>1.2&&b.h[va]>1.2&&(i<1||j<1||i>g.w-2||j>g.h-2),o,w:ap(b.R,l).map((v,k)=>v+b.c[k]),n,g:grp(b.bone),lit:A.glow[o+3]>128,b})}}
// hits land on the front, the shoulders, the arms and the helmet; hardly any on legs and back
const WT={head:1,body:1.25,pod_r:1.2,pod_l:1.2,arm_r:.9,arm_l:.9,leg_r:.45,leg_l:.45},shown=p=>{const q=p.w.map((v,i)=>v+p.n[i]*.4);return!p.b.near.some(b=>M.inBox(b,q,-.02))},open=PX.filter(p=>!p.lit&&p.n[1]>-.5&&shown(p)),weight=p=>WT[p.g]*(p.n[2]<-.4?1.3:p.n[2]>.5?.35:.75)*(/dark|ribs|hub|jet/.test(p.b.mat)?.1:1);let tot=0;const cum=open.map(p=>tot+=weight(p));
const pick=()=>{const r=rnd()*tot;let a=0,b=cum.length-1;while(a<b){const m=a+b>>1;cum[m]<r?a=m+1:b=m}return open[a]};
const F=[],sites=[],frame=(n,a)=>{const u=nz(cr(Math.abs(n[1])>.9?[1,0,0]:[0,1,0],n)),v=cr(n,u);return[0,1,2].map(i=>u[i]*Math.cos(a)+v[i]*Math.sin(a))};
const add=(t,kind,p,o)=>{if(t<=T)F.push({t,kind,g:p.g,c:p.w,n:p.n,...o})},line=(c,n,a,len)=>{const d=frame(n,a);return[c.map((v,i)=>v-d[i]*len/2),c.map((v,i)=>v+d[i]*len/2)]};
const crack=(t,p,a,len,hot)=>{const pts=[p.w];let q=p.w,h=a;for(let k=0;k<5;k++){h+=RR(-.8,.8);const d=frame(p.n,h);q=q.map((v,i)=>v+d[i]*len/5);pts.push(q)}add(t,'crack',p,{pts,r:len+1,hot})};
for(const t of [1,1,1,1,1,1,1,2,2,2,2,2,3,3,3,3,3,4,4,4,4,5,5,5,5,6,6,6,6,7,7,7,8,8,9]){let p;for(let k=0;k<60;k++){p=pick();if(sites.every(s=>Math.hypot(...sub(s.w,p.w))>4.6))break}sites.push(p);const s=RR(.7,1.1),a=RR(.3,1.25)*(rnd()<.5?1:-1);
 add(t,'chips',p,{r:3.2*s,seed:rnd()*99});const n=rnd()<.5?3:2;for(let k=0;k<n;k++){const off=frame(p.n,a+Math.PI/2),o=(k-(n-1)/2)*RR(.8,1.2),al=frame(p.n,a),q=RR(-.8,.8),c=p.w.map((v,i)=>v+off[i]*o+al[i]*q),len=RR(2.6,5.4)*s;add(t+(k?1:0),'scratch',p,{seg:line(c,p.n,a+RR(-.06,.06),len),r:len})}
 add(t+2,'dent',p,{r:RR(1.2,1.9)*s});for(let k=0,a0=RR(0,6.3);k<3;k++)crack(Math.max(4,t+3),p,a0+k*2.1+RR(-.5,.5),RR(3,6)*s,rnd()<.55);add(Math.max(4,t+2),'scorch',p,{r:RR(3,4.8)*s});if(WT[p.g]>.5||rnd()<.5)add(Math.max(6,t+3),'hole',p,{r:RR(1.9,3.1)*s,seed:rnd()*99,a:RR(0,3.1)})}
for(let k=0;k<46;k++){const p=pick(),len=RR(1.6,4);add(2+Math.floor(k*8/46),'scratch',p,{seg:line(p.w,p.n,RR(0,6.3),len),r:len})}
const seg=(p,a,b)=>{const d=sub(b,a),u=cl(dot(sub(p,a),d)/dot(d,d));return{d:Math.hypot(...p.map((v,i)=>v-a[i]-d[i]*u)),u}},noise=(w,s,k)=>{const q=w.map(v=>v*k+s),f=q.map(Math.floor),r=q.map((v,i)=>{const e=v-f[i];return e*e*(3-2*e)});let o=0;for(let i=0;i<8;i++)o+=hash(f[0]+(i&1),f[1]+(i>>1&1),f[2]+(i>>2))*(i&1?r[0]:1-r[0])*(i>>1&1?r[1]:1-r[1])*(i>>2?r[2]:1-r[2]);return o};
const steel=c=>{const m=Math.min(240,.5*lum(c)+112);return mix([m-3,m-1,m+6],c,.16)};
const base=Buffer.alloc(W*H*T*4),glow=Buffer.alloc(W*H*T*4),hot=Buffer.alloc(W*H*T*4),change=[];
const near=new Map();for(const f of F){for(const g of [f.g]){if(!near.has(g))near.set(g,[]);near.get(g).push(f)}}
for(const p of PX){const src=[A.px[p.o],A.px[p.o+1],A.px[p.o+2]],fs2=(near.get(p.g)||[]).map(f=>({f,d:Math.hypot(...sub(p.w,f.c))})).filter(({f,d})=>d<f.r*1.6+.8&&dot(p.n,f.n)>.15),r1=hash(p.o%W,p.o/W|0,7);
 for(let t=1;t<=T;t++){let c=src.slice(),g=null;const o=p.o+(t-1)*W*H*4;
  if(!p.lit){for(const {f,d} of fs2){if(f.t>t)continue;const age=t-f.t;
    if(f.kind=='scorch'){const k=cl(1-d/f.r)*(.75+.1*age)*(.7+.6*noise(p.w,3,1.1));c=mix(c,[26+c[0]*.1,20+c[1]*.1,18+c[2]*.1],cl(k,0,.82))}
    if(f.kind=='chips'&&noise(p.w,f.seed,1.35)>.74+.2*d/f.r-.025*age&&d<f.r){c=steel(src)}
    if(f.kind=='dent'&&d<f.r){const v=sub(p.w,f.c),e=dot(v,nz([-.5*Math.sign(1),.9,-.2]))/f.r;c=c.map(x=>cl(x*(1-.55*e*(d<f.r*.8?1:-.6))-8,0,255))}
    if(f.kind=='scratch'){const s=seg(p.w,...f.seg);const th=.36*(1-.5*Math.abs(s.u-.5));if(s.d<th)c=mix(steel(src),[225,228,236],.35);else if(s.d<th+.4&&p.w[1]<f.c[1]+2)c=c.map(x=>x*.62)}}
   for(const {f} of fs2){if(f.kind!='crack'||f.t>t)continue;let m=9;for(let k=1;k<f.pts.length;k++){const s=seg(p.w,f.pts[k-1],f.pts[k]);m=Math.min(m,s.d+.05*k)}if(m<.38){c=[18,11,12];if(f.hot&&t>=7&&m<.22){g=t>=9?[255,190,90]:[255,122,32];c=g}}else if(m<.75)c=c.map(x=>x*.7)}
   for(const {f,d} of fs2){if(f.kind!='hole'||f.t>t)continue;const e=d/f.r-.55*(noise(p.w,f.seed,.9)-.5)*2-.07*(t-f.t);if(e<.86){const u=dot(sub(p.w,f.c),frame(f.n,f.a)),v=dot(sub(p.w,f.c),frame(f.n,f.a+Math.PI/2)),k=Math.floor(u*2+50)%2;c=k?[20,20,26]:[42,43,52];if(Math.abs(v)<.32)c=[104,107,118];if(t>=8&&Math.abs(u-Math.sin(v*2.1)*.5)<.24)c=v>0?[186,130,34]:[150,26,22];if(t>=9&&r1>.93)g=c=[150,220,255]}else if(e<1.06){c=steel(src);if(t>=7&&noise(p.w,f.seed+9,1.6)>.55){g=t>=9?[255,176,72]:[255,104,24];c=g}}else if(e<1.3)c=c.map(x=>x*.5)}
   // the edges of the plates lose their paint first
   const b=p.b;if(p.rim&&t>1&&noise(p.w,77,.42)+.5*noise(p.w,12,1.5)>1.12-.045*t)c=steel(src)}
  else{const dim=t<4?1:1-.075*(t-3),dead=t>=5&&noise(p.w,41,2.2)>1.02-.05*(t-3);c=src.map(v=>v*(dead?.22:dim));if(!dead)glow.set([...c.map(v=>v|0),255],o)}
  base.set([...c.map(v=>cl(Math.round(v),0,255)),255],o);if(g){glow.set([...g,255],o);hot.set([...g,255],o)}change[t]=(change[t]||0)+Math.abs(c[0]-src[0])+Math.abs(c[1]-src[1])+Math.abs(c[2]-src[2])}}
fs.mkdirSync(OUT,{recursive:true});const b=[];for(const [n,x] of [['',base],['_glow',glow],['_hot',hot]]){const p=R.png(x,W,H*T,4);b.push(p.length>>10);fs.writeFileSync(path.join(OUT,'hulkbuster_body'+n+'.png'),p)}
console.log('marks',F.length,'KB',b.join(' '),'| mean change by tier',change.slice(1).map(v=>(v/PX.length/3).toFixed(1)).join(' '));
if(process.argv[2]){const P=require('./poses.js'),im=R.image(5*300,2*360);[0,2,4,5,6,7,8,9].forEach((t,i)=>{const tex=t?{...A,px:new Uint8Array(base.subarray((t-1)*W*H*4,t*W*H*4)),glow:new Uint8Array(glow.subarray((t-1)*W*H*4,t*W*H*4))}:A;R.blit(im,R.shot(300,360,{yaw:-28,pitch:8,scale:5.6,at:[0,28,0]},R.suit(P.stand(0)).map(f=>({...f,tex}))),i%5*300,(i/5|0)*360)});R.save(process.argv[2],im)}
