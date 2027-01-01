// v0.18.12, the HUD as the user wants it: keys + a Meter rage bar, a Meter health bar where the hearts were. Run in the folder that holds mc/ (vanilla textures).
const R=require('./render.js'),H=require('./hud.js'),{GW,GH,G}=H;const hp=.64;
const W=122,X0=GW-4-W,BOT=GH-4,cl=x=>Math.max(0,Math.min(1,x));
const bar=(g,c,x,y,w,f)=>{for(const [n,to] of [['background',w],['progress',Math.round(w*cl(f))]])for(let i=0;i<to;i++)g.spr('boss_bar/'+c+'_'+n,x+i,y,1,5,i>=w-2?182-(w-i):i)};
const wid=s=>{let n=0;for(const c of s)n+=c==' '?4:c=='1'||/[0-9RageGZXCVA-Z]/.test(c)?6:6;return n};
function hud(g,s){g.spr('hud/hotbar',GW/2-91,GH-22);g.spr('hud/hotbar_selection',GW/2-92,GH-23);g.spr('hud/experience_bar_background',GW/2-91,GH-29);g.spr('hud/crosshair',(GW-15)/2|0,(GH-15)/2|0);
 for(let i=0;i<10;i++){const x=GW/2+91-i*8-9;g.spr('hud/food_empty',x,GH-39);g.spr('hud/food_full',x,GH-39)}
 const v=''+Math.ceil(s.hp*100);bar(g,'red',GW/2-91,GH-37,60,s.hp);g.str(v,GW/2-91+81-wid(v),GH-38,0xFFFFFF);
 const y=BOT-22;g.spr('hud/hotbar',X0,y,121,22);g.spr('hud/hotbar',X0+121,y,1,22,181);[...'RGZXCV'].forEach((k,i)=>g.str(k,X0+3+i*20+5,y+7,0xFFFFFF));
 const by=y-8,lw=wid('Rage'),bx=X0+lw+4,bw=W-lw-4-20-3;g.str('Rage',X0,by-2,0xFFFFFF);bar(g,'green',bx,by-1,bw,s.rage/100);if(s.limit<100)g.fill(bx+Math.round(bw*s.limit/100),by-2,bx+Math.round(bw*s.limit/100)+1,by+5,[255,255,255]);const r=''+s.rage;g.str(r,X0+W-wid(r),by-2,0x9BFF3A)}
const bg=R.unpng('bg.png'),im3={w:bg.W,h:bg.H,px:new Uint8Array(bg.W*bg.H*3)};for(let i=0;i<bg.W*bg.H;i++)for(let k=0;k<3;k++)im3.px[i*3+k]=bg.px[i*4+k];
const S=[{rage:0,limit:10,hp:1},{rage:60,limit:70,hp},{rage:100,limit:100,hp:.38}],out=R.image(1920,3*1080+3*50);S.forEach((s,i)=>{const a=H.compose(im3,4,g=>{H.edges(g,s.rage,.16);hud(g,s)});R.text(out,'RAGE '+s.rage+(s.limit<100?'  LIMIT '+s.limit:''),30,i*1130+12,4,[24,40,24]);R.blit(out,a,0,i*1130+50)});R.save(process.argv[2],out);
