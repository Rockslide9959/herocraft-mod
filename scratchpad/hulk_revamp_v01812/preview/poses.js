// the moves, as turns of the mod's own bones. +x turn = limb swings forward, knee bends are -x, elbow bends +x
const {mul,ap,rot,BONES}=require('./model.js');
const cl=x=>Math.max(0,Math.min(1,x)),sm=x=>{x=cl(x);return x*x*(3-2*x)},lp=(a,b,k)=>a+(b-a)*k;
const key=(t,...k)=>{if(t<=k[0][0])return k[0][1];for(let i=1;i<k.length;i++)if(t<=k[i][0])return lp(k[i-1][1],k[i][1],sm((t-k[i-1][0])/(k[i][0]-k[i-1][0])));return k[k.length-1][1]};
// legs: put each ankle where it has to be (x out, y up, z) and work out hip and knee
function legs(pose,feet){const root=pose.root||{},R=rot(...(root.r||[0,0,0])),p=root.p||[0,0,0];for(const [n,sx] of [['right',1],['left',-1]]){const f=feet[n],H=BONES[n+'_leg'][1],K=BONES[n+'_shin'][1],A=BONES[n+'_foot'][1];
 const hip=ap(R,H).map((v,i)=>v+p[i]),d=[f[0]-hip[0],f[1]-hip[1],f[2]-hip[2]],l=ap([0,1,2].map(i=>[R[0][i],R[1][i],R[2][i]]),d); // in the hips' own frame
 const a=[K[0]-H[0],K[1]-H[1],K[2]-H[2]],b=[A[0]-K[0],A[1]-K[1],A[2]-K[2]];
 // search: knee bend by distance, then swing, then splay
 const want=Math.hypot(...l);let lo=0,hi=140;const at=k=>{const q=ap(rot(-k,0,0),b);return[a[0]+q[0],a[1]+q[1],a[2]+q[2]]};for(let i=0;i<22;i++){const k=(lo+hi)/2;Math.hypot(...at(k))>want?lo=k:hi=k}
 const v=at(lo),yz=Math.hypot(v[1],v[2]);const roll=Math.atan2(l[0],-l[1])-Math.atan2(v[0],-v[1]); // R=Z*X: x first
 const z0=Math.atan2(v[2],-v[1]),ly=-Math.hypot(l[1],l[0]*0),t1=Math.atan2(l[2],Math.hypot(l[1],l[0]-v[0]*0)-0);
 const sw=(z0-Math.atan2(l[2],-l[1]))*180/Math.PI;const w=ap(rot(sw,0,0),v);let best=Math.atan2(l[1],l[0])-Math.atan2(w[1],w[0]);best=((best*180/Math.PI+540)%360)-180;
 pose[n+'_leg']={r:[sw,0,best]};pose[n+'_shin']={r:[-lo,0,0]};pose[n+'_foot']={r:[lo-sw+(f[3]||0)-(root.r?.[0]||0),0,-best]}}return pose}
const S={right:[9.9,5.2,1.6],left:[-9.9,5.2,1.6]};
const arms=(p,r,l)=>{for(const [n,a,s] of [['right',r,1],['left',l,-1]]){p[n+'_arm']={r:[a[0],s*(a[3]||0),s*a[1]]};p[n+'_forearm']={r:[a[2],0,s*(a[4]||0)]};p[n+'_hand']={r:[a[5]||0,0,0]}}return p};
function idle(t){const b=Math.sin(t*2.1),p={root:{p:[0,-.9+b*.25,0]},body:{r:[-1.5+b*1.3,0,0]},head:{r:[1.5-b*1.1,Math.sin(t*.9)*5,0]}};arms(p,[2+b*1.5,3+b*1.6,6+b*2],[2+b*1.5,3+b*1.6,6+b*2]);return legs(p,{right:[10.3,5.2,2.4],left:[-10.3,5.2,.2]})}
// one stride a second and a bit; the planted foot really stays put (the floor slides by the same amount)
const STRIDE=40,WT=1.25;
function walk(t,k=1){const way=t/WT,feet={},al={};for(const [n,o,s] of [['right',0,1],['left',.5,-1]]){let q=way+o;q-=Math.floor(q);let z,y=5.2,toe=0;const r=STRIDE*.55/2;if(q<.55){const u=q/.55;z=-r+2*r*u;const off=sm((u-.72)/.28);toe=-26*off;y+=5.3*off}else{const u=(q-.55)/.45;z=r-2*r*sm(u);y+=Math.sin(u*Math.PI)*4+5.3*(1-sm(u));toe=lp(-26,14,sm(u))*(u<.9?1:(1-u)*10)}al[n]=z/r;feet[n]=[s*lp(10.3,8.6,k),lp(5.2,y,k),lp(1.4,1.4+z,k),toe*k]}
 const f=-al.right*k,w=Math.PI*2*way,bob=Math.cos(w*2-1)*.9*k,sway=Math.sin(w+.6)*k;const p={root:{p:[sway*1.1,-2.1*k-.9-bob,0],r:[0,f*5,sway*-1.6]},body:{r:[-7*k,-f*13,sway*2.4]},head:{r:[6*k,f*8,0]}};
 arms(p,[-f*26+3,6,14+12*Math.max(0,-f)],[f*26+3,6,14+12*Math.max(0,f)]);return legs(p,feet)}
