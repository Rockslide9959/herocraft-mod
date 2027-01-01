const R=require('./render.js'),GL=require('./glow.js'),P=require('./poses.js'),{spawn}=require('child_process');
const FPS=24,N=FPS*11,W=640,H=720,ff=spawn(R.FF,['-y','-loglevel','error','-f','rawvideo','-pix_fmt','rgb24','-s',W*2+'x'+H,'-r',FPS,'-i','-','-threads','2','-c:v','h264_mf','-b:v','7M','-pix_fmt','yuv420p','-movflags','+faststart','glow_climb.mp4']);
ff.stderr.on('data',d=>console.log(''+d));const pick={};[50,65,75,85,95,100].forEach(r=>pick[r]=1);const sheet=R.image(1920,720);let cell=0;
(async()=>{for(let n=0;n<N;n++){const t=n/FPS,rage=Math.min(100,50+Math.max(0,t-.8)*50/8.4),g=GL.at(rage,Math.sin(t*5)),im=R.image(W*2,H);
 [0,1].forEach(d=>{const yaw=-28+Math.sin(t*.57)*(d?38:38)+(t>6?Math.min(1,(t-6)/2.5)*0:0);const s=R.image(W,H,d?u=>[10+8*u,13+10*u,26+12*u]:u=>[150+40*u,186+20*u,226-6*u]);R.raster(s,R.camera({yaw,pitch:6,scale:10,at:[0,33,0]}),R.hulk(P.idle(t)),{glow:g,light:d?[.24,.27,.36]:[1,1,1]});R.blit(im,s,d*W,0)});
 R.text(im,'RAGE '+Math.round(rage),W,22,5,[255,255,255],1);R.text(im,'DAY',60,26,3,[30,50,70]);R.text(im,'NIGHT',W*2-150,26,3,[170,200,170]);
 const rr=[50,65,75,85,95,100][cell];if(rr&&rage>=rr){const h=R.half(im);R.blit(sheet,h,(cell%3)*640,(cell/3|0)*360);cell++}
 if(!ff.stdin.write(Buffer.from(im.px)))await new Promise(r=>ff.stdin.once('drain',r))}
ff.stdin.end();R.save('glow_climb_sheet.png',sheet)})();ff.on('close',c=>console.log('film',c));
