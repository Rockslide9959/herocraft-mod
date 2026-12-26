// v0.18.11 Power Dampener + Power Cuffs: textures and block/item models. node scratchpad/power_dampener/assets.js
const fs=require('fs'),path=require('path'),zlib=require('zlib');
const A=path.join(__dirname,'../../src/main/resources/assets/projecthero');
const crcT=[...Array(256)].map((_,n)=>{let c=n;for(let k=0;k<8;k++)c=c&1?0xedb88320^(c>>>1):c>>>1;return c>>>0});
const crc=b=>{let c=~0>>>0;for(const x of b)c=crcT[(c^x)&255]^(c>>>8);return(~c)>>>0};
const chunk=(t,d)=>{const l=Buffer.alloc(4);l.writeUInt32BE(d.length);const td=Buffer.concat([Buffer.from(t),d]);const c=Buffer.alloc(4);c.writeUInt32BE(crc(td));return Buffer.concat([l,td,c])};
function png(w,h,px){const raw=Buffer.alloc((w*4+1)*h);for(let y=0;y<h;y++)for(let x=0;x<w;x++){const p=px[y*w+x]||[0,0,0,0];for(let i=0;i<4;i++)raw[y*(w*4+1)+1+x*4+i]=p[i]}
 const ih=Buffer.alloc(13);ih.writeUInt32BE(w,0);ih.writeUInt32BE(h,4);ih[8]=8;ih[9]=6;return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',ih),chunk('IDAT',zlib.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))])}
const hex=(s,a=255)=>[parseInt(s.slice(0,2),16),parseInt(s.slice(2,4),16),parseInt(s.slice(4,6),16),a];
let seed=7;const rnd=()=>(seed=(seed*16807)%2147483647)/2147483647;
class Tex{constructor(w,h){this.w=w;this.h=h;this.p=[]}set(x,y,c,a){if(x>=0&&y>=0&&x<this.w&&y<this.h)this.p[y*this.w+x]=typeof c==='string'?hex(c,a):c}
 rect(x,y,w,h,c){for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++)this.set(i,j,c)}
 noise(amt){this.p=this.p.map(c=>{if(!c||!c[3])return c;const d=Math.round((rnd()-.5)*amt);return[c[0]+d,c[1]+d,c[2]+d,c[3]].map((v,i)=>i<3?Math.max(0,Math.min(255,v)):v)})}
 save(f){const o=path.join(A,'textures',f);fs.mkdirSync(path.dirname(o),{recursive:true});fs.writeFileSync(o,png(this.w,this.h,this.p))}}
