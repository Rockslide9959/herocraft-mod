// v0.18.11 Master Mold's new body: the boxes of the preview the user picked (preview 2), slimmed and hung on bones.
// Units: 1 = one texture pixel; ~120 tall; front = -z; his right = -x (the same axes as a Bedrock geo file).
// Bone names: a2_/a3_ = lost at phase 2/3, b2_/b3_ = only there from phase 2/3 on, e<i> = the eyes of head h<i>.
const H=(a,b,c)=>{const h=Math.sin(a*127.1+b*311.7+c*74.7)*43758.5453;return h-Math.floor(h)},cl=(x,a=0,b=1)=>Math.max(a,Math.min(b,x));
const mul=(A,B)=>{const o=[];for(let i=0;i<3;i++)for(let j=0;j<3;j++)o.push(A[i*3]*B[j]+A[i*3+1]*B[3+j]+A[i*3+2]*B[6+j]);return o},ap=(M,v)=>[M[0]*v[0]+M[1]*v[1]+M[2]*v[2],M[3]*v[0]+M[4]*v[1]+M[5]*v[2],M[6]*v[0]+M[7]*v[1]+M[8]*v[2]],add=(a,b)=>a.map((v,i)=>v+b[i]);
const rot=(x=0,y=0,z=0)=>{const r=Math.PI/180,[a,b,c]=[x*r,y*r,z*r],C=Math.cos,S=Math.sin;return mul([C(c),-S(c),0,S(c),C(c),0,0,0,1],mul([C(b),0,S(b),0,1,0,-S(b),0,C(b)],[1,0,0,0,C(a),-S(a),0,S(a),C(a)]))};
const BX=[],BONES=[];let F={R:rot(),t:[0,0,0],s:1},cur=null;
function G(p,r,fn,s=1){const o=F;F={R:mul(o.R,rot(...(r||[]))),t:add(o.t,ap(o.R,p.map(v=>v*o.s))),s:o.s*s};fn();F=o}
function B(x,y,z,w,h,d,m,r,x2){BX.push({c:add(F.t,ap(F.R,[x*F.s,y*F.s,z*F.s])),h:[w*F.s/2,h*F.s/2,d*F.s/2],R:r?mul(F.R,rot(...r)):F.R,m,id:BX.length,bone:cur,s:F.s,...(x2||{})})}
/** A bone whose joint is the current frame's origin (or p in it). */
function P(name,fn,p=[0,0,0]){if(BONES.some(b=>b.name==name))throw Error('twice '+name);const o=cur;BONES.push({name,parent:o,pivot:add(F.t,ap(F.R,p.map(v=>v*F.s)))});cur=name;fn();cur=o}
// a round part: two crossed boxes (three when it is big and in sight)
function C(ax,x,y,z,r,l,m,n=2){G([x,y,z],ax=='x'?[0,0,90]:ax=='z'?[90,0,0]:[0,0,0],()=>{if(n==3){B(0,0,0,2*r*.98,l,2*r*.42,m);B(0,0,0,2*r*.76,l-.12,2*r*.76,m);B(0,0,0,2*r*.42,l-.24,2*r*.98,m)}else{B(0,0,0,1.92*r,l,1.2*r,m);B(0,0,0,1.2*r,l-.16,1.92*r,m)}})}
function bar(a,b,w,m){const d=[0,1,2].map(i=>b[i]-a[i]),L=Math.hypot(...d)||1;const yaw=Math.atan2(d[0],d[2])*57.2958,pit=-Math.asin(d[1]/L)*57.2958;B(...a.map((v,i)=>(v+b[i])/2),w,w,L+w*.5,m,[pit,yaw,0])}
function cable(Q,w,m,n=4){const q=t=>{const u=1-t;return Q[0].map((_,i)=>u*u*Q[0][i]+2*u*t*Q[1][i]+t*t*Q[2][i])};for(let i=0;i<n;i++)bar(q(i/n),q((i+1)/n),w,m)}
function rnd(s){let k=s;return()=>H(k++,s,3)}
const PAL={ink:[30,26,34],wine:[104,62,80],steel:[96,96,108],ind:[66,66,106],indL:[90,90,134],indD:[40,40,68],pur:[96,62,110],purL:[124,84,138],blk:[36,34,46],cab:[22,21,30],bone:[122,120,134],
 uB:[36,82,122],uM:[142,34,98],uD:[96,20,66],uT:[206,154,118],uR:[255,60,50],
 gY:[255,206,72],gO:[255,150,46],gW:[255,238,180]},GL={gY:1,gO:1,gW:1,uR:1};
