// Bones, poses and the faces of the whole suit in a pose
const M=require('./model.js'),{K,BONES,PIECE,BONE}=M,{rot,pt,mA,turn,T,ID,about,addv,sub,ap}=K;
function bonesAt(pose={}){const o={};const get=n=>{if(o[n])return o[n];const [p,v]=BONES[n],q=pose[n]||{},l=turn(v,q.r||[0,0,0],q.p||[0,0,0]);return o[n]=p?mA(get(p),l):l};for(const n in BONES)get(n);return o}
// extra: piece -> move on top (in the rest pose's space) or null = not there
function suit(pose={},root=ID,extra={},x){const b=bonesAt(pose),out=[],D=require('./draw.js');for(const n in PIECE){if(extra[n]===null)continue;let a=mA(root,b[BONE[n]]);if(extra[n])a=mA(a,extra[n]);for(const f of D.move(PIECE[n],a,x))out.push(f)}return out}
const LR=(o,m)=>{const p={};for(const n in o)p[n]={r:o[n]};for(const n in m){p[n+'_r']={r:m[n][0]};p[n+'_l']={r:m[n][1]||[m[n][0][0],-m[n][0][1],-m[n][0][2]]}}return p};
const STAND=LR({torso:[-3,0,0],head:[3,0,0]},{arm:[[3,0,5]],fore:[[16,0,-5]],thigh:[[3,-5,4]],shin:[[-5,0,0]],foot:[[2,0,-4]],pauld:[[0,0,2]]});
// like the picture: one leg forward, arms hanging wide, a little bent over
const HERO=LR({hips:[0,4,0],torso:[-7,2,0],head:[7,-4,0]},{arm:[[4,0,9],[10,0,-10]],fore:[[18,0,-6],[24,0,8]],thigh:[[-9,-9,6],[15,8,-5]],shin:[[-12,0,0],[-12,0,0]],foot:[[18,0,-5],[-2,0,5]],pauld:[[0,0,4],[2,0,-4]]});
// put the lower sole on the floor
function ground(p){const b=bonesAt(p);let lo=1e9;for(const n in PIECE)if(/foot|sole|toe|heel/.test(n))for(const f of PIECE[n])for(const v of f.v)lo=Math.min(lo,pt(b[BONE[n]],v)[1]);return T([0,-lo,0])}
module.exports={M,K,bonesAt,suit,LR,STAND,HERO,ground};
