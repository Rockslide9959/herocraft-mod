// v0.18.12: the new body has longer legs and feet, so the old clips would push his feet into the ground (or lift them off it).
// Adds a "lift" bone track to every clip of hulk.animation.json that puts his lowest point where the old body had it. Run after gen_body.js.
const V=require('./geo_view.js'),{low}=require('./ground.js'),fs=require('fs');const F=V.RES+'animations/hulk.animation.json';const raw=fs.readFileSync(F,'utf8'),crlf=raw.includes('\r\n'),J=JSON.parse(raw);
for(const n in J.animations)delete J.animations[n].bones.lift;let keys=0;
for(const n in J.animations){const a=J.animations[n],L=a.animation_length,s=n.replace('animation.hulk.',''),N=Math.max(4,Math.min(60,Math.round(L*20))),k=[];
 for(let i=0;i<=N;i++){const t=L*i/N,p=V.clip(J.animations,s,t);k.push([t,Math.round((low('old',p)[0]-low('now',p)[0])*50)/50])}
 if(a.loop===true)k[N][1]=k[0][1];
 const keep=[k[0]];let i=0;while(i<N){let j=i+1;for(let e=i+2;e<=N;e++){let ok=true;for(let m=i+1;m<e;m++){const u=(k[m][0]-k[i][0])/(k[e][0]-k[i][0]);if(Math.abs(k[i][1]+(k[e][1]-k[i][1])*u-k[m][1])>.12){ok=false;break}}if(!ok)break;j=e}keep.push(k[j]);i=j}
 if(keep.every(q=>Math.abs(q[1])<.1))continue;const pos={};for(const [t,y] of keep)pos[t.toFixed(3)]=[0,y,0];keys+=keep.length;a.bones.lift={position:pos}}
let out=JSON.stringify(J,null,'\t');if(raw.endsWith('\n'))out+='\n';fs.writeFileSync(F,crlf?out.replace(/\n/g,'\r\n'):out);console.log('lift keys',keys);
