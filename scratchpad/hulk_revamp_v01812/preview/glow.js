// The rage glow on the v3 body: two see-through sheets over the skin, [A] eyes, chest, fists, forearms, [B] shoulders, back, veins.
const M=require('./model.js'),R=require('./render.js');const cl=x=>Math.max(0,Math.min(1,x)),sm=x=>{x=cl(x);return x*x*(3-2*x)};
const {hash,vn,ap}=M;
const lo=[62,224,40],mid=[126,255,52],hot=[214,255,120];
const mix=(a,b,k)=>a.map((v,i)=>v+(b[i]-v)*k);const col=k=>k<.5?mix(lo,mid,k*2):mix(mid,hot,k*2-1);
// each vein: bone group, side it lies on, points, thickness
const V=[["body","f",[[1.2,46],[3.6,48.4],[6.2,48],[8.4,50.4],[11.6,51.6]],.5],["body","f",[[6.2,48],[7.6,45.6],[10.6,45]],.42],["body","f",[[3.6,48.4],[4,51.4],[6.4,53.6]],.42],["body","f",[[4.4,35.6],[5.2,38.4],[7.2,40],[7.6,43]],.45],["body","f",[[5.2,38.4],[3,40.6]],.36],
 ["body","b",[[1.6,36],[2.4,41],[5.4,44],[6,48],[9.4,51.4]],.5],["body","b",[[5.4,44],[9.4,43],[11,45.6]],.42],["body","b",[[6,48],[3.4,51],[3,54.6]],.42],
 ["arm","f",[[14.6,54],[15.6,50],[14.4,47],[16.4,43.6],[17.4,40.6],[18.4,37]],.5],["arm","f",[[16.4,43.6],[19,45.4]],.4],["arm","b",[[14,53],[15.8,49],[17.6,45],[17,41],[18.6,37]],.5],["arm","s",[[1.6,53],[.6,48],[2.6,44.6],[.2,41],[1.4,37]],.5],["arm","s",[[2.6,44.6],[5,42.4]],.4],
 ["forearm","f",[[18.4,39],[20.4,35.6],[18.6,32.4],[19.2,28]],.5],["forearm","f",[[18.6,32.4],[16.2,31]],.4],["forearm","b",[[18.6,39],[17,35],[19.6,31.6],[18.6,28]],.5],["forearm","s",[[1.4,39],[-1.4,35.4],[1,32],[-1.8,28]],.5],["forearm","s",[[-1.4,35.4],[-3.8,33.4]],.4]];
const seg=(p,a,b)=>{const d=[b[0]-a[0],b[1]-a[1]],t=cl(((p[0]-a[0])*d[0]+(p[1]-a[1])*d[1])/(d[0]*d[0]+d[1]*d[1]));return Math.hypot(p[0]-a[0]-d[0]*t,p[1]-a[1]-d[1]*t)};
function vein(m,n,bone){const g=/forearm/.test(bone)?"forearm":/arm/.test(bone)?"arm":bone=="body"?"body":0;if(!g)return 9;const s=Math.abs(n[0])>.7?(n[0]>0&&g!="body"?"s":0):n[2]<-.5?"f":n[2]>.5?"b":0;if(!s)return 9;
 // stepped wobble, so that a line goes up in blocks like the rest of the skin
 const p=[(s=="s"?m[2]:m[0])+(vn(m[1]*.55,3,7)-.5)*1.5,m[1]+(vn(m[0]*.5,m[2]*.5,9)-.5)*1];let r=9;for(const [b,f,P,w] of V)if(b==g&&f==s)for(let i=1;i<P.length;i++)r=Math.min(r,seg(p,P[i-1],P[i])/w);return r}
