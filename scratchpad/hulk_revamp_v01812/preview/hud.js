const R=require('./render.js'),VN=require('./veins.js');const D='mc/assets/minecraft/textures/',S=D+'gui/sprites/',GW=480,GH=270;
const cl=x=>Math.max(0,Math.min(1,x));
const font=R.unpng(D+'font/ascii.png'),wid=c=>{if(c==' ')return 4;const k=c.charCodeAt(0),X=(k&15)*8,Y=(k>>4)*8;for(let x=7;x>=0;x--)for(let y=0;y<8;y++)if(font.px[((Y+y)*font.W+X+x)*4+3]>0)return x+2;return 4},tw=s=>[...s].reduce((a,c)=>a+wid(c),0);
const sp={};const sprite=n=>sp[n]??=R.unpng(S+n+'.png');
const hex=h=>[h>>16&255,h>>8&255,h&255];
class G{constructor(){this.px=new Float32Array(GW*GH*3);this.a=new Float32Array(GW*GH)}
 dot(x,y,c,a=1){if(x<0||y<0||x>=GW||y>=GH||a<=0)return;const o=y*GW+x,b=this.a[o],n=a+b*(1-a);for(let k=0;k<3;k++)this.px[o*3+k]=(c[k]*a+this.px[o*3+k]*b*(1-a))/n;this.a[o]=n}
 fill(x0,y0,x1,y1,c,a=1){for(let y=y0;y<y1;y++)for(let x=x0;x<x1;x++)this.dot(x,y,c,a)}
 spr(n,x,y,w,h,u=0){const t=sprite(n);w??=t.W;h??=t.H;for(let j=0;j<h;j++)for(let i=0;i<w;i++){const o=(j*t.W+u+i)*4;this.dot(x+i,y+j,[t.px[o],t.px[o+1],t.px[o+2]],t.px[o+3]/255)}}
 str(s,x,y,col){for(const [d,k] of [[1,.25],[0,1]]){let X=x+d;for(const c of s){const q=c.charCodeAt(0),U=(q&15)*8,V=(q>>4)*8;for(let j=0;j<8;j++)for(let i=0;i<8;i++)if(font.px[((V+j)*font.W+U+i)*4+3]>0)this.dot(X+i,y+d+j,hex(col).map(v=>v*k));X+=wid(c)}}}
}
const TIERS=[[0,'Calm',0xAAAAAA,50,5,1],[25,'Annoyed',0xFFE27A,57.5,7.5,1.25],[50,'Angry',0xFFAA00,65,10,1.5],[75,'Enraged',0xFF5555,72.5,12.5,2],[100,'Full Rage',0xFF3A3A,80,15,2.5]];
const tier=r=>[...TIERS].reverse().find(t=>r>=t[0]);
function vanilla(g,hp,old){g.spr('hud/hotbar',GW/2-91,GH-22);g.spr('hud/hotbar_selection',GW/2-92,GH-23);g.spr('hud/experience_bar_background',GW/2-91,GH-29);g.spr('hud/crosshair',(GW-15)/2|0,(GH-15)/2|0);
 const h=hp*40;for(let i=19;i>=0;i--){const x=GW/2-91+(i%10)*8,y=GH-39-(i/10|0)*10;g.spr('hud/heart/container',x,y);if(h>i*2+1)g.spr('hud/heart/full',x,y);else if(h>i*2)g.spr('hud/heart/half',x,y)}
 for(let i=0;i<10;i++){const x=GW/2+91-i*8-9;g.spr('hud/food_empty',x,GH-39);g.spr('hud/food_full',x,GH-39)}}
const W=122,X0=GW-4-W,BOT=GH-41;
function keys(g,cds={}){const y=BOT-22;g.spr('hud/hotbar',X0,y,121,22);g.spr('hud/hotbar',X0+121,y,1,22,181);[...'RGZXCV'].forEach((k,i)=>{const ix=X0+3+i*20,iy=y+3,c=cds[k];g.str(k,ix+8-(wid(k)>>1)-(c?3:0),c?iy:iy+4,c?0xAAAAAA:0xFFFFFF);if(c){g.fill(ix,iy+16-Math.round(16*c[1]),ix+16,iy+16,[255,255,255],.5);g.str(''+c[0],ix+17-tw(''+c[0]),iy+9,0xFFFFFF)}});return y}
function tags(g,y,T){let lines=[[]],w=0;for(const t of T){const q=tw(t[0]);if(lines.at(-1).length&&w+6+q>W){lines.push([]);w=0}lines.at(-1).push(t);w+=(lines.at(-1).length>1?6:0)+q}for(const L of lines.reverse()){y-=10;let x=X0;for(const t of L){g.str(t[0],x,y,t[1]);x+=tw(t[0])+6}}return y}
const num=v=>String(+v.toFixed(2));
// today's HUD
function today(g,s){let y=keys(g,s.cd);const by=y-8,lw=tw('Rage'),bx=X0+lw+4,bw=W-lw-4-tw('0:00')-3;g.str('Rage',X0,by-2,0xFFFFFF);g.fill(bx,by,bx+bw,by+3,[10,60,10]);g.fill(bx,by,bx+Math.round(bw*s.rage/200),by+3,[60,200,40]);for(const t of [25,50,75,100])g.fill(bx+Math.round(bw*t/200),by-2,bx+Math.round(bw*t/200)+1,by+5,[255,255,255],.75);const v=''+Math.floor(s.rage);g.str(v,X0+W-tw(v),by-2,0x9BFF3A);y=by;
 const O=[[0,50,5,1],[25,60,10,1.25],[50,70,15,1.5],[75,80,20,2],[100,90,25,2.5]].reverse().find(t=>s.rage>=t[0]),t=tier(s.rage);y=tags(g,y-0,[['Health '+Math.ceil(s.hp*500)+'/500',0xFF9A9A],['Shrugs off '+O[1]+'%',0xE8E8E8],['Heals '+O[2]+'/s',0xE8E8E8],['Damage x'+O[3],0xE8E8E8]]);y-=10;g.str('Hulk Form',X0,y,0x55FF55);y-=10;g.str(t[1],X0,y,t[2])}