function head(i,a,b,f,g){
 B(0,5,0,10,9,10,a);B(0,9.7,-.6,11,1.8,11.4,b);B(0,11,0,3,1.8,11.6,a);
 for(const s of[-1,1]){B(s*5.5,5,.6,1.9,4.6,4.6,b,null,{ear:1});B(s*4.3,2.7,-3.7,2,6.4,4.6,a);B(s*2,6.9,-5.8,3.2,1,1.2,b,[0,0,s*14])}
 B(0,3.6,-5,7,6.6,1.3,f,null,{face:1});B(0,3.9,-5.9,1.3,2.6,.9,f);B(0,-.4,-2.6,7.4,2.2,6.6,f);B(0,-2.2,.4,5.4,3.4,5.4,'ink');
 const eyes=()=>{for(const s of[-1,1])B(s*1.95,5.6,-5.75,2.7,1.15,.8,g,[0,0,s*14])};i===null?eyes():P('e'+i,eyes,[0,5.6,-5.4]);
}
function claw(n,a,b,k,L,g){B(0,-2,0,6.5,6,7,a);B(0,1.6,0,7.6,2,8,b);if(g){B(0,-1.6,-3.8,1,5.4,.8,g,[0,0,28]);B(1.4,.4,-3.8,2.4,.9,.8,g,[0,0,20])}
 for(const odd of[0,1])P(n+(odd?'_fb':'_fa'),()=>{for(let i=odd;i<k;i+=2){const x=(i-(k-1)/2)*2.7;G([x,odd?0:0,odd?-1.6:.6],[odd?14:-6,0,(i-(k-1)/2)*7],()=>{B(0,-L*.28,0,2,L*.56,2.2,'bone');G([0,-L*.56,0],[-20,0,-(i-(k-1)/2)*9],()=>{B(0,-L*.2,0,1.5,L*.42,1.7,'bone');B(0,-L*.46,0,.9,L*.22,1,'steel')})})}},[0,-4.6,0])}
const SK=['ind','pur','ind','purL'];
const HEADS=[[0,85.5,-7.5,1.02,0,10,0],[-11.5,89,-6.6,.8,14,6,-6],[11,92.5,-5,.72,-12,4,8],[-22.5,92,-3,.88,34,4,-10],[-6,97,-4.6,.82,10,2,4],[5.6,99.4,-3,.78,-16,-2,-6],[-15.5,101,-1,.9,24,0,-8],[-29,82,-2,.76,52,12,-14],[-4,108,1,.95,4,-6,4],[15.6,101,2,.82,-34,-4,12],[-13,111.5,4,.7,28,-8,-12],[8.4,112,5,.8,-24,-10,8],[17,109,8,.72,-60,0,14],[-23,103,7,.74,78,0,-12],[2,104,13,.9,176,0,6],[-12,98,14,.88,190,4,-8],[12,95,14,.84,160,6,8]];
const HR=[1,3,6,7,13,15],HL=[2,9,12,16],HT=[4,5,8,10,11,14];
const putHeads=l=>l.forEach(i=>{const[x,y,z,s,ry,rx,rz]=HEADS[i];G([x,y,z],[rx,ry,rz],()=>P(i?'h'+i:'head',()=>head(i,SK[i%4],i%4==1?'purL':'indL','bone','gY')),s)});
function spikes(s,n,x,y,z,w,h,d){const r=rnd(s);for(let i=0;i<n;i++){const p=[x+(r()-.5)*w,y+(r()-.5)*h,z+(r()-.5)*d],v=[(p[0]-x)/w*16,5+r()*9,4+r()*5];bar(p,p.map((q,j)=>q+v[j]),.9+r()*.9,r()>.5?'steel':'blk')}}
// ragged glowing wound: short slanted bars of light in a dark pit
function crack(pts,z,w=1){for(let i=0;i<pts.length-1;i++){const a=pts[i],b=pts[i+1],L=Math.hypot(b[0]-a[0],b[1]-a[1]),an=Math.atan2(b[1]-a[1],b[0]-a[0])*57.2958;B((a[0]+b[0])/2,(a[1]+b[1])/2,z,L+w*1.6,w*2.4,.5,'cab',[0,0,an]);B((a[0]+b[0])/2,(a[1]+b[1])/2,z-.2,L+w*.3,w,.6,i%2?'gO':'gY',[0,0,an])}}

