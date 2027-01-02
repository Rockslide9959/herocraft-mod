// the host on one frame: poses the bones, puts every cell at its goo height and colour, and draws the mouth
const P=require('./pix.js'),S=require('./suit.js'),D=require('./draw.js'),{cl,sm,lp,key,add,sub,dot,nrm,ap,mul,rot,mix,hash}=P,{cells,PARTS}=S,N=cells.length,I=[[1,0,0],[0,1,0],[0,0,1]];
const TORSO=[0,12,0];
// pose: {lean:[x,y,z], head, ra, la, rl, ll (degrees), root:[x,y,z], yaw, s}
function bones(q){const s=q.s||1,Y=rot(0,q.yaw||0,0),root=q.root||[0,0,0],L=rot(...(q.lean||[0,0,0]));return PARTS.map((p,i)=>{let R=rot(...(q[p.n]||[0,0,0])),t=sub(p.pv,ap(R,p.pv));if(i<4){t=add(add(ap(L,sub(t,TORSO)),TORSO),[0,0,0]);R=mul(L,R)}R=mul(Y,R);t=ap(Y,t);return{R,t:add(t.map(v=>v*s),root),s,at(v){return[dot(R[0],v)*s+this.t[0],dot(R[1],v)*s+this.t[1],dot(R[2],v)*s+this.t[2]]}}})}
const H=new Float32Array(N),ST=new Float32Array(N);
const pt=(c,e,h)=>{const o=PARTS[c.p].o,s=PARTS[c.p].s,f=c.cr[e];return[o[0]-h+f[0]*(s[0]+2*h),o[1]-h+f[1]*(s[1]+2*h),o[2]-h+f[2]*(s[2]+2*h)]};
// the emblem comes up through the goo pixel by pixel, from its middle outward
const EMO=cells.map(c=>Math.min(1,Math.hypot(c.c[0],(c.c[1]-18.5)*.8)/8)*.85+.15*hash(c.i,c.j,c.p));
const H2=new Float32Array(N),ED1=cells.map(c=>{const d=Math.min(c.i,c.W-1-c.i,c.j,c.H-1-c.j);return [.5,.72,.88][d]??1});
const ED=[[0,3],[0,1],[1,2],[2,3]];
/* field(c, out): out.h goo height, out.s 0..1 how far it has become the suit, out.v vein darkness under bare skin.
   fin = {eye:0..1 opening, split:0..1 mouth open, emb:fn} */
function body(Q,B,F,t,opt={}){const out={h:0,s:0,v:0},V=new Float32Array(N),jaw=F.jaw(t);
 for(const c of cells){out.h=0;out.s=0;out.v=0;F.field(c,t,out);let h=out.h,s=out.s;if(s>0){let fh=c.hh;h=lp(h,fh,s)}
  if(c.mouth&&h>.05){const shut=1-sm(jaw.split*1.6);h=lp(h,Math.max(h,1.06),shut*cl(h*1.5))}if(s<1&&h>.6)h=.6+(h-.6)*lp(ED1[c.k],1,s);H[c.k]=h<.05?0:h;ST[c.k]=s;V[c.k]=out.v}
 // one soft pass: goo rounds itself off, the finished suit keeps its exact height
 for(let r=0;r<2;r++){H2.set(H);for(const c of cells){const h=H2[c.k];if(!h||ST[c.k]>=1)continue;const q=(H2[c.nb[0]]+H2[c.nb[1]]+H2[c.nb[2]]+H2[c.nb[3]])/4;H[c.k]=Math.max(.06,lp(h,q,.5*(1-ST[c.k])))}}
 let count=0;const eyeO=F.eye(t);
 for(const c of cells){if(opt.nohead&&c.p==0)continue;const b=B[c.p],h=H[c.k],s=ST[c.k];const a=[0,1,2,3].map(e=>b.at(pt(c,e,h)));let col,m=1;const n=ap(b.R,c.n);
  if(!h){col=c.skin;if(V[c.k]>0)col=mix(col,[34,16,44],V[c.k]);m=D.lit(n)}
  else{// slope of the goo
   const g=[H[c.nb[2]]-H[c.nb[0]],H[c.nb[3]]-H[c.nb[1]]],u=sub(c.cr[1],c.cr[0]),v=sub(c.cr[3],c.cr[0]),uu=nrm(u),vv=nrm(v),nn=nrm(ap(b.R,add(add(c.n,uu,-g[0]*.75),vv,-g[1]*.75)));const goo=D.gooCol(nn);
   if(s>.02){let k=sm(s);let sc=c.col;if(c.eye)sc=eyeO(c)>0?mix([255,255,255],c.col,cl(eyeO(c)*3)):S.LID;else if(c.mouth&&jaw.split<=0)sc=S.LID;else if(c.emb)k=s>=1?1:sm((s-.3-.55*EMO[c.k])/.12),sc=c.col;
    const e=c.eye&&eyeO(c)>0?1:D.lit(n);col=mix(goo,sc.map(q=>q*e),k)}else col=goo}
  Q.q(a[0],a[1],a[2],a[3],col,m);count++;
  if(h)for(let e=0;e<4;e++){const nbh=H[c.nb[e]];if(h-nbh>.02){const [i,j]=ED[e],p=b.at(pt(c,i,nbh)),q=b.at(pt(c,j,nbh));const o=c.cr[i].map((v,z)=>v+c.cr[j][z]-c.cr[(i+2)%4][z]-c.cr[(j+2)%4][z]),wn=ap(b.R,nrm(o));const gc=D.gooCol(nrm(add(wn,n,.35)));const wc=s>.5?mix(gc,(c.eye?col:c.col).map(z=>z*.72),sm((s-.5)*2)):gc;Q.q(a[i],a[j],q,p,wc);count++}}}
 if(!opt.nohead&&jaw.split>0)mouth(Q,B[0],jaw,t);return count}