// wind up, drive the right fist straight out, hold, come back
function punch(t){const K=(...k)=>key(t,...k);const p={root:{p:[0,K([0,-.9],[.45,-3.4],[.62,-4.2],[1.15,-4],[1.7,-.9]),K([0,0],[.45,3],[.6,-5],[1.15,-5],[1.7,0])],r:[0,K([0,0],[.45,-14],[.6,16],[1.15,15],[1.7,0]),0]},
  body:{r:[K([0,0],[.45,2],[.6,-14],[1.15,-12],[1.7,0]),K([0,0],[.45,-30],[.6,30],[1.15,28],[1.7,0]),0]},head:{r:[K([0,0],[.6,10],[1.15,8],[1.7,0]),K([0,0],[.45,42],[.6,-42],[1.15,-40],[1.7,0]),0]}};
 arms(p,[K([0,3],[.45,-34],[.6,98],[1.15,94],[1.7,3]),K([0,4],[.45,22],[.6,4],[1.15,5],[1.7,4]),K([0,8],[.45,98],[.6,0],[1.15,2],[1.7,8]),K([0,0],[.6,0]),0],
  [K([0,3],[.45,42],[.6,-26],[1.15,-22],[1.7,3]),K([0,4],[.45,14],[.6,16],[1.15,16],[1.7,4]),K([0,8],[.45,70],[.6,66],[1.15,60],[1.7,8])]);
 return legs(p,{right:[10.8,5.2+K([.45,0],[.6,3.2],[1.15,3.2],[1.6,0]),K([0,2.4],[.3,2.4],[.45,8],[1.15,8],[1.45,5],[1.7,2.4]),K([.45,0],[.6,-14],[1.15,-14],[1.6,0])],left:[-10.6,5.2+Math.sin(cl((t-.3)/.3)*Math.PI)*3+Math.sin(cl((t-1.25)/.4)*Math.PI)*2,K([0,.2],[.3,.2],[.6,-11],[1.2,-11],[1.65,.2])]})}
// both fists up over the head, then into the ground
function smash(t){const K=(...k)=>key(t,...k);const hit=.95,up=.62;const p={root:{p:[0,K([0,-.9],[.25,-4],[up,1.2],[hit,-14.4],[1.7,-14],[2.5,-.9]),K([0,0],[up,1.5],[hit,3],[1.7,3],[2.5,0])],r:[K([0,0],[up,3],[hit,-20],[1.7,-19],[2.5,0]),0,0]},
  body:{r:[K([0,0],[up,16],[hit,-36],[1.7,-34],[2.5,0]),0,0]},head:{r:[K([0,0],[up,4],[hit,30],[1.7,28],[2.5,0]),0,0]}};
 const a=[K([0,3],[.25,-14],[up,158],[hit-.1,120],[hit,83],[1.7,80],[2.5,3]),K([0,4],[.25,12],[up,8],[hit,3],[1.7,3],[2.5,4]),K([0,8],[.25,30],[up,46],[hit,4],[1.7,6],[2.5,8])];arms(p,a,a);
 const w=K([0,10.3],[up,10.3],[hit,12.6],[1.9,12.6],[2.4,10.3]);return legs(p,{right:[w,5.2,K([0,2.4],[hit,4],[2.4,2.4])],left:[-w,5.2,K([0,.2],[hit,-1],[2.4,.2])]})}
const HIT=.95;
function blend(a,b,k){const o={};for(const n of new Set([...Object.keys(a),...Object.keys(b)])){const q=a[n]||{},w=b[n]||{},m=(x,y)=>[0,1,2].map(i=>lp((x||[0,0,0])[i],(y||[0,0,0])[i],k));o[n]={r:m(q.r,w.r),p:m(q.p,w.p)}}return o}
module.exports={idle,walk,punch,smash,blend,legs,arms,key,sm,cl,lp,HIT,STRIDE,WT};
