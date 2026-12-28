// the serum's icon and the veins (drawn from numbers; no outside art)
const fs=require('fs'),zlib=require('zlib');
function png(w,h,px,f){const raw=Buffer.alloc((w*4+1)*h);for(let y=0;y<h;y++){raw[y*(w*4+1)]=0;px.copy(raw,y*(w*4+1)+1,y*w*4,(y+1)*w*4)}
const T=[];for(let n=0;n<256;n++){let c=n;for(let k=0;k<8;k++)c=c&1?0xedb88320^(c>>>1):c>>>1;T[n]=c>>>0}const crc=b=>{let c=~0>>>0;for(const x of b)c=T[(c^x)&255]^(c>>>8);return(~c)>>>0};
const ch=(t,d)=>{const l=Buffer.alloc(4);l.writeUInt32BE(d.length);const b=Buffer.concat([Buffer.from(t),d]),c=Buffer.alloc(4);c.writeUInt32BE(crc(b));return Buffer.concat([l,b,c])};
const h1=Buffer.alloc(13);h1.writeUInt32BE(w,0);h1.writeUInt32BE(h,4);h1[8]=8;h1[9]=6;fs.writeFileSync(f,Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),ch('IHDR',h1),ch('IDAT',zlib.deflateSync(raw)),ch('IEND',Buffer.alloc(0))]))}
const R='src/main/resources/assets/projecthero/';
// 16x16 syringe, bottom left (needle) to top right (plunger)
const rows=[
"............ghg.",
"...........gwhhg",
"............gwhg",
"..........k.dgg.",
".........kwdd.k.",
"........kwoddk..",
".......kwoYok...",
"......kwoYOok...",
".....kwoYOok....",
"....kwoYOok.....",
"....koYOok......",
"....kkook.......",
"...gsgkk........",
"..gs.g..........",
".gs.............",
"gs.............."];
const C={k:[40,34,38],w:[236,246,255],o:[255,122,20],Y:[255,214,110],O:[255,160,40],d:[120,126,138],g:[92,98,110],h:[214,170,70],s:[214,222,232]};
let b=Buffer.alloc(16*16*4);rows.forEach((r,y)=>[...r].forEach((c,x)=>{if(C[c]){b.set([...C[c],255],(y*16+x)*4)}}));
png(16,16,b,R+'textures/item/extremis_serum.png');
fs.writeFileSync(R+'models/item/extremis_serum.json',JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:'projecthero:item/extremis_serum'}},null,2)+'\n');
// veins on the clothes layer of a player skin at 128x128 (2 px a skin pixel): branching random walks
const W=128;let v=Buffer.alloc(W*W*4),seed=7;const rnd=()=>{seed=(seed*1103515245+12345)&0x7fffffff;return seed/0x7fffffff};
const put=(x,y,a,hot)=>{if(x<0||y<0||x>=W||y>=W)return;const i=(y*W+x)*4;if(v[i+3]>=a)return;v.set(hot?[255,214,130,a]:[255,112,20,a],i)};
function vein(x,y,dx,dy,len,box){for(let i=0;i<len;i++){const X=Math.round(x),Y=Math.round(y);if(X<box[0]||X>=box[2]||Y<box[1]||Y>=box[3])return;
put(X,Y,255,true);for(const[a,c]of[[1,0],[-1,0],[0,1],[0,-1]])if(X+a>=box[0]&&X+a<box[2]&&Y+c>=box[1]&&Y+c<box[3])put(X+a,Y+c,95,false);
dx+=(rnd()-.5)*.9;dy+=(rnd()-.5)*.5;const l=Math.hypot(dx,dy)||1;x+=dx/l;y+=dy/l;if(rnd()<.085&&len-i>6)vein(x,y,dy*(rnd()<.5?1:-1)+dx*.5,dx+dy*.6,(len-i)*.55,box)}}
// [x,y,w,h] of each face in skin pixels on the second layer
const faces=[];const boxf=(u,w,h,d,p)=>{const[x,y]=u;faces.push([x,y+d,d,h,p],[x+d,y+d,w,h,p],[x+d+w,y+d,d,h,p],[x+2*d+w,y+d,w,h,p])};
boxf([16,32],8,12,4,2);boxf([40,32],4,12,4,2);boxf([48,48],4,12,4,2);boxf([0,32],4,12,4,2);boxf([0,48],4,12,4,2);
for(const[x,y,w,h,n]of faces){const B=[x*2,y*2,(x+w)*2,(y+h)*2];for(let i=0;i<n;i++)vein(B[0]+(i+.3+rnd()*.4)*(w*2/n),B[1]+(i%2?h*2-1:0),0,i%2?-1:1,h*1.7,B)}
// the head: up from the neck at the sides and back, the temples; the face only at its edge
for(const[x,y,w,h]of[[32,8,8,8],[48,8,8,8],[56,8,8,8]]){const B=[x*2,y*2,(x+w)*2,(y+h)*2];for(let i=0;i<2;i++)vein(B[0]+3+i*8,B[3]-1,0,-1,13,B)}
{const B=[80,16,96,32];vein(80,31,.25,-1,11,[80,16,85,32]);vein(95,31,-.25,-1,11,[91,16,96,32])}
png(W,W,v,R+'textures/entity/iron_man/extremis_veins.png');
// the inner suit's stand-in: plain matte gold on the clothes layer of a 128x128 skin; the face and the top of the head stay free
{const g=Buffer.alloc(W*W*4);const fill=(x,y,w,h)=>{for(let b=y*2;b<(y+h)*2;b++)for(let a=x*2;a<(x+w)*2;a++){const e=a===x*2||b===y*2,n=((a*7+b*13)%5)-2;g.set([(e?146:178)+n,(e?106:134)+n,(e?44:62)+n,255],(b*W+a)*4)}};
const whole=([x,y],w,h,d)=>{fill(x+d,y,w,d);fill(x+d+w,y,w,d);fill(x,y+d,d,h);fill(x+d,y+d,w,h);fill(x+d+w,y+d,d,h);fill(x+2*d+w,y+d,w,h)};
whole([16,32],8,12,4);whole([40,32],4,12,4);whole([48,48],4,12,4);whole([0,32],4,12,4);whole([0,48],4,12,4);
fill(48,0,8,8);fill(32,14,8,2);fill(48,14,8,2);fill(56,12,8,4);fill(40,15,8,1); // under the chin, jaw, neck
png(W,W,g,R+'textures/entity/iron_man/undersheath.png');}