const A='ind',L='indL',D='indD',U='pur';
P('root',()=>{
P('hips',()=>{
 B(0,52,0,15,7,10,'blk');for(const s of[-1,1]){G([s*7.4,55,-4.4],[0,0,s*30],()=>{B(0,0,0,5,16,4,A);B(0,.5,-2.2,2.4,13,.8,L)});B(s*10,53,1,4,9,10,D)}B(0,48.6,-5,5.4,7,3.6,D);B(0,51,-6.6,3,3,1,U);
 // ---- legs
 for(const s of[-1,1])G([s*10,0,0],[0,s*-7,0],()=>{const n=s<0?'r_':'l_';
  P(n+'leg',()=>{C('x',0,49,0,4,8,'cab');B(0,35.6,0,8,8,8,'cab');
   if(s<0){B(0,42,0,12.4,18,12,A);P('a3_thigh',()=>{B(-1.6,42.4,-6.8,8,14.6,1.8,U);C('z',-1.4,41,-7.9,1.6,1.2,'gY')});B(5.2,42,-6.4,1.6,13,1.2,D);for(let i=0;i<3;i++)B(6.8,45-i*3,-4,1.4,1.4,3,'bone');B(-6.6,42,1,1.4,12,8,D);
    P('b3_thigh',()=>{B(-1.6,42.4,-6.1,7.4,13.4,.6,'cab');for(let i=0;i<4;i++)B(-1.6+(i%2?.9:-.7),46.6-i*3,-6.5,3.6-i*.4,.9,.6,i%2?'gO':'gY',[0,0,i%2?16:-12]);cable([[-4.6,47,-6.4],[-7,40,-9.6],[-2,33,-7.6]],.8,'cab',4);B(-5.6,36.6,-7.4,3,4,1,U,[-26,0,24])})}
   else{B(0,42,0,11.6,19,11.6,U);B(2.6,43,-6.4,5.6,16,1.8,'purL');B(-3,40,-6.4,4.4,13,1.4,U);C('z',2,48.4,-7.6,1.4,1.2,'gY');for(let i=0;i<4;i++)G([0,38.4+i*1.6,0],[0,0,(i%2?1:-1)*(5+i)],()=>{B(0,0,-6.9,14,1,1.2,'cab');B(0,0,6.4,14,1,1.2,'cab');B(6.7,0,0,1.2,1,14,'cab');B(-6.7,0,0,1.2,1,14,'cab')});cable([[5,39,-7.4],[9,32,-9],[5,27,-7]],.9,'cab',4)}
   for(const x of[-3,3])bar([x,36,-3.4],[x*1.1,30,-3.6],1.4,'steel');
  },[0,50,0]);
  F_leg(n,s)});
 // ---- the waist: a stack of dark rings with cables down both sides
 P('torso',()=>{
  for(let i=0;i<5;i++){C('y',0,56+i*2.8,0,7.2+(i%2)*.8,2.2,i%2?'blk':'cab');B(0,56+i*2.8,-7,6-i*.4,2,1.6,i%2?'steel':'blk')}
  for(const s of[-1,1])P(s<0?'cab_r':'cab_l',()=>{for(let i=0;i<3;i++)cable([[s*(5+i*2),54,-5],[s*(10+i),61,-8+i*2],[s*(4+i*2),70,-6]],1,'cab',4)},[s*7,70,-5]);
  P('b2_guts',()=>{cable([[-4,69,-7],[-6,60,-11],[-3,51,-8]],.8,'cab',5);cable([[3,69,-7],[6,58,-12],[4,47,-9]],.7,'cab',5);B(4,46.4,-9,1,1.6,1,'gO');B(-3,50.4,-8,1,1.4,1,'gY')},[0,70,-6]);
  P('chest',CHEST,[0,69,0]);
 },[0,56,0]);
},[0,52,0]);
});
function F_leg(n,s){const top=BONES.length;const o=cur;cur=n+'leg';
 P(n+'shin',()=>{C('y',0,29.4,0,4.2,7,'cab');C('x',0,29.4,0,3.2,9.4,'steel');for(const x of[-3,3])bar([x,29,-3.6],[x*.9,24,-3.4],1.2,'steel');
  B(0,17,0,12,15,12,A);B(0,24.4,0,13.4,2.2,13.4,s<0?U:L);B(0,17,-6.6,6.4,11,1.4,L);B(s*6.6,16,0,1.4,10,7,D);B(0,11,-6.4,8,1.2,1.4,D);
  if(s<0)B(0,22,-6.9,11,2.8,1.8,'purL');else for(let i=0;i<3;i++)cable([[-7,20-i*2.4,-5],[0,17-i*3,-9.4],[7,21-i*2,-5]],1,'cab',4);
  if(s>0)P('b2_shin',()=>{crack([[-4,22],[-1.6,18.6],[-3,15.4],[.4,12]],-7.5,.8)});
  P(n+'foot',()=>{C('y',0,8.4,0,5,4,'cab');B(0,2.4,-2,12,4.8,17,A);B(0,5.2,-6,9,2,7,U);for(const t of[-1,1])B(t*4,1.4,-11,3.4,2.8,4,'bone');B(0,2,7.6,7,3.6,5,D)},[0,8.4,0]);
 },[0,29.4,0]);cur=o}