// the new one. rage, limit, prog 0..1 towards the next +10, hp 0..1
function fresh(g,s){let y=keys(g,s.cd);const t=tier(s.rage),lim=s.limit;
 // Rage: a Gauge as wide as the column. ten cells of 10 rage; cells past the limit are shut, the next one fills up with the damage he takes
 let by=y-11;const CW=12;g.fill(X0,by,X0+W,by+9,[0,0,0],.85);for(let i=0;i<10;i++){const x=X0+1+i*CW+(i>0?0:0),w=CW-1+(i==9?1:0),open=lim>=(i+1)*10,f=cl((s.rage-i*10)/10);
  if(open){g.fill(x,by+1,x+w,by+8,[16,58,18]);const n=Math.round(w*f),heat=i/9;const c=[70+90*heat,205+45*heat,48+10*heat];if(n){g.fill(x,by+1,x+n,by+8,c);g.fill(x,by+1,x+n,by+2,c.map(v=>Math.min(255,v*1.25+25)));g.fill(x,by+6,x+n,by+8,c.map(v=>v*.68))}}
  else{g.fill(x,by+1,x+w,by+8,[30,32,30]);for(let j=0;j<7;j++)for(let q=0;q<w;q++)if((q+j)%4==0)g.dot(x+q,by+1+j,[52,56,52]);if(lim==i*10){const n=Math.round(w*(s.prog||0));g.fill(x,by+1,x+n,by+8,[92,112,84]);g.fill(x,by+6,x+n,by+8,[196,214,180]);}}}
 const lx=X0+1+lim/10*CW-1;if(lim<100)g.fill(lx,by-1,lx+1,by+10,[255,255,255]);
 if(s.pop>0){const i=lim/10-1,x=X0+1+i*CW;g.fill(x-1,by,x+CW,by+9,[235,255,210],.75*s.pop)}
 y=by-10;g.str('Rage',X0,y,0xFFFFFF);const a=''+Math.floor(s.rage),b='/'+lim;g.str(b,X0+W-tw(b),y,s.pop>0?0xFFFFFF:0xAAAAAA);g.str(a,X0+W-tw(b)-tw(a),y,s.rage>=75?0xB8FF7A:0x7CE05A);
 // Health: a Meter
 const hv=Math.ceil(s.hp*100)+'/100',hl=tw('Health'),hb=y-9,bx=X0+hl+4,bw=W-hl-4-tw('100/100')-3;g.str('Health',X0,hb-2,0xFFFFFF);g.str(hv,X0+W-tw(hv),hb-2,0xFF9A9A);g.spr('boss_bar/red_background',bx,hb-1,bw-1);g.spr('boss_bar/red_background',bx+bw-1,hb-1,1,5,181);const hw=Math.round(bw*s.hp);if(hw>0)g.spr('boss_bar/red_progress',bx,hb-1,hw);y=hb-2;
 y=tags(g,y,[['Shrugs off '+num(t[3])+'%',0xE8E8E8],['Heals '+num(t[4])+'/s',0xE8E8E8],['Hits x'+num(t[5]),0xE8E8E8]]);y-=10;g.str('Hulk Form',X0,y,0x55FF55);g.str(t[1],X0+tw('Hulk Form')+6,y,t[2])}
let VM;
function edges(g,rage,ph){VM??=VN.grow(GW,GH);const f=cl(rage/100),b=VN.beat(ph)*cl((rage-35)/65);
 // green edge: always there, in soft steps
 const C=VN.CELL,deep=20+26*f,top=.25+.3*f+.05*b;for(let y=0;y<VM.rows;y++)for(let x=0;x<VM.cols;x++){const d=Math.min(x,VM.cols-1-x,(y)*1.15,(VM.rows-1-y)*1.15)*C;const k=cl(1-d/deep);let a=Math.round(k*k*10)/10*top;if(a>.01)g.fill(x*C,y*C,x*C+C,y*C+C,[40,170+30*f,36],a);
  const o=y*VM.cols+x,bi=VM.birth[o]-b*2.5;if(bi<rage){const age=cl((rage-bi)/9),c=VM.core[o],l=c*(.62+.38*b)*(.55+.45*f);g.fill(x*C,y*C,x*C+C,y*C+C,[16+92*l,74+176*l,22+44*l],(.42+.4*c)*age*(.72+.28*f))}}}
function compose(bg,sc,fn){const g=new G();fn(g);const im={w:bg.w,h:bg.h,px:new Uint8Array(bg.px)};for(let y=0;y<im.h;y++){const gy=(y/sc|0);for(let x=0;x<im.w;x++){const o=gy*GW+(x/sc|0),a=g.a[o];if(!a)continue;const q=(y*im.w+x)*3;for(let k=0;k<3;k++)im.px[q+k]=im.px[q+k]*(1-a)+g.px[o*3+k]*a}}return im}
module.exports={G,GW,GH,today,fresh,edges,vanilla,compose,tier};