function sheets(){const A=R.atlas(),out=[0,1].map(()=>new Uint8Array(A.W*A.H*4));
 for(const g of A.faces){const {q:b,f,w,h,x,y}=g;if(b.mat!='flesh'||!g.solid)continue;const [,ax,sg,ua,us,va,vs]=f,nz=b.R[2][ax]*sg,ny=b.R[1][ax]*sg;
  for(let j=0;j<h;j++)for(let i=0;i<w;i++){const o=((y+j)*A.W+x+i)*4;if(!A.px[o+3])continue;const l=[0,0,0];l[ax]=sg*b.h[ax];l[ua]=us*((i+.5)/w*2-1)*b.h[ua];l[va]=vs*((j+.5)/h*2-1)*b.h[va];
   const p=ap(b.R,l).map((v,k)=>v+b.c[k]),m=[p[0]*b.sx,p[1],p[2]];const e=Math.max(Math.abs(l[ua]/b.h[ua]),Math.abs(l[va]/b.h[va])),inner=1-.62*e*e;
   let a=0,c=0,n=b.name.replace(/^(right|left)_/,'');const mi=b.sx>0?i:(ua==0?w-1-i:i),nn=hash(mi,j,(b.pair??b.id)*5+ax);
   if(b.face=='skull'&&f[0]=='north'){const r=A.px[o],gr=A.px[o+1],bl=A.px[o+2];if((r>225&&bl>200)||(r==0x1d&&gr==0x7a))a=3;else{const u=Math.abs(l[0]),d=Math.hypot((u-1.9)/2.1,(l[1]+.9)/1.5);a=sm(1-d)*.7}}
   else{
    if(b.bone=='body'&&(nz<-.3||(ax==0&&m[2]<-2&&Math.abs(m[0])<4))){const d=Math.hypot(m[0]/12.5,(m[1]-48.4)/7.6);a=Math.pow(cl(1-d),.8)*1.35}
    if(b.bone.endsWith('_hand')){a=.62+.38*sm((27-m[1])/6);if(/knuckle|finger|thumb$/.test(n))a+=.12}
    if(b.bone.endsWith('_forearm'))a=.1+.62*sm((38.5-m[1])/12);
    if(b.bone.endsWith('_hand')||b.bone.endsWith('_forearm')||b.bone=='body')a*=b.bone=="body"?1-.35*e*e:inner}
   if(b.bone=='body'||/arm/.test(b.bone)){const s=/shoulder(_|$)|trap|collar|blade/.test(n);
    if(s)c=(.55)*inner;if(n.startsWith('upper_arm')||/biceps|triceps|arm_outer/.test(n))c=.28*inner;
    if(b.bone=='body'&&nz>.3)c=Math.max(c,sm(1-Math.hypot(m[0]/9,(m[1]-47)/11))*.95*inner)}
   if(b.bone=='head'&&b.face!='brow'&&!(b.face=='skull'&&a))c=Math.max(c,.16*inner);
   // veins: thin lines that run on from one box to the next, because they are cut out of one field in space
   const veins=b.bone!='head'||m[1]<56;if(veins&&!/toe|foot|heel|instep/.test(n)){const v=vein(m,[b.R[0][ax]*sg*b.sx,ny,nz],b.bone);
     if(v<1)c=Math.max(c,1-.25*v)}
   const put=(s,v)=>{v*=.9+.2*nn;const eye=v>2;v=Math.round(cl(v)*9)/9;if(v<=.09)return;const k=eye?[186,255,70]:col(cl(v*.85));s[o]=k[0];s[o+1]=k[1];s[o+2]=k[2];s[o+3]=Math.round(v*255)};put(out[0],a);put(out[1],c)}}
 return out}
let SH;const strength=(rage,pulse=0)=>{const f=cl((rage-60)/40),p=1+.08*pulse*f;return[f*.86*p,cl((rage-72)/28)*.8*p]};
// one sheet for the renderer: B under A
function at(rage,pulse){SH=SH||sheets();const [a,b]=strength(rage,pulse);if(a<=0)return null;const o=new Uint8Array(SH[0].length);for(let i=0;i<o.length;i+=4){const x=SH[0][i+3]/255*a,y=SH[1][i+3]/255*b,t=x+y*(1-x);if(!t)continue;for(let k=0;k<3;k++)o[i+k]=(SH[0][i+k]*x+SH[1][i+k]*y*(1-x))/t;o[i+3]=Math.round(Math.min(1,t)*255)}return o}
module.exports={at,strength,sheets,seg,vein};
