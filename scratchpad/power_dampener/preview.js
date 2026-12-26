// isometric preview of the dampener models and the items, no game needed: node scratchpad/power_dampener/preview.js out.png
const fs=require('fs'),path=require('path'),zlib=require('zlib');const{png,A}=require('./assets.js');
const cache={};function load(n){if(cache[n])return cache[n];const b=fs.readFileSync(path.join(A,'textures',n+'.png'));let o=8,id=[],w,h;while(o<b.length){const l=b.readUInt32BE(o),t=b.toString('latin1',o+4,o+8);if(t==='IHDR'){w=b.readUInt32BE(o+8);h=b.readUInt32BE(o+12)}if(t==='IDAT')id.push(b.subarray(o+8,o+8+l));o+=12+l}const r=zlib.inflateSync(Buffer.concat(id));return cache[n]={w,h,at:(x,y)=>{x=Math.max(0,Math.min(w-1,x|0));y=Math.max(0,Math.min(h-1,y|0));const i=y*(w*4+1)+1+x*4;return[r[i],r[i+1],r[i+2],r[i+3]]}}}
const W=1280,H=620,px=[],zb=new Float32Array(W*H).fill(-1e9);for(let y=0;y<H;y++)for(let x=0;x<W;x++)px[y*W+x]=[38+y/20|0,41+y/20|0,50+y/18|0,255];
const a=Math.PI/4+.12,e=.5;const proj=(x,y,z,cx,cy,s)=>{x-=8;z-=8;const X=x*Math.cos(a)-z*Math.sin(a),Z=x*Math.sin(a)+z*Math.cos(a);return[cx-X*s,cy-(y*Math.cos(e)-(-Z)*-Math.sin(e)*-1)*s,(-Z)*Math.cos(e)+y*Math.sin(e)]};
function quad(o,u,v,tex,uv,sh,cx,cy,s){const n=160;for(let i=0;i<n;i++)for(let j=0;j<n;j++){const p=[0,1,2].map(k=>o[k]+u[k]*i/n+v[k]*j/n);const[X,Y,Z]=proj(...p,cx,cy,s);const c=tex.at((uv[0]+(uv[2]-uv[0])*i/n)*tex.w/16,(uv[1]+(uv[3]-uv[1])*j/n)*tex.h/16);if(c[3]<9)continue;for(let q=0;q<4;q++){const xx=(X|0)+(q&1),yy=(Y|0)+(q>>1);if(xx<0||yy<0||xx>=W||yy>=H)continue;const k=yy*W+xx;if(Z>zb[k]){zb[k]=Z;px[k]=[0,1,2].map(q=>Math.min(255,c[q]*sh|0)).concat(255)}}}}
function model(n,cx,cy,s,ring){const m=JSON.parse(fs.readFileSync(path.join(A,'models/block',n+'.json')));const T=k=>load(m.textures[k.slice(1)].split(':')[1]);const els=m.elements.concat(ring||[]);
 for(const E of els){const[x0,y0,z0]=E.from,[x1,y1,z1]=E.to,d=[x1-x0,y1-y0,z1-z0],g=E.shade===false;
  const F=E.faces;const U=(f,def)=>F[f].uv||def;const tx=f=>F[f].tex||T(F[f].texture);
  quad([x1,y1,z0],[-d[0],0,0],[0,-d[1],0],tx('north'),U('north',[16-x1,16-Math.min(y1,16),16-x0,16-Math.min(y1,16)+d[1]]),g?1:.95,cx,cy,s);
  quad([x0,y1,z0],[0,0,d[2]],[0,-d[1],0],tx('west'),U('west',[z0,16-Math.min(y1,16),z1,16-Math.min(y1,16)+d[1]]),g?1:.7,cx,cy,s);
  quad([x1,y1,z1],[0,0,-d[2]],[0,-d[1],0],tx('east'),U('east',[16-z1,16-Math.min(y1,16),16-z0,16-Math.min(y1,16)+d[1]]),g?1:.7,cx,cy,s);
  quad([x0,y1,z0],[d[0],0,0],[0,0,d[2]],tx('up'),U('up',[x0,z0,x1,z1]),g?1:1.12,cx,cy,s)}}
const rt=load('entity/power_dampener_ring');const rf={tex:rt,uv:[0,0,8,2]},rg={tex:rt,uv:[0,8,8,12]};const R=(r,y,w=1)=>[[[8-r,y,8-r],[8+r,y+w,8-r+1]],[[8-r,y,8+r-1],[8+r,y+w,8+r]],[[8-r,y,8-r],[8-r+1,y+w,8+r]],[[8+r-1,y,8-r],[8+r,y+w,8+r]]].map(([from,to])=>({from,to,faces:{north:rf,west:rf,east:rf,up:rg}}));
model('power_dampener',190,430,13);model('power_dampener_on',500,430,13,R(4.6,10.5));model('power_dampener_large_on',850,500,13,[...R(5.4,12.5),...R(4,22),...R(3,25)]);
function item(n,cx,cy,s){const t=load(n);for(let y=0;y<16*s;y++)for(let x=0;x<16*s;x++){const c=t.at(x/s,y/s);if(c[3])px[(cy+y)*W+cx+x]=c}}
item('item/power_cuffs',1070,110,12);item('item/cuff_key',1100,370,9);
fs.writeFileSync(process.argv[2],png(W,H,px));
