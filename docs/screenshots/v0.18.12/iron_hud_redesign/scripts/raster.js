// The small 3D painter, copied from ../../hulkbuster_classic_preview/scripts/render.js
const I3=[[1,0,0],[0,1,0],[0,0,1]],nrm=v=>{const l=Math.hypot(...v);return v.map(x=>x/l)},dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2],cross=(a,b)=>[a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]];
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
module.exports={I3,nrm,dot,cross,camera,raster,image,half};