function CHEST(){
 // hollow: roof, walls, back and floor round the furnace its Sentinels come out of
 B(0,82.4,0,27,4.2,15,A);for(const s of[-1,1])B(s*11.6,75,0,3.8,11,15,A);B(0,75,5.4,19.6,11,4.2,D);B(0,70.2,-.6,26,1.6,13.6,D);B(0,69.1,-1,18,4,13,D,[-8,0,0]);
 B(0,82.7,-8.2,19,3.8,2.6,L);B(0,80.5,-9.9,16,1,1,D);
 P('maw',()=>{B(0,75.6,3.1,18,9.6,.5,'gO',null,{forge:1});B(0,71.3,-2,18,.6,10,'gO',null,{forge:1});for(const s of[-1,1]){for(let i=0;i<3;i++)B(s*9.2,75.6,-5+i*3,1,9.4,1,'blk')}for(const x of[-6,0,6])B(x,75.6,2.6,1,9.6,.6,'cab')});
 P('jaw',()=>{B(0,75.3,-7.9,19,10,2,L,null,{mouth:1});B(0,75.6,-6.7,17,8.4,.6,'cab');
  for(let g=0;g<3;g++)P('grin'+g,()=>{for(let i=-4+g;i<=4;i+=3){const q=Math.abs(i)/4,h=5.6-q*q*4.2;B(i*1.7,79-h/2,-9.3,1.7,h,1.1,'gY',null,{tooth:1})}});
  P('b3_jaw',()=>{crack([[-9,72.4],[-6.4,75],[-7.6,77.6]],-9.1,.8);crack([[7,71.4],[5.4,73.2],[8.4,75.4]],-9.1,.7)})},[0,70.8,-6.4]);
 P('unit',UNIT,[0,75.4,0]);
 // the two chest lights; his left one is torn away at phase 2
 for(const s of[-1,1])P(s<0?'light_r':'a2_light',()=>G([s*10,82.4,-8.4],[0,0,s*-18],()=>{B(0,0,0,9,6,2,s<0?U:A);C('z',s*1,0,-1.2,1.7,1.2,'gY')}));
 for(const s of[-1,1])B(s*13.5,77,-3.3,2.4,12,9,D);
 P('b2_light',()=>{B(10,82.2,-7.7,8,5.6,.8,'cab',[0,0,-18]);crack([[7,84],[9.6,82],[8.8,79.6],[12.4,76]],-8,1);B(12.6,80.2,-9,3.6,2.4,1,A,[20,-30,-40]);cable([[9,82,-8],[13,76,-12],[11,70,-10]],.8,'cab',4)});
 P('b3_chest',()=>{crack([[-12,81],[-10.4,77.6],[-12.4,74]],-7.8,.9);crack([[-3,84.6],[-1,82.6],[-2.6,81]],-9.7,.7)});
 P('a3_back',()=>{B(0,78,8.4,20,16,4,'blk')});
 P('b3_back',()=>{B(0,78,8,19,15,2,'cab');for(let i=0;i<4;i++)B((i%2?2:-2),83-i*3.4,9.1,11-i,1.2,.8,i%2?'gO':'gY',[0,0,i%2?9:-11]);B(-8,80,10,4,9,1.4,'blk',[0,0,18]);B(8.6,75,10,4,7,1.4,'blk',[0,0,-24])});
 // shoulders
 G([-19,84,0],[0,0,14],()=>{B(0,0,0,13,11,14,U);B(0,5.8,0,11,1.6,12,'purL');B(0,-1,-7.4,8,6,1.4,A)});
 G([20,86,0],[0,0,-16],()=>{P('a2_shoulder',()=>{B(0,0,0,14,13,15,U);B(0,6.8,0,11,1.6,12,'purL');C('z',1,0,-7.8,3.8,1.4,A);C('z',1,0,-8.5,1.9,1.2,'gY')});
  P('b2_shoulder',()=>{B(-2,-1.4,0,10,10,14.6,U);B(3,-3.4,0,7,6,14,'cab');B(4,.6,0,1.6,7,11,'steel',[0,0,-14]);B(5.6,-3,-4,2.4,8,5,U,[0,0,-30]);B(5,-3,4,2.4,7,5,U,[0,0,-38]);for(let i=0;i<3;i++)B(3.4,.2,-4+i*4,3,1,1.6,i%2?'gO':'gY',[0,i*30,10]);B(-1,.6,-7.6,5,4.4,.9,'cab');B(-1,.6,-7.9,2.2,2,.9,'gO',[0,0,30]);for(let i=0;i<3;i++)bar([2+i,1,-3+i*3],[6+i*2,7+i*1.6,-5+i*5],.9,'steel')});B(-6,0,0,2,9,12,D)});
 // the heap of heads, in three clumps that lag behind the body
 B(-7,92,5,30,16,14,'blk');
 P('neck',()=>putHeads([0]),[0,85.5,-4]);
 const wires=(l)=>{for(const i of l){const a=H(i,1,2)*46-25,b=a+(H(i,2,2)-.5)*22,y=88+H(i,3,2)*18;cable([[a,y,-3],[(a+b)/2,y-10-H(i,4,2)*7,-9.5],[b,y-3,-3]],.85,'cab',4)}};
 P('heap_r',()=>{putHeads(HR);wires([1,4,7,10])},[-14,88,4]);
 P('heap_l',()=>{putHeads(HL);wires([2,5]);spikes(11,8,12,99,8,20,20,10)},[12,90,4]);
 P('heap_t',()=>{B(2,103,8,20,12,10,'cab');putHeads(HT);wires([0,3,6,9]);spikes(5,12,-3,103,8,36,20,12)},[0,96,5]);
 // his right side: two long claw arms and a small one
 G([-25,79,-1],[8,8,-9],()=>P('r_arm',()=>{B(0,-4,0,13,11,13,A);B(0,-8,0,14,2,14,D);for(let i=0;i<3;i++)cable([[-7,-5-i*2,-5],[0,-8-i*2,-9],[7,-4-i*2,-5]],1,'cab',4);C('y',0,-12,0,4.4,6,'cab');
  [[-5,-2,14,-7,1],[5,-3.4,-8,6,1.12]].forEach(([x,z,ry,rz,len],q)=>G([x,-12,z],[0,ry,rz],()=>P('c'+(q+1),()=>{B(0,-10*len,0,7.6,18*len,8,A);B(0,-1,0,8.6,2,9,L);B(1.4,-10*len,-4.4,3.4,15*len,1.2,L);for(let i=0;i<7;i++)B(-2.4,-5-i*2*len,-4.4,2,.9,.9,'gY');B(0,-19.6*len,0,5.4,3,5.4,'cab');G([0,-23*len,0],[6,0,0],()=>P('c'+(q+1)+'_hand',()=>claw('c'+(q+1),A,D,4,13,'gY'),[0,2.6,0]))})))}));
 G([-33,76,3],[0,30,-16],()=>{B(0,-3,0,5,5,5,D);P('b3_stub',()=>{bar([0,-4,0],[.6,-9,0],2.6,'blk');B(.6,-9.4,0,1.6,1.4,1.6,'gO');cable([[0,-6,0],[3,-11,-1],[2,-16,0]],.8,'cab',3);cable([[0,-6,0],[-3,-10,1],[-3,-14,1]],.8,'cab',3)});
  P('a3_arm',()=>{bar([0,-4,0],[0,-20,0],2.6,'blk');B(0,-10,0,4.4,7,4.4,A);G([0,-20,0],[],()=>P('c3_fore',()=>{bar([0,0,0],[2,-12,-2],2.2,'steel');B(1,-6,-1,3.8,8,3.8,D);G([2,-13,-2],[],()=>P('c3_hand',()=>claw('c3',D,A,3,9)),.7)}))})});
 // his left arm: torn open, the hand splayed
 G([27.5,82,0],[-16,-10,13],()=>P('l_arm',()=>{C('x',0,-2,0,4,7,'cab');B(0,-10,0,8.6,14,9,A);B(1,-10,-4.9,4.6,11,1.4,L);C('y',0,-18.6,0,3.4,5,'cab');G([0,-20,0],[38,0,-6],()=>P('l_fore',()=>{B(0,-6,0,8,11,8.6,A);B(0,-10.6,0,9.4,2.4,10,'purL');C('y',0,-13.4,0,3,4,'cab');
   P('l_wires',()=>{for(let i=0;i<4;i++)cable([[-3+i*2,-13,2],[-4+i*3,-22,6],[-3+i*2.4,-26-i*2,1+i]],.8,'cab',4)},[0,-13,2]);
   P('b3_fore',()=>{G([0,0,-4.2],[],()=>crack([[-2,-2],[.6,-4.4],[-1,-7],[2,-9]],-.3,.8))});
   G([0,-15,0],[-10,0,16],()=>P('l_hand',()=>{B(0,-1.6,0,8,4,6,D);for(const q of[0,1])P(q?'l_fb':'l_fa',()=>{for(let i=q;i<4;i+=2)G([-3.2+i*2.3,-2.8,0],[-8,0,-28+i*17],()=>{B(0,-4,0,2.4,7.4,2.6,A);B(0,-9.6,0,1.8,5.6,2,D)})},[0,-2.8,0])},[0,1,0]))}))}));
 P('l_drape',()=>{for(let i=0;i<4;i++)cable([[18+i*2,78,-6],[24+i*2,66-i*3,-9],[27+i,70,-5]],.9,'cab',4)},[20,79,-5]);
}
/** The half-built Sentinel that drags itself out of the open chest, head first (behind the closed jaw otherwise). */
function UNIT(){G([0,74.6,-1],[],()=>{B(0,0,2,14,6.6,9,'uB');B(0,3.5,2,10,.8,8,'uM');B(0,.6,-2.8,3,2.6,.6,'gO');G([0,1,-6.4],[-8,0,0],()=>{B(0,.4,0,8.6,8.4,8.4,'uM');B(0,2.2,-.4,9.4,1.6,9.2,'uD');B(0,-.4,-4.3,6.6,5.4,.6,'uT');for(const q of[-1,1])B(q*1.8,.6,-4.6,2,1,.5,'uR');B(0,-2.4,-4.5,2,.8,.5,'cab')});
 for(const s of[-1,1])P(s<0?'unit_r':'unit_l',()=>{B(s*8.2,.2,0,4.2,5,6,'uB');B(s*8.2,-.4,-6,3.6,3.8,7,'uM');B(s*8.2,-.4,-11,4.2,4.4,4.4,'uB')},[s*8.2,0,1])})}

