// The dome folded away behind the neck on H: where each of its four pieces is at fold f (0 shut .. 1 packed). The game's DomeFold.java is this, number for number.
// node fold.js out.png f,f,.. yaw [width]     Units and axes as in model.js.
const Q=require('./suitup_parts.js'),{M,mA,T,rot,about,pt}=Q,sm=x=>{x=Math.max(0,Math.min(1,x));return x*x*(3-2*x)},b=(f,a,z)=>sm((f-a)/(z-a));
// the low head's top is nearly flat and further out than its face: the face is lifted over it
const FL=M.HEAD=='low'?[2.9,1.9]:[0,0];
const C=[0,47.4,-2],H=[0,44.6,3.4],r=M.rot,ab=(p,m,o)=>Q.about(p,m,o),sc=(p,s)=>({R:[[s,0,0],[0,s,0],[0,0,s]],t:p.map(v=>v*(1-s))});
function parts(f){const open=b(f,.05,.15),face=b(f,.1,.42),side=b(f,.24,.54),tip=b(f,.42,.82),small=b(f,.56,.92),rise=sm(face*2.6);
 // the back shell tips over the nape, everything else rides in or on it and shrinks with it
 const pack=mA(T([0,2.6*small,1.6*small]),ab(H,r(104*tip,0,0)),sc(H,1-.4*small));
 return{helmB:pack,face:mA(pack,T([0,FL[0]*rise,-.7*open*(1-face)-FL[1]*rise*(1-face)]),ab(C,r(112*face+40*tip,0,0)),sc(C,1+.07*open-.05*tip)),cheek_r:mA(pack,ab(C,r(0,-88*side,0)),sc(C,1-.09*side+.05*open*(1-side))),cheek_l:mA(pack,ab(C,r(0,88*side,0)),sc(C,1-.09*side+.05*open*(1-side)))}}
module.exports={parts,C,H};
if(require.main===module){const {R,PW,PF,LIMB,PS,LIFT,PZ,place,cut}=Q,[,,out,fs_,yaw,w=300]=process.argv,W=+w,F=fs_.split(',').map(Number),s=R.image(W*F.length,W);const body=R.suit().filter(f=>f.b.bone!='head'),ring=['torso_r','torso_l','back'].flatMap(n=>cut(n,[]).filter(f=>f.b.bone=='head'));
 F.forEach((f,i)=>{const im=R.image(W,W),p=parts(f),L=[...body,...ring,...place(PF.head,T([0,LIFT,PZ]))];for(const n in p)L.push(...place(PW[n],p[n]));R.raster(im,R.camera({yaw:+yaw,pitch:10,at:[0,47,1],scale:W/40,dist:150}),L);R.blit(s,im,i*W,0)});R.save(out,s)}
