// The writer for WorkshopClip's files (workshop.bin, repair.bin): shapes out of the preview's faces, clips out of a "what is where at t", and their own texture.
const fs=require('fs'),zlib=require('zlib'),R=require('./render.js'),{M}=R,{hash}=M,K=.9,STEP=.25;
const F32=new Float32Array(1),U32=new Uint32Array(F32.buffer);function half(v){F32[0]=v;const x=U32[0],s=(x>>>16)&0x8000,e=(x>>>23)&255,m=x&0x7fffff;if(e<103)return s;if(e<113){const mm=m|0x800000,sh=126-e;return s+((mm>>>sh)+((mm>>>(sh-1))&1))}if(e>142)return s|0x7c00;return s+((e-112)<<10)+(m>>>13)+((m>>>12)&1)}
// kept clear at the top of the texture for the plain boxes the code draws (HulkbusterSocket): x, y, size
const TILE={dark:[0,0,64],steel:[64,0,64],lining:[128,0,64],gold:[192,0,16],lamp:[192,16,16]};
function make({suit,AW,AH,name}){const px=new Uint8Array(AW*AH*4),glow=new Uint8Array(AW*AH*4),shapes=new Map(),clips=[];
 const tile=([x0,y0,n],f,lit)=>{for(let y=0;y<n;y++)for(let x=0;x<n;x++){const o=((y0+y)*AW+x0+x)*4;px.set([...f(x,y).map(v=>Math.max(0,Math.min(255,v))),255],o);if(lit)glow.set([150,215,250,255],o)}};
 tile(TILE.dark,(x,y)=>{const e=y%9==0||x%8==0,b=y%9==1&&x%8==1,k=.9+.2*hash(x>>1,y>>1,3);return b?[130,134,145]:(e?[24,26,32]:[46,49,58]).map(v=>v*k)});
 tile(TILE.steel,(x,y)=>{const k=.93+.14*hash(x,y>>2,4);return[138,143,154].map(v=>v*k)});
 tile(TILE.lining,(x,y)=>{const v=x%6==0||y%6==0?33:50+13*hash(x>>1,y>>1,7);return[v,v*1.03,v*1.18]});
 tile(TILE.gold,(x,y)=>[238,186,18].map(v=>v*(.94+.1*hash(x,y,9))));tile(TILE.lamp,()=>[196,240,255],true);
 // ---- shelves for everything else
 const seen=new Map();let sx=0,sy=64,sh=0;const jobs=[];
 function spot(f){let q=seen.get(f.tex);if(q)return q;q={w:f.tex.W,h:f.tex.H,t:f.tex};if(q.w>AW)throw new Error('wide '+q.w);const key=q.w+'x'+q.h+Buffer.from(f.tex.px.buffer,f.tex.px.byteOffset,f.tex.px.length).toString('latin1');q=seen.get(key)||q;if(q.x==null){seen.set(key,q);jobs.push(q)}seen.set(f.tex,q);return q}
 function pack(){jobs.sort((a,b)=>b.h-a.h||b.w-a.w);for(const q of jobs){if(sx+q.w>AW){sx=0;sy+=sh;sh=0}if(sy+q.h>AH)throw new Error('texture full');q.x=sx;q.y=sy;sx+=q.w;sh=Math.max(sh,q.h);for(let y=0;y<q.h;y++)for(let x=0;x<q.w;x++){const s=(y*q.w+x)*4,d=((q.y+y)*AW+q.x+x)*4;if(q.t.px[s+3]<128)continue;px.set([...q.t.px.subarray(s,s+3),255],d);if(q.t.glow&&q.t.glow[s+3]>128)glow.set([...q.t.px.subarray(s,s+3),255],d)}}return sy+sh}
 // ---- quads: {skin, two, light, p (4 corners), n, uv (a function, known once everything is packed)}
 const S=v=>[-v[0]*K,v[1]*K,v[2]*K],corner=(f,i,j)=>f.c.map((v,k)=>v+f.U[k]*f.hu*(2*i/f.w-1)+f.V[k]*f.hv*(2*j/f.h-1));
 const rect=(f,[a,b,c,d])=>[corner(f,a,d),corner(f,c,d),corner(f,c,b),corner(f,a,b)].map(S),nrm=(f,s=1)=>[-f.n[0]*s,f.n[1]*s,f.n[2]*s],uvs=([a,b,c,d],x,y,W,H)=>[[a,d],[c,d],[c,b],[a,b]].map(([u,v])=>[(u+x)/W,(v+y)/H]);
 const lit=(g,w,x0,y0,[a,b,c,d])=>{for(let j=b;j<d;j++)for(let i=a;i<c;i++)if(g[((y0+j)*w+x0+i)*4+3]>128)return true;return false};
 // the fewest rectangles that cover every wanted pixel and none that is somebody else's
 function rects(w,h,want,may){const left=want.slice(),out=[];for(let j=0;j<h;j++)for(let i=0;i<w;i++){if(!left[j*w+i])continue;let best=null;
   for(const wide of [1,0]){let a=i,b=j,c=i+1,d=j+1;const col=x=>{for(let y=b;y<d;y++)if(!may[y*w+x])return false;return true},row=y=>{for(let x=a;x<c;x++)if(!may[y*w+x])return false;return true},X=()=>{while(c<w&&col(c))c++;while(a>0&&col(a-1))a--},Y=()=>{while(d<h&&row(d))d++;while(b>0&&row(b-1))b--};if(wide){X();Y()}else{Y();X()}
    let n=0,A=c,B=d,C=a,D=b;for(let y=b;y<d;y++)for(let x=a;x<c;x++)if(left[y*w+x]){n++;A=Math.min(A,x);B=Math.min(B,y);C=Math.max(C,x+1);D=Math.max(D,y+1)}if(!best||n>best.n)best={n,r:[A,B,C,D]}}
   const [a,b,c,d]=best.r;for(let y=b;y<d;y++)for(let x=a;x<c;x++)left[y*w+x]=0;out.push(best.r)}return out}
 const api={K,
  // a suit piece: the painted sides with what belongs to others left out; split edges come out of this file's own texture
  masked(fs,key,light){const out=[];for(const f of fs){const n=f.w*f.h,want=new Uint8Array(n),may=new Uint8Array(n),cutOut=new Set();if(f.way)for(const [o] of f.way)if(f.tex.px[o]<128)cutOut.add(o>>2);for(let i=0;i<n;i++){want[i]=f.tex.px[i*4+3]>=128?1:0;may[i]=want[i]||f.free&&f.free[i]&&!cutOut.has(i)?1:0}
    for(const r of rects(f.w,f.h,want,may)){if(f.g)out.push({skin:true,two:!f.lin,light:lit(suit.glow,suit.W,f.g.x,f.g.y,r)?light:4,p:rect(f,r),n:nrm(f),uv:()=>uvs(r,f.g.x,f.g.y,suit.W,suit.H)});
     else{const q=spot(f);out.push({skin:false,two:true,light:4,p:rect(f,r),n:nrm(f),uv:()=>uvs(r,q.x,q.y,AW,AH)})}
     }
    if(f.lin){for(let i=0;i<n;i++)may[i]=want[i]||f.free&&f.free[i]==1&&!cutOut.has(i)?1:0;// its bare inside: nothing of it may stick out into the hollow
     for(const r of rects(f.w,f.h,want,may)){      const k=.998,p=rect(f,r).map(v=>v.map((x,i)=>x-nrm(f)[i]*.02)),uw=Math.min(60,(r[2]-r[0])*f.hu*4/f.w),vh=Math.min(60,(r[3]-r[1])*f.hv*4/f.h),u0=Math.floor((64-uw)*hash(r[0]+f.g.x,r[1]+f.g.y,1)),v0=Math.floor((64-vh)*hash(r[1]+f.g.y,f.g.x,2)),[tx,ty]=TILE.lining;out.push({skin:false,two:false,light:4,p:p.slice().reverse(),n:nrm(f,-1),uv:()=>uvs([u0,v0,u0+uw,v0+vh],tx,ty,AW,AH).reverse()})}}}return out},
  plain(fs,two=false,light=2){return fs.map(f=>{const q=spot(f),r=[0,0,f.w,f.h];return{skin:false,two,light:f.tex.glow&&f.tex.glow.some((v,i)=>i%4==3&&v>128)?light:4,p:rect(f,r),n:nrm(f),uv:()=>uvs(r,q.x,q.y,AW,AH)}})},
  sides(gs,light){const all=new Map(R.suit().map(f=>[f.x+'_'+f.y,f]));return gs.map(g=>{const f=all.get(g.x+'_'+g.y),r=[0,0,g.w,g.h];return{skin:true,two:false,light:lit(suit.glow,suit.W,g.x,g.y,r)?light:4,p:rect(f,r),n:nrm(f),uv:()=>uvs(r,g.x,g.y,suit.W,suit.H)}})},
  // faces that are in the game's space already, with a sheet of their own
  sheet(M,fs,light){const q=spot({tex:M});return fs.map(f=>({skin:false,two:!!f.two,light:light(f),p:f.p,n:f.n,uv:()=>f.uv.map(([u,v])=>[(u+q.x)/AW,(v+q.y)/AH])}))},
  shape(n,f){if(!shapes.has(n))shapes.set(n,f());return n},
  flat(a){const m=a.R,t=a.t;return[m[0][0],-m[0][1],-m[0][2],-t[0]*K,-m[1][0],m[1][1],m[1][2],t[1]*K,-m[2][0],m[2][1],m[2][2],t[2]*K]},
  clip(nm,at,len,beat,hits,cues){const N=Math.round(len/STEP),all=new Map(),lights=[];for(let i=0;i<=N;i++){const o=at(i*STEP);lights.push(o.lights);for(const [n,[sh,m]] of o){if(!all.has(n))all.set(n,{sh,spans:[]});const a=all.get(n),l=a.spans[a.spans.length-1];if(a.sh!=sh)throw new Error(n+' changes shape');if(l&&l.to==i-1){l.to=i;l.m.push(m)}else a.spans.push({from:i,to:i,m:[m]})}}clips.push({nm,len,beat,hits,cues,all,lights,N})},
  write(bin,tex){const used=pack(),ps=[],w={i8:v=>{const b=Buffer.alloc(1);b.writeInt8(v);ps.push(b)},i16:v=>{const b=Buffer.alloc(2);b.writeUInt16BE(v);ps.push(b)},f:v=>{const b=Buffer.alloc(4);b.writeFloatBE(v);ps.push(b)},s:v=>{const b=Buffer.from(v,'utf8');w.i16(b.length);ps.push(b)}},names=[...shapes.keys()],idx=new Map(names.map((n,i)=>[n,i]));let quads=0,nk=0;
   w.i16(0x4831);w.i16(names.length);for(const n of names){const qs=shapes.get(n);w.s(n);w.i16(qs.length);quads+=qs.length;for(const q of qs){w.i8((q.skin?1:0)|(q.two?2:0));w.i8(q.light);q.p.forEach(p=>p.forEach(w.f));q.n.forEach(w.f);q.uv().forEach(([u,v])=>{w.f(u);w.f(v)})}}
   const bx={},box=n=>{if(bx[n])return bx[n];const a=[1e9,1e9,1e9],b=[-1e9,-1e9,-1e9];for(const q of n=='~'?[{p:[[-6,0,-3],[6,26,3]]}]:shapes.get(n))for(const p of q.p)for(let i=0;i<3;i++){a[i]=Math.min(a[i],p[i]);b[i]=Math.max(b[i],p[i])}return bx[n]=Array.from({length:8},(_,k)=>[k&1?b[0]:a[0],k&2?b[1]:a[1],k&4?b[2]:a[2]])},app=(m,p)=>[0,1,2].map(i=>m[i*4]*p[0]+m[i*4+1]*p[1]+m[i*4+2]*p[2]+m[i*4+3]);
   w.i16(clips.length);for(const c of clips){w.s(c.nm);w.f(c.len);w.f(c.beat.end);w.f(c.beat.visor);w.f(c.beat.light);w.f(c.beat.eyes);w.i16(c.all.size);for(const [n,{sh:s,spans}] of c.all){w.s(n);w.i16(s=='~'?0xffff:idx.get(s));w.i16(spans.length);const pts=box(s);
     for(const sp of spans){const A=sp.m,P=A.map(m=>pts.map(p=>app(m,p))),keys=[0];let i=0;while(i<A.length-1){let j=i+1;for(let e=i+2;e<A.length&&e-i<160;e++){let ok=true;for(let q=i+1;q<e&&ok;q++){const u=(q-i)/(e-i);for(let c=0;c<8&&ok;c++){const v=P[q][c],tol=.03+.004*Math.max(0,Math.abs(v[1])-70);for(let x=0;x<3;x++)if(Math.abs(P[i][c][x]+(P[e][c][x]-P[i][c][x])*u-v[x])>tol){ok=false;break}}}if(!ok)break;j=e}keys.push(j);i=j}w.i16(keys.length);nk+=keys.length;for(const q of keys){w.i16(sp.from+q);A[q].forEach(v=>w.i16(half(v)))}}}
    w.i16(c.N+1);for(const l of c.lights)l.forEach(v=>w.i8(Math.round(v*100)));const P=p=>S(p).forEach(w.f);w.i16(c.hits.length);for(const [t,p,k,kind] of c.hits){w.f(t);P(p);w.f(k);w.s(kind)}const cs=c.cues.slice().sort((a,b)=>a[0]-b[0]);w.i16(cs.length);for(const [t,s,p,v] of cs){w.f(t);w.s(s);P(p);w.f(v)}}
   const b=Buffer.concat(ps);fs.writeFileSync(bin,b);fs.writeFileSync(tex+'.png',R.png(px,AW,AH,4));fs.writeFileSync(tex+'_glowmask.png',R.png(glow,AW,AH,4));
   for(const c of clips){let worst=[0];for(let i=0;i<=c.N;i+=8){let n=0;for(const [,{sh:s,spans}] of c.all)if(s!='~'&&spans.some(q=>q.from<=i&&q.to>=i))n+=shapes.get(s).length;if(n>worst[0])worst=[n,i*STEP]}console.log(c.nm,'movers',c.all.size,'most faces at once',worst[0],'at',worst[1])}
   console.log('shapes',names.length,'quads',quads,'texture',AW+'x'+AH,'used to',used,'keys',nk,'KB',b.length>>10,'zipped',zlib.deflateSync(b).length>>10)}};return api}
module.exports={make,TILE,K,half};
