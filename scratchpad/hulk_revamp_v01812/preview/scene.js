// a quiet bit of world to put the HUD over
const R=require('./render.js'),{hash,vn}=require('./model.js');const D='mc/assets/minecraft/textures/block/';const T=(n,t)=>{const q=R.unpng(D+n+'.png');const px=new Uint8Array(q.px);if(t)for(let i=0;i<px.length;i+=4)for(let k=0;k<3;k++)px[i+k]=px[i+k]*t[k];return{W:q.W,H:q.H,px}};
const gt=[.57,.74,.35],top=T('grass_block_top',gt),side=T('grass_block_side'),log=T('oak_log'),leaf=T('oak_leaves',[.47,.67,.18]),stone=T('stone');
module.exports=(w,h,night)=>{const im=R.image(w,h,u=>night?[8+14*u,11+18*u,28+26*u]:[120+75*u,166+48*u,246-4*u]);const faces=[],H=(x,z)=>z<8&&Math.abs(x)<9?0:Math.floor((vn(x*.11+40,0,z*.11+9)-.42)*9*Math.min(1,Math.max(0,(Math.hypot(x*.8,z-3)-9)/14)));
 const q=(c,n,U,V,tex)=>{faces.push({c,n,U,V,hu:.5,hv:.5,tex,x:0,y:0,w:16,h:16})};
 const box=(x,y,z,tt,ts)=>{q([x,y+.5,z],[0,1,0],[1,0,0],[0,0,1],tt);q([x,y,z-.5],[0,0,-1],[1,0,0],[0,-1,0],ts);q([x-.5,y,z],[-1,0,0],[0,0,1],[0,-1,0],ts);q([x+.5,y,z],[1,0,0],[0,0,1],[0,-1,0],ts)};
 for(let z=1;z<70;z++)for(let x=-50;x<=50;x++){if(Math.abs(x)>z*1.5+4)continue;const y=H(x,z);box(x,y-.5,z,top,side);if(y>1)box(x,y-1.5,z,top,side)}
 for(const [x,z] of [[-9,15],[11,19],[-17,27],[5,33],[21,30],[-5,44]]){const y=H(x,z);for(let i=0;i<5;i++)box(x,y+i+.5,z,log,log);for(let a=-2;a<=2;a++)for(let b=-2;b<=2;b++)for(let k=3;k<7;k++){const r=k<5?2.6:1.3;if(Math.hypot(a,b)<=r)box(x+a,y+k+.5,z+b,leaf,leaf)}}
 const f=faces.filter(g=>g.c[2]>1.2);R.raster(im,R.camera({yaw:0,pitch:7,at:[0,3.6-10*Math.sin(7*Math.PI/180)*1,10*Math.cos(7*Math.PI/180)],scale:h/2/Math.tan(35*Math.PI/180)/10,dist:10}),f,night?{light:[.3,.34,.46]}:{});return im};
