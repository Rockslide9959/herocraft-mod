const fs=require('fs'),zlib=require('zlib');const M=require('./model.js'),{mul,ap,rot}=M;
const FF=process.env.FFMPEG||['recorder-2643.3040.1/ffmpeg7.exe'].map(f=>require('path').join(process.env.LOCALAPPDATA,'Medal',f)).find(f=>fs.existsSync(f))||require('path').join(process.env.LOCALAPPDATA,'CapCut/Apps/9.5.0.4050/ffmpeg.exe');
const I3=[[1,0,0],[0,1,0],[0,0,1]],nrm=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)},dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
// pose: {bone:{r:[x,y,z],p:[x,y,z],s}} -> list of faces in the world
function bonesAt(pose){const out={};const get=n=>{if(out[n])return out[n];const [par,pv]=M.BONES[n],q=pose[n]||{},r=rot(...(q.r||[0,0,0])),p=q.p||[0,0,0];const loc={R:r,t:pv.map((v,i)=>v+p[i]-dot(r[i],pv))};if(!par)return out[n]=loc;const P=get(par);return out[n]={R:mul(P.R,loc.R),t:ap(P.R,loc.t).map((v,i)=>v+P.t[i])}};for(const n in M.BONES)get(n);return out}
let AT;// the painted sheet is kept on disk until the model changes
const atlas=()=>{if(AT)return AT;const h=require('crypto').createHash('md5');h.update(M.SKIN);for(const f of ['model.js','shape.js'])h.update(fs.readFileSync(__dirname+'/'+f));const k=h.digest('hex').slice(0,12),f=require('path').join(process.env.HBC_TMP||require('os').tmpdir(),'hbc_'+k+'.json'),z=x=>zlib.deflateSync(Buffer.from(x)).toString('base64'),un=x=>new Uint8Array(zlib.inflateSync(Buffer.from(x,'base64')));
 if(fs.existsSync(f)){const j=JSON.parse(fs.readFileSync(f));return AT={...j,px:un(j.px),glow:un(j.glow),faces:j.faces.map(g=>({...g,q:M.B[g.b],f:M.F[g.f]}))}}
 AT=M.atlas();fs.writeFileSync(f+process.pid,JSON.stringify({W:AT.W,H:AT.H,used:AT.used,skipped:AT.skipped,px:z(AT.px),glow:z(AT.glow),faces:AT.faces.map(g=>({b:g.q.id,f:M.F.indexOf(g.f),w:g.w,h:g.h,x:g.x,y:g.y,solid:g.solid}))}));fs.renameSync(f+process.pid,f);return AT};
function suit(pose={},place={R:I3,t:[0,0,0],s:1}){const A=atlas(),bn=bonesAt(pose),out=[];for(const g of A.faces){if(!g.solid)continue;const b=g.q,T=bn[b.bone],[,ax,sg,ua,us,va,vs]=g.f;const R=mul(place.R,mul(T.R,b.R)),c=ap(place.R,ap(T.R,b.c).map((v,i)=>v+T.t[i])).map((v,i)=>v*place.s+place.t[i]);const col=j=>[R[0][j],R[1][j],R[2][j]];
 const n=col(ax).map(v=>v*sg);out.push({c:c.map((v,i)=>v+n[i]*b.h[ax]*place.s),n,U:col(ua).map(v=>v*us),V:col(va).map(v=>v*vs),hu:b.h[ua]*place.s,hv:b.h[va]*place.s,tex:A,x:g.x,y:g.y,w:g.w,h:g.h,b})}return out}
// cam: {yaw,pitch,at:[x,y,z],scale (px per unit),dist (0 = flat picture)}
function camera({yaw=0,pitch=0,at=[0,32,0],scale=10,dist=0}){const a=yaw*Math.PI/180,p=pitch*Math.PI/180;// yaw 0 looks at his front; +yaw goes round to his left side (screen right)
 const f=[Math.sin(a)*Math.cos(p),-Math.sin(p),Math.cos(a)*Math.cos(p)],r=nrm(cross(f,[0,1,0])),u=cross(r,f);return{f,r,u,at,scale,dist}}
