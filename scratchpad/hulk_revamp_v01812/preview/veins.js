// Veins that grow in from the edges of the screen. Works in GUI pixels, so it fits every window and GUI scale. Plain whole-number maths, so the mod can do exactly the same.
const CELL=2;
function rng(seed){let s=seed|0;return()=>{s=(Math.imul(s,1103515245)+12345)|0;return((s>>>8)&0xffff)/65536}}
// out: {cols,rows,birth: rage at which this cell shows (255 = never), core: 0 rim .. 1 middle}
function grow(gw,gh){const cols=Math.ceil(gw/CELL),rows=Math.ceil(gh/CELL),birth=new Float32Array(cols*rows).fill(255),core=new Float32Array(cols*rows);
 const clear=(x,y)=>{const u=(x/cols-.5)/.5,v=(y/rows-.5)/.5;return Math.sqrt(u*u*1.15+v*v*.95)}; // 0 middle, 1 at the sides
 const put=(x,y,b,c)=>{x|=0;y|=0;if(x<0||y<0||x>=cols||y>=rows)return;const o=y*cols+x;if(b<birth[o])birth[o]=b;if(c>core[o])core[o]=c};
 const unit=Math.min(cols,rows*1.78)/240; // the same share of every screen
 function vein(r,x,y,dir,len,wide,b0,b1,depth){let d=dir;const aim=dir;for(let i=0;i<len;i++){const t=i/len,b=b0+(b1-b0)*t,w=wide*(1-t*.8);
   if(clear(x,y)<.6)return;
   const R=Math.ceil(w);for(let a=-R;a<=R;a++)for(let c=-R;c<=R;c++){const q=Math.sqrt(a*a+c*c);if(q<=w+.15)put(x+a,y+c,b+q*9*(1-t*.5),1-q/(w+.8))}
   d+=(r()-.5)*.95;d+=(aim-d)*.16;x+=Math.cos(d);y+=Math.sin(d);
   if(depth<3&&i>3&&r()<(depth==0?.085:.07)){const s=r()<.5?-1:1;vein(r,x,y,d+s*(.55+r()*.6),(len-i)*(.45+r()*.35),Math.max(.3,w*.62),b+3,Math.min(104,b1+4),depth+1)}}}
 const r=rng(77713),P=Math.PI;
 // [side, place along it 0..1, lean, length, thickness, first seen at rage]
 const T=[['L',.08,.5,46,1.7,14],['L',.3,.1,40,1.5,30],['L',.52,-.15,44,1.9,20],['L',.74,-.1,36,1.4,42],['L',.95,-.55,46,1.8,26],
  ['R',.05,-.5,46,1.8,18],['R',.27,-.1,42,1.6,26],['R',.47,.15,40,1.5,36],['R',.66,.05,34,1.3,50],['R',.97,.6,40,1.6,22],
  ['T',.14,.3,26,1.4,24],['T',.3,.15,20,1.1,48],['T',.44,0,14,.9,66],['T',.58,-.1,15,.9,58],['T',.72,-.2,21,1.2,40],['T',.88,-.3,28,1.5,16],
  ['B',.1,.4,26,1.4,34],['B',.22,.2,20,1.1,54],['B',.8,-.2,18,1.1,60],['B',.92,-.4,26,1.4,32]];
 for(const [s,p,lean,len,w,b] of T){const L=len*unit;if(s=='L')vein(r,0,p*rows,lean,L,w,b,100,0);if(s=='R')vein(r,cols-1,p*rows,P-lean*-1,L,w,b,100,0);if(s=='T')vein(r,p*cols,0,P/2-lean,L,w,b,100,0);if(s=='B')vein(r,p*cols,rows-1,-P/2+lean,L,w,b,100,0)}
 return{cols,rows,birth,core}}
// a heartbeat: two soft bumps, 0..1
const beat=p=>{p-=Math.floor(p);const g=(c,w)=>Math.exp(-((p-c)*(p-c))/(w*w));return Math.min(1,g(.16,.075)+.6*g(.4,.085))};
module.exports={CELL,grow,beat};
