// every box of the classic Hulkbuster: bone, name, material, middle, size, turn (degrees), extras. Right side is +x, he faces -z, 1 unit = 1/16 block
// UP: everything from the hips upward stands this much higher than first drawn (longer legs); the fists are FIST times as big
const UP=5,FIST=1.18,W=[13,15.4,-.2],DZ=-2;
module.exports=(K)=>{
const low=/^(thigh|shin|foot)/,lift=(b,c,x=1)=>{if(low.test(b))return c;c=c.slice();if(b=='hand')c=c.map((v,i)=>W[i]+(v-W[i])*FIST);c[1]+=UP;return c},big=(b,s)=>b=='hand'?s.map(v=>v*FIST):s;
const one=(b,n,m,c,s,...q)=>K.one(b,n,m,lift(b,c),big(b,s),...q),two=(b,n,m,c,s,...q)=>K.two(b,n,m,lift(b,c),big(b,s),...q),ring=(b,n,m,c,o)=>K.ring(b,n,m,lift(b,c),o),drum=(b,n,m,c,...q)=>K.drum(b,n,m,lift(b,c),...q),drum2=(b,n,m,c,...q)=>K.drum2(b,n,m,lift(b,c),...q),tube=(b,n,m,c,...q)=>K.tube(b,n,m,lift(b,c),...q);
// ================= helmet: one closed dome, round about an upright axis, so turning the head never moves its outline. The face is part of its front
if(K.HEAD=='low'){K.lowDome('head');const y=v=>K.LB+(v-50.1)*K.LK-UP;one('head','dome_neck','dark',[0,37.4,DZ],[7.6,3.8,7.6],[0,0,0],{rd:1});
 one('head','brow_ridge','red',[0,y(58.1),DZ-4.55],[3.9,3.1,1],[46,0,0],{rd:.8,tone:.2});two('head','ear','red',[6.05,y(54.3),DZ],[.9,3.6,4],[0,0,0],{rd:.9,tone:.1});two('head','ear_hub','dark',[6.35,y(54.3),DZ],[.7,2.1,2.3],[0,0,0],{rd:.6})}
else{K.dome('head');
one('head','dome_neck','dark',[0,38.6,DZ],[7.6,6,7.6],[0,0,0],{rd:1});
one('head','chin','skull',[0,37.8,DZ-5.15],[2.9,1.5,1.9],[10,0,0],{rd:.35,tone:.1});}
// the V over the brow, its two thin lines running up and back over the dome
const LINE=K.LINE;
if(K.HEAD!='low')for(const s of [1,-1])for(let k=1;k<LINE.length;k++)K.onDome('head',(s>0?'right':'left')+'_crest_'+k,'crest',LINE[k-1],LINE[k],s,k);
// ================= chest: two broad plates, a red V point under them
one('chest','core','red',[0,34,0],[16.4,9.4,9.6],[0,0,0],{rd:1.6});
one('chest','hump','red',[0,38.4,3],[11.4,4.6,7.6],[0,0,0],{rd:1.4,tone:.3});
one('chest','gorget','red',[0,37.4,-5.6],[9.4,3.2,4],[-12,0,0],{rd:1,tone:-.4});
two('chest','collar','red',[5.4,38.4,-1.6],[5.4,4,8.4],[0,0,-24],{rd:1,tone:.2});
two('chest','pec','pec',[4.3,34.9,-5],[8.9,7,4.6],[6,-9,-4],{rd:1.7,lip:1});
two('chest','under_pec','band',[3.9,30.9,-4.6],[8.7,3.4,4],[16,-8,15],{rd:.5});
one('chest','v_point','vpoint',[0,29.9,-6.6],[4.7,4.7,1.5],[0,0,45],{rd:0});
two('chest','side','red',[7.7,32.4,.2],[3.2,7.6,8.4],[0,0,7],{rd:.3,tone:-.5});
two('chest','back','red',[4.3,34.8,4.6],[8.5,8.2,3.4],[-5,6,0],{rd:1.5});
// the way in: a back plate on its own bone with two round thrusters
one('backpack','back_plate','red',[0,33.4,6.7],[10.6,10,2.4],[0,0,0],{rd:1.3,tone:.2,seamx:1});
one('backpack','back_spine','band',[0,33,8],[2.4,8.4,1.1],[0,0,0],{rd:.4});
one('backpack','back_lower','ribs',[0,28.9,6.2],[7.4,2.8,2.2],[10,0,0],{rd:.5});
for(const s of [1,-1])drum('backpack',(s>0?'right':'left')+'_thruster','thruster',[s*4.4,34.6,7.4],[0,-.42,.91],{r:2.4,t0:-.6,t1:1.3,n:4,cap1:'jet',sx:s});
// ================= belly: yellow muscles, each one its own block
one('waist','belly','gold',[0,27,0],[10.2,7.8,7.4],[0,0,0],{rd:1.5,tone:-1});
[[28.9,3.9,2.3,-3.7],[26.7,3.7,2.1,-3.8],[24.7,3.3,1.9,-3.6]].forEach(([y,w,h,z],i)=>two('waist','abs_'+(i+1),'muscle',[w/2+.06+i*.07,y,z],[w,h,1.5],[0,-5,i?0:7],{rd:.7}));
two('waist','oblique_top','muscle',[4.6,28.6,-.9],[1.9,2.9,5.8],[0,-10,8],{rd:.8});
two('waist','oblique_mid','muscle',[4.55,26.3,-.9],[1.8,2.2,5.6],[0,-10,4],{rd:.7});
two('waist','oblique_low','muscle',[4.35,24.4,-.9],[1.7,2,5.4],[0,-10,0],{rd:.6});
[28.9,26.9,24.9].forEach((y,i)=>one('waist','spine_'+(i+1),'ribs',[0,y,3.7],[4.6-i*.3,1.6,1.5],[0,0,0],{rd:.3}));
two('waist','back_muscle','muscle',[3.3,26.8,3.2],[3,6.4,1.8],[0,8,4],{rd:.8,tone:-.6});
// ================= hips like trunks, round joints at the sides
one('hips','belt','red',[0,22.9,0],[11,2,8.2],[0,0,0],{rd:.8,tone:.3});
one('hips','trunks','red',[0,20.9,0],[9.6,4.2,7.8],[0,0,0],{rd:1});
one('hips','front_plate','trunk',[0,21.4,-4],[6.8,3.8,1.3],[0,0,0],{rd:.7});
one('hips','cod','trunk',[0,19,-3],[4.4,4,2.8],[-10,0,0],{rd:1,tone:-.5});
one('hips','crotch','ribs',[0,18.3,.2],[3.4,2.6,5],[0,0,0],{rd:.6});
two('hips','seat','red',[2.9,20.2,3],[5.2,5,3.2],[6,6,0],{rd:1.3,tone:-.2});
two('hips','hip_block','red',[6.5,23.1,-.4],[3.2,2.6,5.4],[0,0,-16],{rd:.8,tone:.4});
drum2('hips','hip_joint','joint',[7.5,21.6,-.6],[.9,.12,-.4],{r:2.7,t0:-1.2,t1:1.7,n:4,cap1:'hub'});
// ================= legs
two('thigh','hip_ball','dark',[5,26,0],[5.6,4.6,5.8],[0,0,0],{rd:1.2});
tube('thigh','thigh','red',[5.3,20.9,0],[7.6,9,7.8],2,{ln:2,rz:3});
two('thigh','thigh_front','red',[5.3,20.2,-3.7],[4.4,6.8,1.5],[3,0,3],{rd:1.1,tone:.5});
two('thigh','thigh_outer','red',[8.95,20.6,.1],[1.2,7.2,4.4],[0,0,3],{rd:.9,tone:.3});
two('thigh','thigh_back','red',[5.3,20.9,3.6],[4.4,7,1.5],[-3,0,3],{rd:1.1,tone:-.1});
two('thigh','strap','strap',[5.6,22.6,-.2],[9,1.7,9.2],[0,0,-15],{rd:0});
two('thigh','strap_up','strapv',[5.5,25.1,-4.42],[1.7,4.8,1],[0,0,-38],{rd:0});
two('thigh','strap_down','strapv',[3.2,20.4,-4.55],[1.6,4.2,.9],[2,0,12],{rd:0});
two('thigh','buckle','buckle',[3.6,23.1,-5],[2.5,2.5,1],[0,0,-15],{rd:.3});
two('thigh','knee_ball','dark',[5.8,15.3,.2],[5.2,4.6,5.5],[0,0,0],{rd:1.2});
two('shin','knee_housing','red',[5.9,14.6,-1.5],[6.7,5.6,4.6],[0,0,0],{rd:1.1,tone:-.2});
two('shin','knee_plate','knee',[5.9,16.6,-5.3],[6.3,6.2,2.5],[14,0,0],{rd:.9});
two('shin','knee_lower','kneelow',[5.9,11.7,-4.9],[5.6,5.3,2.2],[-20,0,0],{rd:.9});
two('shin','knee_core','kneecore',[5.9,16.6,-5.2],[2.6,5.9,2.06],[14,0,0],{rd:0});
two('shin','knee_lower_core','kneecore',[5.9,11.8,-4.75],[3.2,5.1,2.1],[-20,0,0],{rd:0});
two('shin','knee_out','kneeside',[9.1,15.7,-4],[1.1,5.8,3.8],[8,-24,0],{rd:.6});
two('shin','knee_in','kneeside',[2.7,15.7,-4],[1.1,5.8,3.8],[8,24,0],{rd:.6});
tube('shin','calf','red',[6.1,11,.3],[7.3,5.4,7.4],2,{ln:1});
tube('shin','calf_low','red',[6.15,7.1,.1],[6,3.4,6.2],1.7,{tone:-.2});
two('shin','calf_back','red',[6.1,11.2,3.7],[3.8,5,1.5],[5,0,0],{rd:1,tone:.2});
two('shin','shin_front','red',[6.1,7.4,-2.9],[3.6,5,1.8],[4,0,0],{rd:.7,tone:-.5});
two('shin','fin_base','gold',[9.45,9.6,.2],[1,9,2.8],[0,0,4],{rd:.4,tone:-1.2});
for(let k=0;k<6;k++)two('shin','fin_'+(k+1),'slat',[10.15-k*.11,13.3-k*1.5,.2],[1.6,.8,2.6-(k==5?.6:0)],[0,0,36],{rd:0});
tube('shin','boot_cuff','red',[6.2,4.7,.3],[7,1.7,7.2],1.9,{tone:.5});
two('foot','ankle','dark',[6.2,3.6,.5],[5.4,3,5.6],[0,0,0],{rd:.8});
two('foot','boot','red',[6.3,2.1,-.8],[7.4,3.4,9.2],[0,0,0],{rd:1});
two('foot','heel','red',[6.3,2.4,3.5],[6.1,4,2.4],[0,0,0],{rd:.8,tone:-.3});
[[4.7,-3.6,5.3],[3.8,-4.7,5.9],[2.9,-5.9,6.5]].forEach(([y,z,w],i)=>two('foot','boot_rib_'+(i+1),'bootrib',[6.3,y,z],[w,1.5,3],[-11,0,0],{rd:.3}));
two('foot','toe','red',[6.3,1.6,-7.4],[7.1,2.6,3.6],[0,0,0],{rd:.9,tone:.5});
two('foot','sole','dark',[6.3,.35,-2],[7.7,.7,13.6],[0,0,0],{rd:.9});
// ================= shoulder pods: big round shells tilted up, out and forward, a yellow disc on each
const PA=[.52,.66,-.54],PC=[13.7,38.9,0];
drum2('pod','pod_skirt','podskirt',PC,PA,{r:6.2,t0:-3.7,t1:-1.9,n:6,cap0:'podunder'});
drum2('pod','pod_shell','pod',PC,PA,{r:6.55,t0:-2,t1:1.5,n:6,cap1:'podtop'});
drum2('pod','pod_dome','podtop',PC,PA,{r:5.5,t0:1.4,t1:2.7,n:6,cap1:'podtop'});
drum2('pod','pod_lip','podlip',PC,PA,{r:4.25,t0:2.6,t1:3.5,n:6,cap1:'podlip'});
drum2('pod','pod_disc','disc',PC,PA,{r:3,t0:3,t1:3.9,n:4,cap1:'disc'});
drum2('pod','pod_light','lamp',PC,PA,{r:.85,t0:-1,t1:1,n:1,side:6.1,cap1:'lamp'});
// ================= arms
two('arm','shoulder_ball','dark',[12.4,37,0],[5.6,6,5.8],[0,0,0],{rd:1.2});
tube('arm','upper_arm','red',[12.6,32.2,0],[7,6.6,7.2],2,{ln:2});
two('arm','biceps','red',[12.5,32,-3.3],[3.9,4.8,1.5],[3,0,0],{rd:1,tone:.4});
two('arm','triceps','red',[12.6,32,3.3],[3.9,5,1.4],[-3,0,0],{rd:1,tone:-.2});
two('arm','arm_plate','red',[16,31.6,0],[1,5,4.2],[0,0,2],{rd:.9,tone:.3});
tube('arm','sleeve','sleeve',[12.7,28.2,.1],[6.6,2.3,6.7],1.9,{});
two('arm','elbow_ball','dark',[12.7,26.4,.2],[5.2,4.2,5.4],[0,0,0],{rd:1.1});
drum2('forearm','elbow_joint','joint',[14.6,26.5,.2],[1,0,0],{r:2.55,t0:0,t1:2.1,n:4,cap1:'hub'});
drum2('forearm','elbow_inner','joint',[10.9,26.5,.2],[-1,0,0],{r:2.1,t0:0,t1:1.2,n:4,cap1:'hub'});
tube('forearm','forearm_cuff','red',[13.2,24,0],[8.3,2.2,8.8],2,{tone:.7});
tube('forearm','forearm','red',[13.4,20.3,-.1],[9.3,6.2,9.9],2.5,{ln:1});
two('forearm','forearm_front','red',[13.4,20.4,-4.95],[4,4.8,1],[0,0,0],{rd:.8,tone:.5});
two('forearm','forearm_back','red',[13.4,20.4,4.75],[4,4.8,1],[0,0,0],{rd:.8});
tube('forearm','forearm_low','red',[13.2,16.8,-.2],[7.8,1.9,8.4],2,{tone:-.3});
tube('forearm','bracelet','red',[13,15.7,-.2],[6.2,1,6.7],1.7,{tone:.6});
two('forearm','vent_plate','vent',[18.1,20.5,-.1],[.9,7.4,6.6],[0,0,0],{rd:1});
for(let k=0;k<6;k++)two('forearm','vent_'+(k+1),'slat',[18.65,23.1-k*1.04,-.1],[.7,.55,k==0||k==5?3.5:5.2],[28,0,0],{rd:0});
two('hand','wrist','dark',[13,15.1,-.2],[4.8,2.6,5.2],[0,0,0],{rd:.8});
two('hand','palm','red',[13.3,12.8,-.2],[4.5,4.4,6.5],[0,0,0],{rd:.8,tone:-.3});
two('hand','hand_plate','red',[15.3,13.5,-.2],[1.5,3,5.9],[0,0,-4],{rd:.8,tone:.5});
for(let k=0;k<4;k++){const z=-2.75+k*1.7;two('hand','knuckle_'+(k+1),'finger',[13.6,10.7,z],[4.4,2.5,1.55],[0,0,6],{rd:.45,tone:.3});two('hand','finger_'+(k+1),'finger',[11.1,11.5,z],[2,3.3,1.3],[0,0,-6],{rd:.45});two('hand','fingertip_'+(k+1),'finger',[11.9,13.5,z],[1.9,1.5,1.15],[0,0,0],{rd:.35,tone:-.5})}
two('hand','thumb','red',[12.6,13.2,-4],[2.7,3.1,1.8],[8,0,22],{rd:.6,tone:.3});
two('hand','thumb_tip','red',[11.3,11.5,-4.2],[2.1,2.3,1.7],[0,0,-14],{rd:.5});
};