const S={d0:'1d2026',d1:'2e323b',d2:'454b57',d3:'5a6170',d4:'767d8d',d5:'969dad',d6:'bcc3cf',v0:'2a1447',v1:'4b1f82',v2:'7a36cf',v3:'a868ff',v4:'d6b3ff',v5:'f6ecff',y:'d9a92c'};
function plate(t,x,y,w,h,mid=S.d2,hi=S.d4,lo=S.d0){t.rect(x,y,w,h,mid);t.rect(x,y,w,1,hi);t.rect(x,y,1,h,S.d3);t.rect(x,y+h-1,w,1,lo);t.rect(x+w-1,y,1,h,lo)}
let t=new Tex(16,16);plate(t,0,0,16,16);t.rect(1,8,14,1,S.d1);t.rect(1,9,14,1,S.d3);for(const[x,y]of[[2,2],[13,2],[2,13],[13,13],[2,6],[13,6]])t.set(x,y,S.d5),t.set(x,y+1,S.d0);t.noise(8);t.save('block/power_dampener_casing.png');
t=new Tex(16,16);plate(t,0,0,16,16,S.d1);for(let y=2;y<14;y+=3){t.rect(2,y,12,1,S.d0);t.rect(2,y+1,12,1,S.d4)}t.noise(6);t.save('block/power_dampener_vent.png');
t=new Tex(16,16);t.rect(0,0,16,16,S.d4);t.rect(0,0,16,1,S.d6);t.rect(0,15,16,1,S.d2);for(let x=0;x<16;x++)for(let y=5;y<11;y++)t.set(x,y,((x+y)>>1)%4<2?S.y:S.d0);t.rect(0,4,16,1,S.d2);t.rect(0,11,16,1,S.d2);t.noise(8);t.save('block/power_dampener_trim.png');
for(const on of[0,1]){t=new Tex(16,16);plate(t,0,0,16,16,S.d2);
 // screen: a wave crushed flat
 t.rect(2,2,8,7,S.d0);t.rect(3,3,6,5,on?S.v0:'101116');if(on){const w=[5,3,7,4,6,5];w.forEach((y,i)=>{t.set(3+i,y,S.v3);});t.set(7,5,S.v5);t.set(8,5,S.v5)}else for(let i=0;i<6;i++)t.set(3+i,5,S.d2);
 t.rect(12,2,2,7,S.d0);for(let i=0;i<3;i++)t.rect(12,2+i*2+(i?0:0),2,1,on?[S.v4,S.v3,S.v2][i]:S.d2);t.rect(12,7,2,1,on?'54e08a':'a33a32');
 t.rect(2,11,12,3,S.d1);for(let x=3;x<13;x+=2)t.rect(x,12,1,2,S.d4);t.noise(5);t.save(`block/power_dampener_panel${on?'_on':''}.png`);
 t=new Tex(16,16);for(let y=0;y<16;y++)for(let x=0;x<16;x++){const r=Math.max(Math.abs(x-7.5),Math.abs(y-7.5));t.set(x,y,on?(r<2?S.v5:r<4?S.v4:r<6?S.v3:S.v2):(r<2?S.d4:r<5?S.v0:S.d1))}
 for(let i=0;i<16;i+=5){t.rect(i,0,1,16,on?S.v1:S.d0);t.rect(0,i,16,1,on?S.v1:S.d0)}t.noise(10);t.save(`block/power_dampener_core${on?'_on':''}.png`)}
// the ring that turns round the core: 64x32 sheet for the block entity renderer (top half steel, bottom half glowing)
t=new Tex(64,32);t.rect(0,0,64,16,S.d5);for(let x=0;x<64;x++){t.set(x,0,S.d6);t.set(x,15,S.d3);if(x%4==0)t.rect(x,2,1,12,S.d3)}t.rect(0,16,64,16,S.v3);for(let x=0;x<64;x+=3)t.rect(x,16,1,16,S.v5);t.noise(8);t.save('entity/power_dampener_ring.png');
// items
const art=(rows,map)=>{const t=new Tex(16,16);rows.forEach((r,y)=>[...r].forEach((c,x)=>{if(map[c])t.set(x,y,map[c])}));return t};
const M={a:S.d0,b:S.d2,c:S.d4,d:S.d5,e:S.d6,f:'d8dde6',p:S.v2,q:S.v4,o:S.v1,y:S.y,Y:'f6d873',z:'8a6312'};
art([
"................",
"....aaaa........",
"..aaeffeaa......",
".aefdbbdeca.....",
".aedaaaadca.....",
"aedaa..aabca....",
"aeda....abca....",
"aeda....abcaaa..",
"aedaa..aaqpaaaa.",
".aedaaaaapqeffea",
".acedbbdcaedaadc",
"..aaccccaaea..ab",
"....aaaa.ada..ab",
".........acda.db",
"..........accccb",
"...........aaaa."],M).save('item/power_cuffs.png');
art([
"................",
"................",
"...aaaa.........",
"..aeffea........",
".aeddddca.......",
".afdaadba.......",
".aedaadba.......",
".aeddddcaaa.....",
"..acccbaeeea....",
"...aaaaqpdeea...",
"......aapaeeea..",
"........aaceeea.",
".........adaceea",
"..........a.aaca",
"...........acaba",
"............a.a."],M).save('item/cuff_key.png');
// cuffs on the wrists: 32x16, one band (box 5x3x5 uv)
t=new Tex(32,16);t.rect(0,0,32,16,S.d5);for(let x=0;x<32;x++){t.set(x,5,S.d6);t.set(x,6,S.d5);t.set(x,7,S.d3)}t.rect(0,0,32,5,S.d4);for(let x=1;x<20;x+=5)t.rect(x+1,6,2,1,S.v4);t.rect(20,8,12,8,S.v3);t.rect(20,8,12,2,S.v5);t.noise(8);t.save('entity/power_cuffs.png');
// ---- models
const f=(tex,uv)=>({texture:'#'+tex,...(uv?{uv}:{})});
const box=(from,to,sides,top=sides,bottom=sides,front)=>({from,to,faces:{north:f(front||sides),south:f(sides),west:f(sides),east:f(sides),up:f(top),down:f(bottom)}});
const core=(from,to)=>({from,to,shade:false,light_emission:15,faces:Object.fromEntries(['north','south','west','east','up','down'].map(d=>[d,f('core',[0,0,16,16])]))});
const small=[box([1,0,1],[15,2,15],'trim','casing','casing'),box([2,2,2],[14,7,14],'casing','casing','casing','panel'),box([1,7,1],[15,8,15],'vent','casing'),
 ...[[2,2],[12,2],[2,12],[12,12]].map(([x,z])=>box([x,8,z],[x+2,14,z+2],'casing')),box([2,14,2],[14,15,14],'trim','vent'),box([6,15,6],[10,16,10],'casing'),core([5,8,5],[11,14,11])];
