// node swap_check.js out.png part yaw t,t,.. [cols] [width] : the baked part swap (repair.bin) played back on the suit, with the limb's socket left open
require('os').setPriority(10);const S=require('./suitup.js'),{R}=S.Q,PC=require('./play_check.js'),{B}=require('./export_swap.js');
const [,,out,part,yaw,ts,cols=6,w=290]=process.argv,F=PC.read('repair.bin'),W=+w,H=Math.round(W*1.1),T=ts.split(',').map(Number),C=+cols,sheet=R.image(W*C,H*Math.ceil(T.length/C));
const q=part.slice(-1),OWN=part=='head'?/^head$/:part=='chest'?/_front$/:part.startsWith('arm')?new RegExp('^(pod|arm|forearm|hand)_'+q+'$'):new RegExp('^(thigh|shin|foot)_'+q+'$'),body=R.suit();
T.forEach((t,i)=>{const at=[0,38,12],cam=R.camera({yaw:+yaw,pitch:10,at,scale:W/118,dist:190}),eye=at.map((v,k)=>v-cam.f[k]*190),im=R.image(W,H),open=t>=B.grab;
 R.raster(im,cam,[...body.filter(f=>!(open&&OWN.test(f.b.bone))),...PC.faces(F,part,t,eye,'hulkbuster_1_repair').filter(f=>f)]);R.blit(sheet,im,i%C*W,(i/C|0)*H);R.text(sheet,part+' '+t,i%C*W+6,(i/C|0)*H+6,1)});R.save(out,sheet);