function raster(img,cam,faces,opt={}){const {w:W,h:H,px,z,ids}=img,{f,r,u,at,scale,dist}=cam,L0=nrm([-.45*r[0]-f[0]*.75+0,1,-.45*r[2]-f[2]*.75]),L1=nrm([.5*r[0]-f[0]*.35,.5,.5*r[2]-f[2]*.35]);
 const cx=W/2,cy=H/2;let k=0;
 for(const q of faces){k++;const rel=[q.c[0]-at[0],q.c[1]-at[1],q.c[2]-at[2]];let x0=1e9,x1=-1e9,y0=1e9,y1=-1e9;
  for(const [a,b] of [[-1,-1],[1,-1],[1,1],[-1,1]]){const p=[0,1,2].map(i=>rel[i]+q.U[i]*q.hu*a+q.V[i]*q.hv*b),d=dist?dist/(dist+dot(p,f)):1,X=cx+dot(p,r)*scale*d,Y=cy-dot(p,u)*scale*d;x0=Math.min(x0,X);x1=Math.max(x1,X);y0=Math.min(y0,Y);y1=Math.max(y1,Y)}
  x0=Math.max(0,Math.floor(x0));x1=Math.min(W-1,Math.ceil(x1));y0=Math.max(0,Math.floor(y0));y1=Math.min(H-1,Math.ceil(y1));if(x0>x1||y0>y1)continue;
  let lit=q.glow?1:Math.min(1.04,.62+.4*Math.max(0,dot(q.n,L0))+.2*Math.max(0,dot(q.n,L1)));
  const nf=dot(q.n,f),nr=dot(q.n,r),nu=dot(q.n,u),nc=dot(q.n,rel),T=q.tex,tp=T.px;
  const Ur=dot(q.U,r),Uu=dot(q.U,u),Uf=dot(q.U,f),Uc=dot(q.U,rel),Vr=dot(q.V,r),Vu=dot(q.V,u),Vf=dot(q.V,f),Vc=dot(q.V,rel);
  for(let y=y0;y<=y1;y++){const sy=(cy-y-.5)/scale;for(let x=x0;x<=x1;x++){const sx=(x+.5-cx)/scale;let a,b,t;
   if(dist){const k=1/dist,dn=nr*sx*k+nu*sy*k+nf;/*ray: -f*dist + s*(r*sx/dist+u*sy/dist+f)*/if(Math.abs(dn)<1e-7)continue;const s=(nc+dist*nf)/dn;if(s<1)continue;a=sx*k*s;b=sy*k*s;t=s-dist}else{if(Math.abs(nf)<1e-6)continue;t=(nc-nr*sx-nu*sy)/nf;a=sx;b=sy}
   const o=y*W+x;if(t>=z[o])continue;const gu=(Ur*a+Uu*b+Uf*t-Uc)/q.hu,gv=(Vr*a+Vu*b+Vf*t-Vc)/q.hv;if(gu<-1||gu>1||gv<-1||gv>1)continue;
   const i=q.fl?Math.floor(q.x+Math.min(.9999,(gu+1)*.5)*q.w):q.x+Math.min(q.w-1,Math.floor((gu+1)*.5*q.w)),j=q.fl?Math.floor(q.y+Math.min(.9999,(gv+1)*.5)*q.h):q.y+Math.min(q.h-1,Math.floor((gv+1)*.5*q.h)),e=(j*T.W+i)*4;if(tp[e+3]<128)continue;
   z[o]=t;const gl=q.tex.glow&&q.tex.glow[e+3]>128;const m=gl?1.1:lit;px[o*3]=Math.min(255,tp[e]*m);px[o*3+1]=Math.min(255,tp[e+1]*m);px[o*3+2]=Math.min(255,tp[e+2]*m);if(ids)ids[o]=k}}}}
