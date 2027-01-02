// Every plate of the new Hulkbuster V2. 1 unit = 1/16 block, he faces -z, his right is +x. Piece names end in _r / _l.
const K=require('./kit.js'),{shell,loft,box,bar,strip,rot}=K;
// bones: [parent, joint]
const BONES={root:[null,[0,0,0]],hips:['root',[0,28,0]],torso:['hips',[0,31,0]],head:['torso',[0,50.5,-.5]]};
for(const [q,x] of [['r',1],['l',-1]]){const b=(n,p,v)=>BONES[n+'_'+q]=[BONES[p]?p:p+'_'+q,[x*v[0],v[1],v[2]]];b('pauld','torso',[14.8,48.3,0]);b('arm','torso',[14.8,48.3,0]);b('fore','arm',[18,40.2,.2]);b('fist','fore',[19.6,28.2,-.2]);b('thigh','hips',[6.2,27.6,0]);b('shin','thigh',[6.5,16.6,0]);b('foot','shin',[6.8,4.9,.6])}
const both=f=>{f(1,'_r');f(-1,'_l')};
// ================= HEAD: small, low, red; gold face
const HZ=-.6;
shell('head',(i,k)=>i>=3?(i==3&&/^F/.test(k)?'face':'crown'):/^F/.test(k)?'face':k=='R'?'helmS_r':k=='L'?'helmS_l':'helmB','red',[[50.1,6.8,7.6,1.5,0,HZ-.4],[51.5,8.8,9.2,1.9,0,HZ-.2],[54.2,9.9,10.2,2.15,0,HZ],[56.9,9.7,9.9,2.2,0,HZ+.1],[58.7,8,8.3,2.1,0,HZ+.3],[59.7,5.6,5.9,1.7,0,HZ+.45]],{th:.7});
loft('head','crown','red',[[59.3,5.4,5.7,1.6],[59.95,4.2,4.5,1.3]],{at:[0,0,HZ+.45]});
loft('head','crown','red',[[0,3.5,3.6,.6],[.55,2.7,2.9,.6]],{at:[0,58.05,HZ-3.5],r:[-42,0,0]});
both((s,q)=>{box('head','helmS'+q,'red',[.7,3,3.4],{at:[5.05,54.3,HZ+.3],c:.5},s);loft('head','helmS'+q,'dark',[[0,1.9,1.9,.5],[.35,1.5,1.5,.4]],{ax:'x',at:[5.35,54.3,HZ+.3]},s)});
loft('head','helmB','dark',[[50,4.6,1.2,.2],[53,5.6,1.2,.2]],{at:[0,0,HZ+4.6]});
const X=require('./body.js')(K,BONES);
module.exports={BONES,HZ,...X};
