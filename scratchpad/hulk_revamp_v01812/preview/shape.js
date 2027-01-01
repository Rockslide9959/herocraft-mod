// every box: bone, name, what it is, middle, size, turn (degrees), extras
module.exports=({one,two})=>{
// ragged cloth: see-through teeth at the bottom (or the top)
const ragged=(lo,deep,seed,hole)=>({ax,sg,u,v,hv,hu,w,mx,hash,b})=>{if(ax==1)return sg<0?0:(b.openTop?0:1);const c=mx+(ax==0?40:0)+(sg>0?90:0),sd=seed+(b.sx<0?50:0);
 const tooth=hash(c>>2,sd,3)*.62+hash(c>>1,sd,5)*.25+hash(c,sd,9)*.13;if(v+hv<lo+tooth*deep)return 0;
 if(hole&&b.sx<0){const q=hole({ax,sg,u,v,w,mx,hash});if(q!==undefined)return q}return 1};
const PD=[23,12,44],PE=[50,32,86];
// the rip over his left knee
const rip=(cx,cy,rx,ry)=>({ax,sg,w,hash})=>{if(ax!=2||sg>0)return;const a=Math.atan2(w[1]-cy,w[0]-cx),q=Math.hypot((w[0]-cx)/rx,(w[1]-cy)/ry)+(hash(Math.floor((a+4)*3.2),2,7)-.5)*.42;if(q<.86)return 0;if(q<1.06)return PD};
// ================= legs
two('leg','hip','cloth',[7,29.4,.5],[11.6,9,12.6],[0,0,1],{rd:3});
two('leg','thigh','cloth',[8.1,25.2,.1],[12.2,11.2,12.6],[0,0,5],{rd:2});
two('leg','thigh_front','cloth',[8.35,27.2,-5.2],[9,8.4,4.6],[-3,-6,5],{rd:2.2,tone:.5});
two('leg','hip_back','cloth',[6.8,28.6,3.2],[10.6,9.4,7.6],[6,0,3],{rd:2.8,tone:.1});
two('leg','thigh_outer','cloth',[12.5,26.3,.6],[4.6,10.6,9.4],[0,0,4],{tone:.1});
two('leg','thigh_back','cloth',[8,25.6,5.1],[9.2,8.6,4.2],[12,0,5],{rd:2});
two('leg','knee','cloth',[9.1,20.3,.5],[10.8,8.8,8.8],[0,0,3],{rd:2.8});
two('shin','trouser_knee','cloth',[9.3,18.2,-.9],[11.8,9.4,11],[0,0,2],{rd:.3,tone:.2,cut:ragged(0,4.4,11,rip(-10.4,18,3.2,2.7))});
two('shin','trouser_hem','cloth',[9.8,16.6,-.1],[13,5.2,13.6],[0,0,3],{rd:1,tone:-.35,openTop:1,cut:(q)=>{if(q.ax!=1&&q.v>q.hv-1.6+q.hash(q.mx>>1,q.ax,q.sg+8)*1.4)return 0;return ragged(0,4.4,23,rip(-10.4,18,3.3,2.8))(q)}});
two('shin','kneecap','flesh',[10.1,17.8,-4.1],[7,6.4,3.4],[0,0,0],{rd:1.8,tone:-.9,noself:1});
two('shin','calf','flesh',[8.9,10.9,.3],[7.6,11.6,7.6],[2,0,1],{rd:2});
two('shin','calf_inner','flesh',[6.6,12,3],[4.6,8.4,5.8],[6,8,-3],{tone:.3});
two('shin','calf_outer','flesh',[10.7,12.5,2.8],[4.4,7.4,5.6],[6,-8,8],{tone:.3});
two('shin','shin_front','flesh',[9.2,10,-2.9],[4.8,10.6,2.8],[3,0,1],{tone:.4});
two('shin','ankle','flesh',[9.1,5.8,1.7],[7.2,7,6.6],[0,0,0],{rd:1.8});
two('foot','heel','flesh',[9.3,2.9,4.1],[7.6,5.6,6.8],[0,-4,0],{rd:1.8,tone:-.1});
two('foot','foot','flesh',[10.7,2.75,-2.6],[11,4.7,9.6],[0,-7,0],{rd:1.3});
two('foot','instep','flesh',[10.3,4.5,-1.3],[7.2,4,8.6],[-17,-7,0],{rd:1.5,tone:.3,fib:1});
{const X=[5.5,8.9,11.6,14.1,16.3],Z=[-8.5,-8.5,-7.9,-7,-5.9],S=[[4,3.5,5.2],[2.8,2.9,4.6],[2.7,2.7,4.4],[2.5,2.5,4.2],[2.3,2.3,4]];
 for(let i=0;i<5;i++)two('foot','toe_'+(i+1),'flesh',[X[i],S[i][1]/2+.02+i*.06,Z[i]],S[i],[0,-4-i*4,0],{rd:.8,nail:1,tone:.5,line:1})}
// ================= hips and belly
one('body','trouser_waist','cloth',[0,32.3,.7],[21,7.6,13],[0,0,0],{rd:2});
one('body','waistband','cloth',[0,35.2,.7],[21.8,3.4,13.7],[0,0,0],{rd:.6,tone:-.5,cut:({ax,sg,v,hv,mx,hash,hu,u})=>{if(ax==1)return sg>0?0:0;const c=mx+(ax==0?40:0)+(sg>0?90:0);return v>hv-.1-hash(c>>1,4,4)*1.25?0:1}});
one('body','crotch','cloth',[0,30,-.5],[7.4,7,9.6],[0,0,0],{rd:1.2,tone:-.4});
two('body','seat','cloth',[5.1,31,5.2],[9.8,8.8,6.4],[5,6,2],{rd:2.6,tone:.3});
one('body','waist','flesh',[0,38.6,.7],[19,9.6,11],[0,0,0],{rd:2.4,tone:-.7});
two('body','abs_low','flesh',[2.35,37.9,-4.9],[4.5,2.3,3],[0,-4,0],{rd:.8,line:1,tone:.1});
two('body','abs_mid','flesh',[2.4,40.05,-5.2],[4.6,2.15,3.1],[0,-7,0],{rd:.8,line:1,tone:.3});
two('body','abs_top','flesh',[2.5,42.2,-5.5],[4.7,2.15,3.2],[0,-10,0],{rd:.8,line:1,tone:.2});
two('body','side_low','flesh',[7.9,39.7,-2.2],[5.6,5.6,8],[0,-16,-4],{tone:-.1,fib:35});
two('body','rib_muscle_1','flesh',[7.1,40.2,-4.6],[4.8,2.2,3],[0,-22,24],{rd:.8,tone:.2});
two('body','rib_muscle_2','flesh',[7.6,42.6,-4.7],[5,2.3,3],[0,-22,24],{rd:.8,tone:.2});
// ================= chest and back
one('body','ribcage','flesh',[0,48.4,1],[23,12.6,13],[0,0,0],{rd:3,tone:-.9});
two('body','lat','flesh',[10.6,44.6,2.3],[6.4,13.2,10],[0,0,-9],{rd:2.4,fib:20});
two('body','chest','flesh',[6.3,48.2,-4.1],[12.3,9.6,9.2],[-7,-9,3],{rd:3.3,keep:1,tone:.4,fib:78,shade:({ax,sg,t,mw,u,v})=>ax==2&&sg<0?(t<-.78?-1.8:t<-.55?-.7:0)+(Math.hypot(u-3.4,v+2.6)<.75?-1.6:0):0});
two('body','collar','flesh',[6.4,52.7,-3.6],[11.6,5.2,8.4],[26,-7,-6],{rd:1.6,tone:.1,fib:70});
two('body','back_wing','flesh',[6.6,44.6,6.3],[11.6,10.4,5.2],[6,8,-7],{rd:3.8,tone:.3,fib:30});
two('body','shoulder_blade','flesh',[7.8,50.5,5.5],[9.6,7.4,5.4],[-12,7,-10],{rd:2.8,tone:.3});
two('body','back_trap','flesh',[2.6,51.3,5.9],[4.6,10,4.4],[-16,2,-5],{rd:1.4,tone:.1,fib:20});
two('body','lower_back','flesh',[2.5,39.3,5.6],[4.2,9.6,3.8],[3,3,-2],{rd:1.2,tone:-.1});
two('body','trap','flesh',[7.3,54.7,.6],[13,5,8],[-8,0,-18],{rd:.4,tone:-.1,fib:62});
two('body','trap_neck','flesh',[3.3,55.4,-1.2],[4.8,6.2,6.2],[-34,0,-26],{rd:1.6,tone:0,fib:25});
one('body','neck','flesh',[0,54.9,-2.9],[9,8.2,9.4],[-28,0,0],{rd:1.8,tone:-.7});
// ================= arms
two('arm','shoulder','flesh',[14.5,50.2,1],[8.2,10.4,9.8],[0,0,-22],{rd:3,inner:1,tone:.2,fib:12});
two('arm','shoulder_front','flesh',[14.3,49.9,-3.2],[7.2,9,4.6],[4,-6,-20],{rd:2.9,inner:1,tone:.3,fib:12});
two('arm','shoulder_back','flesh',[14.7,49.7,5],[7.2,8.6,4.6],[-4,6,-20],{rd:2.8,inner:1,tone:.1,fib:12});
two('arm','shoulder_side','flesh',[17.4,48,.9],[3.8,7.8,7.4],[0,0,-10],{rd:1.9,tone:.4});
two('arm','upper_arm','flesh',[16.7,43.2,1.5],[7.6,13,7.2],[2,0,8],{rd:2,tone:-.4});
two('arm','biceps','flesh',[17.2,43,-2],[6.2,8.8,5],[2,0,6],{rd:2.4,tone:.5,fib:5});
two('arm','triceps','flesh',[17.9,43.4,5],[6.4,9.6,5],[3,0,7],{rd:2.2,tone:.1,fib:8});
two('arm','arm_outer','flesh',[20.1,42.6,1.3],[3,7.6,5.2],[2,0,7],{rd:.7,tone:.1});
two('arm','elbow','flesh',[18.2,37.4,1.8],[7.6,6.8,6.8],[0,0,0],{rd:2.2,tone:-.3});
two('forearm','forearm','flesh',[19,33.4,.4],[8.8,10.8,9],[16,0,1],{rd:3.2,tone:.1});
two('forearm','forearm_outer','flesh',[21.8,33.9,-.5],[4.2,9.4,7.2],[16,0,2],{rd:2,tone:.3,fib:12});
two('forearm','forearm_inner','flesh',[15.6,35.1,.6],[4.2,7.4,7],[16,0,-7],{rd:1.9,fib:8});
two('forearm','forearm_front','flesh',[19.2,35.1,-3.9],[6.4,8.2,3.2],[16,0,2],{rd:2.4,tone:.4});
two('forearm','wrist','flesh',[18.9,28.4,-1.8],[7.2,6.4,7.4],[16,0,0],{rd:1.7});
two('hand','hand','flesh',[18.5,25.4,-2.9],[5.8,6,8.4],[8,0,0],{rd:1.4,tone:.1});
two('hand','thumb_base','flesh',[16.1,26,-5.6],[3.2,4.6,3.8],[14,0,-14],{rd:1,tone:.2});
two('hand','thumb','flesh',[15.1,23,-7],[2.5,4.2,2.7],[10,0,-8],{rd:.8,tone:.5});
for(let i=0;i<4;i++){const z=-6.1+i*2.05,y=[0,-.4,-.15,.3][i];
 two('hand','knuckle_'+(i+1),'flesh',[18.5,22+y,z],[5.2,3.2,2],[8+i*3,0,-12],{rd:.7,tone:.3,line:1});
 two('hand','finger_'+(i+1),'flesh',[15.5,22+y,z-.1],[2.3,4,1.9],[8+i*3,0,14],{rd:.6,tone:.1,line:1})}
// ================= head
one('head','skull','flesh',[0,58.9,-7.6],[7.5,7,7],[0,0,0],{rd:.9,face:'skull'});
one('head','jaw','flesh',[0,55.1,-7.3],[7,3.5,7.8],[0,0,0],{rd:1,face:'jaw'});
one('head','chin','flesh',[0,53.95,-10.9],[3.4,1.5,1.4],[0,0,0],{rd:.5,tone:.6,flat:1});
two('head','brow','flesh',[1.9,59.5,-11.05],[3.9,1.4,1.9],[0,-8,20],{rd:0,face:'brow'});
one('head','nose','flesh',[0,57.35,-11.4],[1.5,2.4,1.5],[-12,0,0],{rd:0,face:'nose'});
two('head','ear','flesh',[4,57.7,-6.4],[1,2.6,2],[0,14,0],{rd:.5,tone:.6});
one('head','hair','hair',[0,61.6,-7.3],[7.9,2.2,7],[0,0,0],{rd:.6});
one('head','hair_back','hair',[0,59.8,-4.1],[7.8,4.4,1.8],[0,0,0],{rd:.4,cut:({ax,v,hv,mx,hash})=>ax!=1&&v+hv<hash(mx>>1,1,6)*1.6?0:1});
two('head','sideburn','hair',[3.65,59.9,-6.8],[.7,3.6,4],[0,0,0],{rd:0,cut:({ax,v,hv,mx,hash})=>ax!=1&&v+hv<hash(mx>>1,3,6)*2.2?0:1});
one('head','fringe','hair',[0,61.55,-10.9],[7.6,2.2,1],[0,0,0],{rd:0,cut:({ax,u,v,hv,mx,hash})=>ax!=1&&v+hv<[.5,0,.5,1,.5,0,1,.5][Math.floor(Math.abs(u)*2)%8]+hash(mx,9,6)*.5?0:1});
// spikes: narrow boxes whose tops are cut to points
const spike=({ax,u,v,hu,hv})=>ax==1?0:(Math.abs(u)>hu*(1-(v+hv)/(2*hv))*1.15+.3?0:1);
const H=[[-2.9,-10],[-1,-10.5],[1.1,-10.4],[2.9,-9.9],[-3.1,-7.8],[-1.1,-8.2],[.9,-8],[3,-7.6],[-2.9,-5.4],[-.9,-5.7],[1.1,-5.5],[2.9,-5.1],[-1.9,-3.4],[.1,-3.3],[2,-3.5]];
H.forEach(([x,z],i)=>{const q=(a)=>{const h=Math.sin(i*91.7+a*37.3)*4375.85;return h-Math.floor(h)};one('head','spike_'+(i+1),'hair',[x,62.55+q(1)*.25,z*.86-1.2],[2.6,1.5+q(2)*.5,2.4],[(z+7)*3+(q(3)-.5)*16,(q(4)-.5)*50,-x*2+(q(5)-.5)*14],{rd:0,noao:1,cut:spike})});
};
