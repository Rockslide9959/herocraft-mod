// The reworked body of the V2, in two styles. HB2=A: hard sloping plates like the design. HB2=B: square stepped blocks like the suits that are in the game.
// Same piece names and bones as the round one (round/shape.js), so the films can be run on it.
module.exports=(K,BONES)=>{
const A=(process.env.HB2||'A')=='A',{S}=K,LINES=[],DROP=process.env.HB2T=='long'?0:3,LIFT=DROP/2,kw=(9.3-DROP)/9.3,Y=y=>28.7+(y-28.7)*kw,both=f=>{f(1,'_r');f(-1,'_l')},R1=v=>Math.round(v),R5=v=>Math.round(v*2)/2;
// ---- the same calls, squared off for B: every pair of rings becomes a straight block, no cut corners, no slant
const shell=(bone,who,mat,rows,o={},s=1)=>{if(A)return K.shell(bone,who,mat,rows,o,s);for(let i=0;i<rows.length-1;i++){const a=rows[i],b=rows[i+1];if(b[0]-a[0]<.45)continue;const m=j=>((a[j]||0)+(b[j]||0))/2,w=R1(Math.max(m(1),Math.max(a[1],b[1])-1)),d=R1(Math.max(m(2),Math.max(a[2],b[2])-1)),y0=i?R5(a[0]):a[0],y1=i<rows.length-2?R5(b[0]):b[0];K.shell(bone,typeof who=='function'?(k,n)=>who(i,n):who,typeof mat=='function'?(k,n)=>mat(i,n):mat,[[y0,w,d,0,m(4),m(5)],[y1,w,d,0,m(4),m(5)]],o,s)}};
const loft=(bone,piece,mat,rows,o={},s=1)=>{if(A||o.keep)return K.loft(bone,piece,mat,rows,o,s);const q={...o,r:o.r&&o.r.map(v=>Math.abs(v)>100?v:0)};for(let i=0;i<rows.length-1;i++){const a=rows[i],b=rows[i+1],m=j=>((a[j]||0)+(b[j]||0))/2;if(b[0]-a[0]<.02)continue;const w=R5(Math.max(a[1],b[1])*.5+m(1)*.5),d=R5(Math.max(a[2],b[2])*.5+m(2)*.5);K.loft(bone,piece,mat,[[a[0],w,d,0,m(4),m(5)],[b[0],w,d,0,m(4),m(5)]],q,s)}};
const box=(bone,piece,mat,d,o={},s=1)=>A||o.keep?K.box(bone,piece,mat,d,o,s):K.box(bone,piece,mat,d,{...o,c:0,r:undefined},s);
const bar=K.bar,panel=(bone,piece,mat,on,view,c,pts,t,b,s=1,o={})=>{if(A)return K.panel(bone,piece,mat,on,view,c,pts,t,b,s,o);const u=pts.map(p=>p[0]),v=pts.map(p=>p[1]),a=[R1(Math.min(...u)),R1(Math.min(...v)),R1(Math.max(...u)),R1(Math.max(...v))];return K.panel(bone,piece,mat,on,view,c,[[a[0],a[1]],[a[2],a[1]],[a[2],a[3]],[a[0],a[3]]],Math.max(.5,R5(t)),0,s,{...o,r:0})};
// a thin gold line: raised in A, painted in square pixels in B
const line=(bone,piece,on,view,pts,w,s=1,o={})=>{if(A)K.strip(bone,piece,'gold',on,view,pts,w,o.h||.3,s,o);if(!A&&s>0)LINES.push([on,view,pts,Math.max(1.05,w*1.3)])};
const mir=p=>p.map(([x,y])=>[-x,y]);
// ================= NECK RING
shell('torso',(i,k)=>/^B|R|L/.test(k)&&!/^F/.test(k)?'back':'collar','dark',[[49.2,13,11,1.4,0,-.4],[51.6,11.4,10.8,1.4,0,-.6]],{th:.9});
// ================= CHEST: a broad flat front that is cut in sharply below
const W1=23.6,chest=(i,k)=>/^(Fr|FR)$/.test(k)?'chest_r':/^(Fl|FL)$/.test(k)?'chest_l':k=='R'?'side_r':k=='L'?'side_l':'back';
K.shell('torso',chest,(i,k)=>A?'red':i==1?'red2':'red',A?[[37.4,12.6,10,1.1,0,.1,.2],[40.4,15.6,12,1.3,0,-.2,.5],[44.6,W1-.6,15,1.5,0,-.7,.9],[50.4,W1,15.2,1.5,0,-.7,.9],[52.5,18.6,12.2,1.5,0,-.3,.2]]:[[37.5,14,11,0,0,0,0],[40.5,14,11,0,0,0,0]],{split:1,th:1.1});
if(!A){K.shell('torso',chest,'red',[[40.5,18,13,0,0,-.5,0],[43.5,18,13,0,0,-.5,0]],{split:1,th:1.1});K.shell('torso',chest,'red',[[43.5,23,15,0,0,-.5,0],[51,23,15,0,0,-.5,0]],{split:1,th:1.1});K.shell('torso',chest,'red2',[[51,18,12,0,0,-.5,0],[53,18,12,0,0,-.5,0]],{split:1,th:1.1})}
// the reactor in its setting
const RY=44.6,RZ=A?-9.4:-8.2;loft('torso','reactor','gold',[[-.9,6.2,6.2,A?1.9:0],[.45,5.2,5.2,1.6]],{ax:'z',at:[0,RY,RZ],r:[0,180,0]});loft('torso','reactor','dark',[[.4,4.5,4.6,A?1.4:0],[.75,4.2,4.3,1.3]],{ax:'z',at:[0,RY,RZ],r:[0,180,0]});loft('torso','reactor','reactor',[[.7,4.1,4.1,0],[.95,3.9,3.9,0]],{ax:'z',at:[0,RY,RZ],r:[0,180,0]});
both((s,q)=>{const C='chest'+q,on=/^chest_r/;
 // layered breast plates with a dark gap between them
 panel('torso',C,'dark',on,'front',[7,48],[[-4.3,-3.2],[4.5,-3.2],[4.5,3],[-4.3,3]],.12,0,s);
 panel('torso',C,'red',on,'front',[7.1,48.35],[[-2.6,-2.5],[3.7,-2.5],[4,-1.9],[4,1.9],[-3.9,2.3],[-3.9,-.6]],1,.3,s);
 if(A)panel('torso',C,'red',on,'front',[6.4,51.45],[[-4.1,-.75],[3.9,-.75],[3,.75],[-4.1,.75]],.6,.2,s);
 panel('torso',C,'red2',on,'front',[A?6.4:6,42.4],A?[[-3.2,-1.7],[1.2,-1.7],[4.2,1.5],[-2.2,1.5]]:[[-3,-1],[3,-1],[3,1],[-3,1]],.7,.25,s);
 panel('torso',C,'red',on,'front',[3.9,38.85],[[-3,-1.05],[1.3,-1.05],[2.3,.95],[-3,.95]],.5,.2,s);
 // thin gold along the plate edges
 line('torso',C,on,'front',A?[[9.6,45.05],[3.9,45.05],[2.55,47.1],[2.55,50.2]]:[[11,45],[4,45],[3,46],[3,47],[2,48],[2,51]],.55,s,{h:.5});
 line('torso',C,on,'front',A?[[2.3,42.2],[2.6,40.3],[7.2,40.3]]:[[3,43],[4,41.9],[9,41.9]],.55,s,{h:.45});
 // lamps: under the collar, beside the reactor, and slanting on the flank
 box('torso',C,'gold',[3.6,1.5,.7],{at:[6.6,50.9,A?-8.95:-8.3],r:[10,-4,-7],c:.3},s);box('torso',C,'lamp',[2.7,.7,.4],{at:[6.6,50.95,A?-9.35:-8.65],r:[10,-4,-7]},s);
 box('torso',C,'lamp',[.6,1.8,.5],{at:[4.05,44.4,A?-9.55:-8.3],r:[0,-6,-14]},s);
 const FX=A?10.9:9.6;box('torso',C,'dark',[1.5,5.4,1.2],{at:[FX-.5,42.2,A?-6.7:-6.6],r:[12,-30,-34]},s);box('torso',C,'lamp',[.55,2.8,.5],{at:[FX-.45,42.3,A?-7.45:-7.3],r:[12,-30,-34]},s);
 bar('torso',C,'steel',[6.1,40.2,-7],[7.4,37.7,-4.7],.5,s);bar('torso',C,'steel',[7.6,41.1,-6.6],[8.2,38.2,-4],.45,s);
 // shoulder blocks as high as his eyes, air slot in front
 const tw=A?[[-4.4,5.9,13,.9],[1.4,5.9,12.2,.9],[4,4.7,8.6,.9]]:[[-4,6,13,0],[2,6,12,0],[4,5,8,0]],TR={at:[9.1,53.4,-.2],r:[0,0,-4]};loft('torso','tower'+q,'red',tw,TR,s);
 if(A)loft('torso','tower'+q,'red2',[[0,4.4,7.2,.5],[.7,3.8,6.2,.5]],{at:[9.35,57.3,-.2],r:[0,0,-4]},s);
 box('torso','tower'+q,'vent',[3.7,1.9,.5],{at:[9.1,55.4,A?-5.75:-6.3],r:[20,0,-4],c:.2},s);
 // shoulder joint: dark machinery in an open gap
 loft('torso','socket'+q,'dark',[[-1.4,7.4,7.4,1.2],[.9,6.4,6.4,1.2]],{ax:'x',at:[11.7,48.1,-.2]},s);loft('torso','socket'+q,'socket',[[.8,5,5,1.2],[1.4,4.6,4.6,1.1]],{ax:'x',at:[11.7,48.1,-.2]},s);
 for(const z of [-3.1,2.9])bar('torso','socket'+q,'steel',[10.4,44.2,z],[12.9,46.2,z*.8],.6,s)});
panel('torso','chest_r','red2',/^chest/,'front',[1.15,49.6],[[-.95,-1.9],[.55,-1.9],[.95,1.9],[-.95,1.9]],.45,.15,1);panel('torso','chest_l','red2',/^chest/,'front',[-1.15,49.6],[[-.55,-1.9],[.95,-1.9],[.95,1.9],[-.95,1.9]],.45,.15,1);
// ================= BACK
loft('torso','pack','red',[[40.4,9,2.6,.7],[43.4,12.4,3.6,.8],[49.6,12.8,3.8,.8],[52.6,9.4,2.6,.8]],{at:[0,0,7.9]});loft('torso','pack','dark',[[41.4,2.8,1,0],[51.4,3,1.2,0]],{at:[0,0,10]});for(let i=0;i<5;i++)box('torso','pack','steel',[2,.9,.6],{at:[0,42.8+i*1.9,10.6]});
both((s,q)=>{const J={at:[5.9,43,A?10:10.4],r:[-24,0,0]},on=new RegExp('^back$');
 panel('torso','back','red',on,'back',[7.6,48.2],[[-3.6,-3],[2.4,-3],[3.4,-1.6],[3.4,2.6],[-3.6,2.6]],.9,.3,s,{any:1});panel('torso','back','red2',on,'back',[6,41.6],[[-3,-1.6],[2,-1.6],[3.4,1.3],[-3,1.3]],.6,.2,s,{any:1});
 loft('torso','jet'+q,'dark',[[-3,4.6,4.6,1],[-1.2,5.3,5.3,1]],J,s);loft('torso','jet'+q,'red',[[-1.3,5.6,5.6,.9],[4.6,5.1,5.1,.9],[6.3,3.6,3.6,.8]],J,s);loft('torso','jet'+q,'flame',[[-3.15,3.1,3.1,.7],[-2.9,3.1,3.1,.7]],J,s);
 box('torso','pack','lamp',[.7,3,.5],{at:[3.9,49.8,9.85]},s);box('torso','tower'+q,'gold',[3.4,.6,.5],{at:[9,55.2,A?5:6],r:[-20,0,-4]},s);loft('torso','lid'+q,'red2',[[-2.4,4.6,1,.4],[2.2,4,1,.4]],{at:[6.3,47.6,A?11.3:12.9],r:[-24,0,0]},s);
 line('torso','back',on,'back',A?[[3.9,39.6],[9,43.9]]:[[3,39],[6,39],[8,42]],.55,s,{any:1})});
// (the waist is drawn at its real height; all that sits above it is moved down at the end of this file)
// ================= BELLY: three stepped bands, much narrower than the chest
[[34.9,38,10.8,9.2],[31.7,34.6,10,8.8],[28.7,31.4,9.6,8.5]].forEach(([a0,b0,w,d],i)=>{const a=Y(a0),b=Y(b0);shell('torso',(r,k)=>/^F/.test(k)?'belly'+(i+1):'waist',i%2?'red2':'red',[[a,w-1.1,d-.8,1.1],[b,w+.3,d+.2,1.2]].map(r=>[...r,0,.1]),{th:.8});panel('torso','belly'+(i+1),i%2?'red':'red2',new RegExp('^belly'+(i+1)),'front',[0,(a+b)/2+.1],[[-2.2,-1.05*kw],[2.2,-1.05*kw],[3.1,.95*kw],[-3.1,.95*kw]],.5,.2,1,{any:1})});
shell('torso','waist','dark',[[28.9,7.9,7,1],[Y(38.2),8.6,7.4,1]],{at:[0,0,.3],th:.5});
both((s,q)=>{bar('torso','waist','dark',[6.3,Y(38.6),1.9],[5.9,Y(33.8),2.2],1,s);bar('torso','waist','steel',[5.9,Y(34.6),2.2],[5.7,Y(30),2],.6,s);bar('torso','waist','steel',[6.2,Y(38.2),-1.3],[5.5,Y(30.4),-1.2],.5,s);line('torso','waist',/^belly/,'front',[[3.9,Y(37.8)],[3.2,Y(29.2)]],.45,s,{any:1,h:.3})});
for(let i=0;i<4;i++)box('torso','waist','dark',[3.4,1.5*kw,1.3],{at:[0,Y(37-i*2.2),4.9]});
// ================= HIPS
shell('hips',(i,k)=>/^F/.test(k)?'beltF':'beltB',(i)=>i?'red':'red2',[[25,8.6,8,1],[27,12.4,10,1.2],[29.8,12.8,10.4,1.2]],{th:1});
loft('hips','beltB','dark',[[24.2,3.6,6,.6],[27.2,4.8,6.8,.8]]);loft('hips','beltF','red',[[23.6,2.6,1.6,.3,0,-4.2],[26,4.4,2,.4,0,-4.7],[28.4,5.4,2,.4,0,-5]]);
both((s,q)=>{line('hips','beltF',/^beltF/,'front',A?[[3.2,29.4],[3.2,28],[2.1,25.7]]:[[3,30],[3,28],[6,28]],.5,s,{h:.35});line('hips','beltF',/^beltF/,'front',[[3.2,29.2],[6,29.2]],.5,s,{h:.35});
 panel('hips','hipcap'+q,'red',/^beltB/,'side',[.2,28.2],[[-2.6,-2.6],[2.6,-2.6],[3,1],[1.8,2.2],[-1.8,2.2],[-3,1]],1.3,.3,s,{any:1});panel('hips','hipcap'+q,'dark',/^beltB/,'side',[.2,28.2],[[-1.1,-1.1],[1.1,-1.1],[1.1,1.1],[-1.1,1.1]],1.6,.15,s,{any:1})});
// ================= LEGS
both((s,q)=>{const P=n=>n+q,X=6.3,T='thigh'+q,H='shin'+q,F='foot'+q,re=n=>new RegExp('^'+n+(n.includes('[')?'_r':'_r'));
 loft(T,P('thighC'),'dark',[[15.8,5.6,6.2,.9],[19,6.2,6.8,.9],[26.2,6.6,7.2,1],[28.2,4.8,5.2,1]],{at:[X,0,.1]},s);for(const z of [-2.6,2.6])bar(T,P('thighC'),'steel',[9.7,16.8,z],[9.6,20,z],.5,s);
 const tk=k=>/^F/.test(k)?'thighF':k=='R'?'thighO':'thighB';
 shell(T,(i,k)=>P(tk(k)),'red',[[21,9.2,9.8,1.1,0,-.1],[27.8,10.4,11,1.2,-.1,0]],{at:[X,0,0],th:1},s);shell(T,(i,k)=>P(tk(k)),'red2',[[18.4,8.2,8.8,1,0,-.1],[20.6,9,9.6,1.1,0,-.1]],{at:[X,0,0],th:1},s);
 panel(T,P('thighF'),'red',re('thighF'),'front',[6.1,24.5],[[-1.9,-2.9],[1.5,-2.9],[3.3,-.4],[3.3,2.7],[-3.1,2.7],[-3.1,-.6]],.9,.3,s);panel(T,P('thighO'),'red2',re('thighO'),'side',[0,24.4],[[-2.2,-2.8],[2.2,-2.8],[3.2,-.6],[3.2,2.4],[-3.2,2.4],[-3.2,-.6]],.9,.3,s);panel(T,P('thighB'),'red2',re('thighB'),'back',[X,24.4],[[-2.6,-2.6],[2.6,-2.6],[3.2,2.2],[-3.2,2.2]],.7,.25,s);
 line(T,P('thighF'),re('thighF'),'front',A?[[2.55,27.5],[2.55,23.8],[3.9,21.35]]:[[2,28],[2,21]],.5,s,{h:.4});
 shell(T,()=>P('thighC'),'steel',[[16.8,7.2,7.8,.9],[17.9,7.4,8,.9]],{at:[X+.1,0,0],th:.9},s);
 loft(T,P('thighC'),'dark',[[26.6,8.9,9.5,1],[27.6,8.8,9.4,1]],{at:[X,0,0]},s);loft(H,P('shinC'),'dark',[[15.2,8.6,9.4,1],[16.2,8.2,9,1]],{at:[6.6,0,.5]},s);
 // shin: narrow at the knee's back, two stages, the lower one stepped out over the ankle
 const sx=6.6,sk=k=>/^F/.test(k)?'shinF':k=='R'?'shinO':'shinB';loft(H,P('shinC'),'dark',[[4.4,5,5.4,.8],[10,6.6,7.2,.9],[15.5,6.4,7,.9],[17.4,5,5.8,.9]],{at:[sx,0,.5]},s);
 shell(H,(i,k)=>P(sk(k)),'red',[[10.7,9.4,10.2,1.1,0,.5],[14.4,10.8,11.6,1.2,0,.6],[16.4,9.8,10.6,1.2,0,.5]],{at:[sx,0,0],th:1},s);shell(H,(i,k)=>P(sk(k)),'red2',[[5,9.4,10,1.1,0,.2],[10.2,8.4,9.2,1.1,0,.4]],{at:[sx,0,0],th:1},s);
 panel(H,P('shinF'),'red',/^shinF/,'front',[sx,9],[[-2,-3.5],[2,-3.5],[2.9,3.2],[-2.9,3.2]],1.3,.35,s,{n:[0,0,-1]});
 line(H,P('shinF'),/^shinF/,'front',A?[[4.3,11.8],[5.8,10.6],[5.8,5.9]]:[[3,10.2],[3,5]],.5,s,{h:.5});line(H,P('shinF'),/^shinF/,'front',A?[[8.9,11.8],[7.4,10.6],[7.4,5.9]]:[[10.5,10.2],[10.5,5]],.5,s,{h:.5});
 panel(H,P('shinO'),'red',re('shinO'),'side',[.5,13.4],[[-2.6,-2],[2.6,-2],[3.4,1.2],[2.4,2.4],[-2.4,2.4],[-3.4,1.2]],.8,.25,s);panel(H,P('shinB'),'red2',re('shinB'),'back',[sx,13.2],[[-2.4,-2.2],[2.4,-2.2],[3.4,1.4],[2.6,2.4],[-2.6,2.4],[-3.4,1.4]],1.5,.4,s);
 // knee: an angular plate, pointed at the top, with a second one on it
 const kn={at:[sx,15.3,-5.5],r:[6,0,0]},KP=(mat,z,u,t,b)=>{const f=([x,y],w)=>{const p=K.addv(K.ap(K.rot(A?6:0,0,0),[x,y,w]),kn.at);return s<0?[-p[0],p[1],p[2]]:p},n=u.length,i2=u.map(p=>[p[0]*(1-b/3),p[1]*(1-b/3)]),a=u.map(p=>f(p,z)),c=u.map(p=>f(p,z-t+b)),d=i2.map(p=>f(p,z-t)),po=[{p:d,out:1},{p:a,in:1}];for(let j=0;j<n;j++){const g=(j+1)%n;po.push({p:[a[j],a[g],c[g],c[j]],out:1,seam:[false,false,false,false]});if(b)po.push({p:[c[j],c[g],d[g],d[j]],out:1,seam:[false,false,false,false]})}K.solid({bone:H,piece:P('knee'),mat,sd:s,shell:1,plate:1},po,[...a,...d].reduce(K.addv).map(v=>v/(2*n)))};
 if(A){KP('red',.9,[[-2.4,-3],[2.4,-3],[3.6,-.6],[3.3,2.2],[1.7,3.7],[-1.7,3.7],[-3.3,2.2],[-3.6,-.6]],1.9,.4);KP('red2',-1,[[-1.5,-1.9],[1.5,-1.9],[2.2,.2],[1.4,2.2],[-1.4,2.2],[-2.2,.2]],.5,.2)}else{KP('red',1,[[-3.5,-3],[3.5,-3],[3.5,3],[-3.5,3]],2,0);KP('red2',-1,[[-2,-2],[2,-2],[2,2],[-2,2]],.5,0)}
 // boots: one solid wedge, cut by panel gaps
 const bx=7;loft(F,P('footC'),'dark',[[.2,9.8,12.6,.5,0,-1.2],[3.4,8.4,9.4,.6,0,-.6],[6,5.6,6,.8,0,.3]],{at:[bx,0,0]},s);
 loft(F,P('footT'),'red',A?[[.35,5.3,8.2,.35,0,-5.4],[2,5.3,8.2,.35,0,-5.4],[5.1,4.7,4,.35,0,-3.2]]:[[0,5,8,0,0,-5.5],[3,5,8,0,0,-5.5],[5,5,4,0,0,-3.5]],{at:[bx,0,0]},s);if(A)loft(F,P('footT'),'red2',[[0,4.1,2.6,.3],[.7,3.5,2,.3]],{at:[bx,3.2,-7.1],r:[-48,0,0]},s);box(F,P('footT'),'dark',[5,.6,7.4],{at:[bx,.3,-5.3],keep:A},s);
 for(const [n,x,w] of [['toeO',bx+4.45,2.9],['toeI',bx-4.3,2.6]])loft(F,P(n),n=='toeO'?'red':'red2',A?[[0,w,9.4,.4,0,-3.6],[1.8,w,9.4,.4,0,-3.6],[4.3,w-.6,5.4,.4,0,-1.9]]:[[0,w,9,0,0,-3.5],[2.5,w,9,0,0,-3.5],[4.5,w,5,0,0,-1.5]],{at:[x,0,0]},s);
 loft(F,P('heel'),'red',A?[[0,11.4,5,.5,0,4],[2.2,11.2,4.8,.5,0,4],[5.2,8.6,3,.5,0,3.5]]:[[0,11,5,0,0,4],[3,11,5,0,0,4],[5,9,3,0,0,3.5]],{at:[bx,0,0]},s);loft(F,P('sole'),'flame',[[-.06,3,3,.6],[.25,3,3,.6]],{at:[bx,0,1]},s)});
// ================= ARMS
both((s,q)=>{const P=n=>n+q,U='arm'+q,D='pauld'+q,F='fore'+q,H='fist'+q,re=n=>new RegExp('^'+n+(n.includes('[')?'_r':'_r'));
 loft(U,P('armC'),'dark',[[-2.2,5.2,5.2,1],[2.3,6,6,1]],{ax:'x',at:[15.4,48.2,0]},s);loft(U,P('armC'),'dark',[[38.4,5.6,6,.8],[41,6,6.4,.9],[48.5,5.8,6.2,.9]],{at:[17.3,0,.1]},s);for(const [x,z] of [[15.5,-3.1],[19,-3],[19,3.2]])bar(U,P('armC'),'steel',[x,40,z],[x,46,z],.5,s);
 shell(U,(i,k)=>P(/F|^R$/.test(k)?'armO':'armI'),'red2',[[41.4,8.2,9,1],[43.6,8.8,9.6,1.1]],{at:[17.4,0,0],th:.9},s);
 // shoulder cap: flat on top, a skirt under it, a raised plate on the outside
 const px=18.5,open=(f)=>(i,k)=>k=='L'?null:P(f);
 shell(D,open('paulO'),'red2',[[44,10.4,12,1.1,.1,0],[46,11.4,13,1.2,0,0]],{at:[px,0,0],th:1},s);
 shell(D,(i,k)=>k=='L'&&i<1?null:P(i?'paulT':'paulO'),'red',[[46.5,12.8,14.4,1.3,0,0],[51.9,12.4,14,1.3,0,0],[54,10.2,11.6,1.3,-.3,0]],{at:[px,0,0],th:1.1},s);
 loft(D,P('paulT'),'red2',[[53.4,8.6,10,1],[54.4,8.2,9.6,1]],{at:[px-.3,0,0]},s);loft(D,P('paulT'),'dark',[[54.3,3,5,.3],[54.55,2.8,4.8,.3]],{at:[px-.3,0,0]},s);
 panel(D,P('paulO'),'red',re('paulO'),'side',[0,49.2],[[-4,-2.1],[4,-2.1],[5,-.9],[5,2.2],[-5,2.2],[-5,-.9]],.9,.3,s);panel(D,P('paulO'),'red',re('paulO'),'front',[px,49.3],[[-3.6,-2],[3.4,-2],[4.5,-.9],[4.5,2.1],[-4.7,2.1],[-4.7,-.9]],.8,.3,s);panel(D,P('paulO'),'red2',re('paulO'),'back',[px,49.3],[[-3.6,-2],[3.6,-2],[4.5,-.9],[4.5,2.1],[-4.5,2.1],[-4.5,-.9]],.7,.25,s);
 for(const v of ['front','back'])line(D,P('paulO'),re('paulO'),v,A?[[13.4,47],[22.2,47],[23.5,48.2]]:[[12.5,47],[25,47]],.5,s,{h:.3});line(D,P('paulO'),re('paulO'),'side',A?[[-5.9,48],[-4.6,46.9],[4.6,46.9],[5.9,48]]:[[-8,47],[8,47]],.5,s,{h:.3});
 box(D,P('paulO'),'lamp',[1.6,.6,.4],{at:[px+.2,48.6,A?-8:-8.2]},s);
 // forearm: tapered, widest at the fist, two stages
 const fx=19.6,fk=k=>k=='R'||k=='FR'||k=='BR'?'foreO':k=='F'||k=='FL'?'foreF':'foreI';loft(F,P('foreC'),'dark',[[27.4,6.4,7.2,.9],[32,8,9,1],[38,7,7.8,1],[41.4,5.4,6,.9]],{at:[fx-.4,0,0]},s);for(const z of [-3.9,3.9])bar(F,P('foreC'),'steel',[fx-.4,33,z*1.2],[fx-.4,40.6,z*.8],.55,s);
 shell(F,(i,k)=>P(fk(k)),'red2',[[35.9,11.2,12.4,1.2,0],[40.4,9.2,10.4,1.1,-.2]],{at:[fx,0,0],th:1.1},s);
 shell(F,(i,k)=>P(fk(k)),'red',[[28.8,12.2,13.4,1.2,0],[30.4,13,14.2,1.3,0],[35.4,11.6,12.8,1.2,0]],{at:[fx,0,0],th:1.1},s);
 panel(F,P('foreO'),'red',re('foreO'),'side',[0,33],[[-3.6,-2.9],[3.6,-2.9],[4.5,-1.6],[3.6,2.2],[-3.6,2.2],[-4.5,-1.6]],1,.3,s);panel(F,P('foreF'),'red',re('fore[FO]'),'front',[fx-.1,33],[[-4.2,-2.9],[3.6,-2.9],[3,2.2],[-3.4,2.2]],.9,.3,s);panel(F,P('foreO'),'red',re('foreO'),'side',[0,38.1],[[-3.9,-1.7],[3.9,-1.7],[3,1.9],[-3,1.9]],.7,.25,s);
 shell(F,()=>P('cuff'),'dark',[[27.6,10.4,11.6,1.1],[28.6,11,12.2,1.1]],{at:[fx,0,0],th:1.1},s);
 line(F,P('foreF'),re('fore[FO]'),'front',A?[[16.1,39.9],[14.6,36.3]]:[[16,40],[15,38],[15,36]],.5,s,{h:.35});line(F,P('foreF'),re('fore[FO]'),'front',A?[[23,39.9],[24.2,36.3]]:[[23,40],[24,38],[24,36]],.5,s,{h:.35});
 line(F,P('foreF'),re('fore[FO]'),'front',A?[[14.4,35],[14.4,29.5],[24.6,29.5]]:[[14,36],[14,30],[26,30]],.5,s,{h:.35});line(F,P('foreO'),re('foreO'),'side',A?[[-5.6,35],[-5.2,31.2],[-4.1,29.5],[4.1,29.5],[5.2,31.2],[5.6,35]]:[[-7,30],[7,30]],.5,s,{h:.35});
 loft(F,P('foreC'),'dark',[[39.4,8.4,9.6,1],[40.3,7.9,9.1,1]],{at:[fx-.2,0,0]},s);loft(F,P('foreC'),'dark',[[34.6,10,11.2,1],[35.3,9.8,11,1]],{at:[fx,0,0]},s);
 // fist: square knuckles
 loft(H,P('fist'),'dark',[[25.6,6,6.4,.7],[28.4,6,6.4,.7]],{at:[fx,0,0]},s);loft(H,P('fist'),'red',[[22,6.4,9.2,.5],[25.2,7.2,10,.6],[26.6,6.4,8.6,.6]],{at:[fx+.5,0,0]},s);
 for(let k=0;k<4;k++){const z=-3.75+k*2.45;loft(H,P('fist'),'red',[[-1.6,4.6,2.2,.2],[1.1,5.4,2.3,.2]],{at:[fx+.7,21.4,z]},s);box(H,P('fist'),'red2',[2.5,3.7,2.1],{at:[fx-3,22.5,z],c:.25},s)}
 box(H,P('fist'),'red2',[.8,2.7,8],{at:[fx+4.3,24.3,0],c:.3},s);box(H,P('fist'),'red',[3.4,3.6,2.1],{at:[fx-1.9,24.8,-5.3],r:[8,0,18],c:.3},s);box(H,P('fist'),'red2',[2.5,2.5,1.9],{at:[fx-3.3,22.7,-5.4],c:.25},s)});
// ================= THE SHORTER TORSO: chest, head and arms come down by DROP, forearms and fists go LIFT back up so the hands stay beside the thighs
const dyOf=(bone,piece)=>/^(fore|fist)_/.test(bone)?LIFT-DROP:/^(head|pauld_.|arm_.)$/.test(bone)||bone=='torso'&&!/^(belly|waist)/.test(piece)?-DROP:0;
for(const c of S){const d=c.dy=dyOf(c.bone,c.piece);if(!d)continue;c.mid=[c.mid[0],c.mid[1]+d,c.mid[2]];for(const f of c.faces)f.v=f.v.map(v=>[v[0],v[1]+d,v[2]])}
for(const b in BONES)if(b!='torso'){const d=dyOf(b,''),j=BONES[b][1];BONES[b][1]=[j[0],j[1]+d,j[2]]}
return{DROP,LINES,STYLE:A?'A':'B'}};
