// node scratchpad/mutants/preview.js <geo.json> <texture.png> <out.png> [bones regex] -- a worn suit on a plain body, seen from six angles, offline.
const fs=require('fs'),P=require('../pnglib.js');const [,,gf,tf,out,only]=process.argv;const T=P.read(tf);
const G=JSON.parse(fs.readFileSync(gf))['minecraft:geometry'][0],TW=G.description.texture_width,TH=G.description.texture_height;
const rad=Math.PI/180,rot=(p,[a,b,c],o)=>{let[x,y,z]=[p[0]-o[0],p[1]-o[1],p[2]-o[2]];let s=Math.sin(a*rad),k=Math.cos(a*rad);[y,z]=[y*k-z*s,y*s+z*k];s=Math.sin(b*rad);k=Math.cos(b*rad);[x,z]=[x*k+z*s,-x*s+z*k];s=Math.sin(c*rad);k=Math.cos(c*rad);[x,y]=[x*k-y*s,x*s+y*k];return[x+o[0],y+o[1],z+o[2]];};
const Q=[];
function box(o,s,i,uv,r,col){const x0=-(o[0]+s[0])-i,x1=-o[0]+i,y0=o[1]-i,y1=o[1]+s[1]+i,z0=o[2]-i,z1=o[2]+s[2]+i,[w,h,d]=s,[u,v]=uv||[0,0];
 const F=[[[x1,y1,z1],[x1,y1,z0],[x1,y0,z0],[x1,y0,z1],u,v+d,d,h,.8],[[x1,y1,z0],[x0,y1,z0],[x0,y0,z0],[x1,y0,z0],u+d,v+d,w,h,1],[[x0,y1,z0],[x0,y1,z1],[x0,y0,z1],[x0,y0,z0],u+d+w,v+d,d,h,.8],[[x0,y1,z1],[x1,y1,z1],[x1,y0,z1],[x0,y0,z1],u+2*d+w,v+d,w,h,1],[[x1,y1,z1],[x0,y1,z1],[x0,y1,z0],[x1,y1,z0],u+d,v,w,d,1.1],[[x1,y0,z0],[x0,y0,z0],[x0,y0,z1],[x1,y0,z1],u+d+w,v,w,d,.55]];
 for(const f of F){let c=f.slice(0,4);if(r)c=c.map(p=>rot(p,[-r[1][0],-r[1][1],r[1][2]],[-r[0][0],r[0][1],r[0][2]]));Q.push([c,f[4],f[5],f[6],f[7],f[8],col]);}}
const sk=[222,172,140],cl=[120,130,150];for(const[o,s,c]of[[[-4,24,-4],[8,8,8],sk],[[-4,12,-2],[8,12,4],cl],[[-8,12,-2],[4,12,4],sk],[[4,12,-2],[4,12,4],sk],[[-4,0,-2],[4,12,4],cl],[[0,0,-2],[4,12,4],cl]])box(o,s,0,0,0,c);
box([-3,27,-4.02],[2,1,0.1],0,0,0,[40,40,90]);box([1,27,-4.02],[2,1,0.1],0,0,0,[40,40,90]);box([-1,25,-4.02],[2,.5,.1],0,0,0,[150,70,70]);
for(const b of G.bones)if(!only||new RegExp(only).test(b.name))for(const c of b.cubes||[])box(c.origin,c.size,c.inflate||0,c.uv,c.rotation&&[c.pivot,c.rotation]);
const S=13,VW=24*S,VH=37*S,yaws=[0,35,90,180,215,-90],W=VW*3,H=VH*2,px=Buffer.alloc(W*H*4),Z=new Float32Array(W*H).fill(1e9);for(let i=0;i<W*H;i++)px.set([92,104,120,255],i*4);
yaws.forEach((yw,n)=>{const ox=(n%3+.5)*VW,oy=(Math.floor(n/3)+1)*VH-S*1.5,s=Math.sin(yw*rad),k=Math.cos(yw*rad),t=.18;
 for(const[c,u,v,fw,fh,sh,col]of Q){const p=c.map(([x,y,z])=>{const X=x*k+z*s,z1=-x*s+z*k;return[ox-X*S,oy-(y*Math.cos(t)-z1*Math.sin(t)*-1*-1)*S,z1*Math.cos(t)-y*Math.sin(t)];});
  for(const[a,b,e,ua]of[[0,1,3,0],[2,3,1,1]]){const A=p[a],B=p[b],C=p[e],D=(B[0]-A[0])*(C[1]-A[1])-(B[1]-A[1])*(C[0]-A[0]);if(Math.abs(D)<1e-6)continue;
   for(let y=Math.max(0,Math.floor(Math.min(A[1],B[1],C[1])));y<=Math.min(H-1,Math.max(A[1],B[1],C[1]));y++)for(let x=Math.max(0,Math.floor(Math.min(A[0],B[0],C[0])));x<=Math.min(W-1,Math.max(A[0],B[0],C[0]));x++){
    const qx=x+.5-A[0],qy=y+.5-A[1],i=(qx*(C[1]-A[1])-qy*(C[0]-A[0]))/D,j=((B[0]-A[0])*qy-(B[1]-A[1])*qx)/D;if(i<0||j<0||i+j>1)continue;const z=A[2]+i*(B[2]-A[2])+j*(C[2]-A[2]);if(z>=Z[y*W+x])continue;
    let c4=col;if(!col){const uu=ua?1-i:i,vv=ua?1-j:j,tx=Math.min(T.W-1,Math.floor((u+uu*fw*.9999)/TW*T.W)),ty=Math.min(T.H-1,Math.floor((v+vv*fh*.9999)/TH*T.H)),q=(ty*T.W+tx)*4;if(T.px[q+3]<26)continue;c4=[T.px[q],T.px[q+1],T.px[q+2]];}
    Z[y*W+x]=z;px.set(c4.map(q=>Math.min(255,q*sh)),(y*W+x)*4);}}}});
P.write(out,W,H,px);
