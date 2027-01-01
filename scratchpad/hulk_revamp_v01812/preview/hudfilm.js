const R=require('./render.js'),H=require('./hud.js'),scene=require('./scene.js'),{spawn}=require('child_process');const FPS=20,T=15,W=1440,HH=810,bg=scene(W,HH);
const ff=spawn(R.FF,['-y','-loglevel','error','-f','rawvideo','-pix_fmt','rgb24','-s',W+'x'+HH,'-r',FPS,'-i','-','-threads','2','-c:v','h264_mf','-b:v','6M','-pix_fmt','yuv420p','-movflags','+faststart','hud_rage.mp4']);ff.stderr.on('data',d=>console.log(''+d));
const sheet=R.image(1440,810);let cell=0,ph=0,pop=0,limit=10,dmg=0,rage=0,hp=1;const at=[0,3,5.5,8,10.5,14];
(async()=>{for(let n=0;n<FPS*T;n++){const t=n/FPS;
 // hits every so often: 900 damage in all between 1 and 10 s, then he calms down
 if(t>1&&t<10.2){dmg+=930/9.2/FPS;const L=Math.min(100,10+Math.floor(dmg/100)*10);if(L>limit){limit=L;pop=1}rage=Math.min(limit,rage+(limit-rage)*.16+.1);hp=Math.max(.35,1-.5*Math.sin(Math.min(1,(t-1)/9)*2.2)+.08*Math.sin(t*3))}else if(t>=10.9){rage=Math.max(0,rage-100/3.4/FPS);hp=Math.min(1,hp+.01)}
 pop=Math.max(0,pop-1/(FPS*.6));ph+=(.8+1.0*Math.max(0,(rage-35)/65))/FPS;
 const s={rage,limit,prog:limit<100?(dmg%100)/100:0,hp,pop},im=H.compose(bg,3,g=>{H.edges(g,rage,ph);H.vanilla(g,hp);H.fresh(g,s)});
 if(t>=at[cell]){R.blit(sheet,(()=>{const h=R.half(im),o=R.image(480,270);for(let y=0;y<270;y++)for(let x=0;x<480;x++)for(let k=0;k<3;k++)o.px[(y*480+x)*3+k]=im.px[((y*3+1)*W+x*3+1)*3+k];return o})(),(cell%3)*480,(cell/3|0)*270);cell++}
 if(!ff.stdin.write(Buffer.from(im.px)))await new Promise(r=>ff.stdin.once('drain',r))}ff.stdin.end();const q=R.image(1440,540);R.blit(q,sheet,0,0);R.save('hud_rage_sheet.png',q)})();ff.on('close',c=>console.log('film',c));