const image=(w,h,bg)=>{const px=new Uint8Array(w*h*3),z=new Float32Array(w*h).fill(1e9);for(let y=0;y<h;y++){const c=bg?bg(y/h):[226-34*y/h,231-32*y/h,238-30*y/h];for(let x=0;x<w;x++){px[(y*w+x)*3]=c[0];px[(y*w+x)*3+1]=c[1];px[(y*w+x)*3+2]=c[2]}}return{w,h,px,z}};
const half=(a)=>{const w=a.w>>1,h=a.h>>1,px=new Uint8Array(w*h*3);for(let y=0;y<h;y++)for(let x=0;x<w;x++)for(let c=0;c<3;c++){const i=(2*y*a.w+2*x)*3+c,j=i+a.w*3;px[(y*w+x)*3+c]=(a.px[i]+a.px[i+3]+a.px[j]+a.px[j+3]+2)>>2}return{w,h,px}};
const blit=(d,s,x,y)=>{for(let j=0;j<s.h;j++){if(y+j<0||y+j>=d.h)continue;for(let i=0;i<s.w;i++){if(x+i<0||x+i>=d.w)continue;const a=((y+j)*d.w+x+i)*3,b=(j*s.w+i)*3;d.px[a]=s.px[b];d.px[a+1]=s.px[b+1];d.px[a+2]=s.px[b+2]}}};
function png(px,W,H,n=3){const raw=Buffer.alloc((W*n+1)*H);for(let y=0;y<H;y++)Buffer.from(px.buffer,px.byteOffset+y*W*n,W*n).copy(raw,y*(W*n+1)+1);const t=[];for(let q=0;q<256;q++){let c=q;for(let k=0;k<8;k++)c=c&1?0xedb88320^(c>>>1):c>>>1;t[q]=c>>>0}const crc=b=>{let c=~0;for(const x of b)c=t[(c^x)&255]^(c>>>8);return~c>>>0};
 const ch=(m,d)=>{const b=Buffer.concat([Buffer.from(m),d]),l=Buffer.alloc(4),e=Buffer.alloc(4);l.writeUInt32BE(d.length);e.writeUInt32BE(crc(b));return Buffer.concat([l,b,e])};const h=Buffer.alloc(13);h.writeUInt32BE(W,0);h.writeUInt32BE(H,4);h[8]=8;h[9]=n==4?6:2;return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch('IHDR',h),ch('IDAT',zlib.deflateSync(raw)),ch('IEND',Buffer.alloc(0))])}
function unpng(file){const b=fs.readFileSync(file);let p=8,W,H,ct,bd,id=[],pal,trns;while(p<b.length){const l=b.readUInt32BE(p),t=b.toString('latin1',p+4,p+8),d=b.subarray(p+8,p+8+l);if(t=='IHDR'){W=d.readUInt32BE(0);H=d.readUInt32BE(4);bd=d[8];ct=d[9]}if(t=='IDAT')id.push(d);if(t=='PLTE')pal=d;if(t=='tRNS')trns=d;p+=l+12}const r=zlib.inflateSync(Buffer.concat(id)),n={0:1,2:3,3:1,4:2,6:4}[ct],bl=Math.ceil(W*n*bd/8),bpp=Math.max(1,n*bd>>3),o=Buffer.alloc(bl*H);for(let y=0;y<H;y++){const f=r[y*(bl+1)];for(let x=0;x<bl;x++){const A=x>=bpp?o[y*bl+x-bpp]:0,B=y?o[(y-1)*bl+x]:0,C=x>=bpp&&y?o[(y-1)*bl+x-bpp]:0;let v=r[y*(bl+1)+1+x];if(f==1)v+=A;if(f==2)v+=B;if(f==3)v+=(A+B)>>1;if(f==4){const q=A+B-C,a=Math.abs(q-A),c=Math.abs(q-B),e=Math.abs(q-C);v+=a<=c&&a<=e?A:c<=e?B:C}o[y*bl+x]=v}}
 const px=new Uint8Array(W*H*4);for(let i=0;i<W*H;i++){if(ct==6)for(let k=0;k<4;k++)px[i*4+k]=o[i*4+k];else if(ct==2){for(let k=0;k<3;k++)px[i*4+k]=o[i*3+k];px[i*4+3]=255}else if(ct==3){const y=i/W|0,x=i%W,v=(o[y*bl+(x*bd>>3)]>>(8-bd-(x*bd&7)))&((1<<bd)-1);for(let k=0;k<3;k++)px[i*4+k]=pal[v*3+k];px[i*4+3]=trns&&v<trns.length?trns[v]:255}}return{W,H,px}}
// block letters for the labels
const {text}=require('./text.js');
const shot=(w,h,cam,faces,bg)=>{const im=image(w*2,h*2,bg);raster(im,camera({...cam,scale:cam.scale*2}),faces);return half(im)};
const save=(f,i)=>fs.writeFileSync(f,png(i.px,i.w,i.h));
module.exports={suit,M,bonesAt,camera,raster,image,half,blit,png,unpng,text,shot,save,atlas,FF,I3,nrm,dot,cross};