small[1].faces.north.uv=[0,0,16,16];
const big=[box([0,0,0],[16,2,16],'trim','casing','casing'),box([1,2,1],[15,9,15],'casing','casing','casing','panel'),box([0,9,0],[16,10,16],'vent','casing'),
 ...[[0,3],[14,3]].map(([x])=>box([x,2,4],[x+2,9,12],'vent')),...[[1,1],[13,1],[1,13],[13,13]].map(([x,z])=>box([x,10,z],[x+2,16,z+2],'casing')),
 core([4,10,4],[12,16,12]),box([1,16,1],[15,18,15],'trim','vent','casing'),box([5,18,5],[11,20,11],'casing'),box([7,20,7],[9,30,9],'casing'),core([6,28,6],[10,32,10])];
big[1].faces.north.uv=[0,0,16,16];
const disp={gui:{rotation:[30,225,0],translation:[0,0,0],scale:[.625,.625,.625]},ground:{translation:[0,3,0],scale:[.25,.25,.25]},fixed:{scale:[.5,.5,.5]},thirdperson_righthand:{rotation:[75,45,0],translation:[0,2.5,0],scale:[.375,.375,.375]},firstperson_righthand:{rotation:[0,45,0],scale:[.4,.4,.4]},firstperson_lefthand:{rotation:[0,225,0],scale:[.4,.4,.4]}};
const w=(p,o)=>{const q=path.join(A,p);fs.mkdirSync(path.dirname(q),{recursive:true});fs.writeFileSync(q,JSON.stringify(o,null,2)+'\n')};
for(const[id,el]of[['power_dampener',small],['power_dampener_large',big]]){for(const on of[0,1]){const s=on?'_on':'',b='projecthero:block/power_dampener_';
  const E=JSON.parse(JSON.stringify(el));E.forEach(e=>{if(e.light_emission&&!on)delete e.light_emission,delete e.shade; delete e.light_emission});
  const m={parent:'minecraft:block/block',ambientocclusion:false,textures:{casing:b+'casing',vent:b+'vent',trim:b+'trim',panel:b+'panel'+s,core:b+'core'+s,particle:b+'casing'},elements:E};
  if(id.endsWith('large'))m.display={...disp,gui:{rotation:[30,225,0],translation:[0,-3,0],scale:[.44,.44,.44]}};
  w(`models/block/${id}${s}.json`,m)}
 w(`models/item/${id}.json`,{parent:`projecthero:block/${id}_on`});
 const v={};for(const[d,y]of[['north',0],['east',90],['south',180],['west',270]])for(const l of[false,true])v[`facing=${d},lit=${l}`]={model:`projecthero:block/${id}${l?'_on':''}`,...(y?{y}:{})};
 w(`blockstates/${id}.json`,{variants:v})}
for(const i of['power_cuffs','cuff_key'])w(`models/item/${i}.json`,{parent:'minecraft:item/generated',textures:{layer0:`projecthero:item/${i}`}});
// contact sheet for a look
const Sx=[...['casing','vent','trim','panel','panel_on','core','core_on'].map(n=>'block/power_dampener_'+n),'item/power_cuffs','item/cuff_key'];
module.exports={png,A,Sx};
