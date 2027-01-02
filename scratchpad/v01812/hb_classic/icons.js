// node icons.js [preview.png] : the four armour pieces' 16x16 item icons, from the body itself (front, flat), each fitted to the slot with a dark rim
const path=require('path'),R=require('./render.js'),T=path.join(__dirname,'../../../src/main/resources/assets/projecthero/textures/item/iron_man_mark_8_'),S=16,Q=12;
const all=R.suit({}),P={helmet:/^head$/,chestplate:/^(chest|chest_front|pod_[rl]|waist|waist_front)$/,leggings:/^(hips|waist|waist_front|thigh_[rl]|shin_[rl])$/,boots:/^(foot_[rl]|shin_[rl])$/};
const sheet=R.image(4*200,200,()=>[90,90,90]);let k=0;
for(const [n,re] of Object.entries(P)){const up=n=='chestplate'?1.35:1,f=all.filter(q=>re.test(q.b.bone)&&!(n=='leggings'&&q.c[1]<11)&&!(n=='boots'&&(q.c[1]>12.5||q.hv>9))).map(q=>({...q,c:[q.c[0]-(n=='boots'?Math.sign(q.b.c[0])*1.6:0),q.c[1]*up,q.c[2]],V:q.V,hv:q.hv*(Math.abs(q.V[1])>.5?up:1)}));const lo=[1e9,1e9],hi=[-1e9,-1e9],boots=n=='boots';
 for(const q of f)for(const a of[-1,1])for(const b of[-1,1]){const p=[0,1,2].map(i=>q.c[i]+q.U[i]*q.hu*a+q.V[i]*q.hv*b);lo[0]=Math.min(lo[0],p[0]);hi[0]=Math.max(hi[0],p[0]);lo[1]=Math.min(lo[1],p[1]);hi[1]=Math.max(hi[1],p[1])}
 const s=S*Q/Math.max(hi[0]-lo[0],hi[1]-lo[1]),im=R.image(S*Q,S*Q);R.raster(im,R.camera({at:[(lo[0]+hi[0])/2,(lo[1]+hi[1])/2,0],scale:s,pitch:boots?14:0}),f);
 const o=new Uint8Array(S*S*4);for(let y=0;y<S;y++)for(let x=0;x<S;x++){let c=[0,0,0],m=0;for(let j=0;j<Q;j++)for(let i=0;i<Q;i++){const a=(y*Q+j)*S*Q+x*Q+i;if(im.z[a]<1e8){m++;for(let h=0;h<3;h++)c[h]+=im.px[a*3+h]}}if(m>Q*Q*.42){for(let h=0;h<3;h++)o[(y*S+x)*4+h]=Math.min(255,c[h]/m);o[(y*S+x)*4+3]=255}}
 const on=(x,y)=>x>=0&&y>=0&&x<S&&y<S&&o[(y*S+x)*4+3]>0,e=[];for(let y=0;y<S;y++)for(let x=0;x<S;x++)if(on(x,y)&&!(on(x-1,y)&&on(x+1,y)&&on(x,y-1)&&on(x,y+1)))e.push(y*S+x);for(const i of e)for(let h=0;h<3;h++)o[i*4+h]*=.42;for(let i=0;i<S*S*4;i++)if(i%4<3)o[i]=Math.round(o[i]/12)*12>255?255:Math.round(o[i]/12)*12;
 require('fs').writeFileSync(T+n+'.png',R.png(o,S,S,4));for(let y=0;y<192;y++)for(let x=0;x<192;x++){const a=((y/12|0)*S+(x/12|0))*4,b=((y+4)*800+x+4+k*200)*3;if(o[a+3])for(let h=0;h<3;h++)sheet.px[b+h]=o[a+h]}k++}
if(process.argv[2])R.save(process.argv[2],sheet);