// SymbioteMouth's jaw, upper lip and tongue, keepInMouth included
const JZ=[-.6,-2.1,-3.45,-4.7,-5.85,-6.95];
function mouth(Q,b,jaw,t){const put=(m,f)=>{for(const q of m.q){const v=q.v.map(p=>b.at(f.p(p))),n=ap(b.R,f.n(q.n));Q.q(v[0],v[1],v[2],v[3],q.col,D.lit(n)+.06)}};
 const X=(pv,R,o=[0,0,0])=>({p:v=>add(add(ap(R,sub(v,pv)),pv),o),n:v=>ap(R,v)}),then=(a,c)=>({p:v=>a.p(c.p(v)),n:v=>a.n(c.n(v))});
 put(S.mouth.lp_upper,X([0,0,0],I,[0,.28*jaw.snarl,0]));const J=X(S.mouth.lp_jaw.pv,rot(JS*jaw.open,0,0));put(S.mouth.lp_jaw,J);
 const ext=jaw.ext;if(ext>.15){const slide=4-ext,r=jaw.open*Math.PI/180,c=Math.cos(r),s=Math.sin(r),rf=.6-slide+.2,ry=25.5-26.6,rootF=-.2+rf*c+ry*s,rootY=26.6-rf*s+ry*c,lf=4.9+.2,ly=25.7-26.6,low=26.6-lf*s+ly*c,ty=(low+25.45)/2,run=Math.max(.5,4.62-rootF);const need=cl(Math.atan2(rootY-ty,run)*180/Math.PI,-12,25);let T=J;
  for(let k=0;k<6;k++){const z=JZ[k]+slide,w=sm((-4.55-z)/.8);let pi=(4+3*k+(k>3?-9*Math.max(0,Math.sin(t*5)):0))*w,ya=8*Math.sin(t*5.5+k*.7)*w;if(!k)pi+=need-jaw.open;const m=S.mouth['lp_tongue_'+k];T=then(T,X(m.pv,rot(JS*pi,ya,0),k?[0,0,0]:[0,0,slide]));put(m,T)}}
 // strings of goo between the teeth as the mouth tears open
 if(jaw.split<1&&jaw.open>1)for(let i=0;i<7;i++){const br=.35+.6*hash(i,4);if(jaw.split>br)continue;const x=-3.3+i*1.1,a=b.at([x,25.5,-4.95]),d=b.at(J.p([x+(hash(i,9)-.5),25.6,-4.95])),mid=add(mix(a,d,.5),[0,0,0]),th=.34*(1-jaw.split/br)+.07;D.tube(Q,[a,mid,d],[th*1.3,th*.6,th*1.3].map(v=>v*b.s))}}
const JS=-1;
// a point on the body at height h over cell k
const on=(B,k,h)=>{const c=cells[k],q=PARTS[c.p];return B[c.p].at(c.c.map((v,i)=>{const f=(v-q.o[i])/q.s[i];return q.o[i]-h+f*(q.s[i]+2*h)}))};
module.exports={bones,body,on,H,mouth};
