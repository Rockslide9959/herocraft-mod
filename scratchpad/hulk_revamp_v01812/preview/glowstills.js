const R=require('./render.js'),GL=require('./glow.js'),P=require('./poses.js');
const day=t=>[150+40*t,186+20*t,226-6*t],night=t=>[10+8*t,13+10*t,26+12*t];
const W=400,H=430,ages=[60,70,80,90,100];
function sheet(file,dark){const TOP=44,im=R.image(W*5,TOP+H*3,dark?()=>[14,17,30]:()=>[222,228,236]);ages.forEach((r,c)=>{const g=GL.at(r);[-22,-90,180].forEach((yaw,k)=>{R.blit(im,R.shot(W,H,{yaw,pitch:6,scale:5.9,at:[0,32,0]},R.hulk(P.idle(0)),dark?night:day,{glow:g,light:dark?[.24,.27,.36]:[1,1,1]}),c*W,TOP+k*H)});
 R.text(im,'RAGE '+r,c*W+W/2,12,3,dark?[210,255,190]:[24,40,24],1)});R.save(file,im)}
sheet('glow_day.png',false);sheet('glow_night.png',true);