// ---- pixel shading, as in the preview
function paint(b,l,ax,sg){let p=PAL[b.m];const o=[0,1,2].filter(i=>i!=ax),u=l[o[0]],v=l[o[1]],hu=b.h[o[0]],hv=b.h[o[1]];
 if(b.forge){const n=H(Math.floor(u/1.5),Math.floor(v/1.5),b.id),e=cl(1-Math.hypot(u/hu,v/hv));return[PAL.gO,PAL.gY,PAL.gW][n+e>1.25?2:n+e>.75?1:0].map(c=>c*(.72+.28*e))}
 if(b.tooth){const x=l[0]/b.h[0],y=l[1]/b.h[1];return x>.2?[226,142,40]:y>.55?PAL.gW:p}
 if(b.mouth&&ax==2&&sg<0){const x=l[0],y=l[1]+75.3,q=Math.max(0,(Math.abs(x)-.9)/6.8);if(y<80&&y>72.6+q*q*4.2&&Math.abs(x)<8.6)p=PAL.cab}
 if(GL[b.m]){const e=Math.min(hu-Math.abs(u),hv-Math.abs(v))/Math.max(.6,Math.min(hu,hv));return p.map((c,i)=>c+(PAL.gW[i]-c)*cl(e-.1)*.75)}
 if(b.face&&ax==2&&sg<0){const x=Math.abs(l[0])/b.s,y=l[1]/b.s;if(x>.5&&x<3.4&&y>1.2&&y<2.9)p=PAL.cab;else if(y>-2.8&&y<-1.9&&x<2.1)p=PAL.ink}
 if(b.ear&&ax==0){const r=Math.hypot(l[1],l[2])/b.s;if(r<1.6)p=PAL.ink}
 const U=Math.floor(u+hu),V=Math.floor(v+hv),nU=Math.ceil(hu*2),nV=Math.ceil(hv*2),q=b.id*7+ax*3+sg;let k=(H(U,V,q)-.5)*.15;const big=hu>2.2&&hv>2.2;
 if(b.m!='cab'){const top=o[1]==1?V==nV-1:V==0,bot=o[1]==1?V==0:V==nV-1;if(Math.min(hu,hv)>.9){if(top||U==0)k+=.2;if(bot||U==nU-1)k-=.2}
 if(big&&b.m!='ink'){const L=2+Math.floor(H(q,1,1)*(nV-4)),W=2+Math.floor(H(q,2,1)*(nU-4));if(V==L&&U>0&&U<nU-1)k-=.34;if(V==L-1&&U>0&&U<nU-1)k+=.1;if(nU>8&&U==W&&V>L)k-=.3;if((U==1||U==nU-2)&&(V==1||V==nV-2))k+=.3;if(H(U>>1,V,q+5)>.95)k+=.24;if(H(U,V>>1,q+9)>.95)k-=.26}if(b.m=='ink'||b.m=='blk'){if(V%3==0&&hu>1.5)k+=.35}}
 return p.map(c=>c*(1+k))}
function box(b,O,D){let t0=-1e9,t1=1e9,ax=-1;const e=b.c.map((v,i)=>O[i]-v),R=b.R;const o=[0,1,2].map(j=>R[j]*e[0]+R[3+j]*e[1]+R[6+j]*e[2]),d=[0,1,2].map(j=>R[j]*D[0]+R[3+j]*D[1]+R[6+j]*D[2]);for(let j=0;j<3;j++){const iv=1/(d[j]||1e-9);let p=(-b.h[j]-o[j])*iv,q=(b.h[j]-o[j])*iv;if(p>q){const z=p;p=q;q=z}if(p>t0){t0=p;ax=j}if(q<t1)t1=q}if(t0>t1||t1<0)return null;return{t:t0,ax,sg:d[ax]<0?1:-1,o,d}}
module.exports={BX,BONES,HEADS,PAL,GL,H,cl,mul,ap,add,rot,paint,box};
if(require.main===module){const by={};BX.forEach(b=>by[b.bone]=(by[b.bone]||0)+1);console.log(BX.length,'boxes',BONES.length,'bones');console.log(by)}
